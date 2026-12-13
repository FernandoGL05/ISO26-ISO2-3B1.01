package es.uclm.esi.iso2.B101.servidor.dominio;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Instantánea agregada de las estadísticas globales del sistema (CU27 / RF27).
 */
public record EstadisticasGlobales(
        Instant generadoEn,
        int totalUsuarios,
        int usuariosActivos,
        Map<String, Integer> usuariosPorRol,
        int totalPacientes,
        int pacientesActivos,
        int totalCitas,
        Map<String, Integer> citasPorEstado,
        int totalTiposPrueba,
        int tiposPruebaActivos,
        int totalProtocolos,
        int protocolosActivos,
        int totalHorarios,
        int horariosActivos,
        int entradasListaEsperaPendientes,
        int totalIntegraciones,
        int integracionesActivas,
        int totalEventosAuditoria,
        int eventosExitosos,
        int eventosDenegados,
        Map<String, Integer> eventosPorOperacion,
        Map<String, Integer> eventosPorTipoRecurso) {

    public EstadisticasGlobales {
        Objects.requireNonNull(generadoEn, "generadoEn no puede ser nulo");
        validarNoNegativo(totalUsuarios, "totalUsuarios");
        validarNoNegativo(usuariosActivos, "usuariosActivos");
        validarNoNegativo(totalPacientes, "totalPacientes");
        validarNoNegativo(pacientesActivos, "pacientesActivos");
        validarNoNegativo(totalCitas, "totalCitas");
        validarNoNegativo(totalTiposPrueba, "totalTiposPrueba");
        validarNoNegativo(tiposPruebaActivos, "tiposPruebaActivos");
        validarNoNegativo(totalProtocolos, "totalProtocolos");
        validarNoNegativo(protocolosActivos, "protocolosActivos");
        validarNoNegativo(totalHorarios, "totalHorarios");
        validarNoNegativo(horariosActivos, "horariosActivos");
        validarNoNegativo(entradasListaEsperaPendientes, "entradasListaEsperaPendientes");
        validarNoNegativo(totalIntegraciones, "totalIntegraciones");
        validarNoNegativo(integracionesActivas, "integracionesActivas");
        validarNoNegativo(totalEventosAuditoria, "totalEventosAuditoria");
        validarNoNegativo(eventosExitosos, "eventosExitosos");
        validarNoNegativo(eventosDenegados, "eventosDenegados");
        usuariosPorRol = copiarMapa(usuariosPorRol, "usuariosPorRol");
        citasPorEstado = copiarMapa(citasPorEstado, "citasPorEstado");
        eventosPorOperacion = copiarMapa(eventosPorOperacion, "eventosPorOperacion");
        eventosPorTipoRecurso = copiarMapa(eventosPorTipoRecurso, "eventosPorTipoRecurso");
    }

    private static void validarNoNegativo(int valor, String campo) {
        if (valor < 0) {
            throw new IllegalArgumentException(campo + " no puede ser negativo");
        }
    }

    private static Map<String, Integer> copiarMapa(Map<String, Integer> origen, String campo) {
        Objects.requireNonNull(origen, campo + " no puede ser nulo");
        return Collections.unmodifiableMap(new LinkedHashMap<>(origen));
    }
}
