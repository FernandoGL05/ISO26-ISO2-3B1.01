package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import java.util.List;

public interface RepositorioPoliticasCitacion {
    List<PrioridadPrueba> consultarOrden();

    void guardarOrden(List<PrioridadPrueba> orden);
}
