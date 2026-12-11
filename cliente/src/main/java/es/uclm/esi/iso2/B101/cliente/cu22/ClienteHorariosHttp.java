package es.uclm.esi.iso2.B101.cliente.cu22;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Cliente HTTP para la configuración y consulta de horarios operativos (CU22).
 */
public final class ClienteHorariosHttp implements AutoCloseable {
    private final URI baseUri;
    private final HttpClient httpClient;
    private volatile String token;

    public ClienteHorariosHttp(URI baseUri) {
        this(baseUri, HttpClient.newHttpClient());
    }

    ClienteHorariosHttp(URI baseUri, HttpClient httpClient) {
        this.baseUri = Objects.requireNonNull(baseUri, "baseUri no puede ser nulo");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient no puede ser nulo");
    }

    public ClienteHorariosHttp conToken(String token) {
        this.token = token;
        return this;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public HorarioCliente crearHorario(
            String id,
            String tipoRecurso,
            String recursoId,
            String diaSemana,
            String horaInicio,
            String horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        String cuerpo = construirJsonConfiguracion(
                id,
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);
        HttpResponse<String> resp = enviar("POST", "/api/horarios", cuerpo);
        asegurarEstado(resp, 201);
        return parseHorario(resp.body());
    }

    public HorarioCliente actualizarHorario(
            String id,
            String tipoRecurso,
            String recursoId,
            String diaSemana,
            String horaInicio,
            String horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        String ruta = "/api/horarios/" + codificarRuta(id);
        String cuerpo = construirJsonConfiguracion(
                id,
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);
        HttpResponse<String> resp = enviar("PUT", ruta, cuerpo);
        asegurarEstado(resp, 200);
        return parseHorario(resp.body());
    }

    public HorarioCliente cambiarEstado(String id, boolean activo) {
        String ruta = "/api/horarios/" + codificarRuta(id) + "/estado";
        HttpResponse<String> resp = enviar("PATCH", ruta, "{\"activo\":" + activo + "}");
        asegurarEstado(resp, 200);
        return parseHorario(resp.body());
    }

    public HorarioCliente consultarHorario(String id) {
        String ruta = "/api/horarios/" + codificarRuta(id);
        HttpResponse<String> resp = enviar("GET", ruta, null);
        asegurarEstado(resp, 200);
        return parseHorario(resp.body());
    }

    public List<HorarioCliente> listarHorarios(
            String tipoRecurso,
            String recursoId,
            Boolean soloActivos) {
        StringBuilder ruta = new StringBuilder("/api/horarios");
        List<String> query = new ArrayList<>();
        if (tipoRecurso != null && !tipoRecurso.isBlank()) {
            query.add("tipoRecurso=" + codificarQuery(tipoRecurso.trim()));
        }
        if (recursoId != null && !recursoId.isBlank()) {
            query.add("recursoId=" + codificarQuery(recursoId.trim()));
        }
        if (soloActivos != null) {
            query.add("soloActivos=" + soloActivos);
        }
        if (!query.isEmpty()) {
            ruta.append('?').append(String.join("&", query));
        }
        HttpResponse<String> resp = enviar("GET", ruta.toString(), null);
        asegurarEstado(resp, 200);
        return parseLista(resp.body());
    }

    public void eliminarHorario(String id) {
        String ruta = "/api/horarios/" + codificarRuta(id);
        HttpResponse<String> resp = enviar("DELETE", ruta, null);
        asegurarEstado(resp, 204);
    }

    @Override
    public void close() {
        // HttpClient en Java 21 no requiere cierre explícito obligatorio en todas las plataformas.
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(baseUri.resolve(ruta));
        String t = this.token;
        if (t != null && !t.isBlank()) {
            builder.header("Authorization", "Bearer " + t);
        }
        if (cuerpo != null) {
            builder.header("Content-Type", "application/json; charset=UTF-8");
            builder.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        } else {
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        }
        try {
            return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ErrorHorariosClienteException(0, "Petición interrumpida");
        } catch (IOException ex) {
            throw new ErrorHorariosClienteException(0, "Error de comunicación HTTP: " + ex.getMessage());
        }
    }

    private static void asegurarEstado(HttpResponse<String> resp, int esperado) {
        if (resp.statusCode() != esperado) {
            throw new ErrorHorariosClienteException(resp.statusCode(), extraerError(resp.body()));
        }
    }

    private static String extraerError(String body) {
        if (body == null || body.isBlank()) {
            return "Sin detalle";
        }
        try {
            Map<String, Object> obj = new Parser(body).leerObjeto();
            Object msg = obj.get("error");
            return msg == null ? body : msg.toString();
        } catch (RuntimeException ex) {
            return body;
        }
    }

    private static String construirJsonConfiguracion(
            String id,
            String tipoRecurso,
            String recursoId,
            String diaSemana,
            String horaInicio,
            String horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        return "{\"id\":" + comillas(noNulo(id))
                + ",\"tipoRecurso\":" + comillas(noNulo(tipoRecurso))
                + ",\"recursoId\":" + comillas(noNulo(recursoId))
                + ",\"diaSemana\":" + comillas(noNulo(diaSemana))
                + ",\"horaInicio\":" + comillas(noNulo(horaInicio))
                + ",\"horaFin\":" + comillas(noNulo(horaFin))
                + ",\"duracionHuecoMinutos\":" + duracionHuecoMinutos
                + ",\"activo\":" + activo
                + ",\"observaciones\":" + comillas(observaciones == null ? "" : observaciones)
                + "}";
    }

    private static String noNulo(String s) {
        return s == null ? "" : s;
    }

    private static String codificarRuta(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("id no puede ser nulo ni estar vacío");
        }
        return URLEncoder.encode(valor.trim(), StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String codificarQuery(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    private static HorarioCliente parseHorario(String json) {
        return aHorario(new Parser(json).leerObjeto());
    }

    @SuppressWarnings("unchecked")
    private static List<HorarioCliente> parseLista(String json) {
        Map<String, Object> raiz = new Parser(json).leerObjeto();
        Object listaObj = raiz.get("horarios");
        if (!(listaObj instanceof List<?> elementos)) {
            throw new IllegalStateException("Respuesta JSON inválida: falta horarios");
        }
        List<HorarioCliente> salida = new ArrayList<>();
        for (Object item : elementos) {
            if (item instanceof Map<?, ?> mapa) {
                salida.add(aHorario((Map<String, Object>) mapa));
            }
        }
        return List.copyOf(salida);
    }

    private static HorarioCliente aHorario(Map<String, Object> m) {
        return new HorarioCliente(
                String.valueOf(m.get("id")),
                String.valueOf(m.get("tipoRecurso")),
                String.valueOf(m.get("recursoId")),
                String.valueOf(m.get("diaSemana")),
                String.valueOf(m.get("horaInicio")),
                String.valueOf(m.get("horaFin")),
                ((Number) m.get("duracionHuecoMinutos")).intValue(),
                Boolean.TRUE.equals(m.get("activo")),
                m.get("observaciones") == null ? "" : String.valueOf(m.get("observaciones")));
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

    public record HorarioCliente(
            String id,
            String tipoRecurso,
            String recursoId,
            String diaSemana,
            String horaInicio,
            String horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
    }

    public static final class ErrorHorariosClienteException extends RuntimeException {
        private final int statusCode;

        public ErrorHorariosClienteException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }

    private static final class Parser {
        private final String entrada;
        private int pos;

        Parser(String entrada) {
            this.entrada = entrada;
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
                mapa.put(clave, leerValor());
                saltarEspacios();
                if (mirar(',')) {
                    pos++;
                } else if (mirar('}')) {
                    pos++;
                    return mapa;
                } else {
                    throw new IllegalArgumentException("JSON inválido en posición " + pos);
                }
            }
        }

        private List<Object> leerArray() {
            esperar('[');
            List<Object> lista = new ArrayList<>();
            saltarEspacios();
            if (mirar(']')) {
                pos++;
                return lista;
            }
            while (true) {
                saltarEspacios();
                lista.add(leerValor());
                saltarEspacios();
                if (mirar(',')) {
                    pos++;
                } else if (mirar(']')) {
                    pos++;
                    return lista;
                } else {
                    throw new IllegalArgumentException("Array JSON inválido en posición " + pos);
                }
            }
        }

        private Object leerValor() {
            saltarEspacios();
            char c = entrada.charAt(pos);
            if (c == '"') {
                return leerCadena();
            }
            if (c == '{') {
                return leerObjeto();
            }
            if (c == '[') {
                return leerArray();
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
            throw new IllegalArgumentException("Valor JSON inválido en posición " + pos);
        }

        private String leerCadena() {
            esperar('"');
            StringBuilder sb = new StringBuilder();
            while (pos < entrada.length()) {
                char c = entrada.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    char esc = entrada.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            sb.append((char) Integer.parseInt(entrada.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Escape inválido: " + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Cadena sin cerrar");
        }

        private Number leerNumero() {
            int inicio = pos;
            if (entrada.charAt(pos) == '-') {
                pos++;
            }
            while (pos < entrada.length() && Character.isDigit(entrada.charAt(pos))) {
                pos++;
            }
            return Long.parseLong(entrada.substring(inicio, pos));
        }

        private void saltarEspacios() {
            while (pos < entrada.length() && Character.isWhitespace(entrada.charAt(pos))) {
                pos++;
            }
        }

        private void esperar(char esperado) {
            if (pos >= entrada.length() || entrada.charAt(pos) != esperado) {
                throw new IllegalArgumentException("Se esperaba " + esperado + " en posición " + pos);
            }
            pos++;
        }

        private boolean mirar(char c) {
            return pos < entrada.length() && entrada.charAt(pos) == c;
        }
    }
}
