package es.uclm.esi.iso2.B101.cliente.cu27;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Solicitud para generar un nuevo reporte de uso mediante el cliente HTTP (CU27 / RF27).
 */
public record SolicitudReporteUsoCliente(
        String titulo,
        LocalDate fechaDesde,
        LocalDate fechaHasta,
        String tipoRecursoFiltro,
        String operacionFiltro,
        String resultadoFiltro) {

    public SolicitudReporteUsoCliente {
        if (titulo == null || titulo.isBlank()) {
            throw new IllegalArgumentException("titulo no puede ser nulo ni estar vacío");
        }
        Objects.requireNonNull(fechaDesde, "fechaDesde no puede ser nula");
        Objects.requireNonNull(fechaHasta, "fechaHasta no puede ser nula");
    }
}
