package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.ResultadoAutenticacion;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.integracion.ProveedorSSO;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSesionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import es.uclm.esi.iso2.B101.servidor.seguridad.GeneradorTokens;
import es.uclm.esi.iso2.B101.servidor.seguridad.GestorContrasenas;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de CU01 basadas en {@code docs/pruebas/CU01-diseno-pruebas.md}.
 */
class CU01AutenticacionParametrizadaTest {
    private static final Instant AHORA = Instant.parse("2026-12-13T10:00:00Z");
    private static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);

    private ServicioAutenticacion servicio;

    @BeforeEach
    void preparar() {
        GestorContrasenas gestor = new GestorContrasenas();
        RepositorioUsuariosMemoria repoUsuarios = RepositorioUsuariosMemoria.conUsuariosPorDefecto(gestor);
        repoUsuarios.registrarUsuario(
                "USR-010", "inactivo1", "Inactivo Test", "inactivo123", Rol.PACIENTE, false, gestor);
        Usuario bloqueado = repoUsuarios.registrarUsuario(
                "USR-011", "bloqueado1", "Bloqueado Test", "bloqueado123", Rol.PACIENTE, true, gestor);
        for (int i = 0; i < ServicioAutenticacion.MAX_INTENTOS_FALLIDOS_POR_DEFECTO; i++) {
            bloqueado.registrarIntentoFallido(
                    ServicioAutenticacion.MAX_INTENTOS_FALLIDOS_POR_DEFECTO,
                    AHORA.minusSeconds(60),
                    ServicioAutenticacion.DURACION_BLOQUEO_POR_DEFECTO.toSeconds());
        }
        repoUsuarios.guardar(bloqueado);

        ProveedorSSO proveedorSSO = token -> switch (token) {
            case "sso-sescam-medico1" -> Optional.of("medico1");
            case "sso-huerfano" -> Optional.of("sinperfil");
            case "sso-inactivo" -> Optional.of("inactivo1");
            default -> Optional.empty();
        };

        servicio = new ServicioAutenticacion(
                repoUsuarios,
                new RepositorioSesionesMemoria(),
                new RepositorioAuditoriaAccesoMemoria(),
                gestor,
                new GeneradorTokens(),
                proveedorSSO,
                RELOJ,
                ServicioAutenticacion.MAX_INTENTOS_FALLIDOS_POR_DEFECTO,
                ServicioAutenticacion.DURACION_BLOQUEO_POR_DEFECTO,
                ServicioAutenticacion.DURACION_SESION_POR_DEFECTO);
    }

    @ParameterizedTest(name = "{0}: iniciarSesion({1}, ...) -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU01-01, paciente1, paciente123, EXITO",
        "CP-CU01-02, '  medico1  ', medico123, EXITO",
        "CP-CU01-03, NULL, paciente123, CREDENCIALES_VACIAS",
        "CP-CU01-04, '', paciente123, CREDENCIALES_VACIAS",
        "CP-CU01-05, '   ', paciente123, CREDENCIALES_VACIAS",
        "CP-CU01-06, paciente1, NULL, CREDENCIALES_VACIAS",
        "CP-CU01-07, paciente1, '', CREDENCIALES_VACIAS",
        "CP-CU01-08, paciente1, '   ', CREDENCIALES_VACIAS",
        "CP-CU01-09, desconocido, clave123, CREDENCIALES_INVALIDAS",
        "CP-CU01-10, paciente1, incorrecta, CREDENCIALES_INVALIDAS",
        "CP-CU01-11, inactivo1, inactivo123, CUENTA_INACTIVA",
        "CP-CU01-12, bloqueado1, bloqueado123, CUENTA_BLOQUEADA"
    })
    void casosIniciarSesion(String caso, String username, String password, String esperado) {
        ResultadoAutenticacion resultado = servicio.iniciarSesion(username, password);
        if ("EXITO".equals(esperado)) {
            assertTrue(resultado.isExito());
            assertTrue(resultado.getSesion().isPresent());
        } else {
            assertFalse(resultado.isExito());
            assertEquals(esperado, resultado.getCodigoError().orElse(""));
        }
    }

    @ParameterizedTest(name = "{0}: iniciarSesionSSO({1}) -> {2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU01-13, sso-sescam-medico1, EXITO",
        "CP-CU01-14, NULL, SSO_INVALIDO",
        "CP-CU01-15, '', SSO_INVALIDO",
        "CP-CU01-16, '   ', SSO_INVALIDO",
        "CP-CU01-17, sso-desconocido, SSO_INVALIDO",
        "CP-CU01-18, sso-huerfano, CREDENCIALES_INVALIDAS",
        "CP-CU01-19, sso-inactivo, CUENTA_INACTIVA"
    })
    void casosIniciarSesionSSO(String caso, String ssoToken, String esperado) {
        ResultadoAutenticacion resultado = servicio.iniciarSesionSSO(ssoToken);
        if ("EXITO".equals(esperado)) {
            assertTrue(resultado.isExito());
            assertTrue(resultado.getSesion().isPresent());
        } else {
            assertFalse(resultado.isExito());
            assertEquals(esperado, resultado.getCodigoError().orElse(""));
        }
    }

    @ParameterizedTest(name = "{0}: validarYCerrarSesion({1}) -> vigente={2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU01-20, TOKEN_VALIDO, true",
        "CP-CU01-21, NULL, false",
        "CP-CU01-22, '', false",
        "CP-CU01-23, '   ', false",
        "CP-CU01-24, tok-falso, false"
    })
    void casosValidarYCerrarSesion(String caso, String entradaToken, boolean debeSerValido) {
        String token = "TOKEN_VALIDO".equals(entradaToken)
                ? servicio.iniciarSesion("paciente1", "paciente123").getSesion().orElseThrow().getToken()
                : entradaToken;

        assertEquals(debeSerValido, servicio.validarSesion(token).isPresent());
        assertEquals(debeSerValido, servicio.cerrarSesion(token));
        assertFalse(servicio.validarSesion(token).isPresent());
    }
}
