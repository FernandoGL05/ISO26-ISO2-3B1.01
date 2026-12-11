package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;

/**
 * Casos de prueba CP-CU11-xx del diseño de pruebas de CU11
 * (docs/pruebas/CU11-diseno-pruebas.md), tablas 1 y 2 (capa de servicio).
 * Cada fila de @CsvSource es un caso de la tabla y su identificador aparece
 * en el nombre. Los casos HTTP, de cliente y de integración (tablas 3 a 6)
 * siguen cubiertos por sus clases propias.
 */
class CU11DisponibilidadAgendasParametrizadaTest {

    /** Martes 01/12/2026, día de referencia del diseño. */
    private static final String DIA = "2026-12-01T";

    private RepositorioCitasMemoria repositorioCitas;
    private ServicioAgendas servicio;

    @BeforeEach
    void preparar() {
        repositorioCitas = new RepositorioCitasMemoria();
        servicio = new ServicioAgendas(repositorioCitas);
    }

    private static LocalDateTime hora(String hhmm) {
        return hhmm == null ? null : LocalDateTime.parse(DIA + hhmm);
    }

    /** Convierte "09:00-09:30;10:00-10:30" en la lista de huecos esperada; "VACIA" es lista vacía. */
    private static List<ServicioAgendas.HuecoDisponible> huecos(String tipo, String esperado) {
        List<ServicioAgendas.HuecoDisponible> lista = new ArrayList<>();
        if (!"VACIA".equals(esperado)) {
            for (String tramo : esperado.split(";")) {
                String[] limites = tramo.split("-");
                lista.add(new ServicioAgendas.HuecoDisponible(tipo, hora(limites[0]), hora(limites[1])));
            }
        }
        return lista;
    }

    /**
     * Carga citas según una especificación "propia@09:30|ajena@10:00|cancelada@10:30".
     * propia = activa de medico-1; ajena = activa de medico-2; cancelada = de medico-1 cancelada.
     */
    private void cargarCitas(String especificacion) {
        if ("NINGUNA".equals(especificacion)) {
            return;
        }
        int n = 0;
        for (String item : especificacion.split("\\|")) {
            String[] partes = item.split("@");
            n++;
            String medico = partes[0].equals("ajena") ? "medico-2" : "medico-1";
            String tipo = partes[0].equals("cancelada") ? "TAC" : "RM";
            Cita cita = new Cita("cita-" + n, "paciente-" + n, medico, tipo, hora(partes[1]));
            if (partes[0].equals("cancelada")) {
                cita.confirmar();
                cita.cancelar();
            }
            repositorioCitas.guardar(cita);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 1 (a). Cálculo de huecos (CP-CU11-01, 02, 12, 13, 15, 16)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1}-{2}, {3} min, citas={4} -> {5}")
    @CsvSource({
        "CP-CU11-01, 09:00, 11:00, 30,   propia@09:30|ajena@10:00|cancelada@10:30, 09:00-09:30;10:00-10:30;10:30-11:00",
        "CP-CU11-02, 09:00, 11:00, 30,   NINGUNA,                                  09:00-09:30;09:30-10:00;10:00-10:30;10:30-11:00",
        "CP-CU11-12, 09:00, 09:03, 1,    NINGUNA,                                  09:00-09:01;09:01-09:02;09:02-09:03",
        "CP-CU11-13, 09:00, 11:00, 1440, NINGUNA,                                  VACIA",
        "CP-CU11-15, 09:00, 10:00, 45,   NINGUNA,                                  09:00-09:45",
        "CP-CU11-16, 09:00, 10:00, 30,   propia@09:15,                             VACIA"
    })
    void calculaHuecos(String caso, String desde, String hasta, int duracion,
            String citas, String esperado) {
        cargarCitas(citas);

        List<ServicioAgendas.HuecoDisponible> resultado =
                servicio.consultarDisponibilidad("medico-1", "RM", hora(desde), hora(hasta), duracion);

        assertEquals(huecos("RM", esperado), resultado, caso);
    }

    // ---------------------------------------------------------------
    // Tabla 1 (b). Entradas inválidas (CP-CU11-03 a 11 y 14)
    // Cada parámetro inválido se prueba con el resto válido (each use).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, tipo={2}, {3}-{4}, {5} min -> excepción")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU11-03, '',        RM,   09:00, 11:00, 30",
        "CP-CU11-04, NULL,      RM,   09:00, 11:00, 30",
        "CP-CU11-05, medico-1,  '  ', 09:00, 11:00, 30",
        "CP-CU11-06, medico-1,  NULL, 09:00, 11:00, 30",
        "CP-CU11-07, medico-1,  RM,   09:00, 09:00, 30",
        "CP-CU11-09, medico-1,  RM,   11:00, 09:00, 30",
        "CP-CU11-10, medico-1,  RM,   NULL,  11:00, 30",
        "CP-CU11-11, medico-1,  RM,   09:00, 11:00, 0",
        "CP-CU11-14, medico-1,  RM,   09:00, 11:00, 1441"
    })
    void rechazaEntradasInvalidas(String caso, String medicoId, String tipoPrueba,
            String desde, String hasta, int duracion) {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultarDisponibilidad(
                        medicoId, tipoPrueba, hora(desde), hora(hasta), duracion), caso);
    }

    /** CP-CU11-08: el intervalo abarca dos días distintos. */
    @ParameterizedTest(name = "{0}: hasta al día siguiente -> excepción")
    @CsvSource("CP-CU11-08")
    void rechazaIntervaloDeVariosDias(String caso) {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultarDisponibilidad(
                        "medico-1", "RM", hora("09:00"), hora("11:00").plusDays(1), 30), caso);
    }

    // ---------------------------------------------------------------
    // Tabla 2. Disponibilidad con horarios operativos de CU22 (CP-CU11-17 y 18)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: horarios configurados={1} -> {2}")
    @CsvSource({
        "CP-CU11-17, false, ESTADO_ILEGAL",
        "CP-CU11-18, true,  10:00-10:30"
    })
    void respetaHorariosOperativos(String caso, boolean conHorarios, String esperado) {
        if (!conHorarios) {
            assertThrows(IllegalStateException.class,
                    () -> servicio.consultarDisponibilidadConHorarios(
                            "medico-1", "RM", hora("09:00"), hora("11:00")), caso);
            return;
        }

        RepositorioHorariosMemoria repositorioHorarios = new RepositorioHorariosMemoria();
        repositorioHorarios.guardar(new HorarioOperativo("H-MED-MAR", TipoRecursoHorario.MEDICO,
                "medico-1", DayOfWeek.TUESDAY, LocalTime.of(9, 30), LocalTime.of(10, 30),
                30, true, "Consulta martes"));
        repositorioHorarios.guardar(new HorarioOperativo("H-MED-INACTIVO", TipoRecursoHorario.MEDICO,
                "medico-1", DayOfWeek.TUESDAY, LocalTime.of(10, 30), LocalTime.of(11, 0),
                30, false, "Inactivo"));
        cargarCitas("propia@09:30");
        ServicioAgendas servicioConHorarios = new ServicioAgendas(repositorioCitas, repositorioHorarios);

        assertEquals(huecos("RM", esperado),
                servicioConHorarios.consultarDisponibilidadConHorarios(
                        "medico-1", "RM", hora("09:00"), hora("11:00")), caso);
    }
}
