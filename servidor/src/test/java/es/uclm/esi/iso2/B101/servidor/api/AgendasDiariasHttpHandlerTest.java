package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHorarios;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AgendasDiariasHttpHandlerTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-09T09:00:00Z"), ZoneOffset.UTC);
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");

    private HttpServer server;
    private URI base;
    private HttpClient http;
    private RepositorioAuditoriaAccesoMemoria auditoria;

    @BeforeEach
    void setUp() throws Exception {
        RepositorioHorariosMemoria horarios = new RepositorioHorariosMemoria();
        new ServicioHorarios(horarios).configurarHorario("H-1", TipoRecursoHorario.MEDICO, "medico-1",
                DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), 30, true, "");
        RepositorioCitasMemoria citas = new RepositorioCitasMemoria();
        citas.guardar(new Cita("cita-1", "paciente-1", "medico-1", "TAC", LocalDate.of(2026, 12, 14).atTime(9, 0), 30));
        ServicioAgendasDiarias servicio = new ServicioAgendasDiarias(
                horarios, citas, new RepositorioBloqueosAgendaMemoria(), RELOJ);
        auditoria = new RepositorioAuditoriaAccesoMemoria();
        AutorizadorAgendasDiarias autorizador = cabecera -> {
            if ("Bearer admision".equals(cabecera)) {
                return AutorizadorAgendasDiarias.Autorizacion.permitida("admision-1");
            }
            if ("Bearer medico".equals(cabecera)) {
                return AutorizadorAgendasDiarias.Autorizacion.denegada("medico-1", "Solo ADMISION");
            }
            if ("Bearer roto".equals(cabecera)) {
                throw new IllegalStateException("fallo inesperado");
            }
            return AutorizadorAgendasDiarias.Autorizacion.noAutenticado("Sesión requerida");
        };
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AgendasDiariasHttpHandler.registrarEn(server, servicio, autorizador,
                new ServicioAuditoria(auditoria, RELOJ));
        server.start();
        base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void exigeSesionYRolAdmisionYAuditaElRechazo() throws Exception {
        assertEquals(401, enviar("GET", "/api/agendas/diarias?medicoId=medico-1&fecha=2026-12-14", null, null)
                .statusCode());
        assertTrue(auditoria.obtenerTodos().isEmpty());

        assertEquals(403, enviar("GET", "/api/agendas/diarias?medicoId=medico-1&fecha=2026-12-14", "medico", null)
                .statusCode());
        RegistroAuditoriaAcceso registro = auditoria.obtenerTodos().get(0);
        assertFalse(registro.exito());
        assertEquals("ACCESO_AGENDA_DIARIA", registro.operacion());

        assertEquals(500, enviar("GET", "/api/agendas/diarias", "roto", null).statusCode());
    }

    @Test
    void consultaLaAgendaConSusEstados() throws Exception {
        HttpResponse<String> agenda = enviar(
                "GET", "/api/agendas/diarias?medicoId=medico-1&fecha=2026-12-14", "admision", null);
        assertEquals(200, agenda.statusCode());
        assertTrue(agenda.body().contains("\"totalHuecos\":4"));
        assertTrue(agenda.body().contains("\"ocupados\":1"));
        assertTrue(agenda.body().contains("\"estado\":\"OCUPADO\",\"citaId\":\"cita-1\""));
        assertTrue(operaciones().contains("CONSULTAR_AGENDA_DIARIA"));

        assertEquals(400, enviar("GET", "/api/agendas/diarias?medicoId=medico-1", "admision", null).statusCode());
        assertEquals(400, enviar("GET", "/api/agendas/diarias?fecha=2026-12-14&x", "admision", null).statusCode());
        assertEquals(400, enviar("GET", "/api/agendas/diarias", "admision", null).statusCode());
        assertEquals(400, enviar("GET", "/api/agendas/diarias?medicoId=medico-1&fecha=14-12-2026", "admision", null)
                .statusCode());
        assertEquals(405, enviar("POST", "/api/agendas/diarias", "admision", "{}").statusCode());
        assertEquals(404, enviar("GET", "/api/agendas/diarias/otra", "admision", null).statusCode());
    }

    @Test
    void bloqueaConsultaYAnulaUnaFranja() throws Exception {
        String cuerpo = "{\"medicoId\":\"medico-1\",\"fecha\":\"2026-12-14\",\"horaInicio\":\"08:00\","
                + "\"horaFin\":\"09:00\",\"motivo\":\"Reunión \\\"urgente\\\"\"}";
        HttpResponse<String> creado = enviar("POST", "/api/agendas/diarias/bloqueos", "admision", cuerpo);
        assertEquals(201, creado.statusCode());
        assertTrue(creado.body().contains("\"activo\":true"));
        assertTrue(creado.body().contains("\"creadoPor\":\"admision-1\""));
        assertTrue(creado.body().contains("Reunión \\\"urgente\\\""));
        String id = id(creado.body());

        assertEquals(200, enviar("GET", "/api/agendas/diarias/bloqueos/" + id, "admision", null).statusCode());
        assertEquals(409, enviar("POST", "/api/agendas/diarias/bloqueos", "admision", cuerpo).statusCode());

        HttpResponse<String> anulado = enviar(
                "POST", "/api/agendas/diarias/bloqueos/" + id + "/anulacion", "admision", "{}");
        assertEquals(200, anulado.statusCode());
        assertTrue(anulado.body().contains("\"activo\":false"));
        assertEquals(409, enviar("POST", "/api/agendas/diarias/bloqueos/" + id + "/anulacion", "admision", "{}")
                .statusCode());
        assertTrue(operaciones().containsAll(List.of("BLOQUEAR_FRANJA_AGENDA", "ANULAR_BLOQUEO_AGENDA")));
    }

    @Test
    void rechazaPeticionesDeBloqueoIncorrectas() throws Exception {
        assertEquals(400, enviar("POST", "/api/agendas/diarias/bloqueos", "admision", "no es json").statusCode());
        assertEquals(400, enviar("POST", "/api/agendas/diarias/bloqueos", "admision",
                "{\"medicoId\":\"medico-1\",\"fecha\":\"2026-12-14\",\"horaInicio\":\"8h\","
                        + "\"horaFin\":\"09:00\",\"motivo\":\"m\"}").statusCode());
        assertEquals(409, enviar("POST", "/api/agendas/diarias/bloqueos", "admision",
                "{\"medicoId\":\"medico-1\",\"fecha\":\"2026-12-14\",\"horaInicio\":\"09:00\","
                        + "\"horaFin\":\"09:30\",\"motivo\":\"m\"}").statusCode());
        assertEquals(405, enviar("GET", "/api/agendas/diarias/bloqueos", "admision", null).statusCode());
        assertEquals(405, enviar("PUT", "/api/agendas/diarias/bloqueos/BLQ-1", "admision", "{}").statusCode());
        assertEquals(405, enviar("GET", "/api/agendas/diarias/bloqueos/BLQ-1/anulacion", "admision", null)
                .statusCode());
        assertEquals(404, enviar("GET", "/api/agendas/diarias/bloqueos/BLQ-NO", "admision", null).statusCode());
        assertEquals(404, enviar("POST", "/api/agendas/diarias/bloqueos/a/b/anulacion", "admision", "{}")
                .statusCode());
        assertEquals(404, enviar("GET", "/api/agendas/diarias/bloqueos/%20", "admision", null).statusCode());
    }

    private List<String> operaciones() {
        return auditoria.obtenerTodos().stream().map(RegistroAuditoriaAcceso::operacion).toList();
    }

    private static String id(String json) {
        Matcher matcher = ID.matcher(json);
        assertTrue(matcher.find());
        return matcher.group(1);
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token, String cuerpo) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(base.resolve(ruta));
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        peticion.method(metodo, cuerpo == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
