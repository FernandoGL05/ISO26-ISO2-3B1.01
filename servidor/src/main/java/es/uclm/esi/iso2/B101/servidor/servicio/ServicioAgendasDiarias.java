package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoHuecoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgenda;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorarios;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Gestión de las agendas diarias de los médicos (RF17 / CU17).
 *
 * <p>La agenda de un día se genera a partir de los horarios operativos activos del
 * médico configurados en CU22. Cada hueco se marca como OCUPADO si tiene una cita no
 * cancelada, BLOQUEADO si Admisión ha bloqueado la franja, o LIBRE en otro caso.
 */
public final class ServicioAgendasDiarias {
    private final RepositorioHorarios repositorioHorarios;
    private final RepositorioCitas repositorioCitas;
    private final RepositorioBloqueosAgenda repositorioBloqueos;
    private final Clock reloj;

    public ServicioAgendasDiarias(
            RepositorioHorarios repositorioHorarios,
            RepositorioCitas repositorioCitas,
            RepositorioBloqueosAgenda repositorioBloqueos,
            Clock reloj) {
        this.repositorioHorarios = Objects.requireNonNull(
                repositorioHorarios, "repositorioHorarios no puede ser nulo");
        this.repositorioCitas = Objects.requireNonNull(
                repositorioCitas, "repositorioCitas no puede ser nulo");
        this.repositorioBloqueos = Objects.requireNonNull(
                repositorioBloqueos, "repositorioBloqueos no puede ser nulo");
        this.reloj = Objects.requireNonNull(reloj, "reloj no puede ser nulo");
    }

    /** Devuelve la agenda del médico para la fecha indicada. Sin horario ese día, la agenda no tiene huecos. */
    public AgendaDiaria consultarAgendaDiaria(String medicoId, LocalDate fecha) {
        String medico = validarTexto(medicoId, "medicoId");
        validarFecha(fecha);

        List<Cita> citasDelDia = citasActivasDelDia(medico, fecha);
        List<BloqueoAgenda> bloqueosActivos = bloqueosActivos(medico, fecha);
        List<HuecoAgendaDiaria> huecos = new ArrayList<>();
        for (HorarioOperativo horario : horariosDelDia(medico, fecha)) {
            int duracion = horario.getDuracionHuecoMinutos();
            LocalTime inicio = horario.getHoraInicio();
            while (!inicio.plusMinutes(duracion).isAfter(horario.getHoraFin())
                    && inicio.plusMinutes(duracion).isAfter(inicio)) {
                LocalTime fin = inicio.plusMinutes(duracion);
                huecos.add(construirHueco(fecha, inicio, fin, duracion, citasDelDia, bloqueosActivos));
                inicio = fin;
            }
        }
        return new AgendaDiaria(medico, fecha, List.copyOf(huecos));
    }

    /**
     * Bloquea una franja de la agenda del médico. La franja debe estar dentro de un horario
     * activo del día, en una fecha no pasada y sin solaparse con otro bloqueo ni con citas.
     */
    public synchronized BloqueoAgenda bloquearFranja(
            String medicoId,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String motivo,
            String usuarioId) {
        BloqueoAgenda bloqueo = new BloqueoAgenda(
                "BLQ-" + UUID.randomUUID(), medicoId, fecha, horaInicio, horaFin, motivo, usuarioId);

        if (fecha.isBefore(LocalDate.now(reloj))) {
            throw new IllegalArgumentException("No se pueden bloquear franjas de fechas pasadas");
        }
        HorarioOperativo horario = horariosDelDia(bloqueo.getMedicoId(), fecha).stream()
                .filter(h -> !horaInicio.isBefore(h.getHoraInicio()) && !horaFin.isAfter(h.getHoraFin()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "La franja está fuera del horario del médico para ese día"));
        boolean solapaBloqueo = bloqueosActivos(bloqueo.getMedicoId(), fecha).stream()
                .anyMatch(b -> b.seSolapaCon(horaInicio, horaFin));
        if (solapaBloqueo) {
            throw new IllegalStateException("La franja se solapa con otro bloqueo activo");
        }
        boolean solapaCita = citasActivasDelDia(bloqueo.getMedicoId(), fecha).stream()
                .anyMatch(c -> seSolapa(
                        c, fecha.atTime(horaInicio), fecha.atTime(horaFin), horario.getDuracionHuecoMinutos()));
        if (solapaCita) {
            throw new IllegalStateException(
                    "La franja tiene citas asignadas: deben reprogramarse antes de bloquearla");
        }
        repositorioBloqueos.guardar(bloqueo);
        return bloqueo;
    }

