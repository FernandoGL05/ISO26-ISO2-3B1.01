package es.uclm.esi.iso2.B101.cliente.cu15;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.comunicacion.JsonClienteUtil;
import es.uclm.esi.iso2.B101.cliente.cu15.ClienteGestionPacientesHttp.DatosPaciente;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GestionPacientesClienteServidorIntegracionTest {
    @Test
    void gestionaElCicloDelPacienteYAplicaLaAutorizacion() throws Exception {
        conServidor((http, clienteAdmision, clientePaciente, baseUrl) -> {
            var alta = clienteAdmision.darDeAlta(datos(
                    "12345678Z", "Ana", "García", "ana@example.com"));
            assertEquals(201, alta.codigoHttp());
            assertTrue(alta.esExito());
            Map<String, String> campos = JsonClienteUtil.parsearObjetoPlano(
                    alta.cuerpoJson());
            String id = campos.get("id");
            assertEquals("12345678Z", campos.get("dni"));
            assertEquals("true", campos.get("activo"));

            var consulta = clienteAdmision.consultar(id);
            assertEquals(200, consulta.codigoHttp());

            var modificacion = clienteAdmision.modificar(
                    id, datos("12345678Z", "Ana María", "García López",
                            "ana.maria@example.com"));
            assertEquals(200, modificacion.codigoHttp());
            assertTrue(modificacion.cuerpoJson().contains("Ana María"));

            var listado = clienteAdmision.consultarTodos();
            assertEquals(200, listado.codigoHttp());
            assertTrue(listado.cuerpoJson().contains(id));

            var baja = clienteAdmision.darDeBaja(id);
            assertEquals(200, baja.codigoHttp());
            assertTrue(baja.cuerpoJson().contains("\"activo\":false"));
            assertEquals(409, clienteAdmision.darDeBaja(id).codigoHttp());
            assertEquals(409, clienteAdmision.darDeAlta(datos(
                    "12345678Z", "Otra", "Persona", "otra@example.com"))
                    .codigoHttp());

            var accesoPaciente = clientePaciente.consultarTodos();
            assertEquals(403, accesoPaciente.codigoHttp());
            assertFalse(accesoPaciente.esExito());
        });
    }

    @Test
    void rechazaDatosInvalidosYFaltaDeAutenticacion() throws Exception {
        conServidor((http, clienteAdmision, clientePaciente, baseUrl) -> {
            var invalido = clienteAdmision.darDeAlta(datos(
                    "12345678A", "Ana", "García", "ana@example.com"));
            assertEquals(400, invalido.codigoHttp());

            HttpRequest sinToken = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/pacientes"))
                    .GET()
                    .build();
            HttpResponse<String> respuesta = http.send(
                    sinToken,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertEquals(401, respuesta.statusCode());
        });
    }

    private static void conServidor(Escenario escenario) throws Exception {
        try (HttpClient http = HttpClient.newHttpClient()) {
            ServidorHTTP servidor = AplicacionServidor.crearServidor(0);
            try {
                servidor.iniciar();
                String baseUrl = "http://127.0.0.1:" + servidor.getPuerto();
                try (ClienteGestionPacientesHttp clienteAdmision =
                                new ClienteGestionPacientesHttp(
                                        baseUrl,
                                        iniciarSesion(
                                                http, baseUrl,
                                                "admision1", "admision123"));
                        ClienteGestionPacientesHttp clientePaciente =
                                new ClienteGestionPacientesHttp(
                                        baseUrl,
                                        iniciarSesion(
                                                http, baseUrl,
                                                "paciente1", "paciente123"))) {
                    escenario.ejecutar(
                            http, clienteAdmision, clientePaciente, baseUrl);
                }
            } finally {
                servidor.detener();
            }
        }
    }

    private static String iniciarSesion(
            HttpClient http, String baseUrl, String usuario, String contrasena)
            throws Exception {
        String cuerpo = "{\"username\":\"" + usuario
                + "\",\"password\":\"" + contrasena + "\"}";
        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        HttpResponse<String> respuesta = http.send(
                peticion,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, respuesta.statusCode());
        return JsonClienteUtil.parsearObjetoPlano(respuesta.body())
                .get("token");
    }

    private static DatosPaciente datos(
            String dni, String nombre, String apellidos, String correo) {
        return new DatosPaciente(
                dni, nombre, apellidos, LocalDate.of(1990, 4, 12),
                "+34 600 123 456", correo, "Calle Mayor 1");
    }

    @FunctionalInterface
    private interface Escenario {
        void ejecutar(
                HttpClient http,
                ClienteGestionPacientesHttp clienteAdmision,
                ClienteGestionPacientesHttp clientePaciente,
                String baseUrl) throws Exception;
    }
}
