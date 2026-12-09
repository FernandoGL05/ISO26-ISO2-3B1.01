package es.uclm.esi.iso2.B101.servidor.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class BloqueoAgendaTest {
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 14);

    private static BloqueoAgenda bloqueo(String creadoPor) {
        return new BloqueoAgenda(" BLQ-1 ", " medico-1 ", FECHA,
                LocalTime.of(8, 0), LocalTime.of(9, 0), "  Reunión  ", creadoPor);
    }

    @Test
    void normalizaLosTextosYNaceActivo() {
        BloqueoAgenda bloqueo = bloqueo(null);
        assertEquals("BLQ-1", bloqueo.getId());
        assertEquals("medico-1", bloqueo.getMedicoId());
        assertEquals("Reunión", bloqueo.getMotivo());
        assertEquals("", bloqueo.getCreadoPor());
        assertEquals(FECHA, bloqueo.getFecha());
        assertTrue(bloqueo.isActivo());
        assertEquals("admision-1", bloqueo(" admision-1 ").getCreadoPor());
    }

    @Test
    void detectaSolapamientosSoloMientrasEstaActivo() {
        BloqueoAgenda bloqueo = bloqueo("admision-1");
        assertTrue(bloqueo.seSolapaCon(LocalTime.of(8, 30), LocalTime.of(9, 30)));
        assertTrue(bloqueo.seSolapaCon(LocalTime.of(7, 30), LocalTime.of(8, 1)));
        assertFalse(bloqueo.seSolapaCon(LocalTime.of(9, 0), LocalTime.of(9, 30)));
        assertFalse(bloqueo.seSolapaCon(LocalTime.of(7, 0), LocalTime.of(8, 0)));

        bloqueo.anular();
        assertFalse(bloqueo.isActivo());
        assertFalse(bloqueo.seSolapaCon(LocalTime.of(8, 30), LocalTime.of(9, 30)));
        assertThrows(IllegalStateException.class, bloqueo::anular);
    }

    @Test
    void rechazaDatosObligatoriosAusentes() {
        LocalTime ocho = LocalTime.of(8, 0);
        LocalTime nueve = LocalTime.of(9, 0);
        assertThrows(IllegalArgumentException.class,
                () -> new BloqueoAgenda(null, "medico-1", FECHA, ocho, nueve, "m", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new BloqueoAgenda("B", "medico-1", null, ocho, nueve, "m", ""));
        assertThrows(IllegalArgumentException.class,
                () -> new BloqueoAgenda("B", "medico-1", FECHA, ocho, null, "m", ""));
        assertThrows(NullPointerException.class, () -> bloqueo("a").seSolapaCon(null, nueve));
    }
}
