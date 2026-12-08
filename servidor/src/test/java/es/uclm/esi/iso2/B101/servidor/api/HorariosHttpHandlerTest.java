package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHorarios;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HorariosHttpHandlerTest {
    private HttpServer server;
    private URI baseUri;
    private HttpClient client;
    private RepositorioAuditoriaAccesoMemoria repositorioAuditoria;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ServicioHorarios servicioHorarios =
                new ServicioHorarios(new RepositorioHorariosMemoria());
        repositorioAuditoria = new RepositorioAuditoriaAccesoMemoria();
        ServicioAuditoria servicioAuditoria =
                new ServicioAuditoria(repositorioAuditoria, Clock.systemUTC());
        AutorizadorHorarios autorizador = token -> {
            if ("Bearer admin-token".equals(token)) {
                return AutorizadorHorarios.Autorizacion.permitida("admin-1", Rol.ADMINISTRADOR);
            }
            if ("Bearer medico-token".equals(token)) {
                return AutorizadorHorarios.Autorizacion.denegada(
                        "med-1", "Solo ADMINISTRADOR puede configurar horarios");
            }
            return AutorizadorHorarios.Autorizacion.noAutenticado("Token requerido");
        };
        HorariosHttpHandler.registrarEn(
                server, servicioHorarios, autorizador, servicioAuditoria);
        server.start();
        baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void aplicaSeguridadCrudYAuditoria() throws Exception {
        HttpResponse<String> sinAuth = enviar("GET", "/api/horarios", null, null);
        assertEquals(401, sinAuth.statusCode());

        HttpResponse<String> denegado = enviar("POST", "/api/horarios", "medico-token", "{}");
        assertEquals(403, denegado.statusCode());
        assertEquals(1, repositorioAuditoria.obtenerTodos().size());
        assertEquals(false, repositorioAuditoria.obtenerTodos().get(0).exito());

        String payloadCrear = """
                {
                  "id": "H-RM-1",
                  "tipoRecurso": "SALA",
                  "recursoId": "sala-rm-1",
                  "diaSemana": "MONDAY",
                  "horaInicio": "08:00",
                  "horaFin": "14:00",
                  "duracionHuecoMinutos": 30,
                  "activo": true,
                  "observaciones": "Mañana RM"
                }
                """;
        HttpResponse<String> creado = enviar("POST", "/api/horarios", "admin-token", payloadCrear);
        assertEquals(201, creado.statusCode());
        assertTrue(creado.body().contains("\"id\":\"H-RM-1\""));

        HttpResponse<String> solapado = enviar(
                "POST",
                "/api/horarios",
                "admin-token",
                payloadCrear.replace("\"H-RM-1\"", "\"H-RM-2\""));
        assertEquals(409, solapado.statusCode());

        HttpResponse<String> obtenido = enviar("GET", "/api/horarios/H-RM-1", "admin-token", null);
        assertEquals(200, obtenido.statusCode());

        HttpResponse<String> listado = enviar(
                "GET", "/api/horarios?tipoRecurso=SALA&soloActivos=true", "admin-token", null);
        assertEquals(200, listado.statusCode());
        assertTrue(listado.body().contains("\"H-RM-1\""));

        HttpResponse<String> desactivado = enviar(
                "PATCH", "/api/horarios/H-RM-1/estado", "admin-token", "{\"activo\":false}");
        assertEquals(200, desactivado.statusCode());
        assertTrue(desactivado.body().contains("\"activo\":false"));

        HttpResponse<String> actualizado = enviar(
                "PUT",
                "/api/horarios/H-RM-1",
                "admin-token",
                """
                {
                  "tipoRecurso": "SALA",
                  "recursoId": "sala-rm-1",
                  "diaSemana": "TUESDAY",
                  "horaInicio": "09:00",
                  "horaFin": "13:00",
                  "duracionHuecoMinutos": 20,
                  "activo": true,
                  "observaciones": "Actualizado"
                }
                """);
        assertEquals(200, actualizado.statusCode());
        assertTrue(actualizado.body().contains("\"diaSemana\":\"TUESDAY\""));

        HttpResponse<String> metodoNoValido = enviar("DELETE", "/api/horarios", "admin-token", null);
        assertEquals(405, metodoNoValido.statusCode());

        HttpResponse<String> eliminado = enviar("DELETE", "/api/horarios/H-RM-1", "admin-token", null);
        assertEquals(204, eliminado.statusCode());

        HttpResponse<String> inexistente = enviar("GET", "/api/horarios/H-RM-1", "admin-token", null);
        assertEquals(404, inexistente.statusCode());

        assertTrue(repositorioAuditoria.obtenerTodos().stream().anyMatch(e -> "CREAR_HORARIO".equals(e.operacion())));
        assertTrue(repositorioAuditoria.obtenerTodos().stream().anyMatch(e -> "ELIMINAR_HORARIO".equals(e.operacion())));
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token, String cuerpo)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(baseUri.resolve(ruta));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (cuerpo != null) {
            builder.header("Content-Type", "application/json; charset=UTF-8");
            builder.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        } else {
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
