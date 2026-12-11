package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegracionesMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioIntegraciones;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IntegracionesHttpHandlerTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);
    private static final Pattern ID = Pattern.compile("\"id\":\"([^\"]+)\"");
    private static final String PACS = "{\"nombre\":\"PACS Hospital General\",\"sistema\":\"RIS_PACS\","
            + "\"protocolo\":\"DICOM\",\"urlEndpoint\":\"https://pacs.sescam.es/dicomweb\",\"timeoutSegundos\":30}";

    private HttpServer server;
    private URI base;
    private HttpClient http;
    private RepositorioAuditoriaAccesoMemoria auditoria;

    @BeforeEach
    void setUp() throws Exception {
        auditoria = new RepositorioAuditoriaAccesoMemoria();
        AutorizadorIntegraciones autorizador = cabecera -> {
            if ("Bearer admin".equals(cabecera)) {
                return AutorizadorIntegraciones.Autorizacion.permitida("admin-1");
            }
            if ("Bearer medico".equals(cabecera)) {
                return AutorizadorIntegraciones.Autorizacion.denegada("medico-1", "Solo ADMINISTRADOR");
            }
            if ("Bearer roto".equals(cabecera)) {
                throw new IllegalStateException("fallo inesperado");
            }
            return AutorizadorIntegraciones.Autorizacion.noAutenticado("Sesión requerida");
        };
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        IntegracionesHttpHandler.registrarEn(server,
                new ServicioIntegraciones(new RepositorioIntegracionesMemoria(), RELOJ),
                autorizador, new ServicioAuditoria(auditoria, RELOJ));
        server.start();
        base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void exigeSesionYRolAdministradorYAuditaElRechazo() throws Exception {
        assertEquals(401, enviar("GET", "/api/integraciones", null, null).statusCode());
        assertTrue(auditoria.obtenerTodos().isEmpty());

        assertEquals(403, enviar("POST", "/api/integraciones", "medico", PACS).statusCode());
        RegistroAuditoriaAcceso registro = auditoria.obtenerTodos().get(0);
        assertFalse(registro.exito());
        assertEquals("ACCESO_INTEGRACIONES", registro.operacion());

        assertEquals(500, enviar("GET", "/api/integraciones", "roto", null).statusCode());
    }

    @Test
    void creaConsultaModificaActivaYDesactivaUnaIntegracion() throws Exception {
        HttpResponse<String> creada = enviar("POST", "/api/integraciones", "admin", PACS);
        assertEquals(201, creada.statusCode());
        assertTrue(creada.body().contains("\"sistema\":\"RIS_PACS\""));
        assertTrue(creada.body().contains("\"activa\":false"));
        assertTrue(creada.body().contains("\"version\":1"));
        assertTrue(creada.body().contains("\"actualizadaPor\":\"admin-1\""));
        String id = id(creada.body());

        assertEquals(200, enviar("GET", "/api/integraciones/" + id, "admin", null).statusCode());
        HttpResponse<String> lista = enviar("GET", "/api/integraciones?sistema=ris_pacs", "admin", null);
        assertEquals(200, lista.statusCode());
        assertTrue(lista.body().startsWith("[{") && lista.body().contains(id));
        assertEquals("[]", enviar("GET", "/api/integraciones?sistema=HCE", "admin", null).body());

        HttpResponse<String> modificada = enviar("PUT", "/api/integraciones/" + id, "admin",
                "{\"nombre\":\"PACS HGT\",\"sistema\":\"RIS_PACS\",\"protocolo\":\"HL7\","
                        + "\"urlEndpoint\":\"https://pacs.sescam.es/hl7\",\"timeoutSegundos\":45}");
        assertEquals(200, modificada.statusCode());
        assertTrue(modificada.body().contains("\"protocolo\":\"HL7\""));
        assertTrue(modificada.body().contains("\"version\":2"));

        HttpResponse<String> activa = enviar("POST", "/api/integraciones/" + id + "/activacion", "admin", "{}");
        assertEquals(200, activa.statusCode());
        assertTrue(activa.body().contains("\"activa\":true"));
        assertEquals(409, enviar("POST", "/api/integraciones/" + id + "/activacion", "admin", "{}").statusCode());

        HttpResponse<String> inactiva = enviar("POST", "/api/integraciones/" + id + "/desactivacion", "admin", "{}");
        assertEquals(200, inactiva.statusCode());
        assertTrue(inactiva.body().contains("\"activa\":false"));
        assertTrue(inactiva.body().contains("\"version\":4"));

        assertTrue(operaciones().containsAll(List.of("CREAR_INTEGRACION", "CONSULTAR_INTEGRACION",
                "CONSULTAR_INTEGRACIONES", "ACTUALIZAR_INTEGRACION", "ACTIVAR_INTEGRACION",
                "DESACTIVAR_INTEGRACION")));
    }

    @Test
    void rechazaDatosIncorrectosYConflictos() throws Exception {
        String id = id(enviar("POST", "/api/integraciones", "admin", PACS).body());

        assertEquals(409, enviar("POST", "/api/integraciones", "admin", PACS).statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones", "admin", "no es json").statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones", "admin",
                PACS.replace("\"DICOM\"", "\"FHIR\"").replace("PACS Hospital General", "Otro")).statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones", "admin",
                PACS.replace("\"RIS_PACS\"", "\"LIS\"")).statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones", "admin",
                PACS.replace("\"DICOM\"", "\"X400\"")).statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones", "admin",
                PACS.replace("30}", "\"treinta\"}")).statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones", "admin",
                "{\"nombre\":\"" + "x".repeat(17000) + "\"}").statusCode());
        assertEquals(400, enviar("POST", "/api/integraciones?x=1", "admin", PACS).statusCode());
        assertEquals(400, enviar("GET", "/api/integraciones?otro=1", "admin", null).statusCode());
        assertEquals(400, enviar("GET", "/api/integraciones?sistema=", "admin", null).statusCode());
        assertEquals(400, enviar("GET", "/api/integraciones?sistema=LIS", "admin", null).statusCode());
        assertEquals(400, enviar("PUT", "/api/integraciones/" + id, "admin",
                "{\"nombre\":\"PACS\",\"sistema\":\"HCE\",\"protocolo\":\"HL7\","
                        + "\"urlEndpoint\":\"https://hce.sescam.es\",\"timeoutSegundos\":30}").statusCode());
        assertEquals(400, enviar("GET", "/api/integraciones/" + id + "?x=1", "admin", null).statusCode());

        assertEquals(404, enviar("GET", "/api/integraciones/no-existe", "admin", null).statusCode());
        assertEquals(404, enviar("POST", "/api/integraciones/no-existe/activacion", "admin", "{}").statusCode());
        assertEquals(404, enviar("GET", "/api/integraciones/a/b", "admin", null).statusCode());
        assertEquals(404, enviar("GET", "/api/integracionesX", "admin", null).statusCode());

        HttpResponse<String> metodo = enviar("DELETE", "/api/integraciones", "admin", null);
        assertEquals(405, metodo.statusCode());
        assertEquals("GET, POST", metodo.headers().firstValue("Allow").orElse(""));
        assertEquals(405, enviar("DELETE", "/api/integraciones/" + id, "admin", null).statusCode());
        assertEquals(405, enviar("GET", "/api/integraciones/" + id + "/desactivacion", "admin", null).statusCode());
        assertEquals(409, enviar("POST", "/api/integraciones/" + id + "/desactivacion", "admin", "{}").statusCode());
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
