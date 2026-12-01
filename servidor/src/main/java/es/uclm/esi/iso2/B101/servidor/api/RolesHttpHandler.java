package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutorizacionPermisos;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionRoles;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class RolesHttpHandler implements HttpHandler {

    private static final String RUTA_ROLES = "/api/roles";
    private static final String RUTA_USUARIOS = "/api/usuarios/";
    private static final int MAX_CUERPO_BYTES = 16 * 1024;
    private static final System.Logger LOGGER =
            System.getLogger(RolesHttpHandler.class.getName());

    private final ServicioGestionRoles servicio;
    private final AutenticadorSesion autenticadorSesion;
    private final ServicioAutorizacionPermisos autorizacionPermisos;
    private final ServicioAuditoria servicioAuditoria;
    public RolesHttpHandler(
            ServicioGestionRoles servicio,
            AutenticadorSesion autenticadorSesion,
            ServicioAutorizacionPermisos autorizacionPermisos,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio);
        this.autenticadorSesion = Objects.requireNonNull(autenticadorSesion);
        this.autorizacionPermisos = Objects.requireNonNull(autorizacionPermisos);
        this.servicioAuditoria = Objects.requireNonNull(servicioAuditoria);
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioGestionRoles servicio,
            AutenticadorSesion autenticadorSesion,
            ServicioAutorizacionPermisos autorizacionPermisos,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor);
        RolesHttpHandler handler = new RolesHttpHandler(
                servicio,
                autenticadorSesion,
                autorizacionPermisos,
                servicioAuditoria);
        servidor.createContext(RUTA_ROLES, handler);
        servidor.createContext(RUTA_USUARIOS, handler);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            procesar(exchange);
        } catch (ErrorHttp error) {
            responderError(exchange, error.estado, error.codigo, error.getMessage());
        } catch (NoSuchElementException error) {
            responderError(exchange, 404, "NO_ENCONTRADO", error.getMessage());
        } catch (IllegalArgumentException error) {
            responderError(exchange, 400, "SOLICITUD_INVALIDA", error.getMessage());
        } catch (IllegalStateException error) {
            responderError(exchange, 409, "CONFLICTO", error.getMessage());
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error gestionando roles", error);
            responderError(
                    exchange, 500, "ERROR_INTERNO",
                    "No se pudo procesar la gestión de roles.");
        } finally {
            exchange.close();
        }
    }

    private void procesar(HttpExchange exchange) throws IOException {
        String ruta = exchange.getRequestURI().getPath();

        if (exchange.getRequestURI().getRawQuery() != null) {
            throw new ErrorHttp(
                    400, "SOLICITUD_INVALIDA",
                    "No se admiten parámetros de consulta.");
        }

        if (RUTA_ROLES.equals(ruta)) {
            procesarColeccionRoles(exchange);
            return;
        }

        if (ruta.startsWith(RUTA_ROLES + "/")) {
            procesarRol(exchange, ruta.substring((RUTA_ROLES + "/").length()));
            return;
        }

        if (ruta.startsWith(RUTA_USUARIOS)) {
            procesarAsignacion(exchange, ruta.substring(RUTA_USUARIOS.length()));
            return;
        }

        throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada.");
    }

    private void procesarColeccionRoles(HttpExchange exchange)
            throws IOException {
        String metodo = exchange.getRequestMethod();

        if ("GET".equalsIgnoreCase(metodo)) {
            IdentidadAutenticada identidad = requerirPermiso(
                    exchange,
                    Permiso.GESTIONAR_ROLES,
                    "CONSULTAR_ROLES",
                    "CONFIGURACION",
                    "ROLES");
            String roles = servicio.listar().stream()
                    .map(RolesHttpHandler::serializarRol)
                    .collect(Collectors.joining(",", "[", "]"));
            registrarOperacion(
                    identidad, "CONSULTAR_ROLES", "CONFIGURACION", "ROLES");
            responderJson(exchange, 200, roles);
            return;
        }

        if ("POST".equalsIgnoreCase(metodo)) {
            IdentidadAutenticada identidad = requerirPermiso(
                    exchange,
                    Permiso.GESTIONAR_ROLES,
                    "CREAR_ROL",
                    "ROL",
                    "NUEVO");
            DatosRol datos = parsearDatosRol(leerCuerpo(exchange));
            RolConfigurado rol = ejecutarRegistrandoRechazo(
                    identidad,
                    "CREAR_ROL",
                    "ROL",
                    "NUEVO",
                    () -> servicio.crear(datos.nombre(), datos.permisos()));
            registrarOperacion(identidad, "CREAR_ROL", "ROL", rol.getId());
            responderJson(exchange, 201, serializarRol(rol));
            return;
        }

        exchange.getResponseHeaders().set("Allow", "GET, POST");
        throw new ErrorHttp(
                405, "METODO_NO_PERMITIDO",
                "En esta ruta se permiten GET y POST.");
    }

    private void procesarRol(HttpExchange exchange, String id)
            throws IOException {
        if (id.isBlank() || id.contains("/")) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Rol no encontrado.");
        }

        String metodo = exchange.getRequestMethod();

        if ("PUT".equalsIgnoreCase(metodo)) {
            IdentidadAutenticada identidad =
                    requerirPermiso(
                            exchange,
                            Permiso.GESTIONAR_ROLES,
                            "ACTUALIZAR_ROL",
                            "ROL",
                            id);
            DatosRol datos = parsearDatosRol(leerCuerpo(exchange));
            RolConfigurado rol =
                    ejecutarRegistrandoRechazo(
                            identidad,
                            "ACTUALIZAR_ROL",
                            "ROL",
                            id,
                            () -> servicio.actualizar(
                                    id, datos.nombre(), datos.permisos()));
            registrarOperacion(
                    identidad, "ACTUALIZAR_ROL", "ROL", rol.getId());
            responderJson(exchange, 200, serializarRol(rol));
            return;
        }

        if ("DELETE".equalsIgnoreCase(metodo)) {
            IdentidadAutenticada identidad =
                    requerirPermiso(
                            exchange,
                            Permiso.GESTIONAR_ROLES,
                            "ELIMINAR_ROL",
                            "ROL",
                            id);
            ejecutarRegistrandoRechazo(
                            identidad,
                            "ELIMINAR_ROL",
                            "ROL",
                            id,
                            () -> servicio.eliminar(id));
            registrarOperacion(identidad, "ELIMINAR_ROL", "ROL", id);
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        exchange.getResponseHeaders().set("Allow", "PUT, DELETE");
        throw new ErrorHttp(
                405, "METODO_NO_PERMITIDO",
                "En esta ruta se permiten PUT y DELETE.");
    }

    private void procesarAsignacion(
            HttpExchange exchange, String restoRuta) throws IOException {
        String[] partes = restoRuta.split("/", -1);
        if (partes.length != 2
                || partes[0].isBlank()
                || !"rol".equals(partes[1])) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada.");
        }

        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "POST");
            throw new ErrorHttp(
                    405, "METODO_NO_PERMITIDO",
                    "En esta ruta se permite POST.");
        }

        IdentidadAutenticada identidad =
                requerirPermiso(
                        exchange,
                        Permiso.ASIGNAR_ROL_A_USUARIO,
                        "ASIGNAR_ROL_A_USUARIO",
                        "USUARIO",
                        partes[0]);
        String rolId = parsearRolId(leerCuerpo(exchange));
        ejecutarRegistrandoRechazo(
                identidad,
                "ASIGNAR_ROL_A_USUARIO",
                "USUARIO",
                partes[0],
                () -> servicio.asignarRolAUsuario(partes[0], rolId));
        registrarOperacion(
                identidad, "ASIGNAR_ROL_A_USUARIO", "USUARIO", partes[0]);
        responderJson(exchange, 200, "{\"exito\":true}");
    }

    private IdentidadAutenticada requerirPermiso(
            HttpExchange exchange,
            Permiso permiso,
            String operacion,
            String tipoRecurso,
            String recursoId) {
        List<String> cabeceras =
                exchange.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1) {
            registrarRechazo(
                    null, operacion, tipoRecurso, recursoId, "NO_AUTENTICADO");
            throw new ErrorHttp(
                    401, "NO_AUTENTICADO",
                    "Se requiere una sesión válida.");
        }

        Optional<IdentidadAutenticada> identidad =
                autenticadorSesion.autenticar(cabeceras.get(0));
        if (identidad.isEmpty()) {
            registrarRechazo(
                    null, operacion, tipoRecurso, recursoId, "NO_AUTENTICADO");
            throw new ErrorHttp(
                    401, "NO_AUTENTICADO",
                    "La sesión no es válida.");
        }

        IdentidadAutenticada usuario = identidad.orElseThrow();
        if (!autorizacionPermisos.tienePermiso(
                usuario.usuarioId(), permiso)) {
            registrarRechazo(
                    usuario, operacion, tipoRecurso, recursoId, "PROHIBIDO");
            throw new ErrorHttp(
                    403, "PROHIBIDO",
                    "No tienes permiso para realizar esta operación.");
        }
        return usuario;
    }

    private void registrarOperacion(
            IdentidadAutenticada identidad,
            String operacion,
            String tipoRecurso,
            String recursoId) {
        servicioAuditoria.registrar(
                identidad.usuarioId(),
                "",
                true,
                "OK",
                "API",
                operacion,
                tipoRecurso,
                recursoId);
    }

    private void registrarRechazo(
            IdentidadAutenticada identidad,
            String operacion,
            String tipoRecurso,
            String recursoId,
            String motivo) {
        servicioAuditoria.registrar(
                identidad == null ? "" : identidad.usuarioId(),
                "",
                false,
                motivo,
                "API",
                operacion,
                tipoRecurso,
                recursoId);
    }

    private <T> T ejecutarRegistrandoRechazo(
            IdentidadAutenticada identidad,
            String operacion,
            String tipoRecurso,
            String recursoId,
            Supplier<T> accion) {
        try {
            return accion.get();
        } catch (NoSuchElementException
                | IllegalArgumentException
                | IllegalStateException error) {
            registrarRechazo(
                    identidad,
                    operacion,
                    tipoRecurso,
                    recursoId,
                    motivoRechazo(error));
            throw error;
        }
    }

    private void ejecutarRegistrandoRechazo(
            IdentidadAutenticada identidad,
            String operacion,
            String tipoRecurso,
            String recursoId,
            Runnable accion) {
        try {
            accion.run();
        } catch (NoSuchElementException
                | IllegalArgumentException
                | IllegalStateException error) {
            registrarRechazo(
                    identidad,
                    operacion,
                    tipoRecurso,
                    recursoId,
                    motivoRechazo(error));
            throw error;
        }
    }

    private static String motivoRechazo(RuntimeException error) {
        if (error instanceof NoSuchElementException) {
            return "NO_ENCONTRADO";
        }
        if (error instanceof IllegalStateException) {
            return "CONFLICTO";
        }
        return "SOLICITUD_INVALIDA";
    }

    private String leerCuerpo(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readNBytes(MAX_CUERPO_BYTES + 1);
        if (bytes.length > MAX_CUERPO_BYTES) {
            throw new ErrorHttp(
                    413, "CUERPO_DEMASIADO_GRANDE",
                    "El cuerpo supera el tamaño máximo permitido.");
        }
        if (bytes.length == 0) {
            throw new IllegalArgumentException("El cuerpo JSON es obligatorio.");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private DatosRol parsearDatosRol(String json) {
        JsonReader reader = new JsonReader(json);
        reader.expect('{');

        String nombre = null;
        Set<Permiso> permisos = null;
        Set<String> campos = new LinkedHashSet<>();

        if (!reader.consume('}')) {
            while (true) {
                String campo = reader.readString();
                if (!campos.add(campo)) {
                    throw new IllegalArgumentException(
                            "El campo '" + campo + "' está repetido.");
                }
                reader.expect(':');

                switch (campo) {
                    case "nombre" -> nombre = reader.readString();
                    case "permisos" -> permisos = reader.readPermisos();
                    default -> throw new IllegalArgumentException(
                            "Campo JSON no reconocido: " + campo);
                }

                if (reader.consume(',')) {
                    continue;
                }
                reader.expect('}');
                break;
            }
        }

        reader.requireEnd();

        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del rol es obligatorio.");
        }
        if (permisos == null) {
            throw new IllegalArgumentException(
                    "La lista de permisos es obligatoria.");
        }

        return new DatosRol(nombre, permisos);
    }

    private String parsearRolId(String json) {
        JsonReader reader = new JsonReader(json);
        reader.expect('{');

        String rolId = null;
        Set<String> campos = new LinkedHashSet<>();

        if (!reader.consume('}')) {
            while (true) {
                String campo = reader.readString();
                if (!campos.add(campo)) {
                    throw new IllegalArgumentException(
                            "El campo '" + campo + "' está repetido.");
                }
                reader.expect(':');

                if (!"rolId".equals(campo)) {
                    throw new IllegalArgumentException(
                            "Campo JSON no reconocido: " + campo);
                }
                rolId = reader.readString();

                if (reader.consume(',')) {
                    continue;
                }
                reader.expect('}');
                break;
            }
        }

        reader.requireEnd();

        if (rolId == null || rolId.isBlank()) {
            throw new IllegalArgumentException("El campo rolId es obligatorio.");
        }
        return rolId;
    }

    private static String serializarRol(RolConfigurado rol) {
        String permisos = rol.getPermisos().stream()
                .map(Permiso::name)
                .sorted()
                .map(RolesHttpHandler::jsonString)
                .collect(Collectors.joining(","));

        return "{\"id\":" + jsonString(rol.getId())
                + ",\"nombre\":" + jsonString(rol.getNombre())
                + ",\"permisos\":[" + permisos + "]}";
    }

    private static String jsonString(String texto) {
        StringBuilder resultado = new StringBuilder("\"");
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '"' -> resultado.append("\\\"");
                case '\\' -> resultado.append("\\\\");
                case '\b' -> resultado.append("\\b");
                case '\f' -> resultado.append("\\f");
                case '\n' -> resultado.append("\\n");
                case '\r' -> resultado.append("\\r");
                case '\t' -> resultado.append("\\t");
                default -> {
                    if (c < 0x20) {
                        resultado.append(String.format("\\u%04x", (int) c));
                    } else {
                        resultado.append(c);
                    }
                }
            }
        }
        return resultado.append('"').toString();
    }

    private void responderJson(
            HttpExchange exchange, int estado, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(estado, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private void responderError(
            HttpExchange exchange, int estado, String codigo, String mensaje)
            throws IOException {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("exito", false);
        cuerpo.put("codigoError", codigo);
        cuerpo.put("mensaje", mensaje);
        responderJson(exchange, estado, JsonUtil.aJson(cuerpo));
    }

    private record DatosRol(String nombre, Set<Permiso> permisos) {
    }

    private static final class ErrorHttp extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final int estado;
        private final String codigo;

        private ErrorHttp(int estado, String codigo, String mensaje) {
            super(mensaje);
            this.estado = estado;
            this.codigo = codigo;
        }
    }

    private static final class JsonReader {
        private final String texto;
        private int indice;

        private JsonReader(String texto) {
            this.texto = Objects.requireNonNull(texto).trim();
        }

        private void expect(char esperado) {
            espacios();
            if (indice >= texto.length() || texto.charAt(indice) != esperado) {
                throw new IllegalArgumentException("El JSON tiene un formato inválido.");
            }
            indice++;
        }

        private boolean consume(char caracter) {
            espacios();
            if (indice < texto.length() && texto.charAt(indice) == caracter) {
                indice++;
                return true;
            }
            return false;
        }

        private String readString() {
            espacios();
            if (indice >= texto.length() || texto.charAt(indice) != '"') {
                throw new IllegalArgumentException(
                        "Se esperaba una cadena JSON.");
            }
            indice++;

            StringBuilder resultado = new StringBuilder();
            while (indice < texto.length()) {
                char c = texto.charAt(indice++);
                if (c == '"') {
                    return resultado.toString();
                }
                if (c < 0x20) {
                    throw new IllegalArgumentException(
                            "La cadena JSON contiene un carácter inválido.");
                }
                if (c != '\\') {
                    resultado.append(c);
                    continue;
                }
                if (indice >= texto.length()) {
                    throw new IllegalArgumentException(
                            "La cadena JSON tiene un escape incompleto.");
                }

                char escape = texto.charAt(indice++);
                switch (escape) {
                    case '"', '\\', '/' -> resultado.append(escape);
                    case 'b' -> resultado.append('\b');
                    case 'f' -> resultado.append('\f');
                    case 'n' -> resultado.append('\n');
                    case 'r' -> resultado.append('\r');
                    case 't' -> resultado.append('\t');
                    case 'u' -> resultado.append(leerUnicode());
                    default -> throw new IllegalArgumentException(
                            "La cadena JSON contiene un escape inválido.");
                }
            }
            throw new IllegalArgumentException("La cadena JSON no está cerrada.");
        }

        private char leerUnicode() {
            if (indice + 4 > texto.length()) {
                throw new IllegalArgumentException(
                        "El escape Unicode JSON está incompleto.");
            }
            int valor = 0;
            for (int i = 0; i < 4; i++) {
                int digito = Character.digit(texto.charAt(indice++), 16);
                if (digito < 0) {
                    throw new IllegalArgumentException(
                            "El escape Unicode JSON es inválido.");
                }
                valor = valor * 16 + digito;
            }
            return (char) valor;
        }

        private Set<Permiso> readPermisos() {
            expect('[');
            Set<Permiso> permisos = new LinkedHashSet<>();

            if (consume(']')) {
                return Set.copyOf(permisos);
            }

            while (true) {
                String nombrePermiso = readString();
                try {
                    permisos.add(Permiso.valueOf(nombrePermiso));
                } catch (IllegalArgumentException error) {
                    throw new IllegalArgumentException(
                            "Permiso desconocido: " + nombrePermiso, error);
                }

                if (consume(']')) {
                    return Set.copyOf(permisos);
                }
                expect(',');
            }
        }

        private void requireEnd() {
            espacios();
            if (indice != texto.length()) {
                throw new IllegalArgumentException(
                        "Hay contenido adicional después del objeto JSON.");
            }
        }

        private void espacios() {
            while (indice < texto.length()
                    && Character.isWhitespace(texto.charAt(indice))) {
                indice++;
            }
        }
    }
}
