package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

public final class RepositorioPacientesMemoria implements RepositorioPacientes {
    private final Map<String, Paciente> pacientesPorId = new HashMap<>();
    private final Map<String, String> idPorDni = new HashMap<>();

    @Override
    public synchronized Optional<Paciente> buscarPorId(String id) {
        return Optional.ofNullable(pacientesPorId.get(id));
    }

    @Override
    public synchronized List<Paciente> listar() {
        return pacientesPorId.values().stream()
                .sorted(Comparator.comparing(Paciente::apellidos)
                        .thenComparing(Paciente::nombre)
                        .thenComparing(Paciente::id))
                .toList();
    }

    @Override
    public synchronized Paciente crear(Paciente paciente) {
        if (pacientesPorId.containsKey(paciente.id())) {
            throw new IllegalStateException("Ya existe un paciente con ese identificador");
        }
        if (idPorDni.containsKey(paciente.dni())) {
            throw new IllegalStateException("Ya existe un paciente con ese DNI");
        }

        pacientesPorId.put(paciente.id(), paciente);
        idPorDni.put(paciente.dni(), paciente.id());
        return paciente;
    }

    @Override
    public synchronized Paciente actualizar(Paciente paciente) {
        Paciente actual = pacientesPorId.get(paciente.id());
        if (actual == null) {
            throw new NoSuchElementException("No existe el paciente");
        }
        if (!actual.activo()) {
            throw new IllegalStateException("No se puede modificar un paciente dado de baja");
        }

        String propietarioDni = idPorDni.get(paciente.dni());
        if (propietarioDni != null && !propietarioDni.equals(paciente.id())) {
            throw new IllegalStateException("Ya existe un paciente con ese DNI");
        }

        if (!actual.dni().equals(paciente.dni())) {
            idPorDni.remove(actual.dni());
            idPorDni.put(paciente.dni(), paciente.id());
        }
        Paciente actualizado = paciente.conActivo(true);
        pacientesPorId.put(actualizado.id(), actualizado);
        return actualizado;
    }

    @Override
    public synchronized Paciente darDeBaja(String id) {
        Paciente actual = pacientesPorId.get(id);
        if (actual == null) {
            throw new NoSuchElementException("No existe el paciente");
        }
        if (!actual.activo()) {
            throw new IllegalStateException("El paciente ya está dado de baja");
        }

        Paciente dadoDeBaja = actual.conActivo(false);
        pacientesPorId.put(id, dadoDeBaja);
        return dadoDeBaja;
    }
}
