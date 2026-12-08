package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio para gestionar horarios operativos configurados en CU22.
 */
public interface RepositorioHorarios {
    HorarioOperativo guardar(HorarioOperativo horario);

    Optional<HorarioOperativo> buscarPorId(String id);

    List<HorarioOperativo> listarTodos();

    List<HorarioOperativo> buscarPorRecurso(TipoRecursoHorario tipoRecurso, String recursoId);

    void eliminarPorId(String id);
}
