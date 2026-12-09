package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import java.util.List;
import java.util.Objects;

public final class RepositorioPoliticasCitacionMemoria
        implements RepositorioPoliticasCitacion {

    private volatile List<PrioridadPrueba> orden = List.of(
            PrioridadPrueba.URGENTE,
            PrioridadPrueba.PREFERENTE,
            PrioridadPrueba.ORDINARIA);

    @Override
    public List<PrioridadPrueba> consultarOrden() {
        return orden;
    }

    @Override
    public void guardarOrden(List<PrioridadPrueba> orden) {
        this.orden = List.copyOf(
                Objects.requireNonNull(orden, "orden no puede ser nulo"));
    }
}
