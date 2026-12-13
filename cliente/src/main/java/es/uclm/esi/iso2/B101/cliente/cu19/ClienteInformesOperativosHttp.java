package es.uclm.esi.iso2.B101.cliente.cu19;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Cliente HTTP de los informes operativos (RF19 / CU19). Lo usa el personal de Admisión para
 * pedir al servidor el informe de ocupación de agendas, tiempos de espera y cancelaciones
 * de un periodo.
 */
public final class ClienteInformesOperativosHttp implements AutoCloseable {
    private static final String RUTA = "api/informes-operativos";

    private final URI urlBase;
    private final String token;
    private final HttpClient clienteHttp;

    public ClienteInformesOperativosHttp(String urlBase, String token) {
        this.urlBase = validarUrlBase(urlBase);
        validarTexto(token, "token");
        if (token.chars().anyMatch(Character::isWhitespace) || token.indexOf(',') >= 0) {
            throw new IllegalArgumentException("El token no es válido");
        }
        this.token = token;
        this.clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /**
     * Pide el informe del periodo [desde, hasta], ambos incluidos.
     *
     * @throws IllegalArgumentException si falta alguna fecha o desde es posterior a hasta
     */
    public ResultadoHttp generar(LocalDate desde, LocalDate hasta)
            throws IOException, InterruptedException {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("Las fechas desde y hasta son obligatorias");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha desde no puede ser posterior a hasta");
        }
        URI destino = urlBase.resolve(RUTA + "?desde=" + desde + "&hasta=" + hasta);
        HttpRequest solicitud = HttpRequest.newBuilder(destino)
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> respuesta = clienteHttp.send(
                solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new ResultadoHttp(respuesta.statusCode(), respuesta.body());
    }

    @Override
    public void close() {
        clienteHttp.close();
    }

    private static URI validarUrlBase(String valor) {
        validarTexto(valor, "urlBase");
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
                || (!"http".equalsIgnoreCase(esquema) && !"https".equalsIgnoreCase(esquema))) {
            throw new IllegalArgumentException("La URL base debe ser HTTP o HTTPS");
        }
        String normalizada = uri.toASCIIString();
        if (!normalizada.endsWith("/")) {
            normalizada += "/";
        }
        return URI.create(normalizada);
    }

    private static void validarTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " no puede ser nulo ni estar vacío");
        }
    }

    public record ResultadoHttp(int codigoHttp, String cuerpoJson) {
        public ResultadoHttp {
            if (codigoHttp < 100 || codigoHttp > 599) {
                throw new IllegalArgumentException("El código HTTP debe estar entre 100 y 599");
            }
            Objects.requireNonNull(cuerpoJson, "cuerpoJson es obligatorio");
        }

        public boolean esExito() {
            return codigoHttp >= 200 && codigoHttp < 300;
        }
    }
}
