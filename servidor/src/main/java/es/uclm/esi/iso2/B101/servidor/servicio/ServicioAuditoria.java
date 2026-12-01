package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAcceso;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

public final class ServicioAuditoria {

    private final RepositorioAuditoriaAcceso repositorio;
    private final Clock reloj;

    public ServicioAuditoria(RepositorioAuditoriaAcceso repositorio) {
        this(repositorio, Clock.systemUTC());
    }

    public ServicioAuditoria(
            RepositorioAuditoriaAcceso repositorio,
            Clock reloj) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.reloj = Objects.requireNonNull(reloj);
    }

    public void registrar(
            String usuarioId,
            String username,
            boolean exito,
            String motivo,
            String origen,
            String operacion,
            String tipoRecurso,
            String recursoId) {
        repositorio.registrar(new RegistroAuditoriaAcceso(
                reloj.instant(),
                usuarioId,
                username,
                exito,
                motivo,
                origen,
                operacion,
                tipoRecurso,
                recursoId));
    }

    public List<RegistroAuditoriaAcceso> consultarTodos() {
        return List.copyOf(repositorio.obtenerTodos());
    }
}
