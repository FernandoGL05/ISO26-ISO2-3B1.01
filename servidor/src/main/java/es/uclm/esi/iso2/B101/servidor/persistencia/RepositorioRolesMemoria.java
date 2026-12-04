package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.Permiso;
import es.uclm.esi.iso2.B101.servidor.dominio.RolConfigurado;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class RepositorioRolesMemoria implements RepositorioRoles {

    private final Map<String, RolConfigurado> rolesPorId =
            new ConcurrentHashMap<>();

    @Override
    public Optional<RolConfigurado> buscarPorId(String id) {
        return id == null
                ? Optional.empty()
                : Optional.ofNullable(rolesPorId.get(id));
    }

    @Override
    public Optional<RolConfigurado> buscarPorNombre(String nombre) {
        if (nombre == null) {
            return Optional.empty();
        }

        String nombreNormalizado = normalizar(nombre);
        return rolesPorId.values().stream()
                .filter(rol -> normalizar(rol.getNombre())
                        .equals(nombreNormalizado))
                .findFirst();
    }

    @Override
    public List<RolConfigurado> listar() {
        return rolesPorId.values().stream()
                .sorted(Comparator.comparing(
                        RolConfigurado::getNombre,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public synchronized void guardar(RolConfigurado rol) {
        Objects.requireNonNull(rol, "El rol no puede ser nulo");

        boolean nombreDuplicado = rolesPorId.values().stream()
                .anyMatch(existente ->
                        !existente.getId().equals(rol.getId())
                        && normalizar(existente.getNombre())
                                .equals(normalizar(rol.getNombre())));

        if (nombreDuplicado) {
            throw new IllegalArgumentException(
                    "Ya existe un rol con ese nombre");
        }

        rolesPorId.put(rol.getId(), rol);
    }

    @Override
    public boolean eliminar(String id) {
        return id != null && rolesPorId.remove(id) != null;
    }

    private String normalizar(String nombre) {
        return nombre.trim().toLowerCase(Locale.ROOT);
    }

    public static RepositorioRolesMemoria conRolesPorDefecto() {
        RepositorioRolesMemoria repositorio = new RepositorioRolesMemoria();

        repositorio.guardar(new RolConfigurado(
                "PACIENTE", "Paciente",
                Set.of(Permiso.CONSULTAR_CITAS, Permiso.CONSULTAR_HISTORIAL)));
        repositorio.guardar(new RolConfigurado(
                "MEDICO", "Médico",
                Set.of(Permiso.PRESCRIBIR_PRUEBAS)));
        repositorio.guardar(new RolConfigurado(
                "ADMISION", "Admisión",
                Set.of(Permiso.GESTIONAR_LISTA_ESPERA)));
        repositorio.guardar(new RolConfigurado(
                "ADMINISTRADOR", "Administrador",
                Set.of(
                        Permiso.GESTIONAR_ROLES,
                        Permiso.ASIGNAR_ROL_A_USUARIO,
                        Permiso.CONSULTAR_AUDITORIA)));

        return repositorio;
    }
}