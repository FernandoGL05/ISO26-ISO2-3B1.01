package es.uclm.esi.iso2.B101.servidor.dominio;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Entidad de dominio que representa la franja horaria operativa de una sala,
 * equipo o médico para un día de la semana (RF22 / CU22).
 */
public final class HorarioOperativo {
    public static final int DURACION_MINIMA_MINUTOS = 1;
    public static final int DURACION_MAXIMA_MINUTOS = 24 * 60;

    private final String id;
    private TipoRecursoHorario tipoRecurso;
    private String recursoId;
    private DayOfWeek diaSemana;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private int duracionHuecoMinutos;
    private boolean activo;
    private String observaciones;

    public HorarioOperativo(
            String id,
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        this.id = validarTextoObligatorio(id, "id");
        asignarDatos(
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);
    }

    public HorarioOperativo(HorarioOperativo origen) {
        this(
                Objects.requireNonNull(origen, "origen no puede ser nulo").id,
                origen.tipoRecurso,
                origen.recursoId,
                origen.diaSemana,
                origen.horaInicio,
                origen.horaFin,
                origen.duracionHuecoMinutos,
                origen.activo,
                origen.observaciones);
    }

    public void actualizar(
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        asignarDatos(
                tipoRecurso,
                recursoId,
                diaSemana,
                horaInicio,
                horaFin,
                duracionHuecoMinutos,
                activo,
                observaciones);
    }

    private void asignarDatos(
            TipoRecursoHorario tipoRecurso,
            String recursoId,
            DayOfWeek diaSemana,
            LocalTime horaInicio,
            LocalTime horaFin,
            int duracionHuecoMinutos,
            boolean activo,
            String observaciones) {
        if (tipoRecurso == null) {
            throw new IllegalArgumentException("tipoRecurso no puede ser nulo");
        }
        String recursoValidado = validarTextoObligatorio(recursoId, "recursoId");
        if (diaSemana == null) {
            throw new IllegalArgumentException("diaSemana no puede ser nulo");
        }
        if (horaInicio == null || horaFin == null || !horaInicio.isBefore(horaFin)) {
            throw new IllegalArgumentException("horaInicio debe ser estrictamente anterior a horaFin");
        }
        if (duracionHuecoMinutos < DURACION_MINIMA_MINUTOS
                || duracionHuecoMinutos > DURACION_MAXIMA_MINUTOS) {
            throw new IllegalArgumentException(
                    "duracionHuecoMinutos debe estar entre "
                            + DURACION_MINIMA_MINUTOS
                            + " y "
                            + DURACION_MAXIMA_MINUTOS);
        }
        this.tipoRecurso = tipoRecurso;
        this.recursoId = recursoValidado;
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.duracionHuecoMinutos = duracionHuecoMinutos;
        this.activo = activo;
        this.observaciones = observaciones == null ? "" : observaciones.trim();
    }

    public boolean seSolapaCon(HorarioOperativo otro) {
        if (otro == null || !this.activo || !otro.activo) {
            return false;
        }
        if (this.tipoRecurso != otro.tipoRecurso || this.diaSemana != otro.diaSemana) {
            return false;
        }
        if (!this.recursoId.equalsIgnoreCase(otro.recursoId)) {
            return false;
        }
        return this.horaInicio.isBefore(otro.horaFin) && otro.horaInicio.isBefore(this.horaFin);
    }

    private static String validarTextoObligatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " no puede ser nulo ni estar vacío");
        }
        return valor.trim();
    }

    public String getId() {
        return id;
    }

    public TipoRecursoHorario getTipoRecurso() {
        return tipoRecurso;
    }

    public String getRecursoId() {
        return recursoId;
    }

    public DayOfWeek getDiaSemana() {
        return diaSemana;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public int getDuracionHuecoMinutos() {
        return duracionHuecoMinutos;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public String getObservaciones() {
        return observaciones;
    }
}
