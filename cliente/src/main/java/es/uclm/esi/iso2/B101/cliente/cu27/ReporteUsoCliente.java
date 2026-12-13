package es.uclm.esi.iso2.B101.cliente.cu27;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Modelo cliente con los datos de un reporte de uso generado en el servidor (CU27 / RF27).
 */
public record ReporteUsoCliente(
        String id,
        String titulo,
        String fechaDesde,
        String fechaHasta,
        String tipoRecursoFiltro,
        String operacionFiltro,
        String resultadoFiltro,
        String generadoEn,
        String generadoPor,
        int totalEventos,
        int eventosExitosos,
        int eventosDenegados,
        int usuariosUnicos,
        Map<String, Integer> eventosPorOperacion,
        Map<String, Integer> eventosPorTipoRecurso) {

    public ReporteUsoCliente {
        Objects.requireNonNull(id, "id no puede ser nulo");
        Objects.requireNonNull(titulo, "titulo no puede ser nulo");
        Objects.requireNonNull(fechaDesde, "fechaDesde no puede ser nula");
        Objects.requireNonNull(fechaHasta, "fechaHasta no puede ser nula");
        Objects.requireNonNull(resultadoFiltro, "resultadoFiltro no puede ser nulo");
        Objects.requireNonNull(generadoEn, "generadoEn no puede ser nulo");
        Objects.requireNonNull(generadoPor, "generadoPor no puede ser nulo");
        eventosPorOperacion = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(eventosPorOperacion, "eventosPorOperacion no puede ser nulo")));
        eventosPorTipoRecurso = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(eventosPorTipoRecurso, "eventosPorTipoRecurso no puede ser nulo")));
    }
}
