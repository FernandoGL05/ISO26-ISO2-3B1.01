package es.uclm.esi.iso2.B101.servidor.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RepositorioRolesMemoriaTest {

    private RepositorioRolesMemoria repositorio;

    @BeforeEach
    void crearRepositorio() {
        repositorio = new RepositorioRolesMemoria();
    }

    @Test
    void guardaYBuscaRolPorId() {
        RolConfigurado rol = crearRol("rol-1", "Medico");

        repositorio.guardar(rol);

        assertSame(rol, repositorio.buscarPorId("rol-1").orElseThrow());
    }

    @Test
    void devuelveVacioSiNoEncuentraRolPorId() {
        assertTrue(repositorio.buscarPorId("rol-inexistente").isEmpty());
    }

    @Test
    void buscaPorNombreSinDistinguirMayusculasNiEspacios() {
        RolConfigurado rol = crearRol("rol-1", "Medico");
        repositorio.guardar(rol);

        assertSame(rol, repositorio.buscarPorNombre("  MEDICO ").orElseThrow());
    }

    @Test
    void rechazaNombresDuplicadosSinDistinguirMayusculas() {
        repositorio.guardar(crearRol("rol-1", "Medico"));

        assertThrows(
                IllegalArgumentException.class,
                () -> repositorio.guardar(crearRol("rol-2", "MEDICO")));
    }

    @Test
    void permiteActualizarUnRolConElMismoId() {
        repositorio.guardar(crearRol("rol-1", "Medico"));
        RolConfigurado actualizado = crearRol("rol-1", "Especialista");

        repositorio.guardar(actualizado);

        assertSame(actualizado, repositorio.buscarPorId("rol-1").orElseThrow());
    }

    @Test
    void listaRolesOrdenadosPorNombre() {
        RolConfigurado medico = crearRol("rol-1", "Medico");
        RolConfigurado admision = crearRol("rol-2", "Admision");
        repositorio.guardar(medico);
        repositorio.guardar(admision);

        assertEquals(List.of(admision, medico), repositorio.listar());
    }

    @Test
    void eliminaRolYIndicaSiExistia() {
        repositorio.guardar(crearRol("rol-1", "Medico"));

        assertTrue(repositorio.eliminar("rol-1"));
        assertFalse(repositorio.eliminar("rol-1"));
    }

    private RolConfigurado crearRol(String id, String nombre) {
        return new RolConfigurado(id, nombre, Set.of(Permiso.CONSULTAR_CITAS));
    }

    @Test
    void cargaLosRolesPorDefectoConSusPermisos() {
        RepositorioRolesMemoria repositorio =
                RepositorioRolesMemoria.conRolesPorDefecto();

        assertEquals(4, repositorio.listar().size());
        assertEquals(
                Set.of(Permiso.CONSULTAR_CITAS, Permiso.CONSULTAR_HISTORIAL),
                repositorio.buscarPorId("PACIENTE").orElseThrow().getPermisos());
        assertEquals(
                Set.of(Permiso.PRESCRIBIR_PRUEBAS),
                repositorio.buscarPorId("MEDICO").orElseThrow().getPermisos());
        assertEquals(
                Set.of(Permiso.GESTIONAR_LISTA_ESPERA),
                repositorio.buscarPorId("ADMISION").orElseThrow().getPermisos());
        assertEquals(
                Set.of(Permiso.GESTIONAR_ROLES, Permiso.ASIGNAR_ROL_A_USUARIO,
                        Permiso.CONSULTAR_AUDITORIA),
                repositorio.buscarPorId("ADMINISTRADOR").orElseThrow().getPermisos());
    }
}
