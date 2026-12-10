package es.uclm.esi.iso2.B101.cliente.cu08;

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

/**
 * Casos CP-CU08-xx del diseño retrospectivo del cliente HTTP CU08.
 */
class CU08ClientePrescripcionesParametrizadaTest {
    private static final String TOKEN = "token-medico-de-prueba";

    private HttpServer servidor;
    private final AtomicReference<String> metodo = new AtomicReference<>();
    private final AtomicReference<String> ruta = new AtomicReference<>();
    private final AtomicReference<String> autorizacion = new AtomicReference<>();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private int estadoRespuesta = 200;

    @BeforeEach
    void iniciarServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/prescripciones-pruebas", intercambio -> {
            metodo.set(intercambio.getRequestMethod());
            ruta.set(intercambio.getRequestURI().getRawPath());
            autorizacion.set(intercambio.getRequestHeaders().getFirst("Authorization"));
            cuerpo.set(new String(
                    intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String respuesta = estadoRespuesta >= 200 && estadoRespuesta < 300
                    ? "[]"
                    : "{\"exito\":false,\"codigoError\":\"ERROR\"}";
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=utf-8");
            intercambio.sendResponseHeaders(estadoRespuesta, bytes.length);
            intercambio.getResponseBody().write(bytes);
        });
        servidor.start();
    }

    @AfterEach
    void detenerServidor() {
        if (servidor != null) servidor.stop(0);
    }

    @ParameterizedTest(name = "{0}: URL={1}, token={2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU08-89, NULL, token-medico-de-prueba",
        "CP-CU08-90, '', token-medico-de-prueba",
        "CP-CU08-91, ftp://localhost, token-medico-de-prueba",
        "CP-CU08-92, HTTP_VALID, NULL",
        "CP-CU08-93, HTTP_VALID, ''",
        "CP-CU08-94, HTTP_VALID, 'token con espacios'"
    })
    void validaUrlYToken(String caso, String url, String token) {
        String urlReal = "HTTP_VALID".equals(url) ? urlBase() : url;
        assertThrows(IllegalArgumentException.class,
                () -> new ClientePrescripcionesHttp(urlReal, token), caso);
    }

    @ParameterizedTest(name = "{0}: campo inválido={1}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU08-95, pacienteId",
        "CP-CU08-96, prioridad"
    })
    void validaDatosPrescripcion(String caso, String campo) {
        if ("pacienteId".equals(campo)) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClientePrescripcionesHttp.DatosPrescripcion(
                            "", "TAC", "Indicación", "Justificación", "URGENTE"),
                    caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClientePrescripcionesHttp.DatosPrescripcion(
                            "paciente-1", "TAC", "Indicación",
                            "Justificación", "URGENTE-PLUS"),
                    caso);
        }
    }

    @ParameterizedTest(name = "{0}: id={1}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU08-97, NULL",
        "CP-CU08-98, ''",
        "CP-CU08-99, '   '"
    })
    void validaIdentificadorDetalle(String caso, String id) {
        ClientePrescripcionesHttp cliente =
                new ClientePrescripcionesHttp(urlBase(), TOKEN);
        assertThrows(IllegalArgumentException.class,
                () -> cliente.consultarDetalle(id), caso);
    }

    @ParameterizedTest(name = "{0}: operación={1}")
    @CsvSource({
        "CP-CU08-100, prescribir",
        "CP-CU08-101, consultar",
        "CP-CU08-102, detalle"
    })
    void verificaRutasCabeceraYSerializacion(
            String caso, String operacion) throws Exception {
        estadoRespuesta = 200;
        ClientePrescripcionesHttp cliente =
                new ClientePrescripcionesHttp(urlBase(), TOKEN);

        if ("prescribir".equals(operacion)) {
            estadoRespuesta = 201;
            ClientePrescripcionesHttp.ResultadoHttp respuesta = cliente.prescribir(
                    new ClientePrescripcionesHttp.DatosPrescripcion(
                            "paciente-1", "TAC \"especial\"", "Dolor",
                            "Descartar lesión", "URGENTE"));
            assertEquals(201, respuesta.codigoHttp(), caso);
            assertEquals("POST", metodo.get(), caso);
            assertEquals(
                    "{\"pacienteId\":\"paciente-1\",\"tipoPrueba\":\"TAC \\\"especial\\\"\","
                            + "\"indicacionClinica\":\"Dolor\",\"justificacion\":\"Descartar lesión\","
                            + "\"prioridad\":\"URGENTE\"}",
                    cuerpo.get(),
                    caso);
        } else if ("consultar".equals(operacion)) {
            assertTrue(cliente.consultarSolicitudes().esExito(), caso);
            assertEquals("GET", metodo.get(), caso);
            assertEquals("/api/prescripciones-pruebas", ruta.get(), caso);
            assertEquals("Bearer " + TOKEN, autorizacion.get(), caso);
        } else {
            assertTrue(cliente.consultarDetalle("solicitud +1").esExito(), caso);
            assertEquals("GET", metodo.get(), caso);
            assertEquals("/api/prescripciones-pruebas/solicitud%20%2B1",
                    ruta.get(), caso);
        }
        assertEquals("/api/prescripciones-pruebas", ruta.get()
                .startsWith("/api/prescripciones-pruebas/")
                ? "/api/prescripciones-pruebas"
                : ruta.get(), caso);
        assertEquals("Bearer " + TOKEN, autorizacion.get(), caso);
    }

    @ParameterizedTest(name = "{0}: codigo={1}, construible={2}, exito={3}")
    @CsvSource({
        "CP-CU08-103, 99, false, false",
        "CP-CU08-104, 100, true, false",
        "CP-CU08-105, 599, true, false",
        "CP-CU08-106, 600, false, false",
        "CP-CU08-107, 199, true, false",
        "CP-CU08-108, 200, true, true",
        "CP-CU08-109, 299, true, true",
        "CP-CU08-110, 300, true, false"
    })
    void validaLimitesResultadoHttp(
            String caso, int codigo, boolean construible, boolean exito) {
        if (!construible) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClientePrescripcionesHttp.ResultadoHttp(codigo, "{}"),
                    caso);
        } else {
            ClientePrescripcionesHttp.ResultadoHttp resultado =
                    new ClientePrescripcionesHttp.ResultadoHttp(codigo, "{}");
            assertEquals(codigo, resultado.codigoHttp(), caso);
            assertEquals(exito, resultado.esExito(), caso);
        }
    }

    @ParameterizedTest(name = "{0}: cuerpo=null")
    @CsvSource("CP-CU08-111")
    void rechazaCuerpoNuloEnResultadoHttp(String caso) {
        assertThrows(NullPointerException.class,
                () -> new ClientePrescripcionesHttp.ResultadoHttp(200, null),
                caso);
    }

    @ParameterizedTest(name = "{0}: codigo={1}")
    @CsvSource({
        "CP-CU08-112, 400",
        "CP-CU08-113, 401",
        "CP-CU08-114, 403",
        "CP-CU08-115, 404",
        "CP-CU08-116, 405",
        "CP-CU08-117, 409"
    })
    void conservaCodigosYCuerposHttp(String caso, int codigo) throws Exception {
        estadoRespuesta = codigo;
        ClientePrescripcionesHttp cliente =
                new ClientePrescripcionesHttp(urlBase(), TOKEN);
        ClientePrescripcionesHttp.ResultadoHttp resultado =
                cliente.consultarSolicitudes();

        assertEquals(codigo, resultado.codigoHttp(), caso);
        assertFalse(resultado.esExito(), caso);
        assertEquals(
                "{\"exito\":false,\"codigoError\":\"ERROR\"}",
                resultado.cuerpoJson(),
                caso);
    }

    @ParameterizedTest(name = "{0}: servidor apagado")
    @CsvSource("CP-CU08-118")
    void informaErrorDeConexionSinFiltrarToken(String caso) {
        ClientePrescripcionesHttp cliente =
                new ClientePrescripcionesHttp(urlBase(), TOKEN);
        servidor.stop(0);
        servidor = null;

        IOException error = assertThrows(IOException.class,
                cliente::consultarSolicitudes, caso);
        assertTrue(error.getMessage().contains("No se pudo conectar"), caso);
        assertFalse(error.getMessage().contains(TOKEN), caso);
    }

    private String urlBase() {
        return URI.create(
                "http://127.0.0.1:" + servidor.getAddress().getPort()).toString();
    }
}
