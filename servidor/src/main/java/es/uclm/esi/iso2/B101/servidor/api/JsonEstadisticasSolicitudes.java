package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasSolicitudes.EstadisticasSolicitudes;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasSolicitudes.UsoRecursos;
import java.util.List;

final class JsonEstadisticasSolicitudes {
    private JsonEstadisticasSolicitudes() {
    }

    static String serializar(EstadisticasSolicitudes estadisticas) {
        StringBuilder json = new StringBuilder("{\"tiemposEspera\":{")
                .append("\"numeroEsperas\":").append(estadisticas.numeroEsperas())
                .append(",\"minimo\":").append(numeroONull(estadisticas.minimo()))
                .append(",\"media\":").append(numeroONull(estadisticas.media()))
                .append(",\"maximo\":").append(numeroONull(estadisticas.maximo()))
                .append("},\"usoRecursos\":");
        serializarUsoRecursos(json, estadisticas.usoRecursos());
        json.append(",\"adherenciaSeguimiento\":{")
                .append("\"totalNecesidades\":").append(estadisticas.totalNecesidades())
                .append(",\"necesidadesProgramadas\":")
                .append(estadisticas.necesidadesProgramadas())
                .append(",\"porcentaje\":")
                .append(numeroONull(estadisticas.porcentajeAdherencia()))
                .append("}}");
        return json.toString();
    }

    private static void serializarUsoRecursos(StringBuilder json, List<UsoRecursos> usoRecursos) {
        json.append('[');
        for (int indice = 0; indice < usoRecursos.size(); indice++) {
            if (indice > 0) {
                json.append(',');
            }
            UsoRecursos uso = usoRecursos.get(indice);
            json.append("{\"tipoPrueba\":").append(cadena(uso.tipoPrueba()))
                    .append(",\"numeroSolicitudes\":").append(uso.numeroSolicitudes())
                    .append(",\"minutosEstimados\":").append(numeroONull(uso.minutosEstimados()))
                    .append(",\"salaRequerida\":").append(cadenaONull(uso.salaRequerida()))
                    .append(",\"equipoRequerido\":").append(cadenaONull(uso.equipoRequerido()))
                    .append('}');
        }
        json.append(']');
    }

    private static String numeroONull(Number valor) {
        return valor == null ? "null" : valor.toString();
    }

    private static String cadenaONull(String valor) {
        return valor == null ? "null" : cadena(valor);
    }

    private static String cadena(String valor) {
        StringBuilder json = new StringBuilder("\"");
        for (int indice = 0; indice < valor.length(); indice++) {
            char caracter = valor.charAt(indice);
            switch (caracter) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (caracter < 0x20 || Character.isSurrogate(caracter)) {
                        json.append("\\u")
                                .append("0123456789abcdef".charAt((caracter >>> 12) & 0x0f))
                                .append("0123456789abcdef".charAt((caracter >>> 8) & 0x0f))
                                .append("0123456789abcdef".charAt((caracter >>> 4) & 0x0f))
                                .append("0123456789abcdef".charAt(caracter & 0x0f));
                    } else {
                        json.append(caracter);
                    }
                }
            }
        }
        return json.append('"').toString();
    }
}
