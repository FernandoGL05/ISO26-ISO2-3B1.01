package es.uclm.esi.iso2.B101.cliente.cu14;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClienteEstadisticasSolicitudesHttpTest {
    private static final String TOKEN = "token-medico";

    private HttpServer servidor;
    private ClienteEstadisticasSolicitudesHttp cliente;
    private final AtomicReference<Peticion> ultimaPeticion = new AtomicReference<>();
    private final AtomicInteger codigoRespuesta = new AtomicInteger(200);

    @BeforeEach
    void iniciarServidorTemporal() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();
        cliente = new ClienteEstadisticasSolicitudesHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(), TOKEN);
    }

    @AfterEach
    void detenerServidorTemporal() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    void consultaLaRutaConLaSesionMedica() throws Exception {
        var respuesta = cliente.consultar();

        assertTrue(respuesta.esExito());
        assertEquals("GET", ultimaPeticion.get().metodo());
        assertEquals("/api/estadisticas-solicitudes", ultimaPeticion.get().ruta());
        assertEquals("Bearer " + TOKEN, ultimaPeticion.get().autorizacion());
    }

    @Test
    void devuelveLosErroresHttpYValidaUrlYToken() throws Exception {
        codigoRespuesta.set(401);

        var respuesta = cliente.consultar();

        assertEquals(401, respuesta.codigoHttp());
        assertFalse(respuesta.esExito());
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteEstadisticasSolicitudesHttp("ftp://host", TOKEN));
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteEstadisticasSolicitudesHttp("http://localhost", "token con espacio"));
    }

    private void responder(HttpExchange intercambio) throws IOException {
        ultimaPeticion.set(new Peticion(
                intercambio.getRequestMethod(),
                intercambio.getRequestURI().toASCIIString(),
                intercambio.getRequestHeaders().getFirst("Authorization")));
        byte[] respuesta = "{}".getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json");
        intercambio.sendResponseHeaders(codigoRespuesta.get(), respuesta.length);
        try (var salida = intercambio.getResponseBody()) {
            salida.write(respuesta);
        }
    }

    private record Peticion(String metodo, String ruta, String autorizacion) {
    }
}
