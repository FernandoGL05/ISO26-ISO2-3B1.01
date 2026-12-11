package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorIntegraciones.Autorizacion;
import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import es.uclm.esi.iso2.B101.servidor.dominio.SistemaExterno;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioIntegraciones;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Controlador HTTP de la configuración de integraciones hospitalarias (CU26).
 *
 * <ul>
 *   <li>{@code GET /api/integraciones[?sistema=]}: lista las integraciones.</li>
 *   <li>{@code POST /api/integraciones}: crea una integración (inactiva).</li>
 *   <li>{@code GET /api/integraciones/{id}}: consulta una integración.</li>
 *   <li>{@code PUT /api/integraciones/{id}}: modifica su configuración.</li>
 *   <li>{@code POST /api/integraciones/{id}/activacion}: la activa.</li>
 *   <li>{@code POST /api/integraciones/{id}/desactivacion}: la desactiva.</li>
 * </ul>
 */
public final class IntegracionesHttpHandler implements HttpHandler {
    static final String RUTA_BASE = "/api/integraciones";
    private static final String SUFIJO_ACTIVACION = "/activacion";
    private static final String SUFIJO_DESACTIVACION = "/desactivacion";
    private static final String TIPO_RECURSO = "INTEGRACION_HOSPITALARIA";
    private static final int MAX_CUERPO = 16 * 1024;

    private final ServicioIntegraciones servicio;
    private final AutorizadorIntegraciones autorizador;
    private final ServicioAuditoria servicioAuditoria;

