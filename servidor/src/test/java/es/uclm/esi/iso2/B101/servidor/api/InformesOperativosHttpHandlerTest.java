package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Pruebas de la API HTTP de CU19 (tabla 6 del diseño de pruebas: CP-CU19-34 a 51). */
class InformesOperativosHttpHandlerTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);
    private static final String RUTA = "/api/informes-operativos";

    private HttpServer server;
    private URI base;
    private HttpClient http;
    private RepositorioAuditoriaAccesoMemoria auditoria;

    @BeforeEach
    void setUp() throws Exception {
        RepositorioHorariosMemoria horarios = new RepositorioHorariosMemoria();
        horarios.guardar(new HorarioOperativo("H1", TipoRecursoHorario.MEDICO, "med-\"A\"", DayOfWeek.MONDAY,
                LocalTime.of(8, 0), LocalTime.of(9, 0), 30, true, ""));
        RepositorioCitasMemoria citas = new RepositorioCitasMemoria();
        citas.guardar(new Cita("c1", "pac-1", "med-\"A\"", "TAC\ncráneo", LocalDateTime.of(2026, 12, 14, 8, 0), 30));
        auditoria = new RepositorioAuditoriaAccesoMemoria();
        AutorizadorInformesOperativos autorizador = cabecera -> {
            if ("Bearer admision".equals(cabecera)) {
                return AutorizadorInformesOperativos.Autorizacion.permitida("admision-1");
            }
            if ("Bearer medico".equals(cabecera)) {
                return AutorizadorInformesOperativos.Autorizacion.denegada("medico-1", "Solo ADMISION");
            }
            if ("Bearer roto".equals(cabecera)) {
                throw new IllegalStateException("fallo inesperado");
            }
            return AutorizadorInformesOperativos.Autorizacion.noAutenticado("Sesión requerida");
        };
        ServicioInformesOperativos servicio = new ServicioInformesOperativos(horarios, citas,
                new RepositorioListaEsperaMemoria(),
                new ServicioAgendasDiarias(horarios, citas, new RepositorioBloqueosAgendaMemoria(), RELOJ));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        InformesOperativosHttpHandler.registrarEn(server, servicio, autorizador, new ServicioAuditoria(auditoria, RELOJ));
        server.start();
        base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @ParameterizedTest(name = "{0}: {1} {2} con token {3} -> {4}")
    @CsvSource(nullValues = "NULL", delimiter = '|', value = {
        "CP-CU19-34 | GET    | ?desde=2026-12-14&hasta=2026-12-14            | admision | 200",
        "CP-CU19-35 | GET    | ?desde=2026-12-14&hasta=2026-12-14            | NULL     | 401",
        "CP-CU19-36 | GET    | ?desde=2026-12-14&hasta=2026-12-14            | otro     | 401",
        "CP-CU19-37 | GET    | ?desde=2026-12-14&hasta=2026-12-14            | medico   | 403",
        "CP-CU19-38 | POST   | ?desde=2026-12-14&hasta=2026-12-14            | admision | 405",
        "CP-CU19-39 | GET    | ''                                            | admision | 400",
        "CP-CU19-40 | GET    | ?desde=2026-12-14                             | admision | 400",
        "CP-CU19-41 | GET    | ?hasta=2026-12-14                             | admision | 400",
        "CP-CU19-42 | GET    | ?desde=14/12/2026&hasta=2026-12-14            | admision | 400",
        "CP-CU19-43 | GET    | ?desde=2026-12-15&hasta=2026-12-14            | admision | 400",
        "CP-CU19-44 | GET    | ?desde=2026-12-01&hasta=2027-03-03            | admision | 400",
        "CP-CU19-45 | GET    | ?desde=2026-12-14&hasta=2026-12-14&otro=1     | admision | 400",
        "CP-CU19-46 | GET    | ?desde=2026-12-14&desde=2026-12-14            | admision | 400",
        "CP-CU19-47 | GET    | ?desde&hasta=2026-12-14                       | admision | 400",
        "CP-CU19-48 | GET    | ?desde=&hasta=2026-12-14                      | admision | 400",
        "CP-CU19-49 | GET    | ?desde=2026-02-30&hasta=2026-03-01            | admision | 400",
        "CP-CU19-50 | GET    | ?desde=2026-12-14&hasta=2026-12-14            | roto     | 500",
    })
    void respondeConElCodigoHttpEsperado(String caso, String metodo, String consulta, String token, int esperado)
            throws Exception {
        HttpResponse<String> respuesta = enviar(metodo, RUTA + (consulta == null ? "" : consulta), token);
        assertEquals(esperado, respuesta.statusCode(), caso);
        assertTrue(respuesta.headers().firstValue("Content-Type").orElse("").startsWith("application/json"), caso);
        if (esperado == 405) {
            assertEquals("GET", respuesta.headers().firstValue("Allow").orElse(""), caso);
        }
    }

    @Test
    void cpCu19_51_devuelveElInformeEnJsonYLoAudita() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", RUTA + "?desde=2026-12-14&hasta=2026-12-14", "admision");
        assertEquals(200, respuesta.statusCode());
        String json = respuesta.body();
        assertTrue(json.startsWith("{\"desde\":\"2026-12-14\",\"hasta\":\"2026-12-14\""));
        assertTrue(json.contains("\"huecosLibres\":1,\"huecosOcupados\":1,\"huecosBloqueados\":0,\"porcentajeOcupacion\":50.00"));
        assertTrue(json.contains("\"medicoId\":\"med-\\\"A\\\"\""));
        assertTrue(json.contains("\"numeroEsperas\":0,\"mediaDias\":null"));
        assertTrue(json.contains("{\"prioridad\":\"URGENTE\",\"numeroEsperas\":0,\"mediaDias\":null}"));
        assertTrue(json.contains("\"tipoPrueba\":\"TAC\\ncráneo\",\"totalCitas\":1,\"canceladas\":0,\"porcentajeCancelacion\":0.00"));
        assertEquals("no-store", respuesta.headers().firstValue("Cache-Control").orElse(""));

        RegistroAuditoriaAcceso registro = auditoria.obtenerTodos().get(0);
        assertTrue(registro.exito());
        assertEquals("GENERAR_INFORME_OPERATIVO", registro.operacion());
        assertEquals("2026-12-14/2026-12-14", registro.recursoId());
    }

    @Test
    void cpCu19_52_auditaElRechazoPorRolYNoLaFaltaDeSesion() throws Exception {
        enviar("GET", RUTA + "?desde=2026-12-14&hasta=2026-12-14", null);
        assertTrue(auditoria.obtenerTodos().isEmpty());
        enviar("GET", RUTA + "?desde=2026-12-14&hasta=2026-12-14", "medico");
        RegistroAuditoriaAcceso registro = auditoria.obtenerTodos().get(0);
        assertFalse(registro.exito());
        assertEquals("ROL_ADMISION_REQUERIDO", registro.motivo());
        assertEquals(404, enviar("GET", RUTA + "/otra", "admision").statusCode());
    }

    @Test
    void cpCu19_53_leerParametrosRechazaConsultasMalFormadas() {
        assertEquals(Map.of("desde", "2026-12-14", "hasta", "2026-12-15"),
                InformesOperativosHttpHandler.leerParametros("hasta=2026-12-15&desde=2026-12-14"));
        assertThrows(IllegalArgumentException.class, () -> InformesOperativosHttpHandler.leerParametros(null));
        assertThrows(IllegalArgumentException.class, () -> InformesOperativosHttpHandler.leerParametros(""));
        assertThrows(IllegalArgumentException.class, () -> InformesOperativosHttpHandler.leerParametros("=x"));
        assertThrows(IllegalArgumentException.class,
                () -> InformesOperativosHttpHandler.leerParametros("desde=" + "1".repeat(300)));
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(base.resolve(ruta));
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
