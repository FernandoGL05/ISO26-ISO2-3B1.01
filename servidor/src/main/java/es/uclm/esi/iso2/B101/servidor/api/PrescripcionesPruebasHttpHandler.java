package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import es.uclm.esi.iso2.B101.servidor.servicio.PrescripcionNoPermitidaException;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesDiagnosticas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

public final class PrescripcionesPruebasHttpHandler implements HttpHandler {
    private static final String RUTA = "/api/prescripciones-pruebas";
    private static final int MAX_CUERPO_BYTES = 16 * 1024;
    private static final System.Logger LOGGER = System.getLogger(PrescripcionesPruebasHttpHandler.class.getName());

    private final ServicioPrescripcionesDiagnosticas servicio;
    private final AutorizadorPrescripcionesDiagnosticas autorizador;
    private final ServicioAuditoria servicioAuditoria;

    public PrescripcionesPruebasHttpHandler(
            ServicioPrescripcionesDiagnosticas servicio,
            AutorizadorPrescripcionesDiagnosticas autorizador,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.servicioAuditoria = Objects.requireNonNull(
                servicioAuditoria, "servicioAuditoria no puede ser nulo");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioPrescripcionesDiagnosticas servicio,
            AutorizadorPrescripcionesDiagnosticas autorizador,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(
                        RUTA,
                        new PrescripcionesPruebasHttpHandler(
                                servicio, autorizador, servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(intercambio, error.estado, error.codigo, error.getMessage());
        } catch (PrescripcionNoPermitidaException error) {
            responderError(intercambio, 403, "PROHIBIDO", "No se puede prescribir para este paciente");
        } catch (IllegalArgumentException error) {
            responderError(intercambio, 400, "SOLICITUD_INVALIDA", "La solicitud contiene datos inválidos");
        } catch (NoSuchElementException error) {
            responderError(intercambio, 404, "NO_ENCONTRADO", "Solicitud no encontrada");
        } catch (IllegalStateException error) {
            responderError(intercambio, 409, "CONFLICTO", "La solicitud entra en conflicto con el estado actual");
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error inesperado procesando prescripciones diagnósticas", error);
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
        EstadoSolicitudPrueba filtroEstado = leerFiltroEstado(
                ruta, intercambio.getRequestMethod(), intercambio.getRequestURI().getRawQuery());

        String operacion = operacionAuditoria(ruta, intercambio.getRequestMethod());
        String recursoId = ruta.id == null ? RUTA : ruta.id;
        AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad =
                autenticarMedico(intercambio, operacion, recursoId);
        switch (ruta.operacion) {
            case COLECCION -> {
                if ("POST".equals(intercambio.getRequestMethod())) {
                    crear(intercambio, identidad);
                } else {
                    List<SolicitudPruebaDiagnostica> solicitudes =
                            servicio.consultarSolicitudes(identidad.medicoId(), filtroEstado);
                    registrarAuditoria(
                            identidad,
                            "CONSULTAR_PRESCRIPCIONES_PRUEBA",
                            identidad.medicoId());
                    responderJson(
                            intercambio,
                            200,
                            JsonPrescripcionesPruebas.serializarLista(solicitudes));
                }
            }
            case DETALLE -> {
                SolicitudPruebaDiagnostica solicitud;
                try {
                    solicitud = servicio.consultarDetalle(identidad.medicoId(), ruta.id);
                } catch (NoSuchElementException error) {
                    registrarAuditoria(
                            identidad,
                            "CONSULTAR_PRESCRIPCION_PRUEBA",
                            ruta.id,
                            false,
                            "NO_ENCONTRADO_O_NO_AUTORIZADO");
                    throw error;
                }
                registrarAuditoria(
                        identidad, "CONSULTAR_PRESCRIPCION_PRUEBA", solicitud.getId());
                responderJson(
                        intercambio, 200, JsonPrescripcionesPruebas.serializar(solicitud));
            }
            case ESTADO -> cambiarEstado(intercambio, identidad, ruta.id);
        }
    }

    private EstadoSolicitudPrueba leerFiltroEstado(Ruta ruta, String metodo, String consulta) {
        if (consulta == null) {
            return null;
        }
        if (ruta.operacion != Operacion.COLECCION || !"GET".equals(metodo)
                || !consulta.startsWith("estado=") || consulta.indexOf('&') >= 0) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "Parámetro de consulta no admitido");
        }
        String valor = URLDecoder.decode(
                consulta.substring("estado=".length()).replace("+", "%2B"), StandardCharsets.UTF_8);
        return parsearEstado(valor);
    }

