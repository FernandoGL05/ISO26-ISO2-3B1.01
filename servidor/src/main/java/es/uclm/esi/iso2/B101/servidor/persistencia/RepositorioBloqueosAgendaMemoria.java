package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementación en memoria de {@link RepositorioBloqueosAgenda}.
 */
public final class RepositorioBloqueosAgendaMemoria implements RepositorioBloqueosAgenda {
    private final Map<String, BloqueoAgenda> bloqueos = new ConcurrentHashMap<>();

    @Override
    public void guardar(BloqueoAgenda bloqueo) {
        Objects.requireNonNull(bloqueo, "bloqueo no puede ser nulo");
        bloqueos.put(bloqueo.getId(), bloqueo);
    }

    @Override
    public Optional<BloqueoAgenda> buscarPorId(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(bloqueos.get(id));
    }

    @Override
    public List<BloqueoAgenda> buscarPorMedicoYFecha(String medicoId, LocalDate fecha) {
        return bloqueos.values().stream()
                .filter(b -> b.getMedicoId().equals(medicoId) && b.getFecha().equals(fecha))
                .sorted(Comparator.comparing(BloqueoAgenda::getHoraInicio))
                .toList();
    }
}
