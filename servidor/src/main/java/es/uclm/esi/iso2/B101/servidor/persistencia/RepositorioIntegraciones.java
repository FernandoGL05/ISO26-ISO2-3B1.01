package es.uclm.esi.iso2.B101.servidor.persistencia;

import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import java.util.List;
import java.util.Optional;

/** Almacén de las configuraciones de integraciones hospitalarias (CU26). */
public interface RepositorioIntegraciones {
    void guardar(IntegracionHospitalaria integracion);

    Optional<IntegracionHospitalaria> buscarPorId(String id);

    /** Todas las integraciones, ordenadas por sistema y nombre. */
    List<IntegracionHospitalaria> buscarTodas();
}
