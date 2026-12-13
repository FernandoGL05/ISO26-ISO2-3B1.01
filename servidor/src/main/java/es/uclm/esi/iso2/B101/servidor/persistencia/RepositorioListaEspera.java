package es.uclm.esi.iso2.B101.servidor.persistencia;

import java.util.List;
import java.util.Optional;

import es.uclm.esi.iso2.B101.servidor.dominio.EntradaListaEspera;

public interface RepositorioListaEspera {
    void guardar(EntradaListaEspera entrada);

    Optional<EntradaListaEspera> buscarPorId(String id);

    List<EntradaListaEspera> buscarPendientes();

    List<EntradaListaEspera> buscarPorPacienteId(String pacienteId);

    /**
     * Devuelve todas las entradas de la lista de espera, en cualquier estado
     * (CU19: informes operativos). Las implementaciones que no lo admitan lanzan
     * {@link UnsupportedOperationException}.
     */
    default List<EntradaListaEspera> listarTodas() {
        throw new UnsupportedOperationException(
                "Este repositorio no permite listar todas las entradas");
    }
}