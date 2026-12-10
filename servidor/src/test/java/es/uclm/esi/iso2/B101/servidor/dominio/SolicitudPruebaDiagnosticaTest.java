package es.uclm.esi.iso2.B101.servidor.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SolicitudPruebaDiagnosticaTest {
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 22, 10, 0);

    @Test
    @DisplayName("CP-CU08-01, CP-CU08-02, CP-CU08-03, CP-CU08-41: conserva datos, prioridad y estado PENDIENTE")
    void conservaLosDatosYComienzaEnEstadoPendienteParaCadaPrioridad() {
        for (PrioridadPrueba prioridad : PrioridadPrueba.values()) {
            SolicitudPruebaDiagnostica solicitud = new SolicitudPruebaDiagnostica(
                    "solicitud-1",
                    "medico-1",
                    "paciente-1",
                    "Resonancia",
                    "Dolor persistente",
                    "Descartar lesión",
                    prioridad,
                    FECHA);

            assertEquals("solicitud-1", solicitud.getId());
            assertEquals("medico-1", solicitud.getMedicoId());
            assertEquals("paciente-1", solicitud.getPacienteId());
            assertEquals(prioridad, solicitud.getPrioridad());
            assertEquals(FECHA, solicitud.getFecha());
            assertEquals(EstadoSolicitudPrueba.PENDIENTE, solicitud.getEstado());
        }
    }

    @Test
    @DisplayName("CP-CU08-10,13,16: rechaza campos obligatorios nulos o vacios")
    void rechazaCamposObligatoriosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> crear(null, "m", "p", PrioridadPrueba.URGENTE));
        assertThrows(IllegalArgumentException.class, () -> crear("id", " ", "p", PrioridadPrueba.URGENTE));
        assertThrows(IllegalArgumentException.class, () -> crear("id", "m", null, PrioridadPrueba.URGENTE));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SolicitudPruebaDiagnostica(
                        "id", "m", "p", " ", "indicación", "justificación",
                        PrioridadPrueba.ORDINARIA, FECHA));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SolicitudPruebaDiagnostica(
                        "id", "m", "p", "TAC", " ", "justificación",
                        PrioridadPrueba.ORDINARIA, FECHA));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SolicitudPruebaDiagnostica(
                        "id", "m", "p", "TAC", "indicación", " ",
                        PrioridadPrueba.ORDINARIA, FECHA));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "CP-CU08-40, fecha",
        "CP-CU08-41, prioridad",
        "CP-CU08-42, id"
    })
    @DisplayName("rechaza datos invalidos de entidad")
    void rechazaFechaPrioridadOIdInvalidos(String caso, String campo) {
        assertThrows(IllegalArgumentException.class, () -> {
            switch (campo) {
                case "fecha" -> new SolicitudPruebaDiagnostica(
                        "id", "m", "p", "TAC", "indicación", "justificación",
                        PrioridadPrueba.ORDINARIA, null);
                case "prioridad" -> crear("id", "m", "p", null);
                case "id" -> crear("", "m", "p", PrioridadPrueba.ORDINARIA);
                default -> throw new IllegalArgumentException(campo);
            }
        });
    }

    private static SolicitudPruebaDiagnostica crear(
            String id, String medicoId, String pacienteId, PrioridadPrueba prioridad) {
        return new SolicitudPruebaDiagnostica(
                id, medicoId, pacienteId, "TAC", "indicación", "justificación", prioridad, FECHA);
    }
}
