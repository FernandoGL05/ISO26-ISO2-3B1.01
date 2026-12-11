package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.sun.net.httpserver.HttpServer;

import es.uclm.esi.iso2.B101.servidor.api.AutorizadorGestionCitas;
import es.uclm.esi.iso2.B101.servidor.api.GestionCitasHttpHandler;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;

/**
 * Casos CP-CU16-xx del diseno de pruebas de CU16
 * (docs/pruebas/CU16-diseno-pruebas.md). Cada fila de @CsvSource
 * identifica un caso de prueba.
 */
class CU16GestionCitasParametrizadaTest {

    private static final String BASE = "/api/gestion-citas";
    private static final String TOKEN = "Bearer admision-test";
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime AHORA = LocalDateTime.now(RELOJ);
    private static final LocalDateTime FECHA_SOLAPAMIENTO =
            LocalDateTime.of(2026, 12, 10, 11, 0);

    private RepositorioCitasMemoria citas;
    private RepositorioHorariosMemoria horarios;
    private RepositorioBloqueosAgendaMemoria bloqueos;
    private ServicioGestionCitas gestion;

    @BeforeEach
    void preparar() {
        citas = new RepositorioCitasMemoria();
        horarios = new RepositorioHorariosMemoria();
        bloqueos = new RepositorioBloqueosAgendaMemoria();
        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        for (DayOfWeek dia : DayOfWeek.values()) {
            servicioHorarios.configurarHorario(
                    "H-CU16-" + dia,
                    TipoRecursoHorario.MEDICO,
                    "medico-1",
                    dia,
                    LocalTime.of(0, 0),
                    LocalTime.of(23, 59),
                    30,
                    true,
                    "");
        }
        gestion = new ServicioGestionCitas(
                citas, horarios, bloqueos, RELOJ);
    }

