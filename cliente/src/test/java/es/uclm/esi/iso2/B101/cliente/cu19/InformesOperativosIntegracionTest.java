package es.uclm.esi.iso2.B101.cliente.cu19;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * Prueba de integración cliente-servidor de CU19 (CP-CU19-65): servidor real, inicio de
 * sesión real y horario creado con CU22.
 */
class InformesOperativosIntegracionTest {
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
        http.close();
        servidor.detener();
    }

    @Test
    void cpCu19_65_admisionGeneraElInformeConLaAgendaDeCu22YQuedaAuditado() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenAdmision = iniciarSesion("admision1", "admision123");
        String tokenMedico = iniciarSesion("medico1", "medico123");
        LocalDate lunes = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String url = base.toString();

        try (ClienteHorariosHttp horarios = new ClienteHorariosHttp(base).conToken(tokenAdmin);
                ClienteInformesOperativosHttp admision = new ClienteInformesOperativosHttp(url, tokenAdmision);
                ClienteInformesOperativosHttp medico = new ClienteInformesOperativosHttp(url, tokenMedico)) {
            horarios.crearHorario("H-CU19", "MEDICO", "medico-cu19", "MONDAY", "08:00", "10:00", 30, true, "");

            var informe = admision.generar(lunes, lunes);
            assertEquals(200, informe.codigoHttp());
            assertTrue(informe.cuerpoJson().contains("\"medicoId\":\"medico-cu19\",\"huecosLibres\":4,"
                    + "\"huecosOcupados\":0,\"huecosBloqueados\":0,\"porcentajeOcupacion\":0.00"));
            assertTrue(informe.cuerpoJson().contains("\"tiemposEspera\":{"));
            assertTrue(informe.cuerpoJson().contains("\"cancelaciones\":{"));

            assertEquals(403, medico.generar(lunes, lunes).codigoHttp());
            assertEquals(400, admision.generar(lunes, lunes.plusDays(92)).codigoHttp());

            String auditoria = get("/api/auditoria", tokenAdmin);
            assertTrue(auditoria.contains("GENERAR_INFORME_OPERATIVO"));
            assertTrue(auditoria.contains(lunes + "/" + lunes));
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
