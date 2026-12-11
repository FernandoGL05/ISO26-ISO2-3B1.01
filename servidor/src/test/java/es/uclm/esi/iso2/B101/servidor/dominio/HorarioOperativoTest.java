package es.uclm.esi.iso2.B101.servidor.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class HorarioOperativoTest {
    @Test
    void creaYDetectaSolapamientosEntreHorariosActivos() {
        HorarioOperativo h1 = new HorarioOperativo(
                "H-1",
                TipoRecursoHorario.MEDICO,
                "med-1",
                DayOfWeek.MONDAY,
                LocalTime.of(9, 0),
                LocalTime.of(13, 0),
                30,
                true,
                " Turno mañana ");
        HorarioOperativo solapado = new HorarioOperativo(
                "H-2",
                TipoRecursoHorario.MEDICO,
                "MED-1",
                DayOfWeek.MONDAY,
                LocalTime.of(12, 30),
                LocalTime.of(14, 0),
                30,
                true,
                null);
        HorarioOperativo contiguo = new HorarioOperativo(
                "H-3",
                TipoRecursoHorario.MEDICO,
                "med-1",
                DayOfWeek.MONDAY,
                LocalTime.of(13, 0),
                LocalTime.of(15, 0),
                30,
                true,
                "");
        HorarioOperativo inactivo = new HorarioOperativo(
                "H-4",
                TipoRecursoHorario.MEDICO,
                "med-1",
                DayOfWeek.MONDAY,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                15,
                false,
                "");

        assertEquals("Turno mañana", h1.getObservaciones());
        assertEquals(TipoRecursoHorario.MEDICO, TipoRecursoHorario.desdeTexto(" medico "));
        assertTrue(h1.seSolapaCon(solapado));
        assertFalse(h1.seSolapaCon(contiguo));
        assertFalse(h1.seSolapaCon(inactivo));
        assertFalse(inactivo.seSolapaCon(h1));
        assertFalse(h1.seSolapaCon(null));
    }

    @Test
    void rechazaParametrosInvalidos() {
        assertThrows(
                IllegalArgumentException.class,
                () -> TipoRecursoHorario.desdeTexto("OTRO"));
        assertThrows(
                IllegalArgumentException.class,
                () -> new HorarioOperativo(
                        " ",
                        TipoRecursoHorario.SALA,
                        "sala-1",
                        DayOfWeek.TUESDAY,
                        LocalTime.of(8, 0),
                        LocalTime.of(10, 0),
                        20,
                        true,
                        ""));
        assertThrows(
                IllegalArgumentException.class,
                () -> new HorarioOperativo(
                        "H-1",
                        TipoRecursoHorario.SALA,
                        "sala-1",
                        DayOfWeek.TUESDAY,
                        LocalTime.of(10, 0),
                        LocalTime.of(10, 0),
                        20,
                        true,
                        ""));
        assertThrows(
                IllegalArgumentException.class,
                () -> new HorarioOperativo(
                        "H-1",
                        TipoRecursoHorario.EQUIPO,
                        "eq-1",
                        DayOfWeek.WEDNESDAY,
                        LocalTime.of(8, 0),
                        LocalTime.of(12, 0),
                        0,
                        true,
                        ""));
        assertThrows(
                IllegalArgumentException.class,
                () -> new HorarioOperativo(
                        "H-1",
                        null,
                        "eq-1",
                        DayOfWeek.WEDNESDAY,
                        LocalTime.of(8, 0),
                        LocalTime.of(12, 0),
                        15,
                        true,
                        ""));
    }
}
