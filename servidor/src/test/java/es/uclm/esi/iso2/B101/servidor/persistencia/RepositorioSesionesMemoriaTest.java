package es.uclm.esi.iso2.B101.servidor.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.Sesion;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RepositorioSesionesMemoriaTest {

    @Test
    void invalidaTodasLasSesionesActivasDelUsuarioIndicado() {
        RepositorioSesionesMemoria repositorio =
                new RepositorioSesionesMemoria();
        Sesion primera = crearSesion("token-1", "USR-001");
        Sesion segunda = crearSesion("token-2", "USR-001");
        Sesion deOtroUsuario = crearSesion("token-3", "USR-002");
        repositorio.guardar(primera);
        repositorio.guardar(segunda);
        repositorio.guardar(deOtroUsuario);

        assertEquals(2, repositorio.invalidarPorUsuarioId("USR-001"));

        assertFalse(primera.isActiva());
        assertFalse(segunda.isActiva());
        assertTrue(deOtroUsuario.isActiva());
        assertEquals(0, repositorio.invalidarPorUsuarioId("USR-001"));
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
