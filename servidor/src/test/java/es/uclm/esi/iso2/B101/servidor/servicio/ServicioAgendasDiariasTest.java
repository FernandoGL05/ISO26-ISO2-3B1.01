package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias.HuecoAgendaDiaria;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServicioAgendasDiariasTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-09T09:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private RepositorioHorariosMemoria horarios;
    private RepositorioCitasMemoria citas;
    private RepositorioBloqueosAgendaMemoria bloqueos;
    private ServicioHorarios configuracion;
    private ServicioAgendasDiarias servicio;

    @BeforeEach
    void preparar() {
        horarios = new RepositorioHorariosMemoria();
        citas = new RepositorioCitasMemoria();
        bloqueos = new RepositorioBloqueosAgendaMemoria();
        configuracion = new ServicioHorarios(horarios);
        servicio = new ServicioAgendasDiarias(horarios, citas, bloqueos, RELOJ);
    }

    private void horario(String id, String medico, DayOfWeek dia, LocalTime inicio, LocalTime fin, int duracion) {
        configuracion.configurarHorario(id, TipoRecursoHorario.MEDICO, medico, dia, inicio, fin, duracion, true, "");
    }

    @Test
    void generaLosHuecosDeCadaFranjaEnOrdenYSinPasarDelFin() {
        horario("H-2", "medico-1", DayOfWeek.MONDAY, LocalTime.of(16, 0), LocalTime.of(17, 0), 30);
        horario("H-1", "medico-1", DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(9, 10), 30);
        configuracion.configurarHorario("H-SALA", TipoRecursoHorario.SALA, "medico-1", DayOfWeek.MONDAY,
                LocalTime.of(10, 0), LocalTime.of(11, 0), 30, true, "Otro recurso");

        AgendaDiaria agenda = servicio.consultarAgendaDiaria(" medico-1 ", LUNES);

        assertEquals("medico-1", agenda.medicoId());
        List<LocalTime> inicios = agenda.huecos().stream().map(HuecoAgendaDiaria::horaInicio).toList();
        assertEquals(List.of(LocalTime.of(8, 0), LocalTime.of(8, 30), LocalTime.of(16, 0), LocalTime.of(16, 30)),
                inicios);
        assertEquals(LocalTime.of(9, 0), agenda.huecos().get(1).horaFin());
    }

    @Test
    void noGeneraHuecosQuePasenDeMedianoche() {
        horario("H-N", "medico-1", DayOfWeek.MONDAY, LocalTime.of(23, 0), LocalTime.of(23, 59), 30);
        assertEquals(1, servicio.consultarAgendaDiaria("medico-1", LUNES).huecos().size());
    }

    @Test
    void marcaOcupadoConLaCitaYElPacienteYDaPrioridadALaCitaSobreElBloqueo() {
        horario("H-1", "medico-1", DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), 30);
        BloqueoAgenda bloqueo = servicio.bloquearFranja(
                "medico-1", LUNES, LocalTime.of(8, 0), LocalTime.of(9, 0), "Reunión", "admision-1");
        citas.guardar(new Cita("cita-1", "paciente-1", "medico-1", "TAC", LUNES.atTime(8, 30), 30));
        citas.guardar(new Cita("cita-otro-dia", "paciente-2", "medico-1", "TAC", LUNES.plusDays(7).atTime(9, 0), 30));

        List<HuecoAgendaDiaria> huecos = servicio.consultarAgendaDiaria("medico-1", LUNES).huecos();

        assertEquals(EstadoHuecoAgenda.BLOQUEADO, huecos.get(0).estado());
        assertEquals(bloqueo.getId(), huecos.get(0).bloqueoId());
        assertEquals("Reunión", huecos.get(0).motivoBloqueo());
        assertEquals(EstadoHuecoAgenda.OCUPADO, huecos.get(1).estado());
        assertEquals("cita-1", huecos.get(1).citaId());
        assertEquals("paciente-1", huecos.get(1).pacienteId());
        assertEquals(EstadoHuecoAgenda.LIBRE, huecos.get(2).estado());
        assertEquals(EstadoHuecoAgenda.LIBRE, huecos.get(3).estado());
    }

    @Test
    void consultaYAnulaBloqueosPorIdentificador() {
        horario("H-1", "medico-1", DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), 30);
        BloqueoAgenda bloqueo = servicio.bloquearFranja(
                "medico-1", LUNES, LocalTime.of(9, 0), LocalTime.of(10, 0), "Avería", "admision-1");

        assertEquals("admision-1", servicio.consultarBloqueo(" " + bloqueo.getId() + " ").getCreadoPor());
        assertTrue(bloqueo.getId().startsWith("BLQ-"));
        servicio.anularBloqueo(bloqueo.getId());
        assertEquals(4, servicio.consultarAgendaDiaria("medico-1", LUNES).contar(EstadoHuecoAgenda.LIBRE));
        assertThrows(NoSuchElementException.class, () -> servicio.consultarBloqueo("BLQ-X"));
    }

    @Test
    void exigeSusDependencias() {
        assertThrows(NullPointerException.class, () -> new ServicioAgendasDiarias(null, citas, bloqueos, RELOJ));
        assertThrows(NullPointerException.class, () -> new ServicioAgendasDiarias(horarios, null, bloqueos, RELOJ));
        assertThrows(NullPointerException.class, () -> new ServicioAgendasDiarias(horarios, citas, null, RELOJ));
        assertThrows(NullPointerException.class, () -> new ServicioAgendasDiarias(horarios, citas, bloqueos, null));
    }
}