    public IntegracionesHttpHandler(
            ServicioIntegraciones servicio,
            AutorizadorIntegraciones autorizador,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.servicioAuditoria = Objects.requireNonNull(
                servicioAuditoria, "servicioAuditoria no puede ser nulo");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioIntegraciones servicio,
            AutorizadorIntegraciones autorizador,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(RUTA_BASE, new IntegracionesHttpHandler(servicio, autorizador, servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        String metodo = intercambio.getRequestMethod();
        String ruta = intercambio.getRequestURI().getPath();
        try {
            Autorizacion autorizacion = autorizador.autorizar(
                    intercambio.getRequestHeaders().getFirst("Authorization"));
            if (!autorizacion.autenticado()) {
                responder(intercambio, 401, JsonIntegraciones.error(autorizacion.motivo()));
                return;
            }
            if (!autorizacion.permitida()) {
                auditar(autorizacion.usuarioId(), false, autorizacion.motivo(), "ACCESO_INTEGRACIONES", ruta);
                responder(intercambio, 403, JsonIntegraciones.error(autorizacion.motivo()));
                return;
            }
            String usuarioId = autorizacion.usuarioId();
            try {
                enrutar(intercambio, metodo, ruta, usuarioId);
            } catch (MetodoNoPermitido ex) {
                responder(intercambio, 405, JsonIntegraciones.error(ex.getMessage()));
            } catch (IllegalArgumentException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta, ruta);
                responder(intercambio, 400, JsonIntegraciones.error(ex.getMessage()));
            } catch (NoSuchElementException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta, ruta);
                responder(intercambio, 404, JsonIntegraciones.error(ex.getMessage()));
            } catch (IllegalStateException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta, ruta);
                responder(intercambio, 409, JsonIntegraciones.error(ex.getMessage()));
            }
        } catch (RuntimeException ex) {
            responder(intercambio, 500, JsonIntegraciones.error("Error interno"));
        } finally {
            intercambio.close();
        }
    }

    private void enrutar(HttpExchange intercambio, String metodo, String ruta, String usuarioId)
            throws IOException {
        if (RUTA_BASE.equals(ruta)) {
            if ("GET".equals(metodo)) {
                listar(intercambio, usuarioId);
            } else if ("POST".equals(metodo)) {
                exigirSinConsulta(intercambio);
                crear(intercambio, usuarioId);
            } else {
                throw new MetodoNoPermitido(intercambio, "GET, POST");
            }
            return;
        }
        if (!ruta.startsWith(RUTA_BASE + "/")) {
            throw new NoSuchElementException("Ruta no encontrada");
        }
        exigirSinConsulta(intercambio);
        String resto = ruta.substring(RUTA_BASE.length() + 1);
        if (resto.endsWith(SUFIJO_ACTIVACION)) {
            String id = identificador(resto.substring(0, resto.length() - SUFIJO_ACTIVACION.length()));
            exigirMetodo(intercambio, metodo, "POST");
            IntegracionHospitalaria activa = servicio.activar(id, usuarioId);
            auditar(usuarioId, true, "Integración activada", "ACTIVAR_INTEGRACION", activa.getId());
            responder(intercambio, 200, JsonIntegraciones.integracion(activa));
        } else if (resto.endsWith(SUFIJO_DESACTIVACION)) {
            String id = identificador(resto.substring(0, resto.length() - SUFIJO_DESACTIVACION.length()));
            exigirMetodo(intercambio, metodo, "POST");
            IntegracionHospitalaria inactiva = servicio.desactivar(id, usuarioId);
            auditar(usuarioId, true, "Integración desactivada", "DESACTIVAR_INTEGRACION", inactiva.getId());
            responder(intercambio, 200, JsonIntegraciones.integracion(inactiva));
        } else {
            String id = identificador(resto);
            if ("GET".equals(metodo)) {
                IntegracionHospitalaria integracion = servicio.consultar(id);
                auditar(usuarioId, true, "Integración consultada", "CONSULTAR_INTEGRACION", id);
                responder(intercambio, 200, JsonIntegraciones.integracion(integracion));
            } else if ("PUT".equals(metodo)) {
                modificar(intercambio, id, usuarioId);
            } else {
                throw new MetodoNoPermitido(intercambio, "GET, PUT");
            }
        }
    }

    private void listar(HttpExchange intercambio, String usuarioId) throws IOException {
        Map<String, String> consulta = leerConsulta(intercambio.getRequestURI().getRawQuery());
        if (!consulta.keySet().stream().allMatch("sistema"::equals)) {
            throw new IllegalArgumentException("Solo se admite el parámetro sistema");
        }
        SistemaExterno sistema = consulta.containsKey("sistema")
                ? JsonIntegraciones.sistema(consulta.get("sistema"))
                : null;
        var integraciones = servicio.listar(sistema);
        auditar(usuarioId, true, "Integraciones consultadas", "CONSULTAR_INTEGRACIONES",
                sistema == null ? "TODAS" : sistema.name());
        responder(intercambio, 200, JsonIntegraciones.lista(integraciones));
    }

    private void crear(HttpExchange intercambio, String usuarioId) throws IOException {
        JsonIntegraciones.SolicitudIntegracion solicitud =
                JsonIntegraciones.parseCreacion(leerCuerpo(intercambio));
        IntegracionHospitalaria creada = servicio.crear(
                solicitud.nombre(),
                solicitud.sistema(),
                solicitud.protocolo(),
                solicitud.urlEndpoint(),
                solicitud.timeoutSegundos(),
                usuarioId);
        auditar(usuarioId, true, "Integración creada", "CREAR_INTEGRACION", creada.getId());
        responder(intercambio, 201, JsonIntegraciones.integracion(creada));
    }

    private void modificar(HttpExchange intercambio, String id, String usuarioId) throws IOException {
        JsonIntegraciones.SolicitudIntegracion solicitud =
                JsonIntegraciones.parseModificacion(leerCuerpo(intercambio));
        if (solicitud.sistema() != null && solicitud.sistema() != servicio.consultar(id).getSistema()) {
            throw new IllegalArgumentException("No se puede cambiar el sistema de una integración");
        }
        IntegracionHospitalaria modificada = servicio.actualizar(
                id,
                solicitud.nombre(),
                solicitud.protocolo(),
                solicitud.urlEndpoint(),
                solicitud.timeoutSegundos(),
                usuarioId);
        auditar(usuarioId, true, "Integración modificada", "ACTUALIZAR_INTEGRACION", modificada.getId());
        responder(intercambio, 200, JsonIntegraciones.integracion(modificada));
    }

    private static void exigirMetodo(HttpExchange intercambio, String metodo, String esperado) {
        if (!esperado.equals(metodo)) {
            throw new MetodoNoPermitido(intercambio, esperado);
        }
    }

    private static void exigirSinConsulta(HttpExchange intercambio) {
        if (intercambio.getRequestURI().getRawQuery() != null) {
            throw new IllegalArgumentException("Esta ruta no admite parámetros de consulta");
        }
    }

    private static String identificador(String crudo) {
        String id = URLDecoder.decode(crudo, StandardCharsets.UTF_8);
        if (id.isBlank() || id.contains("/")) {
            throw new NoSuchElementException("Ruta no encontrada");
        }
        return id;
    }

    private static Map<String, String> leerConsulta(String consulta) {
        Map<String, String> parametros = new HashMap<>();
        if (consulta == null || consulta.isBlank()) {
            return parametros;
        }
        for (String par : consulta.split("&")) {
            int separador = par.indexOf('=');
            String clave = URLDecoder.decode(separador < 0 ? par : par.substring(0, separador), StandardCharsets.UTF_8);
            String valor = separador < 0 ? "" : URLDecoder.decode(par.substring(separador + 1), StandardCharsets.UTF_8);
            if (valor.isBlank()) {
                throw new IllegalArgumentException("El parámetro " + clave + " no puede estar vacío");
            }
            parametros.put(clave, valor);
        }
        return parametros;
    }

    private void auditar(String usuarioId, boolean exito, String motivo, String operacion, String recursoId) {
        servicioAuditoria.registrar(
                usuarioId == null ? "" : usuarioId,
                "",
                exito,
                motivo == null ? "" : motivo,
                RUTA_BASE,
                operacion,
                TIPO_RECURSO,
                recursoId == null ? "" : recursoId);
    }

    private static String leerCuerpo(HttpExchange intercambio) throws IOException {
        try (InputStream entrada = intercambio.getRequestBody()) {
            byte[] datos = entrada.readNBytes(MAX_CUERPO + 1);
            if (datos.length > MAX_CUERPO) {
                throw new IllegalArgumentException("El cuerpo supera el tamaño permitido");
            }
            return new String(datos, StandardCharsets.UTF_8);
        }
    }

    private static void responder(HttpExchange intercambio, int estado, String json) throws IOException {
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        try (OutputStream salida = intercambio.getResponseBody()) {
            salida.write(cuerpo);
        }
    }

    /** Se traduce a 405 en {@link #handle}, con la cabecera Allow ya puesta. */
    private static final class MetodoNoPermitido extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private MetodoNoPermitido(HttpExchange intercambio, String permitidos) {
            super("Método no permitido");
            intercambio.getResponseHeaders().set("Allow", permitidos);
        }
    }
}
