package es.uclm.esi.iso2.B101.servidor.api;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionCitas;

public final class GestionCitasHttpHandler implements HttpHandler {
    private static final String RUTA_BASE = "/api/gestion-citas";
    private static final int MAX_CUERPO = 16 * 1024;
    private static final System.Logger LOGGER =
            System.getLogger(GestionCitasHttpHandler.class.getName());

    private final ServicioGestionCitas servicio;
    private final AutorizadorGestionCitas autorizador;
    private final ServicioAuditoria servicioAuditoria;

    public GestionCitasHttpHandler(
            ServicioGestionCitas servicio,
            AutorizadorGestionCitas autorizador,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio);
        this.autorizador = Objects.requireNonNull(autorizador);
        this.servicioAuditoria = Objects.requireNonNull(servicioAuditoria);
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioGestionCitas servicio,
            AutorizadorGestionCitas autorizador,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor).createContext(
                RUTA_BASE,
                new GestionCitasHttpHandler(
                        servicio, autorizador, servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(
                    intercambio, error.estado, error.codigo,
                    error.getMessage());
        } catch (IllegalArgumentException | DateTimeException error) {
            responderError(
                    intercambio, 400, "DATOS_INVALIDOS",
                    "Los datos de la peticion no son validos");
        } catch (java.util.NoSuchElementException error) {
            responderError(
                    intercambio, 404, "NO_ENCONTRADO",
                    "No existe la cita solicitada");
        } catch (IllegalStateException error) {
            responderError(
                    intercambio, 409, "CONFLICTO",
                    "La operacion entra en conflicto con el estado actual "
                    + "o con la disponibilidad");
        } catch (RuntimeException error) {
            LOGGER.log(
                    System.Logger.Level.ERROR,
                    "Error inesperado procesando Gestionar citas", error);
            responderError(
                    intercambio, 500, "ERROR_INTERNO",
                    "No se ha podido completar la operacion");
        } finally {
            intercambio.close();
        }
    }

    private void procesar(HttpExchange intercambio) throws IOException {
        IdentidadAutenticada identidad = autenticar(intercambio);
        String ruta = intercambio.getRequestURI().getRawPath();
        exigirSinConsulta(intercambio);

        if (RUTA_BASE.equals(ruta)) {
            exigirMetodo(intercambio, "POST");
            asignar(intercambio, identidad);
            return;
        }

        if (!ruta.startsWith(RUTA_BASE + "/")) {
            throw noEncontrado();
        }

        String[] partes = ruta.substring(RUTA_BASE.length() + 1)
                .split("/", -1);
        if (partes.length != 2 || partes[0].isEmpty()) {
            throw noEncontrado();
        }

        String citaId = identificador(partes[0]);
        if ("reprogramacion".equals(partes[1])) {
            exigirMetodo(intercambio, "PUT");
            reprogramar(intercambio, identidad, citaId);
            return;
        }
        if ("cancelacion".equals(partes[1])) {
            exigirMetodo(intercambio, "POST");
            exigirSinCuerpo(intercambio);
            cancelar(intercambio, identidad, citaId);
            return;
        }
        throw noEncontrado();
    }

    private IdentidadAutenticada autenticar(HttpExchange intercambio) {
        List<String> cabeceras = intercambio.getRequestHeaders()
                .get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1) {
            throw noAutenticado();
        }

        IdentidadAutenticada identidad =
                autorizador.autenticar(cabeceras.get(0))
                        .orElseThrow(GestionCitasHttpHandler::noAutenticado);
        if (identidad.rol() != Rol.ADMISION) {
            registrarAuditoria(
                    identidad, "GESTIONAR_CITAS", "ENDPOINT",
                    RUTA_BASE, false, "ROL_ADMISION_REQUERIDO");
            throw new ErrorHttp(
                    403, "SIN_PERMISO",
                    "Se requiere el rol de admision");
        }
        return identidad;
    }

    private void asignar(
            HttpExchange intercambio,
            IdentidadAutenticada identidad) throws IOException {
        Map<String, Object> campos = leer(
                intercambio,
                "pacienteId", "medicoId", "tipoPrueba",
                "fechaHora", "duracionMinutos");
        Cita cita = servicio.asignarCita(
                texto(campos, "pacienteId"),
                texto(campos, "medicoId"),
                texto(campos, "tipoPrueba"),
                LocalDateTime.parse(texto(campos, "fechaHora")),
                ParserJsonListaEspera.entero(campos, "duracionMinutos"));
        registrarAuditoria(
                identidad, "ASIGNAR_CITA", "CITA",
                cita.getId(), true, "OK");
        responder(intercambio, 201, JsonApiCitas.cita(cita));
    }

    private void reprogramar(
            HttpExchange intercambio,
            IdentidadAutenticada identidad,
            String citaId) throws IOException {
        Map<String, Object> campos = leer(intercambio, "fechaHora");
        Cita cita = servicio.reprogramarCita(
                citaId,
                LocalDateTime.parse(texto(campos, "fechaHora")));
        registrarAuditoria(
                identidad, "REPROGRAMAR_CITA", "CITA",
                cita.getId(), true, "OK");
        responder(intercambio, 200, JsonApiCitas.cita(cita));
    }

    private void cancelar(
            HttpExchange intercambio,
            IdentidadAutenticada identidad,
            String citaId) throws IOException {
        Cita cita = servicio.cancelarCita(citaId);
        registrarAuditoria(
                identidad, "CANCELAR_CITA", "CITA",
                cita.getId(), true, "OK");
        responder(intercambio, 200, JsonApiCitas.cita(cita));
    }

    private void registrarAuditoria(
            IdentidadAutenticada identidad,
            String operacion,
            String tipoRecurso,
            String recursoId,
            boolean exito,
            String motivo) {
        servicioAuditoria.registrar(
                identidad.usuarioId(), "", exito, motivo, "API",
                operacion, tipoRecurso, recursoId);
    }

    private Map<String, Object> leer(
            HttpExchange intercambio,
            String... campos) throws IOException {
        String tipo = intercambio.getRequestHeaders()
                .getFirst("Content-Type");
        if (tipo == null
                || !tipo.split(";", 2)[0].trim()
                        .equalsIgnoreCase("application/json")) {
            throw new ErrorHttp(
                    415, "TIPO_NO_ADMITIDO",
                    "El cuerpo debe enviarse como application/json");
        }

        byte[] bytes = intercambio.getRequestBody()
                .readNBytes(MAX_CUERPO + 1);
        if (bytes.length > MAX_CUERPO) {
            throw new ErrorHttp(
                    413, "CUERPO_DEMASIADO_GRANDE",
                    "El cuerpo supera el limite de 16 KiB");
        }

        String cuerpo;
        try {
            cuerpo = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException error) {
            throw new IllegalArgumentException(
                    "El cuerpo debe utilizar UTF-8", error);
        }
        return ParserJsonListaEspera.leer(cuerpo, campos);
    }

    private static String texto(
            Map<String, Object> campos,
            String nombre) {
        return ParserJsonListaEspera.texto(campos, nombre);
    }

    private static String identificador(String valor) {
        String resultado = URLDecoder.decode(
                valor.replace("+", "%2B"), StandardCharsets.UTF_8);
        if (resultado.isBlank()
                || resultado.contains("/")
                || resultado.contains("\\")
                || resultado.equals(".")
                || resultado.equals("..")
                || resultado.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Identificador invalido");
        }
        return resultado;
    }

    private static void exigirSinConsulta(HttpExchange intercambio) {
        if (intercambio.getRequestURI().getRawQuery() != null) {
            throw new IllegalArgumentException(
                    "Esta operacion no admite parametros de consulta");
        }
    }

    private static void exigirSinCuerpo(HttpExchange intercambio)
            throws IOException {
        if (intercambio.getRequestBody().read() != -1) {
            throw new IllegalArgumentException(
                    "Esta operacion no admite cuerpo");
        }
    }

    private static void exigirMetodo(
            HttpExchange intercambio,
            String metodo) {
        if (!metodo.equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", metodo);
            throw new ErrorHttp(
                    405, "METODO_NO_PERMITIDO",
                    "El metodo HTTP no esta permitido");
        }
    }

    private static void responderError(
            HttpExchange intercambio,
            int estado,
            String codigo,
            String mensaje) throws IOException {
        if (estado == 401) {
            intercambio.getResponseHeaders().set(
                    "WWW-Authenticate", "Bearer");
        }
        responder(
                intercambio, estado,
                JsonApiCitas.error(codigo, mensaje));
    }

    private static void responder(
            HttpExchange intercambio,
            int estado,
            String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set(
                "X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, bytes.length);
        try (var salida = intercambio.getResponseBody()) {
            salida.write(bytes);
        }
    }

    private static ErrorHttp noAutenticado() {
        return new ErrorHttp(
                401, "NO_AUTENTICADO",
                "Se requiere una sesion valida");
    }

    private static ErrorHttp noEncontrado() {
        return new ErrorHttp(
                404, "RUTA_NO_ENCONTRADA",
                "La ruta solicitada no existe");
    }

    private static final class ErrorHttp extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final int estado;
        private final String codigo;

        private ErrorHttp(int estado, String codigo, String mensaje) {
            super(mensaje);
            this.estado = estado;
            this.codigo = codigo;
        }
    }
}
