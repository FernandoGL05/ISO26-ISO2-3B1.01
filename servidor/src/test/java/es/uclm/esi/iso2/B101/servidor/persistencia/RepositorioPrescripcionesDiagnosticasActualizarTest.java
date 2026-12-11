package es.uclm.esi.iso2.B101.servidor.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RepositorioPrescripcionesDiagnosticasActualizarTest {

    private static SolicitudPruebaDiagnostica solicitud(String id) {
        return new SolicitudPruebaDiagnostica(id, "medico-1", "paciente-1", "RM", "I", "J",
                PrioridadPrueba.ORDINARIA, LocalDateTime.of(2026, 12, 10, 9, 0));
    }

    @Test
    @DisplayName("CU10: actualizar sustituye una solicitud guardada")
    void actualizaSolicitudExistente() {
        var repositorio = new RepositorioPrescripcionesDiagnosticasMemoria();
        var original = solicitud("s-1");
        repositorio.guardar(original);
        original.cambiarEstado(EstadoSolicitudPrueba.CITADA, null);

        repositorio.actualizar(original);

        assertEquals(EstadoSolicitudPrueba.CITADA, repositorio.buscarPorId("s-1").orElseThrow().getEstado());
    }

    @Test
    @DisplayName("CU10: actualizar rechaza nulos e inexistentes")
    void rechazaNuloEInexistente() {
        var repositorio = new RepositorioPrescripcionesDiagnosticasMemoria();
        assertThrows(IllegalArgumentException.class, () -> repositorio.actualizar(null));
        assertThrows(NoSuchElementException.class, () -> repositorio.actualizar(solicitud("x")));
    }
}
