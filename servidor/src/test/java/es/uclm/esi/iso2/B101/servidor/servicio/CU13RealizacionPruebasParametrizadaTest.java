package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.dominio.Incidencia;
import es.uclm.esi.iso2.B101.servidor.dominio.PruebaRealizada;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIncidenciasMemoria;

/**
 * Casos de prueba CP-CU13-xx del diseño de pruebas de CU13
 * (docs/pruebas/CU13-diseno-pruebas.md), tablas 1 a 3 (servicio y entidad).
 * Cada fila de @CsvSource es un caso de la tabla y su identificador aparece en el nombre.
 * Los casos HTTP, de cliente y de integración (tablas 4 a 7) siguen en sus clases propias.
 */
class CU13RealizacionPruebasParametrizadaTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 11, 22, 10, 0);
    private static final String ASUNTO = "Incidencia durante realización de prueba";

    private RepositorioCitasMemoria repositorioCitas;
    private RepositorioHistorialPruebasMemoria historial;
    private RepositorioIncidenciasMemoria incidencias;
    private ServicioRealizacionPruebas servicio;

    @BeforeEach
    void preparar() {
        repositorioCitas = new RepositorioCitasMemoria();
        LocalDateTime f = LocalDateTime.of(2026, 11, 20, 9, 0);
        repositorioCitas.guardar(new Cita("cita-1", "paciente-1", "medico-1", "RM", f));

        Cita confirmada = new Cita("cita-confirmada", "paciente-1", "medico-1", "RM", f);
        confirmada.confirmar();
        repositorioCitas.guardar(confirmada);

        Cita cancelada = new Cita("cita-cancelada", "paciente-1", "medico-1", "RM", f);
        cancelada.cancelar();
        repositorioCitas.guardar(cancelada);

        Cita realizada = new Cita("cita-realizada", "paciente-1", "medico-1", "RM", f);
        realizada.marcarRealizada();
        repositorioCitas.guardar(realizada);

        // Cita pendiente pero con una prueba ya registrada en el historial (inconsistencia).
        repositorioCitas.guardar(new Cita("cita-con-prueba", "paciente-1", "medico-1", "RM", f));

        historial = new RepositorioHistorialPruebasMemoria();
        historial.registrar(new PruebaRealizada(
                "prueba-previa", "paciente-1", "RM", f, null, "cita-con-prueba"));
        incidencias = new RepositorioIncidenciasMemoria();
        servicio = new ServicioRealizacionPruebas(repositorioCitas, historial, incidencias,
                Clock.fixed(Instant.parse("2026-11-22T10:00:00Z"), ZoneOffset.UTC));
    }

    private static Class<? extends Throwable> excepcion(String etiqueta) {
        return switch (etiqueta) {
            case "IAE" -> IllegalArgumentException.class;
            case "NSEE" -> NoSuchElementException.class;
            case "ISE" -> IllegalStateException.class;
            default -> throw new IllegalArgumentException("Etiqueta desconocida: " + etiqueta);
        };
    }

    // ---------------------------------------------------------------
    // Tabla 1. Registrar realización en el servicio (CP-CU13-01 a 10)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, cita={2}, repetir={3} -> {4}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU13-01, medico-1, cita-1,          false, OK",
        "CP-CU13-02, medico-1, cita-confirmada, false, OK",
        "CP-CU13-03, medico-2, cita-1,          false, NSEE",
        "CP-CU13-04, medico-1, desconocida,     false, NSEE",
        "CP-CU13-05, medico-1, cita-cancelada,  false, ISE",
        "CP-CU13-06, medico-1, cita-1,          true,  ISE",
        "CP-CU13-07, NULL,     cita-1,          false, IAE",
        "CP-CU13-08, '',       cita-1,          false, IAE",
        "CP-CU13-09, medico-1, '  ',            false, IAE",
        "CP-CU13-10, medico-1, cita-con-prueba, false, ISE"
    })
    void registrarRealizacion(String caso, String medicoId, String citaId, boolean repetir,
            String esperado) {
        EstadoCita estadoInicial = estado(citaId);
        int pruebasIniciales = historial.buscarPorPacienteId("paciente-1").size();

        if (esperado.equals("OK")) {
            PruebaRealizada prueba = servicio.registrarRealizacion(medicoId, citaId);

            assertEquals(citaId, prueba.getCitaId(), caso);
            assertEquals("paciente-1", prueba.getPacienteId(), caso);
            assertEquals("RM", prueba.getTipoPrueba(), caso);
            assertEquals(AHORA, prueba.getFechaHoraRealizacion(), caso);
            assertEquals(EstadoCita.REALIZADA, estado(citaId), caso);
            assertEquals(prueba, historial.buscarPorCitaId(citaId).orElseThrow(), caso);
            assertTrue(incidencias.buscarPorPacienteId("paciente-1").isEmpty(), caso);
            return;
        }

        if (repetir) {
            servicio.registrarRealizacion(medicoId, citaId);
            assertThrows(excepcion(esperado), () -> servicio.registrarRealizacion(medicoId, citaId), caso);
            assertEquals(pruebasIniciales + 1, historial.buscarPorPacienteId("paciente-1").size(),
                    caso + ": una sola prueba para la cita");
            return;
        }

        assertThrows(excepcion(esperado), () -> servicio.registrarRealizacion(medicoId, citaId), caso);
        assertEquals(pruebasIniciales, historial.buscarPorPacienteId("paciente-1").size(),
                caso + ": historial sin cambios");
        if (estadoInicial != null) {
            assertEquals(estadoInicial, estado(citaId), caso + ": cita sin cambios");
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Registrar incidencia en el servicio (CP-CU13-11 a 15)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, cita={2}, veces={3} -> {4}")
    @CsvSource({
        "CP-CU13-11, medico-1, cita-1,         1, OK",
        "CP-CU13-12, medico-1, cita-cancelada, 1, ISE",
        "CP-CU13-13, medico-1, cita-realizada, 1, ISE",
        "CP-CU13-14, medico-2, cita-1,         1, NSEE",
        "CP-CU13-15, medico-1, cita-1,         2, OK"
    })
    void registrarIncidencia(String caso, String medicoId, String citaId, int veces, String esperado) {
        EstadoCita estadoInicial = estado(citaId);

        if (esperado.equals("OK")) {
            Incidencia ultima = null;
            for (int i = 0; i < veces; i++) {
                ultima = servicio.registrarIncidencia(medicoId, citaId, "Descripción " + i);
            }

            assertEquals(ASUNTO, ultima.getAsunto(), caso);
            assertEquals(citaId, ultima.getCitaId(), caso);
            assertEquals("paciente-1", ultima.getPacienteId(), caso);
            assertEquals(veces, incidencias.buscarPorPacienteId("paciente-1").size(), caso);
            assertEquals(estadoInicial, estado(citaId), caso + ": la cita sigue pendiente");
            assertTrue(historial.buscarPorCitaId(citaId).isEmpty(), caso + ": historial vacío");
            return;
        }

        assertThrows(excepcion(esperado),
                () -> servicio.registrarIncidencia(medicoId, citaId, "Descripción"), caso);
        assertTrue(incidencias.buscarPorPacienteId("paciente-1").isEmpty(), caso + ": sin incidencias");
        assertEquals(estadoInicial, estado(citaId), caso + ": cita sin cambios");
    }

    // ---------------------------------------------------------------
    // Tabla 3. Entidad PruebaRealizada (CP-CU13-16 a 19)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: id={1}, paciente={2}, tipo={3}, fecha={4}, solicitud={5}, cita={6} -> {7}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU13-16, p-1, paciente-1, RM, true,  NULL, NULL,   OK",
        "CP-CU13-17, p-1, paciente-1, RM, true,  NULL, cita-1, OK",
        "CP-CU13-18, p-1, paciente-1, RM, true,  NULL, '  ',   IAE",
        "CP-CU13-19, '',  paciente-1, RM, true,  NULL, NULL,   IAE",
        "CP-CU13-19, p-1, '',         RM, true,  NULL, NULL,   IAE",
        "CP-CU13-19, p-1, paciente-1, '', true,  NULL, NULL,   IAE",
        "CP-CU13-19, p-1, paciente-1, RM, false, NULL, NULL,   IAE",
        "CP-CU13-19, p-1, paciente-1, RM, true,  ' ',  NULL,   IAE"
    })
    void entidadPruebaRealizada(String caso, String id, String paciente, String tipo,
            boolean conFecha, String solicitudId, String citaId, String esperado) {
        LocalDateTime fecha = conFecha ? AHORA : null;

        if (esperado.equals("OK")) {
            PruebaRealizada prueba = new PruebaRealizada(id, paciente, tipo, fecha, solicitudId, citaId);

            assertEquals(id, prueba.getId(), caso);
            assertEquals(paciente, prueba.getPacienteId(), caso);
            assertEquals(tipo, prueba.getTipoPrueba(), caso);
            assertEquals(AHORA, prueba.getFechaHoraRealizacion(), caso);
            assertNull(prueba.getSolicitudId(), caso);
            assertEquals(citaId, prueba.getCitaId(), caso);
            return;
        }

        assertThrows(excepcion(esperado),
                () -> new PruebaRealizada(id, paciente, tipo, fecha, solicitudId, citaId), caso);
    }

    private EstadoCita estado(String citaId) {
        if (citaId == null || citaId.isBlank()) {
            return null;
        }
        return repositorioCitas.buscarPorId(citaId).map(Cita::getEstado).orElse(null);
    }
}
