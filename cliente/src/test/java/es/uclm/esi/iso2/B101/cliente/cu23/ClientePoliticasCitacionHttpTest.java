package es.uclm.esi.iso2.B101.cliente.cu23;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClientePoliticasCitacionHttpTest {

    private static final String TOKEN = "token-admin";

    private final AtomicReference<PeticionRecibida> ultimaPeticion =
            new AtomicReference<>();
    private final AtomicInteger estadoRespuesta = new AtomicInteger(200);
    private HttpServer servidor;
    private ClientePoliticasCitacionHttp cliente;

    @BeforeEach
    void setUp() throws IOException {
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();
        cliente = new ClientePoliticasCitacionHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(),
                TOKEN);
    }

    @AfterEach
    void tearDown() {
        if (cliente != null) {
            cliente.close();
        }
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void enviaConsultaYActualizacionConElContratoHttp() throws Exception {
        ClientePoliticasCitacionHttp.ResultadoHttp consulta =
                cliente.consultarOrden();
        assertEquals(200, consulta.codigoHttp());
        assertEquals("GET", ultimaPeticion.get().metodo());
        assertEquals("/api/politicas-citacion", ultimaPeticion.get().ruta());
        assertEquals(
                "Bearer " + TOKEN, ultimaPeticion.get().autorizacion());

        ClientePoliticasCitacionHttp.ResultadoHttp actualizacion =
                cliente.actualizarOrden(
                        List.of("ORDINARIA", "URGENTE", "PREFERENTE"));
        assertEquals(200, actualizacion.codigoHttp());
        assertEquals("PUT", ultimaPeticion.get().metodo());
        assertEquals("/api/politicas-citacion", ultimaPeticion.get().ruta());
        assertEquals(
                "[\"ORDINARIA\",\"URGENTE\",\"PREFERENTE\"]",
                ultimaPeticion.get().cuerpo());
        assertEquals(
                "application/json; charset=utf-8",
                ultimaPeticion.get().tipoContenido());
    }

    @Test
    void propagaRespuestasDeErrorYValidaElArgumentoNulo() throws Exception {
        estadoRespuesta.set(400);
        ClientePoliticasCitacionHttp.ResultadoHttp respuesta =
                cliente.actualizarOrden(List.of("DESCONOCIDA"));
        assertEquals(400, respuesta.codigoHttp());
        assertTrue(ultimaPeticion.get().cuerpo().contains("DESCONOCIDA"));

        assertThrows(
                IllegalArgumentException.class,
                () -> cliente.actualizarOrden(null));
    }

    private void responder(HttpExchange intercambio) throws IOException {
        String cuerpo = new String(
                intercambio.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);
        ultimaPeticion.set(new PeticionRecibida(
                intercambio.getRequestMethod(),
                intercambio.getRequestURI().toASCIIString(),
                intercambio.getRequestHeaders().getFirst("Authorization"),
                intercambio.getRequestHeaders().getFirst("Content-Type"),
                cuerpo));
        byte[] respuesta = "[]".getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        intercambio.sendResponseHeaders(
                estadoRespuesta.get(), respuesta.length);
        try (var salida = intercambio.getResponseBody()) {
            salida.write(respuesta);
        }
    }

    private record PeticionRecibida(
            String metodo,
            String ruta,
            String autorizacion,
            String tipoContenido,
            String cuerpo) {
    }
}
