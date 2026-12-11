package es.uclm.esi.iso2.B101.cliente.cu26;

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
 * Cliente HTTP del administrador para configurar las integraciones hospitalarias (CU26).
 */
public final class ClienteIntegracionesHttp implements AutoCloseable {
    private static final String RUTA_BASE = "/api/integraciones";

    private final URI baseUri;
    private final HttpClient httpClient;
    private volatile String token;

    public ClienteIntegracionesHttp(URI baseUri) {
        this(baseUri, HttpClient.newHttpClient());
    }

    ClienteIntegracionesHttp(URI baseUri, HttpClient httpClient) {
        this.baseUri = Objects.requireNonNull(baseUri, "baseUri no puede ser nulo");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient no puede ser nulo");
    }

    public ClienteIntegracionesHttp conToken(String token) {
        this.token = token;
        return this;
    }

    /** Lista todas las integraciones, o solo las del sistema indicado si no es nulo. */
    public List<IntegracionCliente> listar(String sistema) {
        String ruta = sistema == null ? RUTA_BASE : RUTA_BASE + "?sistema=" + codificar(sistema);
        HttpResponse<String> respuesta = enviar("GET", ruta, null);
        exigir(respuesta, 200);
        List<IntegracionCliente> integraciones = new ArrayList<>();
        for (Object elemento : new LectorJson(respuesta.body()).leerLista()) {
            integraciones.add(aIntegracion((Map<?, ?>) elemento));
        }
        return List.copyOf(integraciones);
    }

    /** Crea una integración. Se crea inactiva. */
    public IntegracionCliente crear(
            String nombre, String sistema, String protocolo, String urlEndpoint, int timeoutSegundos) {
        HttpResponse<String> respuesta = enviar("POST", RUTA_BASE,
                cuerpo(nombre, sistema, protocolo, urlEndpoint, timeoutSegundos));
        exigir(respuesta, 201);
        return aIntegracion(new LectorJson(respuesta.body()).leerObjeto());
    }

    public IntegracionCliente consultar(String id) {
        HttpResponse<String> respuesta = enviar("GET", RUTA_BASE + "/" + codificarRuta(id), null);
        exigir(respuesta, 200);
        return aIntegracion(new LectorJson(respuesta.body()).leerObjeto());
    }

    /** Modifica la configuración. El sistema de la integración no se puede cambiar. */
    public IntegracionCliente modificar(
            String id, String nombre, String protocolo, String urlEndpoint, int timeoutSegundos) {
        HttpResponse<String> respuesta = enviar("PUT", RUTA_BASE + "/" + codificarRuta(id),
                cuerpo(nombre, null, protocolo, urlEndpoint, timeoutSegundos));
        exigir(respuesta, 200);
        return aIntegracion(new LectorJson(respuesta.body()).leerObjeto());
    }

    public IntegracionCliente activar(String id) {
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA_BASE + "/" + codificarRuta(id) + "/activacion", "{}");
        exigir(respuesta, 200);
        return aIntegracion(new LectorJson(respuesta.body()).leerObjeto());
    }

    public IntegracionCliente desactivar(String id) {
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA_BASE + "/" + codificarRuta(id) + "/desactivacion", "{}");
        exigir(respuesta, 200);
        return aIntegracion(new LectorJson(respuesta.body()).leerObjeto());
    }

    @Override
    public void close() {
        // HttpClient no necesita cierre explícito en este cliente.
    }

    private static String cuerpo(
            String nombre, String sistema, String protocolo, String urlEndpoint, int timeoutSegundos) {
        StringBuilder json = new StringBuilder("{\"nombre\":").append(comillas(nombre));
        if (sistema != null) {
            json.append(",\"sistema\":").append(comillas(sistema));
        }
        return json.append(",\"protocolo\":").append(comillas(protocolo))
                .append(",\"urlEndpoint\":").append(comillas(urlEndpoint))
                .append(",\"timeoutSegundos\":").append(timeoutSegundos)
                .append('}').toString();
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
            throw new ErrorIntegracionesClienteException(0, "Petición interrumpida");
        } catch (IOException ex) {
            throw new ErrorIntegracionesClienteException(0, "Error de comunicación HTTP: " + ex.getMessage());
        }
    }

    private static void exigir(HttpResponse<String> respuesta, int esperado) {
        if (respuesta.statusCode() != esperado) {
            throw new ErrorIntegracionesClienteException(respuesta.statusCode(), mensajeError(respuesta.body()));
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

    private static IntegracionCliente aIntegracion(Map<?, ?> json) {
        Object timeout = json.get("timeoutSegundos");
        Object version = json.get("version");
        return new IntegracionCliente(
                texto(json.get("id")),
                texto(json.get("nombre")),
                texto(json.get("sistema")),
                texto(json.get("protocolo")),
                texto(json.get("urlEndpoint")),
                timeout instanceof Long t ? t.intValue() : 0,
                Boolean.TRUE.equals(json.get("activa")),
                version instanceof Long v ? v.intValue() : 0);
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

    /** Integración hospitalaria recibida del servidor. */
    public record IntegracionCliente(
            String id,
            String nombre,
            String sistema,
            String protocolo,
            String urlEndpoint,
            int timeoutSegundos,
            boolean activa,
            int version) {
    }

    /** Error devuelto por el servidor, con su código HTTP (0 si no hubo respuesta). */
    public static final class ErrorIntegracionesClienteException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final int codigoHttp;

        public ErrorIntegracionesClienteException(int codigoHttp, String mensaje) {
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

        List<Object> leerLista() {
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
