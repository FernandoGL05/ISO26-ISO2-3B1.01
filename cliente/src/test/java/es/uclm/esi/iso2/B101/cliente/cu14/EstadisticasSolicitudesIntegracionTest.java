package es.uclm.esi.iso2.B101.cliente.cu14;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.JsonUtil;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EstadisticasSolicitudesIntegracionTest {
    private ServidorHTTP servidor;
    private HttpClient clienteHttp;
    private String urlBase;

    @BeforeEach
    void iniciarServidorReal() throws Exception {
        servidor = AplicacionServidor.crearServidor(
                0,
                Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC),
                new RepositorioCitasMemoria());
        servidor.iniciar();
        urlBase = "http://127.0.0.1:" + servidor.getPuerto();
        clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @AfterEach
    void detenerServidor() {
        if (clienteHttp != null) {
            clienteHttp.close();
        }
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void consultaEstadisticasConLoginRealDeMedicoYDevuelveVaciosSinDatos() throws Exception {
        String token = iniciarSesion("medico1", "medico123");
        try (var cliente = new ClienteEstadisticasSolicitudesHttp(urlBase, token)) {
            var respuesta = cliente.consultar();

            assertEquals(200, respuesta.codigoHttp());
            assertTrue(respuesta.cuerpoJson().contains("\"numeroEsperas\":0"));
            assertTrue(respuesta.cuerpoJson().contains("\"usoRecursos\":[]"));
            assertTrue(respuesta.cuerpoJson().contains("\"porcentaje\":null"));

            assertEquals(200, pedir(
                    "POST", "/api/auth/logout", null, token).statusCode());
            assertEquals(401, cliente.consultar().codigoHttp());
        }
    }

    private String iniciarSesion(String usuario, String contrasena) throws Exception {
        String cuerpo = JsonUtil.aJson(Map.of(
                "username", usuario,
                "password", contrasena));
        HttpResponse<String> respuesta = pedir("POST", "/api/auth/login", cuerpo, null);
        assertEquals(200, respuesta.statusCode());
        return JsonUtil.parsearObjetoPlano(respuesta.body()).get("token");
    }

    private HttpResponse<String> pedir(
            String metodo, String ruta, String cuerpo, String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        if (cuerpo != null) {
            peticion.header("Content-Type", "application/json; charset=utf-8");
        }
        return clienteHttp.send(
                peticion.method(
                        metodo,
                        cuerpo == null
                                ? HttpRequest.BodyPublishers.noBody()
                                : HttpRequest.BodyPublishers.ofString(
                                        cuerpo, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
