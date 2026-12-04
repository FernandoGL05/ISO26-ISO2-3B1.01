package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutorizacionPermisos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public final class AuditoriaHttpHandler implements HttpHandler {

    private static final String RUTA = "/api/auditoria";
    private static final System.Logger LOGGER =
            System.getLogger(AuditoriaHttpHandler.class.getName());

    private final ServicioAuditoria servicio;
    private final AutenticadorSesion autenticadorSesion;
    private final ServicioAutorizacionPermisos autorizacionPermisos;

    public AuditoriaHttpHandler(
            ServicioAuditoria servicio,
            AutenticadorSesion autenticadorSesion,
            ServicioAutorizacionPermisos autorizacionPermisos) {
        this.servicio = Objects.requireNonNull(servicio);
        this.autenticadorSesion = Objects.requireNonNull(autenticadorSesion);
        this.autorizacionPermisos = Objects.requireNonNull(autorizacionPermisos);
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioAuditoria servicio,
            AutenticadorSesion autenticadorSesion,
            ServicioAutorizacionPermisos autorizacionPermisos) {
        Objects.requireNonNull(servidor);
        servidor.createContext(
                RUTA,
                new AuditoriaHttpHandler(
                        servicio, autenticadorSesion, autorizacionPermisos));
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            procesar(exchange);
        } catch (ErrorHttp error) {
            responderError(exchange, error.estado, error.codigo, error.getMessage());
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error consultando auditoría", error);
            responderError(
                    exchange, 500, "ERROR_INTERNO",
                    "No se pudo consultar la auditoría.");
        } finally {
            exchange.close();
        }
    }

    private void procesar(HttpExchange exchange) throws IOException {
        if (!RUTA.equals(exchange.getRequestURI().getRawPath())) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada.");
        }
        if (exchange.getRequestURI().getRawQuery() != null) {
            throw new ErrorHttp(
                    400, "SOLICITUD_INVALIDA",
                    "No se admiten parámetros de consulta.");
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "GET");
            throw new ErrorHttp(
                    405, "METODO_NO_PERMITIDO",
                    "En esta ruta se permite GET.");
        }

        List<String> cabeceras =
                exchange.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1) {
            registrarAcceso(null, false, "NO_AUTENTICADO");
            throw new ErrorHttp(
                    401, "NO_AUTENTICADO",
                    "Se requiere una sesión válida.");
        }

        Optional<IdentidadAutenticada> identidad =
                autenticadorSesion.autenticar(cabeceras.get(0));
        if (identidad.isEmpty()) {
            registrarAcceso(null, false, "NO_AUTENTICADO");
            throw new ErrorHttp(
                    401, "NO_AUTENTICADO",
                    "La sesión no es válida.");
        }

        if (!autorizacionPermisos.tienePermiso(
                identidad.orElseThrow().usuarioId(),
                Permiso.CONSULTAR_AUDITORIA)) {
            registrarAcceso(
                    identidad.orElseThrow(), false, "PROHIBIDO");
            throw new ErrorHttp(
                    403, "PROHIBIDO",
                    "No tienes permiso para consultar la auditoría.");
        }

        String json = servicio.consultarTodos().stream()
                .map(AuditoriaHttpHandler::serializarRegistro)
                .collect(Collectors.joining(",", "[", "]"));
        registrarAcceso(identidad.orElseThrow(), true, "OK");
        responderJson(exchange, 200, json);
    }

    private void registrarAcceso(
            IdentidadAutenticada identidad,
            boolean exito,
            String motivo) {
        servicio.registrar(
                identidad == null ? "" : identidad.usuarioId(),
                "",
                exito,
                motivo,
                "API",
                "CONSULTAR_AUDITORIA",
                "AUDITORIA",
                "TODOS");
    }

    private static String serializarRegistro(
            RegistroAuditoriaAcceso registro) {
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put("fechaHora", registro.fechaHora().toString());
        campos.put("usuarioId", registro.usuarioId());
        campos.put("username", registro.username());
        campos.put("exito", registro.exito());
        campos.put("motivo", registro.motivo());
        campos.put("origen", registro.origen());
        campos.put("operacion", registro.operacion());
        campos.put("tipoRecurso", registro.tipoRecurso());
        campos.put("recursoId", registro.recursoId());
        return JsonUtil.aJson(campos);
    }

    private void responderJson(
            HttpExchange exchange, int estado, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(estado, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private void responderError(
            HttpExchange exchange, int estado, String codigo, String mensaje)
            throws IOException {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("exito", false);
        cuerpo.put("codigoError", codigo);
        cuerpo.put("mensaje", mensaje);
        responderJson(exchange, estado, JsonUtil.aJson(cuerpo));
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