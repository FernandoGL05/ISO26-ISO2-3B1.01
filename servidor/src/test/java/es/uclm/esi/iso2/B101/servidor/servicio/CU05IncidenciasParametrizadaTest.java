package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoIncidencia;
import es.uclm.esi.iso2.B101.servidor.dominio.Incidencia;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIncidenciasMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de CU05 basadas en {@code docs/pruebas/CU05-diseno-pruebas.md}.
 */
class CU05IncidenciasParametrizadaTest {
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    private ServicioIncidencias servicio;
    private Incidencia incidenciaPropia;
    private Incidencia incidenciaAjena;

    @BeforeEach
    void preparar() {
        servicio = new ServicioIncidencias(new RepositorioIncidenciasMemoria(), RELOJ);
        incidenciaPropia = servicio.comunicarIncidencia("paciente-1", "Inicial", "Detalle inicial", "CIT-0");
        incidenciaAjena = servicio.comunicarIncidencia("paciente-2", "Ajena", "Detalle ajeno", null);
    }

    private static String expandir(String valor) {
        if (valor == null) {
            return null;
        }
        return switch (valor) {
            case "A120" -> "A".repeat(120);
            case "A121" -> "A".repeat(121);
            case "D2000" -> "D".repeat(2000);
            case "D2001" -> "D".repeat(2001);
            default -> valor;
        };
    }

    @ParameterizedTest(name = "{0}: comunicarIncidencia({1}, {2}, ..., {4}) -> {5}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU05-01, paciente-1, Retraso en sala, Espera de 45 minutos, CIT-1, OK",
        "CP-CU05-02, paciente-1, A, D, NULL, OK",
        "CP-CU05-03, paciente-1, A120, D2000, CIT-2, OK",
        "CP-CU05-04, NULL, Asunto, Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-05, '', Asunto, Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-06, '   ', Asunto, Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-07, paciente-1, NULL, Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-08, paciente-1, '', Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-09, paciente-1, '   ', Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-10, paciente-1, A121, Descripción, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-11, paciente-1, Asunto, NULL, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-12, paciente-1, Asunto, '', CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-13, paciente-1, Asunto, '   ', CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-14, paciente-1, Asunto, D2001, CIT-1, ERROR_ARGUMENTO",
        "CP-CU05-15, paciente-1, Asunto, Descripción, '', ERROR_ARGUMENTO",
        "CP-CU05-16, paciente-1, Asunto, Descripción, '   ', ERROR_ARGUMENTO"
    })
    void casosComunicarIncidencia(
            String caso,
            String pacienteId,
            String asunto,
            String descripcion,
            String citaId,
            String esperado) {
        String asuntoExp = expandir(asunto);
        String descExp = expandir(descripcion);

        if ("ERROR_ARGUMENTO".equals(esperado)) {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.comunicarIncidencia(pacienteId, asuntoExp, descExp, citaId));
            return;
        }
        Incidencia creada = servicio.comunicarIncidencia(pacienteId, asuntoExp, descExp, citaId);
        assertEquals(EstadoIncidencia.RECIBIDA, creada.getEstado());
        assertEquals(2, servicio.consultarIncidencias(pacienteId).size());
    }

    @ParameterizedTest(name = "{0}: consultarDetalle({1}, {2}) -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU05-17, paciente-1, PROPIA, OK",
        "CP-CU05-18, NULL, PROPIA, ERROR_ARGUMENTO",
        "CP-CU05-19, '', PROPIA, ERROR_ARGUMENTO",
        "CP-CU05-20, '   ', PROPIA, ERROR_ARGUMENTO",
        "CP-CU05-21, paciente-1, NULL, ERROR_ARGUMENTO",
        "CP-CU05-22, paciente-1, '', ERROR_ARGUMENTO",
        "CP-CU05-23, paciente-1, '   ', ERROR_ARGUMENTO",
        "CP-CU05-24, paciente-1, NO_EXISTE, NO_ENCONTRADO",
        "CP-CU05-25, paciente-1, AJENA, NO_ENCONTRADO"
    })
    void casosConsultarDetalle(String caso, String pacienteId, String tipoId, String esperado) {
        String id = switch (tipoId == null ? "NULL_KEY" : tipoId) {
            case "PROPIA" -> incidenciaPropia.getId();
            case "AJENA" -> incidenciaAjena.getId();
            case "NO_EXISTE" -> "no-existe";
            case "NULL_KEY" -> null;
            default -> tipoId;
        };

        switch (esperado) {
            case "OK" -> assertEquals(incidenciaPropia.getId(), servicio.consultarDetalle(pacienteId, id).getId());
            case "ERROR_ARGUMENTO" -> assertThrows(
                    IllegalArgumentException.class, () -> servicio.consultarDetalle(pacienteId, id));
            case "NO_ENCONTRADO" -> assertThrows(
                    NoSuchElementException.class, () -> servicio.consultarDetalle(pacienteId, id));
            default -> throw new IllegalStateException("Esperado no soportado: " + esperado);
        }
    }
}
