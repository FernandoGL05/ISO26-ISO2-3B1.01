package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.persistencia.AsociacionIdentidadesClinicas;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutorizacionPermisos;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class AutorizadorCitasPorSesion implements AutorizadorCitas {

    private final AutenticadorSesion autenticadorSesion;
    private final AsociacionIdentidadesClinicas asociaciones;
    private final Predicate<IdentidadAutenticada> tienePermisoCitas;

    public AutorizadorCitasPorSesion(
            AutenticadorSesion autenticadorSesion,
            AsociacionIdentidadesClinicas asociaciones) {
        this(
                autenticadorSesion,
                asociaciones,
                identidad -> identidad.rol() == Rol.PACIENTE);
    }

    public AutorizadorCitasPorSesion(
            AutenticadorSesion autenticadorSesion,
            AsociacionIdentidadesClinicas asociaciones,
            ServicioAutorizacionPermisos servicioPermisos) {
        this(
                autenticadorSesion,
                asociaciones,
                comprobadorDePermiso(servicioPermisos));
    }

    private AutorizadorCitasPorSesion(
            AutenticadorSesion autenticadorSesion,
            AsociacionIdentidadesClinicas asociaciones,
            Predicate<IdentidadAutenticada> tienePermisoCitas) {
        this.autenticadorSesion = Objects.requireNonNull(
                autenticadorSesion, "autenticadorSesion no puede ser nulo");
        this.asociaciones = Objects.requireNonNull(
                asociaciones, "asociaciones no pueden ser nulas");
        this.tienePermisoCitas = Objects.requireNonNull(
                tienePermisoCitas, "tienePermisoCitas no puede ser nulo");
    }

    @Override
    public Optional<IdentidadAutorizada> autenticar(
            String cabeceraAutorizacion) {
        return autenticadorSesion.autenticar(cabeceraAutorizacion)
                .map(identidad -> {
                    if (!tienePermisoCitas.test(identidad)) {
                        return new IdentidadAutorizada(false, null, identidad.usuarioId());
                    }

                    String pacienteId = asociaciones
                            .pacienteIdDe(identidad.usuarioId())
                            .orElse(null);
                    return new IdentidadAutorizada(
                            pacienteId != null, pacienteId, identidad.usuarioId());
                });
    }

    private static Predicate<IdentidadAutenticada> comprobadorDePermiso(
            ServicioAutorizacionPermisos servicioPermisos) {
        Objects.requireNonNull(
                servicioPermisos, "servicioPermisos no puede ser nulo");
        return identidad -> servicioPermisos.tienePermiso(
                identidad.usuarioId(), Permiso.CONSULTAR_CITAS);
    }
}
