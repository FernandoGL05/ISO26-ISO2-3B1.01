package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoHuecoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias.AgendaDiaria;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos de prueba CP-CU17-xx del diseño de pruebas de CU17
 * (docs/pruebas/CU17-diseno-pruebas.md). Cada fila es un caso de la tabla.
 *
 * <p>Datos iniciales: hoy es el miércoles 09/12/2026. medico-1 tiene horario activo
 * los lunes de 08:00 a 12:00 y de 16:00 a 18:00, y los martes y miércoles de 08:00
 * a 10:00 (huecos de 30 min); el jueves tiene un horario inactivo. El lunes 14/12
 * tiene una cita a las 09:00 (30 min), otra cancelada a las 10:00 y otra sin
 * duración a las 11:00.
 */
class CU17AgendasDiariasParametrizadaTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-09T09:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private RepositorioBloqueosAgendaMemoria bloqueos;
    private ServicioAgendasDiarias servicio;

    @BeforeEach
    void preparar() {
        RepositorioHorariosMemoria horarios = new RepositorioHorariosMemoria();
        ServicioHorarios configuracion = new ServicioHorarios(horarios);
        configuracion.configurarHorario("H-L1", TipoRecursoHorario.MEDICO, "medico-1", DayOfWeek.MONDAY,
                LocalTime.of(8, 0), LocalTime.of(12, 0), 30, true, "");
        configuracion.configurarHorario("H-L2", TipoRecursoHorario.MEDICO, "medico-1", DayOfWeek.MONDAY,
                LocalTime.of(16, 0), LocalTime.of(18, 0), 30, true, "");
        configuracion.configurarHorario("H-M", TipoRecursoHorario.MEDICO, "medico-1", DayOfWeek.TUESDAY,
                LocalTime.of(8, 0), LocalTime.of(10, 0), 30, true, "");
        configuracion.configurarHorario("H-X", TipoRecursoHorario.MEDICO, "medico-1", DayOfWeek.WEDNESDAY,
                LocalTime.of(8, 0), LocalTime.of(10, 0), 30, true, "");
        configuracion.configurarHorario("H-J", TipoRecursoHorario.MEDICO, "medico-1", DayOfWeek.THURSDAY,
                LocalTime.of(8, 0), LocalTime.of(10, 0), 30, false, "Inactivo");

        RepositorioCitasMemoria citas = new RepositorioCitasMemoria();
        citas.guardar(new Cita("cita-1", "paciente-1", "medico-1", "TAC", LUNES.atTime(9, 0), 30));
        Cita cancelada = new Cita("cita-2", "paciente-2", "medico-1", "TAC", LUNES.atTime(10, 0), 30);
        cancelada.cancelar();
        citas.guardar(cancelada);
        citas.guardar(new Cita("cita-3", "paciente-3", "medico-1", "RM", LUNES.atTime(11, 0)));

        bloqueos = new RepositorioBloqueosAgendaMemoria();
        servicio = new ServicioAgendasDiarias(horarios, citas, bloqueos, RELOJ);
    }

    // ---------------------------------------------------------------
    // Tabla 1. Consultar la agenda diaria (CP-CU17-01 a 09)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, fecha={2} -> {3} (total={4}, ocupados={5})")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU17-01, medico-1, 2026-12-14, OK, 12, 2",
        "CP-CU17-02, medico-1, 2026-12-17, OK, 0, 0",
        "CP-CU17-03, medico-1, 2026-12-18, OK, 0, 0",
        "CP-CU17-04, medico-2, 2026-12-14, OK, 0, 0",
        "CP-CU17-05, NULL,     2026-12-14, ERROR_ARGUMENTO, 0, 0",
        "CP-CU17-06, '',       2026-12-14, ERROR_ARGUMENTO, 0, 0",
        "CP-CU17-07, '   ',    2026-12-14, ERROR_ARGUMENTO, 0, 0",
        "CP-CU17-08, medico-1, NULL,       ERROR_ARGUMENTO, 0, 0",
        "CP-CU17-09, medico-1, 2026-12-07, OK, 12, 0"
    })
    void consultarAgenda(String caso, String medicoId, LocalDate fecha, String esperado,
            int total, int ocupados) {
        if (esperado.equals("OK")) {
            AgendaDiaria agenda = servicio.consultarAgendaDiaria(medicoId, fecha);
            assertEquals(total, agenda.huecos().size(), caso);
            assertEquals(ocupados, agenda.contar(EstadoHuecoAgenda.OCUPADO), caso);
            assertEquals(0, agenda.contar(EstadoHuecoAgenda.BLOQUEADO), caso);
            assertEquals(total - ocupados, agenda.contar(EstadoHuecoAgenda.LIBRE), caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarAgendaDiaria(medicoId, fecha), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Bloquear una franja (CP-CU17-10 a 34)
    // motivo: LARGO_200 y LARGO_201 son textos de 200 y 201 caracteres.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} {2} {3}-{4} motivo={5} -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU17-10, medico-1, 2026-12-14, 08:00, 09:00, Reunión de servicio, OK",
        "CP-CU17-11, medico-1, 2026-12-14, 08:00, 08:30, Reunión, OK",
        "CP-CU17-12, medico-1, 2026-12-14, 11:30, 12:00, Reunión, OK",
        "CP-CU17-13, medico-1, 2026-12-14, 07:59, 08:30, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-14, medico-1, 2026-12-14, 11:30, 12:01, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-15, medico-1, 2026-12-14, 12:00, 16:00, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-16, medico-1, 2026-12-14, 16:00, 18:00, Formación, OK",
        "CP-CU17-17, medico-1, 2026-12-09, 08:00, 08:30, Imprevisto, OK",
        "CP-CU17-18, medico-1, 2026-12-08, 08:00, 08:30, Imprevisto, ERROR_ARGUMENTO",
        "CP-CU17-19, medico-1, 2026-12-14, 08:00, 08:30, NULL, ERROR_ARGUMENTO",
        "CP-CU17-20, medico-1, 2026-12-14, 08:00, 08:30, '', ERROR_ARGUMENTO",
        "CP-CU17-21, medico-1, 2026-12-14, 08:00, 08:30, '   ', ERROR_ARGUMENTO",
        "CP-CU17-22, medico-1, 2026-12-14, 08:00, 08:30, LARGO_200, OK",
        "CP-CU17-23, medico-1, 2026-12-14, 08:00, 08:30, LARGO_201, ERROR_ARGUMENTO",
        "CP-CU17-24, medico-1, 2026-12-14, 08:00, 08:00, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-25, medico-1, 2026-12-14, 09:00, 08:00, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-26, medico-1, 2026-12-14, NULL,  08:30, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-27, medico-1, NULL,       08:00, 08:30, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-28, NULL,     2026-12-14, 08:00, 08:30, Reunión, ERROR_ARGUMENTO",
        "CP-CU17-29, medico-1, 2026-12-14, 09:00, 09:30, Reunión, ERROR_ESTADO",
        "CP-CU17-30, medico-1, 2026-12-14, 08:30, 09:01, Reunión, ERROR_ESTADO",
        "CP-CU17-31, medico-1, 2026-12-14, 08:30, 09:00, Reunión, OK",
        "CP-CU17-32, medico-1, 2026-12-14, 09:30, 10:00, Reunión, OK",
        "CP-CU17-33, medico-1, 2026-12-14, 10:00, 10:30, Reunión, OK",
        "CP-CU17-34, medico-1, 2026-12-14, 11:15, 11:45, Reunión, ERROR_ESTADO"
    })
    void bloquearFranja(String caso, String medicoId, LocalDate fecha, LocalTime inicio, LocalTime fin,
            String motivo, String esperado) {
        String motivoReal = motivo(motivo);
        switch (esperado) {
            case "OK" -> {
                BloqueoAgenda bloqueo = servicio.bloquearFranja(medicoId, fecha, inicio, fin, motivoReal, "admision-1");
                assertTrue(bloqueo.isActivo(), caso);
                assertEquals(inicio, bloqueo.getHoraInicio(), caso);
                assertEquals(fin, bloqueo.getHoraFin(), caso);
                assertTrue(bloqueos.buscarPorId(bloqueo.getId()).isPresent(), caso);
                assertTrue(servicio.consultarAgendaDiaria(medicoId, fecha).huecos().stream()
                        .anyMatch(h -> h.estado() == EstadoHuecoAgenda.BLOQUEADO
                                && h.bloqueoId().equals(bloqueo.getId())), caso);
            }
            case "ERROR_ARGUMENTO" -> {
                assertThrows(IllegalArgumentException.class,
                        () -> servicio.bloquearFranja(medicoId, fecha, inicio, fin, motivoReal, "admision-1"), caso);
                assertTrue(bloqueos.buscarPorMedicoYFecha("medico-1", LUNES).isEmpty(), caso);
            }
            case "ERROR_ESTADO" -> {
                assertThrows(IllegalStateException.class,
                        () -> servicio.bloquearFranja(medicoId, fecha, inicio, fin, motivoReal, "admision-1"), caso);
                assertTrue(bloqueos.buscarPorMedicoYFecha("medico-1", LUNES).isEmpty(), caso);
            }
            default -> throw new IllegalArgumentException(esperado);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 3. Solapamiento con otro bloqueo (CP-CU17-35 a 37).
    // Existe un bloqueo del lunes 14/12 de 16:00 a 17:00.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: nuevo {1}-{2}, existente anulado={3} -> {4}")
    @CsvSource({
        "CP-CU17-35, 16:30, 17:30, false, ERROR_ESTADO",
        "CP-CU17-36, 17:00, 17:30, false, OK",
        "CP-CU17-37, 16:30, 17:30, true,  OK"
    })
    void solapamientoConBloqueo(String caso, LocalTime inicio, LocalTime fin, boolean existenteAnulado,
            String esperado) {
        BloqueoAgenda existente = servicio.bloquearFranja(
                "medico-1", LUNES, LocalTime.of(16, 0), LocalTime.of(17, 0), "Formación", "admision-1");
        if (existenteAnulado) {
            servicio.anularBloqueo(existente.getId());
        }
        if (esperado.equals("OK")) {
            assertTrue(servicio.bloquearFranja("medico-1", LUNES, inicio, fin, "Otra", "admision-1").isActivo(), caso);
        } else {
            assertThrows(IllegalStateException.class,
                    () -> servicio.bloquearFranja("medico-1", LUNES, inicio, fin, "Otra", "admision-1"), caso);
            assertEquals(1, bloqueos.buscarPorMedicoYFecha("medico-1", LUNES).size(), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 4. Anular un bloqueo (CP-CU17-38 a 42).
    // EXISTENTE = bloqueo activo de 08:00 a 09:00 del lunes 14/12.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: bloqueo={1}, anulado antes={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU17-38, EXISTENTE, false, OK",
        "CP-CU17-39, EXISTENTE, true,  ERROR_ESTADO",
        "CP-CU17-40, BLQ-NO-EXISTE, false, ERROR_NO_ENCONTRADO",
        "CP-CU17-41, NULL, false, ERROR_ARGUMENTO",
        "CP-CU17-42, '', false, ERROR_ARGUMENTO"
    })
    void anularBloqueo(String caso, String bloqueo, boolean anuladoAntes, String esperado) {
        BloqueoAgenda existente = servicio.bloquearFranja(
                "medico-1", LUNES, LocalTime.of(8, 0), LocalTime.of(9, 0), "Reunión", "admision-1");
        if (anuladoAntes) {
            servicio.anularBloqueo(existente.getId());
        }
        String id = "EXISTENTE".equals(bloqueo) ? existente.getId() : bloqueo;
        switch (esperado) {
            case "OK" -> {
                assertEquals(2, servicio.consultarAgendaDiaria("medico-1", LUNES)
                        .contar(EstadoHuecoAgenda.BLOQUEADO), caso);
                assertFalse(servicio.anularBloqueo(id).isActivo(), caso);
                assertEquals(0, servicio.consultarAgendaDiaria("medico-1", LUNES)
                        .contar(EstadoHuecoAgenda.BLOQUEADO), caso);
            }
            case "ERROR_ESTADO" -> assertThrows(IllegalStateException.class, () -> servicio.anularBloqueo(id), caso);
            case "ERROR_NO_ENCONTRADO" ->
                    assertThrows(NoSuchElementException.class, () -> servicio.anularBloqueo(id), caso);
            case "ERROR_ARGUMENTO" ->
                    assertThrows(IllegalArgumentException.class, () -> servicio.anularBloqueo(id), caso);
            default -> throw new IllegalArgumentException(esperado);
        }
    }

    private static String motivo(String valor) {
        if ("LARGO_200".equals(valor)) {
            return "m".repeat(BloqueoAgenda.LONGITUD_MAXIMA_MOTIVO);
        }
        if ("LARGO_201".equals(valor)) {
            return "m".repeat(BloqueoAgenda.LONGITUD_MAXIMA_MOTIVO + 1);
        }
        return valor;
    }
}