    private static EstadoSolicitudPrueba parsearEstado(String valor) {
        try {
            return EstadoSolicitudPrueba.valueOf(valor);
        } catch (IllegalArgumentException | NullPointerException error) {
            throw new IllegalArgumentException("estado no válido", error);
        }
    }

    private void cambiarEstado(
            HttpExchange intercambio,
            AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad,
            String id) throws IOException {
        JsonPrescripcionesPruebas.DatosCambioEstado datos =
                JsonPrescripcionesPruebas.parsearCambioEstado(leerCuerpoJson(intercambio));
        EstadoSolicitudPrueba estado = parsearEstado(datos.estado());
        SolicitudPruebaDiagnostica solicitud;
        try {
            solicitud = servicio.cambiarEstado(identidad.medicoId(), id, estado, datos.motivo());
        } catch (NoSuchElementException error) {
            registrarAuditoria(identidad, "CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA", id, false,
                    "NO_ENCONTRADO_O_NO_AUTORIZADO");
            throw error;
        } catch (IllegalStateException error) {
            registrarAuditoria(identidad, "CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA", id, false,
                    "TRANSICION_NO_PERMITIDA");
            throw error;
        }
        registrarAuditoria(identidad, "CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA", solicitud.getId());
        responderJson(intercambio, 200, JsonPrescripcionesPruebas.serializar(solicitud));
    }

    private void crear(
            HttpExchange intercambio,
            AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad)
            throws IOException {
        JsonPrescripcionesPruebas.DatosCreacion datos = parsearCuerpo(intercambio);
        PrioridadPrueba prioridad;
        try {
            prioridad = PrioridadPrueba.valueOf(datos.prioridad());
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("prioridad no válida", error);
        }
        SolicitudPruebaDiagnostica solicitud;
        try {
            solicitud = servicio.prescribir(
                    identidad.medicoId(),
                    datos.pacienteId(),
                    datos.tipoPrueba(),
                    datos.indicacionClinica(),
                    datos.justificacion(),
                    prioridad);
        } catch (PrescripcionNoPermitidaException error) {
            registrarAuditoria(
                    identidad,
                    "CREAR_PRESCRIPCION_PRUEBA",
                    datos.pacienteId(),
                    false,
                    "PACIENTE_NO_AUTORIZADO");
            throw error;
        }
        registrarAuditoria(
                identidad, "CREAR_PRESCRIPCION_PRUEBA", solicitud.getId());
        responderJson(intercambio, 201, JsonPrescripcionesPruebas.serializar(solicitud));
    }

    private JsonPrescripcionesPruebas.DatosCreacion parsearCuerpo(HttpExchange intercambio) throws IOException {
        return JsonPrescripcionesPruebas.parsearCreacion(leerCuerpoJson(intercambio));
    }