    /** Anula un bloqueo activo y libera su franja. */
    public synchronized BloqueoAgenda anularBloqueo(String bloqueoId) {
        BloqueoAgenda bloqueo = consultarBloqueo(bloqueoId);
        bloqueo.anular();
        repositorioBloqueos.guardar(bloqueo);
        return bloqueo;
    }

    public BloqueoAgenda consultarBloqueo(String bloqueoId) {
        String id = validarTexto(bloqueoId, "bloqueoId");
        return repositorioBloqueos.buscarPorId(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el bloqueo " + id));
    }

    private HuecoAgendaDiaria construirHueco(
            LocalDate fecha,
            LocalTime inicio,
            LocalTime fin,
            int duracionHueco,
            List<Cita> citas,
            List<BloqueoAgenda> bloqueos) {
        Optional<Cita> cita = citas.stream()
                .filter(c -> seSolapa(c, fecha.atTime(inicio), fecha.atTime(fin), duracionHueco))
                .min(Comparator.comparing(Cita::getFechaHora));
        if (cita.isPresent()) {
            return new HuecoAgendaDiaria(
                    inicio, fin, EstadoHuecoAgenda.OCUPADO,
                    cita.get().getId(), cita.get().getPacienteId(), "", "");
        }
        Optional<BloqueoAgenda> bloqueo = bloqueos.stream()
                .filter(b -> b.seSolapaCon(inicio, fin))
                .findFirst();
        if (bloqueo.isPresent()) {
            return new HuecoAgendaDiaria(
                    inicio, fin, EstadoHuecoAgenda.BLOQUEADO,
                    "", "", bloqueo.get().getId(), bloqueo.get().getMotivo());
        }
        return new HuecoAgendaDiaria(inicio, fin, EstadoHuecoAgenda.LIBRE, "", "", "", "");
    }

    private static boolean seSolapa(
            Cita cita, LocalDateTime inicio, LocalDateTime fin, int duracionPorDefecto) {
        LocalDateTime inicioCita = cita.getFechaHora();
        LocalDateTime finCita = inicioCita.plusMinutes(
                cita.getDuracionMinutos().orElse(duracionPorDefecto));
        return inicioCita.isBefore(fin) && inicio.isBefore(finCita);
    }

    private List<HorarioOperativo> horariosDelDia(String medicoId, LocalDate fecha) {
        return repositorioHorarios.buscarPorRecurso(TipoRecursoHorario.MEDICO, medicoId).stream()
                .filter(HorarioOperativo::isActivo)
                .filter(h -> h.getDiaSemana() == fecha.getDayOfWeek())
                .sorted(Comparator.comparing(HorarioOperativo::getHoraInicio))
                .toList();
    }

    private List<Cita> citasActivasDelDia(String medicoId, LocalDate fecha) {
        return repositorioCitas.buscarPorMedicoId(medicoId).stream()
                .filter(c -> c.getEstado() != EstadoCita.CANCELADA)
                .filter(c -> c.getFechaHora().toLocalDate().equals(fecha))
                .toList();
    }

    private List<BloqueoAgenda> bloqueosActivos(String medicoId, LocalDate fecha) {
        return repositorioBloqueos.buscarPorMedicoYFecha(medicoId, fecha).stream()
                .filter(BloqueoAgenda::isActivo)
                .toList();
    }

    private static String validarTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " no puede ser nulo ni estar vacío");
        }
        return valor.trim();
    }

    private static void validarFecha(LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("fecha no puede ser nula");
        }
    }

    /** Agenda de un médico para un día. */
    public record AgendaDiaria(String medicoId, LocalDate fecha, List<HuecoAgendaDiaria> huecos) {
        public long contar(EstadoHuecoAgenda estado) {
            return huecos.stream().filter(h -> h.estado() == estado).count();
        }
    }

    /** Hueco de la agenda diaria con su estado y, si procede, la cita o el bloqueo que lo ocupa. */
    public record HuecoAgendaDiaria(
            LocalTime horaInicio,
            LocalTime horaFin,
            EstadoHuecoAgenda estado,
            String citaId,
            String pacienteId,
            String bloqueoId,
            String motivoBloqueo) {
    }
}
