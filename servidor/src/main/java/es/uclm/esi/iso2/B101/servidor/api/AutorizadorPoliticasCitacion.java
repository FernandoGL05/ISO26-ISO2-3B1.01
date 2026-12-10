package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import java.util.Objects;
import java.util.Optional;

@FunctionalInterface
public interface AutorizadorPoliticasCitacion {

    Optional<IdentidadAutenticada> autenticar(String cabeceraAutorizacion);

    static AutorizadorPoliticasCitacion porSesion(
            AutenticadorSesion autenticadorSesion) {
        Objects.requireNonNull(
                autenticadorSesion, "autenticadorSesion no puede ser nulo");
        return autenticadorSesion::autenticar;
    }
}
