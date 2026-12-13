package es.uclm.esi.iso2.B101.cliente.cu27;

import es.uclm.esi.iso2.B101.cliente.comunicacion.JsonClienteUtil;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Cliente HTTP del administrador para generar estadísticas globales y reportes de uso (CU27 / RF27).
 */
public final class ClienteEstadisticasGlobalesHttp implements AutoCloseable {
    private static final String RUTA_GLOBALES = "/api/estadisticas/globales";
    private static final String RUTA_REPORTES = "/api/estadisticas/reportes";

    private final URI baseUri;
    private final HttpClient httpClient;

    public ClienteEstadisticasGlobalesHttp(URI baseUri) {
        this(baseUri, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
    }

    ClienteEstadisticasGlobalesHttp(URI baseUri, HttpClient httpClient) {
        Objects.requireNonNull(baseUri, "baseUri no puede ser nulo");
        String esquema = baseUri.getScheme();
        if (!"http".equalsIgnoreCase(esquema) && !"https".equalsIgnoreCase(esquema)) {
            throw new IllegalArgumentException("baseUri debe usar http o https");
        }
        this.baseUri = baseUri;
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient no puede ser nulo");
    }

    public EstadisticasGlobalesCliente obtenerEstadisticasGlobales(String token) {
        HttpResponse<String> respuesta = enviar("GET", RUTA_GLOBALES, token, null);
        exigir(respuesta, 200);
        return aEstadisticas(new LectorJson(respuesta.body()).leerObjeto());
    }

    public ReporteUsoCliente generarReporteUso(String token, SolicitudReporteUsoCliente solicitud) {
        Objects.requireNonNull(solicitud, "solicitud no puede ser nula");
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("titulo", solicitud.titulo());
        campos.put("fechaDesde", solicitud.fechaDesde().toString());
        campos.put("fechaHasta", solicitud.fechaHasta().toString());
        campos.put("tipoRecursoFiltro", solicitud.tipoRecursoFiltro());
        campos.put("operacionFiltro", solicitud.operacionFiltro());
        campos.put("resultadoFiltro",
                solicitud.resultadoFiltro() == null ? "TODOS" : solicitud.resultadoFiltro());
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA_REPORTES, token, JsonClienteUtil.aJson(campos));
        exigir(respuesta, 201);
        return aReporte(new LectorJson(respuesta.body()).leerObjeto());
    }

    public List<ReporteUsoCliente> listarReportesUso(String token) {
        HttpResponse<String> respuesta = enviar("GET", RUTA_REPORTES, token, null);
        exigir(respuesta, 200);
        List<ReporteUsoCliente> reportes = new ArrayList<>();
        for (Object elemento : new LectorJson(respuesta.body()).leerLista()) {
            reportes.add(aReporte((Map<?, ?>) elemento));
        }
        return List.copyOf(reportes);
    }

