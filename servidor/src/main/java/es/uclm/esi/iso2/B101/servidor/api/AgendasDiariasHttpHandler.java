package es.uclm.esi.iso2.B101.servidor.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorAgendasDiarias.Autorizacion;
import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias.AgendaDiaria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Controlador HTTP de la gestión de agendas diarias (CU17).
 *
 * <ul>
 *   <li>{@code GET /api/agendas/diarias?medicoId=&fecha=}: agenda del médico para ese día.</li>
 *   <li>{@code POST /api/agendas/diarias/bloqueos}: bloquea una franja.</li>
 *   <li>{@code GET /api/agendas/diarias/bloqueos/{id}}: consulta un bloqueo.</li>
 *   <li>{@code POST /api/agendas/diarias/bloqueos/{id}/anulacion}: anula un bloqueo.</li>
 * </ul>
 */
public final class AgendasDiariasHttpHandler implements HttpHandler {
    static final String RUTA_BASE = "/api/agendas/diarias";
    private static final String RUTA_BLOQUEOS = RUTA_BASE + "/bloqueos";
    private static final String SUFIJO_ANULACION = "/anulacion";
    private static final String TIPO_RECURSO = "AGENDA_DIARIA";

    private final ServicioAgendasDiarias servicio;
    private final AutorizadorAgendasDiarias autorizador;
    private final ServicioAuditoria servicioAuditoria;

    public AgendasDiariasHttpHandler(
            ServicioAgendasDiarias servicio,
            AutorizadorAgendasDiarias autorizador,
            ServicioAuditoria servicioAuditoria) {
        this.servicio = Objects.requireNonNull(servicio, "servicio no puede ser nulo");
        this.autorizador = Objects.requireNonNull(autorizador, "autorizador no puede ser nulo");
        this.servicioAuditoria = Objects.requireNonNull(
                servicioAuditoria, "servicioAuditoria no puede ser nulo");
    }

    public static void registrarEn(
            HttpServer servidor,
            ServicioAgendasDiarias servicio,
            AutorizadorAgendasDiarias autorizador,
            ServicioAuditoria servicioAuditoria) {
        Objects.requireNonNull(servidor, "servidor no puede ser nulo")
                .createContext(RUTA_BASE, new AgendasDiariasHttpHandler(servicio, autorizador, servicioAuditoria));
    }

