package es.uclm.esi.iso2.B101.cliente.cu27;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.cliente.cu27.ClienteEstadisticasGlobalesHttp.ErrorEstadisticasClienteException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClienteEstadisticasGlobalesHttpTest {
    private HttpServer server;
    private URI baseUri;
    private final AtomicReference<String> ultimoCuerpo = new AtomicReference<>();
    private final AtomicReference<String> ultimoAuth = new AtomicReference<>();

    @BeforeEach
    void preparar() throws Exception {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 0), 0);
        server.createContext("/api/estadisticas/globales", exchange -> {
            ultimoAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String json = "{\"generadoEn\":\"2026-12-11T10:00:00Z\",\"totalUsuarios\":4,"
                    + "\"usuariosActivos\":4,\"usuariosPorRol\":{\"ADMINISTRADOR\":1,\"MEDICO\":1},"
                    + "\"totalPacientes\":2,\"pacientesActivos\":1,"
                    + "\"totalCitas\":3,\"citasPorEstado\":{\"PROGRAMADA\":2,\"CANCELADA\":1},"
                    + "\"totalTiposPrueba\":3,"
                    + "\"tiposPruebaActivos\":2,\"totalProtocolos\":1,\"protocolosActivos\":1,"
                    + "\"totalHorarios\":5,\"horariosActivos\":4,\"entradasListaEsperaPendientes\":2,"
                    + "\"totalIntegraciones\":1,\"integracionesActivas\":1,"
                    + "\"totalEventosAuditoria\":10,\"eventosExitosos\":8,\"eventosDenegados\":2,"
                    + "\"eventosPorOperacion\":{\"INICIAR_SESION\":6},"
                    + "\"eventosPorTipoRecurso\":{\"AUTENTICACION\":6}}";
            responder(exchange, 200, json);
        });
        server.createContext("/api/estadisticas/reportes", exchange -> {
            ultimoAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String ruta = exchange.getRequestURI().getPath();
            String reporte = "{\"id\":\"REP-0001\",\"titulo\":\"Uso Auth\",\"fechaDesde\":\"2026-12-01\","
                    + "\"fechaHasta\":\"2026-12-11\",\"tipoRecursoFiltro\":null,\"operacionFiltro\":\"LOGIN\","
                    + "\"resultadoFiltro\":\"TODOS\",\"generadoEn\":\"2026-12-11T10:00:00Z\","
                    + "\"generadoPor\":\"USR-004\",\"totalEventos\":5,\"eventosExitosos\":4,"
                    + "\"eventosDenegados\":1,\"usuariosUnicos\":2,"
                    + "\"eventosPorOperacion\":{\"LOGIN\":5},\"eventosPorTipoRecurso\":{\"AUTH\":5}}";
            if ("POST".equals(exchange.getRequestMethod())) {
                ultimoCuerpo.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                responder(exchange, 201, reporte);
            } else if ("/api/estadisticas/reportes/REP-9999".equals(ruta)) {
                responder(exchange, 404, "{\"error\":\"No existe\"}");
            } else if ("/api/estadisticas/reportes/REP-0001".equals(ruta)) {
                responder(exchange, 200, reporte);
            } else {
                responder(exchange, 200, "[" + reporte + "]");
            }
        });
        server.start();
        baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void cerrar() {
        server.stop(0);
    }

    @Test
    void deserializaEstadisticasYReportesCorrectamente() {
        try (ClienteEstadisticasGlobalesHttp cliente = new ClienteEstadisticasGlobalesHttp(baseUri)) {
            EstadisticasGlobalesCliente stats = cliente.obtenerEstadisticasGlobales("tok-1");
            assertEquals("Bearer tok-1", ultimoAuth.get());
            assertEquals(4, stats.totalUsuarios());
            assertEquals(3, stats.totalCitas());
            assertEquals(2, stats.citasPorEstado().get("PROGRAMADA"));
            assertEquals(2, stats.entradasListaEsperaPendientes());
            assertEquals(1, stats.usuariosPorRol().get("ADMINISTRADOR"));

            SolicitudReporteUsoCliente req = new SolicitudReporteUsoCliente(
                    "Uso Auth",
                    LocalDate.of(2026, 12, 1),
                    LocalDate.of(2026, 12, 11),
                    null,
                    "LOGIN",
                    null);
            ReporteUsoCliente creado = cliente.generarReporteUso("tok-1", req);
            assertTrue(ultimoCuerpo.get().contains("\"resultadoFiltro\":\"TODOS\""));
            assertEquals("REP-0001", creado.id());
            assertNull(creado.tipoRecursoFiltro());
            assertEquals("LOGIN", creado.operacionFiltro());
            assertEquals(5, creado.eventosPorOperacion().get("LOGIN"));

            List<ReporteUsoCliente> lista = cliente.listarReportesUso("tok-1");
            assertEquals(1, lista.size());
            assertEquals("REP-0001", cliente.obtenerReporteUso("tok-1", "REP-0001").id());

            ErrorEstadisticasClienteException noEncontrado = assertThrows(
                    ErrorEstadisticasClienteException.class,
                    () -> cliente.obtenerReporteUso("tok-1", "REP-9999"));
            assertEquals(404, noEncontrado.getCodigoHttp());
            assertEquals("No existe", noEncontrado.getMessage());
        }
    }

    @Test
    void validaParametrosYFalloDeConexion() {
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteEstadisticasGlobalesHttp(URI.create("ftp://localhost")));
        assertThrows(IllegalArgumentException.class, () -> new SolicitudReporteUsoCliente(
                " ", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), null, null, "TODOS"));

        try (ClienteEstadisticasGlobalesHttp offline =
                new ClienteEstadisticasGlobalesHttp(URI.create("http://127.0.0.1:1"))) {
            assertThrows(IllegalArgumentException.class, () -> offline.obtenerReporteUso("tok", " "));
            assertThrows(NullPointerException.class, () -> offline.generarReporteUso("tok", null));
            ErrorEstadisticasClienteException error = assertThrows(
                    ErrorEstadisticasClienteException.class,
                    () -> offline.obtenerEstadisticasGlobales("tok"));
            assertEquals(0, error.getCodigoHttp());
        }
    }

    private static void responder(com.sun.net.httpserver.HttpExchange exchange, int estado, String json)
            throws java.io.IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
        exchange.close();
    }
}
