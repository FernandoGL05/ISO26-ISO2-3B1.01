package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import es.uclm.esi.iso2.B101.servidor.dominio.ProtocoloIntegracion;
import es.uclm.esi.iso2.B101.servidor.dominio.SistemaExterno;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Serialización JSON de las integraciones hospitalarias (CU26). */
final class JsonIntegraciones {
    private JsonIntegraciones() {
    }

    static SolicitudIntegracion parseCreacion(String json) {
        Map<String, String> campos = JsonUtil.parsearObjetoPlano(json);
        return new SolicitudIntegracion(
                obligatorio(campos, "nombre"),
                sistema(obligatorio(campos, "sistema")),
                protocolo(obligatorio(campos, "protocolo")),
                obligatorio(campos, "urlEndpoint"),
                entero(obligatorio(campos, "timeoutSegundos"), "timeoutSegundos"));
    }

    /** En la modificación no se admite cambiar el sistema: si llega, debe ser el mismo. */
    static SolicitudIntegracion parseModificacion(String json) {
        Map<String, String> campos = JsonUtil.parsearObjetoPlano(json);
        String sistema = campos.get("sistema");
        return new SolicitudIntegracion(
                obligatorio(campos, "nombre"),
                sistema == null || sistema.isBlank() ? null : sistema(sistema),
                protocolo(obligatorio(campos, "protocolo")),
                obligatorio(campos, "urlEndpoint"),
                entero(obligatorio(campos, "timeoutSegundos"), "timeoutSegundos"));
    }

    static SistemaExterno sistema(String valor) {
        try {
            return SistemaExterno.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Sistema externo no válido: " + valor);
        }
    }

    private static ProtocoloIntegracion protocolo(String valor) {
        try {
            return ProtocoloIntegracion.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Protocolo no válido: " + valor);
        }
    }

    private static int entero(String valor, String campo) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("El campo " + campo + " debe ser un número entero");
        }
    }

    private static String obligatorio(Map<String, String> campos, String clave) {
        String valor = campos.get(clave);
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El campo " + clave + " es obligatorio");
        }
        return valor;
    }

    static String integracion(IntegracionHospitalaria i) {
        return "{\"id\":" + comillas(i.getId())
                + ",\"nombre\":" + comillas(i.getNombre())
                + ",\"sistema\":" + comillas(i.getSistema().name())
                + ",\"protocolo\":" + comillas(i.getProtocolo().name())
                + ",\"urlEndpoint\":" + comillas(i.getUrlEndpoint())
                + ",\"timeoutSegundos\":" + i.getTimeoutSegundos()
                + ",\"activa\":" + i.isActiva()
                + ",\"version\":" + i.getVersion()
                + ",\"actualizadaPor\":" + comillas(i.getActualizadaPor())
                + ",\"fechaActualizacion\":" + comillas(i.getFechaActualizacion().toString())
                + "}";
    }

    static String lista(List<IntegracionHospitalaria> integraciones) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < integraciones.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(integracion(integraciones.get(i)));
        }
        return sb.append(']').toString();
    }

    static String error(String mensaje) {
        return "{\"error\":" + comillas(mensaje == null ? "Error interno" : mensaje) + "}";
    }

    static String comillas(String texto) {
        return JsonAgendasDiarias.comillas(texto);
    }

    record SolicitudIntegracion(
            String nombre,
            SistemaExterno sistema,
            ProtocoloIntegracion protocolo,
            String urlEndpoint,
            int timeoutSegundos) {
    }
}
