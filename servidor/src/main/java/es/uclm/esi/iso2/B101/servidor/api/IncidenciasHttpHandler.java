package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Incidencia;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioIncidencias;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class IncidenciasHttpHandler implements HttpHandler {
    private static final String RUTA = "/api/incidencias";
    private static final int MAX_CUERPO_BYTES = 16 * 1024;
    private static final System.Logger LOGGER = System.getLogger(IncidenciasHttpHandler.class.getName());

    private final ServicioIncidencias servicio;
    private final AutorizadorIncidencias autorizador;
    private final ServicioAuditoria servicioAuditoria;

    public IncidenciasHttpHandler(
            ServicioIncidencias servicio,
            AutorizadorIncidencias autorizador,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.servicioAuditoria = Objects.requireNonNull(servicioAuditoria, "servicioAuditoria no puede ser nulo");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioIncidencias servicio,
            AutorizadorIncidencias autorizador,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(RUTA, new IncidenciasHttpHandler(servicio, autorizador, servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(intercambio, error.estado, error.codigo, error.getMessage());
        } catch (IllegalArgumentException error) {
            responderError(intercambio, 400, "SOLICITUD_INVALIDA", "La solicitud contiene datos inválidos");
        } catch (java.util.NoSuchElementException error) {
            responderError(intercambio, 404, "NO_ENCONTRADO", "Incidencia no encontrada");
        } catch (IllegalStateException error) {
            responderError(intercambio, 409, "CONFLICTO", "La incidencia entra en conflicto con el estado actual");
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error inesperado procesando incidencias", error);
            responderError(intercambio, 500, "ERROR_INTERNO", "No se pudo procesar la solicitud");
        } finally {
            intercambio.close();
        }
    }

    private void procesar(HttpExchange intercambio) throws IOException {
        Ruta ruta = buscarRuta(intercambio.getRequestURI().getRawPath());
        if (ruta == null) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada");
        }
        if (!ruta.metodoPermitido(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", ruta.metodosPermitidos());
            throw new ErrorHttp(405, "METODO_NO_PERMITIDO", "Método HTTP no permitido");
        }
        if (intercambio.getRequestURI().getRawQuery() != null) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "No se admiten parámetros de consulta");
        }

        String operacion = operacionAuditoria(ruta, intercambio.getRequestMethod());
        AutorizadorIncidencias.IdentidadPaciente identidad =
                autenticarPaciente(intercambio, ruta, operacion);
        String pacienteId = identidad.pacienteId();
        switch (ruta.operacion) {
            case COLECCION -> {
                if ("POST".equals(intercambio.getRequestMethod())) {
                    crearIncidencia(intercambio, identidad);
                } else {
                    List<Incidencia> incidencias = servicio.consultarIncidencias(pacienteId);
                    registrarAuditoria(
                            identidad, operacion, "PACIENTE", pacienteId, true, "OK");
                    responderJson(intercambio, 200, JsonIncidencias.serializarLista(incidencias));
                }
            }
            case CONSULTAR_DETALLE -> {
                Incidencia incidencia;
                try {
                    incidencia = servicio.consultarDetalle(pacienteId, ruta.incidenciaId);
                } catch (java.util.NoSuchElementException error) {
                    registrarAuditoria(
                            identidad,
                            operacion,
                            "INCIDENCIA",
                            ruta.incidenciaId,
                            false,
                            "NO_ENCONTRADA_O_NO_AUTORIZADA");
                    throw error;
                }
                registrarAuditoria(
                        identidad, operacion, "INCIDENCIA", incidencia.getId(), true, "OK");
                responderJson(intercambio, 200, JsonIncidencias.serializar(incidencia));
            }
        }
    }

    private void crearIncidencia(
            HttpExchange intercambio,
            AutorizadorIncidencias.IdentidadPaciente identidad) throws IOException {
        JsonIncidencias.DatosCreacion datos = parsearCuerpo(intercambio);
        Incidencia incidencia =
                servicio.comunicarIncidencia(
                        identidad.pacienteId(), datos.asunto(), datos.descripcion(), datos.citaId());
        registrarAuditoria(
                identidad, "COMUNICAR_INCIDENCIA", "INCIDENCIA", incidencia.getId(), true, "OK");
        responderJson(intercambio, 201, JsonIncidencias.serializar(incidencia));
    }

    private AutorizadorIncidencias.IdentidadPaciente autenticarPaciente(
            HttpExchange intercambio, Ruta ruta, String operacion) {
        List<String> cabeceras = intercambio.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1 || !esBearerValido(cabeceras.get(0))) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "Se requiere una sesión válida");
        }

        Optional<AutorizadorIncidencias.IdentidadPaciente> identidad =
                autorizador.autenticar(cabeceras.get(0));
        if (identidad.isEmpty()) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "La sesión no es válida");
        }
        AutorizadorIncidencias.IdentidadPaciente paciente = identidad.orElseThrow();
        if (!paciente.tieneRolPaciente() || paciente.pacienteId() == null || paciente.pacienteId().isBlank()) {
            registrarAuditoria(
                    paciente,
                    operacion,
                    ruta.operacion == Operacion.CONSULTAR_DETALLE ? "INCIDENCIA" : "ENDPOINT",
                    ruta.operacion == Operacion.CONSULTAR_DETALLE ? ruta.incidenciaId : RUTA,
                    false,
                    "ACCESO_NO_AUTORIZADO");
            throw new ErrorHttp(403, "PROHIBIDO", "Se requiere el rol PACIENTE");
        }
        return paciente;
    }

    private String operacionAuditoria(Ruta ruta, String metodo) {
        if (ruta.operacion == Operacion.CONSULTAR_DETALLE) {
            return "CONSULTAR_DETALLE_INCIDENCIA";
        }
        return "POST".equals(metodo) ? "COMUNICAR_INCIDENCIA" : "CONSULTAR_INCIDENCIAS";
    }

    private void registrarAuditoria(
            AutorizadorIncidencias.IdentidadPaciente identidad,
            String operacion,
            String tipoRecurso,
            String recursoId,
            boolean exito,
            String motivo) {
        servicioAuditoria.registrar(
                identidad.usuarioId(),
                "",
                exito,
                motivo,
                "API",
                operacion,
                tipoRecurso,
                recursoId);
    }

    private JsonIncidencias.DatosCreacion parsearCuerpo(HttpExchange intercambio) throws IOException {
        List<String> tiposContenido = intercambio.getRequestHeaders().get("Content-Type");
        if (tiposContenido == null
                || tiposContenido.size() != 1
                || !esTipoJson(tiposContenido.get(0))) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "El cuerpo debe utilizar application/json");
        }

        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_CUERPO_BYTES + 1);
        if (cuerpo.length > MAX_CUERPO_BYTES) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "El cuerpo de la solicitud supera el tamaño permitido");
        }
        try {
            String json = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(cuerpo))
                    .toString();
            return JsonIncidencias.parsearCreacion(json);
        } catch (CharacterCodingException error) {
            throw new IllegalArgumentException("El cuerpo debe estar codificado en UTF-8");
        }
    }

    private boolean esTipoJson(String tipoContenido) {
        int inicioParametros = tipoContenido.indexOf(';');
        String tipo = inicioParametros < 0
                ? tipoContenido.trim()
                : tipoContenido.substring(0, inicioParametros).trim();
        return "application/json".equalsIgnoreCase(tipo);
    }

    private Ruta buscarRuta(String ruta) {
        if (RUTA.equals(ruta)) {
            return new Ruta(Operacion.COLECCION, null);
        }
        String[] segmentos = ruta.split("/", -1);
        if (segmentos.length == 4
                && segmentos[1].equals("api")
                && segmentos[2].equals("incidencias")) {
            String id = URLDecoder.decode(segmentos[3].replace("+", "%2B"), StandardCharsets.UTF_8);
            return new Ruta(Operacion.CONSULTAR_DETALLE, id);
        }
        return null;
    }

    private boolean esBearerValido(String cabecera) {
        if (cabecera == null || cabecera.length() <= 7
                || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        String token = cabecera.substring(7);
        return !token.isBlank() && token.chars().noneMatch(Character::isWhitespace);
    }

    private void responderJson(HttpExchange intercambio, int estado, String json) throws IOException {
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }

    private void responderError(HttpExchange intercambio, int estado, String codigo, String mensaje)
            throws IOException {
        responderJson(intercambio, estado, JsonIncidencias.error(codigo, mensaje));
    }

    private enum Operacion {
        COLECCION,
        CONSULTAR_DETALLE
    }

    private record Ruta(Operacion operacion, String incidenciaId) {
        private boolean metodoPermitido(String metodo) {
            return switch (operacion) {
                case COLECCION -> "GET".equals(metodo) || "POST".equals(metodo);
                case CONSULTAR_DETALLE -> "GET".equals(metodo);
            };
        }

        private String metodosPermitidos() {
            return operacion == Operacion.COLECCION ? "GET, POST" : "GET";
        }
    }

    private static final class ErrorHttp extends RuntimeException {
        private final int estado;
        private final String codigo;

        private ErrorHttp(int estado, String codigo, String mensaje) {
            super(mensaje);
            this.estado = estado;
            this.codigo = codigo;
        }
    }
}
