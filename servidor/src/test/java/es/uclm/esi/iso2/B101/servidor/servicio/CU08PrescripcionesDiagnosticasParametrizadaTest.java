package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos parametrizados CP-CU08-xx del diseño retrospectivo de CU08.
 */
class CU08PrescripcionesDiagnosticasParametrizadaTest {
    private static final LocalDateTime FECHA =
            LocalDateTime.of(2026, 11, 22, 10, 0);
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-11-22T10:00:00Z"), ZoneOffset.UTC);

    private RepositorioPrescripcionesDiagnosticasMemoria repositorio;
    private ServicioPrescripcionesDiagnosticas servicio;
    private AtomicInteger siguienteId;

    @BeforeEach
    void preparar() {
        repositorio = new RepositorioPrescripcionesDiagnosticasMemoria();
        siguienteId = new AtomicInteger();
        servicio = new ServicioPrescripcionesDiagnosticas(
                repositorio,
                RELOJ,
                new PoliticaPrescripcionDiagnosticaPorVinculo(Map.of(
                        "medico-1", Set.of("paciente-1"),
                        "medico-2", Set.of("paciente-2"))),
                () -> "solicitud-" + siguienteId.incrementAndGet());
    }

    @ParameterizedTest(name = "{0}: medico={1}, paciente={2}, tipo={3}, indicacion={4}, justificacion={5}, prioridad={6} -> {7}")
    @CsvSource({
        "CP-CU08-01, medico-1, paciente-1, TAC, Dolor, Descartar lesión, URGENTE, OK",
        "CP-CU08-02, medico-1, paciente-1, RM, Indicación, Justificación, PREFERENTE, OK",
        "CP-CU08-03, medico-1, paciente-1, TAC, Indicación, Justificación, ORDINARIA, OK"
    })
    void creaPrescripcionValidaConCadaPrioridad(
            String caso, String medicoId, String pacienteId, String tipoPrueba,
            String indicacion, String justificacion, PrioridadPrueba prioridad,
            String esperado) {
        SolicitudPruebaDiagnostica solicitud = servicio.prescribir(
                medicoId, pacienteId, tipoPrueba, indicacion, justificacion, prioridad);

        assertEquals("solicitud-" + siguienteId.get(), solicitud.getId(), caso);
        assertEquals(medicoId, solicitud.getMedicoId(), caso);
        assertEquals(pacienteId, solicitud.getPacienteId(), caso);
        assertEquals(tipoPrueba, solicitud.getTipoPrueba(), caso);
        assertEquals(indicacion, solicitud.getIndicacionClinica(), caso);
        assertEquals(justificacion, solicitud.getJustificacion(), caso);
        assertEquals(prioridad, solicitud.getPrioridad(), caso);
        assertEquals(FECHA, solicitud.getFecha(), caso);
        assertEquals(es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba.PENDIENTE,
                solicitud.getEstado(), caso);
        assertTrue(repositorio.buscarPorId(solicitud.getId()).isPresent(), caso);
    }

