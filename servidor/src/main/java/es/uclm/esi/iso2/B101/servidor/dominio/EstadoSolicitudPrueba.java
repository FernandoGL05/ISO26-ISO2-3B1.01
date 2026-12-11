package es.uclm.esi.iso2.B101.servidor.dominio;

import java.util.Set;

/**
 * Estados de una solicitud de prueba diagnóstica (CU08, gestionados en CU10, D-034).
 */
public enum EstadoSolicitudPrueba {
    PENDIENTE,
    CITADA,
    REALIZADA,
    CANCELADA;

    public Set<EstadoSolicitudPrueba> destinosPermitidos() {
        return switch (this) {
            case PENDIENTE -> Set.of(CITADA, CANCELADA);
            case CITADA -> Set.of(REALIZADA, CANCELADA);
            case REALIZADA, CANCELADA -> Set.of();
        };
    }

    public boolean puedePasarA(EstadoSolicitudPrueba destino) {
        return destino != null && destinosPermitidos().contains(destino);
    }

    public boolean esFinal() {
        return destinosPermitidos().isEmpty();
    }
}
