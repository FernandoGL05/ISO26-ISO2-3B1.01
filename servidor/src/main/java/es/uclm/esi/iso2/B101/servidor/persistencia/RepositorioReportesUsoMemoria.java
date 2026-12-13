package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Implementación en memoria segura para concurrencia del repositorio de reportes de uso (CU27).
 */
public final class RepositorioReportesUsoMemoria implements RepositorioReportesUso {

    private final Map<String, ReporteUso> almacen = new LinkedHashMap<>();
    private final AtomicInteger secuencia = new AtomicInteger(0);

    @Override
    public synchronized ReporteUso guardar(ReporteUso reporte) {
        Objects.requireNonNull(reporte, "reporte no puede ser nulo");
        almacen.put(reporte.getId(), reporte);
        return reporte;
    }

    @Override
    public synchronized Optional<ReporteUso> buscarPorId(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(almacen.get(id.trim()));
    }

    @Override
    public synchronized List<ReporteUso> listarTodos() {
        return List.copyOf(new ArrayList<>(almacen.values()));
    }

    @Override
    public String siguienteId() {
        return String.format("REP-%04d", secuencia.incrementAndGet());
    }
}
