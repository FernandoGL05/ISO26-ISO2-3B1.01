package es.uclm.esi.iso2.B101.cliente.cu17;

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
import java.util.Map;
import java.util.Objects;

/**
 * Cliente HTTP de Admisión para la gestión de agendas diarias (CU17).
 */
public final class ClienteAgendasDiariasHttp implements AutoCloseable {
    private static final String RUTA_BASE = "/api/agendas/diarias";

    private final URI baseUri;
    private final HttpClient httpClient;
    private volatile String token;

    public ClienteAgendasDiariasHttp(URI baseUri) {
        this(baseUri, HttpClient.newHttpClient());
    }

    ClienteAgendasDiariasHttp(URI baseUri, HttpClient httpClient) {
        this.baseUri = Objects.requireNonNull(baseUri, "baseUri no puede ser nulo");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient no puede ser nulo");
    }

    public ClienteAgendasDiariasHttp conToken(String token) {
        this.token = token;
        return this;
    }

    /** Consulta la agenda del médico para una fecha (AAAA-MM-DD). */
    public AgendaCliente consultarAgenda(String medicoId, String fecha) {
        String ruta = RUTA_BASE + "?medicoId=" + codificar(medicoId) + "&fecha=" + codificar(fecha);
        HttpResponse<String> respuesta = enviar("GET", ruta, null);
        exigir(respuesta, 200);
        return aAgenda(new LectorJson(respuesta.body()).leerObjeto());
    }

    /** Bloquea la franja [horaInicio, horaFin) de la agenda del médico. */
    public BloqueoCliente bloquearFranja(
            String medicoId, String fecha, String horaInicio, String horaFin, String motivo) {
        String cuerpo = "{\"medicoId\":" + comillas(medicoId)
                + ",\"fecha\":" + comillas(fecha)
                + ",\"horaInicio\":" + comillas(horaInicio)
                + ",\"horaFin\":" + comillas(horaFin)
                + ",\"motivo\":" + comillas(motivo)
                + "}";
        HttpResponse<String> respuesta = enviar("POST", RUTA_BASE + "/bloqueos", cuerpo);
        exigir(respuesta, 201);
        return aBloqueo(new LectorJson(respuesta.body()).leerObjeto());
    }

    public BloqueoCliente consultarBloqueo(String bloqueoId) {
        HttpResponse<String> respuesta = enviar("GET", RUTA_BASE + "/bloqueos/" + codificarRuta(bloqueoId), null);
        exigir(respuesta, 200);
        return aBloqueo(new LectorJson(respuesta.body()).leerObjeto());
    }

