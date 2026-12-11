package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ServicioHorariosTest {
    @Test
    void gestionaCicloCompletoYFiltraHorarios() {
        ServicioHorarios servicio = new ServicioHorarios(new RepositorioHorariosMemoria());

        HorarioOperativo h1 = servicio.configurarHorario(
                "H-SAL-1",
                TipoRecursoHorario.SALA,
                "sala-rx-1",
                DayOfWeek.MONDAY,
                LocalTime.of(8, 0),
                LocalTime.of(14, 0),
                20,
                true,
                "Turno estándar");
        assertEquals("H-SAL-1", h1.getId());

        HorarioOperativo h2 = servicio.configurarHorario(
                "H-SAL-2",
                TipoRecursoHorario.SALA,
                "sala-rx-1",
                DayOfWeek.MONDAY,
                LocalTime.of(14, 0),
                LocalTime.of(18, 0),
                20,
                false,
                "Tarde pendiente");
        assertFalse(h2.isActivo());

        HorarioOperativo activado = servicio.cambiarEstado("H-SAL-2", true);
        assertTrue(activado.isActivo());

        HorarioOperativo actualizado = servicio.actualizarHorario(
                "H-SAL-2",
                TipoRecursoHorario.SALA,
                "sala-rx-1",
                DayOfWeek.MONDAY,
                LocalTime.of(15, 0),
                LocalTime.of(19, 0),
                30,
                true,
                "Tarde ampliada");
        assertEquals(LocalTime.of(15, 0), actualizado.getHoraInicio());
        assertEquals(30, actualizado.getDuracionHuecoMinutos());

        List<HorarioOperativo> activos = servicio.listarHorarios(
                TipoRecursoHorario.SALA, "SALA-RX-1", true);
        assertEquals(2, activos.size());
        assertTrue(servicio.consultarPorId("H-SAL-1").isPresent());

        servicio.eliminarHorario("H-SAL-2");
        assertTrue(servicio.consultarPorId("H-SAL-2").isEmpty());
    }

    @Test
    void rechazaSolapamientosDuplicadosEInexistentes() {
        ServicioHorarios servicio = new ServicioHorarios(new RepositorioHorariosMemoria());

        servicio.configurarHorario(
                "H-1",
                TipoRecursoHorario.EQUIPO,
                "tac-1",
                DayOfWeek.THURSDAY,
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                30,
                true,
                "");

        assertThrows(
                IllegalStateException.class,
                () -> servicio.configurarHorario(
                        "H-1",
                        TipoRecursoHorario.EQUIPO,
                        "tac-2",
                        DayOfWeek.FRIDAY,
                        LocalTime.of(9, 0),
                        LocalTime.of(12, 0),
                        30,
                        true,
                        ""));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.configurarHorario(
                        "H-2",
                        TipoRecursoHorario.EQUIPO,
                        "tac-1",
                        DayOfWeek.THURSDAY,
                        LocalTime.of(11, 0),
                        LocalTime.of(13, 0),
                        30,
                        true,
                        ""));

        servicio.configurarHorario(
                "H-INACTIVO",
                TipoRecursoHorario.EQUIPO,
                "tac-1",
                DayOfWeek.THURSDAY,
                LocalTime.of(11, 0),
                LocalTime.of(13, 0),
                30,
                false,
                "");
        assertThrows(
                IllegalStateException.class,
                () -> servicio.cambiarEstado("H-INACTIVO", true));

        assertThrows(
                NoSuchElementException.class,
                () -> servicio.eliminarHorario("NO-EXISTE"));
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.consultarPorId(" "));
    }

    @Test
    void evitaSolapamientosBajoPeticionesSimultaneas() throws Exception {
        ServicioHorarios servicio = new ServicioHorarios(new RepositorioHorariosMemoria());
        int hilos = 8;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch listo = new CountDownLatch(hilos);
        CountDownLatch arranque = new CountDownLatch(1);
        AtomicInteger creados = new AtomicInteger();
        AtomicInteger conflictos = new AtomicInteger();

        try {
            List<Future<?>> tareas = new java.util.ArrayList<>();
            for (int i = 0; i < hilos; i++) {
                final int idx = i;
                tareas.add(pool.submit(() -> {
                    listo.countDown();
                    arranque.await();
                    try {
                        servicio.configurarHorario(
                                "H-CONC-" + idx,
                                TipoRecursoHorario.MEDICO,
                                "medico-1",
                                DayOfWeek.WEDNESDAY,
                                LocalTime.of(9, 0),
                                LocalTime.of(11, 0),
                                20,
                                true,
                                "Concurrencia");
                        creados.incrementAndGet();
                    } catch (IllegalStateException ex) {
                        conflictos.incrementAndGet();
                    }
                    return null;
                }));
            }
            listo.await();
            arranque.countDown();
            for (Future<?> tarea : tareas) {
                tarea.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, creados.get());
        assertEquals(hilos - 1, conflictos.get());
        assertEquals(1, servicio.listarHorarios(TipoRecursoHorario.MEDICO, "medico-1", true).size());
    }
}
