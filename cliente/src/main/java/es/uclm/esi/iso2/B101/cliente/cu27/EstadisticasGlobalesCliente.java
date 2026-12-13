package es.uclm.esi.iso2.B101.cliente.cu27;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Modelo cliente con las estadísticas globales del sistema (CU27 / RF27).
 */
public record EstadisticasGlobalesCliente(
        String generadoEn,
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

    public EstadisticasGlobalesCliente {
        Objects.requireNonNull(generadoEn, "generadoEn no puede ser nulo");
        usuariosPorRol = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(usuariosPorRol, "usuariosPorRol no puede ser nulo")));
        citasPorEstado = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(citasPorEstado, "citasPorEstado no puede ser nulo")));
        eventosPorOperacion = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(eventosPorOperacion, "eventosPorOperacion no puede ser nulo")));
        eventosPorTipoRecurso = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(eventosPorTipoRecurso, "eventosPorTipoRecurso no puede ser nulo")));
    }
}
