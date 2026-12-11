package es.uclm.esi.iso2.B101.cliente.cu26;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.cu26.ClienteIntegracionesHttp.ErrorIntegracionesClienteException;
import es.uclm.esi.iso2.B101.cliente.cu26.ClienteIntegracionesHttp.IntegracionCliente;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integración cliente-servidor de CU26 con el servidor real: login común (CU01),
 * control del rol ADMINISTRADOR y auditoría (CU25).
 */
class IntegracionesIntegracionTest {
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
    void elAdministradorConfiguraLasIntegracionesYElMedicoNoPuede() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenMedico = iniciarSesion("medico1", "medico123");

        try (ClienteIntegracionesHttp admin = new ClienteIntegracionesHttp(base).conToken(tokenAdmin);
                ClienteIntegracionesHttp medico = new ClienteIntegracionesHttp(base).conToken(tokenMedico);
                ClienteIntegracionesHttp anonimo = new ClienteIntegracionesHttp(base)) {
            IntegracionCliente pacs = admin.crear(
                    "PACS Hospital General", "RIS_PACS", "DICOM", "https://pacs.sescam.es/dicomweb", 30);
            assertFalse(pacs.activa());
            assertEquals(1, pacs.version());

            IntegracionCliente respaldo = admin.crear(
                    "PACS Respaldo", "RIS_PACS", "HL7", "https://pacs2.sescam.es/hl7", 20);
            assertTrue(admin.activar(pacs.id()).activa());
            assertEquals(409, assertThrows(ErrorIntegracionesClienteException.class,
                    () -> admin.activar(respaldo.id())).getCodigoHttp());

            IntegracionCliente modificada = admin.modificar(
                    pacs.id(), "PACS HGT", "HL7", "https://pacs.sescam.es/hl7", 45);
            assertEquals("HL7", modificada.protocolo());
            assertEquals(45, modificada.timeoutSegundos());
            assertEquals(3, modificada.version());
            assertEquals("PACS HGT", admin.consultar(pacs.id()).nombre());

            assertEquals(2, admin.listar("RIS_PACS").size());
            assertEquals(0, admin.listar("SSO").size());
            assertEquals(2, admin.listar(null).size());

            assertFalse(admin.desactivar(pacs.id()).activa());
            assertTrue(admin.activar(respaldo.id()).activa());

            assertEquals(400, assertThrows(ErrorIntegracionesClienteException.class,
                    () -> admin.crear("SSO mal", "SSO", "HL7", "https://sso.sescam.es", 30)).getCodigoHttp());
            assertEquals(404, assertThrows(ErrorIntegracionesClienteException.class,
                    () -> admin.consultar("no-existe")).getCodigoHttp());
            assertEquals(403, assertThrows(ErrorIntegracionesClienteException.class,
                    () -> medico.listar(null)).getCodigoHttp());
            assertEquals(401, assertThrows(ErrorIntegracionesClienteException.class,
                    () -> anonimo.listar(null)).getCodigoHttp());

            String auditoria = get("/api/auditoria", tokenAdmin);
            assertTrue(auditoria.contains("CREAR_INTEGRACION"));
            assertTrue(auditoria.contains("ACTIVAR_INTEGRACION"));
            assertTrue(auditoria.contains("ACCESO_INTEGRACIONES"));
            assertTrue(auditoria.contains(pacs.id()));
        }
    }

    @Test
    void validaLosParametrosYAvisaSiNoHayConexion() {
        try (ClienteIntegracionesHttp cliente = new ClienteIntegracionesHttp(URI.create("http://127.0.0.1:1"))) {
            assertThrows(IllegalArgumentException.class, () -> cliente.consultar(" "));
            assertThrows(IllegalArgumentException.class, () -> cliente.listar(""));
            ErrorIntegracionesClienteException error = assertThrows(ErrorIntegracionesClienteException.class,
                    () -> cliente.listar(null));
            assertEquals(0, error.getCodigoHttp());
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
