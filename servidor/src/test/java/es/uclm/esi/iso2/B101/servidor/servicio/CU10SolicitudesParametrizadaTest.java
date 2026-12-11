package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;

/**
 * Casos de prueba CP-CU10-xx del diseño de pruebas de CU10
 * (docs/pruebas/CU10-diseno-pruebas.md). Cada fila de @CsvSource
 * es un caso de la tabla y su identificador aparece en el nombre.
 */
class CU10SolicitudesParametrizadaTest {

    /** Instante fijo: "ahora" es 10/12/2026 10:00 (UTC). */
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);

    private ServicioPrescripcionesDiagnosticas servicio;

    @BeforeEach
    void preparar() {
        AtomicInteger ids = new AtomicInteger();
        servicio = new ServicioPrescripcionesDiagnosticas(
                new RepositorioPrescripcionesDiagnosticasMemoria(),
                RELOJ,
                (medico, paciente) -> true,
                () -> "s-" + ids.getAndIncrement());
    }

    /** Crea una solicitud de medico-1 y la lleva hasta {@code estado} por el camino permitido. */
    private SolicitudPruebaDiagnostica solicitudEn(EstadoSolicitudPrueba estado) {
        SolicitudPruebaDiagnostica s = servicio.prescribir("medico-1", "paciente-1", "RM",
                "Indicación", "Justificación", PrioridadPrueba.ORDINARIA);
        switch (estado) {
            case PENDIENTE -> { }
            case CITADA -> servicio.cambiarEstado("medico-1", s.getId(), EstadoSolicitudPrueba.CITADA, null);
            case REALIZADA -> {
                servicio.cambiarEstado("medico-1", s.getId(), EstadoSolicitudPrueba.CITADA, null);
                servicio.cambiarEstado("medico-1", s.getId(), EstadoSolicitudPrueba.REALIZADA, null);
            }
            case CANCELADA -> servicio.cambiarEstado(
                    "medico-1", s.getId(), EstadoSolicitudPrueba.CANCELADA, "Motivo inicial");
        }
        return s;
    }

    // ---------------------------------------------------------------
    // Tabla 1. Consultar solicitudes con filtro (CP-CU10-01 a 10)
    // Datos: medico-1 tiene una solicitud en cada estado; medico-2, una PENDIENTE.
    // Válidos: each use. Inválidos: uno a uno, resto válidos.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, estado={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU10-01, medico-1, NULL,      4",
        "CP-CU10-02, medico-1, PENDIENTE, 1",
        "CP-CU10-03, medico-1, CITADA,    1",
        "CP-CU10-04, medico-1, REALIZADA, 1",
        "CP-CU10-05, medico-1, CANCELADA, 1",
        "CP-CU10-06, medico-2, NULL,      1",
        "CP-CU10-07, medico-3, NULL,      0",
        "CP-CU10-08, NULL,     NULL,      ERROR_ARGUMENTO",
        "CP-CU10-09, '',       NULL,      ERROR_ARGUMENTO",
        "CP-CU10-10, '   ',    NULL,      ERROR_ARGUMENTO"
    })
    void consultarConFiltro(String caso, String medicoId, EstadoSolicitudPrueba estado,
            String esperado) {
        for (EstadoSolicitudPrueba e : EstadoSolicitudPrueba.values()) {
            solicitudEn(e);
        }
        servicio.prescribir("medico-2", "paciente-2", "TAC", "I", "J", PrioridadPrueba.URGENTE);

        if (esperado.equals("ERROR_ARGUMENTO")) {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarSolicitudes(medicoId, estado), caso);
            return;
        }
        List<SolicitudPruebaDiagnostica> resultado = servicio.consultarSolicitudes(medicoId, estado);

        assertEquals(Integer.parseInt(esperado), resultado.size(), caso);
        for (SolicitudPruebaDiagnostica s : resultado) {
            assertEquals(medicoId, s.getMedicoId(), caso);
            if (estado != null) {
                assertEquals(estado, s.getEstado(), caso);
            }
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Cambiar el estado: validación de entradas (CP-CU10-11 a 25)
    // Datos: s-0 es de medico-1 y está PENDIENTE.
    // Válidos: each use. Inválidos: uno a uno, resto válidos.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, id={2}, estado={3}, motivo={4} -> {5}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU10-11, medico-1, s-0,       CANCELADA, Ya no es necesaria, OK",
        "CP-CU10-12, medico-1, s-0,       CITADA,    NULL,               OK",
        "CP-CU10-13, medico-1, s-0,       CITADA,    '',                 OK",
        "CP-CU10-14, NULL,     s-0,       CANCELADA, Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-15, '',       s-0,       CANCELADA, Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-16, '   ',    s-0,       CANCELADA, Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-17, medico-1, NULL,      CANCELADA, Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-18, medico-1, '',        CANCELADA, Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-19, medico-1, '   ',     CANCELADA, Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-20, medico-1, s-0,       NULL,      Ya no es necesaria, ERROR_ARGUMENTO",
        "CP-CU10-21, medico-1, s-0,       CANCELADA, NULL,               ERROR_ARGUMENTO",
        "CP-CU10-22, medico-1, s-0,       CANCELADA, '',                 ERROR_ARGUMENTO",
        "CP-CU10-23, medico-1, s-0,       CANCELADA, '   ',              ERROR_ARGUMENTO",
        "CP-CU10-24, medico-2, s-0,       CANCELADA, Ya no es necesaria, NO_ENCONTRADA",
        "CP-CU10-25, medico-1, no-existe, CANCELADA, Ya no es necesaria, NO_ENCONTRADA"
    })
    void cambiarEstadoValidaEntradas(String caso, String medicoId, String id,
            EstadoSolicitudPrueba estado, String motivo, String esperado) {
        solicitudEn(EstadoSolicitudPrueba.PENDIENTE);

        switch (esperado) {
            case "OK" -> {
                SolicitudPruebaDiagnostica s = servicio.cambiarEstado(medicoId, id, estado, motivo);
                assertEquals(estado, s.getEstado(), caso);
                assertEquals(motivo == null ? "" : motivo.strip(), s.getMotivoEstado(), caso);
            }
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class,
                    () -> servicio.cambiarEstado(medicoId, id, estado, motivo), caso);
            default -> assertThrows(NoSuchElementException.class,
                    () -> servicio.cambiarEstado(medicoId, id, estado, motivo), caso);
        }
        if (!esperado.equals("OK")) {
            SolicitudPruebaDiagnostica s0 = servicio.consultarDetalle("medico-1", "s-0");
            assertEquals(EstadoSolicitudPrueba.PENDIENTE, s0.getEstado(), caso);
            assertEquals("", s0.getMotivoEstado(), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 3. Transiciones de estado (CP-CU10-26 a 41)
    // Todas las combinaciones origen x destino (16), con motivo válido.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} -> {2} = {3}")
    @CsvSource({
        "CP-CU10-26, PENDIENTE, PENDIENTE, ERROR_ESTADO",
        "CP-CU10-27, PENDIENTE, CITADA,    OK",
        "CP-CU10-28, PENDIENTE, REALIZADA, ERROR_ESTADO",
        "CP-CU10-29, PENDIENTE, CANCELADA, OK",
        "CP-CU10-30, CITADA,    PENDIENTE, ERROR_ESTADO",
        "CP-CU10-31, CITADA,    CITADA,    ERROR_ESTADO",
        "CP-CU10-32, CITADA,    REALIZADA, OK",
        "CP-CU10-33, CITADA,    CANCELADA, OK",
        "CP-CU10-34, REALIZADA, PENDIENTE, ERROR_ESTADO",
        "CP-CU10-35, REALIZADA, CITADA,    ERROR_ESTADO",
        "CP-CU10-36, REALIZADA, REALIZADA, ERROR_ESTADO",
        "CP-CU10-37, REALIZADA, CANCELADA, ERROR_ESTADO",
        "CP-CU10-38, CANCELADA, PENDIENTE, ERROR_ESTADO",
        "CP-CU10-39, CANCELADA, CITADA,    ERROR_ESTADO",
        "CP-CU10-40, CANCELADA, REALIZADA, ERROR_ESTADO",
        "CP-CU10-41, CANCELADA, CANCELADA, ERROR_ESTADO"
    })
    void transiciones(String caso, EstadoSolicitudPrueba origen,
            EstadoSolicitudPrueba destino, String esperado) {
        SolicitudPruebaDiagnostica s = solicitudEn(origen);

        if (esperado.equals("OK")) {
            servicio.cambiarEstado("medico-1", s.getId(), destino, "Motivo del cambio");
            assertEquals(destino, servicio.consultarDetalle("medico-1", s.getId()).getEstado(), caso);
        } else {
            assertThrows(IllegalStateException.class,
                    () -> servicio.cambiarEstado("medico-1", s.getId(), destino, "Motivo del cambio"),
                    caso);
            assertEquals(origen, servicio.consultarDetalle("medico-1", s.getId()).getEstado(), caso);
        }
    }
}
