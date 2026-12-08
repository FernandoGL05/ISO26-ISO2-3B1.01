package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import java.time.DayOfWeek;
import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de diseño de caja negra y caja blanca para CU22 (RF22).
 */
class CU22HorariosParametrizadaTest {

    @ParameterizedTest(
            name = "{0}: id={1}, tipo={2}, inicio={5}, fin={6}, dur={7}, activo={8} -> {10}")
    @CsvSource(
            nullValues = "NULL",
            value = {
                "CP-CU22-01, H-1, SALA, sala-1, MONDAY, 08:00, 14:00, 1, true, Limite inf duracion, OK",
                "CP-CU22-02, H-2, EQUIPO, tac-1, TUESDAY, 09:00, 13:00, 2, true, Limite inf+1, OK",
                "CP-CU22-03, H-3, MEDICO, medico-1, WEDNESDAY, 08:30, 14:30, 1439, true, Limite sup-1, OK",
                "CP-CU22-04, H-4, SALA, sala-base, MONDAY, 14:00, 18:00, 1440, true, Contiguo limite sup, OK",
                "CP-CU22-05, H-5, SALA, sala-base, MONDAY, 09:00, 12:00, 30, false, Inactivo no solapa, OK",
                "CP-CU22-06, H-6, MEDICO, medico-2, FRIDAY, 10:00, 12:00, 20, true, NULL, OK",
                "CP-CU22-07, NULL, SALA, sala-1, MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-08, '', SALA, sala-1, MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-09, '   ', SALA, sala-1, MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-10, H-ERR, NULL, sala-1, MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-11, H-ERR, SALA, NULL, MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-12, H-ERR, SALA, '', MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-13, H-ERR, SALA, '   ', MONDAY, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-14, H-ERR, SALA, sala-1, NULL, 08:00, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-15, H-ERR, SALA, sala-1, MONDAY, NULL, 12:00, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-16, H-ERR, SALA, sala-1, MONDAY, 08:00, NULL, 20, true, Obs, ERROR_ARGUMENTO",
                "CP-CU22-17, H-ERR, SALA, sala-1, MONDAY, 09:00, 09:00, 20, true, Inicio igual fin, ERROR_ARGUMENTO",
                "CP-CU22-18, H-ERR, SALA, sala-1, MONDAY, 14:00, 09:00, 20, true, Inicio posterior fin, ERROR_ARGUMENTO",
                "CP-CU22-19, H-ERR, SALA, sala-1, MONDAY, 08:00, 12:00, 0, true, Duracion cero, ERROR_ARGUMENTO",
                "CP-CU22-20, H-ERR, SALA, sala-1, MONDAY, 08:00, 12:00, 1441, true, Duracion sobre limite, ERROR_ARGUMENTO",
                "CP-CU22-21, H-ERR, SALA, sala-1, MONDAY, 08:00, 12:00, -10, true, Duracion negativa, ERROR_ARGUMENTO",
                "CP-CU22-22, H-BASE, EQUIPO, eq-otro, SUNDAY, 10:00, 11:00, 30, true, Id duplicado, ERROR_CONFLICTO",
                "CP-CU22-23, H-SOLAP, SALA, ' SALA-BASE ', MONDAY, 10:00, 12:00, 30, true, Solapamiento activo, ERROR_CONFLICTO"
            })
    void ejecutaCasosDisenadosParaConfigurarHorario(
            String caso,
            String id,
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones,
            String resultadoEsperado) {
        ServicioHorarios servicio = new ServicioHorarios(new RepositorioHorariosMemoria());
        servicio.configurarHorario(
                "H-BASE",
                TipoRecursoHorario.SALA,
                "sala-base",
                DayOfWeek.MONDAY,
                LocalTime.of(8, 0),
                LocalTime.of(14, 0),
                30,
                true,
                "Turno base");

        switch (resultadoEsperado) {
            case "OK" -> {
                HorarioOperativo creado = servicio.configurarHorario(
                        id,
                        tipoRecurso,
                        recursoId,
                        diaSemana,
                        horaInicio,
                        horaFin,
                        duracionHuecoMinutos,
                        activo,
                        observaciones);
                assertEquals(id.trim(), creado.getId(), caso);
                assertEquals(duracionHuecoMinutos, creado.getDuracionHuecoMinutos());
                assertEquals(activo, creado.isActivo());
                assertEquals(observaciones == null ? "" : observaciones.trim(), creado.getObservaciones());
            }
            case "ERROR_ARGUMENTO" -> assertThrows(
                    IllegalArgumentException.class,
                    () -> servicio.configurarHorario(
                            id,
                            tipoRecurso,
                            recursoId,
                            diaSemana,
                            horaInicio,
                            horaFin,
                            duracionHuecoMinutos,
                            activo,
                            observaciones),
                    caso);
            case "ERROR_CONFLICTO" -> assertThrows(
                    IllegalStateException.class,
                    () -> servicio.configurarHorario(
                            id,
                            tipoRecurso,
                            recursoId,
                            diaSemana,
                            horaInicio,
                            horaFin,
                            duracionHuecoMinutos,
                            activo,
                            observaciones),
                    caso);
            default -> throw new IllegalArgumentException("Resultado esperado no soportado: " + resultadoEsperado);
        }
    }
}
