package es.uclm.esi.iso2.B101.cliente.cu06;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CU06ClienteEncuestasParametrizadaTest {
    private static final String TOKEN = "token-paciente-de-prueba";

    private HttpServer servidor;
    private final AtomicReference<String> metodo = new AtomicReference<>();
    private final AtomicReference<String> ruta = new AtomicReference<>();
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private int estado = 200;

    @BeforeEach
    void iniciarServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/encuestas", intercambio -> {
            metodo.set(intercambio.getRequestMethod());
            ruta.set(intercambio.getRequestURI().getRawPath());
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            cuerpo.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] respuesta = (estado >= 200 && estado < 300 ? "[]" : "{\"exito\":false}")
                    .getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            intercambio.sendResponseHeaders(estado, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        servidor.start();
    }

    @AfterEach
    void detenerServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @ParameterizedTest(name = "{0}: url={1}, token={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU06-47, HTTP_VALID, token-valid, VALIDO",
        "CP-CU06-48, HTTPS_VALID, token-valid, VALIDO",
        "CP-CU06-49, NULL, token-valid, INVALIDO",
        "CP-CU06-50, '', token-valid, INVALIDO",
        "CP-CU06-51, ftp://localhost, token-valid, INVALIDO",
        "CP-CU06-52, http://[, token-valid, INVALIDO",
        "CP-CU06-53, HTTP_VALID, NULL, INVALIDO",
        "CP-CU06-54, HTTP_VALID, '', INVALIDO",
        "CP-CU06-55, HTTP_VALID, '   ', INVALIDO",
        "CP-CU06-56, HTTP_VALID, 'token con espacios', INVALIDO"
    })
    void validaUrlBaseYToken(String caso, String url, String token, String resultado) {
        String urlReal = switch (url == null ? "NULL" : url) {
            case "HTTP_VALID" -> urlBase();
            case "HTTPS_VALID" -> "https://localhost";
            default -> url;
        };
        String tokenReal = "token-valid".equals(token) ? TOKEN : token;
        if ("VALIDO".equals(resultado)) {
            assertTrue(new ClienteEncuestasHttp(urlReal, tokenReal) != null, caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClienteEncuestasHttp(urlReal, tokenReal), caso);
        }
    }

    @ParameterizedTest(name = "{0}: operación={1}")
    @CsvSource({
        "CP-CU06-57, disponibles",
        "CP-CU06-58, propias",
        "CP-CU06-59, responder"
    })
    void metodosRutasYBearer(String caso, String operacion) throws Exception {
        ClienteEncuestasHttp cliente = nuevoCliente();
        if ("disponibles".equals(operacion)) {
            cliente.consultarEncuestas();
            assertEquals("GET", metodo.get(), caso);
            assertEquals("/api/encuestas", ruta.get(), caso);
        } else if ("propias".equals(operacion)) {
            cliente.consultarMisRespuestas();
            assertEquals("GET", metodo.get(), caso);
            assertEquals("/api/encuestas/mis-respuestas", ruta.get(), caso);
        } else {
            cliente.responderEncuesta("encuesta /#ñ", 4, "comentario");
            assertEquals("POST", metodo.get(), caso);
            assertEquals("/api/encuestas/encuesta%20%2F%23%C3%B1/respuestas", ruta.get(), caso);
        }
        assertEquals("Bearer " + TOKEN, autorizacion.get(), caso);
    }

    @ParameterizedTest(name = "{0}: comentario={1}")
    @CsvSource({
        "CP-CU06-60, NULL",
        "CP-CU06-61, EMPTY",
        "CP-CU06-62, SPECIAL"
    })
    void serializaComentarios(String caso, String tipo) throws Exception {
        String comentario = switch (tipo) {
            case "NULL" -> null;
            case "EMPTY" -> "";
            default -> "línea \"uno\"\\dos\n";
        };
        nuevoCliente().responderEncuesta("e1", 5, comentario);
        String esperado = switch (tipo) {
            case "NULL" -> "{\"puntuacion\":5,\"comentario\":null}";
            case "EMPTY" -> "{\"puntuacion\":5,\"comentario\":\"\"}";
            default -> "{\"puntuacion\":5,\"comentario\":\"línea \\\"uno\\\"\\\\dos\\n\"}";
        };
        assertEquals(esperado, cuerpo.get(), caso);
    }

    @ParameterizedTest(name = "{0}: HTTP {1}")
    @CsvSource({
        "CP-CU06-63, 200",
        "CP-CU06-64, 201",
        "CP-CU06-65, 400",
        "CP-CU06-66, 401",
        "CP-CU06-67, 403",
        "CP-CU06-68, 404",
        "CP-CU06-69, 405",
        "CP-CU06-70, 409"
    })
    void conservaCodigoHttp(String caso, int codigo) throws Exception {
        estado = codigo;
        ClienteEncuestasHttp.ResultadoHttp resultado =
                nuevoCliente().responderEncuesta("e1", 3, null);
        assertEquals(codigo, resultado.codigoHttp(), caso);
        assertEquals(codigo >= 200 && codigo < 300, resultado.esExito(), caso);
        assertEquals(codigo >= 200 && codigo < 300 ? "[]" : "{\"exito\":false}",
                resultado.cuerpoJson(), caso);
    }

    @ParameterizedTest(name = "{0}: error de comunicación")
    @CsvSource("CP-CU06-71")
    void informaErrorDeComunicacionSinExponerToken(String caso) {
        ClienteEncuestasHttp cliente = nuevoCliente();
        servidor.stop(0);
        servidor = null;
        IOException error = assertThrows(IOException.class, cliente::consultarEncuestas, caso);
        assertTrue(error.getMessage().contains("No se pudo conectar"), caso);
        assertFalse(error.getMessage().contains(TOKEN), caso);
    }

    @ParameterizedTest(name = "{0}: encuestaId={1} -> {2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU06-72, NULL, NULL_POINTER",
        "CP-CU06-73, '', ARGUMENTO",
        "CP-CU06-74, '   ', ARGUMENTO"
    })
    void rechazaIdentificadoresDeEncuestaNulosOVacios(
            String caso, String encuestaId, String excepcion) {
        if ("NULL_POINTER".equals(excepcion)) {
            assertThrows(NullPointerException.class,
                    () -> nuevoCliente().responderEncuesta(encuestaId, 3, null), caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> nuevoCliente().responderEncuesta(encuestaId, 3, null), caso);
        }
    }

    private ClienteEncuestasHttp nuevoCliente() {
        return new ClienteEncuestasHttp(urlBase(), TOKEN);
    }

    private String urlBase() {
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort()).toString();
    }
}
