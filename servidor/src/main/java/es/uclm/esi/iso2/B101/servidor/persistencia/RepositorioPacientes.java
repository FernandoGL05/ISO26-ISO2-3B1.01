package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import java.util.List;
import java.util.Optional;

public interface RepositorioPacientes {
    Optional<Paciente> buscarPorId(String id);

    List<Paciente> listar();

    Paciente crear(Paciente paciente);

    Paciente actualizar(Paciente paciente);

    Paciente darDeBaja(String id);
}
