package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasSolicitudes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class EstadisticasSolicitudesHttpHandler implements HttpHandler {
    private static final String RUTA = "/api/estadisticas-solicitudes";
    private static final System.Logger LOGGER =
            System.getLogger(EstadisticasSolicitudesHttpHandler.class.getName());

    private final ServicioEstadisticasSolicitudes servicio;
    private final AutorizadorPrescripcionesDiagnosticas autorizador;
    private final ServicioAuditoria auditoria;

    public EstadisticasSolicitudesHttpHandler(
            ServicioEstadisticasSolicitudes servicio,
            AutorizadorPrescripcionesDiagnosticas autorizador,
            ServicioAuditoria auditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.auditoria = Objects.requireNonNull(auditoria, "auditoria no puede ser nula");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioEstadisticasSolicitudes servicio,
            AutorizadorPrescripcionesDiagnosticas autorizador,
            ServicioAuditoria auditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(
                        RUTA,
                        new EstadisticasSolicitudesHttpHandler(servicio, autorizador, auditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        try {
            procesar(intercambio);
        } catch (ErrorHttp error) {
            responderError(intercambio, error.estado, error.codigo, error.getMessage());
        } catch (IllegalArgumentException error) {
            responderError(
                    intercambio, 400, "SOLICITUD_INVALIDA",
                    "La solicitud contiene datos inválidos");
        } catch (RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Error consultando estadísticas de solicitudes", error);
            responderError(
                    intercambio, 500, "ERROR_INTERNO",
                    "No se pudieron consultar las estadísticas");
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
        if (intercambio.getRequestURI().getRawQuery() != null) {
            throw new ErrorHttp(400, "SOLICITUD_INVALIDA", "No se admiten parámetros de consulta");
        }
        AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad =
                autenticarMedico(intercambio);
        ServicioEstadisticasSolicitudes.EstadisticasSolicitudes estadisticas =
                servicio.consultar(identidad.medicoId());
        registrarAuditoria(identidad, true, "OK");
        responderJson(intercambio, 200, JsonEstadisticasSolicitudes.serializar(estadisticas));
    }

    private AutorizadorPrescripcionesDiagnosticas.IdentidadMedico autenticarMedico(
            HttpExchange intercambio) {
        List<String> cabeceras = intercambio.getRequestHeaders().get("Authorization");
        if (cabeceras == null || cabeceras.size() != 1 || !esBearerValido(cabeceras.get(0))) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "Se requiere una sesión válida");
        }
        Optional<AutorizadorPrescripcionesDiagnosticas.IdentidadMedico> identidad =
                autorizador.autenticar(cabeceras.get(0));
        if (identidad.isEmpty()) {
            throw new ErrorHttp(401, "NO_AUTENTICADO", "La sesión no es válida");
        }
        AutorizadorPrescripcionesDiagnosticas.IdentidadMedico medico = identidad.orElseThrow();
        if (!medico.tieneRolMedico() || medico.medicoId() == null || medico.medicoId().isBlank()) {
            String motivo = medico.tieneRolMedico()
                    ? "MEDICO_NO_ASOCIADO"
                    : "ROL_MEDICO_REQUERIDO";
            registrarAuditoria(medico, false, motivo);
            throw new ErrorHttp(403, "PROHIBIDO", "Se requiere el rol MEDICO");
        }
        return medico;
    }

    private void registrarAuditoria(
            AutorizadorPrescripcionesDiagnosticas.IdentidadMedico identidad,
            boolean exito,
            String motivo) {
        auditoria.registrar(
                identidad.usuarioId(),
                "",
                exito,
                motivo,
                "API",
                "CONSULTAR_ESTADISTICAS_SOLICITUDES",
                "ESTADISTICAS_SOLICITUDES",
                identidad.medicoId() == null ? RUTA : identidad.medicoId());
    }

    private static boolean esBearerValido(String cabecera) {
        if (cabecera == null || cabecera.length() <= 7
                || !cabecera.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return false;
        }
        String token = cabecera.substring(7);
        return !token.isBlank() && token.chars().noneMatch(Character::isWhitespace);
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
            HttpExchange intercambio, int estado, String codigo, String mensaje)
            throws IOException {
        responderJson(intercambio, estado, JsonPrescripcionesPruebas.error(codigo, mensaje));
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