    @ParameterizedTest(name = "{0}: {1}={2} -> ERROR_ARGUMENTO")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU08-04, medicoId, NULL",
        "CP-CU08-05, medicoId, ''",
        "CP-CU08-06, medicoId, '   '",
        "CP-CU08-07, pacienteId, NULL",
        "CP-CU08-08, pacienteId, ''",
        "CP-CU08-09, pacienteId, '   '",
        "CP-CU08-10, tipoPrueba, NULL",
        "CP-CU08-11, tipoPrueba, ''",
        "CP-CU08-12, tipoPrueba, '   '",
        "CP-CU08-13, indicacionClinica, NULL",
        "CP-CU08-14, indicacionClinica, ''",
        "CP-CU08-15, indicacionClinica, '   '",
        "CP-CU08-16, justificacion, NULL",
        "CP-CU08-17, justificacion, ''",
        "CP-CU08-18, justificacion, '   '"
    })
    void rechazaParametroObligatorioInvalido(
            String caso, String parametro, String valor) {
        String medicoId = "medico-1";
        String pacienteId = "paciente-1";
        String tipoPrueba = "TAC";
        String indicacion = "Dolor persistente";
        String justificacion = "Descartar lesión";

        if ("medicoId".equals(parametro)) medicoId = valor;
        if ("pacienteId".equals(parametro)) pacienteId = valor;
        if ("tipoPrueba".equals(parametro)) tipoPrueba = valor;
        if ("indicacionClinica".equals(parametro)) indicacion = valor;
        if ("justificacion".equals(parametro)) justificacion = valor;

        String finalMedicoId = medicoId;
        String finalPacienteId = pacienteId;
        String finalTipoPrueba = tipoPrueba;
        String finalIndicacion = indicacion;
        String finalJustificacion = justificacion;
        assertThrows(IllegalArgumentException.class,
                () -> servicio.prescribir(
                        finalMedicoId, finalPacienteId, finalTipoPrueba,
                        finalIndicacion, finalJustificacion, PrioridadPrueba.URGENTE),
                caso);
        assertTrue(repositorio.buscarPorMedicoId("medico-1").isEmpty(), caso);
    }

    @ParameterizedTest(name = "{0}: prioridad=null -> ERROR_ARGUMENTO")
    @CsvSource("CP-CU08-19")
    void rechazaPrioridadNulaEnElServicio(String caso) {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.prescribir(
                        "medico-1", "paciente-1", "TAC",
                        "Dolor persistente", "Descartar lesión", null),
                caso);
    }

    @ParameterizedTest(name = "{0}: medico={1}, paciente={2} -> NO_PERMITIDO")
    @CsvSource({
        "CP-CU08-20, medico-1, paciente-2",
        "CP-CU08-21, medico-2, paciente-1"
    })
    void rechazaPacientesFueraDelVinculo(
            String caso, String medicoId, String pacienteId) {
        assertThrows(PrescripcionNoPermitidaException.class,
                () -> servicio.prescribir(
                        medicoId, pacienteId, "TAC",
                        "Dolor persistente", "Descartar lesión",
                        PrioridadPrueba.URGENTE),
                caso);
        assertTrue(repositorio.buscarPorMedicoId(medicoId).isEmpty(), caso);
    }

    @ParameterizedTest(name = "{0}: consulta={1} -> {2}")
    @CsvSource({
        "CP-CU08-22, vacia, VACIA",
        "CP-CU08-28, lista_medico_null, ERROR_ARGUMENTO",
        "CP-CU08-29, lista_medico_vacio, ERROR_ARGUMENTO",
        "CP-CU08-30, lista_medico_espacios, ERROR_ARGUMENTO"
    })
    void consultaListasYValidaMedico(String caso, String consulta, String esperado) {
        if ("VACIA".equals(esperado)) {
            assertTrue(servicio.consultarSolicitudes("medico-1").isEmpty(), caso);
        } else {
            String medicoId = consulta.contains("null") ? null
                    : consulta.contains("vacio") ? "" : "   ";
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarSolicitudes(medicoId), caso);
        }
    }

    @ParameterizedTest(name = "{0}: fechas=10:00/09:00 -> reciente primero")
    @CsvSource("CP-CU08-23")
    void ordenaConsultaPorFechaDescendente(String caso) {
        SolicitudPruebaDiagnostica antigua = solicitud(
                "solicitud-antigua", FECHA.minusHours(1));
        SolicitudPruebaDiagnostica reciente = solicitud(
                "solicitud-reciente", FECHA);
        repositorio.guardar(antigua);
        repositorio.guardar(reciente);

        assertEquals("solicitud-reciente",
                servicio.consultarSolicitudes("medico-1").get(0).getId(), caso);
    }

    @ParameterizedTest(name = "{0}: empata ids solicitud-b/solicitud-a")
    @CsvSource("CP-CU08-24")
    void desempataFechaIgualPorIdentificadorAscendente(String caso) {
        repositorio.guardar(solicitud("solicitud-b", FECHA));
        repositorio.guardar(solicitud("solicitud-a", FECHA));

        assertEquals("solicitud-a",
                servicio.consultarSolicitudes("medico-1").get(0).getId(), caso);
    }

    @ParameterizedTest(name = "{0}: detalle={1} -> {2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU08-25, propio, OK",
        "CP-CU08-26, ajeno, NO_ENCONTRADO",
        "CP-CU08-27, inexistente, NO_ENCONTRADO",
        "CP-CU08-31, NULL, ERROR_ARGUMENTO",
        "CP-CU08-32, '', ERROR_ARGUMENTO",
        "CP-CU08-33, '   ', ERROR_ARGUMENTO"
    })
    void consultaDetalleAislado(
            String caso, String tipoDetalle, String esperado) {
        SolicitudPruebaDiagnostica propia = solicitud("solicitud-1", FECHA);
        repositorio.guardar(propia);

        if ("OK".equals(esperado)) {
            assertEquals(propia,
                    servicio.consultarDetalle("medico-1", "solicitud-1"), caso);
        } else if ("NO_ENCONTRADO".equals(esperado)) {
            String consultante = "ajeno".equals(tipoDetalle) ? "medico-2" : "medico-1";
            String id = "inexistente".equals(tipoDetalle) ? "solicitud-inexistente" : "solicitud-1";
            assertThrows(NoSuchElementException.class,
                    () -> servicio.consultarDetalle(consultante, id), caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarDetalle("medico-1", tipoDetalle), caso);
        }
    }

    private SolicitudPruebaDiagnostica solicitud(String id, LocalDateTime fecha) {
        return new SolicitudPruebaDiagnostica(
                id, "medico-1", "paciente-1", "TAC",
                "Dolor persistente", "Descartar lesión",
                PrioridadPrueba.ORDINARIA, fecha);
    }
}
