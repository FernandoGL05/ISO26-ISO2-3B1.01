package es.uclm.esi.iso2.B101.cliente.comunicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClienteRolesHttpTest {

    private static final String TOKEN = "token-de-prueba";
    private HttpServer servidorPrueba;
    private ClienteRolesHttp cliente;
    private final AtomicReference<PeticionRecibida> ultimaPeticion =
            new AtomicReference<>();
    private volatile int estadoRespuesta = 200;
    private volatile String cuerpoRespuesta = "[]";

    @BeforeEach
    void iniciarServidorTemporal() throws IOException {
        servidorPrueba =
                HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidorPrueba.createContext("/", this::responder);
        servidorPrueba.start();

        String urlBase =
                "http://127.0.0.1:" + servidorPrueba.getAddress().getPort();
        cliente = new ClienteRolesHttp(urlBase, TOKEN);
    }

    @AfterEach
    void detenerServidorTemporal() {
        if (servidorPrueba != null) {
            servidorPrueba.stop(0);
        }
    }

    @Test
    void listaRolesPorGetYEnviaToken() throws Exception {
        ClienteRolesHttp.ResultadoHttp respuesta = cliente.listarRoles();

        assertEquals(200, respuesta.codigoHttp());
        assertTrue(respuesta.esExito());
        assertUltimaPeticion("GET", "/api/roles", "");
    }

    @Test
    void creaRolConPermisosEnFormatoJson() throws Exception {
        ClienteRolesHttp.ResultadoHttp respuesta = cliente.crearRol(
                "Rol \"A\"",
                Set.of("PRESCRIBIR_PRUEBAS", "CONSULTAR_CITAS"));

        assertEquals(200, respuesta.codigoHttp());
        assertUltimaPeticion(
                "POST",
                "/api/roles",
                "{\"nombre\":\"Rol \\\"A\\\"\","
                        + "\"permisos\":[\"CONSULTAR_CITAS\","
                        + "\"PRESCRIBIR_PRUEBAS\"]}");
    }

    @Test
    void actualizaYEliminaRolCodificandoSuIdentificador() throws Exception {
        String id = "rol /+?";

        cliente.actualizarRol(id, "Nuevo", Set.of("CONSULTAR_CITAS"));
        assertUltimaPeticion(
                "PUT",
                "/api/roles/rol%20%2F%2B%3F",
                "{\"nombre\":\"Nuevo\","
                        + "\"permisos\":[\"CONSULTAR_CITAS\"]}");

        cliente.eliminarRol(id);
        assertUltimaPeticion(
                "DELETE", "/api/roles/rol%20%2F%2B%3F", "");
    }

    @Test
    void asignaRolCodificandoElIdentificadorDelUsuario() throws Exception {
        cliente.asignarRol("USR /001", "ROL-001");

        assertUltimaPeticion(
                "POST",
                "/api/usuarios/USR%20%2F001/rol",
                "{\"rolId\":\"ROL-001\"}");
    }

    @Test
    void conservaCodigoYRespuestaDeErrorDelServidor() throws Exception {
        estadoRespuesta = 403;
        cuerpoRespuesta =
                "{\"exito\":false,\"codigoError\":\"PROHIBIDO\"}";

        ClienteRolesHttp.ResultadoHttp respuesta = cliente.listarRoles();

        assertEquals(403, respuesta.codigoHttp());
        assertEquals(cuerpoRespuesta, respuesta.cuerpoJson());
        assertFalse(respuesta.esExito());
        assertFalse(respuesta.cuerpoJson().contains(TOKEN));
    }

    @Test
    void rechazaDatosInvalidosAntesDeEnviarLaPeticion() {
        assertThrows(
                IllegalArgumentException.class,
                () -> cliente.crearRol(" ", Set.of()));
        assertThrows(
                IllegalArgumentException.class,
                () -> cliente.eliminarRol(" "));
        assertThrows(
                IllegalArgumentException.class,
                () -> cliente.asignarRol("USR-001", " "));

        assertTrue(ultimaPeticion.get() == null);
    }

    private void responder(HttpExchange intercambio) throws IOException {
        byte[] cuerpoPeticion = intercambio.getRequestBody().readAllBytes();
        ultimaPeticion.set(new PeticionRecibida(
                intercambio.getRequestMethod(),
                intercambio.getRequestURI().getRawPath(),
                intercambio.getRequestHeaders().getFirst("Authorization"),
                intercambio.getRequestHeaders().getFirst("Content-Type"),
                new String(cuerpoPeticion, StandardCharsets.UTF_8)));

        byte[] cuerpo = cuerpoRespuesta.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        intercambio.sendResponseHeaders(estadoRespuesta, cuerpo.length);
        try (var salida = intercambio.getResponseBody()) {
            salida.write(cuerpo);
        }
    }

    private void assertUltimaPeticion(
            String metodo, String ruta, String cuerpo) {
        PeticionRecibida peticion = ultimaPeticion.get();
        assertNotNull(peticion);
        assertEquals(metodo, peticion.metodo());
        assertEquals(ruta, peticion.ruta());
        assertEquals("Bearer " + TOKEN, peticion.autorizacion());
        assertEquals(cuerpo, peticion.cuerpo());

        if (cuerpo.isEmpty()) {
            assertEquals(null, peticion.contentType());
        } else {
            assertEquals(
                    "application/json; charset=utf-8",
                    peticion.contentType());
        }
    }

    private record PeticionRecibida(
            String metodo,
            String ruta,
            String autorizacion,
            String contentType,
            String cuerpo) {
    }
}