    private String leerCuerpoJson(HttpExchange intercambio) throws IOException {
        List<String> tiposContenido = intercambio.getRequestHeaders().get("Content-Type");
        if (tiposContenido == null
                || tiposContenido.size() != 1
                || !esTipoJson(tiposContenido.get(0))) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "El cuerpo debe utilizar application/json");
        }

        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_CUERPO_BYTES + 1);
        if (cuerpo.length > MAX_CUERPO_BYTES) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "El cuerpo supera el tamaño permitido");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(cuerpo))
                    .toString();
        } catch (CharacterCodingException error) {
            throw new IllegalArgumentException("El cuerpo debe estar codificado en UTF-8", error);
        }
    }

    private boolean esTipoJson(String tipoContenido) {
        int inicioParametros = tipoContenido.indexOf(';');
        String tipo = inicioParametros < 0
                ? tipoContenido.trim()
                : tipoContenido.substring(0, inicioParametros).trim();
        return "application/json".equalsIgnoreCase(tipo);
    }

    private AutorizadorPrescripcionesDiagnosticas.IdentidadMedico autenticarMedico(
            HttpExchange intercambio,
            String operacion,
            String recursoId) {
        List<String> cabeceras = intercambio.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1 || !esBearerValido(cabeceras.get(0))) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "Se requiere una sesión válida");
        }
        Optional<AutorizadorPrescripcionesDiagnosticas.IdentidadMedico> identidad =
                autorizador.autenticar(cabeceras.get(0));
        if (identidad.isEmpty()) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "La sesión no es válida");
        }
        AutorizadorPrescripcionesDiagnosticas.IdentidadMedico medico = identidad.orElseThrow();
        if (!medico.tieneRolMedico() || medico.medicoId() == null || medico.medicoId().isBlank()) {
            String motivo = medico.tieneRolMedico()
                    ? "MEDICO_NO_ASOCIADO"
                    : "ROL_MEDICO_REQUERIDO";
            registrarAuditoria(
                    medico, operacion, recursoId, false, motivo);
            throw new ErrorHttp(403, "PROHIBIDO", "Se requiere el rol MEDICO");
        }
        return medico;
    }

    private String operacionAuditoria(Ruta ruta, String metodo) {
        if (ruta.operacion == Operacion.DETALLE) {
            return "CONSULTAR_PRESCRIPCION_PRUEBA";
        }
        if (ruta.operacion == Operacion.ESTADO) {
            return "CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA";
        }
        return "POST".equals(metodo)
                ? "CREAR_PRESCRIPCION_PRUEBA"
                : "CONSULTAR_PRESCRIPCIONES_PRUEBA";
    }

    private boolean esBearerValido(String cabecera) {
        if (cabecera == null || cabecera.length() <= 7
                || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        String token = cabecera.substring(7);
        return !token.isBlank() && token.chars().noneMatch(Character::isWhitespace);
    }

    private Ruta buscarRuta(String ruta) {
        if (RUTA.equals(ruta)) {
            return new Ruta(Operacion.COLECCION, null);
        }
        String[] segmentos = ruta.split("/", -1);
        if (segmentos.length == 4 && segmentos[1].equals("api") && segmentos[2].equals("prescripciones-pruebas")) {
            String id = URLDecoder.decode(segmentos[3].replace("+", "%2B"), StandardCharsets.UTF_8);
            return new Ruta(Operacion.DETALLE, id);
        }
        if (segmentos.length == 5 && segmentos[1].equals("api")
                && segmentos[2].equals("prescripciones-pruebas")
                && !segmentos[3].isEmpty() && segmentos[4].equals("estado")) {
            String id = URLDecoder.decode(segmentos[3].replace("+", "%2B"), StandardCharsets.UTF_8);
            return new Ruta(Operacion.ESTADO, id);
        }
        return null;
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
        responderJson(intercambio, estado, JsonPrescripcionesPruebas.error(codigo, mensaje));
    }

    private void registrarAuditoria(
            AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad,
            String operacion,
            String recursoId) {
        registrarAuditoria(identidad, operacion, recursoId, true, "OK");
    }

    private void registrarAuditoria(
            AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad,
            String operacion,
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
                "PRESCRIPCION_PRUEBA",
                recursoId);
    }

    private enum Operacion {
        COLECCION,
        DETALLE,
        ESTADO
    }

    private record Ruta(Operacion operacion, String id) {
        private boolean metodoPermitido(String metodo) {
            return switch (operacion) {
                case COLECCION -> "GET".equals(metodo) || "POST".equals(metodo);
                case DETALLE -> "GET".equals(metodo);
                case ESTADO -> "POST".equals(metodo);
            };
        }

        private String metodosPermitidos() {
            return switch (operacion) {
                case COLECCION -> "GET, POST";
                case DETALLE -> "GET";
                case ESTADO -> "POST";
            };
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
