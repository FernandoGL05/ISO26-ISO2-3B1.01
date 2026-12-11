package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import java.util.Objects;
import java.util.Optional;

/**
 * Contrato de autorización de la configuración de integraciones hospitalarias (CU26):
 * solo el rol ADMINISTRADOR.
 */
@FunctionalInterface
public interface AutorizadorIntegraciones {
    Autorizacion autorizar(String cabeceraAutorizacion);

    static AutorizadorIntegraciones porSesion(AutenticadorSesion autenticadorSesion) {
        Objects.requireNonNull(autenticadorSesion, "autenticadorSesion no puede ser nulo");
        return cabeceraAutorizacion -> {
            Optional<AutenticadorSesion.IdentidadAutenticada> identidad =
                    autenticadorSesion.autenticar(cabeceraAutorizacion);
            if (identidad.isEmpty()) {
                return Autorizacion.noAutenticado("Se requiere una sesión autenticada válida");
            }
            AutenticadorSesion.IdentidadAutenticada sesion = identidad.get();
            if (sesion.rol() != Rol.ADMINISTRADOR) {
                return Autorizacion.denegada(
                        sesion.usuarioId(),
                        "Solo el rol ADMINISTRADOR puede configurar las integraciones");
            }
            return Autorizacion.permitida(sesion.usuarioId());
        };
    }

    record Autorizacion(boolean autenticado, boolean permitida, String usuarioId, String motivo) {
        public static Autorizacion permitida(String usuarioId) {
            return new Autorizacion(true, true, usuarioId, "");
        }

        public static Autorizacion denegada(String usuarioId, String motivo) {
            return new Autorizacion(true, false, usuarioId, motivo);
        }

        public static Autorizacion noAutenticado(String motivo) {
            return new Autorizacion(false, false, null, motivo);
        }
    }
}
