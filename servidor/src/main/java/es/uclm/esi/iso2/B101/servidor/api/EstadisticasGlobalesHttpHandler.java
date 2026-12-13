package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorEstadisticasGlobales.Autorizacion;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadisticasGlobales;
import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasGlobales;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Controlador HTTP de estadísticas globales y reportes de uso (CU27 / RF27).
 *
 * <ul>
 *   <li>{@code GET /api/estadisticas/globales}: consulta las estadísticas globales en vivo.</li>
 *   <li>{@code POST /api/estadisticas/reportes}: genera y guarda un nuevo reporte de uso.</li>
 *   <li>{@code GET /api/estadisticas/reportes}: lista todos los reportes generados.</li>
 *   <li>{@code GET /api/estadisticas/reportes/{id}}: consulta un reporte por identificador.</li>
 * </ul>
 */
public final class EstadisticasGlobalesHttpHandler implements HttpHandler {
    static final String RUTA_BASE = "/api/estadisticas";
    static final String RUTA_GLOBALES = RUTA_BASE + "/globales";
    static final String RUTA_REPORTES = RUTA_BASE + "/reportes";
    private static final String TIPO_RECURSO_ESTADISTICAS = "ESTADISTICAS_GLOBALES";
    private static final String TIPO_RECURSO_REPORTE = "REPORTE_USO";
    private static final int MAX_CUERPO = 16 * 1024;

    private final ServicioEstadisticasGlobales servicio;
    private final AutorizadorEstadisticasGlobales autorizador;
    private final ServicioAuditoria servicioAuditoria;

    public EstadisticasGlobalesHttpHandler(
            ServicioEstadisticasGlobales servicio,
            AutorizadorEstadisticasGlobales autorizador,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.servicioAuditoria = Objects.requireNonNull(
                servicioAuditoria, "servicioAuditoria no puede ser nulo");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioEstadisticasGlobales servicio,
            AutorizadorEstadisticasGlobales autorizador,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(
                        RUTA_BASE,
                        new EstadisticasGlobalesHttpHandler(servicio, autorizador, servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        String metodo = intercambio.getRequestMethod();
        String ruta = intercambio.getRequestURI().getPath();
        try {
            Autorizacion autorizacion = autorizador.autorizar(
                    intercambio.getRequestHeaders().getFirst("Authorization"));
            if (!autorizacion.autenticado()) {
                responder(intercambio, 401, EstadisticasGlobalesJsonMapper.error(autorizacion.motivo()));
                return;
            }
            if (!autorizacion.permitida()) {
                auditar(autorizacion.usuarioId(), false, autorizacion.motivo(),
                        "ACCESO_ESTADISTICAS_GLOBALES", TIPO_RECURSO_ESTADISTICAS, ruta);
                responder(intercambio, 403, EstadisticasGlobalesJsonMapper.error(autorizacion.motivo()));
                return;
            }
            String usuarioId = autorizacion.usuarioId();
            try {
                enrutar(intercambio, metodo, ruta, usuarioId);
            } catch (MetodoNoPermitido ex) {
                responder(intercambio, 405, EstadisticasGlobalesJsonMapper.error(ex.getMessage()));
            } catch (IllegalArgumentException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta,
                        TIPO_RECURSO_REPORTE, ruta);
                responder(intercambio, 400, EstadisticasGlobalesJsonMapper.error(ex.getMessage()));
            } catch (NoSuchElementException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta,
                        TIPO_RECURSO_REPORTE, ruta);
                responder(intercambio, 404, EstadisticasGlobalesJsonMapper.error(ex.getMessage()));
            }
        } catch (RuntimeException ex) {
            responder(intercambio, 500, EstadisticasGlobalesJsonMapper.error("Error interno"));
        } finally {
            intercambio.close();
        }
    }

