package es.uclm.esi.iso2.B101.cliente.cu22;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.cu22.ClienteHorariosHttp.ErrorHorariosClienteException;
import es.uclm.esi.iso2.B101.cliente.cu22.ClienteHorariosHttp.HorarioCliente;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HorariosIntegracionTest {
    private static final Pattern TOKEN_PATTERN =
            Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    private ServidorHTTP servidor;
    private URI baseUri;
    private HttpClient http;

    @BeforeEach
    void setUp() throws Exception {
        servidor = AplicacionServidor.crearServidor(0);
        servidor.iniciar();
        baseUri = URI.create("http://127.0.0.1:" + servidor.getPuerto());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void integraLoginRealRolesSolapamientoLogoutYAuditoria() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenMedico = iniciarSesion("medico1", "medico123");
        String tokenAdmision = iniciarSesion("admision1", "admision123");

        try (ClienteHorariosHttp clienteAdmin = new ClienteHorariosHttp(baseUri).conToken(tokenAdmin);
                ClienteHorariosHttp clienteMedico = new ClienteHorariosHttp(baseUri).conToken(tokenMedico);
                ClienteHorariosHttp clienteAdmision = new ClienteHorariosHttp(baseUri).conToken(tokenAdmision)) {

            ErrorHorariosClienteException medicoDenegado = assertThrows(
                    ErrorHorariosClienteException.class,
                    () -> clienteMedico.listarHorarios(null, null, null));
            assertEquals(403, medicoDenegado.getStatusCode());

            ErrorHorariosClienteException admisionDenegado = assertThrows(
                    ErrorHorariosClienteException.class,
                    () -> clienteAdmision.crearHorario(
                            "H-DEN",
                            "SALA",
                            "sala-1",
                            "MONDAY",
                            "08:00",
                            "12:00",
                            20,
                            true,
                            ""));
            assertEquals(403, admisionDenegado.getStatusCode());

            HorarioCliente creado = clienteAdmin.crearHorario(
                    "H-INT-1",
                    "MEDICO",
                    "medico-1",
                    "MONDAY",
                    "08:00",
                    "14:00",
                    30,
                    true,
                    "Agenda lunes");
            assertEquals("H-INT-1", creado.id());

            ErrorHorariosClienteException solapado = assertThrows(
                    ErrorHorariosClienteException.class,
                    () -> clienteAdmin.crearHorario(
                            "H-INT-2",
                            "MEDICO",
                            "medico-1",
                            "MONDAY",
                            "13:00",
                            "16:00",
                            30,
                            true,
                            "Solapado"));
            assertEquals(409, solapado.getStatusCode());

            List<HorarioCliente> activos = clienteAdmin.listarHorarios("MEDICO", "medico-1", true);
            assertEquals(1, activos.size());

            HttpResponse<String> auditoria = consultarAuditoria(tokenAdmin);
            assertEquals(200, auditoria.statusCode());
            assertTrue(auditoria.body().contains("CREAR_HORARIO"));
            assertTrue(auditoria.body().contains("H-INT-1"));

            cerrarSesion(tokenAdmin);
            ErrorHorariosClienteException trasLogout = assertThrows(
                    ErrorHorariosClienteException.class,
                    () -> clienteAdmin.listarHorarios(null, null, null));
            assertEquals(401, trasLogout.getStatusCode());
        }
    }

    private String iniciarSesion(String username, String password) throws Exception {
        String cuerpo = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(baseUri.resolve("/api/auth/login"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        Matcher matcher = TOKEN_PATTERN.matcher(resp.body());
        assertTrue(matcher.find(), "Debe devolver un token en el login");
        return matcher.group(1);
    }

    private void cerrarSesion(String token) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(baseUri.resolve("/api/auth/logout"))
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
    }

    private HttpResponse<String> consultarAuditoria(String tokenAdmin) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(baseUri.resolve("/api/auditoria"))
                .header("Authorization", "Bearer " + tokenAdmin)
                .GET()
                .build();
        return http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
