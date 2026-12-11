package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementación en memoria de {@link RepositorioHorarios}.
 */
public final class RepositorioHorariosMemoria implements RepositorioHorarios {
    private static final Comparator<HorarioOperativo> ORDEN =
            Comparator.comparing(HorarioOperativo::getTipoRecurso)
                    .thenComparing(h -> h.getRecursoId().toLowerCase(java.util.Locale.ROOT))
                    .thenComparing(HorarioOperativo::getDiaSemana)
                    .thenComparing(HorarioOperativo::getHoraInicio)
                    .thenComparing(HorarioOperativo::getId);

    private final Map<String, HorarioOperativo> almacen = new ConcurrentHashMap<>();

    @Override
    public HorarioOperativo guardar(HorarioOperativo horario) {
        Objects.requireNonNull(horario, "horario no puede ser nulo");
        HorarioOperativo copia = new HorarioOperativo(horario);
        almacen.put(copia.getId(), copia);
        return new HorarioOperativo(copia);
    }

    @Override
    public Optional<HorarioOperativo> buscarPorId(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        HorarioOperativo encontrado = almacen.get(id.trim());
        return encontrado == null ? Optional.empty() : Optional.of(new HorarioOperativo(encontrado));
    }

    @Override
    public List<HorarioOperativo> listarTodos() {
        return almacen.values().stream()
                .map(HorarioOperativo::new)
                .sorted(ORDEN)
                .toList();
    }

    @Override
    public List<HorarioOperativo> buscarPorRecurso(
            TipoRecursoHorario tipoRecurso,
            String recursoId) {
        if (tipoRecurso == null || recursoId == null || recursoId.isBlank()) {
            return List.of();
        }
        String buscado = recursoId.trim();
        return almacen.values().stream()
                .filter(h -> h.getTipoRecurso() == tipoRecurso
                        && h.getRecursoId().equalsIgnoreCase(buscado))
                .map(HorarioOperativo::new)
                .sorted(ORDEN)
                .toList();
    }

    @Override
    public void eliminarPorId(String id) {
        if (id != null && !id.isBlank()) {
            almacen.remove(id.trim());
        }
    }
}
