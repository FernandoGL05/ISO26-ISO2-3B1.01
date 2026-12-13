package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.PruebaRealizada;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebasMemoria;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de CU04 basadas en {@code docs/pruebas/CU04-diseno-pruebas.md}.
 */
class CU04HistorialPruebasParametrizadaTest {
    private RepositorioAuditoriaAccesoMemoria repoAuditoria;
    private ServicioHistorialPruebas servicio;

    @BeforeEach
    void preparar() {
        repoAuditoria = new RepositorioAuditoriaAccesoMemoria();
        ServicioAuditoria auditoria = new ServicioAuditoria(repoAuditoria);
        servicio = new ServicioHistorialPruebas(
                new RepositorioHistorialPruebasMemoria(), auditoria);
        servicio.registrarPruebaRealizada(
                "PRU-1", "paciente-1", "TAC", LocalDateTime.of(2026, 12, 8, 9, 0), "SOL-1");
        servicio.registrarPruebaRealizada(
                "PRU-2", "paciente-1", "RM", LocalDateTime.of(2026, 12, 9, 10, 0), "SOL-2");
    }

    @ParameterizedTest(name = "{0}: registrarPruebaRealizada({1}, {2}, {3}) -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU04-01, PRU-10, paciente-1, TAC, 2026-12-10T10:00, SOL-1, OK",
        "CP-CU04-02, PRU-11, paciente-1, ECO, 2026-12-10T11:00, NULL, OK",
        "CP-CU04-03, NULL, paciente-1, TAC, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-04, '', paciente-1, TAC, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-05, '   ', paciente-1, TAC, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-06, PRU-10, NULL, TAC, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-07, PRU-10, '', TAC, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-08, PRU-10, '   ', TAC, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-09, PRU-10, paciente-1, NULL, 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-10, PRU-10, paciente-1, '', 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-11, PRU-10, paciente-1, '   ', 2026-12-10T10:00, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-12, PRU-10, paciente-1, TAC, NULL, SOL-1, ERROR_ARGUMENTO",
        "CP-CU04-13, PRU-10, paciente-1, TAC, 2026-12-10T10:00, '', ERROR_ARGUMENTO",
        "CP-CU04-14, PRU-10, paciente-1, TAC, 2026-12-10T10:00, '   ', ERROR_ARGUMENTO"
    })
    void casosRegistrarPruebaRealizada(
            String caso,
            String id,
            String pacienteId,
            String tipoPrueba,
            LocalDateTime fechaHora,
            String solicitudId,
            String esperado) {
        if ("ERROR_ARGUMENTO".equals(esperado)) {
            assertThrows(IllegalArgumentException.class, () -> servicio.registrarPruebaRealizada(
                    id, pacienteId, tipoPrueba, fechaHora, solicitudId));
            return;
        }
        PruebaRealizada prueba = servicio.registrarPruebaRealizada(
                id, pacienteId, tipoPrueba, fechaHora, solicitudId);
        assertEquals(id, prueba.getId());
    }

    @ParameterizedTest(name = "{0}: consultarHistorial({1}, {2}) -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU04-15, paciente-1, USR-001, OK, 2",
        "CP-CU04-16, paciente-vacio, USR-009, OK, 0",
        "CP-CU04-17, NULL, USR-001, ERROR_ARGUMENTO, 0",
        "CP-CU04-18, '', USR-001, ERROR_ARGUMENTO, 0",
        "CP-CU04-19, '   ', USR-001, ERROR_ARGUMENTO, 0",
        "CP-CU04-20, paciente-1, NULL, ERROR_ARGUMENTO, 0",
        "CP-CU04-21, paciente-1, '', ERROR_ARGUMENTO, 0",
        "CP-CU04-22, paciente-1, '   ', ERROR_ARGUMENTO, 0"
    })
    void casosConsultarHistorial(
            String caso, String pacienteId, String usuarioId, String esperado, int cantidadEsperada) {
        if ("ERROR_ARGUMENTO".equals(esperado)) {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarHistorial(pacienteId, usuarioId));
            return;
        }
        List<PruebaRealizada> historial = servicio.consultarHistorial(pacienteId, usuarioId);
        assertEquals(cantidadEsperada, historial.size());
        if (cantidadEsperada == 2) {
            assertEquals("PRU-2", historial.get(0).getId());
            assertEquals("PRU-1", historial.get(1).getId());
        }
        assertEquals(1, repoAuditoria.obtenerTodos().size());
    }
}
