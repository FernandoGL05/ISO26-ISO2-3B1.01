package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorarios;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ServicioAgendas {
    private final RepositorioCitas repositorioCitas;
    private final RepositorioHorarios repositorioHorarios;

    public ServicioAgendas(RepositorioCitas repositorioCitas) {
        this(repositorioCitas, null);
    }

    public ServicioAgendas(
            RepositorioCitas repositorioCitas,
            RepositorioHorarios repositorioHorarios) {
        this.repositorioCitas = Objects.requireNonNull(repositorioCitas, "repositorioCitas no puede ser nulo");
        this.repositorioHorarios = repositorioHorarios;
    }

    public List<HuecoDisponible> consultarDisponibilidad(
            String medicoId,
            String tipoPrueba,
            LocalDateTime desde,
            LocalDateTime hasta,
            int duracionMinutos) {
        validarIdentificador(medicoId, "medicoId");
        validarIdentificador(tipoPrueba, "tipoPrueba");
        if (desde == null || hasta == null || !desde.isBefore(hasta) || !desde.toLocalDate().equals(hasta.toLocalDate())) {
            throw new IllegalArgumentException("El intervalo debe ser válido y pertenecer a un único día");
        }
        if (duracionMinutos <= 0 || duracionMinutos > 24 * 60) {
            throw new IllegalArgumentException("duracionMinutos debe estar entre 1 y 1440");
        }

        List<Cita> citasActivas = repositorioCitas.buscarPorMedicoId(medicoId).stream()
                .filter(cita -> cita.getEstado() != EstadoCita.CANCELADA)
                .toList();
        return calcularHuecos(tipoPrueba, desde, hasta, duracionMinutos, citasActivas);
    }

    /**
     * Consulta la disponibilidad de un médico restringiendo los huecos generados a las
     * franjas horarias activas configuradas en CU22 para ese día de la semana.
     */
    public List<HuecoDisponible> consultarDisponibilidadConHorarios(
            String medicoId,
            String tipoPrueba,
            LocalDateTime desde,
            LocalDateTime hasta) {
        validarIdentificador(medicoId, "medicoId");
        validarIdentificador(tipoPrueba, "tipoPrueba");
        if (desde == null || hasta == null || !desde.isBefore(hasta) || !desde.toLocalDate().equals(hasta.toLocalDate())) {
            throw new IllegalArgumentException("El intervalo debe ser válido y pertenecer a un único día");
        }
        if (repositorioHorarios == null) {
            throw new IllegalStateException("El repositorio de horarios no está configurado");
        }

        LocalDate fecha = desde.toLocalDate();
        List<HorarioOperativo> horariosDia = repositorioHorarios
                .buscarPorRecurso(TipoRecursoHorario.MEDICO, medicoId).stream()
                .filter(HorarioOperativo::isActivo)
                .filter(h -> h.getDiaSemana() == fecha.getDayOfWeek())
                .sorted(Comparator.comparing(HorarioOperativo::getHoraInicio))
                .toList();

        List<Cita> citasActivas = repositorioCitas.buscarPorMedicoId(medicoId).stream()
                .filter(cita -> cita.getEstado() != EstadoCita.CANCELADA)
                .toList();

        List<HuecoDisponible> disponibles = new java.util.ArrayList<>();
        for (HorarioOperativo horario : horariosDia) {
            LocalDateTime inicioFranja = fecha.atTime(horario.getHoraInicio());
            LocalDateTime finFranja = fecha.atTime(horario.getHoraFin());
            LocalDateTime inicioEfectivo = desde.isAfter(inicioFranja) ? desde : inicioFranja;
            LocalDateTime finEfectivo = hasta.isBefore(finFranja) ? hasta : finFranja;
            if (inicioEfectivo.isBefore(finEfectivo)) {
                disponibles.addAll(calcularHuecos(
                        tipoPrueba,
                        inicioEfectivo,
                        finEfectivo,
                        horario.getDuracionHuecoMinutos(),
                        citasActivas));
            }
        }
        return List.copyOf(disponibles);
    }

    private List<HuecoDisponible> calcularHuecos(
            String tipoPrueba,
            LocalDateTime desde,
            LocalDateTime hasta,
            int duracionMinutos,
            List<Cita> citas) {
        List<HuecoDisponible> disponibles = new java.util.ArrayList<>();
        LocalDateTime finHueco = desde.plusMinutes(duracionMinutos);
        while (!finHueco.isAfter(hasta)) {
            LocalDateTime inicioHueco = finHueco.minusMinutes(duracionMinutos);
            LocalDateTime finCandidato = finHueco;
            boolean ocupado = citas.stream().anyMatch(cita -> {
                LocalDateTime finCita = cita.getFechaHora().plusMinutes(duracionMinutos);
                return inicioHueco.isBefore(finCita) && cita.getFechaHora().isBefore(finCandidato);
            });
            if (!ocupado) {
                disponibles.add(new HuecoDisponible(tipoPrueba, inicioHueco, finHueco));
            }
            finHueco = finHueco.plusMinutes(duracionMinutos);
        }
        return List.copyOf(disponibles);
    }

    private void validarIdentificador(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " no puede ser nulo ni estar vacío");
        }
    }

    public record HuecoDisponible(String tipoPrueba, LocalDateTime desde, LocalDateTime hasta) {
    }
}
