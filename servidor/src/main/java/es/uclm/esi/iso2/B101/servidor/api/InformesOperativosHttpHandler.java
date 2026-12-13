package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * API HTTP de los informes operativos (RF19 / CU19).
 *
 * <p>{@code GET /api/informes-operativos?desde=AAAA-MM-DD&hasta=AAAA-MM-DD}. Solo el rol
 * ADMISION. Es de solo lectura y cada consulta, permitida o denegada, queda auditada (CU25).</p>
 */
public final class InformesOperativosHttpHandler implements HttpHandler {
    static final String RUTA = "/api/informes-operativos";
    private static final String OPERACION = "GENERAR_INFORME_OPERATIVO";
    private static final String TIPO_RECURSO = "INFORMES_OPERATIVOS";
    private static final int LONGITUD_MAXIMA_CONSULTA = 256;
    private static final System.Logger LOGGER =
            System.getLogger(InformesOperativosHttpHandler.class.getName());

    private final ServicioInformesOperativos servicio;
    private final AutorizadorInformesOperativos autorizador;
    private final ServicioAuditoria auditoria;

    public InformesOperativosHttpHandler(
            ServicioInformesOperativos servicio,
            AutorizadorInformesOperativos autorizador,
            ServicioAuditoria auditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria no puede ser nula");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioInformesOperativos servicio,
            AutorizadorInformesOperativos autorizador,
            ServicioAuditoria auditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(RUTA, new InformesOperativosHttpHandler(servicio, autorizador, auditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(intercambio, error.estado, error.codigo, error.getMessage());
        } catch (IllegalArgumentException error) {
            responderError(intercambio, 400, "SOLICITUD_INVALIDA", error.getMessage());
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error generando el informe operativo", error);
            responderError(intercambio, 500, "ERROR_INTERNO", "No se pudo generar el informe");
        } finally {
            intercambio.close();
        }
    }

    private void procesar(HttpExchange intercambio) throws IOException {
        if (!RUTA.equals(intercambio.getRequestURI().getRawPath())) {
            throw new ErrorHttp(404, "NO_ENCONTRADO", "Ruta no encontrada");
        }
        if (!"GET".equals(intercambio.getRequestMethod())) {
            intercambio.getResponseHeaders().set("Allow", "GET");
            throw new ErrorHttp(405, "METODO_NO_PERMITIDO", "Método HTTP no permitido");
        }
        List<String> cabeceras = intercambio.getRequestHeaders().get("Authorization");
        String cabecera = cabeceras == null || cabeceras.size() != 1 ? null : cabeceras.get(0);
        AutorizadorInformesOperativos.Autorizacion autorizacion = autorizador.autorizar(cabecera);
        if (!autorizacion.autenticado()) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "Se requiere una sesión válida");
        }
        if (!autorizacion.permitida()) {
            registrarAuditoria(autorizacion.usuarioId(), false, "ROL_ADMISION_REQUERIDO", RUTA);
            throw new ErrorHttp(403, "PROHIBIDO", "Se requiere el rol ADMISION");
        }
        Map<String, String> parametros = leerParametros(intercambio.getRequestURI().getRawQuery());
        LocalDate desde = leerFecha(parametros, "desde");
        LocalDate hasta = leerFecha(parametros, "hasta");
        ServicioInformesOperativos.InformeOperativo informe = servicio.generar(desde, hasta);
        registrarAuditoria(autorizacion.usuarioId(), true, "OK", desde + "/" + hasta);
        responderJson(intercambio, 200, JsonInformesOperativos.serializar(informe));
    }

    /** Solo se admiten los parámetros {@code desde} y {@code hasta}, una vez cada uno. */
    static Map<String, String> leerParametros(String consulta) {
        if (consulta == null || consulta.isEmpty()) {
            throw new IllegalArgumentException("Los parámetros desde y hasta son obligatorios");
        }
        if (consulta.length() > LONGITUD_MAXIMA_CONSULTA) {
            throw new IllegalArgumentException("La consulta es demasiado larga");
        }
        Map<String, String> parametros = new HashMap<>();
        for (String par : consulta.split("&", -1)) {
            int igual = par.indexOf('=');
            if (igual <= 0) {
                throw new IllegalArgumentException("Parámetro mal formado");
            }
            String nombre = URLDecoder.decode(par.substring(0, igual), StandardCharsets.UTF_8);
            String valor = URLDecoder.decode(par.substring(igual + 1), StandardCharsets.UTF_8);
            if (!"desde".equals(nombre) && !"hasta".equals(nombre)) {
                throw new IllegalArgumentException("Parámetro no admitido: " + nombre);
            }
            if (parametros.put(nombre, valor) != null) {
                throw new IllegalArgumentException("Parámetro repetido: " + nombre);
            }
        }
        return parametros;
    }

    private static LocalDate leerFecha(Map<String, String> parametros, String nombre) {
        String valor = parametros.get(nombre);
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El parámetro " + nombre + " es obligatorio");
        }
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException(
                    "El parámetro " + nombre + " debe ser una fecha AAAA-MM-DD");
        }
    }

    private void registrarAuditoria(String usuarioId, boolean exito, String motivo, String recurso) {
        auditoria.registrar(usuarioId, "", exito, motivo, "API", OPERACION, TIPO_RECURSO, recurso);
    }

    private static void responderJson(HttpExchange intercambio, int estado, String json)
            throws IOException {
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        intercambio.getResponseHeaders().set("Cache-Control", "no-store");
        intercambio.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        intercambio.sendResponseHeaders(estado, cuerpo.length);
        intercambio.getResponseBody().write(cuerpo);
    }

    private static void responderError(
            HttpExchange intercambio, int estado, String codigo, String mensaje) throws IOException {
        responderJson(intercambio, estado, JsonPrescripcionesPruebas.error(codigo, mensaje));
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
}
