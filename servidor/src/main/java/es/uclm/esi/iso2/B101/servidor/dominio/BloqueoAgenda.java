package es.uclm.esi.iso2.B101.servidor.dominio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Franja de la agenda diaria de un médico que Admisión bloquea para que no se
 * asignen citas (ausencias, imprevistos, mantenimiento) (RF17 / CU17).
 */
public final class BloqueoAgenda {
    public static final int LONGITUD_MAXIMA_MOTIVO = 200;

    private final String id;
    private final String medicoId;
    private final LocalDate fecha;
    private final LocalTime horaInicio;
    private final LocalTime horaFin;
    private final String motivo;
    private final String creadoPor;
    private boolean activo;

    public BloqueoAgenda(
            String id,
            String medicoId,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String motivo,
            String creadoPor) {
        this.id = textoObligatorio(id, "id");
        this.medicoId = textoObligatorio(medicoId, "medicoId");
        if (fecha == null) {
            throw new IllegalArgumentException("fecha no puede ser nula");
        }
        if (horaInicio == null || horaFin == null || !horaInicio.isBefore(horaFin)) {
            throw new IllegalArgumentException("horaInicio debe ser estrictamente anterior a horaFin");
        }
        String motivoValidado = textoObligatorio(motivo, "motivo");
        if (motivoValidado.length() > LONGITUD_MAXIMA_MOTIVO) {
            throw new IllegalArgumentException(
                    "motivo no puede superar " + LONGITUD_MAXIMA_MOTIVO + " caracteres");
        }
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.motivo = motivoValidado;
        this.creadoPor = creadoPor == null ? "" : creadoPor.trim();
        this.activo = true;
    }

    /** Anula el bloqueo y libera la franja. Un bloqueo solo se puede anular una vez. */
    public void anular() {
        if (!activo) {
            throw new IllegalStateException("El bloqueo ya está anulado");
        }
        activo = false;
    }

    /** Indica si este bloqueo activo se solapa con la franja [inicio, fin) del mismo día. */
    public boolean seSolapaCon(LocalTime inicio, LocalTime fin) {
        Objects.requireNonNull(inicio, "inicio no puede ser nulo");
        Objects.requireNonNull(fin, "fin no puede ser nulo");
        return activo && horaInicio.isBefore(fin) && inicio.isBefore(horaFin);
    }

    private static String textoObligatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " no puede ser nulo ni estar vacío");
        }
        return valor.trim();
    }

    public String getId() {
        return id;
    }

    public String getMedicoId() {
        return medicoId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getCreadoPor() {
        return creadoPor;
    }

    public boolean isActivo() {
        return activo;
    }
}
