package es.uclm.esi.iso2.B101.cliente.cu10;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClienteSolicitudesMedicoHttpTest {
    private static final String TOKEN = "token-medico";
    private HttpServer servidor;
    private ClienteSolicitudesMedicoHttp cliente;
    private final AtomicReference<Peticion> ultimaPeticion = new AtomicReference<>();
    private final AtomicInteger codigoRespuesta = new AtomicInteger(200);

    @BeforeEach
    void iniciarServidorTemporal() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();
        cliente = new ClienteSolicitudesMedicoHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(), TOKEN);
    }

    @AfterEach
    void detenerServidorTemporal() {
        servidor.stop(0);
    }

    @Test
    @DisplayName("CU10: consulta sin filtro con la sesión del médico")
    void consultaSinFiltro() throws Exception {
        var respuesta = cliente.consultarSolicitudes(null);

        assertTrue(respuesta.esExito());
        assertEquals("GET", ultimaPeticion.get().metodo());
        assertEquals("/api/prescripciones-pruebas", ultimaPeticion.get().ruta());
        assertEquals("Bearer " + TOKEN, ultimaPeticion.get().autorizacion());
    }

    @Test
    @DisplayName("CU10: añade el filtro de estado")
    void consultaConFiltro() throws Exception {
        cliente.consultarSolicitudes("CANCELADA");

        assertEquals("/api/prescripciones-pruebas?estado=CANCELADA", ultimaPeticion.get().ruta());
    }

    @Test
    @DisplayName("CU10: consulta el detalle codificando el id")
    void consultaDetalle() throws Exception {
        cliente.consultarDetalle("sol 1");

        assertEquals("GET", ultimaPeticion.get().metodo());
        assertEquals("/api/prescripciones-pruebas/sol%201", ultimaPeticion.get().ruta());
    }

    @Test
    @DisplayName("CU10: cambia el estado y escapa el motivo")
    void cambiaEstado() throws Exception {
        cliente.cambiarEstado("sol-1", "CANCELADA", "Paciente \"trasladado\"\nhoy");

        assertEquals("POST", ultimaPeticion.get().metodo());
        assertEquals("/api/prescripciones-pruebas/sol-1/estado", ultimaPeticion.get().ruta());
        assertEquals(
                "{\"estado\":\"CANCELADA\",\"motivo\":\"Paciente \\\"trasladado\\\"\\nhoy\"}",
                ultimaPeticion.get().cuerpo());
    }

    @Test
    @DisplayName("CU10: sin motivo omite el campo si no es cancelación")
    void cambiaEstadoSinMotivo() throws Exception {
        cliente.cambiarEstado("sol-1", "CITADA", null);

        assertEquals("{\"estado\":\"CITADA\"}", ultimaPeticion.get().cuerpo());
    }

    @Test
    @DisplayName("CU10: devuelve los errores del servidor sin ocultarlos")
    void devuelveErrores() throws Exception {
        codigoRespuesta.set(409);

        var respuesta = cliente.cambiarEstado("sol-1", "REALIZADA", null);

        assertEquals(409, respuesta.codigoHttp());
        assertFalse(respuesta.esExito());
    }

    @Test
    @DisplayName("CU10: valida los datos antes de llamar al servidor")
    void validaAntesDeEnviar() {
        assertThrows(IllegalArgumentException.class, () -> cliente.consultarSolicitudes("XYZ"));
        assertThrows(IllegalArgumentException.class, () -> cliente.consultarDetalle(" "));
        assertThrows(IllegalArgumentException.class, () -> cliente.cambiarEstado("sol-1", null, "m"));
        assertThrows(IllegalArgumentException.class,
                () -> cliente.cambiarEstado("sol-1", "CANCELADA", " "));
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteSolicitudesMedicoHttp("http://127.0.0.1:1", "con espacio"));
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteSolicitudesMedicoHttp("ftp://host", TOKEN));
        assertNull(ultimaPeticion.get());
    }

    private void responder(HttpExchange intercambio) throws IOException {
        byte[] cuerpo = intercambio.getRequestBody().readAllBytes();
        ultimaPeticion.set(new Peticion(
                intercambio.getRequestMethod(),
                intercambio.getRequestURI().toASCIIString(),
                intercambio.getRequestHeaders().getFirst("Authorization"),
                new String(cuerpo, StandardCharsets.UTF_8)));
        byte[] respuesta = "{}".getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json");
        intercambio.sendResponseHeaders(codigoRespuesta.get(), respuesta.length);
        try (var salida = intercambio.getResponseBody()) {
            salida.write(respuesta);
        }
    }

    private record Peticion(String metodo, String ruta, String autorizacion, String cuerpo) {
    }
}
