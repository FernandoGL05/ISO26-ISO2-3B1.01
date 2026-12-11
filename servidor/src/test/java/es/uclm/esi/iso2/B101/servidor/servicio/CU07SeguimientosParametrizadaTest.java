package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.SeguimientoPaciente;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSeguimientosMemoria;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos de prueba CP-CU07-xx del diseño de pruebas de CU07
 * (docs/pruebas/CU07-diseno-pruebas.md). Cada fila es un caso de la tabla.
 *
 * <p>Datos iniciales de las consultas: paciente-1 tiene cuatro seguimientos
 * (seg-1 con próxima revisión el 01/03/2027, seg-9 y seg-10 el 15/01/2027 y seg-3
 * sin fecha prevista); paciente-2 tiene seg-7; paciente-3 no tiene ninguno.
 */
class CU07SeguimientosParametrizadaTest {
    private ServicioSeguimientos servicio;

    @BeforeEach
    void preparar() {
        servicio = new ServicioSeguimientos(new RepositorioSeguimientosMemoria());
    }

    private void cargarSeguimientos() {
        servicio.registrarSeguimiento(seguimiento("seg-1", "paciente-1", LocalDate.of(2027, 3, 1)));
        servicio.registrarSeguimiento(seguimiento("seg-9", "paciente-1", LocalDate.of(2027, 1, 15)));
        servicio.registrarSeguimiento(seguimiento("seg-3", "paciente-1", null));
        servicio.registrarSeguimiento(seguimiento("seg-10", "paciente-1", LocalDate.of(2027, 1, 15)));
        servicio.registrarSeguimiento(seguimiento("seg-7", "paciente-2", LocalDate.of(2027, 2, 1)));
    }

    private static SeguimientoPaciente seguimiento(String id, String pacienteId, LocalDate proxima) {
        return new SeguimientoPaciente(id, pacienteId, "TAC", "Control de nódulo pulmonar", 6,
                LocalDate.of(2026, 9, 1), proxima, null);
    }

