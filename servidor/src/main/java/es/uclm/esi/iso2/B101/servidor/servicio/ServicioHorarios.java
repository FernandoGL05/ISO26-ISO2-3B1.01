package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorarios;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * Servicio de aplicación para configurar y consultar horarios operativos
 * de salas, equipos y médicos (RF22 / CU22).
 */
public final class ServicioHorarios {
    private final RepositorioHorarios repositorioHorarios;

    public ServicioHorarios(RepositorioHorarios repositorioHorarios) {
        this.repositorioHorarios = Objects.requireNonNull(
                repositorioHorarios,
                "repositorioHorarios no puede ser nulo");
    }

    public synchronized HorarioOperativo configurarHorario(
            String id,
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        HorarioOperativo nuevo = new HorarioOperativo(
                id,
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);

        if (repositorioHorarios.buscarPorId(nuevo.getId()).isPresent()) {
            throw new IllegalStateException("Ya existe un horario con id " + nuevo.getId());
        }
        validarSinSolapamientos(nuevo, null);
        return repositorioHorarios.guardar(nuevo);
    }

    public synchronized HorarioOperativo actualizarHorario(
            String id,
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        String idValidado = validarId(id);
        HorarioOperativo existente = repositorioHorarios.buscarPorId(idValidado)
                .orElseThrow(() -> new NoSuchElementException("No existe el horario " + idValidado));

        HorarioOperativo candidato = new HorarioOperativo(existente);
        candidato.actualizar(
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);
        validarSinSolapamientos(candidato, idValidado);
        return repositorioHorarios.guardar(candidato);
    }

    public synchronized HorarioOperativo cambiarEstado(String id, boolean activo) {
        String idValidado = validarId(id);
        HorarioOperativo existente = repositorioHorarios.buscarPorId(idValidado)
                .orElseThrow(() -> new NoSuchElementException("No existe el horario " + idValidado));
        HorarioOperativo candidato = new HorarioOperativo(existente);
        candidato.setActivo(activo);
        validarSinSolapamientos(candidato, idValidado);
        return repositorioHorarios.guardar(candidato);
    }

    public synchronized void eliminarHorario(String id) {
        String idValidado = validarId(id);
        if (repositorioHorarios.buscarPorId(idValidado).isEmpty()) {
            throw new NoSuchElementException("No existe el horario " + idValidado);
        }
        repositorioHorarios.eliminarPorId(idValidado);
    }

    public synchronized Optional<HorarioOperativo> consultarPorId(String id) {
        return repositorioHorarios.buscarPorId(validarId(id));
    }

    public synchronized List<HorarioOperativo> listarHorarios(
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            Boolean soloActivos) {
        String recursoFiltrado = recursoId == null || recursoId.isBlank() ? null : recursoId.trim();
        return repositorioHorarios.listarTodos().stream()
                .filter(h -> tipoRecurso == null || h.getTipoRecurso() == tipoRecurso)
                .filter(h -> recursoFiltrado == null
                        || h.getRecursoId().equalsIgnoreCase(recursoFiltrado))
                .filter(h -> soloActivos == null || h.isActivo() == soloActivos)
                .toList();
    }

    private void validarSinSolapamientos(HorarioOperativo candidato, String idExcluido) {
        if (!candidato.isActivo()) {
            return;
        }
        List<HorarioOperativo> delRecurso = repositorioHorarios.buscarPorRecurso(
                candidato.getTipoRecurso(),
                candidato.getRecursoId());
        for (HorarioOperativo otro : delRecurso) {
            if (idExcluido != null && otro.getId().equals(idExcluido)) {
                continue;
            }
            if (candidato.seSolapaCon(otro)) {
                throw new IllegalStateException(
                        "El horario se solapa con la franja activa " + otro.getId());
            }
        }
    }

    private static String validarId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id no puede ser nulo ni estar vacío");
        }
        return id.trim();
    }
}