    public BloqueoCliente anularBloqueo(String bloqueoId) {
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA_BASE + "/bloqueos/" + codificarRuta(bloqueoId) + "/anulacion", "{}");
        exigir(respuesta, 200);
        return aBloqueo(new LectorJson(respuesta.body()).leerObjeto());
    }

    @Override
    public void close() {
        // HttpClient no necesita cierre explícito en este cliente.
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo) {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(baseUri.resolve(ruta));
        String sesion = token;
        if (sesion != null && !sesion.isBlank()) {
            peticion.header("Authorization", "Bearer " + sesion);
        }
        if (cuerpo == null) {
            peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            peticion.header("Content-Type", "application/json; charset=UTF-8");
            peticion.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        }
        try {
            return httpClient.send(peticion.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ErrorAgendasClienteException(0, "Petición interrumpida");
        } catch (IOException ex) {
            throw new ErrorAgendasClienteException(0, "Error de comunicación HTTP: " + ex.getMessage());
        }
    }

    private static void exigir(HttpResponse<String> respuesta, int esperado) {
        if (respuesta.statusCode() != esperado) {
            throw new ErrorAgendasClienteException(respuesta.statusCode(), mensajeError(respuesta.body()));
        }
    }

    private static String mensajeError(String cuerpo) {
        try {
            Object mensaje = new LectorJson(cuerpo).leerObjeto().get("error");
            return mensaje == null ? cuerpo : mensaje.toString();
        } catch (RuntimeException ex) {
            return cuerpo == null || cuerpo.isBlank() ? "Sin detalle" : cuerpo;
        }
    }

    private static AgendaCliente aAgenda(Map<String, Object> json) {
        List<HuecoCliente> huecos = new ArrayList<>();
        Object lista = json.get("huecos");
        if (lista instanceof List<?> elementos) {
            for (Object elemento : elementos) {
                Map<?, ?> h = (Map<?, ?>) elemento;
                huecos.add(new HuecoCliente(
                        texto(h.get("horaInicio")),
                        texto(h.get("horaFin")),
                        texto(h.get("estado")),
                        texto(h.get("citaId")),
                        texto(h.get("pacienteId")),
                        texto(h.get("bloqueoId")),
                        texto(h.get("motivoBloqueo"))));
            }
        }
        return new AgendaCliente(texto(json.get("medicoId")), texto(json.get("fecha")), List.copyOf(huecos));
    }

    private static BloqueoCliente aBloqueo(Map<String, Object> json) {
        return new BloqueoCliente(
                texto(json.get("id")),
                texto(json.get("medicoId")),
                texto(json.get("fecha")),
                texto(json.get("horaInicio")),
                texto(json.get("horaFin")),
                texto(json.get("motivo")),
                Boolean.TRUE.equals(json.get("activo")));
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString();
    }

    private static String codificar(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Los parámetros no pueden ser nulos ni estar vacíos");
        }
        return URLEncoder.encode(valor.trim(), StandardCharsets.UTF_8);
    }

    private static String codificarRuta(String valor) {
        return codificar(valor).replace("+", "%20");
    }

    private static String comillas(String valor) {
        String texto = valor == null ? "" : valor;
        return "\"" + texto.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    /** Agenda diaria recibida del servidor. */
    public record AgendaCliente(String medicoId, String fecha, List<HuecoCliente> huecos) {
        public long contar(String estado) {
            return huecos.stream().filter(h -> h.estado().equals(estado)).count();
        }
    }

    /** Hueco de la agenda: estado LIBRE, OCUPADO o BLOQUEADO. */
    public record HuecoCliente(
            String horaInicio,
            String horaFin,
            String estado,
            String citaId,
            String pacienteId,
            String bloqueoId,
            String motivoBloqueo) {
    }

    /** Bloqueo de una franja de la agenda. */
    public record BloqueoCliente(
            String id,
            String medicoId,
            String fecha,
            String horaInicio,
            String horaFin,
            String motivo,
            boolean activo) {
    }

    /** Error devuelto por el servidor, con su código HTTP (0 si no hubo respuesta). */
    public static final class ErrorAgendasClienteException extends RuntimeException {
        private final int codigoHttp;

        public ErrorAgendasClienteException(int codigoHttp, String mensaje) {
            super(mensaje);
            this.codigoHttp = codigoHttp;
        }

        public int getCodigoHttp() {
            return codigoHttp;
        }
    }

    /** Lector JSON mínimo para las respuestas de esta API: objetos, listas, textos, números y booleanos. */
    static final class LectorJson {
        private final String json;
        private int pos;

        LectorJson(String json) {
            this.json = Objects.requireNonNull(json, "json no puede ser nulo");
        }

        Map<String, Object> leerObjeto() {
            Map<String, Object> objeto = new LinkedHashMap<>();
            esperar('{');
            if (siguiente() == '}') {
                pos++;
                return objeto;
            }
            do {
                String clave = leerTexto();
                esperar(':');
                objeto.put(clave, leerValor());
            } while (consumirSi(','));
            esperar('}');
            return objeto;
        }

        private List<Object> leerLista() {
            List<Object> lista = new ArrayList<>();
            esperar('[');
            if (siguiente() == ']') {
                pos++;
                return lista;
            }
            do {
                lista.add(leerValor());
            } while (consumirSi(','));
            esperar(']');
            return lista;
        }

        private Object leerValor() {
            char c = siguiente();
            if (c == '{') {
                return leerObjeto();
            }
            if (c == '[') {
                return leerLista();
            }
            if (c == '"') {
                return leerTexto();
            }
            int inicio = pos;
            while (pos < json.length() && ",}] \n\r\t".indexOf(json.charAt(pos)) < 0) {
                pos++;
            }
            String literal = json.substring(inicio, pos);
            return switch (literal) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> null;
                default -> Long.parseLong(literal);
            };
        }

        private String leerTexto() {
            esperar('"');
            StringBuilder texto = new StringBuilder();
            while (json.charAt(pos) != '"') {
                char c = json.charAt(pos++);
                if (c == '\\') {
                    char escapado = json.charAt(pos++);
                    switch (escapado) {
                        case 'n' -> texto.append('\n');
                        case 't' -> texto.append('\t');
                        case 'r' -> texto.append('\r');
                        case 'u' -> {
                            texto.append((char) Integer.parseInt(json.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> texto.append(escapado);
                    }
                } else {
                    texto.append(c);
                }
            }
            pos++;
            return texto.toString();
        }

        private char siguiente() {
            while (pos < json.length() && Character.isWhitespace(json.charAt(pos))) {
                pos++;
            }
            if (pos >= json.length()) {
                throw new IllegalArgumentException("JSON incompleto");
            }
            return json.charAt(pos);
        }

        private void esperar(char esperado) {
            if (siguiente() != esperado) {
                throw new IllegalArgumentException("Se esperaba '" + esperado + "' en la posición " + pos);
            }
            pos++;
        }

        private boolean consumirSi(char caracter) {
            if (siguiente() == caracter) {
                pos++;
                return true;
            }
            return false;
        }
    }
}
