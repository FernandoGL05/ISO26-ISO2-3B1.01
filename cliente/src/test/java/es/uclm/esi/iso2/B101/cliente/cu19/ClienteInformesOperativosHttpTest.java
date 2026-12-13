package es.uclm.esi.iso2.B101.cliente.cu19;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Pruebas del cliente HTTP de CU19 (tabla 7 del diseño de pruebas: CP-CU19-54 a 63). */
class ClienteInformesOperativosHttpTest {
    private static final String TOKEN = "token-admision";
    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private HttpServer servidor;
    private ClienteInformesOperativosHttp cliente;
    private final AtomicReference<Peticion> ultimaPeticion = new AtomicReference<>();
    private final AtomicInteger codigoRespuesta = new AtomicInteger(200);

    @BeforeEach
    void iniciarServidorTemporal() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();
        cliente = new ClienteInformesOperativosHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(), TOKEN);
    }

    @AfterEach
    void detenerServidorTemporal() {
        cliente.close();
        servidor.stop(0);
    }

    @Test
    void cpCu19_54_pideElInformeDelPeriodoConLaSesionDeAdmision() throws Exception {
        var respuesta = cliente.generar(LUNES, LUNES.plusDays(7));

        assertTrue(respuesta.esExito());
        assertEquals("{}", respuesta.cuerpoJson());
        assertEquals("GET", ultimaPeticion.get().metodo());
        assertEquals("/api/informes-operativos?desde=2026-12-14&hasta=2026-12-21", ultimaPeticion.get().ruta());
        assertEquals("Bearer " + TOKEN, ultimaPeticion.get().autorizacion());
    }

    @ParameterizedTest(name = "{0}: el servidor responde {1}")
    @CsvSource({
        "CP-CU19-55, 400",
        "CP-CU19-56, 401",
        "CP-CU19-57, 403",
        "CP-CU19-58, 500",
    })
    void devuelveLosErroresHttpSinLanzar(String caso, int codigo) throws Exception {
        codigoRespuesta.set(codigo);
        var respuesta = cliente.generar(LUNES, LUNES);
        assertEquals(codigo, respuesta.codigoHttp(), caso);
        assertFalse(respuesta.esExito(), caso);
    }

    @Test
    void cpCu19_59_validaLasFechasAntesDeLlamarAlServidor() {
        assertThrows(IllegalArgumentException.class, () -> cliente.generar(null, LUNES));
        assertThrows(IllegalArgumentException.class, () -> cliente.generar(LUNES, null));
        assertThrows(IllegalArgumentException.class, () -> cliente.generar(LUNES.plusDays(1), LUNES));
        assertEquals(null, ultimaPeticion.get());
    }

    @ParameterizedTest(name = "{0}: url={1}, token={2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU19-60, ftp://host,              token",
        "CP-CU19-61, http://localhost,        'token con espacio'",
        "CP-CU19-62, NULL,                    token",
        "CP-CU19-63, http://localhost?a=1,    token",
    })
    void rechazaUrlOTokenNoValidos(String caso, String url, String token) {
        assertThrows(IllegalArgumentException.class, () -> new ClienteInformesOperativosHttp(url, token), caso);
    }

    @Test
    void cpCu19_64_rechazaCodigosHttpFueraDeRango() {
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteInformesOperativosHttp.ResultadoHttp(99, "{}"));
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteInformesOperativosHttp.ResultadoHttp(600, "{}"));
        assertThrows(NullPointerException.class,
                () -> new ClienteInformesOperativosHttp.ResultadoHttp(200, null));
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
