package es.uclm.esi.iso2.B101.servidor.persistencia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RepositorioPrescripcionesDiagnosticasMemoriaTest {
    private final RepositorioPrescripcionesDiagnosticasMemoria repositorio =
            new RepositorioPrescripcionesDiagnosticasMemoria();

    @Test
    @DisplayName("CP-CU08-35: guarda y recupera una solicitud por identificador")
    void guardaYRecuperaUnaSolicitudPorIdentificador() {
        SolicitudPruebaDiagnostica propia = solicitud("s-1", "m-1");
        repositorio.guardar(propia);

        assertEquals(propia, repositorio.buscarPorId("s-1").orElseThrow());
        assertEquals(List.of(propia), repositorio.buscarPorMedicoId("m-1"));
    }

    @Test
    @DisplayName("CP-CU08-36: guarda dos solicitudes distintas y las recupera")
    void guardaDosSolicitudesConIdsDistintos() {
        SolicitudPruebaDiagnostica primera = solicitud("s-1", "m-1");
        SolicitudPruebaDiagnostica segunda = solicitud("s-2", "m-2");
        repositorio.guardar(primera);
        repositorio.guardar(segunda);

        assertEquals(primera, repositorio.buscarPorId("s-1").orElseThrow());
        assertEquals(segunda, repositorio.buscarPorId("s-2").orElseThrow());
        assertEquals(List.of(primera), repositorio.buscarPorMedicoId("m-1"));
        assertEquals(List.of(segunda), repositorio.buscarPorMedicoId("m-2"));
    }

    @Test
    @DisplayName("CP-CU08-34, CP-CU08-37: rechaza nulos y duplicados; conserva la primera")
    void rechazaSolicitudesNulasIdsDuplicadosEIdentificadoresInvalidos() {
        SolicitudPruebaDiagnostica solicitud = solicitud("s-1", "m-1");
        assertThrows(IllegalArgumentException.class, () -> repositorio.guardar(null));
        repositorio.guardar(solicitud);
        assertThrows(IllegalStateException.class, () -> repositorio.guardar(solicitud("s-1", "m-2")));
        SolicitudPruebaDiagnostica conservada = repositorio.buscarPorId("s-1").orElseThrow();
        assertEquals("m-1", conservada.getMedicoId());
        assertEquals(solicitud, conservada);
    }

    @ParameterizedTest(name = "{0}: operacion={1}, valor={2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU08-38, buscarPorId, NULL",
        "CP-CU08-39, buscarPorMedicoId, ''"
    })
    @DisplayName("rechaza identificadores invalidos")
    void rechazaIdentificadoresInvalidos(String caso, String operacion, String valor) {
        if ("buscarPorId".equals(operacion)) {
            assertThrows(IllegalArgumentException.class, () -> repositorio.buscarPorId(valor));
        } else {
            assertThrows(IllegalArgumentException.class, () -> repositorio.buscarPorMedicoId(valor));
        }
    }

    @Test
    @DisplayName("CP-CU08-43: clear de la lista lanza UOE y conserva el repositorio")
    void listaRecuperadaNoPermiteClearYRepositorioPermaneceIntacto() {
        SolicitudPruebaDiagnostica solicitud = solicitud("s-1", "m-1");
        repositorio.guardar(solicitud);

        List<SolicitudPruebaDiagnostica> lista = repositorio.buscarPorMedicoId("m-1");
        assertThrows(UnsupportedOperationException.class, lista::clear);
        assertEquals(List.of(solicitud), repositorio.buscarPorMedicoId("m-1"));
        assertEquals(solicitud, repositorio.buscarPorId("s-1").orElseThrow());
    }

    private static SolicitudPruebaDiagnostica solicitud(String id, String medicoId) {
        return new SolicitudPruebaDiagnostica(
                id,
                medicoId,
                "paciente-1",
                "TAC",
                "Indicación",
                "Justificación",
                PrioridadPrueba.PREFERENTE,
                LocalDateTime.of(2026, 11, 22, 9, 0));
    }
}
