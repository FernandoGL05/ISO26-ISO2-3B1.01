package es.uclm.esi.iso2.B101.cliente.cu23;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.JsonUtil;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PoliticasCitacionIntegracionTest {

    private ServidorHTTP servidor;
    private HttpClient clienteHttp;
    private String urlBase;

    @BeforeEach
    void preparar() throws Exception {
        servidor = AplicacionServidor.crearServidor(0);
        servidor.iniciar();
        urlBase = "http://127.0.0.1:" + servidor.getPuerto();
        clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @AfterEach
    void cerrar() {
        if (clienteHttp != null) {
            clienteHttp.close();
        }
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void consultaActualizaYAplicaAutorizacionConLaAplicacionReal()
            throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenMedico = iniciarSesion("medico1", "medico123");

        try (ClientePoliticasCitacionHttp clienteAdmin =
                        new ClientePoliticasCitacionHttp(urlBase, tokenAdmin);
                ClientePoliticasCitacionHttp clienteMedico =
                        new ClientePoliticasCitacionHttp(urlBase, tokenMedico)) {
            assertEquals(
                    "[\"URGENTE\",\"PREFERENTE\",\"ORDINARIA\"]",
                    clienteAdmin.consultarOrden().cuerpoJson());

            var actualizada = clienteAdmin.actualizarOrden(
                    List.of("ORDINARIA", "URGENTE", "PREFERENTE"));
            assertEquals(200, actualizada.codigoHttp());
            assertEquals(
                    "[\"ORDINARIA\",\"URGENTE\",\"PREFERENTE\"]",
                    clienteAdmin.consultarOrden().cuerpoJson());

            assertEquals(
                    403, clienteMedico.consultarOrden().codigoHttp());

            HttpResponse<String> registros = pedir(
                    "GET", "/api/auditoria", null, tokenAdmin);
            assertEquals(200, registros.statusCode());
            assertTrue(registros.body().contains(
                    "ACTUALIZAR_POLITICAS_CITACION"));
        }
    }

    private String iniciarSesion(String usuario, String contrasena)
            throws Exception {
        String cuerpo = JsonUtil.aJson(
                Map.of("username", usuario, "password", contrasena));
        HttpResponse<String> respuesta = pedir(
                "POST", "/api/auth/login", cuerpo, null);
        assertEquals(200, respuesta.statusCode());
        return JsonUtil.parsearObjetoPlano(respuesta.body()).get("token");
    }

    private HttpResponse<String> pedir(
            String metodo,
            String ruta,
            String cuerpo,
            String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        if (cuerpo != null) {
            peticion.header(
                    "Content-Type", "application/json; charset=utf-8");
        }
        peticion.method(
                metodo,
                cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(
                                cuerpo, StandardCharsets.UTF_8));
        return clienteHttp.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8));
    }
}