    @Override
    public void handle(HttpExchange intercambio) throws IOException {
        String metodo = intercambio.getRequestMethod();
        String ruta = intercambio.getRequestURI().getPath();
        try {
            Autorizacion autorizacion = autorizador.autorizar(
                    intercambio.getRequestHeaders().getFirst("Authorization"));
            if (!autorizacion.autenticado()) {
                responder(intercambio, 401, JsonAgendasDiarias.error(autorizacion.motivo()));
                return;
            }
            if (!autorizacion.permitida()) {
                auditar(autorizacion.usuarioId(), false, autorizacion.motivo(), "ACCESO_AGENDA_DIARIA", ruta);
                responder(intercambio, 403, JsonAgendasDiarias.error(autorizacion.motivo()));
                return;
            }
            String usuarioId = autorizacion.usuarioId();
            try {
                enrutar(intercambio, metodo, ruta, usuarioId);
            } catch (MetodoNoPermitido ex) {
                responder(intercambio, 405, JsonAgendasDiarias.error(ex.getMessage()));
            } catch (IllegalArgumentException | DateTimeException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta, ruta);
                responder(intercambio, 400, JsonAgendasDiarias.error(ex.getMessage()));
            } catch (NoSuchElementException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta, ruta);
                responder(intercambio, 404, JsonAgendasDiarias.error(ex.getMessage()));
            } catch (IllegalStateException ex) {
                auditar(usuarioId, false, ex.getMessage(), metodo + " " + ruta, ruta);
                responder(intercambio, 409, JsonAgendasDiarias.error(ex.getMessage()));
            }
        } catch (RuntimeException ex) {
            responder(intercambio, 500, JsonAgendasDiarias.error("Error interno"));
        } finally {
            intercambio.close();
        }
    }

    private void enrutar(HttpExchange intercambio, String metodo, String ruta, String usuarioId)
            throws IOException {
        if (RUTA_BASE.equals(ruta)) {
            exigirMetodo(intercambio, metodo, "GET");
            consultarAgenda(intercambio, usuarioId);
        } else if (RUTA_BLOQUEOS.equals(ruta)) {
            exigirMetodo(intercambio, metodo, "POST");
            bloquear(intercambio, usuarioId);
        } else if (ruta.startsWith(RUTA_BLOQUEOS + "/")) {
            String resto = ruta.substring(RUTA_BLOQUEOS.length() + 1);
            if (resto.endsWith(SUFIJO_ANULACION)) {
                String id = identificador(resto.substring(0, resto.length() - SUFIJO_ANULACION.length()));
                exigirMetodo(intercambio, metodo, "POST");
                BloqueoAgenda anulado = servicio.anularBloqueo(id);
                auditar(usuarioId, true, "Bloqueo anulado", "ANULAR_BLOQUEO_AGENDA", anulado.getId());
                responder(intercambio, 200, JsonAgendasDiarias.bloqueo(anulado));
            } else {
                String id = identificador(resto);
                exigirMetodo(intercambio, metodo, "GET");
                responder(intercambio, 200, JsonAgendasDiarias.bloqueo(servicio.consultarBloqueo(id)));
            }
        } else {
            throw new NoSuchElementException("Ruta no encontrada");
        }
    }

    private void consultarAgenda(HttpExchange intercambio, String usuarioId) throws IOException {
        Map<String, String> consulta = leerConsulta(intercambio.getRequestURI().getRawQuery());
        String medicoId = consulta.get("medicoId");
        String fechaTexto = consulta.get("fecha");
        if (medicoId == null || fechaTexto == null) {
            throw new IllegalArgumentException("Los parámetros medicoId y fecha son obligatorios");
        }
        LocalDate fecha = JsonAgendasDiarias.fecha(fechaTexto);
        AgendaDiaria agenda = servicio.consultarAgendaDiaria(medicoId, fecha);
        auditar(usuarioId, true, "Agenda consultada", "CONSULTAR_AGENDA_DIARIA",
                agenda.medicoId() + "@" + agenda.fecha());
        responder(intercambio, 200, JsonAgendasDiarias.agenda(agenda));
    }

    private void bloquear(HttpExchange intercambio, String usuarioId) throws IOException {
        JsonAgendasDiarias.SolicitudBloqueo solicitud = JsonAgendasDiarias.parseBloqueo(leerCuerpo(intercambio));
        BloqueoAgenda bloqueo = servicio.bloquearFranja(
                solicitud.medicoId(),
                solicitud.fecha(),
                solicitud.horaInicio(),
                solicitud.horaFin(),
                solicitud.motivo(),
                usuarioId);
        auditar(usuarioId, true, "Franja bloqueada", "BLOQUEAR_FRANJA_AGENDA", bloqueo.getId());
        responder(intercambio, 201, JsonAgendasDiarias.bloqueo(bloqueo));
    }

    private static void exigirMetodo(HttpExchange intercambio, String metodo, String esperado) {
        if (!esperado.equals(metodo)) {
            intercambio.getResponseHeaders().set("Allow", esperado);
            throw new MetodoNoPermitido();
        }
    }

    private static String identificador(String crudo) {
        String id = URLDecoder.decode(crudo, StandardCharsets.UTF_8);
        if (id.isBlank() || id.contains("/")) {
            throw new NoSuchElementException("Bloqueo no encontrado");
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
            if (separador > 0) {
                String valor = URLDecoder.decode(par.substring(separador + 1), StandardCharsets.UTF_8);
                if (!valor.isBlank()) {
                    parametros.put(URLDecoder.decode(par.substring(0, separador), StandardCharsets.UTF_8), valor);
                }
            }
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
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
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

    /** Se traduce a 405 en {@link #handle}. */
    private static final class MetodoNoPermitido extends RuntimeException {
        private MetodoNoPermitido() {
            super("Método no permitido");
        }
    }
}
