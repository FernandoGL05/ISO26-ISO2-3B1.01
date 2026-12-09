package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPoliticasCitacionMemoria;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPoliticasCitacion;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PoliticasCitacionHttpHandlerTest {

    private static final String TOKEN_ADMIN = "token-admin";
    private static final String TOKEN_MEDICO = "token-medico";

    private HttpServer servidor;
    private URI baseUri;
    private HttpClient http;
    private ServicioAuditoria auditoria;

    @BeforeEach
    void setUp() throws IOException {
        ServicioPoliticasCitacion servicio =
                new ServicioPoliticasCitacion(
                        new RepositorioPoliticasCitacionMemoria());
        auditoria = new ServicioAuditoria(
                new RepositorioAuditoriaAccesoMemoria());
        AutorizadorPoliticasCitacion autorizador = cabecera -> switch (cabecera) {
            case "Bearer " + TOKEN_ADMIN ->
                Optional.of(new IdentidadAutenticada(
                        "USR-004", Rol.ADMINISTRADOR));
            case "Bearer " + TOKEN_MEDICO ->
                Optional.of(new IdentidadAutenticada(
                        "USR-002", Rol.MEDICO));
            default -> Optional.empty();
        };

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        PoliticasCitacionHttpHandler.registrarEn(
                servidor, servicio, autorizador, auditoria);
        servidor.start();
        baseUri = URI.create(
                "http://127.0.0.1:" + servidor.getAddress().getPort());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void consultaActualizaYAuditaElOrden() throws Exception {
        HttpResponse<String> inicial = enviar(
                "GET", "/api/politicas-citacion", null, TOKEN_ADMIN);
        assertEquals(200, inicial.statusCode());
        assertEquals(
                "[\"URGENTE\",\"PREFERENTE\",\"ORDINARIA\"]",
                inicial.body());

        String nuevoOrden = "[\"ORDINARIA\",\"URGENTE\",\"PREFERENTE\"]";
        HttpResponse<String> actualizado = enviar(
                "PUT", "/api/politicas-citacion", nuevoOrden, TOKEN_ADMIN);
        assertEquals(200, actualizado.statusCode());
        assertEquals(nuevoOrden, actualizado.body());

        HttpResponse<String> consultado = enviar(
                "GET", "/api/politicas-citacion", null, TOKEN_ADMIN);
        assertEquals(200, consultado.statusCode());
        assertEquals(nuevoOrden, consultado.body());
        assertTrue(auditoria.consultarTodos().stream()
                .anyMatch(registro ->
                        "ACTUALIZAR_POLITICAS_CITACION".equals(
                                registro.operacion())
                                && registro.exito()));
    }

    @Test
    void exigeAdministradorYRechazaOrdenesInvalidos() throws Exception {
        assertEquals(
                401,
                enviar("GET", "/api/politicas-citacion", null, null)
                        .statusCode());
        assertEquals(
                403,
                enviar(
                        "GET",
                        "/api/politicas-citacion",
                        null,
                        TOKEN_MEDICO).statusCode());
        assertTrue(auditoria.consultarTodos().stream()
                .anyMatch(registro ->
                        "ROL_ADMINISTRADOR_REQUERIDO".equals(
                                registro.motivo())
                                && !registro.exito()));

        assertEquals(
                400,
                enviar(
                        "PUT",
                        "/api/politicas-citacion",
                        "[\"URGENTE\",\"URGENTE\",\"ORDINARIA\"]",
                        TOKEN_ADMIN).statusCode());
        assertEquals(
                405,
                enviar(
                        "POST",
                        "/api/politicas-citacion",
                        null,
                        TOKEN_ADMIN).statusCode());

        HttpResponse<String> sinCambios = enviar(
                "GET", "/api/politicas-citacion", null, TOKEN_ADMIN);
        assertEquals(200, sinCambios.statusCode());
        assertEquals(
                "[\"URGENTE\",\"PREFERENTE\",\"ORDINARIA\"]",
                sinCambios.body());
    }

    private HttpResponse<String> enviar(
            String metodo,
            String ruta,
            String cuerpo,
            String token) throws Exception {
        HttpRequest.Builder builder =
                HttpRequest.newBuilder(baseUri.resolve(ruta));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (cuerpo != null) {
            builder.header("Content-Type", "application/json; charset=utf-8")
                    .method(
                            metodo,
                            HttpRequest.BodyPublishers.ofString(cuerpo));
        } else {
            builder.method(
                    metodo, HttpRequest.BodyPublishers.noBody());
        }
        return http.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
