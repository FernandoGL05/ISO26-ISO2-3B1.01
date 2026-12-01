package es.uclm.esi.iso2.B101.servidor.dominio;

import java.util.Objects;
import java.util.Set;

public final class RolConfigurado {

    private final String id;
    private final String nombre;
    private final Set<Permiso> permisos;

    public RolConfigurado(String id, String nombre, Set<Permiso> permisos) {
        this.id = Objects.requireNonNull(id, "El id no puede ser nulo").trim();
        this.nombre = Objects.requireNonNull(nombre, "El nombre no puede ser nulo").trim();

        if (this.id.isEmpty()) {
            throw new IllegalArgumentException("El id no puede estar vacío");
        }
        if (this.nombre.isEmpty()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío");
        }

        this.permisos = Set.copyOf(
                Objects.requireNonNull(permisos, "Los permisos no pueden ser nulos"));
    }

    public String getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public Set<Permiso> getPermisos() {
        return permisos;
    }
}
