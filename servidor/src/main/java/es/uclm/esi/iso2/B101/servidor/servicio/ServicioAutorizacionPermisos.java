package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRoles;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuarios;
import java.util.Objects;

public final class ServicioAutorizacionPermisos {

    private final RepositorioUsuarios repositorioUsuarios;
    private final RepositorioRoles repositorioRoles;

    public ServicioAutorizacionPermisos(
            RepositorioUsuarios repositorioUsuarios,
            RepositorioRoles repositorioRoles) {
        this.repositorioUsuarios = Objects.requireNonNull(repositorioUsuarios);
        this.repositorioRoles = Objects.requireNonNull(repositorioRoles);
    }

    public boolean tienePermiso(String usuarioId, Permiso permiso) {
        Objects.requireNonNull(permiso, "El permiso no puede ser nulo");

        return repositorioUsuarios.buscarPorId(usuarioId)
                .filter(Usuario::isActivo)
                .flatMap(usuario ->
                        repositorioRoles.buscarPorId(
                                usuario.getRolConfiguradoId()))
                .map(rol -> rol.getPermisos().contains(permiso))
                .orElse(false);
    }
}
