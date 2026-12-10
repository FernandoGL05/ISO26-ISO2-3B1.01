package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPoliticasCitacion;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

public final class ServicioPoliticasCitacion {

    private final RepositorioPoliticasCitacion repositorio;

    public ServicioPoliticasCitacion(
            RepositorioPoliticasCitacion repositorio) {
        this.repositorio = Objects.requireNonNull(
                repositorio, "repositorio no puede ser nulo");
    }

    public List<PrioridadPrueba> consultarOrden() {
        return repositorio.consultarOrden();
    }

    public synchronized void actualizarOrden(
            List<PrioridadPrueba> orden) {
        if (orden == null) {
            throw new IllegalArgumentException("orden es obligatorio");
        }
        if (orden.size() != PrioridadPrueba.values().length) {
            throw new IllegalArgumentException(
                    "El orden debe incluir todas las prioridades");
        }

        EnumSet<PrioridadPrueba> incluidas =
                EnumSet.noneOf(PrioridadPrueba.class);
        for (PrioridadPrueba prioridad : orden) {
            if (prioridad == null || !incluidas.add(prioridad)) {
                throw new IllegalArgumentException(
                        "El orden contiene una prioridad nula o repetida");
            }
        }
        if (!incluidas.equals(EnumSet.allOf(PrioridadPrueba.class))) {
            throw new IllegalArgumentException(
                    "El orden debe incluir todas las prioridades");
        }

        repositorio.guardarOrden(List.copyOf(orden));
    }
}
