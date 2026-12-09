package es.uclm.esi.iso2.B101.cliente.cu23;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

public final class ClientePoliticasCitacionHttp implements AutoCloseable {

    private final URI urlBase;
    private final String token;
    private final HttpClient clienteHttp;

    public ClientePoliticasCitacionHttp(String urlBase, String token) {
        this.urlBase = validarUrlBase(urlBase);
        this.token = validarToken(token);
        this.clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public ResultadoHttp consultarOrden()
            throws IOException, InterruptedException {
        HttpRequest solicitud = HttpRequest.newBuilder(
                        urlBase.resolve("api/politicas-citacion"))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return enviar(solicitud);
    }

    public ResultadoHttp actualizarOrden(List<String> orden)
            throws IOException, InterruptedException {
        String cuerpo = serializarOrden(orden);
        HttpRequest solicitud = HttpRequest.newBuilder(
                        urlBase.resolve("api/politicas-citacion"))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Authorization", "Bearer " + token)
                .PUT(HttpRequest.BodyPublishers.ofString(
                        cuerpo, StandardCharsets.UTF_8))
                .build();
        return enviar(solicitud);
    }

    @Override
    public void close() {
        clienteHttp.close();
    }

    private ResultadoHttp enviar(HttpRequest solicitud)
            throws IOException, InterruptedException {
        HttpResponse<String> respuesta = clienteHttp.send(
                solicitud,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new ResultadoHttp(
                respuesta.statusCode(), respuesta.body());
    }

    private static String serializarOrden(List<String> orden) {
        if (orden == null) {
            throw new IllegalArgumentException("orden no puede ser nulo");
        }

        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < orden.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            String prioridad = orden.get(i);
            json.append(prioridad == null ? "null" : cadenaJson(prioridad));
        }
        return json.append(']').toString();
    }

    private static String cadenaJson(String valor) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < valor.length(); i++) {
            char caracter = valor.charAt(i);
            switch (caracter) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (caracter < 0x20) {
                        json.append(String.format("\\u%04x", (int) caracter));
                    } else {
                        json.append(caracter);
                    }
                }
            }
        }
        return json.append('"').toString();
    }

    private static String validarToken(String valor) {
        if (valor == null || valor.isBlank()
                || valor.chars().anyMatch(Character::isWhitespace)
                || valor.indexOf(',') >= 0) {
            throw new IllegalArgumentException("El token no es válido");
        }
        return valor;
    }

    private static URI validarUrlBase(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                    "La URL base no puede ser nula ni estar vacía");
        }
        URI uri;
        try {
            uri = URI.create(valor);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("La URL base no es válida", error);
        }
        String esquema = uri.getScheme();
        if (uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || (!"http".equalsIgnoreCase(esquema)
                && !"https".equalsIgnoreCase(esquema))) {
            throw new IllegalArgumentException(
                    "La URL base debe ser una URL HTTP o HTTPS válida");
        }
        String baseNormalizada = uri.toASCIIString();
        if (!baseNormalizada.endsWith("/")) {
            baseNormalizada += "/";
        }
        return URI.create(baseNormalizada);
    }

    public record ResultadoHttp(int codigoHttp, String cuerpoJson) {
        public ResultadoHttp {
            if (codigoHttp < 100 || codigoHttp > 599) {
                throw new IllegalArgumentException(
                        "El código HTTP debe estar entre 100 y 599");
            }
            Objects.requireNonNull(
                    cuerpoJson, "El cuerpo de respuesta no puede ser nulo");
        }

        public boolean esExito() {
            return codigoHttp >= 200 && codigoHttp < 300;
        }
    }
}
