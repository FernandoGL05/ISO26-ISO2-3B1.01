package es.uclm.esi.iso2.B101.servidor.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class UsuarioTest {

    @Test
    void inicializaElIdConfiguradoConElRolActual() {
        Usuario usuario = crearUsuario();

        assertEquals("PACIENTE", usuario.getRolConfiguradoId());
    }

    @Test
    void permiteCambiarElIdConfigurado() {
        Usuario usuario = crearUsuario();

        usuario.asignarRolConfigurado("RADIOLOGO");

        assertEquals("RADIOLOGO", usuario.getRolConfiguradoId());
    }

    @Test
    void rechazaUnIdConfiguradoVacio() {
        Usuario usuario = crearUsuario();

        assertThrows(
                IllegalArgumentException.class,
                () -> usuario.asignarRolConfigurado("  "));
    }

    private Usuario crearUsuario() {
        return new Usuario(
                "USR-001", "paciente1", "Ana", "hash", "salt",
                Rol.PACIENTE, true);
    }
}