package es.uclm.esi.iso2.B101.cliente.cu16;

import static org.junit.jupiter.api.Assertions.*;

import es.uclm.esi.iso2.B101.cliente.comunicacion.JsonClienteUtil;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.JsonUtil;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GestionCitasIntegracionTest {
    private ServidorHTTP servidor;
    private RepositorioCitasMemoria repositorioCitas;
    private HttpClient clienteHttp;
    private String urlBase;

    @BeforeEach
    void preparar() throws Exception {
        Clock reloj = Clock.fixed(
                Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
        repositorioCitas = new RepositorioCitasMemoria();
        servidor = AplicacionServidor.crearServidor(
                0, reloj, repositorioCitas);
        servidor.iniciar();
        urlBase = "http://127.0.0.1:" + servidor.getPuerto();
        clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        configurarHorarioMedico("THURSDAY");
        configurarHorarioMedico("FRIDAY");
    }

    @AfterEach
    void cerrar() {
        if (clienteHttp != null) {
            clienteHttp.close();
        }
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void asignaReprogramaYCancelaUnaCitaUsandoElServidorReal()
            throws Exception {
        String token = iniciarSesion("admision1", "admision123");

        try (var cliente = new ClienteGestionCitasHttp(urlBase, token)) {
            var asignacion = cliente.asignarCita(
                    "paciente-1",
                    "medico-1",
                    "TAC",
                    LocalDateTime.of(2026, 12, 10, 10, 0),
                    30);

            assertEquals(201, asignacion.codigoHttp());
            assertTrue(asignacion.esExito());
            Map<String, String> citaCreada =
                    JsonClienteUtil.parsearObjetoPlano(
                            asignacion.cuerpoJson());
            String citaId = citaCreada.get("id");
            assertNotNull(citaId);
            assertEquals("PROGRAMADA", citaCreada.get("estado"));

            Cita persistida = buscarCita(citaId);
            assertEquals("paciente-1", persistida.getPacienteId());
            assertEquals("medico-1", persistida.getMedicoId());
            assertEquals("TAC", persistida.getTipoPrueba());
            assertEquals(30, persistida.getDuracionMinutos().orElseThrow());
            assertEquals(
                    LocalDateTime.of(2026, 12, 10, 10, 0),
                    persistida.getFechaHora());

            var reprogramacion = cliente.reprogramarCita(
                    citaId, LocalDateTime.of(2026, 12, 11, 12, 30));

            assertEquals(200, reprogramacion.codigoHttp());
            assertEquals(
                    "2026-12-11T12:30",
                    JsonClienteUtil.parsearObjetoPlano(
                            reprogramacion.cuerpoJson()).get("fechaHora"));
            persistida = buscarCita(citaId);
            assertEquals(
                    LocalDateTime.of(2026, 12, 11, 12, 30),
                    persistida.getFechaHora());
            assertEquals("PROGRAMADA", persistida.getEstado().name());

            var cancelacion = cliente.cancelarCita(citaId);

            assertEquals(200, cancelacion.codigoHttp());
            assertEquals(
                    "CANCELADA",
                    JsonClienteUtil.parsearObjetoPlano(
                            cancelacion.cuerpoJson()).get("estado"));
            assertEquals("CANCELADA", buscarCita(citaId).getEstado().name());
        }
    }

    @Test
    void exigeAutenticacionYRolAdmision() throws Exception {
        try (var sinValidez = new ClienteGestionCitasHttp(
                urlBase, "token-inexistente")) {
            assertEquals(
                    401,
                    sinValidez.cancelarCita("cita-inexistente").codigoHttp());
        }

        String tokenPaciente = iniciarSesion("paciente1", "paciente123");
        try (var clientePaciente = new ClienteGestionCitasHttp(
                urlBase, tokenPaciente)) {
            assertEquals(
                    403,
                    clientePaciente.asignarCita(
                            "paciente-1",
                            "medico-1",
                            "TAC",
                            LocalDateTime.of(2026, 12, 10, 10, 0),
                            30).codigoHttp());
        }
        assertTrue(repositorioCitas.buscarPorMedicoId("medico-1").isEmpty());
    }

    private Cita buscarCita(String citaId) {
        return repositorioCitas.buscarPorMedicoId("medico-1").stream()
                .filter(cita -> cita.getId().equals(citaId))
                .findFirst()
                .orElseThrow();
    }

    private void configurarHorarioMedico(String dia) throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String id = "H-CU16-" + dia;
        String cuerpo = JsonUtil.aJson(Map.of(
                "id", id,
                "tipoRecurso", "MEDICO",
                "recursoId", "medico-1",
                "diaSemana", dia,
                "horaInicio", "08:00",
                "horaFin", "18:00",
                "duracionHuecoMinutos", 30,
                "activo", true,
                "observaciones", "Horario integración CU16"));
        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + "/api/horarios"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + tokenAdmin)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        cuerpo, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> respuesta = clienteHttp.send(
                peticion, HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8));
        assertEquals(201, respuesta.statusCode());
    }

    private String iniciarSesion(String usuario, String contrasena)
            throws Exception {
        String cuerpo = JsonUtil.aJson(Map.of(
                "username", usuario,
                "password", contrasena));
        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + "/api/auth/login"))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        cuerpo, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> respuesta = clienteHttp.send(
                peticion, HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8));
        assertEquals(200, respuesta.statusCode());
        String token = JsonUtil.parsearObjetoPlano(
                respuesta.body()).get("token");
        assertNotNull(token);
        assertFalse(token.isBlank());
        return token;
    }
}
