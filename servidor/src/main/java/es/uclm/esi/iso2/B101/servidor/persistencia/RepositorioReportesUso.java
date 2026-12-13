package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio para almacenar y consultar reportes de uso generados en CU27.
 */
public interface RepositorioReportesUso {

    ReporteUso guardar(ReporteUso reporte);

    Optional<ReporteUso> buscarPorId(String id);

    List<ReporteUso> listarTodos();

    String siguienteId();
}
