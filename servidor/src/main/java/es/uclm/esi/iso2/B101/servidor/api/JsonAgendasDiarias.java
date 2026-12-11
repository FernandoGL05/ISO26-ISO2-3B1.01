package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoHuecoAgenda;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias.AgendaDiaria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias.HuecoAgendaDiaria;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;

/**
 * Serialización JSON de las agendas diarias y sus bloqueos (CU17).
 */
final class JsonAgendasDiarias {
    private JsonAgendasDiarias() {
    }

    static SolicitudBloqueo parseBloqueo(String json) {
        Map<String, String> campos = JsonUtil.parsearObjetoPlano(json);
        return new SolicitudBloqueo(
                obligatorio(campos, "medicoId"),
                fecha(obligatorio(campos, "fecha")),
                hora(obligatorio(campos, "horaInicio"), "horaInicio"),
                hora(obligatorio(campos, "horaFin"), "horaFin"),
                obligatorio(campos, "motivo"));
    }

    static LocalDate fecha(String valor) {
        try {
            return LocalDate.parse(valor.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Formato de fecha inválido (AAAA-MM-DD): " + valor);
        }
    }

    private static LocalTime hora(String valor, String campo) {
        try {
            return LocalTime.parse(valor.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Formato de hora inválido en " + campo + ": " + valor);
        }
    }

    private static String obligatorio(Map<String, String> campos, String clave) {
        String valor = campos.get(clave);
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El campo " + clave + " es obligatorio");
        }
        return valor;
    }

    static String agenda(AgendaDiaria agenda) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"medicoId\":").append(comillas(agenda.medicoId()))
                .append(",\"fecha\":").append(comillas(agenda.fecha().toString()))
                .append(",\"totalHuecos\":").append(agenda.huecos().size())
                .append(",\"libres\":").append(agenda.contar(EstadoHuecoAgenda.LIBRE))
                .append(",\"ocupados\":").append(agenda.contar(EstadoHuecoAgenda.OCUPADO))
                .append(",\"bloqueados\":").append(agenda.contar(EstadoHuecoAgenda.BLOQUEADO))
                .append(",\"huecos\":[");
        for (int i = 0; i < agenda.huecos().size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(hueco(agenda.huecos().get(i)));
        }
        return sb.append("]}").toString();
    }

    private static String hueco(HuecoAgendaDiaria hueco) {
        return "{\"horaInicio\":" + comillas(hueco.horaInicio().toString())
                + ",\"horaFin\":" + comillas(hueco.horaFin().toString())
                + ",\"estado\":" + comillas(hueco.estado().name())
                + ",\"citaId\":" + comillas(hueco.citaId())
                + ",\"pacienteId\":" + comillas(hueco.pacienteId())
                + ",\"bloqueoId\":" + comillas(hueco.bloqueoId())
                + ",\"motivoBloqueo\":" + comillas(hueco.motivoBloqueo())
                + "}";
    }

    static String bloqueo(BloqueoAgenda bloqueo) {
        return "{\"id\":" + comillas(bloqueo.getId())
                + ",\"medicoId\":" + comillas(bloqueo.getMedicoId())
                + ",\"fecha\":" + comillas(bloqueo.getFecha().toString())
                + ",\"horaInicio\":" + comillas(bloqueo.getHoraInicio().toString())
                + ",\"horaFin\":" + comillas(bloqueo.getHoraFin().toString())
                + ",\"motivo\":" + comillas(bloqueo.getMotivo())
                + ",\"activo\":" + bloqueo.isActivo()
                + ",\"creadoPor\":" + comillas(bloqueo.getCreadoPor())
                + "}";
    }

    static String error(String mensaje) {
        return "{\"error\":" + comillas(mensaje == null ? "Error interno" : mensaje) + "}";
    }

    static String comillas(String texto) {
        String valor = texto == null ? "" : texto;
        StringBuilder sb = new StringBuilder("\"");
        for (char c : valor.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    record SolicitudBloqueo(
            String medicoId, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, String motivo) {
    }
}