    public ReporteUsoCliente obtenerReporteUso(String token, String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id no puede ser nulo ni estar vacío");
        }
        String segmento = URLEncoder.encode(id.trim(), StandardCharsets.UTF_8).replace("+", "%20");
        HttpResponse<String> respuesta = enviar("GET", RUTA_REPORTES + "/" + segmento, token, null);
        exigir(respuesta, 200);
        return aReporte(new LectorJson(respuesta.body()).leerObjeto());
    }

    @Override
    public void close() {
        httpClient.close();
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token, String cuerpo) {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(baseUri.resolve(ruta));
        if (token != null && !token.isBlank()) {
            peticion.header("Authorization", "Bearer " + token.trim());
        }
        if (cuerpo == null) {
            peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            peticion.header("Content-Type", "application/json; charset=UTF-8");
            peticion.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        }
        try {
            return httpClient.send(peticion.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ErrorEstadisticasClienteException(0, "Petición interrumpida");
        } catch (IOException ex) {
            throw new ErrorEstadisticasClienteException(0, "Error de comunicación HTTP: " + ex.getMessage());
        }
    }

    private static void exigir(HttpResponse<String> respuesta, int esperado) {
        if (respuesta.statusCode() != esperado) {
            throw new ErrorEstadisticasClienteException(respuesta.statusCode(), mensajeError(respuesta.body()));
        }
    }

    private static String mensajeError(String cuerpo) {
        try {
            Object mensaje = new LectorJson(cuerpo).leerObjeto().get("error");
            return mensaje == null ? cuerpo : mensaje.toString();
        } catch (RuntimeException ex) {
            return cuerpo == null || cuerpo.isBlank() ? "Sin detalle" : cuerpo;
        }
    }

    private static EstadisticasGlobalesCliente aEstadisticas(Map<?, ?> json) {
        return new EstadisticasGlobalesCliente(
                textoObligatorio(json.get("generadoEn")),
                entero(json.get("totalUsuarios")),
                entero(json.get("usuariosActivos")),
                aMapaEnteros(json.get("usuariosPorRol")),
                entero(json.get("totalPacientes")),
                entero(json.get("pacientesActivos")),
                entero(json.get("totalCitas")),
                aMapaEnteros(json.get("citasPorEstado")),
                entero(json.get("totalTiposPrueba")),
                entero(json.get("tiposPruebaActivos")),
                entero(json.get("totalProtocolos")),
                entero(json.get("protocolosActivos")),
                entero(json.get("totalHorarios")),
                entero(json.get("horariosActivos")),
                entero(json.get("entradasListaEsperaPendientes")),
                entero(json.get("totalIntegraciones")),
                entero(json.get("integracionesActivas")),
                entero(json.get("totalEventosAuditoria")),
                entero(json.get("eventosExitosos")),
                entero(json.get("eventosDenegados")),
                aMapaEnteros(json.get("eventosPorOperacion")),
                aMapaEnteros(json.get("eventosPorTipoRecurso")));
    }

    private static ReporteUsoCliente aReporte(Map<?, ?> json) {
        return new ReporteUsoCliente(
                textoObligatorio(json.get("id")),
                textoObligatorio(json.get("titulo")),
                textoObligatorio(json.get("fechaDesde")),
                textoObligatorio(json.get("fechaHasta")),
                textoNullable(json.get("tipoRecursoFiltro")),
                textoNullable(json.get("operacionFiltro")),
                textoObligatorio(json.get("resultadoFiltro")),
                textoObligatorio(json.get("generadoEn")),
                textoObligatorio(json.get("generadoPor")),
                entero(json.get("totalEventos")),
                entero(json.get("eventosExitosos")),
                entero(json.get("eventosDenegados")),
                entero(json.get("usuariosUnicos")),
                aMapaEnteros(json.get("eventosPorOperacion")),
                aMapaEnteros(json.get("eventosPorTipoRecurso")));
    }

    private static Map<String, Integer> aMapaEnteros(Object valor) {
        Map<String, Integer> resultado = new LinkedHashMap<>();
        if (valor instanceof Map<?, ?> mapa) {
            for (Map.Entry<?, ?> entry : mapa.entrySet()) {
                resultado.put(String.valueOf(entry.getKey()), entero(entry.getValue()));
            }
        }
        return resultado;
    }

    private static int entero(Object valor) {
        return valor instanceof Number numero ? numero.intValue() : 0;
    }

    private static String textoObligatorio(Object valor) {
        return valor == null ? "" : valor.toString();
    }

    private static String textoNullable(Object valor) {
        return valor == null ? null : valor.toString();
    }

    /** Error devuelto por el servidor al invocar el API de CU27. */
    public static final class ErrorEstadisticasClienteException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final int codigoHttp;

        public ErrorEstadisticasClienteException(int codigoHttp, String mensaje) {
            super(mensaje);
            this.codigoHttp = codigoHttp;
        }

        public int getCodigoHttp() {
            return codigoHttp;
        }
    }

    static final class LectorJson {
        private final String json;
        private int pos;

        LectorJson(String json) {
            this.json = Objects.requireNonNull(json, "json no puede ser nulo");
        }

        Map<String, Object> leerObjeto() {
            Map<String, Object> objeto = new LinkedHashMap<>();
            esperar('{');
            if (siguiente() == '}') {
                pos++;
                return objeto;
            }
            do {
                String clave = leerTexto();
                esperar(':');
                objeto.put(clave, leerValor());
            } while (consumirSi(','));
            esperar('}');
            return objeto;
        }

        List<Object> leerLista() {
            List<Object> lista = new ArrayList<>();
            esperar('[');
            if (siguiente() == ']') {
                pos++;
                return lista;
            }
            do {
                lista.add(leerValor());
            } while (consumirSi(','));
            esperar(']');
            return lista;
        }

        private Object leerValor() {
            char c = siguiente();
            if (c == '{') {
                return leerObjeto();
            }
            if (c == '[') {
                return leerLista();
            }
            if (c == '"') {
                return leerTexto();
            }
            int inicio = pos;
            while (pos < json.length() && ",}] \n\r\t".indexOf(json.charAt(pos)) < 0) {
                pos++;
            }
            String literal = json.substring(inicio, pos);
            return switch (literal) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> null;
                default -> Long.parseLong(literal);
            };
        }

        private String leerTexto() {
            esperar('"');
            StringBuilder texto = new StringBuilder();
            while (json.charAt(pos) != '"') {
                char c = json.charAt(pos++);
                if (c == '\\') {
                    char escapado = json.charAt(pos++);
                    switch (escapado) {
                        case 'n' -> texto.append('\n');
                        case 't' -> texto.append('\t');
                        case 'r' -> texto.append('\r');
                        case 'u' -> {
                            texto.append((char) Integer.parseInt(json.substring(pos, pos + 4), 16));
                            pos += 4;
                        }
                        default -> texto.append(escapado);
                    }
                } else {
                    texto.append(c);
                }
            }
            pos++;
            return texto.toString();
        }

        private char siguiente() {
            while (pos < json.length() && Character.isWhitespace(json.charAt(pos))) {
                pos++;
            }
            if (pos >= json.length()) {
                throw new IllegalArgumentException("JSON incompleto");
            }
            return json.charAt(pos);
        }

        private void esperar(char esperado) {
            if (siguiente() != esperado) {
                throw new IllegalArgumentException("Se esperaba '" + esperado + "' en la posición " + pos);
            }
            pos++;
        }

        private boolean consumirSi(char caracter) {
            if (siguiente() == caracter) {
                pos++;
                return true;
            }
            return false;
        }
    }
}
