package es.uclm.esi.iso2.B101.cliente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.cu20.ClienteTiposPruebaHttp;
import es.uclm.esi.iso2.B101.cliente.cu26.ClienteIntegracionesHttp;
import es.uclm.esi.iso2.B101.cliente.cu27.ClienteEstadisticasGlobalesHttp;
import es.uclm.esi.iso2.B101.cliente.cu27.ClienteEstadisticasGlobalesHttp.ErrorEstadisticasClienteException;
import es.uclm.esi.iso2.B101.cliente.cu27.EstadisticasGlobalesCliente;
import es.uclm.esi.iso2.B101.cliente.cu27.ReporteUsoCliente;
import es.uclm.esi.iso2.B101.cliente.cu27.SolicitudReporteUsoCliente;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integración cliente-servidor de CU27 sobre {@link AplicacionServidor} con login real (CU01),
 * creación de datos reales en CU20 y CU26, control de rol ADMINISTRADOR, auditoría (CU25) y logout.
 */
class Cu27EstadisticasGlobalesIntegracionTest {
    private static final Pattern TOKEN = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    private ServidorHTTP servidor;
    private URI base;
    private HttpClient http;

    @BeforeEach
    void setUp() throws Exception {
        RepositorioCitasMemoria repoCitas = new RepositorioCitasMemoria();
        repoCitas.guardar(new Cita("CIT-100", "paciente-1", "medico-1", "TAC", LocalDateTime.now()));
        servidor = AplicacionServidor.crearServidor(0, Clock.systemDefaultZone(), repoCitas);
        servidor.iniciar();
        base = URI.create("http://127.0.0.1:" + servidor.getPuerto());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        servidor.detener();
    }

    @Test
    void administradorGeneraEstadisticasYReportesConDatosRealesYAutorizacion() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenMedico = iniciarSesion("medico1", "medico123");
        String tokenPaciente = iniciarSesion("paciente1", "paciente123");
        String tokenAdmision = iniciarSesion("admision1", "admision123");

        try (ClienteTiposPruebaHttp clienteTipos =
                        new ClienteTiposPruebaHttp(base.toString(), tokenAdmin);
                ClienteIntegracionesHttp clienteIntegraciones =
                        new ClienteIntegracionesHttp(base).conToken(tokenAdmin);
                ClienteEstadisticasGlobalesHttp clienteStats =
                        new ClienteEstadisticasGlobalesHttp(base)) {
            assertEquals(201, clienteTipos.crearTipoPrueba(
                    "TAC Craneal", "TAC", "TC-1", "Sala 1", 25,
                    "Ayuno 4 horas", true, true, "Protección plomada", "URGENTE", true).codigoHttp());
            var integracion = clienteIntegraciones.crear(
                    "PACS Central", "RIS_PACS", "DICOM", "https://pacs.sescam.es/dicom", 30);
            clienteIntegraciones.activar(integracion.id());

            EstadisticasGlobalesCliente globales =
                    clienteStats.obtenerEstadisticasGlobales(tokenAdmin);
            assertEquals(4, globales.totalUsuarios());
            assertEquals(4, globales.usuariosActivos());
            assertEquals(1, globales.totalCitas());
            assertEquals(1, globales.citasPorEstado().get("PROGRAMADA"));
            assertEquals(1, globales.totalTiposPrueba());
            assertEquals(1, globales.tiposPruebaActivos());
            assertEquals(1, globales.totalIntegraciones());
            assertEquals(1, globales.integracionesActivas());
            assertTrue(globales.totalEventosAuditoria() >= 6);

            LocalDate hoy = LocalDate.now();
            ReporteUsoCliente reporte = clienteStats.generarReporteUso(
                    tokenAdmin,
                    new SolicitudReporteUsoCliente(
                            "Actividad diaria SESCAM", hoy.minusDays(1), hoy.plusDays(1),
                            null, null, "TODOS"));
            assertTrue(reporte.id().startsWith("REP-"));
            assertTrue(reporte.totalEventos() >= 6);
            assertEquals(4, reporte.usuariosUnicos());

            List<ReporteUsoCliente> listado = clienteStats.listarReportesUso(tokenAdmin);
            assertEquals(1, listado.size());
            assertEquals(reporte.id(), clienteStats.obtenerReporteUso(tokenAdmin, reporte.id()).id());

            assertEquals(401, assertThrows(ErrorEstadisticasClienteException.class,
                    () -> clienteStats.obtenerEstadisticasGlobales(null)).getCodigoHttp());
            assertEquals(403, assertThrows(ErrorEstadisticasClienteException.class,
                    () -> clienteStats.obtenerEstadisticasGlobales(tokenMedico)).getCodigoHttp());
            assertEquals(403, assertThrows(ErrorEstadisticasClienteException.class,
                    () -> clienteStats.listarReportesUso(tokenPaciente)).getCodigoHttp());
            assertEquals(403, assertThrows(ErrorEstadisticasClienteException.class,
                    () -> clienteStats.generarReporteUso(tokenAdmision, new SolicitudReporteUsoCliente(
                            "Intento admision", hoy, hoy, null, null, "TODOS"))).getCodigoHttp());

            String auditoria = consultarAuditoria(tokenAdmin);
            assertTrue(auditoria.contains("CONSULTAR_ESTADISTICAS_GLOBALES"));
            assertTrue(auditoria.contains("GENERAR_REPORTE_USO"));
            assertTrue(auditoria.contains("ACCESO_ESTADISTICAS_GLOBALES"));

            cerrarSesion(tokenAdmin);
            assertEquals(401, assertThrows(ErrorEstadisticasClienteException.class,
                    () -> clienteStats.obtenerEstadisticasGlobales(tokenAdmin)).getCodigoHttp());
        }
    }

    private String iniciarSesion(String usuario, String clave) throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(base.resolve("/api/auth/login"))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"" + usuario + "\",\"password\":\"" + clave + "\"}",
                        StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
        Matcher matcher = TOKEN.matcher(respuesta.body());
        assertTrue(matcher.find());
        return matcher.group(1);
    }

    private String consultarAuditoria(String token) throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(base.resolve("/api/auditoria"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
        return respuesta.body();
    }

    private void cerrarSesion(String token) throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(base.resolve("/api/auth/logout"))
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
    }
}
