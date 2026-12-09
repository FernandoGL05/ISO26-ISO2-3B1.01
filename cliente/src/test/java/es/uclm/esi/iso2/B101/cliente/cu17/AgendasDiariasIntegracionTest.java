package es.uclm.esi.iso2.B101.cliente.cu17;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.AgendaCliente;
import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.BloqueoCliente;
import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.ErrorAgendasClienteException;
import es.uclm.esi.iso2.B101.cliente.cu22.ClienteHorariosHttp;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integración cliente-servidor de CU17 con el servidor real: login común (CU01),
 * horarios configurados en CU22, control de rol y auditoría (CU25).
 */
class AgendasDiariasIntegracionTest {
    private static final Pattern TOKEN = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    private ServidorHTTP servidor;
    private URI base;
    private HttpClient http;

    @BeforeEach
    void setUp() throws Exception {
        servidor = AplicacionServidor.crearServidor(0);
        servidor.iniciar();
        base = URI.create("http://127.0.0.1:" + servidor.getPuerto());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        servidor.detener();
    }

    @Test
    void admisionGestionaLaAgendaGeneradaConLosHorariosDeCu22() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenAdmision = iniciarSesion("admision1", "admision123");
        String tokenMedico = iniciarSesion("medico1", "medico123");
        String lunes = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).toString();

        try (ClienteHorariosHttp horarios = new ClienteHorariosHttp(base).conToken(tokenAdmin);
                ClienteAgendasDiariasHttp admision = new ClienteAgendasDiariasHttp(base).conToken(tokenAdmision);
                ClienteAgendasDiariasHttp medico = new ClienteAgendasDiariasHttp(base).conToken(tokenMedico)) {
            horarios.crearHorario("H-CU17", "MEDICO", "medico-cu17", "MONDAY", "08:00", "10:00", 30, true, "");

            AgendaCliente agenda = admision.consultarAgenda("medico-cu17", lunes);
            assertEquals(4, agenda.contar("LIBRE"));

            BloqueoCliente bloqueo = admision.bloquearFranja("medico-cu17", lunes, "08:00", "09:00", "Formación");
            assertEquals(2, admision.consultarAgenda("medico-cu17", lunes).contar("BLOQUEADO"));

            assertEquals(403, assertThrows(ErrorAgendasClienteException.class,
                    () -> medico.consultarAgenda("medico-cu17", lunes)).getCodigoHttp());

            assertFalse(admision.anularBloqueo(bloqueo.id()).activo());
            assertEquals(4, admision.consultarAgenda("medico-cu17", lunes).contar("LIBRE"));

            String auditoria = get("/api/auditoria", tokenAdmin);
            assertTrue(auditoria.contains("BLOQUEAR_FRANJA_AGENDA"));
            assertTrue(auditoria.contains("ANULAR_BLOQUEO_AGENDA"));
            assertTrue(auditoria.contains(bloqueo.id()));
        }
    }

    private String iniciarSesion(String usuario, String clave) throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(base.resolve("/api/auth/login"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + usuario + "\",\"password\":\"" + clave + "\"}", StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
        Matcher matcher = TOKEN.matcher(respuesta.body());
        assertTrue(matcher.find());
        return matcher.group(1);
    }

    private String get(String ruta, String token) throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(base.resolve(ruta))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
        return respuesta.body();
    }
}
