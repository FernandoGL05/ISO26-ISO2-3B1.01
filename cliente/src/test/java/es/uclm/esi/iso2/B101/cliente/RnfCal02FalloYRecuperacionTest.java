package es.uclm.esi.iso2.B101.cliente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.cliente.cu03.ClienteNotificacionesHttp;
import es.uclm.esi.iso2.B101.cliente.cu04.ClienteHistorialPruebasHttp;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Verificación del requisito de calidad RNF-CAL-02 (Fiabilidad — Tolerancia a fallos).
 *
 * <p>Para CU03 (notificaciones) y CU04 (historial de pruebas) se provocan los dos tipos de fallo
 * definidos en la página «Gestión de la calidad»: conexión rechazada y respuesta HTTP 5xx.
 * En cada escenario se comprueba que el cliente no presenta la consulta como exitosa ni devuelve
 * datos clínicos y que, al restablecerse el servicio, una nueva consulta válida funciona.
 * Criterio de aceptación: los cuatro escenarios mínimos superados (se añade además HTTP 503).</p>
 */
@DisplayName("RNF-CAL-02 · Fallo de comunicación y recuperación (CU03 y CU04)")
class RnfCal02FalloYRecuperacionTest {

    private static final String TOKEN = "token-rnf-cal-02";
    private static final String DATOS_CU03 =
            "[{\"id\":\"n1\",\"tipo\":\"RECORDATORIO_CITA\",\"leida\":false}]";
    private static final String DATOS_CU04 =
            "[{\"pruebaId\":\"p1\",\"tipoPrueba\":\"Ecografía\",\"estado\":\"REALIZADA\"}]";
    private static final String CUERPO_ERROR =
            "{\"exito\":false,\"codigoError\":\"SERVICIO_NO_DISPONIBLE\"}";

    private HttpServer servidor;

    @AfterEach
    void detenerServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @ParameterizedTest(name = "{0}: conexión rechazada y recuperación")
    @CsvSource({"CU03", "CU04"})
    @DisplayName("Conexión rechazada: error sin datos y recuperación al levantar el servidor")
    void conexionRechazadaYRecuperacion(String casoDeUso) throws Exception {
        int puerto = puertoLibre();

        assertThrows(IOException.class, () -> consultar(casoDeUso, puerto),
                casoDeUso + ": sin servidor la consulta no puede presentarse como exitosa");

        AtomicInteger estado = new AtomicInteger(200);
        levantarServidor(puerto, estado);

        Respuesta recuperada = consultar(casoDeUso, puerto);
        assertTrue(recuperada.exito(), casoDeUso + ": la consulta debe funcionar tras restablecer el servicio");
        assertEquals(datos(casoDeUso), recuperada.cuerpo());
    }

    @ParameterizedTest(name = "{0}: HTTP {1} y recuperación")
    @CsvSource({
        "CU03, 500",
        "CU03, 503",
        "CU04, 500",
        "CU04, 503"
    })
    @DisplayName("Respuesta 5xx: no se presenta como éxito ni con datos y se recupera después")
    void errorDelServidorYRecuperacion(String casoDeUso, int codigoError) throws Exception {
        int puerto = puertoLibre();
        AtomicInteger estado = new AtomicInteger(codigoError);
        levantarServidor(puerto, estado);

        Respuesta fallida = consultar(casoDeUso, puerto);
        assertFalse(fallida.exito(), casoDeUso + ": un " + codigoError + " no es una consulta exitosa");
        assertEquals(codigoError, fallida.codigo());
        assertNotEquals(datos(casoDeUso), fallida.cuerpo(), casoDeUso + ": no debe devolver datos clínicos");

        estado.set(200);

        Respuesta recuperada = consultar(casoDeUso, puerto);
        assertTrue(recuperada.exito(), casoDeUso + ": la consulta debe funcionar tras recuperarse el servidor");
        assertEquals(datos(casoDeUso), recuperada.cuerpo());
    }

    private void levantarServidor(int puerto, AtomicInteger estado) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext("/api/notificaciones", intercambio ->
                responder(intercambio, estado.get(), DATOS_CU03));
        servidor.createContext("/api/historial-pruebas", intercambio ->
                responder(intercambio, estado.get(), DATOS_CU04));
        servidor.start();
    }

    private static void responder(com.sun.net.httpserver.HttpExchange intercambio, int estado, String datos)
            throws IOException {
        String cuerpo = estado == 200 ? datos : CUERPO_ERROR;
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        intercambio.sendResponseHeaders(estado, bytes.length);
        intercambio.getResponseBody().write(bytes);
        intercambio.close();
    }

    private static Respuesta consultar(String casoDeUso, int puerto) throws IOException, InterruptedException {
        String url = "http://127.0.0.1:" + puerto + "/";
        if ("CU03".equals(casoDeUso)) {
            ClienteNotificacionesHttp.ResultadoHttp r =
                    new ClienteNotificacionesHttp(url, TOKEN).consultarNotificaciones();
            return new Respuesta(r.codigoHttp(), r.cuerpoJson(), r.esExito());
        }
        ClienteHistorialPruebasHttp.ResultadoHttp r =
                new ClienteHistorialPruebasHttp(url, TOKEN).consultarHistorial();
        return new Respuesta(r.codigoHttp(), r.cuerpoJson(), r.esExito());
    }

    private static String datos(String casoDeUso) {
        return "CU03".equals(casoDeUso) ? DATOS_CU03 : DATOS_CU04;
    }

    private static int puertoLibre() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 0, java.net.InetAddress.getLoopbackAddress())) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        }
    }

    private record Respuesta(int codigo, String cuerpo, boolean exito) {
    }
}
