package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorEstadisticasGlobales.Autorizacion;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegracionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPacientesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPoliticasCitacionMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioProtocolosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioReportesUsoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPruebaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import es.uclm.esi.iso2.B101.servidor.seguridad.GestorContrasenas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasGlobales;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EstadisticasGlobalesHttpHandlerTest {
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);

    private HttpServer server;
    private URI baseUri;
    private HttpClient http;
    private RepositorioAuditoriaAccesoMemoria repoAuditoria;

    @BeforeEach
    void preparar() throws Exception {
        repoAuditoria = new RepositorioAuditoriaAccesoMemoria();
        ServicioAuditoria servicioAuditoria = new ServicioAuditoria(repoAuditoria, RELOJ);
        ServicioEstadisticasGlobales servicio = new ServicioEstadisticasGlobales(
                RepositorioUsuariosMemoria.conUsuariosPorDefecto(new GestorContrasenas()),
                new RepositorioPacientesMemoria(),
                new RepositorioCitasMemoria(),
                new RepositorioTiposPruebaMemoria(),
                new RepositorioProtocolosMemoria(),
                new RepositorioHorariosMemoria(),
                new RepositorioListaEsperaMemoria(new RepositorioPoliticasCitacionMemoria()),
                new RepositorioIntegracionesMemoria(),
                repoAuditoria,
                new RepositorioReportesUsoMemoria(),
                RELOJ);

        AutorizadorEstadisticasGlobales autorizador = cabecera -> {
            if (cabecera == null || cabecera.isBlank()) {
                return Autorizacion.noAutenticado("Token obligatorio");
            }
            if ("Bearer medico".equals(cabecera)) {
                return Autorizacion.denegada("USR-002", "Solo administrador");
            }
            if ("Bearer boom".equals(cabecera)) {
                throw new IllegalStateException("Fallo simulado");
            }
            return Autorizacion.permitida("USR-004");
        };

        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), 0), 0);
        EstadisticasGlobalesHttpHandler.registrarEn(server, servicio, autorizador, servicioAuditoria);
        server.start();
        baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void cerrar() {
        server.stop(0);
    }

    @Test
    void gestionaEstadisticasReportesYAutorizacionHttp() throws Exception {
        assertEquals(401, enviar("GET", "/api/estadisticas/globales", null, null).statusCode());
        assertEquals(403, enviar("GET", "/api/estadisticas/globales", "Bearer medico", null).statusCode());
        assertEquals(500, enviar("GET", "/api/estadisticas/globales", "Bearer boom", null).statusCode());

        HttpResponse<String> stats = enviar("GET", "/api/estadisticas/globales", "Bearer admin", null);
        assertEquals(200, stats.statusCode());
        assertTrue(stats.body().contains("\"totalUsuarios\":4"));
        assertTrue(stats.body().contains("\"totalCitas\":0"));

        String cuerpoValido = "{\"titulo\":\"Uso diciembre\",\"fechaDesde\":\"2026-12-10\","
                + "\"fechaHasta\":\"2026-12-11\",\"tipoRecursoFiltro\":\"ESTADISTICAS_GLOBALES\","
                + "\"operacionFiltro\":null,\"resultadoFiltro\":\"EXITO\"}";
        HttpResponse<String> creado = enviar("POST", "/api/estadisticas/reportes", "Bearer admin", cuerpoValido);
        assertEquals(201, creado.statusCode());
        assertTrue(creado.body().contains("\"id\":\"REP-0001\""));

        HttpResponse<String> lista = enviar("GET", "/api/estadisticas/reportes", "Bearer admin", null);
        assertEquals(200, lista.statusCode());
        assertTrue(lista.body().contains("REP-0001"));

        HttpResponse<String> uno = enviar("GET", "/api/estadisticas/reportes/REP-0001", "Bearer admin", null);
        assertEquals(200, uno.statusCode());
        assertTrue(uno.body().contains("Uso diciembre"));
    }

    @Test
    void rechazaRutasMetodosYCuerposInvalidos() throws Exception {
        assertEquals(404, enviar("GET", "/api/estadisticas/reportes/REP-9999", "Bearer admin", null).statusCode());
        assertEquals(404, enviar("GET", "/api/estadisticas/otra", "Bearer admin", null).statusCode());
        assertEquals(404, enviar("GET", "/api/estadisticas/reportes/%20", "Bearer admin", null).statusCode());
        assertEquals(404, enviar("GET", "/api/estadisticas/reportes/a/b", "Bearer admin", null).statusCode());

        HttpResponse<String> metodoGlobales = enviar("POST", "/api/estadisticas/globales", "Bearer admin", "{}");
        assertEquals(405, metodoGlobales.statusCode());
        assertEquals("GET", metodoGlobales.headers().firstValue("Allow").orElse(""));

        HttpResponse<String> metodoReportes = enviar("DELETE", "/api/estadisticas/reportes", "Bearer admin", null);
        assertEquals(405, metodoReportes.statusCode());
        assertEquals("GET, POST", metodoReportes.headers().firstValue("Allow").orElse(""));

        assertEquals(400, enviar("GET", "/api/estadisticas/globales?x=1", "Bearer admin", null).statusCode());
        assertEquals(400, enviar("POST", "/api/estadisticas/reportes", "Bearer admin", "").statusCode());
        assertEquals(400, enviar("POST", "/api/estadisticas/reportes", "Bearer admin", "[]").statusCode());
        assertEquals(400, enviar("POST", "/api/estadisticas/reportes", "Bearer admin",
                "{\"titulo\":\"X\",\"fechaDesde\":\"mal\",\"fechaHasta\":\"2026-12-11\"}").statusCode());
        assertEquals(400, enviar("POST", "/api/estadisticas/reportes", "Bearer admin",
                "{\"titulo\":\"X\",\"fechaDesde\":\"2026-12-10\",\"fechaHasta\":\"2026-12-11\",\"resultadoFiltro\":\"NO\"}")
                .statusCode());

        String gigante = "{\"titulo\":\"" + "A".repeat(17000) + "\"}";
        assertEquals(400, enviar("POST", "/api/estadisticas/reportes", "Bearer admin", gigante).statusCode());
        assertTrue(repoAuditoria.obtenerTodos().size() >= 10);
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String auth, String cuerpo)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(baseUri.resolve(ruta));
        if (auth != null) {
            builder.header("Authorization", auth);
        }
        if (cuerpo == null) {
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json; charset=UTF-8");
            builder.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
