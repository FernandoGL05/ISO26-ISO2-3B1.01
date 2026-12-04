package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;


import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRolesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import es.uclm.esi.iso2.B101.servidor.dominio.Sesion;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSesionesMemoria;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.Instant;

class ServicioGestionRolesTest {

    private RepositorioRolesMemoria repositorio;
    private RepositorioUsuariosMemoria repositorioUsuarios;
    private ServicioGestionRoles servicio;
    private RepositorioSesionesMemoria repositorioSesiones;

    @BeforeEach
    void crearServicio() {
        repositorio = new RepositorioRolesMemoria();
        repositorioUsuarios = new RepositorioUsuariosMemoria();
        repositorioSesiones = new RepositorioSesionesMemoria();
        servicio = new ServicioGestionRoles(
                repositorio, repositorioUsuarios, repositorioSesiones);
    }

    @Test
    void creaRolConIdentificadorYPermisos() {
        RolConfigurado rol =
                servicio.crear("Radiologo", Set.of(Permiso.PRESCRIBIR_PRUEBAS));

        assertTrue(!rol.getId().isBlank());
        assertEquals("Radiologo", rol.getNombre());
        assertEquals(Set.of(Permiso.PRESCRIBIR_PRUEBAS), rol.getPermisos());
        assertSame(rol, repositorio.buscarPorId(rol.getId()).orElseThrow());
    }

