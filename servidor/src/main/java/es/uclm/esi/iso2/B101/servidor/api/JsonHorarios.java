package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Utilidad de serialización y deserialización JSON para los recursos de CU22.
 */
final class JsonHorarios {
    private JsonHorarios() {
    }

    static ConfiguracionHorarioRequest parseConfiguracion(String json, String idEnRuta) {
        Map<String, Object> campos = parseObjeto(json);
        String id = idEnRuta != null ? idEnRuta : textoObligatorio(campos, "id");
        TipoRecursoHorario tipoRecurso =
                TipoRecursoHorario.desdeTexto(textoObligatorio(campos, "tipoRecurso"));
        String recursoId = textoObligatorio(campos, "recursoId");
        DayOfWeek diaSemana = parseDiaSemana(textoObligatorio(campos, "diaSemana"));
        LocalTime horaInicio = parseHora(textoObligatorio(campos, "horaInicio"), "horaInicio");
        LocalTime horaFin = parseHora(textoObligatorio(campos, "horaFin"), "horaFin");
        int duracionHuecoMinutos = enteroObligatorio(campos, "duracionHuecoMinutos");
        boolean activo = booleanoOpcional(campos, "activo", true);
        String observaciones = textoOpcional(campos, "observaciones");
        return new ConfiguracionHorarioRequest(
                id,
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);
    }

    static boolean parseEstado(String json) {
        Map<String, Object> campos = parseObjeto(json);
        Object valor = campos.get("activo");
        if (!(valor instanceof Boolean booleano)) {
            throw new IllegalArgumentException("El campo booleano activo es obligatorio");
        }
        return booleano;
    }

    static String aJson(HorarioOperativo horario) {
        return "{\"id\":" + comillas(horario.getId())
                + ",\"tipoRecurso\":" + comillas(horario.getTipoRecurso().name())
                + ",\"recursoId\":" + comillas(horario.getRecursoId())
                + ",\"diaSemana\":" + comillas(horario.getDiaSemana().name())
                + ",\"horaInicio\":" + comillas(horario.getHoraInicio().toString())
                + ",\"horaFin\":" + comillas(horario.getHoraFin().toString())
                + ",\"duracionHuecoMinutos\":" + horario.getDuracionHuecoMinutos()
                + ",\"activo\":" + horario.isActivo()
                + ",\"observaciones\":" + comillas(horario.getObservaciones())
                + "}";
    }

    static String aJsonLista(List<HorarioOperativo> horarios) {
        StringBuilder sb = new StringBuilder("{\"horarios\":[");
        for (int i = 0; i < horarios.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(aJson(horarios.get(i)));
        }
        sb.append("]}");
        return sb.toString();
    }

    static String errorJson(String mensaje) {
        return "{\"error\":" + comillas(mensaje == null ? "Error interno" : mensaje) + "}";
    }

    private static DayOfWeek parseDiaSemana(String valor) {
        try {
            return DayOfWeek.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("diaSemana no válido: " + valor);
        }
    }

    private static LocalTime parseHora(String valor, String campo) {
        try {
            return LocalTime.parse(valor.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Formato de hora inválido en " + campo + ": " + valor);
        }
    }

    private static String textoObligatorio(Map<String, Object> campos, String clave) {
        Object valor = campos.get(clave);
        if (!(valor instanceof String texto) || texto.isBlank()) {
            throw new IllegalArgumentException("El campo " + clave + " es obligatorio");
        }
        return texto.trim();
    }

    private static String textoOpcional(Map<String, Object> campos, String clave) {
        Object valor = campos.get(clave);
        if (valor == null) {
            return "";
        }
        if (!(valor instanceof String texto)) {
            throw new IllegalArgumentException("El campo " + clave + " debe ser texto");
        }
        return texto.trim();
    }

    private static int enteroObligatorio(Map<String, Object> campos, String clave) {
        Object valor = campos.get(clave);
        if (!(valor instanceof Number numero)) {
            throw new IllegalArgumentException("El campo entero " + clave + " es obligatorio");
        }
        double d = numero.doubleValue();
        if (d != Math.rint(d)) {
            throw new IllegalArgumentException("El campo " + clave + " debe ser un número entero");
        }
        return numero.intValue();
    }

    private static boolean booleanoOpcional(
            Map<String, Object> campos,
            String clave,
            boolean defecto) {
        Object valor = campos.get(clave);
        if (valor == null) {
            return defecto;
        }
        if (!(valor instanceof Boolean booleano)) {
            throw new IllegalArgumentException("El campo " + clave + " debe ser booleano");
        }
        return booleano;
    }

    private static Map<String, Object> parseObjeto(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("El cuerpo JSON no puede estar vacío");
        }
        Parser parser = new Parser(json);
        Map<String, Object> objeto = parser.leerObjeto();
        parser.saltarEspacios();
        if (!parser.fin()) {
            throw new IllegalArgumentException("JSON inválido tras el cierre del objeto");
        }
        return objeto;
    }

