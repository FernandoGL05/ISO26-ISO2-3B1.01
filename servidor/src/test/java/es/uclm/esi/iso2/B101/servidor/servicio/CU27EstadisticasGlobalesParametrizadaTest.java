package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoResultadoFiltro;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegracionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPacientesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPoliticasCitacionMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioProtocolosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioReportesUsoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPruebaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de CU27 basadas en el diseño formal
 * ({@code docs/pruebas/CU27-diseno-pruebas.md}).
 */
class CU27EstadisticasGlobalesParametrizadaTest {
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);

    private ServicioEstadisticasGlobales servicio;

    @BeforeEach
    void preparar() {
        RepositorioAuditoriaAccesoMemoria repoAuditoria = new RepositorioAuditoriaAccesoMemoria();
        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                Instant.parse("2026-12-09T09:00:00Z"), "USR-004", "admin1", true,
                "Inicio correcto", "/api/auth/login", "INICIAR_SESION", "AUTENTICACION", ""));
        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                Instant.parse("2026-12-10T10:00:00Z"), "USR-002", "medico1", false,
                "Credenciales inválidas", "/api/auth/login", "INICIAR_SESION", "AUTENTICACION", ""));
        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                Instant.parse("2026-12-10T12:00:00Z"), "USR-004", "admin1", true,
                "Protocolo creado", "/api/protocolos", "CREAR_PROTOCOLO", "PROTOCOLO", "PRT-001"));
        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                Instant.parse("2026-12-12T08:00:00Z"), "USR-003", "admision1", true,
                "Paciente creado", "/api/pacientes", "CREAR_PACIENTE", "PACIENTE", "PAC-001"));

        servicio = new ServicioEstadisticasGlobales(
                new RepositorioUsuariosMemoria(),
                new RepositorioPacientesMemoria(),
                new RepositorioCitasMemoria(),
                new RepositorioTiposPruebaMemoria(),
                new RepositorioProtocolosMemoria(),
                new RepositorioHorariosMemoria(),
                new RepositorioListaEsperaMemoria(new RepositorioPoliticasCitacionMemoria()),
                new RepositorioIntegracionesMemoria(),
                repoAuditoria,
                new RepositorioReportesUsoMemoria(),
                RELOJ);
    }

    private static String expandir(String valor) {
        if (valor == null) {
            return null;
        }
        return switch (valor) {
            case "T120" -> "T".repeat(120);
            case "T121" -> "T".repeat(121);
            case "R60" -> "R".repeat(60);
            case "R61" -> "R".repeat(61);
            case "O60" -> "O".repeat(60);
            case "O61" -> "O".repeat(61);
            case "U61" -> "U".repeat(61);
            default -> valor;
        };
    }

    @ParameterizedTest(name = "{0}: titulo={1}, [{2}..{3}], recurso={4}, op={5}, res={6}, actor={7} -> {8}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU27-01, Uso global 3 dias, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, admin1, OK, 3, 2, 1, 2",
        "CP-CU27-02, A, 2026-12-10, 2026-12-10, NULL, NULL, EXITO, admin1, OK, 1, 1, 0, 1",
        "CP-CU27-03, T120, 2026-12-09, 2026-12-10, '', '   ', DENEGADO, admin1, OK, 1, 0, 1, 1",
        "CP-CU27-04, '  Uso Auth  ', 2026-12-09, 2026-12-11, autenticacion, iniciar_sesion, TODOS, admin1, OK, 2, 1, 1, 2",
        "CP-CU27-05, Rango maximo 366, 2025-12-10, 2026-12-11, R60, O60, TODOS, admin1, OK, 0, 0, 0, 0",
        "CP-CU27-06, NULL, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-07, '', 2026-12-09, 2026-12-11, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-08, '   ', 2026-12-09, 2026-12-11, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-09, T121, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-10, Uso, NULL, 2026-12-11, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-11, Uso, 2026-12-09, NULL, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-12, Uso, 2026-12-11, 2026-12-10, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-13, Uso, 2025-12-09, 2026-12-11, NULL, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-14, Uso, 2026-12-09, 2026-12-11, R61, NULL, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-15, Uso, 2026-12-09, 2026-12-11, NULL, O61, TODOS, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-16, Uso, 2026-12-09, 2026-12-11, NULL, NULL, NULL, admin1, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-17, Uso, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, NULL, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-18, Uso, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, '', ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-19, Uso, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, '   ', ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-20, Uso, 2026-12-09, 2026-12-11, NULL, NULL, TODOS, U61, ERROR_ARGUMENTO, 0, 0, 0, 0",
        "CP-CU27-21, Protocolos, 2026-12-09, 2026-12-11, PROTOCOLO, NULL, EXITO, admin1, OK, 1, 1, 0, 1",
        "CP-CU27-22, Sin coincidencias, 2026-12-09, 2026-12-11, PROTOCOLO, NULL, DENEGADO, admin1, OK, 0, 0, 0, 0",
        "CP-CU27-23, Solo dia 12, 2026-12-12, 2026-12-12, PACIENTE, CREAR_PACIENTE, TODOS, admin1, OK, 1, 1, 0, 1"
    })
    void casosGenerarReporteUso(
            String caso,
            String titulo,
            LocalDate desde,
            LocalDate hasta,
            String tipoRecurso,
            String operacion,
            TipoResultadoFiltro resultadoFiltro,
            String generadoPor,
            String esperado,
            int totalEsperado,
            int exitosEsperados,
            int denegadosEsperados,
            int usuariosEsperados) {
        String tituloExp = expandir(titulo);
        String recursoExp = expandir(tipoRecurso);
        String opExp = expandir(operacion);
        String actorExp = expandir(generadoPor);

        if ("ERROR_ARGUMENTO".equals(esperado)) {
            assertThrows(IllegalArgumentException.class, () -> servicio.generarReporteUso(
                    tituloExp, desde, hasta, recursoExp, opExp, resultadoFiltro, actorExp));
            return;
        }

        ReporteUso reporte = servicio.generarReporteUso(
                tituloExp, desde, hasta, recursoExp, opExp, resultadoFiltro, actorExp);
        assertNotNull(reporte.getId());
        assertEquals(tituloExp.trim(), reporte.getTitulo());
        assertEquals(totalEsperado, reporte.getTotalEventos());
        assertEquals(exitosEsperados, reporte.getEventosExitosos());
        assertEquals(denegadosEsperados, reporte.getEventosDenegados());
        assertEquals(usuariosEsperados, reporte.getUsuariosUnicos());
    }

    @ParameterizedTest(name = "{0}: consultar id={1} -> {2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU27-24, REP-0001, OK",
        "CP-CU27-25, NULL, ERROR_ARGUMENTO",
        "CP-CU27-26, '', ERROR_ARGUMENTO",
        "CP-CU27-27, '   ', ERROR_ARGUMENTO",
        "CP-CU27-28, REP-9999, NO_ENCONTRADO"
    })
    void casosObtenerReporteUso(String caso, String id, String esperado) {
        ReporteUso creado = servicio.generarReporteUso(
                "Reporte inicial",
                LocalDate.of(2026, 12, 9),
                LocalDate.of(2026, 12, 11),
                null,
                null,
                TipoResultadoFiltro.TODOS,
                "admin1");
        assertEquals("REP-0001", creado.getId());

        switch (esperado) {
            case "OK" -> assertEquals("REP-0001", servicio.obtenerReporteUso(id).getId());
            case "ERROR_ARGUMENTO" -> assertThrows(
                    IllegalArgumentException.class, () -> servicio.obtenerReporteUso(id));
            case "NO_ENCONTRADO" -> assertThrows(
                    ReporteUsoNoEncontradoException.class, () -> servicio.obtenerReporteUso(id));
            default -> throw new IllegalStateException("Resultado esperado no soportado: " + esperado);
        }
    }
}
