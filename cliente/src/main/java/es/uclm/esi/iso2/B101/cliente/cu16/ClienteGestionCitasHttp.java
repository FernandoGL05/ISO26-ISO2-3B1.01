package es.uclm.esi.iso2.B101.cliente.cu16;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

public final class ClienteGestionCitasHttp implements AutoCloseable {
    private static final String RUTA = "api/gestion-citas";

    private final URI urlBase;
    private final String token;
    private final HttpClient clienteHttp;

    public ClienteGestionCitasHttp(String urlBase, String token) {
        validarTexto(urlBase, "urlBase");
        validarTexto(token, "token");

        URI direccion = URI.create(urlBase);
        if (!("http".equalsIgnoreCase(direccion.getScheme())
                || "https".equalsIgnoreCase(direccion.getScheme()))
                || direccion.getHost() == null
                || direccion.getRawUserInfo() != null
                || direccion.getRawQuery() != null
                || direccion.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "urlBase debe ser una direccion HTTP o HTTPS valida");
        }
        if (token.chars().anyMatch(Character::isWhitespace)
                || token.indexOf(',') >= 0) {
            throw new IllegalArgumentException("El token no es valido");
        }

        this.urlBase = URI.create(
                urlBase.endsWith("/") ? urlBase : urlBase + "/");
        this.token = token;
        this.clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public ResultadoHttp asignarCita(
            String pacienteId,
            String medicoId,
            String tipoPrueba,
            LocalDateTime fechaHora,
            int duracionMinutos) throws IOException, InterruptedException {
        validarTexto(pacienteId, "pacienteId");
        validarTexto(medicoId, "medicoId");
        validarTexto(tipoPrueba, "tipoPrueba");
        validarFechaHora(fechaHora);
        validarDuracion(duracionMinutos);

        String cuerpo = "{\"pacienteId\":" + cadena(pacienteId)
                + ",\"medicoId\":" + cadena(medicoId)
                + ",\"tipoPrueba\":" + cadena(tipoPrueba)
                + ",\"fechaHora\":" + cadena(fechaHora.toString())
                + ",\"duracionMinutos\":" + duracionMinutos + "}";

        return enviar("POST", RUTA, cuerpo);
    }

    public ResultadoHttp reprogramarCita(
            String citaId,
            LocalDateTime fechaHora) throws IOException, InterruptedException {
        String ruta = rutaCita(citaId);
        validarFechaHora(fechaHora);

        return enviar(
                "PUT",
                ruta + "/reprogramacion",
                "{\"fechaHora\":" + cadena(fechaHora.toString()) + "}");
    }

    public ResultadoHttp cancelarCita(String citaId)
            throws IOException, InterruptedException {
        return enviar(
                "POST", rutaCita(citaId) + "/cancelacion", null);
    }

    private ResultadoHttp enviar(
            String metodo,
            String ruta,
            String cuerpo) throws IOException, InterruptedException {
        HttpRequest.Builder peticion = HttpRequest.newBuilder()
                .uri(urlBase.resolve(ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token);

        if (cuerpo != null) {
            peticion.header(
                    "Content-Type", "application/json; charset=utf-8");
        }

        peticion.method(
                metodo,
                cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(
                                cuerpo, StandardCharsets.UTF_8));

        HttpResponse<String> respuesta = clienteHttp.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        return new ResultadoHttp(
                respuesta.statusCode(), respuesta.body());
    }

    private static String rutaCita(String citaId) {
        validarTexto(citaId, "citaId");
        if (citaId.contains("/")
                || citaId.contains("\\")
                || citaId.equals(".")
                || citaId.equals("..")
                || citaId.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("citaId no es valido");
        }

        return RUTA + "/" + URLEncoder.encode(citaId, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    private static String cadena(String valor) {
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
                    if (caracter < 0x20 || Character.isSurrogate(caracter)) {
                        json.append("\\u");
                        String hex = Integer.toHexString(caracter);
                        json.append("0".repeat(4 - hex.length())).append(hex);
                    } else {
                        json.append(caracter);
                    }
                }
            }
        }
        return json.append('"').toString();
    }

    private static void validarFechaHora(LocalDateTime fechaHora) {
        if (fechaHora == null) {
            throw new IllegalArgumentException("fechaHora es obligatoria");
        }
    }

    private static void validarDuracion(int duracionMinutos) {
        if (duracionMinutos <= 0 || duracionMinutos > 1440) {
            throw new IllegalArgumentException(
                    "duracionMinutos debe estar entre 1 y 1440");
        }
    }

    private static void validarTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                    nombre + " no puede ser nulo ni estar vacio");
        }
    }

    @Override
    public void close() {
        clienteHttp.close();
    }

    public record ResultadoHttp(int codigoHttp, String cuerpoJson) {
        public ResultadoHttp {
            if (codigoHttp < 100 || codigoHttp > 599) {
                throw new IllegalArgumentException("Codigo HTTP invalido");
            }
            Objects.requireNonNull(cuerpoJson, "cuerpoJson es obligatorio");
        }

        public boolean esExito() {
            return codigoHttp >= 200 && codigoHttp < 300;
        }
    }
}
