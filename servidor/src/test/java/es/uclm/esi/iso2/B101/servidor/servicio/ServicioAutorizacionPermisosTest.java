package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRolesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServicioAutorizacionPermisosTest {

    private RepositorioUsuariosMemoria usuarios;
    private ServicioAutorizacionPermisos autorizacion;

    @BeforeEach
    void preparar() {
        usuarios = new RepositorioUsuariosMemoria();
        autorizacion = new ServicioAutorizacionPermisos(
                usuarios, RepositorioRolesMemoria.conRolesPorDefecto());
    }

    @Test
    void permiteUnPermisoIncluidoEnElRolConfigurado() {
        usuarios.guardar(crearUsuario("USR-001", Rol.PACIENTE, true));

        assertTrue(autorizacion.tienePermiso(
                "USR-001", Permiso.CONSULTAR_CITAS));
    }

    @Test
    void deniegaUnPermisoQueNoTieneElRol() {
        usuarios.guardar(crearUsuario("USR-001", Rol.PACIENTE, true));

        assertFalse(autorizacion.tienePermiso(
                "USR-001", Permiso.PRESCRIBIR_PRUEBAS));
    }

    @Test
    void usaElRolConfiguradoActualDelUsuario() {
        Usuario usuario = crearUsuario("USR-001", Rol.PACIENTE, true);
        usuario.asignarRolConfigurado("MEDICO");
        usuarios.guardar(usuario);

        assertTrue(autorizacion.tienePermiso(
                "USR-001", Permiso.PRESCRIBIR_PRUEBAS));
    }

    @Test
    void deniegaPermisosSiElUsuarioEstaInactivo() {
        usuarios.guardar(crearUsuario("USR-001", Rol.PACIENTE, false));

        assertFalse(autorizacion.tienePermiso(
                "USR-001", Permiso.CONSULTAR_CITAS));
    }

    @Test
    void deniegaSiElUsuarioNoExiste() {
        assertFalse(autorizacion.tienePermiso(
                "USR-inexistente", Permiso.CONSULTAR_CITAS));
    }

    private Usuario crearUsuario(String id, Rol rol, boolean activo) {
        return new Usuario(
                id, "usuario-" + id, "Usuario", "hash", "salt", rol, activo);
    }
}
