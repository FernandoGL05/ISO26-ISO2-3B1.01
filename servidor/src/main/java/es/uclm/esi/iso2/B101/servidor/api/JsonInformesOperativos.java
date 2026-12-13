package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.Cancelaciones;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.CancelacionesPorTipo;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.EsperaPorPrioridad;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.InformeOperativo;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.OcupacionAgendas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.OcupacionMedico;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.TiemposEspera;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiConsumer;

/** Serialización JSON del informe operativo (CU19). */
final class JsonInformesOperativos {
    private JsonInformesOperativos() {
    }

    static String serializar(InformeOperativo informe) {
        StringBuilder json = new StringBuilder("{")
                .append("\"desde\":").append(cadena(informe.desde().toString()))
                .append(",\"hasta\":").append(cadena(informe.hasta().toString()))
                .append(",\"ocupacionAgendas\":");
        ocupacion(json, informe.ocupacion());
        json.append(",\"tiemposEspera\":");
        esperas(json, informe.tiemposEspera());
        json.append(",\"cancelaciones\":");
        cancelaciones(json, informe.cancelaciones());
        return json.append('}').toString();
    }

    private static void ocupacion(StringBuilder json, OcupacionAgendas o) {
        json.append("{\"huecosLibres\":").append(o.huecosLibres())
                .append(",\"huecosOcupados\":").append(o.huecosOcupados())
                .append(",\"huecosBloqueados\":").append(o.huecosBloqueados())
                .append(",\"porcentajeOcupacion\":").append(numero(o.porcentajeOcupacion()))
                .append(",\"medicos\":");
        lista(json, o.medicos(), (j, m) -> medico(j, m));
        json.append('}');
    }

    private static void medico(StringBuilder json, OcupacionMedico m) {
        json.append("{\"medicoId\":").append(cadena(m.medicoId()))
                .append(",\"huecosLibres\":").append(m.huecosLibres())
                .append(",\"huecosOcupados\":").append(m.huecosOcupados())
                .append(",\"huecosBloqueados\":").append(m.huecosBloqueados())
                .append(",\"porcentajeOcupacion\":").append(numero(m.porcentajeOcupacion()))
                .append('}');
    }

    private static void esperas(StringBuilder json, TiemposEspera t) {
        json.append("{\"numeroEsperas\":").append(t.numeroEsperas())
                .append(",\"mediaDias\":").append(numero(t.mediaDias()))
                .append(",\"minimoDias\":").append(numero(t.minimoDias()))
                .append(",\"maximoDias\":").append(numero(t.maximoDias()))
                .append(",\"pendientes\":").append(t.pendientes())
                .append(",\"descartadas\":").append(t.descartadas())
                .append(",\"porPrioridad\":");
        lista(json, t.porPrioridad(), (j, p) -> prioridad(j, p));
        json.append('}');
    }

    private static void prioridad(StringBuilder json, EsperaPorPrioridad p) {
        json.append("{\"prioridad\":").append(cadena(p.prioridad().name()))
                .append(",\"numeroEsperas\":").append(p.numeroEsperas())
                .append(",\"mediaDias\":").append(numero(p.mediaDias()))
                .append('}');
    }

    private static void cancelaciones(StringBuilder json, Cancelaciones c) {
        json.append("{\"totalCitas\":").append(c.totalCitas())
                .append(",\"canceladas\":").append(c.canceladas())
                .append(",\"porcentajeCancelacion\":").append(numero(c.porcentajeCancelacion()))
                .append(",\"porTipoPrueba\":");
        lista(json, c.porTipoPrueba(), (j, t) -> tipo(j, t));
        json.append('}');
    }

    private static void tipo(StringBuilder json, CancelacionesPorTipo t) {
        json.append("{\"tipoPrueba\":").append(cadena(t.tipoPrueba()))
                .append(",\"totalCitas\":").append(t.totalCitas())
                .append(",\"canceladas\":").append(t.canceladas())
                .append(",\"porcentajeCancelacion\":").append(numero(t.porcentajeCancelacion()))
                .append('}');
    }

    private static <T> void lista(StringBuilder json, List<T> elementos, BiConsumer<StringBuilder, T> escritor) {
        json.append('[');
        for (int i = 0; i < elementos.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            escritor.accept(json, elementos.get(i));
        }
        json.append(']');
    }

    private static String numero(BigDecimal valor) {
        return valor == null ? "null" : valor.toPlainString();
    }

    static String cadena(String valor) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (c < 0x20) {
                        json.append(String.format("\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
                }
            }
        }
        return json.append('"').toString();
    }
}