    // ---------------------------------------------------------------
    // Tabla 1. Datos de un seguimiento (SeguimientoPaciente) (CP-CU07-01 a 22)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: id={1}, paciente={2}, tipo={3}, periodicidad={5}, observaciones={8} -> {9}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU07-01, seg-1, paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, Ayunas 6 h, OK",
        "CP-CU07-02, seg-1, paciente-1, TAC,  Control anual,  1,    2026-01-10, 2027-01-10, Ayunas 6 h, OK",
        "CP-CU07-03, seg-1, paciente-1, TAC,  Control anual,  NULL, 2026-01-10, 2027-01-10, Ayunas 6 h, OK",
        "CP-CU07-04, seg-1, paciente-1, TAC,  Control anual,  0,    2026-01-10, 2027-01-10, Ayunas 6 h, ERROR_ARGUMENTO",
        "CP-CU07-05, seg-1, paciente-1, TAC,  Control anual,  -1,   2026-01-10, 2027-01-10, Ayunas 6 h, ERROR_ARGUMENTO",
        "CP-CU07-06, seg-1, paciente-1, TAC,  Control anual,  12,   NULL,       2027-01-10, Ayunas 6 h, OK",
        "CP-CU07-07, seg-1, paciente-1, TAC,  Control anual,  12,   2026-01-10, NULL,       Ayunas 6 h, OK",
        "CP-CU07-08, seg-1, paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, NULL,       OK",
        "CP-CU07-09, seg-1, paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, '',         ERROR_ARGUMENTO",
        "CP-CU07-10, seg-1, paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, '   ',      ERROR_ARGUMENTO",
        "CP-CU07-11, NULL,  paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-12, '',    paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-13, '  ',  paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-14, seg-1, NULL,       TAC,  Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-15, seg-1, '',         TAC,  Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-16, seg-1, paciente-1, NULL, Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-17, seg-1, paciente-1, '  ', Control anual,  12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-18, seg-1, paciente-1, TAC,  NULL,           12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-19, seg-1, paciente-1, TAC,  '',             12,   2026-01-10, 2027-01-10, NULL,       ERROR_ARGUMENTO",
        "CP-CU07-20, seg-1, paciente-1, RM,   Revisión única, NULL, NULL,       NULL,       NULL,       OK",
        "CP-CU07-21, seg-1, paciente-1, ECO,  Control,        3,    2026-12-01, 2026-11-01, NULL,       OK",
        "CP-CU07-22, seg-1, paciente-1, TAC,  Control anual,  12,   2026-01-10, 2027-01-10, x,          OK"
    })
    void crearSeguimiento(String caso, String id, String pacienteId, String tipoPrueba, String descripcion,
            Integer periodicidad, LocalDate ultima, LocalDate proxima, String observaciones, String esperado) {
        if ("OK".equals(esperado)) {
            SeguimientoPaciente s = new SeguimientoPaciente(
                    id, pacienteId, tipoPrueba, descripcion, periodicidad, ultima, proxima, observaciones);
            assertEquals(periodicidad, s.getPeriodicidadMeses(), caso);
            assertEquals(ultima, s.getFechaUltimaPrueba(), caso);
            assertEquals(proxima, s.getFechaProximaRevision(), caso);
            assertEquals(observaciones, s.getObservacionesPreparacion(), caso);
        } else {
            assertThrows(IllegalArgumentException.class, () -> new SeguimientoPaciente(
                    id, pacienteId, tipoPrueba, descripcion, periodicidad, ultima, proxima, observaciones), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Registrar un seguimiento (CP-CU07-23 a 25)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} -> {2}")
    @CsvSource({
        "CP-CU07-23, NUEVO,      OK",
        "CP-CU07-24, ID_REPETIDO, CONFLICTO",
        "CP-CU07-25, NULO,       ERROR_NULO"
    })
    void registrarSeguimiento(String caso, String situacion, String esperado) {
        servicio.registrarSeguimiento(seguimiento("seg-1", "paciente-1", LocalDate.of(2027, 1, 15)));
        switch (situacion) {
            case "NUEVO" -> assertEquals("seg-2", servicio.registrarSeguimiento(
                    seguimiento("seg-2", "paciente-1", null)).getId(), caso);
            case "ID_REPETIDO" -> assertThrows(IllegalStateException.class, () -> servicio.registrarSeguimiento(
                    seguimiento("seg-1", "paciente-2", null)), caso);
            case "NULO" -> assertThrows(NullPointerException.class,
                    () -> servicio.registrarSeguimiento(null), caso);
            default -> throw new IllegalArgumentException("Situación no prevista: " + situacion);
        }
        int esperadosPaciente1 = "NUEVO".equals(situacion) ? 2 : 1;
        assertEquals(esperadosPaciente1, servicio.consultarSeguimientos("paciente-1").size(), caso);
        assertEquals(0, servicio.consultarSeguimientos("paciente-2").size(), caso);
    }

    // ---------------------------------------------------------------
    // Tabla 3. Consultar los seguimientos propios (CP-CU07-26 a 31)
    // Orden esperado: por próxima revisión ascendente, sin fecha al final,
    // y a igual fecha por identificador.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: paciente={1} -> {2} [{3}]")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU07-26, paciente-1, OK, seg-10;seg-9;seg-1;seg-3",
        "CP-CU07-27, paciente-2, OK, seg-7",
        "CP-CU07-28, paciente-3, OK, ''",
        "CP-CU07-29, NULL,       ERROR_ARGUMENTO, ''",
        "CP-CU07-30, '',         ERROR_ARGUMENTO, ''",
        "CP-CU07-31, '   ',      ERROR_ARGUMENTO, ''"
    })
    void consultarSeguimientos(String caso, String pacienteId, String esperado, String ordenEsperado) {
        cargarSeguimientos();
        if ("OK".equals(esperado)) {
            String orden = servicio.consultarSeguimientos(pacienteId).stream()
                    .map(SeguimientoPaciente::getId)
                    .collect(Collectors.joining(";"));
            assertEquals(ordenEsperado, orden, caso);
        } else {
            assertThrows(IllegalArgumentException.class, () -> servicio.consultarSeguimientos(pacienteId), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 4. Consultar el detalle de un seguimiento (CP-CU07-32 a 40)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: paciente={1}, seguimiento={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU07-32, paciente-1, seg-1,     OK",
        "CP-CU07-33, paciente-1, seg-3,     OK",
        "CP-CU07-34, paciente-2, seg-7,     OK",
        "CP-CU07-35, paciente-2, seg-1,     NO_ENCONTRADO",
        "CP-CU07-36, paciente-1, no-existe, NO_ENCONTRADO",
        "CP-CU07-37, paciente-3, seg-1,     NO_ENCONTRADO",
        "CP-CU07-38, NULL,       seg-1,     ERROR_ARGUMENTO",
        "CP-CU07-39, paciente-1, NULL,      ERROR_ARGUMENTO",
        "CP-CU07-40, paciente-1, '  ',      ERROR_ARGUMENTO"
    })
    void consultarDetalle(String caso, String pacienteId, String seguimientoId, String esperado) {
        cargarSeguimientos();
        switch (esperado) {
            case "OK" -> {
                SeguimientoPaciente s = servicio.consultarDetalle(pacienteId, seguimientoId);
                assertEquals(seguimientoId, s.getId(), caso);
                assertEquals(pacienteId, s.getPacienteId(), caso);
            }
            case "NO_ENCONTRADO" -> assertThrows(NoSuchElementException.class,
                    () -> servicio.consultarDetalle(pacienteId, seguimientoId), caso);
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarDetalle(pacienteId, seguimientoId), caso);
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
    }
}
