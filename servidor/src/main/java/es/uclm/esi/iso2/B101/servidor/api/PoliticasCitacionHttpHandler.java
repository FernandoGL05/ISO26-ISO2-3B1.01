package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPoliticasCitacion;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class PoliticasCitacionHttpHandler implements HttpHandler {

    private static final String RUTA = "/api/politicas-citacion";
    private static final int MAX_CUERPO_BYTES = 16 * 1024;
    private static final System.Logger LOGGER =
            System.getLogger(PoliticasCitacionHttpHandler.class.getName());

    private final ServicioPoliticasCitacion servicio;
    private final AutorizadorPoliticasCitacion autorizador;
    private final ServicioAuditoria auditoria;

    public PoliticasCitacionHttpHandler(
            ServicioPoliticasCitacion servicio,
            AutorizadorPoliticasCitacion autorizador,
            ServicioAuditoria auditoria) {
        this.servicio = Objects.requireNonNull(
                servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(
                autorizador, "autorizador no puede ser nulo");
        this.auditoria = auditoria;
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioPoliticasCitacion servicio,
            AutorizadorPoliticasCitacion autorizador,
            ServicioAuditoria auditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(
                        RUTA,
                        new PoliticasCitacionHttpHandler(
                                servicio, autorizador, auditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(
                    intercambio, error.estado, error.codigo, error.getMessage());
        } catch (IllegalArgumentException error) {
            responderError(
                    intercambio, 400, "SOLICITUD_INVALIDA", error.getMessage());
        } catch (IllegalStateException error) {
            responderError(
                    intercambio, 409, "CONFLICTO", error.getMessage());
        } catch (RuntimeException error) {
            LOGGER.log(
                    System.Logger.Level.ERROR,
                    "Error inesperado en políticas de citación",
                    error);
            responderError(
                    intercambio,
                    500,
                    "ERROR_INTERNO",
                    "Error interno del servidor");
        } finally {
            intercambio.close();
        }
    }

    private void procesar(HttpExchange intercambio) throws IOException {
        String ruta = intercambio.getRequestURI().getRawPath();
        String metodo = intercambio.getRequestMethod();
        IdentidadAutenticada identidad =
                autenticarAdministrador(intercambio, ruta);

        if (!RUTA.equals(ruta)) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada");
        }
        if (intercambio.getRequestURI().getRawQuery() != null) {
            throw new IllegalArgumentException(
                    "No se admiten parámetros de consulta");
        }

        switch (metodo) {
            case "GET" -> {
                List<PrioridadPrueba> orden = servicio.consultarOrden();
                registrarAuditoria(
                        identidad,
                        true,
                        "OK",
                        "CONSULTAR_POLITICAS_CITACION");
                responderJson(
                        intercambio, 200,
                        JsonPoliticasCitacion.serializarOrden(orden));
            }
            case "PUT" -> {
                List<PrioridadPrueba> orden =
                        JsonPoliticasCitacion.parsearOrden(
                                leerCuerpoJson(intercambio));
                servicio.actualizarOrden(orden);
                registrarAuditoria(
                        identidad,
                        true,
                        "OK",
                        "ACTUALIZAR_POLITICAS_CITACION");
                responderJson(
                        intercambio, 200,
                        JsonPoliticasCitacion.serializarOrden(
                                servicio.consultarOrden()));
            }
            default -> {
                intercambio.getResponseHeaders().set("Allow", "GET, PUT");
                throw new ErrorHttp(
                        405,
                        "METODO_NO_PERMITIDO",
                        "Método HTTP no permitido");
            }
        }
    }

    private IdentidadAutenticada autenticarAdministrador(
            HttpExchange intercambio,
            String ruta) {
        List<String> cabeceras =
                intercambio.getRequestHeaders().get("Authorization");
        if (cabeceras == null
                || cabeceras.size() != 1
                || !esBearerValido(cabeceras.get(0))) {
            throw new ErrorHttp(
                    401,
                    "NO_AUTENTICADO",
                    "Se requiere una sesión válida");
        }

        Optional<IdentidadAutenticada> identidadOpt =
                autorizador.autenticar(cabeceras.get(0));
        if (identidadOpt.isEmpty()) {
            throw new ErrorHttp(
                    401, "NO_AUTENTICADO", "La sesión no es válida");
        }

        IdentidadAutenticada identidad = identidadOpt.orElseThrow();
        if (identidad.rol() != Rol.ADMINISTRADOR) {
            registrarAuditoria(
                    identidad,
                    false,
                    "ROL_ADMINISTRADOR_REQUERIDO",
                    "CONFIGURAR_POLITICAS_CITACION");
            throw new ErrorHttp(
                    403,
                    "PROHIBIDO",
                    "Se requiere el rol ADMINISTRADOR");
        }
        return identidad;
    }

    private void registrarAuditoria(
            IdentidadAutenticada identidad,
            boolean exito,
            String motivo,
            String operacion) {
        if (auditoria != null) {
            auditoria.registrar(
                    identidad.usuarioId(),
                    "",
                    exito,
                    motivo,
                    "HTTP",
                    operacion,
                    "POLITICA_CITACION",
                    RUTA);
        }
    }

    private static boolean esBearerValido(String cabecera) {
        if (cabecera == null
                || cabecera.length() <= 7
                || !cabecera.regionMatches(
                        true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        String token = cabecera.substring(7);
        return !token.isBlank()
                && token.chars().noneMatch(Character::isWhitespace);
    }

    private static String leerCuerpoJson(HttpExchange intercambio)
            throws IOException {
        List<String> tipos =
                intercambio.getRequestHeaders().get("Content-Type");
        if (tipos == null || tipos.size() != 1 || !esTipoJson(tipos.get(0))) {
            throw new ErrorHttp(
                    400,
                    "SOLICITUD_INVALIDA",
                    "El cuerpo debe utilizar application/json");
        }

        byte[] cuerpo = intercambio.getRequestBody()
                .readNBytes(MAX_CUERPO_BYTES + 1);
        if (cuerpo.length > MAX_CUERPO_BYTES) {
            throw new ErrorHttp(
                    400,
                    "SOLICITUD_INVALIDA",
                    "El cuerpo supera el tamaño permitido");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(cuerpo))
                    .toString();
        } catch (CharacterCodingException error) {
            throw new IllegalArgumentException(
                    "El cuerpo debe estar codificado en UTF-8", error);
        }
    }

    private static boolean esTipoJson(String valor) {
        int parametros = valor.indexOf(';');
        String tipo = parametros < 0
                ? valor.trim()
                : valor.substring(0, parametros).trim();
        return "application/json".equalsIgnoreCase(tipo);
    }

    private static void responderJson(
            HttpExchange intercambio,
            int estado,
            String json) throws IOException {
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set(
                "X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }

    private static void responderError(
            HttpExchange intercambio,
            int estado,
            String codigo,
            String mensaje) throws IOException {
        responderJson(
                intercambio,
                estado,
                JsonTiposPrueba.error(codigo, mensaje));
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
