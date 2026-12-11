package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesDiagnosticas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Pruebas HTTP del CU10: filtro por estado y cambio de estado. */
class PrescripcionesPruebasEstadoHttpHandlerTest {
    private static final String RUTA = "/api/prescripciones-pruebas";

    private HttpServer servidor;
    private HttpClient cliente;
    private ServicioPrescripcionesDiagnosticas servicio;
    private ServicioAuditoria auditoria;

    @BeforeEach
    void iniciar() throws IOException {
        AtomicInteger ids = new AtomicInteger();
        servicio = new ServicioPrescripcionesDiagnosticas(
                new RepositorioPrescripcionesDiagnosticasMemoria(),
                Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC),
                (medico, paciente) -> true,
                () -> "s-" + ids.getAndIncrement());
        auditoria = new ServicioAuditoria(new RepositorioAuditoriaAccesoMemoria());
        AutorizadorPrescripcionesDiagnosticas autorizador = cabecera -> switch (cabecera) {
            case "Bearer medico-1" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(true, "medico-1", "USR-002"));
            case "Bearer medico-2" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(true, "medico-2", "USR-006"));
            case "Bearer paciente" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(false, null, "USR-001"));
            default -> Optional.empty();
        };
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        PrescripcionesPruebasHttpHandler.registrarEn(servidor, servicio, autorizador, auditoria);
        servidor.start();
        cliente = HttpClient.newHttpClient();
        servicio.prescribir("medico-1", "paciente-1", "RM", "I", "J", PrioridadPrueba.ORDINARIA);
        servicio.prescribir("medico-1", "paciente-1", "TAC", "I", "J", PrioridadPrueba.URGENTE);
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    @Test
    @DisplayName("CU10: cancela con motivo, devuelve 200 y lo audita")
    void cancelaConMotivo() throws Exception {
        var respuesta = enviar("POST", RUTA + "/s-0/estado", "Bearer medico-1",
                "{\"estado\":\"CANCELADA\",\"motivo\":\"Ya no es necesaria\"}");

        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"estado\":\"CANCELADA\""));
        assertTrue(respuesta.body().contains("\"motivoEstado\":\"Ya no es necesaria\""));
        var registro = auditoria.consultarTodos().get(auditoria.consultarTodos().size() - 1);
        assertEquals("CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA", registro.operacion());
        assertEquals("s-0", registro.recursoId());
        assertTrue(registro.exito());
    }

    @Test
    @DisplayName("CU10: filtra la lista por estado")
    void filtraPorEstado() throws Exception {
        enviar("POST", RUTA + "/s-0/estado", "Bearer medico-1", "{\"estado\":\"CITADA\"}");

        var citadas = enviar("GET", RUTA + "?estado=CITADA", "Bearer medico-1", null);
        var pendientes = enviar("GET", RUTA + "?estado=PENDIENTE", "Bearer medico-1", null);
        var todas = enviar("GET", RUTA, "Bearer medico-1", null);

        assertEquals(200, citadas.statusCode());
        assertTrue(citadas.body().contains("\"id\":\"s-0\""));
        assertFalse(citadas.body().contains("\"id\":\"s-1\""));
        assertTrue(pendientes.body().contains("\"id\":\"s-1\""));
        assertFalse(pendientes.body().contains("\"id\":\"s-0\""));
        assertTrue(todas.body().contains("s-0") && todas.body().contains("s-1"));
    }

    @Test
    @DisplayName("CU10: transición no permitida devuelve 409 y no cambia el estado")
    void transicionNoPermitida() throws Exception {
        var respuesta = enviar("POST", RUTA + "/s-0/estado", "Bearer medico-1", "{\"estado\":\"REALIZADA\"}");

        assertEquals(409, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"codigoError\":\"CONFLICTO\""));
        assertEquals("PENDIENTE", servicio.consultarDetalle("medico-1", "s-0").getEstado().name());
        var registro = auditoria.consultarTodos().get(auditoria.consultarTodos().size() - 1);
        assertFalse(registro.exito());
        assertEquals("TRANSICION_NO_PERMITIDA", registro.motivo());
    }

    @Test
    @DisplayName("CU10: solicitud ajena o inexistente devuelve 404 y se audita")
    void ajenaOInexistente() throws Exception {
        var ajena = enviar("POST", RUTA + "/s-0/estado", "Bearer medico-2",
                "{\"estado\":\"CANCELADA\",\"motivo\":\"m\"}");
        var inexistente = enviar("POST", RUTA + "/nada/estado", "Bearer medico-1",
                "{\"estado\":\"CANCELADA\",\"motivo\":\"m\"}");

        assertEquals(404, ajena.statusCode());
        assertEquals(404, inexistente.statusCode());
        assertEquals("PENDIENTE", servicio.consultarDetalle("medico-1", "s-0").getEstado().name());
        var registro = auditoria.consultarTodos().get(auditoria.consultarTodos().size() - 1);
        assertEquals("NO_ENCONTRADO_O_NO_AUTORIZADO", registro.motivo());
    }

    @ParameterizedTest(name = "{0}: autorización={1} -> {2}")
    @CsvSource({
        "HTTP-CU10-54, '',                401",
        "HTTP-CU10-55, Bearer invalido,   401",
        "HTTP-CU10-56, Bearer paciente,   403"
    })
    @DisplayName("CU10: exige sesión válida con rol médico")
    void exigeSesionMedico(String caso, String autorizacion, int esperado) throws Exception {
        var respuesta = enviar("POST", RUTA + "/s-0/estado", autorizacion,
                "{\"estado\":\"CANCELADA\",\"motivo\":\"m\"}");

        assertEquals(esperado, respuesta.statusCode(), caso);
        assertEquals("PENDIENTE", servicio.consultarDetalle("medico-1", "s-0").getEstado().name(), caso);
    }

    @ParameterizedTest(name = "{0}: cuerpo={1} -> 400")
    @CsvSource(delimiter = '|', value = {
        "HTTP-CU10-57 | {\"estado\":\"CANCELADA\"}",
        "HTTP-CU10-58 | {\"estado\":\"CANCELADA\",\"motivo\":\"  \"}",
        "HTTP-CU10-59 | {\"estado\":\"XYZ\"}",
        "HTTP-CU10-60 | {\"motivo\":\"m\"}",
        "HTTP-CU10-61 | {\"estado\":\"CITADA\",\"otro\":\"x\"}",
        "HTTP-CU10-62 | no es json"
    })
    @DisplayName("CU10: rechaza cuerpos inválidos con 400")
    void rechazaCuerposInvalidos(String caso, String cuerpo) throws Exception {
        var respuesta = enviar("POST", RUTA + "/s-0/estado", "Bearer medico-1", cuerpo);

        assertEquals(400, respuesta.statusCode(), caso);
        assertTrue(respuesta.body().contains("\"codigoError\":\"SOLICITUD_INVALIDA\""), caso);
    }

    @ParameterizedTest(name = "{0}: {1} {2} -> {3}")
    @CsvSource({
        "HTTP-CU10-63, GET,  /api/prescripciones-pruebas?estado=XYZ,         400",
        "HTTP-CU10-64, GET,  /api/prescripciones-pruebas?estado=CITADA&a=b,  400",
        "HTTP-CU10-65, GET,  /api/prescripciones-pruebas/s-0?estado=CITADA,  400",
        "HTTP-CU10-66, GET,  /api/prescripciones-pruebas/s-0/estado,         405",
        "HTTP-CU10-67, POST, /api/prescripciones-pruebas/s-0/otra,           404"
    })
    @DisplayName("CU10: valida filtro, rutas y métodos")
    void validaRutas(String caso, String metodo, String ruta, int esperado) throws Exception {
        var respuesta = enviar(metodo, ruta, "Bearer medico-1", "POST".equals(metodo) ? "{}" : null);

        assertEquals(esperado, respuesta.statusCode(), caso);
        if (esperado == 405) {
            assertEquals("POST", respuesta.headers().firstValue("Allow").orElse(""), caso);
        }
    }

    @Test
    @DisplayName("CU10: exige application/json al cambiar el estado")
    void exigeJson() throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(uri(RUTA + "/s-0/estado"))
                .header("Authorization", "Bearer medico-1")
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("{\"estado\":\"CITADA\"}"))
                .build();

        assertEquals(400, cliente.send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    private URI uri(String ruta) {
        return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta);
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String autorizacion, String cuerpo)
            throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(uri(ruta));
        if (autorizacion != null && !autorizacion.isEmpty()) {
            peticion.header("Authorization", autorizacion);
        }
        if (cuerpo == null) {
            peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            peticion.header("Content-Type", "application/json")
                    .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        }
        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }
}
