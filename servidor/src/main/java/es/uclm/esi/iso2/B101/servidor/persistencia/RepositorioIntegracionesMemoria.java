package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Repositorio en memoria de las integraciones hospitalarias (CU26). */
public final class RepositorioIntegracionesMemoria implements RepositorioIntegraciones {
    private static final Comparator<IntegracionHospitalaria> ORDEN =
            Comparator.comparing(IntegracionHospitalaria::getSistema)
                    .thenComparing(i -> i.getNombre().toLowerCase(Locale.ROOT))
                    .thenComparing(IntegracionHospitalaria::getId);

    private final ConcurrentHashMap<String, IntegracionHospitalaria> integraciones = new ConcurrentHashMap<>();

    @Override
    public void guardar(IntegracionHospitalaria integracion) {
        Objects.requireNonNull(integracion, "integracion no puede ser nula");
        integraciones.put(integracion.getId(), integracion);
    }

    @Override
    public Optional<IntegracionHospitalaria> buscarPorId(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(integraciones.get(id));
    }

    @Override
    public List<IntegracionHospitalaria> buscarTodas() {
        return integraciones.values().stream().sorted(ORDEN).toList();
    }
}
