package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import es.uclm.esi.iso2.B101.servidor.dominio.Sesion;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRolesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSesionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ServicioGestionRolesParametrizadaTest {

    @ParameterizedTest(name = "Rechaza el nombre duplicado {0}")
    @ValueSource(strings = {"RADIOLOGO", " radiologo "})
    void rechazaNombresDuplicadosTrasNormalizacion(String nombreDuplicado) {
        RepositorioRolesMemoria roles = new RepositorioRolesMemoria();
        ServicioGestionRoles servicio = new ServicioGestionRoles(
                roles,
                new RepositorioUsuariosMemoria(),
                new RepositorioSesionesMemoria());
        servicio.crear("Radiologo", Set.of(Permiso.PRESCRIBIR_PRUEBAS));

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.crear(
                        nombreDuplicado, Set.of(Permiso.CONSULTAR_CITAS)));
        assertEquals(1, servicio.listar().size());
    }

    @ParameterizedTest(name = "Cambian permisos: {0}")
    @ValueSource(booleans = {true, false})
    void invalidaSesionesSoloSiCambianLosPermisos(boolean cambianPermisos) {
        RepositorioRolesMemoria roles = new RepositorioRolesMemoria();
        RepositorioUsuariosMemoria usuarios =
                new RepositorioUsuariosMemoria();
        RepositorioSesionesMemoria sesiones =
                new RepositorioSesionesMemoria();
        ServicioGestionRoles servicio =
                new ServicioGestionRoles(roles, usuarios, sesiones);
        RolConfigurado rol = servicio.crear(
                "Radiologo", Set.of(Permiso.PRESCRIBIR_PRUEBAS));
        Usuario usuario = new Usuario(
                "USR-001",
                "paciente1",
                "Paciente",
                "hash",
                "salt",
                Rol.PACIENTE,
                true);
        usuarios.guardar(usuario);
        servicio.asignarRolAUsuario(usuario.getId(), rol.getId());

        Instant ahora = Instant.parse("2026-12-11T10:00:00Z");
        Sesion sesion = new Sesion(
                "token-prueba",
                usuario.getId(),
                "paciente1",
                "Paciente",
                Rol.PACIENTE,
                ahora,
                ahora.plusSeconds(3600),
                Sesion.ORIGEN_LOCAL);
        sesiones.guardar(sesion);

        Set<Permiso> permisosNuevos = cambianPermisos
                ? Set.of(Permiso.CONSULTAR_HISTORIAL)
                : Set.of(Permiso.PRESCRIBIR_PRUEBAS);
        servicio.actualizar(rol.getId(), rol.getNombre(), permisosNuevos);

        assertEquals(!cambianPermisos, sesion.isActiva());
    }
}
