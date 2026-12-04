package es.uclm.esi.iso2.B101.cliente.comunicacion;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class ClienteRolesHttp {

    private final URI urlBase;
    private final String token;
    private final HttpClient clienteHttp;

    public ClienteRolesHttp(String urlBase, String token) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException("La URL base es obligatoria");
        }
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("El token es obligatorio");
        }

        String baseNormalizada = urlBase.endsWith("/") ? urlBase : urlBase + "/";
        this.urlBase = URI.create(baseNormalizada);
        this.token = token;
        this.clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public ResultadoHttp listarRoles() throws IOException, InterruptedException {
        return enviar("GET", "api/roles", null);
    }

    public ResultadoHttp crearRol(String nombre, Set<String> permisos)
            throws IOException, InterruptedException {
        return enviar("POST", "api/roles", jsonRol(nombre, permisos));
    }

    public ResultadoHttp actualizarRol(
            String id, String nombre, Set<String> permisos)
            throws IOException, InterruptedException {
        return enviar(
                "PUT",
                "api/roles/" + codificarSegmento(id),
                jsonRol(nombre, permisos));
    }

    public ResultadoHttp eliminarRol(String id)
            throws IOException, InterruptedException {
        return enviar(
                "DELETE", "api/roles/" + codificarSegmento(id), null);
    }

    public ResultadoHttp asignarRol(String usuarioId, String rolId)
            throws IOException, InterruptedException {
        if (rolId == null || rolId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador del rol no puede estar vacío");
        }
        String cuerpo = "{\"rolId\":" + jsonString(rolId) + "}";
        return enviar(
                "POST",
                "api/usuarios/" + codificarSegmento(usuarioId) + "/rol",
                cuerpo);
    }

    private ResultadoHttp enviar(String metodo, String ruta, String cuerpo)
            throws IOException, InterruptedException {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder(
                        urlBase.resolve(ruta))
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token);

        HttpRequest.BodyPublisher contenido = cuerpo == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(
                        cuerpo, StandardCharsets.UTF_8);

        if (cuerpo != null) {
            solicitud.header(
                    "Content-Type", "application/json; charset=utf-8");
        }

        HttpResponse<String> respuesta = clienteHttp.send(
                solicitud.method(metodo, contenido).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        return new ResultadoHttp(respuesta.statusCode(), respuesta.body());
    }

    private static String jsonRol(String nombre, Set<String> permisos) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del rol es obligatorio");
        }
        Objects.requireNonNull(permisos, "Los permisos no pueden ser nulos");

        String permisosJson = permisos.stream()
                .peek(permiso -> {
                    if (permiso == null || permiso.isBlank()) {
                        throw new IllegalArgumentException(
                                "El nombre del permiso no puede estar vacío");
                    }
                })
                .sorted()
                .map(ClienteRolesHttp::jsonString)
                .collect(Collectors.joining(","));

        return "{\"nombre\":" + jsonString(nombre)
                + ",\"permisos\":[" + permisosJson + "]}";
    }

    private static String jsonString(String valor) {
        Objects.requireNonNull(valor, "El valor no puede ser nulo");

        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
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

    private static String codificarSegmento(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador no puede estar vacío");
        }
        return URLEncoder.encode(valor, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    public record ResultadoHttp(int codigoHttp, String cuerpoJson) {
        public ResultadoHttp {
            if (codigoHttp < 100 || codigoHttp > 599) {
                throw new IllegalArgumentException(
                        "El código HTTP debe estar entre 100 y 599");
            }
            Objects.requireNonNull(cuerpoJson);
        }

        public boolean esExito() {
            return codigoHttp >= 200 && codigoHttp < 300;
        }
    }
}
