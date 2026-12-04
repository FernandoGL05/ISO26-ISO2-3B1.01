package es.uclm.esi.iso2.B101.servidor.dominio;

import java.time.Instant;

public record RegistroAuditoriaAcceso(
        Instant fechaHora,
        String usuarioId,
        String username,
        boolean exito,
        String motivo,
        String origen,
        String operacion,
        String tipoRecurso,
        String recursoId
) {
    public RegistroAuditoriaAcceso(
            Instant fechaHora,
            String username,
            boolean exito,
            String motivo,
            String origen) {
        this(
                fechaHora,
                "",
                username,
                exito,
                motivo,
                origen,
                "INICIAR_SESION",
                "AUTENTICACION",
                "");
    }
}