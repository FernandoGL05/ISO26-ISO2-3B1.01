package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import java.util.List;
import java.util.Optional;

public interface RepositorioRoles {

    Optional<RolConfigurado> buscarPorId(String id);

    Optional<RolConfigurado> buscarPorNombre(String nombre);

    List<RolConfigurado> listar();

    void guardar(RolConfigurado rol);

    boolean eliminar(String id);
}
