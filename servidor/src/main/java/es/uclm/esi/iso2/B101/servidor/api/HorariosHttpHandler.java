package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorHorarios.Autorizacion;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHorarios;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Controlador HTTP para la configuración y consulta de horarios operativos (CU22).
 */
public final class HorariosHttpHandler implements HttpHandler {
    private static final String RUTA_BASE = "/api/horarios";
    private static final String ORIGEN = "/api/horarios";

    private final ServicioHorarios servicioHorarios;
    private final AutorizadorHorarios autorizadorHorarios;
    private final ServicioAuditoria servicioAuditoria;

    public HorariosHttpHandler(
            ServicioHorarios servicioHorarios,
            AutorizadorHorarios autorizadorHorarios,
            ServicioAuditoria servicioAuditoria) {
        this.servicioHorarios = Objects.requireNonNull(
                servicioHorarios, "servicioHorarios no puede ser nulo");
        this.autorizadorHorarios = Objects.requireNonNull(
                autorizadorHorarios, "autorizadorHorarios no puede ser nulo");
        this.servicioAuditoria = servicioAuditoria;
    }

    public static void registrarEn(
            HttpServer server,
            ServicioHorarios servicioHorarios,
            AutorizadorHorarios autorizadorHorarios,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(server, "server no puede ser nulo");
        server.createContext(
                RUTA_BASE,
                new HorariosHttpHandler(
                        servicioHorarios,
                        autorizadorHorarios,
                        servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String metodo = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        Autorizacion autorizacion = autorizadorHorarios.autorizar(
                exchange.getRequestHeaders().getFirst("Authorization"));

        if (!autorizacion.autenticado()) {
            responderJson(exchange, 401, JsonHorarios.errorJson(autorizacion.motivo()));
            return;
        }
        if (!autorizacion.permitida()) {
            auditar(
                    autorizacion.usuarioId(),
                    false,
                    autorizacion.motivo(),
                    metodo + " " + path,
                    "");
            responderJson(exchange, 403, JsonHorarios.errorJson(autorizacion.motivo()));
            return;
        }

        try {
            if (RUTA_BASE.equals(path)) {
                manejarColeccion(exchange, metodo, autorizacion.usuarioId());
                return;
            }
            if (!path.startsWith(RUTA_BASE + "/")) {
                responderJson(exchange, 404, JsonHorarios.errorJson("Ruta no encontrada"));
                return;
            }
            String subruta = path.substring((RUTA_BASE + "/").length());
            manejarElemento(exchange, metodo, subruta, autorizacion.usuarioId());
        } catch (IllegalArgumentException ex) {
            auditar(autorizacion.usuarioId(), false, ex.getMessage(), metodo + " " + path, "");
            responderJson(exchange, 400, JsonHorarios.errorJson(ex.getMessage()));
        } catch (NoSuchElementException ex) {
            auditar(autorizacion.usuarioId(), false, ex.getMessage(), metodo + " " + path, "");
            responderJson(exchange, 404, JsonHorarios.errorJson(ex.getMessage()));
        } catch (IllegalStateException ex) {
            auditar(autorizacion.usuarioId(), false, ex.getMessage(), metodo + " " + path, "");
            responderJson(exchange, 409, JsonHorarios.errorJson(ex.getMessage()));
        }
    }

    private void manejarColeccion(
            HttpExchange exchange,
            String metodo,
            String usuarioId) throws IOException {
        switch (metodo) {
            case "GET" -> {
                Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
                TipoRecursoHorario tipoRecurso = query.containsKey("tipoRecurso")
                        ? TipoRecursoHorario.desdeTexto(query.get("tipoRecurso"))
                        : null;
                String recursoId = query.get("recursoId");
                Boolean soloActivos = query.containsKey("soloActivos")
                        ? Boolean.parseBoolean(query.get("soloActivos"))
                        : null;
                List<HorarioOperativo> horarios = servicioHorarios.listarHorarios(
                        tipoRecurso, recursoId, soloActivos);
                responderJson(exchange, 200, JsonHorarios.aJsonLista(horarios));
            }
            case "POST" -> {
                JsonHorarios.ConfiguracionHorarioRequest req =
                        JsonHorarios.parseConfiguracion(leerCuerpo(exchange), null);
                HorarioOperativo creado = servicioHorarios.configurarHorario(
                        req.id(),
                        req.tipoRecurso(),
                        req.recursoId(),
                        req.diaSemana(),
                        req.horaInicio(),
                        req.horaFin(),
                        req.duracionHuecoMinutos(),
                        req.activo(),
                        req.observaciones());
                auditar(
                        usuarioId,
                        true,
                        "Horario configurado",
                        "CREAR_HORARIO",
                        creado.getId());
                responderJson(exchange, 201, JsonHorarios.aJson(creado));
            }
            default -> responderJson(exchange, 405, JsonHorarios.errorJson("Método no permitido"));
        }
    }

    private void manejarElemento(
            HttpExchange exchange,
            String metodo,
            String subruta,
            String usuarioId) throws IOException {
        if (subruta.endsWith("/estado")) {
            String id = decodificar(subruta.substring(0, subruta.length() - "/estado".length()));
            if (id.contains("/") || id.isBlank()) {
                responderJson(exchange, 404, JsonHorarios.errorJson("Horario no encontrado"));
                return;
            }
            if (!"PATCH".equals(metodo)) {
                responderJson(exchange, 405, JsonHorarios.errorJson("Método no permitido"));
                return;
            }
            boolean activo = JsonHorarios.parseEstado(leerCuerpo(exchange));
            HorarioOperativo actualizado = servicioHorarios.cambiarEstado(id, activo);
            auditar(
                    usuarioId,
                    true,
                    activo ? "Horario activado" : "Horario desactivado",
                    "CAMBIAR_ESTADO_HORARIO",
                    actualizado.getId());
            responderJson(exchange, 200, JsonHorarios.aJson(actualizado));
            return;
        }

        String id = decodificar(subruta);
        if (id.contains("/") || id.isBlank()) {
            responderJson(exchange, 404, JsonHorarios.errorJson("Horario no encontrado"));
            return;
        }

        switch (metodo) {
            case "GET" -> {
                HorarioOperativo horario = servicioHorarios.consultarPorId(id)
                        .orElseThrow(() -> new NoSuchElementException("No existe el horario " + id));
                responderJson(exchange, 200, JsonHorarios.aJson(horario));
            }
            case "PUT" -> {
                JsonHorarios.ConfiguracionHorarioRequest req =
                        JsonHorarios.parseConfiguracion(leerCuerpo(exchange), id);
                HorarioOperativo actualizado = servicioHorarios.actualizarHorario(
                        id,
                        req.tipoRecurso(),
                        req.recursoId(),
                        req.diaSemana(),
                        req.horaInicio(),
                        req.horaFin(),
                        req.duracionHuecoMinutos(),
                        req.activo(),
                        req.observaciones());
                auditar(
                        usuarioId,
                        true,
                        "Horario actualizado",
                        "ACTUALIZAR_HORARIO",
                        actualizado.getId());
                responderJson(exchange, 200, JsonHorarios.aJson(actualizado));
            }
            case "DELETE" -> {
                servicioHorarios.eliminarHorario(id);
                auditar(usuarioId, true, "Horario eliminado", "ELIMINAR_HORARIO", id);
                responderSinCuerpo(exchange, 204);
            }
            default -> responderJson(exchange, 405, JsonHorarios.errorJson("Método no permitido"));
        }
    }

    private void auditar(
            String usuarioId,
            boolean exito,
            String motivo,
            String operacion,
            String recursoId) {
        if (servicioAuditoria == null) {
            return;
        }
        servicioAuditoria.registrar(
                usuarioId == null ? "" : usuarioId,
                "",
                exito,
                motivo,
                ORIGEN,
                operacion,
                "HORARIO",
                recursoId == null ? "" : recursoId);
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String par : rawQuery.split("&")) {
            int idx = par.indexOf('=');
            if (idx > 0) {
                String clave = decodificar(par.substring(0, idx));
                String valor = decodificar(par.substring(idx + 1));
                if (!valor.isBlank()) {
                    params.put(clave, valor);
                }
            }
        }
        return params;
    }

    private static String decodificar(String valor) {
        return URLDecoder.decode(valor, StandardCharsets.UTF_8);
    }

    private static String leerCuerpo(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void responderJson(HttpExchange exchange, int codigo, String cuerpo)
            throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(codigo, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void responderSinCuerpo(HttpExchange exchange, int codigo) throws IOException {
        exchange.sendResponseHeaders(codigo, -1);
        exchange.close();
    }
}
