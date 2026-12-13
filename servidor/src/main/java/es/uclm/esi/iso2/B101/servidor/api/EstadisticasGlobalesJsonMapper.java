package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadisticasGlobales;
import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoResultadoFiltro;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Serialización y deserialización JSON para estadísticas globales y reportes de uso (CU27).
 */
final class EstadisticasGlobalesJsonMapper {
    private EstadisticasGlobalesJsonMapper() {
    }

    static SolicitudReporteUso parseSolicitudReporte(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("El cuerpo de la petición es obligatorio");
        }
        String texto = json.trim();
        if (!texto.startsWith("{") || !texto.endsWith("}")) {
            throw new IllegalArgumentException("JSON inválido");
        }
        Map<String, String> campos = JsonUtil.parsearObjetoPlano(texto);
        String resultadoCrudo = campos.get("resultadoFiltro");
        TipoResultadoFiltro resultado = (resultadoCrudo == null || resultadoCrudo.isBlank())
                ? TipoResultadoFiltro.TODOS
                : parseResultado(resultadoCrudo);
        return new SolicitudReporteUso(
                obligatorio(campos, "titulo"),
                parseFecha(obligatorio(campos, "fechaDesde"), "fechaDesde"),
                parseFecha(obligatorio(campos, "fechaHasta"), "fechaHasta"),
                campos.get("tipoRecursoFiltro"),
                campos.get("operacionFiltro"),
                resultado);
    }

    static String estadisticas(EstadisticasGlobales e) {
        return "{\"generadoEn\":" + comillas(e.generadoEn().toString())
                + ",\"totalUsuarios\":" + e.totalUsuarios()
                + ",\"usuariosActivos\":" + e.usuariosActivos()
                + ",\"usuariosPorRol\":" + mapaEnteros(e.usuariosPorRol())
                + ",\"totalPacientes\":" + e.totalPacientes()
                + ",\"pacientesActivos\":" + e.pacientesActivos()
                + ",\"totalCitas\":" + e.totalCitas()
                + ",\"citasPorEstado\":" + mapaEnteros(e.citasPorEstado())
                + ",\"totalTiposPrueba\":" + e.totalTiposPrueba()
                + ",\"tiposPruebaActivos\":" + e.tiposPruebaActivos()
                + ",\"totalProtocolos\":" + e.totalProtocolos()
                + ",\"protocolosActivos\":" + e.protocolosActivos()
                + ",\"totalHorarios\":" + e.totalHorarios()
                + ",\"horariosActivos\":" + e.horariosActivos()
                + ",\"entradasListaEsperaPendientes\":" + e.entradasListaEsperaPendientes()
                + ",\"totalIntegraciones\":" + e.totalIntegraciones()
                + ",\"integracionesActivas\":" + e.integracionesActivas()
                + ",\"totalEventosAuditoria\":" + e.totalEventosAuditoria()
                + ",\"eventosExitosos\":" + e.eventosExitosos()
                + ",\"eventosDenegados\":" + e.eventosDenegados()
                + ",\"eventosPorOperacion\":" + mapaEnteros(e.eventosPorOperacion())
                + ",\"eventosPorTipoRecurso\":" + mapaEnteros(e.eventosPorTipoRecurso())
                + "}";
    }

    static String reporte(ReporteUso r) {
        return "{\"id\":" + comillas(r.getId())
                + ",\"titulo\":" + comillas(r.getTitulo())
                + ",\"fechaDesde\":" + comillas(r.getFechaDesde().toString())
                + ",\"fechaHasta\":" + comillas(r.getFechaHasta().toString())
                + ",\"tipoRecursoFiltro\":" + textoNullable(r.getTipoRecursoFiltro())
                + ",\"operacionFiltro\":" + textoNullable(r.getOperacionFiltro())
                + ",\"resultadoFiltro\":" + comillas(r.getResultadoFiltro().name())
                + ",\"generadoEn\":" + comillas(r.getGeneradoEn().toString())
                + ",\"generadoPor\":" + comillas(r.getGeneradoPor())
                + ",\"totalEventos\":" + r.getTotalEventos()
                + ",\"eventosExitosos\":" + r.getEventosExitosos()
                + ",\"eventosDenegados\":" + r.getEventosDenegados()
                + ",\"usuariosUnicos\":" + r.getUsuariosUnicos()
                + ",\"eventosPorOperacion\":" + mapaEnteros(r.getEventosPorOperacion())
                + ",\"eventosPorTipoRecurso\":" + mapaEnteros(r.getEventosPorTipoRecurso())
                + "}";
    }

    static String listaReportes(List<ReporteUso> reportes) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < reportes.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(reporte(reportes.get(i)));
        }
        return sb.append(']').toString();
    }

    static String error(String mensaje) {
        return "{\"error\":" + comillas(mensaje == null ? "Error interno" : mensaje) + "}";
    }

    private static String mapaEnteros(Map<String, Integer> mapa) {
        StringBuilder sb = new StringBuilder("{");
        boolean primero = true;
        for (Map.Entry<String, Integer> entry : mapa.entrySet()) {
            if (!primero) {
                sb.append(',');
            }
            primero = false;
            sb.append(comillas(entry.getKey())).append(':').append(entry.getValue());
        }
        return sb.append('}').toString();
    }

    private static String textoNullable(String valor) {
        return valor == null ? "null" : comillas(valor);
    }

    private static String comillas(String texto) {
        return JsonAgendasDiarias.comillas(texto);
    }

    private static String obligatorio(Map<String, String> campos, String clave) {
        String valor = campos.get(clave);
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El campo " + clave + " es obligatorio");
        }
        return valor;
    }

    private static LocalDate parseFecha(String valor, String campo) {
        try {
            return LocalDate.parse(valor.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(
                    "Formato de fecha inválido en " + campo + " (AAAA-MM-DD): " + valor);
        }
    }

    private static TipoResultadoFiltro parseResultado(String valor) {
        try {
            return TipoResultadoFiltro.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("resultadoFiltro no válido: " + valor);
        }
    }

    record SolicitudReporteUso(
            String titulo,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tipoRecursoFiltro,
            String operacionFiltro,
            TipoResultadoFiltro resultadoFiltro) {
    }
}
