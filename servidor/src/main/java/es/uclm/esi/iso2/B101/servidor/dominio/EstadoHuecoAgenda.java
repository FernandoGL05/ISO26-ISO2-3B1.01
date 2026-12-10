package es.uclm.esi.iso2.B101.servidor.dominio;

/**
 * Estado de un hueco de la agenda diaria de un médico (CU17).
 */
public enum EstadoHuecoAgenda {
    /** Sin cita ni bloqueo: se puede asignar. */
    LIBRE,
    /** Tiene una cita no cancelada del médico. */
    OCUPADO,
    /** Admisión ha bloqueado la franja. */
    BLOQUEADO
}
