package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioNecesidadesCitaSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPruebaMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasSolicitudes;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesDiagnosticas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesSeguimiento;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EstadisticasSolicitudesHttpHandlerTest {
    private static final String RUTA = "/api/estadisticas-solicitudes";

    private HttpServer servidor;
    private HttpClient cliente;
    private ServicioAuditoria auditoria;
    private String urlBase;

    @BeforeEach
    void iniciarServidorTemporal() throws IOException {
        var servicioSolicitudes = new ServicioPrescripcionesDiagnosticas(
                new RepositorioPrescripcionesDiagnosticasMemoria(),
                Clock.systemUTC(),
                (medico, paciente) -> true);
        var servicioSeguimiento = new ServicioPrescripcionesSeguimiento(
                new RepositorioPrescripcionesSeguimientoMemoria(),
                new RepositorioNecesidadesCitaSeguimientoMemoria(),
                Clock.systemUTC(),
                (medico, paciente) -> true);
        var servicioEstadisticas = new ServicioEstadisticasSolicitudes(
                servicioSolicitudes,
                new RepositorioHistorialPruebasMemoria(),
                servicioSeguimiento,
                new RepositorioTiposPruebaMemoria());
        auditoria = new ServicioAuditoria(new RepositorioAuditoriaAccesoMemoria());
        AutorizadorPrescripcionesDiagnosticas autorizador = cabecera -> switch (cabecera) {
            case "Bearer medico" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            true, "medico-1", "USR-002"));
            case "Bearer sin-rol" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            false, null, "USR-001"));
            case "Bearer sin-asociacion" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            true, null, "USR-003"));
            default -> Optional.empty();
        };
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        EstadisticasSolicitudesHttpHandler.registrarEn(
                servidor, servicioEstadisticas, autorizador, auditoria);
        servidor.start();
        urlBase = "http://127.0.0.1:" + servidor.getAddress().getPort();
        cliente = HttpClient.newHttpClient();
    }

    @AfterEach
    void detenerServidorTemporal() {
        servidor.stop(0);
        cliente.close();
    }

    @Test
    void responde401CuandoFaltaLaSesionOEsInvalida() throws Exception {
        assertEquals(401, enviar(null).statusCode());
        assertEquals(401, enviar("Bearer invalido").statusCode());
    }

    @Test
    void responde403YAuditaCuandoNoEsMedicoONoTieneAsociacion() throws Exception {
        assertEquals(403, enviar("Bearer sin-rol").statusCode());
        assertEquals(403, enviar("Bearer sin-asociacion").statusCode());

        var registros = auditoria.consultarTodos();
        assertEquals(2, registros.size());
        assertEquals("ROL_MEDICO_REQUERIDO", registros.get(0).motivo());
        assertEquals("MEDICO_NO_ASOCIADO", registros.get(1).motivo());
    }

    @Test
    void respondeLasEstadisticasVaciasYRegistraLaConsulta() throws Exception {
        HttpResponse<String> respuesta = enviar("Bearer medico");

        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/json"));
        assertTrue(respuesta.body().contains("\"numeroEsperas\":0"));
        assertTrue(respuesta.body().contains("\"usoRecursos\":[]"));
        assertTrue(respuesta.body().contains("\"porcentaje\":null"));
        var registro = auditoria.consultarTodos().get(0);
        assertEquals("USR-002", registro.usuarioId());
        assertEquals("CONSULTAR_ESTADISTICAS_SOLICITUDES", registro.operacion());
        assertEquals("ESTADISTICAS_SOLICITUDES", registro.tipoRecurso());
        assertEquals("medico-1", registro.recursoId());
        assertTrue(registro.exito());
    }

    private HttpResponse<String> enviar(String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(urlBase + RUTA))
                .header("Accept", "application/json");
        if (token != null) {
            peticion.header("Authorization", token);
        }
        return cliente.send(
                peticion.GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
