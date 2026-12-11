package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoNecesidadCitaSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoPrescripcionSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.NecesidadCitaSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.PrescripcionSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadSeguimiento;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioNecesidadesCitaSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesSeguimientoMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos de prueba CP-CU09-xx del diseño de pruebas de CU09
 * (docs/pruebas/CU09-diseno-pruebas.md). Cada fila es un caso de la tabla.
 *
 * <p>Datos iniciales: hoy es el viernes 11/12/2026. Horizonte inicial de 12 meses
 * (hasta el 11/12/2027) y horizonte máximo de 120 meses (hasta el 11/12/2036).
 * medico-1 está vinculado con paciente-1 y paciente-2; medico-2 con paciente-3;
 * paciente-9 no está vinculado con nadie.
 */
class CU09SeguimientosPeriodicosParametrizadaTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-11T09:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 11);
    private static final Map<String, Set<String>> VINCULOS = Map.of(
            "medico-1", Set.of("paciente-1", "paciente-2"),
            "medico-2", Set.of("paciente-3"));

    private RepositorioNecesidadesCitaSeguimientoMemoria necesidades;
    private ServicioPrescripcionesSeguimiento servicio;

    @BeforeEach
    void preparar() {
        necesidades = new RepositorioNecesidadesCitaSeguimientoMemoria();
        servicio = crearServicio(12, 120);
    }

    private ServicioPrescripcionesSeguimiento crearServicio(int horizonteInicial, int horizonteMaximo) {
        AtomicInteger siguienteId = new AtomicInteger();
        return new ServicioPrescripcionesSeguimiento(
                new RepositorioPrescripcionesSeguimientoMemoria(),
                necesidades,
                RELOJ,
                (medico, paciente) -> VINCULOS.getOrDefault(medico, Set.of()).contains(paciente),
                horizonteInicial,
                horizonteMaximo,
                () -> "id-" + siguienteId.incrementAndGet());
    }

    // ---------------------------------------------------------------
    // Tabla 1. Registrar una prescripción (CP-CU09-01 a 25)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: periodicidad={5}, primera={6}, prioridad={7} -> {8} ({9} necesidades)")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU09-01, medico-1, paciente-1, TAC,   Control de nódulo, 1,   2026-12-11, ORDINARIA,  OK, 13",
        "CP-CU09-02, medico-1, paciente-1, RM,    Control de lesión, 3,   2027-01-15, ORDINARIA,  OK, 4",
        "CP-CU09-03, medico-1, paciente-1, TAC,   Revisión anual,    12,  2026-12-12, ORDINARIA,  OK, 1",
        "CP-CU09-04, medico-1, paciente-1, TAC,   Revisión anual,    12,  2026-12-11, ORDINARIA,  OK, 2",
        "CP-CU09-05, medico-1, paciente-1, TAC,   Revisión lejana,   6,   2036-12-11, ORDINARIA,  OK, 0",
        "CP-CU09-06, medico-1, paciente-1, TAC,   Revisión lejana,   6,   2036-12-12, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-07, medico-1, paciente-1, TAC,   Revisión pasada,   6,   2026-12-10, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-08, medico-1, paciente-1, TAC,   Sin fecha,         6,   NULL,       ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-09, medico-1, paciente-1, TAC,   Periodicidad nula, 0,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-10, medico-1, paciente-1, TAC,   Periodicidad neg., -1,  2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-11, medico-1, paciente-1, TAC,   Periodicidad alta, 120, 2026-12-11, ORDINARIA,  OK, 1",
        "CP-CU09-12, NULL,     paciente-1, TAC,   Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-13, '',       paciente-1, TAC,   Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-14, '   ',    paciente-1, TAC,   Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-15, medico-1, NULL,       TAC,   Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-16, medico-1, '',         TAC,   Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-17, medico-1, paciente-1, NULL,  Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-18, medico-1, paciente-1, '  ',  Control,           1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-19, medico-1, paciente-1, TAC,   NULL,              1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-20, medico-1, paciente-1, TAC,   '',                1,   2026-12-11, ORDINARIA,  ERROR_ARGUMENTO, 0",
        "CP-CU09-21, medico-1, paciente-1, TAC,   Control,           1,   2026-12-11, NULL,       ERROR_ARGUMENTO, 0",
        "CP-CU09-22, medico-1, paciente-2, TAC,   Control urgente,   6,   2026-12-11, URGENTE,    OK, 3",
        "CP-CU09-23, medico-1, paciente-2, ECO,   Control,           6,   2026-12-11, PREFERENTE, OK, 3",
        "CP-CU09-24, medico-1, paciente-9, TAC,   Control,           6,   2026-12-11, ORDINARIA,  NO_PERMITIDA, 0",
        "CP-CU09-25, medico-1, paciente-9, TAC,   Control,           6,   2026-12-10, ORDINARIA,  ERROR_ARGUMENTO, 0"
    })
    void registrarPrescripcion(String caso, String medicoId, String pacienteId, String tipoPrueba,
            String motivo, int periodicidad, LocalDate primera, PrioridadSeguimiento prioridad,
            String esperado, int necesidadesEsperadas) {
        switch (esperado) {
            case "OK" -> {
                PrescripcionSeguimiento p = servicio.registrarPrescripcion(
                        medicoId, pacienteId, tipoPrueba, motivo, periodicidad, primera, prioridad);
                assertEquals(EstadoPrescripcionSeguimiento.ACTIVA, p.getEstado(), caso);
                assertEquals(HOY, p.getFechaCreacion(), caso);
                assertEquals(prioridad, p.getPrioridad(), caso);
                List<NecesidadCitaSeguimiento> generadas =
                        servicio.consultarNecesidadesCita(medicoId, p.getId());
                assertEquals(necesidadesEsperadas, generadas.size(), caso);
                assertTrue(generadas.stream().allMatch(n ->
                        n.getEstado() == EstadoNecesidadCitaSeguimiento.PENDIENTE_PROGRAMACION
                        && n.getCitaId() == null
                        && n.getPacienteId().equals(pacienteId)
                        && !n.getFechaPrevista().isBefore(HOY)
                        && !n.getFechaPrevista().isAfter(HOY.plusMonths(12))), caso);
            }
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class,
                    () -> servicio.registrarPrescripcion(
                            medicoId, pacienteId, tipoPrueba, motivo, periodicidad, primera, prioridad), caso);
            case "NO_PERMITIDA" -> assertThrows(PrescripcionSeguimientoNoPermitidaException.class,
                    () -> servicio.registrarPrescripcion(
                            medicoId, pacienteId, tipoPrueba, motivo, periodicidad, primera, prioridad), caso);
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
        if (!"OK".equals(esperado)) {
            assertTrue(servicio.consultarPrescripciones("medico-1").isEmpty(), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Fechas de cada revisión: fin de mes y año bisiesto (CP-CU09-26 a 33)
    // Se amplía el horizonte hasta el 31/03/2029 y se toma la revisión número «indice».
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: primera={1}, cada {2} meses, revisión {3} -> {4}")
    @CsvSource({
        "CP-CU09-26, 2026-12-11, 1,  0,  2026-12-11",
        "CP-CU09-27, 2027-01-31, 1,  1,  2027-02-28",
        "CP-CU09-28, 2027-01-31, 1,  2,  2027-03-31",
        "CP-CU09-29, 2027-01-31, 1,  13, 2028-02-29",
        "CP-CU09-30, 2028-02-29, 12, 1,  2029-02-28",
        "CP-CU09-31, 2026-12-31, 2,  1,  2027-02-28",
        "CP-CU09-32, 2026-12-31, 2,  2,  2027-04-30",
        "CP-CU09-33, 2027-03-31, 1,  1,  2027-04-30"
    })
    void fechaDeCadaRevision(String caso, LocalDate primera, int periodicidad, int indice, LocalDate esperada) {
        PrescripcionSeguimiento p = servicio.registrarPrescripcion(
                "medico-1", "paciente-1", "TAC", "Control", periodicidad, primera, PrioridadSeguimiento.ORDINARIA);
        servicio.generarNecesidadesHasta("medico-1", p.getId(), LocalDate.of(2029, 3, 31));

        List<NecesidadCitaSeguimiento> revisiones = servicio.consultarNecesidadesCita("medico-1", p.getId());

        assertEquals(esperada, revisiones.get(indice).getFechaPrevista(), caso);
        for (int i = 1; i < revisiones.size(); i++) {
            assertTrue(revisiones.get(i - 1).getFechaPrevista().isBefore(revisiones.get(i).getFechaPrevista()), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 3. Ampliar el horizonte de una prescripción (CP-CU09-34 a 43)
    // Prescripción de medico-1: primera revisión 15/12/2026, cada 6 meses.
    // Al registrarla se generan 2 necesidades (15/12/2026 y 15/06/2027).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, prescripcion={2}, limite={3}, veces={4} -> {5} (nuevas={6}, total={7})")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU09-34, medico-1, PROPIA,   2027-12-15, 1, OK, 1,  3",
        "CP-CU09-35, medico-1, PROPIA,   2027-12-14, 1, OK, 0,  2",
        "CP-CU09-36, medico-1, PROPIA,   2026-12-11, 1, OK, 0,  2",
        "CP-CU09-37, medico-1, PROPIA,   2028-06-15, 1, OK, 2,  4",
        "CP-CU09-38, medico-1, PROPIA,   2028-06-15, 2, OK, 0,  4",
        "CP-CU09-39, medico-1, PROPIA,   2036-12-11, 1, OK, 18, 20",
        "CP-CU09-40, medico-1, PROPIA,   2036-12-12, 1, ERROR_ARGUMENTO, 0, 2",
        "CP-CU09-41, medico-1, PROPIA,   NULL,       1, ERROR_ARGUMENTO, 0, 2",
        "CP-CU09-42, medico-2, PROPIA,   2027-12-15, 1, NO_ENCONTRADA, 0, 2",
        "CP-CU09-43, medico-1, NOEXISTE, 2027-12-15, 1, NO_ENCONTRADA, 0, 2"
    })
    void ampliarHorizonte(String caso, String medicoId, String prescripcion, LocalDate limite, int veces,
            String esperado, int nuevasEsperadas, int totalEsperado) {
        PrescripcionSeguimiento p = servicio.registrarPrescripcion(
                "medico-1", "paciente-1", "TAC", "Control semestral", 6,
                LocalDate.of(2026, 12, 15), PrioridadSeguimiento.ORDINARIA);
        String id = "PROPIA".equals(prescripcion) ? p.getId() : "no-existe";

        switch (esperado) {
            case "OK" -> {
                int nuevas = 0;
                for (int i = 0; i < veces; i++) {
                    nuevas = servicio.generarNecesidadesHasta(medicoId, id, limite);
                }
                assertEquals(nuevasEsperadas, nuevas, caso);
            }
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class,
                    () -> servicio.generarNecesidadesHasta(medicoId, id, limite), caso);
            case "NO_ENCONTRADA" -> assertThrows(NoSuchElementException.class,
                    () -> servicio.generarNecesidadesHasta(medicoId, id, limite), caso);
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
        assertEquals(totalEsperado, servicio.consultarNecesidadesCita("medico-1", p.getId()).size(), caso);
    }

    // ---------------------------------------------------------------
    // Tabla 4. Consultar prescripciones, detalle y necesidades (CP-CU09-44 a 55)
    // medico-1 tiene P1 (mensual desde hoy, 13 necesidades) y P2; medico-2 tiene P3.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} medico={2}, prescripcion={3} -> {4} ({5})")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU09-44, LISTA,       medico-1, NULL,     OK, 2",
        "CP-CU09-45, LISTA,       medico-2, NULL,     OK, 1",
        "CP-CU09-46, LISTA,       medico-3, NULL,     OK, 0",
        "CP-CU09-47, LISTA,       NULL,     NULL,     ERROR_ARGUMENTO, 0",
        "CP-CU09-48, LISTA,       '',       NULL,     ERROR_ARGUMENTO, 0",
        "CP-CU09-49, DETALLE,     medico-1, P1,       OK, 1",
        "CP-CU09-50, DETALLE,     medico-2, P1,       NO_ENCONTRADA, 0",
        "CP-CU09-51, DETALLE,     medico-1, NOEXISTE, NO_ENCONTRADA, 0",
        "CP-CU09-52, DETALLE,     medico-1, NULL,     ERROR_ARGUMENTO, 0",
        "CP-CU09-53, NECESIDADES, medico-1, P1,       OK, 13",
        "CP-CU09-54, NECESIDADES, medico-2, P1,       NO_ENCONTRADA, 0",
        "CP-CU09-55, NECESIDADES, medico-1, NOEXISTE, NO_ENCONTRADA, 0"
    })
    void consultar(String caso, String operacion, String medicoId, String prescripcion,
            String esperado, int cantidadEsperada) {
        PrescripcionSeguimiento p1 = servicio.registrarPrescripcion("medico-1", "paciente-1", "TAC",
                "Control mensual", 1, HOY, PrioridadSeguimiento.ORDINARIA);
        servicio.registrarPrescripcion("medico-1", "paciente-2", "RM",
                "Control anual", 12, HOY.plusDays(1), PrioridadSeguimiento.PREFERENTE);
        servicio.registrarPrescripcion("medico-2", "paciente-3", "ECO",
                "Control trimestral", 3, HOY, PrioridadSeguimiento.URGENTE);
        String id = prescripcion == null ? null : "P1".equals(prescripcion) ? p1.getId() : "no-existe";

        Runnable accion = switch (operacion) {
            case "LISTA" -> () -> assertEquals(cantidadEsperada,
                    servicio.consultarPrescripciones(medicoId).size(), caso);
            case "DETALLE" -> () -> assertEquals(p1.getId(),
                    servicio.consultarDetalle(medicoId, id).getId(), caso);
            case "NECESIDADES" -> () -> assertEquals(cantidadEsperada,
                    servicio.consultarNecesidadesCita(medicoId, id).size(), caso);
            default -> throw new IllegalArgumentException("Operación no prevista: " + operacion);
        };
        switch (esperado) {
            case "OK" -> accion.run();
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class, accion::run, caso);
            case "NO_ENCONTRADA" -> assertThrows(NoSuchElementException.class, accion::run, caso);
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 5. Configuración de los horizontes del servicio (CP-CU09-56 a 62)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: inicial={1}, maximo={2} -> {3}")
    @CsvSource({
        "CP-CU09-56, 12,  120, OK",
        "CP-CU09-57, 1,   1,   OK",
        "CP-CU09-58, 120, 120, OK",
        "CP-CU09-59, 0,   12,  ERROR_ARGUMENTO",
        "CP-CU09-60, 13,  12,  ERROR_ARGUMENTO",
        "CP-CU09-61, 12,  121, ERROR_ARGUMENTO",
        "CP-CU09-62, 12,  0,   ERROR_ARGUMENTO"
    })
    void configurarHorizontes(String caso, int inicial, int maximo, String esperado) {
        if ("OK".equals(esperado)) {
            ServicioPrescripcionesSeguimiento configurado = crearServicio(inicial, maximo);
            assertEquals(inicial, configurado.getHorizonteInicialMeses(), caso);
            assertEquals(maximo, configurado.getHorizonteMaximoMeses(), caso);
        } else {
            assertThrows(IllegalArgumentException.class, () -> crearServicio(inicial, maximo), caso);
        }
    }
}
