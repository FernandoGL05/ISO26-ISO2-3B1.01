package es.uclm.esi.iso2.B101.cliente.cu15;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import es.uclm.esi.iso2.B101.cliente.comunicacion.JsonClienteUtil;

public final class ClienteGestionPacientesHttp implements AutoCloseable {
    private static final String RUTA = "api/pacientes";
    private final URI urlBase;
    private final String token;
    private final HttpClient clienteHttp;

    public ClienteGestionPacientesHttp(String urlBase, String token) {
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
                    "urlBase debe ser una dirección HTTP o HTTPS válida");
        }
        if (token.chars().anyMatch(Character::isWhitespace)
                || token.indexOf(',') >= 0) {
            throw new IllegalArgumentException("El token no es válido");
        }

        this.urlBase = URI.create(
                urlBase.endsWith("/") ? urlBase : urlBase + "/");
        this.token = token;
        this.clienteHttp = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public ResultadoHttp darDeAlta(DatosPaciente datos)
            throws IOException, InterruptedException {
        return enviar("POST", RUTA, serializar(datos));
    }

    public ResultadoHttp consultarTodos()
            throws IOException, InterruptedException {
        return enviar("GET", RUTA, null);
    }

    public ResultadoHttp consultar(String id)
            throws IOException, InterruptedException {
        return enviar("GET", rutaPaciente(id), null);
    }

    public ResultadoHttp modificar(String id, DatosPaciente datos)
            throws IOException, InterruptedException {
        return enviar("PUT", rutaPaciente(id), serializar(datos));
    }

    public ResultadoHttp darDeBaja(String id)
            throws IOException, InterruptedException {
        return enviar("DELETE", rutaPaciente(id), null);
    }

    private ResultadoHttp enviar(String metodo, String ruta, String cuerpo)
            throws IOException, InterruptedException {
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
        return new ResultadoHttp(respuesta.statusCode(), respuesta.body());
    }

    private static String serializar(DatosPaciente datos) {
        Objects.requireNonNull(datos, "datos es obligatorio");
        validarTexto(datos.dni(), "dni");
        validarTexto(datos.nombre(), "nombre");
        validarTexto(datos.apellidos(), "apellidos");
        Objects.requireNonNull(datos.fechaNacimiento(), "fechaNacimiento es obligatoria");

        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("dni", datos.dni());
        campos.put("nombre", datos.nombre());
        campos.put("apellidos", datos.apellidos());
        campos.put("fechaNacimiento", datos.fechaNacimiento().toString());
        campos.put("telefono", datos.telefono());
        campos.put("correo", datos.correo());
        campos.put("direccion", datos.direccion());
        return JsonClienteUtil.aJson(campos);
    }

    private static String rutaPaciente(String id) {
        validarTexto(id, "id");
        if (!id.matches(
                "PAC-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new IllegalArgumentException("id de paciente no válido");
        }
        return RUTA + "/" + URLEncoder.encode(id, StandardCharsets.UTF_8);
    }

    private static void validarTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                    nombre + " no puede ser nulo ni estar vacío");
        }
    }

    @Override
    public void close() {
        clienteHttp.close();
    }

    public record DatosPaciente(
            String dni,
            String nombre,
            String apellidos,
            LocalDate fechaNacimiento,
            String telefono,
            String correo,
            String direccion) {
    }

    public record ResultadoHttp(int codigoHttp, String cuerpoJson) {
        public ResultadoHttp {
            if (codigoHttp < 100 || codigoHttp > 599) {
                throw new IllegalArgumentException("Código HTTP inválido");
            }
            Objects.requireNonNull(cuerpoJson, "cuerpoJson es obligatorio");
        }

        public boolean esExito() {
            return codigoHttp >= 200 && codigoHttp < 300;
        }
    }
}