    @Test
    void rechazaCrearUnRolConNombreDuplicado() {
        servicio.crear("Radiologo", Set.of());

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.crear("RADIOLOGO", Set.of()));
    }

    @Test
    void listaLosRolesGuardados() {
        RolConfigurado rol = servicio.crear("Radiologo", Set.of());

        assertEquals(List.of(rol), servicio.listar());
    }

    @Test
    void actualizaNombreYPermisosDelRol() {
        RolConfigurado original = servicio.crear("Radiologo", Set.of());

        RolConfigurado actualizado = servicio.actualizar(
                original.getId(),
                "Medico especialista",
                Set.of(Permiso.PRESCRIBIR_PRUEBAS));

        assertEquals("Medico especialista", actualizado.getNombre());
        assertEquals(Set.of(Permiso.PRESCRIBIR_PRUEBAS), actualizado.getPermisos());
        assertSame(
                actualizado,
                repositorio.buscarPorId(original.getId()).orElseThrow());
    }

    @Test
    void rechazaActualizarUnRolInexistente() {
        assertThrows(
                NoSuchElementException.class,
                () -> servicio.actualizar("inexistente", "Nuevo", Set.of()));
    }

    @Test
    void rechazaCambiarAlNombreDeOtroRol() {
        servicio.crear("Radiologo", Set.of());
        RolConfigurado otro = servicio.crear("Admisión", Set.of());

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.actualizar(otro.getId(), "RADIOLOGO", Set.of()));
    }

    @Test
    void asignaUnRolExistenteAUnUsuarioExistente() {
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);
        RolConfigurado rol = servicio.crear(
                "Radiologo", Set.of(Permiso.PRESCRIBIR_PRUEBAS));

        servicio.asignarRolAUsuario(usuario.getId(), rol.getId());

        assertEquals(
                rol.getId(),
                repositorioUsuarios.buscarPorId(usuario.getId())
                        .orElseThrow()
                        .getRolConfiguradoId());
    }

    @Test
    void rechazaAsignarUnRolSiElUsuarioNoExiste() {
        RolConfigurado rol = servicio.crear("Radiologo", Set.of());

        assertThrows(
                NoSuchElementException.class,
                () -> servicio.asignarRolAUsuario("inexistente", rol.getId()));
    }

    @Test
    void rechazaAsignarUnRolInexistente() {
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);

        assertThrows(
                NoSuchElementException.class,
                () -> servicio.asignarRolAUsuario(
                        usuario.getId(), "rol-inexistente"));
    }

    @Test
    void eliminaUnRolSinUsuariosAsignados() {
        RolConfigurado rol = servicio.crear("Radiologo", Set.of());

        servicio.eliminar(rol.getId());

        assertTrue(repositorio.buscarPorId(rol.getId()).isEmpty());
    }

    @Test
    void rechazaEliminarUnRolAsignadoAUnUsuario() {
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);
        RolConfigurado rol = servicio.crear("Radiologo", Set.of());
        servicio.asignarRolAUsuario(usuario.getId(), rol.getId());

        assertThrows(
                IllegalStateException.class,
                () -> servicio.eliminar(rol.getId()));

        assertTrue(repositorio.buscarPorId(rol.getId()).isPresent());
    }

    @Test
    void rechazaEliminarUnRolInexistente() {
        assertThrows(
                NoSuchElementException.class,
                () -> servicio.eliminar("inexistente"));
    }

    @Test
    void rechazaQuitarElRolAlUnicoAdministradorActivo() {
        RolConfigurado administrador = servicio.crear(
                "Administrador", Set.of(Permiso.GESTIONAR_ROLES));
        RolConfigurado paciente = servicio.crear(
                "Paciente", Set.of(Permiso.CONSULTAR_CITAS));
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);
        servicio.asignarRolAUsuario(usuario.getId(), administrador.getId());

        assertThrows(
                IllegalStateException.class,
                () -> servicio.asignarRolAUsuario(
                        usuario.getId(), paciente.getId()));
    }

    @Test
    void rechazaQuitarGestionarRolesDelRolDelUnicoAdministrador() {
        RolConfigurado administrador = servicio.crear(
                "Administrador", Set.of(Permiso.GESTIONAR_ROLES));
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);
        servicio.asignarRolAUsuario(usuario.getId(), administrador.getId());

        assertThrows(
                IllegalStateException.class,
                () -> servicio.actualizar(
                        administrador.getId(), "Administrador", Set.of()));
    }

    @Test
    void permiteCambiarElRolSiQuedaOtroAdministradorActivo() {
        RolConfigurado administrador = servicio.crear(
                "Administrador", Set.of(Permiso.GESTIONAR_ROLES));
        RolConfigurado paciente = servicio.crear(
                "Paciente", Set.of(Permiso.CONSULTAR_CITAS));
        Usuario usuarioUno = crearUsuario();
        Usuario usuarioDos = crearUsuario("USR-002", "paciente2");
        repositorioUsuarios.guardar(usuarioUno);
        repositorioUsuarios.guardar(usuarioDos);
        servicio.asignarRolAUsuario(usuarioUno.getId(), administrador.getId());
        servicio.asignarRolAUsuario(usuarioDos.getId(), administrador.getId());

        servicio.asignarRolAUsuario(usuarioUno.getId(), paciente.getId());

        assertEquals(
                paciente.getId(),
                repositorioUsuarios.buscarPorId(usuarioUno.getId())
                        .orElseThrow()
                        .getRolConfiguradoId());
        assertEquals(
                administrador.getId(),
                repositorioUsuarios.buscarPorId(usuarioDos.getId())
                        .orElseThrow()
                        .getRolConfiguradoId());
    }

    @Test
    void permiteActualizarUnRolSiHayOtroAdministradorActivo() {
        RolConfigurado administradorUno = servicio.crear(
                "Administrador uno", Set.of(Permiso.GESTIONAR_ROLES));
        RolConfigurado administradorDos = servicio.crear(
                "Administrador dos", Set.of(Permiso.GESTIONAR_ROLES));
        Usuario usuarioUno = crearUsuario();
        Usuario usuarioDos = crearUsuario("USR-002", "paciente2");
        repositorioUsuarios.guardar(usuarioUno);
        repositorioUsuarios.guardar(usuarioDos);
        servicio.asignarRolAUsuario(usuarioUno.getId(), administradorUno.getId());
        servicio.asignarRolAUsuario(usuarioDos.getId(), administradorDos.getId());

        servicio.actualizar(
                administradorUno.getId(), "Administrador uno", Set.of());

        assertTrue(
                repositorio.buscarPorId(administradorDos.getId())
                        .orElseThrow()
                        .getPermisos()
                        .contains(Permiso.GESTIONAR_ROLES));
    }

    @Test
    void invalidaLasSesionesAlCambiarElRolDeUnUsuario() {
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);

        RolConfigurado rolInicial = servicio.crear(
                "Radiologo", Set.of(Permiso.PRESCRIBIR_PRUEBAS));
        RolConfigurado rolNuevo = servicio.crear(
                "Especialista", Set.of(Permiso.CONSULTAR_HISTORIAL));

        servicio.asignarRolAUsuario(usuario.getId(), rolInicial.getId());

        Sesion sesion = crearSesion("token-cambio-rol", usuario.getId());
        repositorioSesiones.guardar(sesion);

        servicio.asignarRolAUsuario(usuario.getId(), rolNuevo.getId());

        assertFalse(sesion.isActiva());
    }

    @Test
    void invalidaLasSesionesAlCambiarLosPermisosDelRol() {
        Usuario usuario = crearUsuario();
        repositorioUsuarios.guardar(usuario);

        RolConfigurado rol = servicio.crear(
                "Radiologo", Set.of(Permiso.PRESCRIBIR_PRUEBAS));
        servicio.asignarRolAUsuario(usuario.getId(), rol.getId());

        Sesion sesion = crearSesion("token-cambio-permisos", usuario.getId());
        repositorioSesiones.guardar(sesion);

        servicio.actualizar(
                rol.getId(), "Radiologo",
                Set.of(Permiso.CONSULTAR_HISTORIAL));

        assertFalse(sesion.isActiva());
    }

    private Usuario crearUsuario() {
        return crearUsuario("USR-001", "paciente1");
    }

    private Usuario crearUsuario(String id, String username) {
        return new Usuario(
                id,
                username,
                "Paciente",
                "hash",
                "salt",
                Rol.PACIENTE,
                true);
    }

    private Sesion crearSesion(String token, String usuarioId) {
        Instant ahora = Instant.now();
        return new Sesion(
                token,
                usuarioId,
                "usuario",
                "Usuario",
                Rol.PACIENTE,
                ahora,
                ahora.plusSeconds(3600),
                Sesion.ORIGEN_LOCAL);
    }
}