    private static String comillas(String texto) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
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
        sb.append('"');
        return sb.toString();
    }

    record ConfiguracionHorarioRequest(
            String id,
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
    }

    private static final class Parser {
        private final String entrada;
        private int pos;

        Parser(String entrada) {
            this.entrada = entrada;
        }

        boolean fin() {
            return pos >= entrada.length();
        }

        void saltarEspacios() {
            while (pos < entrada.length() && Character.isWhitespace(entrada.charAt(pos))) {
                pos++;
            }
        }

        Map<String, Object> leerObjeto() {
            saltarEspacios();
            esperar('{');
            Map<String, Object> mapa = new LinkedHashMap<>();
            saltarEspacios();
            if (mirar('}')) {
                pos++;
                return mapa;
            }
            while (true) {
                saltarEspacios();
                String clave = leerCadena();
                saltarEspacios();
                esperar(':');
                saltarEspacios();
                Object valor = leerValor();
                mapa.put(clave, valor);
                saltarEspacios();
                if (mirar(',')) {
                    pos++;
                } else if (mirar('}')) {
                    pos++;
                    return mapa;
                } else {
                    throw new IllegalArgumentException("JSON mal formado en posición " + pos);
                }
            }
        }

        private Object leerValor() {
            if (fin()) {
                throw new IllegalArgumentException("JSON incompleto");
            }
            char c = entrada.charAt(pos);
            if (c == '"') {
                return leerCadena();
            }
            if (c == 't' && entrada.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (c == 'f' && entrada.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            if (c == 'n' && entrada.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            if (c == '-' || Character.isDigit(c)) {
                return leerNumero();
            }
            throw new IllegalArgumentException("Valor JSON no soportado en posición " + pos);
        }

        private String leerCadena() {
            esperar('"');
            StringBuilder sb = new StringBuilder();
            while (!fin()) {
                char c = entrada.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (fin()) {
                        throw new IllegalArgumentException("Escape JSON incompleto");
                    }
                    char esc = entrada.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > entrada.length()) {
                                throw new IllegalArgumentException("Secuencia unicode inválida");
                            }
                            sb.append((char) Integer.parseInt(entrada.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Escape JSON inválido: \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Cadena JSON sin cerrar");
        }

        private Number leerNumero() {
            int inicio = pos;
            if (entrada.charAt(pos) == '-') {
                pos++;
            }
            while (!fin() && Character.isDigit(entrada.charAt(pos))) {
                pos++;
            }
            boolean decimal = false;
            if (!fin() && entrada.charAt(pos) == '.') {
                decimal = true;
                pos++;
                while (!fin() && Character.isDigit(entrada.charAt(pos))) {
                    pos++;
                }
            }
            String token = entrada.substring(inicio, pos);
            try {
                return decimal ? Double.parseDouble(token) : Long.parseLong(token);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Número JSON inválido: " + token);
            }
        }

        private void esperar(char esperado) {
            if (fin() || entrada.charAt(pos) != esperado) {
                throw new IllegalArgumentException("Se esperaba '" + esperado + "' en posición " + pos);
            }
            pos++;
        }

        private boolean mirar(char c) {
            return !fin() && entrada.charAt(pos) == c;
        }
    }
}
