package es.uclm.esi.iso2.B101.cliente.cu02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos CP-CU02-xx del cliente documentados en
 * {@code docs/pruebas/CU02-diseno-pruebas.md}.
 */
class CU02ClienteCitasParametrizadaTest {
    private HttpServer servidor;
    private ClienteCitasHttp cliente;
    private final AtomicReference<Peticion> ultima = new AtomicReference<>();
    private volatile int estadoRespuesta = 200;

    @BeforeEach
    void iniciar() throws IOException {
        ultima.set(null);
        estadoRespuesta = 200;
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", this::responder);
        servidor.start();
        cliente = new ClienteCitasHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(),
                "token-citas");
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    @ParameterizedTest(name = "{0}: {1} -> {2}")
    @CsvSource(value = {
        "CP-CU02-27, CONSULTAR_CITAS, 200",
        "CP-CU02-28, CONFIRMAR, 200",
        "CP-CU02-29, CAMBIO, 201",
        "CP-CU02-30, CANCELACION, 201",
        "CP-CU02-31, CONSULTAR_SOLICITUDES, 200",
        "CP-CU02-32, ERROR_400, 400",
        "CP-CU02-33, ERROR_401, 401",
        "CP-CU02-34, ERROR_403, 403",
        "CP-CU02-35, ERROR_404, 404",
        "CP-CU02-36, ERROR_405, 405",
        "CP-CU02-37, ERROR_409, 409",
        "CP-CU02-38, ERROR_500, 500",
        "CP-CU02-61, RESULTADO_VALIDO_MIN, 100",
        "CP-CU02-62, RESULTADO_VALIDO_MAX, 599"
    })
    void comprobarOperacionesYRespuestas(
            String caso,
            String operacion,
            int estado) throws Exception {
        if (operacion.startsWith("ERROR_")) {
            ejecutarError(estado);
            return;
        }
        if (operacion.startsWith("RESULTADO_VALIDO_")) {
            ClienteCitasHttp.ResultadoHttp resultado =
                    new ClienteCitasHttp.ResultadoHttp(estado, "{}");
            assertEquals(estado, resultado.codigoHttp());
            assertFalse(resultado.esExito());
            return;
        }
        if ("CAMBIO".equals(operacion) || "CANCELACION".equals(operacion)) {
            estadoRespuesta = 201;
        } else {
            estadoRespuesta = 200;
        }
        ClienteCitasHttp.ResultadoHttp respuesta = switch (operacion) {
            case "CONSULTAR_CITAS" -> cliente.consultarCitas();
            case "CONFIRMAR" -> cliente.confirmarCita("cita-1");
            case "CAMBIO" -> cliente.solicitarCambioFecha(
                    "cita-1", LocalDateTime.of(2026, 12, 15, 11, 0));
            case "CANCELACION" -> cliente.solicitarCancelacion("cita-1");
            case "CONSULTAR_SOLICITUDES" -> cliente.consultarSolicitudes();
            default -> throw new AssertionError("Operacion no contemplada");
        };

        assertEquals(estado, respuesta.codigoHttp());
        assertTrue(respuesta.esExito());
        Peticion peticion = ultima.get();
        assertEquals(metodoEsperado(operacion), peticion.metodo());
        assertEquals(rutaEsperada(operacion), peticion.ruta());
        assertEquals("Bearer token-citas", peticion.autorizacion());
        assertEquals("application/json", peticion.accept());
        assertEquals(
                "CAMBIO".equals(operacion) ? "application/json; charset=utf-8" : null,
                peticion.contentType());
        assertEquals(cuerpoEsperado(operacion), peticion.cuerpo());
    }

