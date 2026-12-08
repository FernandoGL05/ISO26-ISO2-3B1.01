package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoEntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;

/**
 * Casos de prueba CP-CU18-xx del diseño de pruebas de CU18
 * (docs/pruebas/CU18-diseno-pruebas.md). Cada fila de @CsvSource
 * es un caso de la tabla y su identificador aparece en el nombre.
 */
class CU18ListaEsperaParametrizadaTest {

    /** Instante fijo: "ahora" es 25/11/2026 10:00 (UTC). */
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-11-25T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime AHORA = LocalDateTime.now(RELOJ);
    /** Día de las citas usadas en las pruebas de solapamiento. */
    private static final LocalDateTime DIA_CITA =
            LocalDateTime.of(2026, 12, 3, 0, 0);

    private RepositorioListaEsperaMemoria lista;
    private RepositorioCitasMemoria citas;
    private ServicioListaEspera gestion;
    private ServicioAsignacionListaEspera asignacion;

    @BeforeEach
    void preparar() {
        lista = new RepositorioListaEsperaMemoria();
        citas = new RepositorioCitasMemoria();
        gestion = new ServicioListaEspera(lista, RELOJ);
        asignacion = new ServicioAsignacionListaEspera(lista, citas, RELOJ);
    }

    // ---------------------------------------------------------------
    // Tabla 1. Inscribir en la lista de espera (CP-CU18-01 a 11)
    // Valores válidos: each use. Inválidos: uno a uno, resto válidos.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: paciente={1}, medico={2}, prueba={3}, prioridad={4} -> {5}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU18-01, paciente-1, medico-1, TAC, URGENTE,    OK",
        "CP-CU18-02, paciente-2, medico-1, TAC, PREFERENTE, OK",
        "CP-CU18-03, paciente-3, medico-1, TAC, ORDINARIA,  OK",
        "CP-CU18-04, NULL,       medico-1, TAC, URGENTE,    ERROR_ARGUMENTO",
        "CP-CU18-05, '',         medico-1, TAC, URGENTE,    ERROR_ARGUMENTO",
        "CP-CU18-06, '   ',      medico-1, TAC, URGENTE,    ERROR_ARGUMENTO",
        "CP-CU18-07, paciente-1, NULL,     TAC, URGENTE,    ERROR_ARGUMENTO",
        "CP-CU18-08, paciente-1, '',       TAC, URGENTE,    ERROR_ARGUMENTO",
        "CP-CU18-09, paciente-1, medico-1, NULL, URGENTE,   ERROR_ARGUMENTO",
        "CP-CU18-10, paciente-1, medico-1, '  ', URGENTE,   ERROR_ARGUMENTO",
        "CP-CU18-11, paciente-1, medico-1, TAC, NULL,       ERROR_ARGUMENTO"
    })
    void inscribir(String caso, String pacienteId, String medicoId,
            String tipoPrueba, PrioridadPrueba prioridad, String esperado) {
        if (esperado.equals("OK")) {
            EntradaListaEspera entrada = gestion.inscribir(
                    pacienteId, medicoId, tipoPrueba, prioridad);

            assertEquals(EstadoEntradaListaEspera.PENDIENTE, entrada.getEstado());
            assertEquals(prioridad, entrada.getPrioridad());
            assertEquals(AHORA, entrada.getFechaEntrada());
            assertEquals(1, gestion.consultarPendientes().size());
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> gestion.inscribir(
                            pacienteId, medicoId, tipoPrueba, prioridad));
            assertTrue(gestion.consultarPendientes().isEmpty());
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Inscripciones duplicadas (CP-CU18-12 a 15)
    // Ya existe: paciente-1 / medico-1 / TAC (pendiente o cancelada).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: segunda={1}/{2}, primera cancelada={3} -> {4}")
    @CsvSource({
        "CP-CU18-12, medico-1, TAC, false, ERROR_ESTADO",
        "CP-CU18-13, medico-1, RM,  false, OK",
        "CP-CU18-14, medico-2, TAC, false, OK",
        "CP-CU18-15, medico-1, TAC, true,  OK"
    })
    void inscribirDuplicado(String caso, String medicoId, String tipoPrueba,
            boolean primeraCancelada, String esperado) {
        EntradaListaEspera primera = gestion.inscribir(
                "paciente-1", "medico-1", "TAC", PrioridadPrueba.ORDINARIA);
        if (primeraCancelada) {
            gestion.cancelar(primera.getId());
        }

        if (esperado.equals("OK")) {
            EntradaListaEspera segunda = gestion.inscribir(
                    "paciente-1", medicoId, tipoPrueba, PrioridadPrueba.URGENTE);
            assertEquals(EstadoEntradaListaEspera.PENDIENTE, segunda.getEstado());
        } else {
            assertThrows(IllegalStateException.class,
                    () -> gestion.inscribir("paciente-1", medicoId,
                            tipoPrueba, PrioridadPrueba.URGENTE));
            assertEquals(1, gestion.consultarPendientes().size());
        }
    }

    // ---------------------------------------------------------------
    // Tabla 3. Asignar cita a la siguiente entrada (CP-CU18-16 a 31)
    // Existe una entrada pendiente: paciente-1 / medico-1 / TAC.
    // fecha: AHORA+n (minutos desde "ahora"), NULL o MAX.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, prueba={2}, fecha={3}, duracion={4} -> {5}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU18-16, medico-1, TAC, AHORA+11520, 30,   OK",
        "CP-CU18-17, medico-1, TAC, AHORA+11520, 1,    OK",
        "CP-CU18-18, medico-1, TAC, AHORA+11520, 2,    OK",
        "CP-CU18-19, medico-1, TAC, AHORA+11520, 1439, OK",
        "CP-CU18-20, medico-1, TAC, AHORA+11520, 1440, OK",
        "CP-CU18-21, medico-1, TAC, AHORA+11520, 0,    ERROR_ARGUMENTO",
        "CP-CU18-22, medico-1, TAC, AHORA+11520, 1441, ERROR_ARGUMENTO",
        "CP-CU18-23, medico-1, TAC, AHORA+11520, -5,   ERROR_ARGUMENTO",
        "CP-CU18-24, medico-1, TAC, AHORA+1,     30,   OK",
        "CP-CU18-25, medico-1, TAC, AHORA+0,     30,   ERROR_ARGUMENTO",
        "CP-CU18-26, medico-1, TAC, AHORA+-1,    30,   ERROR_ARGUMENTO",
        "CP-CU18-27, medico-1, TAC, NULL,        30,   ERROR_ARGUMENTO",
        "CP-CU18-28, medico-1, TAC, MAX,         30,   ERROR_ARGUMENTO",
        "CP-CU18-29, '',       TAC, AHORA+11520, 30,   ERROR_ARGUMENTO",
        "CP-CU18-30, medico-2, TAC, AHORA+11520, 30,   SIN_PENDIENTES",
        "CP-CU18-31, medico-1, RM,  AHORA+11520, 30,   SIN_PENDIENTES"
    })
    void asignarSiguiente(String caso, String medicoId, String tipoPrueba,
            String fecha, int duracion, String esperado) {
        EntradaListaEspera entrada = gestion.inscribir(
                "paciente-1", "medico-1", "TAC", PrioridadPrueba.ORDINARIA);
        LocalDateTime fechaHora = fecha(fecha);

        switch (esperado) {
            case "OK" -> {
                var resultado = asignacion.asignarSiguiente(
                        medicoId, tipoPrueba, fechaHora, duracion);
                assertEquals(entrada.getId(), resultado.entrada().getId());
                assertEquals(EstadoEntradaListaEspera.CITADA,
                        resultado.entrada().getEstado());
                assertEquals(resultado.cita().getId(),
                        resultado.entrada().getCitaId());
                assertEquals(fechaHora, resultado.cita().getFechaHora());
                assertEquals(duracion,
                        resultado.cita().getDuracionMinutos().getAsInt());
                assertTrue(gestion.consultarPendientes().isEmpty());
            }
            case "ERROR_ARGUMENTO" -> {
                assertThrows(IllegalArgumentException.class,
                        () -> asignacion.asignarSiguiente(
                                medicoId, tipoPrueba, fechaHora, duracion));
                assertSiguePendiente(entrada);
            }
            case "SIN_PENDIENTES" -> {
                assertThrows(NoSuchElementException.class,
                        () -> asignacion.asignarSiguiente(
                                medicoId, tipoPrueba, fechaHora, duracion));
                assertSiguePendiente(entrada);
            }
            default -> throw new IllegalArgumentException(esperado);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 4. Orden de asignación: prioridad y antigüedad
    // (CP-CU18-32 a 37). La primera entrada se inscribe 1 h antes.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: primera={1}, segunda={2} -> se asigna la {3}")
    @CsvSource({
        "CP-CU18-32, URGENTE,    ORDINARIA,  primera",
        "CP-CU18-33, ORDINARIA,  URGENTE,    segunda",
        "CP-CU18-34, PREFERENTE, ORDINARIA,  primera",
        "CP-CU18-35, ORDINARIA,  PREFERENTE, segunda",
        "CP-CU18-36, URGENTE,    PREFERENTE, primera",
        "CP-CU18-37, PREFERENTE, PREFERENTE, primera"
    })
    void ordenDeAsignacion(String caso, PrioridadPrueba primera,
            PrioridadPrueba segunda, String asignada) {
        ServicioListaEspera gestionUnaHoraAntes = new ServicioListaEspera(
                lista, Clock.offset(RELOJ, java.time.Duration.ofHours(-1)));
        EntradaListaEspera antigua = gestionUnaHoraAntes.inscribir(
                "paciente-1", "medico-1", "TAC", primera);
        EntradaListaEspera reciente = gestion.inscribir(
                "paciente-2", "medico-1", "TAC", segunda);

        var resultado = asignacion.asignarSiguiente(
                "medico-1", "TAC", DIA_CITA.withHour(10), 30);

        EntradaListaEspera esperada =
                asignada.equals("primera") ? antigua : reciente;
        assertEquals(esperada.getId(), resultado.entrada().getId());
    }

    // ---------------------------------------------------------------
    // Tabla 5. Solapamiento con citas existentes, caja blanca de
    // RepositorioCitasMemoria.reservar (CP-CU18-38 a 46).
    // La nueva cita es paciente-1 / medico-1, 03/12 10:00 a 10:30.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: existente {1}/{2} {3} ({4} min), cancelada={5} -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU18-38, medico-1, paciente-9, 10:00, 30,   false, ERROR_ESTADO",
        "CP-CU18-39, medico-1, paciente-9, 09:45, 30,   false, ERROR_ESTADO",
        "CP-CU18-40, medico-1, paciente-9, 10:29, 30,   false, ERROR_ESTADO",
        "CP-CU18-41, medico-9, paciente-1, 10:15, 30,   false, ERROR_ESTADO",
        "CP-CU18-42, medico-1, paciente-9, 10:30, 30,   false, OK",
        "CP-CU18-43, medico-1, paciente-9, 09:30, 30,   false, OK",
        "CP-CU18-44, medico-9, paciente-9, 10:00, 30,   false, OK",
        "CP-CU18-45, medico-1, paciente-9, 10:00, 30,   true,  OK",
        "CP-CU18-46, medico-1, paciente-9, 09:00, NULL, false, ERROR_ESTADO"
    })
    void solapamiento(String caso, String medicoExistente,
            String pacienteExistente, LocalTime inicioExistente,
            Integer duracionExistente, boolean cancelada, String esperado) {
        LocalDateTime inicio = DIA_CITA.with(inicioExistente);
        Cita existente = duracionExistente == null
                ? new Cita("cita-existente", pacienteExistente,
                        medicoExistente, "RM", inicio)
                : new Cita("cita-existente", pacienteExistente,
                        medicoExistente, "RM", inicio, duracionExistente);
        if (cancelada) {
            existente.cancelar();
        }
        citas.guardar(existente);
        EntradaListaEspera entrada = gestion.inscribir(
                "paciente-1", "medico-1", "TAC", PrioridadPrueba.ORDINARIA);
        LocalDateTime nueva = DIA_CITA.withHour(10);

        if (esperado.equals("OK")) {
            var resultado = asignacion.asignarSiguiente(
                    "medico-1", "TAC", nueva, 30);
            assertNotNull(resultado.cita());
            assertEquals(EstadoEntradaListaEspera.CITADA,
                    resultado.entrada().getEstado());
        } else {
            assertThrows(IllegalStateException.class,
                    () -> asignacion.asignarSiguiente(
                            "medico-1", "TAC", nueva, 30));
            assertSiguePendiente(entrada);
        }
    }

    private void assertSiguePendiente(EntradaListaEspera entrada) {
        assertEquals(EstadoEntradaListaEspera.PENDIENTE,
                gestion.consultarEntrada(entrada.getId()).getEstado());
    }

    /** Traduce la columna fecha: AHORA+n minutos, NULL o MAX. */
    private static LocalDateTime fecha(String valor) {
        if (valor == null) {
            return null;
        }
        if (valor.equals("MAX")) {
            return LocalDateTime.MAX;
        }
        return AHORA.plusMinutes(Long.parseLong(valor.substring("AHORA+".length())));
    }
}
