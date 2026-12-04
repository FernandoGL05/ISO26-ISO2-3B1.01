package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRoles;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSesiones;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuarios;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class ServicioGestionRoles {

    private final RepositorioRoles repositorioRoles;
    private final RepositorioUsuarios repositorioUsuarios;
    private final RepositorioSesiones repositorioSesiones;

    public ServicioGestionRoles(RepositorioRoles repositorioRoles,RepositorioUsuarios repositorioUsuarios,
                                RepositorioSesiones repositorioSesiones) {
        this.repositorioRoles = Objects.requireNonNull(
                repositorioRoles, "El repositorio de roles no puede ser nulo");
        this.repositorioUsuarios = Objects.requireNonNull(
                repositorioUsuarios, "El repositorio de usuarios no puede ser nulo");
        this.repositorioSesiones = Objects.requireNonNull(
                repositorioSesiones, "El repositorio de sesiones no puede ser nulo");
    }

    public RolConfigurado crear(String nombre, Set<Permiso> permisos) {
        if (repositorioRoles.buscarPorNombre(nombre).isPresent()) {
            throw new IllegalArgumentException("Ya existe un rol con ese nombre");
        }

        RolConfigurado rol = new RolConfigurado(
                UUID.randomUUID().toString(), nombre, permisos);
        repositorioRoles.guardar(rol);
        return rol;
    }

    public List<RolConfigurado> listar() {
        return repositorioRoles.listar();
    }

    public RolConfigurado actualizar(
            String id, String nombre, Set<Permiso> permisos) {
        RolConfigurado existente = repositorioRoles.buscarPorId(id)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe el rol indicado"));

        repositorioRoles.buscarPorNombre(nombre).ifPresent(otroRol -> {
            if (!otroRol.getId().equals(id)) {
                throw new IllegalArgumentException(
                        "Ya existe otro rol con ese nombre");
            }
        });

        RolConfigurado actualizado = new RolConfigurado(id, nombre, permisos);

        boolean cambianPermisos = !existente.getPermisos().equals(actualizado.getPermisos());

        boolean quitaPermisoDeAdministracion =
                existente.getPermisos().contains(Permiso.GESTIONAR_ROLES)
                && !actualizado.getPermisos().contains(Permiso.GESTIONAR_ROLES);

        if (quitaPermisoDeAdministracion) {
            long administradores = contarAdministradoresActivos();
            long afectados = contarAdministradoresActivosConRol(id);

            if (administradores > 0 && afectados == administradores) {
                throw new IllegalStateException(
                        "No se puede dejar el sistema sin un administrador activo");
            }
        }

        repositorioRoles.guardar(actualizado);

        if (cambianPermisos) {
            invalidarSesionesDeUsuariosConRol(id);
        }

        return actualizado;
    }

    public void asignarRolAUsuario(String usuarioId, String rolId) {
        Usuario usuario = repositorioUsuarios.buscarPorId(usuarioId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe el usuario indicado"));

        RolConfigurado rol = repositorioRoles.buscarPorId(rolId)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe el rol indicado"));

        boolean cambiaRol = !rol.getId().equals(usuario.getRolConfiguradoId());

        boolean dejaDeSerAdministrador =
                usuario.isActivo()
                && tienePermisoGestionRoles(usuario)
                && !rol.getPermisos().contains(Permiso.GESTIONAR_ROLES);

        if (dejaDeSerAdministrador && contarAdministradoresActivos() <= 1) {
            throw new IllegalStateException(
                    "No se puede dejar el sistema sin un administrador activo");
        }

        usuario.asignarRolConfigurado(rol.getId());
        repositorioUsuarios.guardar(usuario);
        if (cambiaRol) {
            repositorioSesiones.invalidarPorUsuarioId(usuario.getId());
        }
    }

    public void eliminar(String id) {
        RolConfigurado rol = repositorioRoles.buscarPorId(id)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe el rol indicado"));

        boolean estaAsignado = repositorioUsuarios.listar().stream()
                .anyMatch(usuario ->
                        rol.getId().equals(usuario.getRolConfiguradoId()));

        if (estaAsignado) {
            throw new IllegalStateException(
                    "No se puede eliminar un rol asignado a usuarios");
        }

        if (!repositorioRoles.eliminar(rol.getId())) {
            throw new NoSuchElementException("No existe el rol indicado");
        }
    }

    private long contarAdministradoresActivos() {
        return repositorioUsuarios.listar().stream()
                .filter(Usuario::isActivo)
                .filter(this::tienePermisoGestionRoles)
                .count();
    }

    private long contarAdministradoresActivosConRol(String rolId) {
        return repositorioUsuarios.listar().stream()
                .filter(Usuario::isActivo)
                .filter(usuario ->
                        rolId.equals(usuario.getRolConfiguradoId()))
                .filter(this::tienePermisoGestionRoles)
                .count();
    }

    private boolean tienePermisoGestionRoles(Usuario usuario) {
        return repositorioRoles.buscarPorId(usuario.getRolConfiguradoId())
                .map(rol -> rol.getPermisos().contains(Permiso.GESTIONAR_ROLES))
                .orElse(false);
    }

    private void invalidarSesionesDeUsuariosConRol(String rolId) {
        repositorioUsuarios.listar().stream()
                .filter(usuario ->
                        rolId.equals(usuario.getRolConfiguradoId()))
                .forEach(usuario ->
                        repositorioSesiones.invalidarPorUsuarioId(
                                usuario.getId()));
    }
}