    @ParameterizedTest(name = "{0}: identificador={1}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU02-39, ' '",
        "CP-CU02-40, ''",
        "CP-CU02-41, NULL"
    })
    void rechazaIdentificadoresInvalidos(
            String caso,
            String identificador) {
        if (identificador == null) {
            assertThrows(NullPointerException.class, () -> cliente.confirmarCita(null));
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> cliente.confirmarCita("".equals(identificador) ? "" : identificador));
        }
        assertTrue(ultima.get() == null);
    }

    @ParameterizedTest(name = "{0}: URL={1}, token={2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU02-63, NULL, token",
        "CP-CU02-64, '', token",
        "CP-CU02-65, ftp://localhost, token",
        "CP-CU02-66, http://localhost, NULL",
        "CP-CU02-67, http://localhost, ' '"
    })
    void rechazaConfiguracionLocalInvalida(
            String caso,
            String url,
            String token) {
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteCitasHttp(url, token));
    }

    @ParameterizedTest(name = "{0}: codigo={1}")
    @CsvSource(value = {
        "CP-CU02-42, 99",
        "CP-CU02-43, 600"
    })
    void rechazaCodigosResultadoFueraDeRango(String caso, int codigo) {
        assertThrows(IllegalArgumentException.class,
                () -> new ClienteCitasHttp.ResultadoHttp(codigo, "{}"));
    }

    private void ejecutarError(int estado) throws Exception {
        servidor.stop(0);
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final int estadoCapturado = estado;
        servidor.createContext("/", intercambio -> {
            byte[] cuerpo = "{\"exito\":false,\"codigoError\":\"ERROR_TEST\"}"
                    .getBytes(StandardCharsets.UTF_8);
            ultima.set(new Peticion(
                    intercambio.getRequestMethod(),
                    intercambio.getRequestURI().getRawPath(),
                    intercambio.getRequestHeaders().getFirst("Authorization"),
                    intercambio.getRequestHeaders().getFirst("Accept"),
                    intercambio.getRequestHeaders().getFirst("Content-Type"),
                    new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            intercambio.sendResponseHeaders(estadoCapturado, cuerpo.length);
            try (var salida = intercambio.getResponseBody()) {
                salida.write(cuerpo);
            }
        });
        servidor.start();
        cliente = new ClienteCitasHttp(
                "http://127.0.0.1:" + servidor.getAddress().getPort(),
                "token-citas");

        ClienteCitasHttp.ResultadoHttp respuesta = cliente.consultarCitas();
        assertEquals(estado, respuesta.codigoHttp());
        assertEquals("{\"exito\":false,\"codigoError\":\"ERROR_TEST\"}", respuesta.cuerpoJson());
        assertFalse(respuesta.esExito());
        assertFalse(respuesta.cuerpoJson().contains("token-citas"));
    }

    private void responder(HttpExchange intercambio) throws IOException {
        byte[] cuerpo = "{\"exito\":true}".getBytes(StandardCharsets.UTF_8);
        ultima.set(new Peticion(
                intercambio.getRequestMethod(),
                intercambio.getRequestURI().getRawPath(),
                intercambio.getRequestHeaders().getFirst("Authorization"),
                intercambio.getRequestHeaders().getFirst("Accept"),
                intercambio.getRequestHeaders().getFirst("Content-Type"),
                new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
        intercambio.sendResponseHeaders(estadoRespuesta, cuerpo.length);
        try (var salida = intercambio.getResponseBody()) {
            salida.write(cuerpo);
        }
    }

    private String metodoEsperado(String operacion) {
        return switch (operacion) {
            case "CONSULTAR_CITAS", "CONSULTAR_SOLICITUDES" -> "GET";
            default -> "POST";
        };
    }

    private String rutaEsperada(String operacion) {
        return switch (operacion) {
            case "CONSULTAR_CITAS" -> "/api/citas";
            case "CONFIRMAR" -> "/api/citas/cita-1/confirmacion";
            case "CAMBIO" -> "/api/citas/cita-1/solicitudes/cambio";
            case "CANCELACION" -> "/api/citas/cita-1/solicitudes/cancelacion";
            case "CONSULTAR_SOLICITUDES" -> "/api/solicitudes-cita";
            default -> throw new AssertionError("Operacion no contemplada");
        };
    }

    private String cuerpoEsperado(String operacion) {
        if ("CAMBIO".equals(operacion)) {
            return "{\"nuevaFechaHora\":\"2026-12-15T11:00\"}";
        }
        return "";
    }

    private record Peticion(
            String metodo,
            String ruta,
            String autorizacion,
            String accept,
            String contentType,
            String cuerpo) {
    }
}
