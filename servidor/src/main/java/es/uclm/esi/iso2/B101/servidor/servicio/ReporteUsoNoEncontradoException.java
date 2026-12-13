package es.uclm.esi.iso2.B101.servidor.servicio;

import java.util.NoSuchElementException;

/**
 * Excepción lanzada cuando no existe el reporte de uso solicitado (CU27 / HTTP 404).
 */
public class ReporteUsoNoEncontradoException extends NoSuchElementException {
    private static final long serialVersionUID = 1L;

    public ReporteUsoNoEncontradoException(String id) {
        super("No existe ningún reporte de uso con id: " + id);
    }
}
