package es.uclm.esi.iso2.B101.servidor.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RepositorioUsuariosMemoriaTest {

    private RepositorioUsuariosMemoria repositorio;

    @BeforeEach
    void crearRepositorio() {
        repositorio = new RepositorioUsuariosMemoria();
    }

    @Test
    void buscaUsuarioPorId() {
        Usuario usuario = crearUsuario("USR-001", "ana", Rol.PACIENTE);
        repositorio.guardar(usuario);

        assertSame(usuario, repositorio.buscarPorId("USR-001").orElseThrow());
    }

    @Test
    void devuelveVacioSiNoEncuentraElId() {
        assertTrue(repositorio.buscarPorId("inexistente").isEmpty());
    }

    @Test
    void listaUsuariosOrdenadosPorNombreDeUsuario() {
        Usuario zoe = crearUsuario("USR-002", "Zoe", Rol.MEDICO);
        Usuario ana = crearUsuario("USR-001", "ana", Rol.PACIENTE);
        repositorio.guardar(zoe);
        repositorio.guardar(ana);

        assertEquals(List.of(ana, zoe), repositorio.listar());
    }

    private Usuario crearUsuario(String id, String username, Rol rol) {
        return new Usuario(id, username, username, "hash", "salt", rol, true);
    }
}
