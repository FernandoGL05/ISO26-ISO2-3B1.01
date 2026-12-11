package es.uclm.esi.iso2.B101.servidor.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SolicitudPruebaDiagnosticaEstadoTest {

    private static SolicitudPruebaDiagnostica nueva() {
        return new SolicitudPruebaDiagnostica("s-1", "medico-1", "paciente-1", "RM",
                "Indicación", "Justificación", PrioridadPrueba.ORDINARIA,
                LocalDateTime.of(2026, 12, 10, 9, 0));
    }

    @Test
    @DisplayName("CU10: una solicitud nueva está PENDIENTE y sin motivo")
    void nuevaPendienteSinMotivo() {
        SolicitudPruebaDiagnostica solicitud = nueva();
        assertEquals(EstadoSolicitudPrueba.PENDIENTE, solicitud.getEstado());
        assertEquals("", solicitud.getMotivoEstado());
    }

    @Test
    @DisplayName("CU10: recorre PENDIENTE -> CITADA -> REALIZADA")
    void recorridoCompleto() {
        SolicitudPruebaDiagnostica solicitud = nueva();
        solicitud.cambiarEstado(EstadoSolicitudPrueba.CITADA, null);
        solicitud.cambiarEstado(EstadoSolicitudPrueba.REALIZADA, "  Sin incidencias  ");
        assertEquals(EstadoSolicitudPrueba.REALIZADA, solicitud.getEstado());
        assertEquals("Sin incidencias", solicitud.getMotivoEstado());
    }

    @Test
    @DisplayName("CU10: cancelar exige motivo y no cambia el estado si falta")
    void cancelarExigeMotivo() {
        SolicitudPruebaDiagnostica solicitud = nueva();
        assertThrows(IllegalArgumentException.class,
                () -> solicitud.cambiarEstado(EstadoSolicitudPrueba.CANCELADA, " "));
        assertThrows(IllegalArgumentException.class,
                () -> solicitud.cambiarEstado(EstadoSolicitudPrueba.CANCELADA, null));
        assertEquals(EstadoSolicitudPrueba.PENDIENTE, solicitud.getEstado());
    }

    @Test
    @DisplayName("CU10: rechaza estado nulo y transiciones no permitidas")
    void rechazaNuloYTransicionInvalida() {
        SolicitudPruebaDiagnostica solicitud = nueva();
        assertThrows(IllegalArgumentException.class, () -> solicitud.cambiarEstado(null, "m"));
        assertThrows(IllegalStateException.class,
                () -> solicitud.cambiarEstado(EstadoSolicitudPrueba.REALIZADA, null));
        assertEquals(EstadoSolicitudPrueba.PENDIENTE, solicitud.getEstado());
    }

    @Test
    @DisplayName("CU10: los estados finales no admiten salida")
    void estadosFinales() {
        assertTrue(EstadoSolicitudPrueba.REALIZADA.esFinal());
        assertTrue(EstadoSolicitudPrueba.CANCELADA.esFinal());
        assertFalse(EstadoSolicitudPrueba.PENDIENTE.esFinal());
        assertFalse(EstadoSolicitudPrueba.CITADA.esFinal());
        assertFalse(EstadoSolicitudPrueba.PENDIENTE.puedePasarA(null));
    }
}
