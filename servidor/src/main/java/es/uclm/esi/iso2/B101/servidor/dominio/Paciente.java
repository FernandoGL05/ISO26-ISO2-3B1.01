package es.uclm.esi.iso2.B101.servidor.dominio;

import java.time.LocalDate;
import java.util.Objects;

public record Paciente(
        String id,
        String dni,
        String nombre,
        String apellidos,
        LocalDate fechaNacimiento,
        String telefono,
        String correo,
        String direccion,
        boolean activo) {

    public Paciente {
        Objects.requireNonNull(id, "id es obligatorio");
        Objects.requireNonNull(dni, "dni es obligatorio");
        Objects.requireNonNull(nombre, "nombre es obligatorio");
        Objects.requireNonNull(apellidos, "apellidos son obligatorios");
        Objects.requireNonNull(fechaNacimiento, "fechaNacimiento es obligatoria");
        Objects.requireNonNull(telefono, "telefono es obligatorio");
        Objects.requireNonNull(correo, "correo es obligatorio");
        Objects.requireNonNull(direccion, "direccion es obligatoria");
    }

    public Paciente conActivo(boolean nuevoEstado) {
        return new Paciente(
                id, dni, nombre, apellidos, fechaNacimiento,
                telefono, correo, direccion, nuevoEstado);
    }
}
