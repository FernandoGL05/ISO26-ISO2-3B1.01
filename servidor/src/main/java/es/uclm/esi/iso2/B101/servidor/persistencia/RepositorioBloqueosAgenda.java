package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de los bloqueos de las agendas diarias (CU17).
 */
public interface RepositorioBloqueosAgenda {
    void guardar(BloqueoAgenda bloqueo);

    Optional<BloqueoAgenda> buscarPorId(String id);

    List<BloqueoAgenda> buscarPorMedicoYFecha(String medicoId, LocalDate fecha);
}