    // ---------------------------------------------------------------
    // Tabla 1. Asignar cita (CP-CU16-01 a 30).
    // CP-16 a CP-18 prueban el formato de fecha en el handler HTTP;
    // CP-25 prueba la duracion nula en ese mismo limite.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: paciente={1}, medico={2}, prueba={3}, fecha={4}, duracion={5} -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU16-01, paciente-1, medico-1, TAC, AHORA+1D,       30,   OK",
        "CP-CU16-02, paciente-1, medico-1, TAC, AHORA+1D,       1,    OK",
        "CP-CU16-03, paciente-1, medico-1, TAC, AHORA+1D,       2,    OK",
        "CP-CU16-04, paciente-1, medico-1, TAC, AHORA+1D,       1439, OK",
        "CP-CU16-05, paciente-1, medico-1, TAC, AHORA+1D,       1440, OK",
        "CP-CU16-06, NULL,       medico-1, TAC, AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-07, '',         medico-1, TAC, AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-08, ' ',        medico-1, TAC, AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-09, paciente-1, NULL,     TAC, AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-10, paciente-1, '',       TAC, AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-11, paciente-1, ' ',      TAC, AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-12, paciente-1, medico-1, NULL, AHORA+1D,      30,   ERROR_ARGUMENTO",
        "CP-CU16-13, paciente-1, medico-1, '',  AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-14, paciente-1, medico-1, ' ', AHORA+1D,       30,   ERROR_ARGUMENTO",
        "CP-CU16-15, paciente-1, medico-1, TAC, NULL,           30,   ERROR_ARGUMENTO",
        "CP-CU16-19, paciente-1, medico-1, TAC, AHORA+1MIN,     30,   OK",
        "CP-CU16-20, paciente-1, medico-1, TAC, AHORA,          30,   ERROR_ARGUMENTO",
        "CP-CU16-21, paciente-1, medico-1, TAC, AHORA-1MIN,     30,   ERROR_ARGUMENTO",
        "CP-CU16-22, paciente-1, medico-1, TAC, AHORA+1D,       0,    ERROR_ARGUMENTO",
        "CP-CU16-23, paciente-1, medico-1, TAC, AHORA+1D,       -1,   ERROR_ARGUMENTO",
        "CP-CU16-24, paciente-1, medico-1, TAC, AHORA+1D,       1441, ERROR_ARGUMENTO",
        "CP-CU16-26, paciente-1, medico-1, TAC, SOLAPAMIENTO,   30,   ERROR_ESTADO",
        "CP-CU16-27, paciente-1, medico-1, TAC, SOLAPAMIENTO,   30,   ERROR_ESTADO",
        "CP-CU16-28, paciente-1, medico-1, TAC, SOLAPAMIENTO,   30,   OK",
        "CP-CU16-29, paciente-1, medico-1, TAC, SOLAPAMIENTO,   30,   OK",
        "CP-CU16-30, paciente-1, medico-1, TAC, SOLAPAMIENTO,   30,   ERROR_ESTADO"
    })
    void asignarCita(
            String caso,
            String pacienteId,
            String medicoId,
            String tipoPrueba,
            String fecha,
            int duracion,
            String esperado) {
        prepararCitaSolapamiento(caso);
        LocalDateTime fechaHora = fecha(fecha);

        if ("OK".equals(esperado)) {
            Cita cita = gestion.asignarCita(
                    pacienteId, medicoId, tipoPrueba, fechaHora, duracion);

            assertNotNull(cita.getId());
            assertFalse(cita.getId().isBlank());
            assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
            assertEquals(pacienteId, cita.getPacienteId());
            assertEquals(medicoId, cita.getMedicoId());
            assertEquals(tipoPrueba, cita.getTipoPrueba());
            assertEquals(fechaHora, cita.getFechaHora());
            assertEquals(duracion, cita.getDuracionMinutos().getAsInt());
            assertSame(cita, citas.buscarPorId(cita.getId()).orElseThrow());
            assertEquals(
                    "CP-CU16-28".equals(caso)
                            || "CP-CU16-29".equals(caso) ? 2 : 1,
                    citasRelacionadas().size());
        } else {
            Class<? extends RuntimeException> tipoError =
                    "ERROR_ESTADO".equals(esperado)
                            ? IllegalStateException.class
                            : IllegalArgumentException.class;
            assertThrows(tipoError, () -> gestion.asignarCita(
                    pacienteId, medicoId, tipoPrueba, fechaHora, duracion));
            assertEquals(
                    caso.compareTo("CP-CU16-26") >= 0
                            && caso.compareTo("CP-CU16-30") <= 0 ? 1 : 0,
                    citasRelacionadas().size());
        }
    }

    @ParameterizedTest(name = "{0}: operacion={1}, fecha={2}, duracion={3} -> {4}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU16-16, asignar,      '',                         30,   ERROR_ARGUMENTO",
        "CP-CU16-17, asignar,      ' ',                        30,   ERROR_ARGUMENTO",
        "CP-CU16-18, asignar,      15/12/2026 10:00,           30,   ERROR_ARGUMENTO",
        "CP-CU16-25, asignar,      AHORA+1D,                   NULL, ERROR_ARGUMENTO",
        "CP-CU16-34, reprogramar,  '',                         30,   ERROR_ARGUMENTO",
        "CP-CU16-35, reprogramar,  ' ',                        30,   ERROR_ARGUMENTO",
        "CP-CU16-36, reprogramar,  15/12/2026 10:00,           30,   ERROR_ARGUMENTO"
    })
    void rechazarEntradasHttpNoRepresentablesEnElServicio(
            String caso,
            String operacion,
            String fecha,
            String duracion,
            String esperado) throws Exception {
        Cita original = null;
        if ("reprogramar".equals(operacion)) {
            original = nuevaCita(
                    "cita-1", "paciente-1", "medico-1",
                    AHORA.plusDays(1), 30, EstadoCita.PROGRAMADA);
            citas.guardar(original);
        }

        String fechaJson = fecha.startsWith("AHORA")
                ? fecha(fecha).toString()
                : fecha;
        String cuerpo = "reprogramar".equals(operacion)
                ? "{\"fechaHora\":\"" + fechaJson + "\"}"
                : "{\"pacienteId\":\"paciente-1\","
                        + "\"medicoId\":\"medico-1\","
                        + "\"tipoPrueba\":\"TAC\","
                        + "\"fechaHora\":\"" + fechaJson + "\","
                        + "\"duracionMinutos\":"
                        + (duracion == null ? "null" : duracion) + "}";

        HttpResponse<String> respuesta = enviarHttp(
                "reprogramar".equals(operacion)
                        ? "PUT" : "POST",
                "reprogramar".equals(operacion)
                        ? BASE + "/cita-1/reprogramacion" : BASE,
                cuerpo);

        assertEquals(400, respuesta.statusCode(), esperado + " (" + caso + ")");
        assertTrue(respuesta.body().contains("DATOS_INVALIDOS"));
        if (original == null) {
            assertTrue(citas.buscarPorPacienteId("paciente-1").isEmpty());
            assertTrue(citas.buscarPorMedicoId("medico-1").isEmpty());
        } else {
            assertSame(original, citas.buscarPorId("cita-1").orElseThrow());
            assertEquals(AHORA.plusDays(1), original.getFechaHora());
            assertEquals(EstadoCita.PROGRAMADA, original.getEstado());
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Reprogramar cita (CP-CU16-31 a 45).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: cita={1}, estado inicial={2}, fecha={3} -> {4}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU16-31, cita-1, PROGRAMADA, AHORA+2D, OK",
        "CP-CU16-32, cita-1, CONFIRMADA, AHORA+2D, OK",
        "CP-CU16-33, cita-1, PROGRAMADA, NULL,      ERROR_ARGUMENTO",
        "CP-CU16-37, cita-1, PROGRAMADA, AHORA,     ERROR_ARGUMENTO",
        "CP-CU16-38, cita-1, PROGRAMADA, AHORA-1MIN, ERROR_ARGUMENTO",
        "CP-CU16-39, cita-1, PROGRAMADA, AHORA+2D,  ERROR_ESTADO",
        "CP-CU16-40, cita-no-existe, PROGRAMADA, AHORA+2D, NO_ENCONTRADA",
        "CP-CU16-41, cita-1, CANCELADA,  AHORA+2D, ERROR_ESTADO",
        "CP-CU16-42, cita-1, REALIZADA,  AHORA+2D, ERROR_ESTADO",
        "CP-CU16-43, NULL,    PROGRAMADA, AHORA+2D, ERROR_ARGUMENTO",
        "CP-CU16-44, '',      PROGRAMADA, AHORA+2D, ERROR_ARGUMENTO",
        "CP-CU16-45, ' ',    PROGRAMADA, AHORA+2D, ERROR_ARGUMENTO"
    })
    void reprogramarCita(
            String caso,
            String citaId,
            EstadoCita estadoInicial,
            String fecha,
            String esperado) {
        Cita original = null;
        if (!"CP-CU16-40".equals(caso)) {
            original = nuevaCita(
                    "cita-1", "paciente-1", "medico-1",
                    AHORA.plusDays(1), 30, estadoInicial);
            citas.guardar(original);
        }
        if ("CP-CU16-39".equals(caso)) {
            citas.guardar(nuevaCita(
                    "cita-conflicto", "paciente-9", "medico-1",
                    fecha(fecha), 30, EstadoCita.PROGRAMADA));
        }

        LocalDateTime fechaHora = fecha(fecha);
        if ("OK".equals(esperado)) {
            Cita reprogramada = gestion.reprogramarCita(citaId, fechaHora);

            assertEquals(citaId, reprogramada.getId());
            assertEquals(fechaHora, reprogramada.getFechaHora());
            assertEquals(estadoInicial, reprogramada.getEstado());
            assertEquals(
                    "CP-CU16-32".equals(caso)
                            ? EstadoCita.CONFIRMADA : EstadoCita.PROGRAMADA,
                    citas.buscarPorId(citaId).orElseThrow().getEstado());
            assertEquals("paciente-1", reprogramada.getPacienteId());
            assertEquals("medico-1", reprogramada.getMedicoId());
            assertEquals("TAC", reprogramada.getTipoPrueba());
            assertEquals(30, reprogramada.getDuracionMinutos().getAsInt());
        } else {
            Class<? extends RuntimeException> tipoError = switch (esperado) {
                case "ERROR_ARGUMENTO" -> IllegalArgumentException.class;
                case "ERROR_ESTADO" -> IllegalStateException.class;
                case "NO_ENCONTRADA" -> NoSuchElementException.class;
                default -> throw new IllegalArgumentException(esperado);
            };
            assertThrows(tipoError,
                    () -> gestion.reprogramarCita(citaId, fechaHora));
            if (original != null) {
                assertSame(original, citas.buscarPorId("cita-1").orElseThrow());
                assertEquals(AHORA.plusDays(1), original.getFechaHora());
                assertEquals(estadoInicial, original.getEstado());
            } else {
                assertTrue(citas.buscarPorId("cita-no-existe").isEmpty());
            }
        }
    }

    @Test
    void rechazaAsignacionSinHorarioOperativoActivo() {
        assertThrows(IllegalStateException.class, () -> gestion.asignarCita(
                "paciente-2", "medico-sin-horario", "TAC",
                FECHA_SOLAPAMIENTO, 30));

        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        servicioHorarios.configurarHorario(
                "H-INACTIVO",
                TipoRecursoHorario.MEDICO,
                "medico-inactivo",
                FECHA_SOLAPAMIENTO.getDayOfWeek(),
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                30,
                false,
                "");

        assertThrows(IllegalStateException.class, () -> gestion.asignarCita(
                "paciente-2", "medico-inactivo", "TAC",
                FECHA_SOLAPAMIENTO, 30));
        assertTrue(citas.buscarPorMedicoId("medico-inactivo").isEmpty());
    }

    @Test
    void validaLimitesDelHorarioOperativoAlAsignar() {
        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        servicioHorarios.configurarHorario(
                "H-LIMITES",
                TipoRecursoHorario.MEDICO,
                "medico-limites",
                FECHA_SOLAPAMIENTO.getDayOfWeek(),
                LocalTime.of(8, 0),
                LocalTime.of(10, 0),
                30,
                true,
                "");

        Cita exacta = gestion.asignarCita(
                "paciente-2", "medico-limites", "TAC",
                FECHA_SOLAPAMIENTO.minusMinutes(180), 120);
        assertEquals(LocalDateTime.of(2026, 12, 10, 8, 0),
                exacta.getFechaHora());

        assertThrows(IllegalStateException.class, () -> gestion.asignarCita(
                "paciente-3", "medico-limites", "TAC",
                FECHA_SOLAPAMIENTO.minusMinutes(210), 30));
        assertThrows(IllegalStateException.class, () -> gestion.asignarCita(
                "paciente-4", "medico-limites", "TAC",
                FECHA_SOLAPAMIENTO.minusMinutes(30), 30));
    }

    @Test
    void rechazaAsignacionDentroDeBloqueoActivoYPermiteContiguidad() {
        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        servicioHorarios.configurarHorario(
                "H-BLOQUEOS",
                TipoRecursoHorario.MEDICO,
                "medico-bloqueos",
                FECHA_SOLAPAMIENTO.getDayOfWeek(),
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                30,
                true,
                "");
        bloqueos.guardar(new BloqueoAgenda(
                "BLQ-1",
                "medico-bloqueos",
                FECHA_SOLAPAMIENTO.toLocalDate(),
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "Operacion",
                "admision-1"));

        assertThrows(IllegalStateException.class, () -> gestion.asignarCita(
                "paciente-bloqueado", "medico-bloqueos", "TAC",
                FECHA_SOLAPAMIENTO.plusMinutes(15), 30));

        Cita contiguaInicio = gestion.asignarCita(
                "paciente-inicio", "medico-bloqueos", "TAC",
                FECHA_SOLAPAMIENTO.minusMinutes(30), 30);
        Cita contiguaFin = gestion.asignarCita(
                "paciente-fin", "medico-bloqueos", "TAC",
                FECHA_SOLAPAMIENTO.plusHours(1), 30);
        assertNotNull(contiguaInicio.getId());
        assertNotNull(contiguaFin.getId());
    }

    @Test
    void reprogramacionValidaHorarioYBloqueosSinModificarOriginal() {
        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        servicioHorarios.configurarHorario(
                "H-REPROGRAMACION",
                TipoRecursoHorario.MEDICO,
                "medico-reprogramacion",
                FECHA_SOLAPAMIENTO.getDayOfWeek(),
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                30,
                true,
                "");
        bloqueos.guardar(new BloqueoAgenda(
                "BLQ-REPRO",
                "medico-reprogramacion",
                FECHA_SOLAPAMIENTO.toLocalDate(),
                LocalTime.of(13, 0),
                LocalTime.of(14, 0),
                "Reunion",
                "admision-1"));

        Cita original = nuevaCita(
                "cita-repro",
                "paciente-repro",
                "medico-reprogramacion",
                FECHA_SOLAPAMIENTO.minusHours(1),
                30,
                EstadoCita.PROGRAMADA);
        citas.guardar(original);

        assertThrows(IllegalStateException.class, () -> gestion.reprogramarCita(
                "cita-repro", FECHA_SOLAPAMIENTO.plusHours(2)));
        assertSame(original, citas.buscarPorId("cita-repro").orElseThrow());
        assertEquals(FECHA_SOLAPAMIENTO.minusHours(1),
                original.getFechaHora());

        Cita reprogramada = gestion.reprogramarCita(
                "cita-repro", FECHA_SOLAPAMIENTO.minusMinutes(30));
        assertEquals(FECHA_SOLAPAMIENTO.minusMinutes(30),
                reprogramada.getFechaHora());

        assertThrows(IllegalStateException.class, () -> gestion.reprogramarCita(
                "cita-repro", FECHA_SOLAPAMIENTO.plusHours(7)));
    }

    @Test
    void bloqueoAnuladoODeOtroMedicoNoImpideAsignar() {
        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        servicioHorarios.configurarHorario(
                "H-OTROS",
                TipoRecursoHorario.MEDICO,
                "medico-otros",
                FECHA_SOLAPAMIENTO.getDayOfWeek(),
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                30,
                true,
                "");
        BloqueoAgenda anulado = new BloqueoAgenda(
                "BLQ-ANULADO",
                "medico-otros",
                FECHA_SOLAPAMIENTO.toLocalDate(),
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "Anulado",
                "admision-1");
        anulado.anular();
        bloqueos.guardar(anulado);
        bloqueos.guardar(new BloqueoAgenda(
                "BLQ-OTRO",
                "medico-diferente",
                FECHA_SOLAPAMIENTO.toLocalDate(),
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "Otro",
                "admision-1"));

        Cita cita = gestion.asignarCita(
                "paciente-otros", "medico-otros", "TAC",
                FECHA_SOLAPAMIENTO.plusMinutes(15), 30);
        assertNotNull(cita.getId());
    }

    @Test
    void rechazaPorHorarioOBloqueoMedianteHTTP() {
        ServicioHorarios servicioHorarios = new ServicioHorarios(horarios);
        servicioHorarios.configurarHorario(
                "H-HTTP",
                TipoRecursoHorario.MEDICO,
                "medico-http",
                FECHA_SOLAPAMIENTO.getDayOfWeek(),
                LocalTime.of(8, 0),
                LocalTime.of(18, 0),
                30,
                true,
                "");
        bloqueos.guardar(new BloqueoAgenda(
                "BLQ-HTTP",
                "medico-http",
                FECHA_SOLAPAMIENTO.toLocalDate(),
                LocalTime.of(11, 0),
                LocalTime.of(12, 0),
                "Bloqueado",
                "admision-1"));

        String cuerpo = "{\"pacienteId\":\"paciente-http\","
                + "\"medicoId\":\"medico-http\","
                + "\"tipoPrueba\":\"TAC\","
                + "\"fechaHora\":\"" + FECHA_SOLAPAMIENTO.plusMinutes(15) + "\","
                + "\"duracionMinutos\":30}";

        HttpResponse<String> respuesta = assertDoesNotThrow(() ->
                enviarHttp("POST", BASE, cuerpo));
        assertEquals(409, respuesta.statusCode());
        assertTrue(respuesta.body().contains("CONFLICTO"));
    }

    @Test
    void exigeLosRepositoriosDeHorarioYBloqueos() {
        assertThrows(NullPointerException.class, () ->
                new ServicioGestionCitas(citas, null, bloqueos, RELOJ));
        assertThrows(NullPointerException.class, () ->
                new ServicioGestionCitas(citas, horarios, null, RELOJ));
        assertThrows(NullPointerException.class, () ->
                new ServicioGestionCitas(citas, horarios, bloqueos, null));
    }

    // ---------------------------------------------------------------
    // Tabla 3. Cancelar cita (CP-CU16-46 a 53).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: cita={1}, estado inicial={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU16-46, cita-1, PROGRAMADA, OK",
        "CP-CU16-47, cita-1, CONFIRMADA, OK",
        "CP-CU16-48, cita-1, REALIZADA,  ERROR_ESTADO",
        "CP-CU16-49, cita-no-existe, PROGRAMADA, NO_ENCONTRADA",
        "CP-CU16-50, NULL,    PROGRAMADA, ERROR_ARGUMENTO",
        "CP-CU16-51, '',      PROGRAMADA, ERROR_ARGUMENTO",
        "CP-CU16-52, ' ',    PROGRAMADA, ERROR_ARGUMENTO",
        "CP-CU16-53, cita-1, CANCELADA,  OK"
    })
    void cancelarCita(
            String caso,
            String citaId,
            EstadoCita estadoInicial,
            String esperado) {
        Cita original = null;
        if (!"CP-CU16-49".equals(caso)) {
            original = nuevaCita(
                    "cita-1", "paciente-1", "medico-1",
                    AHORA.plusDays(1), 30, estadoInicial);
            citas.guardar(original);
        }

        if ("OK".equals(esperado)) {
            Cita cancelada = gestion.cancelarCita(citaId);

            assertEquals(citaId, cancelada.getId());
            assertEquals(EstadoCita.CANCELADA, cancelada.getEstado());
            assertEquals(
                    EstadoCita.CANCELADA,
                    citas.buscarPorId(citaId).orElseThrow().getEstado());
        } else {
            Class<? extends RuntimeException> tipoError =
                    "ERROR_ARGUMENTO".equals(esperado)
                            ? IllegalArgumentException.class
                            : "ERROR_ESTADO".equals(esperado)
                                    ? IllegalStateException.class
                                    : NoSuchElementException.class;
            assertThrows(tipoError, () -> gestion.cancelarCita(citaId));
            if (original != null) {
                assertSame(original, citas.buscarPorId("cita-1").orElseThrow());
                assertEquals(estadoInicial, original.getEstado());
            } else {
                assertTrue(citas.buscarPorId("cita-no-existe").isEmpty());
            }
        }
    }

    private void prepararCitaSolapamiento(String caso) {
        String medicoExistente;
        String pacienteExistente;
        LocalDateTime inicio;
        Integer duracion;
        boolean cancelada = false;

        switch (caso) {
            case "CP-CU16-26" -> {
                medicoExistente = "medico-1";
                pacienteExistente = "paciente-9";
                inicio = FECHA_SOLAPAMIENTO;
                duracion = 30;
            }
            case "CP-CU16-27" -> {
                medicoExistente = "medico-9";
                pacienteExistente = "paciente-1";
                inicio = FECHA_SOLAPAMIENTO;
                duracion = 30;
            }
            case "CP-CU16-28" -> {
                medicoExistente = "medico-1";
                pacienteExistente = "paciente-9";
                inicio = FECHA_SOLAPAMIENTO.minusMinutes(30);
                duracion = 30;
            }
            case "CP-CU16-29" -> {
                medicoExistente = "medico-1";
                pacienteExistente = "paciente-9";
                inicio = FECHA_SOLAPAMIENTO;
                duracion = 30;
                cancelada = true;
            }
            case "CP-CU16-30" -> {
                medicoExistente = "medico-1";
                pacienteExistente = "paciente-9";
                inicio = FECHA_SOLAPAMIENTO.minusHours(1);
                duracion = null;
            }
            default -> {
                return;
            }
        }

        Cita existente = duracion == null
                ? new Cita("cita-existente", pacienteExistente,
                        medicoExistente, "RM", inicio)
                : new Cita("cita-existente", pacienteExistente,
                        medicoExistente, "RM", inicio, duracion);
        if (cancelada) {
            existente.cancelar();
        }
        citas.guardar(existente);
    }

    private Set<String> citasRelacionadas() {
        Set<String> ids = new LinkedHashSet<>();
        for (Cita cita : citas.buscarPorPacienteId("paciente-1")) {
            ids.add(cita.getId());
        }
        for (Cita cita : citas.buscarPorMedicoId("medico-1")) {
            ids.add(cita.getId());
        }
        return ids;
    }

    private Cita nuevaCita(
            String id,
            String pacienteId,
            String medicoId,
            LocalDateTime fechaHora,
            int duracion,
            EstadoCita estado) {
        Cita cita = new Cita(
                id, pacienteId, medicoId, "TAC", fechaHora, duracion);
        if (estado == EstadoCita.CONFIRMADA) {
            cita.confirmar();
        } else if (estado == EstadoCita.CANCELADA) {
            cita.cancelar();
        } else if (estado == EstadoCita.REALIZADA) {
            cita.marcarRealizada();
        }
        return cita;
    }

    private static LocalDateTime fecha(String valor) {
        if (valor == null) {
            return null;
        }
        return switch (valor) {
            case "AHORA" -> AHORA;
            case "AHORA+1MIN" -> AHORA.plusMinutes(1);
            case "AHORA-1MIN" -> AHORA.minusMinutes(1);
            case "AHORA+1D" -> AHORA.plusDays(1);
            case "AHORA+2D" -> AHORA.plusDays(2);
            case "SOLAPAMIENTO" -> FECHA_SOLAPAMIENTO;
            default -> LocalDateTime.parse(valor);
        };
    }

    private HttpResponse<String> enviarHttp(
            String metodo,
            String ruta,
            String cuerpo) throws Exception {
        HttpServer servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        AutorizadorGestionCitas autorizador = cabecera ->
                TOKEN.equals(cabecera)
                        ? Optional.of(new IdentidadAutenticada(
                                "admision-1", Rol.ADMISION))
                        : Optional.empty();
        GestionCitasHttpHandler.registrarEn(
                servidor,
                gestion,
                autorizador,
                new ServicioAuditoria(
                        new RepositorioAuditoriaAccesoMemoria(), RELOJ));
        servidor.start();

        try {
            URI uri = URI.create(
                    "http://127.0.0.1:" + servidor.getAddress().getPort()
                            + ruta);
            HttpRequest.BodyPublisher contenido = cuerpo == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(cuerpo);
            HttpRequest solicitud = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("Authorization", TOKEN)
                    .header("Content-Type", "application/json")
                    .method(metodo, contenido)
                    .build();
            return HttpClient.newHttpClient().send(
                    solicitud, HttpResponse.BodyHandlers.ofString());
        } finally {
            servidor.stop(0);
        }
    }
}
