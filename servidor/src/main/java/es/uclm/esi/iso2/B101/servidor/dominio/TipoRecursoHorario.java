package es.uclm.esi.iso2.B101.servidor.dominio;

/**
 * Categoría de recurso clínico al que se aplica un horario operativo (CU22).
 */
public enum TipoRecursoHorario {
    SALA,
    EQUIPO,
    MEDICO;

    public static TipoRecursoHorario desdeTexto(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("tipoRecurso no puede ser nulo ni estar vacío");
        }
        try {
            return TipoRecursoHorario.valueOf(valor.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("tipoRecurso no válido: " + valor);
        }
    }
}
