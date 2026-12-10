package es.uclm.esi.iso2.B101.cliente.cu10;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;

/** Cliente HTTP del CU10: consultar y gestionar las solicitudes del médico. */
public final class ClienteSolicitudesMedicoHttp {
    private static final String RUTA = "api/prescripciones-pruebas";
    private static final Set<String> ESTADOS = Set.of("PENDIENTE", "CITADA", "REALIZADA", "CANCELADA");

    private final URI urlBase;
    private final String token;
    private final HttpClient clienteHttp;

    public ClienteSolicitudesMedicoHttp(String urlBase, String token) {
        this.urlBase = validarUrlBase(urlBase);
        if (token == null || token.isBlank() || token.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("El token debe ser válido y no estar vacío");
        }
        this.token = token;
        this.clienteHttp = HttpClient.newHttpClient();
    }

    /** Lista las solicitudes del médico; {@code estado} nulo significa sin filtro. */
    public ResultadoHttp consultarSolicitudes(String estado) throws IOException, InterruptedException {
        String ruta = RUTA;
        if (estado != null) {
            ruta += "?estado=" + URLEncoder.encode(validarEstado(estado), StandardCharsets.UTF_8);
        }
        return enviar(peticion(ruta).GET().build());
    }

    public ResultadoHttp consultarDetalle(String id) throws IOException, InterruptedException {
        validarObligatorio(id, "id");
        return enviar(peticion(RUTA + "/" + segmento(id)).GET().build());
    }

    /** Cambia el estado; {@code motivo} es obligatorio para CANCELADA y opcional en el resto. */
    public ResultadoHttp cambiarEstado(String id, String estado, String motivo)
            throws IOException, InterruptedException {
        validarObligatorio(id, "id");
        validarEstado(estado);
        if ("CANCELADA".equals(estado)) {
            validarObligatorio(motivo, "motivo");
        }
        String cuerpo = "{\"estado\":" + cadena(estado)
                + (motivo == null ? "" : ",\"motivo\":" + cadena(motivo)) + "}";
        HttpRequest solicitud = peticion(RUTA + "/" + segmento(id) + "/estado")
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
        return enviar(solicitud);
    }

    private HttpRequest.Builder peticion(String ruta) {
        return HttpRequest.newBuilder(urlBase.resolve(ruta))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token);
    }

    private ResultadoHttp enviar(HttpRequest solicitud) throws IOException, InterruptedException {
        HttpResponse<String> respuesta = clienteHttp.send(
                solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new ResultadoHttp(respuesta.statusCode(), respuesta.body());
    }

    private static String segmento(String id) {
        return URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String validarEstado(String estado) {
        if (estado == null || !ESTADOS.contains(estado)) {
            throw new IllegalArgumentException("estado no válido");
        }
        return estado;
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
                        json.append(String.format("\\u%04x", (int) caracter));
                    } else {
                        json.append(caracter);
                    }
                }
            }
        }
        return json.append('"').toString();
    }

    private static URI validarUrlBase(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("La URL base no puede ser nula ni estar vacía");
        }
        URI uri;
        try {
            uri = URI.create(valor);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("La URL base no es válida");
        }
        String esquema = uri.getScheme();
        if (uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || (!"http".equalsIgnoreCase(esquema) && !"https".equalsIgnoreCase(esquema))) {
            throw new IllegalArgumentException("La URL base debe ser una URL HTTP o HTTPS válida");
        }
        String normalizada = uri.toASCIIString();
        if (!normalizada.endsWith("/")) {
            normalizada += "/";
        }
        return URI.create(normalizada);
    }

    private static void validarObligatorio(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " no puede ser nulo ni estar vacío");
        }
    }

    public record ResultadoHttp(int codigoHttp, String cuerpoJson) {
        public ResultadoHttp {
            if (codigoHttp < 100 || codigoHttp > 599) {
                throw new IllegalArgumentException("El código HTTP debe estar entre 100 y 599");
            }
            Objects.requireNonNull(cuerpoJson, "El cuerpo de respuesta no puede ser nulo");
        }

        public boolean esExito() {
            return codigoHttp >= 200 && codigoHttp < 300;
        }
    }
}
