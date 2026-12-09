package es.uclm.esi.iso2.B101.servidor.servicio;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitas;

public class ServicioGestionCitas {
    private final RepositorioCitas repositorioCitas;
    private final Clock reloj;

    public ServicioGestionCitas(RepositorioCitas repositorioCitas) {
        this(repositorioCitas, Clock.systemUTC());
    }

    public ServicioGestionCitas(
            RepositorioCitas repositorioCitas,
            Clock reloj) {
        this.repositorioCitas = Objects.requireNonNull(
                repositorioCitas, "repositorioCitas no puede ser nulo");
        this.reloj = Objects.requireNonNull(
                reloj, "reloj no puede ser nulo");
    }

    public Cita asignarCita(
            String pacienteId,
            String medicoId,
            String tipoPrueba,
            LocalDateTime fechaHora,
            int duracionMinutos) {
        validarTexto(pacienteId, "pacienteId");
        validarTexto(medicoId, "medicoId");
        validarTexto(tipoPrueba, "tipoPrueba");
        validarFechaFutura(fechaHora);
        validarDuracion(duracionMinutos);
        calcularFin(fechaHora, duracionMinutos);

        Cita cita = new Cita(
                UUID.randomUUID().toString(),
                pacienteId,
                medicoId,
                tipoPrueba,
                fechaHora,
                duracionMinutos);
        repositorioCitas.reservar(cita);
        return cita;
    }

    public Cita reprogramarCita(String citaId, LocalDateTime fechaHora) {
        validarTexto(citaId, "citaId");
        validarFechaFutura(fechaHora);

        synchronized (repositorioCitas) {
            Cita citaActual = buscarCita(citaId);
            if (citaActual.getEstado() != EstadoCita.PROGRAMADA
                    && citaActual.getEstado() != EstadoCita.CONFIRMADA) {
                throw new IllegalStateException(
                        "Solo se pueden reprogramar citas programadas "
                        + "o confirmadas");
            }

            if (citaActual.getDuracionMinutos().isEmpty()) {
                throw new IllegalStateException(
                        "No se puede reprogramar una cita sin duracion");
            }

            int duracionMinutos =
                    citaActual.getDuracionMinutos().getAsInt();
            calcularFin(fechaHora, duracionMinutos);
            validarDisponibilidad(
                    citaId,
                    citaActual.getPacienteId(),
                    citaActual.getMedicoId(),
                    fechaHora,
                    duracionMinutos);

            Cita citaReprogramada = new Cita(
                    citaActual.getId(),
                    citaActual.getPacienteId(),
                    citaActual.getMedicoId(),
                    citaActual.getTipoPrueba(),
                    fechaHora,
                    duracionMinutos);
            if (citaActual.getEstado() == EstadoCita.CONFIRMADA) {
                citaReprogramada.confirmar();
            }

            repositorioCitas.guardar(citaReprogramada);
            return citaReprogramada;
        }
    }

    public Cita cancelarCita(String citaId) {
        validarTexto(citaId, "citaId");

        synchronized (repositorioCitas) {
            Cita cita = buscarCita(citaId);
            cita.cancelar();
            repositorioCitas.guardar(cita);
            return cita;
        }
    }

    private Cita buscarCita(String citaId) {
        return repositorioCitas.buscarPorId(citaId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe la cita solicitada"));
    }

    private void validarDisponibilidad(
            String citaExcluidaId,
            String pacienteId,
            String medicoId,
            LocalDateTime inicio,
            int duracionMinutos) {
        LocalDateTime fin = calcularFin(inicio, duracionMinutos);
        Map<String, Cita> citasRelacionadas = new LinkedHashMap<>();

        for (Cita cita : repositorioCitas.buscarPorPacienteId(pacienteId)) {
            citasRelacionadas.put(cita.getId(), cita);
        }
        for (Cita cita : repositorioCitas.buscarPorMedicoId(medicoId)) {
            citasRelacionadas.put(cita.getId(), cita);
        }

        for (Cita existente : citasRelacionadas.values()) {
            if (existente.getId().equals(citaExcluidaId)
                    || existente.getEstado() == EstadoCita.CANCELADA) {
                continue;
            }

            boolean mismoPaciente =
                    pacienteId.equals(existente.getPacienteId());
            boolean mismoMedico = medicoId.equals(existente.getMedicoId());
            if (!mismoPaciente && !mismoMedico) {
                continue;
            }
            if (!existente.getFechaHora().isBefore(fin)) {
                continue;
            }
            if (existente.getDuracionMinutos().isEmpty()) {
                throw new IllegalStateException(
                        "Hay una cita relacionada sin duracion");
            }

            LocalDateTime finExistente = calcularFinExistente(existente);
            if (inicio.isBefore(finExistente)) {
                throw new IllegalStateException(
                        "El medico o el paciente ya tiene una cita "
                        + "en ese intervalo");
            }
        }
    }

    private LocalDateTime calcularFinExistente(Cita cita) {
        try {
            return cita.getFechaHora().plusMinutes(
                    cita.getDuracionMinutos().getAsInt());
        } catch (DateTimeException error) {
            throw new IllegalStateException(
                    "No se puede comprobar el intervalo de una cita existente",
                    error);
        }
    }

    private LocalDateTime calcularFin(
            LocalDateTime fechaHora,
            int duracionMinutos) {
        try {
            return fechaHora.plusMinutes(duracionMinutos);
        } catch (DateTimeException error) {
            throw new IllegalArgumentException(
                    "La fecha y duracion exceden el rango permitido", error);
        }
    }

    private void validarFechaFutura(LocalDateTime fechaHora) {
        if (fechaHora == null) {
            throw new IllegalArgumentException(
                    "fechaHora no puede ser nula");
        }
        if (!fechaHora.isAfter(LocalDateTime.now(reloj))) {
            throw new IllegalArgumentException(
                    "fechaHora debe ser posterior al momento actual");
        }
    }

    private void validarDuracion(int duracionMinutos) {
        if (duracionMinutos < 1 || duracionMinutos > 1440) {
            throw new IllegalArgumentException(
                    "duracionMinutos debe estar entre 1 y 1440");
        }
    }

    private void validarTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                    nombre + " no puede ser nulo ni estar vacio");
        }
    }
}