    private void enrutar(HttpExchange intercambio, String metodo, String ruta, String usuarioId)
            throws IOException {
        if (RUTA_GLOBALES.equals(ruta)) {
            exigirSinConsulta(intercambio);
            exigirMetodo(intercambio, metodo, "GET");
            EstadisticasGlobales estadisticas = servicio.generarEstadisticasGlobales();
            auditar(usuarioId, true, "Estadísticas globales generadas",
                    "CONSULTAR_ESTADISTICAS_GLOBALES", TIPO_RECURSO_ESTADISTICAS, "GLOBAL");
            responder(intercambio, 200, EstadisticasGlobalesJsonMapper.estadisticas(estadisticas));
            return;
        }
        if (RUTA_REPORTES.equals(ruta)) {
            exigirSinConsulta(intercambio);
            if ("GET".equals(metodo)) {
                List<ReporteUso> reportes = servicio.listarReportesUso();
                auditar(usuarioId, true, "Reportes de uso listados",
                        "LISTAR_REPORTES_USO", TIPO_RECURSO_REPORTE, "TODOS");
                responder(intercambio, 200, EstadisticasGlobalesJsonMapper.listaReportes(reportes));
            } else if ("POST".equals(metodo)) {
                crearReporte(intercambio, usuarioId);
            } else {
                throw new MetodoNoPermitido(intercambio, "GET, POST");
            }
            return;
        }
        if (ruta.startsWith(RUTA_REPORTES + "/")) {
            exigirSinConsulta(intercambio);
            exigirMetodo(intercambio, metodo, "GET");
            String id = identificador(ruta.substring(RUTA_REPORTES.length() + 1));
            ReporteUso reporte = servicio.obtenerReporteUso(id);
            auditar(usuarioId, true, "Reporte de uso consultado",
                    "CONSULTAR_REPORTE_USO", TIPO_RECURSO_REPORTE, reporte.getId());
            responder(intercambio, 200, EstadisticasGlobalesJsonMapper.reporte(reporte));
            return;
        }
        throw new NoSuchElementException("Ruta no encontrada");
    }

    private void crearReporte(HttpExchange intercambio, String usuarioId) throws IOException {
        EstadisticasGlobalesJsonMapper.SolicitudReporteUso solicitud =
                EstadisticasGlobalesJsonMapper.parseSolicitudReporte(leerCuerpo(intercambio));
        ReporteUso creado = servicio.generarReporteUso(
                solicitud.titulo(),
                solicitud.fechaDesde(),
                solicitud.fechaHasta(),
                solicitud.tipoRecursoFiltro(),
                solicitud.operacionFiltro(),
                solicitud.resultadoFiltro(),
                usuarioId);
        auditar(usuarioId, true, "Reporte de uso generado",
                "GENERAR_REPORTE_USO", TIPO_RECURSO_REPORTE, creado.getId());
        responder(intercambio, 201, EstadisticasGlobalesJsonMapper.reporte(creado));
    }

    private static void exigirMetodo(HttpExchange intercambio, String metodo, String esperado) {
        if (!esperado.equals(metodo)) {
            throw new MetodoNoPermitido(intercambio, esperado);
        }
    }

    private static void exigirSinConsulta(HttpExchange intercambio) {
        if (intercambio.getRequestURI().getRawQuery() != null) {
            throw new IllegalArgumentException("Esta ruta no admite parámetros de consulta");
        }
    }

    private static String identificador(String crudo) {
        String id = URLDecoder.decode(crudo, StandardCharsets.UTF_8);
        if (id.isBlank() || id.contains("/")) {
            throw new NoSuchElementException("Ruta no encontrada");
        }
        return id;
    }

    private void auditar(
            String usuarioId,
            boolean exito,
            String motivo,
            String operacion,
            String tipoRecurso,
            String recursoId) {
        servicioAuditoria.registrar(
                usuarioId == null ? "" : usuarioId,
                "",
                exito,
                motivo == null ? "" : motivo,
                RUTA_BASE,
                operacion,
                tipoRecurso,
                recursoId == null ? "" : recursoId);
    }

    private static String leerCuerpo(HttpExchange intercambio) throws IOException {
        try (InputStream entrada = intercambio.getRequestBody()) {
            byte[] datos = entrada.readNBytes(MAX_CUERPO + 1);
            if (datos.length > MAX_CUERPO) {
                throw new IllegalArgumentException("El cuerpo supera el tamaño permitido");
            }
            return new String(datos, StandardCharsets.UTF_8);
        }
    }

    private static void responder(HttpExchange intercambio, int estado, String json) throws IOException {
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        try (OutputStream salida = intercambio.getResponseBody()) {
            salida.write(cuerpo);
        }
    }

    private static final class MetodoNoPermitido extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private MetodoNoPermitido(HttpExchange intercambio, String permitidos) {
            super("Método no permitido");
            intercambio.getResponseHeaders().set("Allow", permitidos);
        }
    }
}
