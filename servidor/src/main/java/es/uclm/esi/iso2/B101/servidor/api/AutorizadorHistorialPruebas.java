package es.uclm.esi.iso2.B101.servidor.api;

import java.util.Optional;

public interface AutorizadorHistorialPruebas {
    Optional<IdentidadPaciente> autenticar(String cabeceraAutorizacion);

        record IdentidadPaciente(
            boolean tieneRolPaciente,
            String pacienteId,
            String usuarioId) {

        public IdentidadPaciente(
                boolean tieneRolPaciente,
                String pacienteId) {
            this(tieneRolPaciente, pacienteId, "");
        }
    }
}
