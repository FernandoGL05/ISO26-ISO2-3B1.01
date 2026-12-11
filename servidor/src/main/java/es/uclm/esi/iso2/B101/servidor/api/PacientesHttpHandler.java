package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionPacientes;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionPacientes.DatosPaciente;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class PacientesHttpHandler implements HttpHandler {
    private static final String RUTA = "/api/pacientes";
    private static final int MAX_CUERPO_BYTES = 16 * 1024;
    private static final Set<String> CAMPOS =
            Set.of("dni", "nombre", "apellidos", "fechaNacimiento",
                    "telefono", "correo", "direccion");
    private static final System.Logger LOGGER =
            System.getLogger(PacientesHttpHandler.class.getName());

    private final ServicioGestionPacientes servicio;
    private final AutenticadorSesion autenticadorSesion;
    private final ServicioAuditoria auditoria;

    public PacientesHttpHandler(
            ServicioGestionPacientes servicio,
            AutenticadorSesion autenticadorSesion,
            ServicioAuditoria auditoria) {
        this.servicio = Objects.requireNonNull(servicio);
        this.autenticadorSesion = Objects.requireNonNull(autenticadorSesion);
        this.auditoria = Objects.requireNonNull(auditoria);
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioGestionPacientes servicio,
            AutenticadorSesion autenticadorSesion,
            ServicioAuditoria auditoria) {
        Objects.requireNonNull(servidor).createContext(
                RUTA,
                new PacientesHttpHandler(servicio, autenticadorSesion, auditoria));
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                procesar(exchange);
            } catch (ErrorHttp error) {
                responderError(
                        exchange, error.estado, error.codigo, error.getMessage());
            } catch (NoSuchElementException error) {
                responderError(
                        exchange, 404, "NO_ENCONTRADO", error.getMessage());
            } catch (IllegalArgumentException error) {
                responderError(
                        exchange, 400, "DATOS_INVALIDOS", error.getMessage());
            } catch (IllegalStateException error) {
                responderError(
                        exchange, 409, "CONFLICTO", error.getMessage());
            } catch (RuntimeException error) {
                LOGGER.log(
                        System.Logger.Level.ERROR,
                        "Error gestionando pacientes", error);
                responderError(
                        exchange, 500, "ERROR_INTERNO",
                        "No se pudo procesar la gestión de pacientes.");
            }
        }
    }

    private void procesar(HttpExchange exchange) throws IOException {
        if (exchange.getRequestURI().getRawQuery() != null) {
            throw new ErrorHttp(
                    400, "SOLICITUD_INVALIDA",
                    "No se admiten parámetros de consulta.");
        }

        IdentidadAutenticada identidad = autenticar(exchange);
        String ruta = exchange.getRequestURI().getRawPath();
        String metodo = exchange.getRequestMethod();

        if (RUTA.equals(ruta)) {
            if ("GET".equals(metodo)) {
                exigirSinCuerpo(exchange);
                List<Paciente> pacientes = servicio.listar();
                registrar(identidad, "CONSULTAR_PACIENTES", "COLECCION");
                responderJson(
                        exchange, 200,
                        pacientes.stream()
                                .map(PacientesHttpHandler::serializar)
                                .collect(Collectors.joining(",", "[", "]")));
                return;
            }
            if ("POST".equals(metodo)) {
                Paciente paciente = servicio.darDeAlta(leerDatos(exchange));
                registrar(identidad, "DAR_DE_ALTA_PACIENTE", paciente.id());
                exchange.getResponseHeaders().set(
                        "Location", RUTA + "/" + paciente.id());
                responderJson(exchange, 201, serializar(paciente));
                return;
            }
            exchange.getResponseHeaders().set("Allow", "GET, POST");
            throw new ErrorHttp(
                    405, "METODO_NO_PERMITIDO",
                    "En esta ruta se permiten GET y POST.");
        }

        if (!ruta.startsWith(RUTA + "/")) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada.");
        }

        String id = ruta.substring((RUTA + "/").length());
        if (id.isEmpty() || id.contains("/") || !id.matches(
                "PAC-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Paciente no encontrado.");
        }

        if ("GET".equals(metodo)) {
            exigirSinCuerpo(exchange);
            Paciente paciente = servicio.consultar(id);
            registrar(identidad, "CONSULTAR_PACIENTE", id);
            responderJson(exchange, 200, serializar(paciente));
            return;
        }
        if ("PUT".equals(metodo)) {
            Paciente paciente = servicio.modificar(id, leerDatos(exchange));
            registrar(identidad, "MODIFICAR_PACIENTE", id);
            responderJson(exchange, 200, serializar(paciente));
            return;
        }
        if ("DELETE".equals(metodo)) {
            exigirSinCuerpo(exchange);
            Paciente paciente = servicio.darDeBaja(id);
            registrar(identidad, "DAR_DE_BAJA_PACIENTE", id);
            responderJson(exchange, 200, serializar(paciente));
            return;
        }

        exchange.getResponseHeaders().set("Allow", "GET, PUT, DELETE");
        throw new ErrorHttp(
                405, "METODO_NO_PERMITIDO",
                "En esta ruta se permiten GET, PUT y DELETE.");
    }

    private IdentidadAutenticada autenticar(HttpExchange exchange) {
        List<String> cabeceras =
                exchange.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1) {
            throw new ErrorHttp(
                    401, "NO_AUTENTICADO",
                    "Debe proporcionar una sesión válida.");
        }
        IdentidadAutenticada identidad = autenticadorSesion
                .autenticar(cabeceras.get(0))
                .orElseThrow(() -> new ErrorHttp(
                        401, "NO_AUTENTICADO",
                        "Debe proporcionar una sesión válida."));
        if (identidad.rol() != Rol.ADMISION) {
            auditoria.registrar(
                    identidad.usuarioId(), "", false,
                    "ROL_ADMISION_REQUERIDO", "HTTP",
                    "GESTION_PACIENTES", "ENDPOINT", RUTA);
            throw new ErrorHttp(
                    403, "SIN_PERMISO",
                    "Se requiere el rol de admisión.");
        }
        return identidad;
    }

    private DatosPaciente leerDatos(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        String mediaType = contentType == null
                ? ""
                : contentType.split(";", 2)[0].trim();
        if (!"application/json".equalsIgnoreCase(mediaType)) {
            throw new ErrorHttp(
                    415, "TIPO_CONTENIDO_NO_ADMITIDO",
                    "El contenido debe ser JSON.");
        }

        byte[] bytes = exchange.getRequestBody().readNBytes(MAX_CUERPO_BYTES + 1);
        if (bytes.length > MAX_CUERPO_BYTES) {
            throw new ErrorHttp(
                    413, "CUERPO_DEMASIADO_GRANDE",
                    "El cuerpo supera el límite permitido.");
        }
        Map<String, String> campos = JsonUtil.parsearObjetoPlano(
                new String(bytes, StandardCharsets.UTF_8));
        if (!CAMPOS.containsAll(campos.keySet())) {
            throw new ErrorHttp(
                    400, "DATOS_INVALIDOS",
                    "La solicitud contiene campos no admitidos.");
        }

        try {
            return new DatosPaciente(
                    obligatorio(campos, "dni"),
                    obligatorio(campos, "nombre"),
                    obligatorio(campos, "apellidos"),
                    LocalDate.parse(obligatorio(campos, "fechaNacimiento")),
                    campos.get("telefono"),
                    campos.get("correo"),
                    campos.get("direccion"));
        } catch (java.time.format.DateTimeParseException error) {
            throw new ErrorHttp(
                    400, "DATOS_INVALIDOS",
                    "fechaNacimiento debe tener formato YYYY-MM-DD.");
        }
    }

    private static String obligatorio(Map<String, String> campos, String nombre) {
        String valor = campos.get(nombre);
        if (valor == null || valor.isBlank()) {
            throw new ErrorHttp(
                    400, "DATOS_INVALIDOS",
                    nombre + " es obligatorio.");
        }
        return valor;
    }

    private void registrar(
            IdentidadAutenticada identidad, String operacion, String recursoId) {
        auditoria.registrar(
                identidad.usuarioId(), "", true, "OK", "HTTP",
                operacion, "PACIENTE", recursoId);
    }

    private static String serializar(Paciente paciente) {
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put("id", paciente.id());
        campos.put("dni", paciente.dni());
        campos.put("nombre", paciente.nombre());
        campos.put("apellidos", paciente.apellidos());
        campos.put("fechaNacimiento", paciente.fechaNacimiento().toString());
        campos.put("telefono", paciente.telefono());
        campos.put("correo", paciente.correo());
        campos.put("direccion", paciente.direccion());
        campos.put("activo", paciente.activo());
        return JsonUtil.aJson(campos);
    }

    private static void exigirSinCuerpo(HttpExchange exchange) throws IOException {
        if (exchange.getRequestBody().readNBytes(1).length != 0) {
            throw new ErrorHttp(
                    400, "SOLICITUD_INVALIDA",
                    "La solicitud no debe incluir cuerpo.");
        }
    }

    private static void responderJson(
            HttpExchange exchange, int estado, String json) throws IOException {
        responder(exchange, estado, json);
    }

    private static void responderError(
            HttpExchange exchange, int estado, String codigo, String mensaje)
            throws IOException {
        responder(exchange, estado, JsonUtil.aJson(Map.of(
                "exito", false,
                "codigoError", codigo,
                "mensaje", mensaje == null ? codigo : mensaje)));
    }

    private static void responder(
            HttpExchange exchange, int estado, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }

    private static final class ErrorHttp extends RuntimeException {
        private final int estado;
        private final String codigo;

        private ErrorHttp(int estado, String codigo, String mensaje) {
            super(mensaje);
            this.estado = estado;
            this.codigo = codigo;
        }
    }
}
