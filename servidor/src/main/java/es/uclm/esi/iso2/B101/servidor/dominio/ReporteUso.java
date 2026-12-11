package es.uclm.esi.iso2.B101.servidor.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Reporte de uso del sistema generado sobre los registros de auditoría para un intervalo y filtros dados (CU27 / RF27).
 */
public final class ReporteUso {
    public static final int LONGITUD_MAXIMA_TITULO = 120;
    public static final int LONGITUD_MAXIMA_FILTRO = 60;
    public static final int MAX_DIAS_RANGO = 366;

    private final String id;
    private final String titulo;
    private final LocalDate fechaDesde;
    private final LocalDate fechaHasta;
    private final String tipoRecursoFiltro;
    private final String operacionFiltro;
    private final TipoResultadoFiltro resultadoFiltro;
    private final Instant generadoEn;
    private final String generadoPor;
    private final int totalEventos;
    private final int eventosExitosos;
    private final int eventosDenegados;
    private final int usuariosUnicos;
    private final Map<String, Integer> eventosPorOperacion;
    private final Map<String, Integer> eventosPorTipoRecurso;

    public ReporteUso(
            String id,
            String titulo,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tipoRecursoFiltro,
            String operacionFiltro,
            TipoResultadoFiltro resultadoFiltro,
            Instant generadoEn,
            String generadoPor,
            int totalEventos,
            int eventosExitosos,
            int eventosDenegados,
            int usuariosUnicos,
            Map<String, Integer> eventosPorOperacion,
            Map<String, Integer> eventosPorTipoRecurso) {
        this.id = validarTextoObligatorio(id, "id", LONGITUD_MAXIMA_FILTRO);
        this.titulo = validarTextoObligatorio(titulo, "titulo", LONGITUD_MAXIMA_TITULO);
        this.fechaDesde = Objects.requireNonNull(fechaDesde, "fechaDesde no puede ser nula");
        this.fechaHasta = Objects.requireNonNull(fechaHasta, "fechaHasta no puede ser nula");
        if (this.fechaHasta.isBefore(this.fechaDesde)) {
            throw new IllegalArgumentException("fechaHasta no puede ser anterior a fechaDesde");
        }
        if (ChronoUnit.DAYS.between(this.fechaDesde, this.fechaHasta) > MAX_DIAS_RANGO) {
            throw new IllegalArgumentException(
                    "El rango de fechas no puede superar los " + MAX_DIAS_RANGO + " días");
        }
        this.tipoRecursoFiltro = normalizarFiltroOpcional(tipoRecursoFiltro, "tipoRecursoFiltro");
        this.operacionFiltro = normalizarFiltroOpcional(operacionFiltro, "operacionFiltro");
        this.resultadoFiltro = Objects.requireNonNull(resultadoFiltro, "resultadoFiltro no puede ser nulo");
        this.generadoEn = Objects.requireNonNull(generadoEn, "generadoEn no puede ser nulo");
        this.generadoPor = validarTextoObligatorio(generadoPor, "generadoPor", LONGITUD_MAXIMA_FILTRO);
        validarConteos(totalEventos, eventosExitosos, eventosDenegados, usuariosUnicos);
        this.totalEventos = totalEventos;
        this.eventosExitosos = eventosExitosos;
        this.eventosDenegados = eventosDenegados;
        this.usuariosUnicos = usuariosUnicos;
        this.eventosPorOperacion = copiarMapa(eventosPorOperacion, "eventosPorOperacion");
        this.eventosPorTipoRecurso = copiarMapa(eventosPorTipoRecurso, "eventosPorTipoRecurso");
    }

    public static String normalizarFiltroOpcional(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpio = valor.trim();
        if (limpio.length() > LONGITUD_MAXIMA_FILTRO) {
            throw new IllegalArgumentException(
                    campo + " no puede superar los " + LONGITUD_MAXIMA_FILTRO + " caracteres");
        }
        return limpio;
    }

    private static String validarTextoObligatorio(String valor, String campo, int maxLongitud) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " no puede ser nulo ni estar vacío");
        }
        String limpio = valor.trim();
        if (limpio.length() > maxLongitud) {
            throw new IllegalArgumentException(
                    campo + " no puede superar los " + maxLongitud + " caracteres");
        }
        return limpio;
    }

    private static void validarConteos(int total, int exitosos, int denegados, int usuariosUnicos) {
        if (total < 0 || exitosos < 0 || denegados < 0 || usuariosUnicos < 0) {
            throw new IllegalArgumentException("Los conteos del reporte no pueden ser negativos");
        }
        if (exitosos + denegados != total) {
            throw new IllegalArgumentException(
                    "totalEventos debe coincidir con la suma de eventosExitosos y eventosDenegados");
        }
    }

    private static Map<String, Integer> copiarMapa(Map<String, Integer> origen, String campo) {
        Objects.requireNonNull(origen, campo + " no puede ser nulo");
        return Collections.unmodifiableMap(new LinkedHashMap<>(origen));
    }

    public String getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public LocalDate getFechaDesde() {
        return fechaDesde;
    }

    public LocalDate getFechaHasta() {
        return fechaHasta;
    }

    public String getTipoRecursoFiltro() {
        return tipoRecursoFiltro;
    }

    public String getOperacionFiltro() {
        return operacionFiltro;
    }

    public TipoResultadoFiltro getResultadoFiltro() {
        return resultadoFiltro;
    }

    public Instant getGeneradoEn() {
        return generadoEn;
    }

    public String getGeneradoPor() {
        return generadoPor;
    }

    public int getTotalEventos() {
        return totalEventos;
    }

    public int getEventosExitosos() {
        return eventosExitosos;
    }

    public int getEventosDenegados() {
        return eventosDenegados;
    }

    public int getUsuariosUnicos() {
        return usuariosUnicos;
    }

    public Map<String, Integer> getEventosPorOperacion() {
        return eventosPorOperacion;
    }

    public Map<String, Integer> getEventosPorTipoRecurso() {
        return eventosPorTipoRecurso;
    }
}
