package es.uclm.esi.iso2.B101.cliente.cu16;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClienteGestionCitasHttpTest {
    private static final String TOKEN = "token-prueba-cu16";

    private HttpServer servidor;
    private ClienteGestionCitasHttp cliente;
    private final AtomicReference<Peticion> ultima =
            new AtomicReference<>();
    private volatile int estado = 200;
    private volatile String respuesta = "{\"exito\":true}";

    @BeforeEach
    void preparar() throws IOException {
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();

        String urlBase = "http://127.0.0.1:"
                + servidor.getAddress().getPort();
        cliente = new ClienteGestionCitasHttp(urlBase, TOKEN);
    }

    @AfterEach
    void cerrar() {
        if (cliente != null) {
            cliente.close();
        }
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void asignaConJsonEscapadoYDuracionNumerica() throws Exception {
        estado = 201;

        var resultado = cliente.asignarCita(
                "p\"\\\b\f\n\r\t\u0001\ud800",
                "medico-1",
                "TAC",
                LocalDateTime.of(2026, 12, 10, 10, 0),
                30);

        assertEquals(201, resultado.codigoHttp());
        assertTrue(resultado.esExito());
        comprobar(
                "POST", "/api/gestion-citas", null,
                "{\"pacienteId\":\"p\\\"\\\\\\b\\f\\n\\r\\t\\u0001\\ud800\","
                + "\"medicoId\":\"medico-1\","
                + "\"tipoPrueba\":\"TAC\","
                + "\"fechaHora\":\"2026-12-10T10:00\","
                + "\"duracionMinutos\":30}");
        assertEquals(
                "application/json; charset=utf-8",
                ultima.get().contentType());
    }

    @Test
    void reprogramaYCancelaConRutasYMetodosCorrectos() throws Exception {
        estado = 200;
        var reprogramacion = cliente.reprogramarCita(
                "cita +?ñ",
                LocalDateTime.of(2026, 12, 11, 12, 30));

        assertEquals(200, reprogramacion.codigoHttp());
        comprobar(
                "PUT",
                "/api/gestion-citas/cita%20%2B%3F%C3%B1/reprogramacion",
                null,
                "{\"fechaHora\":\"2026-12-11T12:30\"}");

        cliente.cancelarCita("cita-1");

        comprobar(
                "POST", "/api/gestion-citas/cita-1/cancelacion", null, "");
        assertNull(ultima.get().contentType());
    }

    @Test
    void conservaCodigoYCuerpoDeLasRespuestasDeError() throws Exception {
        respuesta = "{\"exito\":false,\"codigoError\":\"CONFLICTO\"}";

        for (int codigo : new int[] {400, 401, 403, 404, 405, 409, 413, 415, 500}) {
            estado = codigo;
            var resultado = cliente.cancelarCita("cita-1");
            assertEquals(codigo, resultado.codigoHttp());
            assertEquals(respuesta, resultado.cuerpoJson());
            assertFalse(resultado.esExito());
            assertFalse(resultado.cuerpoJson().contains(TOKEN));
        }
    }

    @Test
    void validaArgumentosYConfiguracionAntesDeEnviar() {
        assertThrows(IllegalArgumentException.class,
                () -> cliente.asignarCita(
                        null, "medico-1", "TAC",
                        LocalDateTime.now(), 30));
        assertThrows(IllegalArgumentException.class,
                () -> cliente.asignarCita(
                        "paciente-1", " ", "TAC",
                        LocalDateTime.now(), 30));
        assertThrows(IllegalArgumentException.class,
                () -> cliente.asignarCita(
                        "paciente-1", "medico-1", "",
                        LocalDateTime.now(), 30));
        assertThrows(IllegalArgumentException.class,
                () -> cliente.asignarCita(
                        "paciente-1", "medico-1", "TAC", null, 30));

        for (int duracion : new int[] {-1, 0, 1441}) {
            assertThrows(IllegalArgumentException.class,
                    () -> cliente.asignarCita(
                            "paciente-1", "medico-1", "TAC",
                            LocalDateTime.now(), duracion));
        }
        assertThrows(IllegalArgumentException.class,
                () -> cliente.reprogramarCita(null, LocalDateTime.now()));
        assertThrows(IllegalArgumentException.class,
                () -> cliente.reprogramarCita("cita-1", null));
        for (String id : new String[] {"", " ", "../cita", "a\\b", ".", "..", "a\nb"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> cliente.cancelarCita(id));
        }

        for (String url : new String[] {
                null, "", "ftp://localhost", "http:///sin-host",
                "http://usuario@localhost", "http://localhost?consulta=1",
                "http://localhost#fragmento"
        }) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClienteGestionCitasHttp(url, TOKEN));
        }
        for (String token : new String[] {null, "", " ", "token invalido", "token,otro"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClienteGestionCitasHttp(
                            "http://127.0.0.1", token));
        }

        assertNull(ultima.get());
    }

    @Test
    void validaElResultadoHttp() {
        assertTrue(new ClienteGestionCitasHttp.ResultadoHttp(200, "")
                .esExito());
        assertTrue(new ClienteGestionCitasHttp.ResultadoHttp(299, "")
                .esExito());
        assertFalse(new ClienteGestionCitasHttp.ResultadoHttp(300, "")
                .esExito());
        assertFalse(new ClienteGestionCitasHttp.ResultadoHttp(199, "")
                .esExito());
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteGestionCitasHttp.ResultadoHttp(99, ""));
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteGestionCitasHttp.ResultadoHttp(600, ""));
        assertThrows(NullPointerException.class,
                () -> new ClienteGestionCitasHttp.ResultadoHttp(200, null));
    }

    @Test
    void comunicaElErrorDeConexion() {
        servidor.stop(0);
        servidor = null;

        assertThrows(
                IOException.class, () -> cliente.cancelarCita("cita-1"));
    }

    private void responder(HttpExchange intercambio) throws IOException {
        try {
            ultima.set(new Peticion(
                    intercambio.getRequestMethod(),
                    intercambio.getRequestURI().getRawPath(),
                    intercambio.getRequestURI().getRawQuery(),
                    intercambio.getRequestHeaders()
                            .getFirst("Authorization"),
                    intercambio.getRequestHeaders()
                            .getFirst("Content-Type"),
                    new String(
                            intercambio.getRequestBody().readAllBytes(),
                            StandardCharsets.UTF_8)));

            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=utf-8");
            intercambio.sendResponseHeaders(estado, bytes.length);
            try (var salida = intercambio.getResponseBody()) {
                salida.write(bytes);
            }
        } finally {
            intercambio.close();
        }
    }

    private void comprobar(
            String metodo,
            String ruta,
            String consulta,
            String cuerpo) {
        Peticion peticion = ultima.get();
        assertNotNull(peticion);
        assertEquals(metodo, peticion.metodo());
        assertEquals(ruta, peticion.ruta());
        assertEquals(consulta, peticion.consulta());
        assertEquals("Bearer " + TOKEN, peticion.autorizacion());
        assertEquals(cuerpo, peticion.cuerpo());
    }

    private record Peticion(
            String metodo,
            String ruta,
            String consulta,
            String autorizacion,
            String contentType,
            String cuerpo) {
    }
}
