package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import es.uclm.esi.iso2.B101.servidor.dominio.ProtocoloIntegracion;
import es.uclm.esi.iso2.B101.servidor.dominio.SistemaExterno;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegraciones;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Configuración de las integraciones con los sistemas hospitalarios externos (CU26, D-038).
 *
 * <p>Reglas: el protocolo debe ser compatible con el sistema; el nombre es único sin
 * distinguir mayúsculas; las integraciones se crean inactivas y solo puede haber una
 * integración activa por sistema externo. El sistema de una integración no se cambia.
 */
public final class ServicioIntegraciones {
    private final RepositorioIntegraciones repositorio;
    private final Clock reloj;
    private final Supplier<String> generadorIds;

    public ServicioIntegraciones(RepositorioIntegraciones repositorio, Clock reloj) {
        this(repositorio, reloj, () -> UUID.randomUUID().toString());
    }

    public ServicioIntegraciones(
            RepositorioIntegraciones repositorio, Clock reloj, Supplier<String> generadorIds) {
        this.repositorio = Objects.requireNonNull(repositorio, "repositorio no puede ser nulo");
        this.reloj = Objects.requireNonNull(reloj, "reloj no puede ser nulo");
        this.generadorIds = Objects.requireNonNull(generadorIds, "generadorIds no puede ser nulo");
    }

    public synchronized IntegracionHospitalaria crear(
            String nombre,
            SistemaExterno sistema,
            ProtocoloIntegracion protocolo,
            String urlEndpoint,
            int timeoutSegundos,
            String usuarioId) {
        IntegracionHospitalaria nueva = new IntegracionHospitalaria(
                generadorIds.get(), nombre, sistema, protocolo, urlEndpoint,
                timeoutSegundos, false, 1, usuarioId, ahora());
        comprobarNombreLibre(nueva.getNombre(), null);
        repositorio.guardar(nueva);
        return nueva;
    }

    public synchronized IntegracionHospitalaria actualizar(
            String id,
            String nombre,
            ProtocoloIntegracion protocolo,
            String urlEndpoint,
            int timeoutSegundos,
            String usuarioId) {
        IntegracionHospitalaria actual = buscar(id);
        IntegracionHospitalaria actualizada = actual.actualizar(
                nombre, protocolo, urlEndpoint, timeoutSegundos, usuarioId, ahora());
        comprobarNombreLibre(actualizada.getNombre(), actual.getId());
        repositorio.guardar(actualizada);
        return actualizada;
    }

    public synchronized IntegracionHospitalaria activar(String id, String usuarioId) {
        IntegracionHospitalaria actual = buscar(id);
        IntegracionHospitalaria activa = actual.activar(usuarioId, ahora());
        boolean otraActiva = repositorio.buscarTodas().stream()
                .anyMatch(i -> i.isActiva()
                        && i.getSistema() == actual.getSistema()
                        && !i.getId().equals(actual.getId()));
        if (otraActiva) {
            throw new IllegalStateException(
                    "Ya hay una integración activa para el sistema " + actual.getSistema());
        }
        repositorio.guardar(activa);
        return activa;
    }

    public synchronized IntegracionHospitalaria desactivar(String id, String usuarioId) {
        IntegracionHospitalaria inactiva = buscar(id).desactivar(usuarioId, ahora());
        repositorio.guardar(inactiva);
        return inactiva;
    }

    public synchronized IntegracionHospitalaria consultar(String id) {
        return buscar(id);
    }

    /** Lista las integraciones; si {@code sistema} es nulo, todas. */
    public synchronized List<IntegracionHospitalaria> listar(SistemaExterno sistema) {
        return repositorio.buscarTodas().stream()
                .filter(i -> sistema == null || i.getSistema() == sistema)
                .toList();
    }

    private IntegracionHospitalaria buscar(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("El identificador de la integración es obligatorio");
        }
        return repositorio.buscarPorId(id)
                .orElseThrow(() -> new NoSuchElementException("Integración no encontrada: " + id));
    }

    private void comprobarNombreLibre(String nombre, String idPropio) {
        String clave = nombre.toLowerCase(Locale.ROOT);
        boolean repetido = repositorio.buscarTodas().stream()
                .anyMatch(i -> i.getNombre().toLowerCase(Locale.ROOT).equals(clave)
                        && !i.getId().equals(idPropio));
        if (repetido) {
            throw new IllegalStateException("Ya existe una integración con el nombre " + nombre);
        }
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }
}
