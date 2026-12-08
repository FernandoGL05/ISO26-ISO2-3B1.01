package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoPrueba;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion.IdentidadAutenticada;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioTiposPrueba;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Handler HTTP/REST para la configuración del catálogo de tipos de prueba (CU20 / RF20).
 */
public final class TiposPruebaHttpHandler implements HttpHandler {

    private static final String RUTA = "/api/tipos-prueba";
    private static final int MAX_CUERPO_BYTES = 16 * 1024;
    private static final Set<String> PARAMETROS_LISTA = Set.of("soloActivos");
    private static final System.Logger LOGGER = System.getLogger(TiposPruebaHttpHandler.class.getName());

    private final ServicioTiposPrueba servicio;
    private final AutorizadorTiposPrueba autorizador;
    private final ServicioAuditoria auditoria;

    public TiposPruebaHttpHandler(ServicioTiposPrueba servicio, AutorizadorTiposPrueba autorizador) {
        this(servicio, autorizador, null);
    }

    public TiposPruebaHttpHandler(
            ServicioTiposPrueba servicio,
            AutorizadorTiposPrueba autorizador,
            ServicioAuditoria auditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.auditoria = auditoria;
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioTiposPrueba servicio,
            AutorizadorTiposPrueba autorizador,
            ServicioAuditoria auditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(RUTA, new TiposPruebaHttpHandler(servicio, autorizador, auditoria));
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioTiposPrueba servicio,
            AutorizadorTiposPrueba autorizador) {
        registrarEn(servidor, servicio, autorizador, null);
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(intercambio, error.estado, error.codigo, error.getMessage());
        } catch (IllegalArgumentException error) {
            responderError(intercambio, 400, "SOLICITUD_INVALIDA", error.getMessage());
        } catch (NoSuchElementException error) {
            responderError(intercambio, 404, "NO_ENCONTRADO", error.getMessage());
        } catch (IllegalStateException error) {
            responderError(intercambio, 409, "CONFLICTO", error.getMessage());
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error inesperado en CU20 tipos-prueba", error);
            responderError(intercambio, 500, "ERROR_INTERNO", "Error interno del servidor");
        } finally {
            intercambio.close();
        }
    }

    private void procesar(HttpExchange intercambio) throws IOException {
        String ruta = intercambio.getRequestURI().getRawPath();
        String metodo = intercambio.getRequestMethod();
        String query = intercambio.getRequestURI().getRawQuery();
        IdentidadAutenticada identidad = autenticarAdministrador(intercambio, ruta);

        if (RUTA.equals(ruta)) {
            switch (metodo) {
                case "GET" -> listar(intercambio, query, identidad);
                case "POST" -> crear(intercambio, query, identidad);
                default -> {
                    intercambio.getResponseHeaders().set("Allow", "GET, POST");
                    throw new ErrorHttp(405, "METODO_NO_PERMITIDO", "Método HTTP no permitido");
                }
            }
            return;
        }

        if (!ruta.startsWith(RUTA + "/")) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada");
        }
        String resto = ruta.substring(RUTA.length() + 1);
        if (resto.endsWith("/estado")) {
            String id = resto.substring(0, resto.length() - "/estado".length());
            if (id.isBlank() || id.contains("/")) {
                throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada");
            }
            if (!"POST".equals(metodo)) {
                intercambio.getResponseHeaders().set("Allow", "POST");
                throw new ErrorHttp(405, "METODO_NO_PERMITIDO", "Método HTTP no permitido");
            }
            if (query != null) {
                throw new IllegalArgumentException("No se admiten parámetros de consulta");
            }
            boolean activo = JsonTiposPrueba.parsearEstado(leerCuerpoJson(intercambio));
            TipoPrueba actualizado = servicio.cambiarEstado(id, activo);
            registrarAuditoriaExito(identidad, "CAMBIAR_ESTADO_TIPO_PRUEBA", actualizado.getId());
            responderJson(intercambio, 200, JsonTiposPrueba.serializar(actualizado));
            return;
        }

        if (resto.isBlank() || resto.contains("/")) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada");
        }
        if (query != null) {
            throw new IllegalArgumentException("No se admiten parámetros de consulta");
        }
        switch (metodo) {
            case "GET" -> {
                TipoPrueba encontrado = servicio.obtenerPorId(resto);
                registrarAuditoriaExito(identidad, "CONSULTAR_TIPO_PRUEBA", encontrado.getId());
                responderJson(intercambio, 200, JsonTiposPrueba.serializar(encontrado));
            }
            case "PUT" -> {
                JsonTiposPrueba.DatosTipoPrueba datos = JsonTiposPrueba.parsear(leerCuerpoJson(intercambio));
                TipoPrueba actualizado = servicio.actualizarTipoPrueba(
                        resto,
                        datos.nombre(),
                        datos.modalidad(),
                        datos.equipoRequerido(),
                        datos.salaRequerida(),
                        datos.duracionEstimadaMinutos(),
                        datos.preparacionPrevia(),
                        datos.requiereContraste(),
                        datos.requiereConsentimientoInformado(),
                        datos.requisitosSeguridad(),
                        datos.prioridad(),
                        datos.admiteSeguimientoPeriodico());
                registrarAuditoriaExito(identidad, "ACTUALIZAR_TIPO_PRUEBA", actualizado.getId());
                responderJson(intercambio, 200, JsonTiposPrueba.serializar(actualizado));
            }
            default -> {
                intercambio.getResponseHeaders().set("Allow", "GET, PUT");
                throw new ErrorHttp(405, "METODO_NO_PERMITIDO", "Método HTTP no permitido");
            }
        }
    }

    private void listar(HttpExchange intercambio, String query, IdentidadAutenticada identidad)
            throws IOException {
        Map<String, String> params = leerParametrosOpcionales(query);
        boolean soloActivos = false;
        if (params.containsKey("soloActivos")) {
            String valor = params.get("soloActivos");
            if (!"true".equalsIgnoreCase(valor) && !"false".equalsIgnoreCase(valor)) {
                throw new IllegalArgumentException("soloActivos debe ser true o false");
            }
            soloActivos = Boolean.parseBoolean(valor);
        }
        List<TipoPrueba> tipos = soloActivos ? servicio.listarActivos() : servicio.listarTodos();
        registrarAuditoriaExito(identidad, "LISTAR_TIPOS_PRUEBA", RUTA);
        responderJson(intercambio, 200, JsonTiposPrueba.serializarLista(tipos));
    }

    private void crear(HttpExchange intercambio, String query, IdentidadAutenticada identidad)
            throws IOException {
        if (query != null) {
            throw new IllegalArgumentException("No se admiten parámetros de consulta");
        }
        JsonTiposPrueba.DatosTipoPrueba datos = JsonTiposPrueba.parsear(leerCuerpoJson(intercambio));
        TipoPrueba creado = servicio.crearTipoPrueba(
                datos.nombre(),
                datos.modalidad(),
                datos.equipoRequerido(),
                datos.salaRequerida(),
                datos.duracionEstimadaMinutos(),
                datos.preparacionPrevia(),
                datos.requiereContraste(),
                datos.requiereConsentimientoInformado(),
                datos.requisitosSeguridad(),
                datos.prioridad(),
                datos.admiteSeguimientoPeriodico());
        registrarAuditoriaExito(identidad, "CREAR_TIPO_PRUEBA", creado.getId());
        responderJson(intercambio, 201, JsonTiposPrueba.serializar(creado));
    }

    private IdentidadAutenticada autenticarAdministrador(HttpExchange intercambio, String ruta) {
        List<String> cabeceras = intercambio.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1 || !esBearerValido(cabeceras.get(0))) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "Se requiere una sesión válida");
        }
        Optional<IdentidadAutenticada> identidadOpt = autorizador.autenticar(cabeceras.get(0));
        if (identidadOpt.isEmpty()) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "La sesión no es válida");
        }
        IdentidadAutenticada identidad = identidadOpt.orElseThrow();
        if (identidad.rol() != Rol.ADMINISTRADOR) {
            if (auditoria != null) {
                auditoria.registrar(
                        identidad.usuarioId(), "", false, "ROL_ADMINISTRADOR_REQUERIDO",
                        "HTTP", "CONFIGURAR_TIPOS_PRUEBA", "TIPO_PRUEBA", ruta);
            }
            throw new ErrorHttp(403, "PROHIBIDO", "Se requiere el rol ADMINISTRADOR");
        }
        return identidad;
    }

    private void registrarAuditoriaExito(IdentidadAutenticada identidad, String operacion, String recursoId) {
        if (auditoria != null) {
            auditoria.registrar(
                    identidad.usuarioId(), "", true, "OK",
                    "HTTP", operacion, "TIPO_PRUEBA", recursoId);
        }
    }

    private static boolean esBearerValido(String cabecera) {
        if (cabecera == null || cabecera.length() <= 7
                || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        String token = cabecera.substring(7);
        return !token.isBlank() && token.chars().noneMatch(Character::isWhitespace);
    }

    private static String leerCuerpoJson(HttpExchange intercambio) throws IOException {
        List<String> tipos = intercambio.getRequestHeaders().get("Content-Type");
        if (tipos == null || tipos.size() != 1 || !esTipoJson(tipos.get(0))) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "El cuerpo debe utilizar application/json");
        }
        byte[] cuerpo = intercambio.getRequestBody().readNBytes(MAX_CUERPO_BYTES + 1);
        if (cuerpo.length > MAX_CUERPO_BYTES) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "El cuerpo supera el tamaño permitido");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(cuerpo))
                    .toString();
        } catch (CharacterCodingException error) {
            throw new IllegalArgumentException("El cuerpo debe estar codificado en UTF-8", error);
        }
    }

    private static boolean esTipoJson(String valor) {
        int parametros = valor.indexOf(';');
        String tipo = parametros < 0 ? valor.trim() : valor.substring(0, parametros).trim();
        return "application/json".equalsIgnoreCase(tipo);
    }

    private static Map<String, String> leerParametrosOpcionales(String consulta) {
        Map<String, String> parametros = new HashMap<>();
        if (consulta == null || consulta.isBlank()) {
            return parametros;
        }
        for (String par : consulta.split("&", -1)) {
            int separador = par.indexOf('=');
            if (separador <= 0) {
                throw new IllegalArgumentException("Parámetro de consulta no válido");
            }
            String nombre = URLDecoder.decode(par.substring(0, separador), StandardCharsets.UTF_8);
            String valor = URLDecoder.decode(par.substring(separador + 1), StandardCharsets.UTF_8);
            if (!PARAMETROS_LISTA.contains(nombre) || valor.isBlank()
                    || parametros.putIfAbsent(nombre, valor) != null) {
                throw new IllegalArgumentException("Parámetros de consulta no válidos");
            }
        }
        return parametros;
    }

    private static void responderJson(HttpExchange intercambio, int estado, String json) throws IOException {
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }

    private static void responderError(HttpExchange intercambio, int estado, String codigo, String mensaje)
            throws IOException {
        responderJson(intercambio, estado, JsonTiposPrueba.error(codigo, mensaje));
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
