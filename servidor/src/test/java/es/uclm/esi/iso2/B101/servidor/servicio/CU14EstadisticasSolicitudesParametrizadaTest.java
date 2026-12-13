package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PruebaRealizada;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioNecesidadesCitaSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPruebaMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos CP-CU14-04 a CP-CU14-26 del diseño de pruebas
 * (docs/pruebas/CU14-diseno-pruebas.md). CP-CU14-01, 02 y 03 ya están
 * cubiertos por ServicioEstadisticasSolicitudesTest.
 */
class CU14EstadisticasSolicitudesParametrizadaTest {
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
    private static final String MEDICO = "medico-1";
    private static final String PACIENTE = "paciente-1";

    private RepositorioPrescripcionesDiagnosticasMemoria solicitudes;
    private RepositorioHistorialPruebasMemoria historial;
    private RepositorioTiposPruebaMemoria tipos;
    private ServicioEstadisticasSolicitudes servicio;

    @BeforeEach
    void preparar() {
        solicitudes = new RepositorioPrescripcionesDiagnosticasMemoria();
        historial = new RepositorioHistorialPruebasMemoria();
        tipos = new RepositorioTiposPruebaMemoria();
        servicio = crearServicio();
    }

    @ParameterizedTest(name = "{0}: consulta aislada por médico")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-04, medico-1, medico-2"
    })
    void aislaLasEstadisticasPorMedico(String caso, String medicoAjeno, String medicoConsultado) {
        registrarSolicitud("s-medico-1", medicoAjeno, "paciente-1", "TAC", "09:00", "REALIZADA");
        registrarRealizacion("r-medico-1", "paciente-1", "TAC", "09:31", "s-medico-1");
        registrarSolicitud("s-ajena", medicoConsultado, "paciente-2", "TAC", "09:00", "REALIZADA");
        registrarRealizacion("r-ajena", "paciente-2", "TAC", "09:01", "s-ajena");
        registrarTipo("TP-2", "TAC", 30);

        var resultado = servicio.consultar(medicoConsultado);

        assertEquals(1, resultado.numeroEsperas(), caso);
        assertEquals(1L, resultado.minimo(), caso);
        assertEquals("1.00", resultado.media().toPlainString(), caso);
        assertEquals(1L, resultado.maximo(), caso);
        assertEquals(1, resultado.usoRecursos().size(), caso);
        assertEquals(1L, resultado.usoRecursos().get(0).numeroSolicitudes(), caso);
        assertEquals(30L, resultado.usoRecursos().get(0).minutosEstimados(), caso);
        assertEquals(0, resultado.totalNecesidades(), caso);
        assertNull(resultado.porcentajeAdherencia(), caso);
    }

    @ParameterizedTest(name = "{0}: redondea la media de las esperas")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-05, 09:00, 09:31, 09:31:15"
    })
    void redondeaLaMediaDeLasEsperas(
            String caso, String horaSolicitud, String primeraRealizacion, String segundaRealizacion) {
        registrarSolicitud("s-1", MEDICO, PACIENTE, "TAC", horaSolicitud, "REALIZADA");
        registrarSolicitud("s-2", MEDICO, "paciente-2", "TAC", horaSolicitud, "REALIZADA");
        registrarRealizacion("r-1", PACIENTE, "TAC", primeraRealizacion, "s-1");
        registrarRealizacion("r-2", "paciente-2", "TAC", segundaRealizacion, "s-2");

        var resultado = servicio.consultar(MEDICO);

        assertEquals(2, resultado.numeroEsperas(), caso);
        assertEquals(31L, resultado.minimo(), caso);
        assertEquals("31.13", resultado.media().toPlainString(), caso);
        assertEquals(31L, resultado.maximo(), caso);
    }

    @ParameterizedTest(name = "{0}: valida medicoId")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-06, NULL",
        "CP-CU14-07, ''",
        "CP-CU14-08, ' '"
    })
    void rechazaUnMedicoIdInvalido(String caso, String medicoId) {
        assertThrows(IllegalArgumentException.class, () -> servicio.consultar(medicoId), caso);
    }

    @ParameterizedTest(name = "{0}: filtra las esperas por estado y duración")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-09, REALIZADA, 09:00, 09:10, 1, 10, 10.00, 10",
        "CP-CU14-10, REALIZADA, 09:00, 09:00, 1, 0, 0.00, 0",
        "CP-CU14-11, REALIZADA, 09:01, 09:00, 0, NULL, NULL, NULL",
        "CP-CU14-12, PENDIENTE, 09:00, 09:10, 0, NULL, NULL, NULL",
        "CP-CU14-13, CITADA, 09:00, 09:10, 0, NULL, NULL, NULL",
        "CP-CU14-14, CANCELADA, 09:00, 09:10, 0, NULL, NULL, NULL"
    })
    void filtraLasEsperasPorEstadoYDuracion(
            String caso,
            String estado,
            String horaSolicitud,
            String horaRealizacion,
            int esperasEsperadas,
            String minimoEsperado,
            String mediaEsperada,
            String maximoEsperado) {
        registrarSolicitud("s-1", MEDICO, PACIENTE, "TAC", horaSolicitud, estado);
        registrarRealizacion("r-1", PACIENTE, "TAC", horaRealizacion, "s-1");

        var resultado = servicio.consultar(MEDICO);

        assertEsperas(
                resultado,
                esperasEsperadas,
                minimoEsperado,
                mediaEsperada,
                maximoEsperado,
                caso);
    }

    @ParameterizedTest(name = "{0}: requiere la solicitud y paciente enlazados")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-15, r-1, paciente-1, NULL",
        "CP-CU14-16, r-1, paciente-1, s-otro",
        "CP-CU14-17, r-1, paciente-2, s-1"
    })
    void requiereSolicitudIdYPacienteEnlazados(
            String caso, String idRealizacion, String pacienteRealizacion, String solicitudIdRealizacion) {
        registrarSolicitud("s-1", MEDICO, PACIENTE, "TAC", "09:00", "REALIZADA");
        registrarRealizacion(
                idRealizacion, pacienteRealizacion, "TAC", "09:10", solicitudIdRealizacion);

        var resultado = servicio.consultar(MEDICO);

        assertEsperas(resultado, 0, null, null, null, caso);
    }

    @ParameterizedTest(name = "{0}: selecciona la realización enlazada más temprana")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-18, r-2, 09:20, r-1, 09:10",
        // CP-CU14-19 no distingue el desempate: las dos realizaciones producen el mismo agregado.
        "CP-CU14-19, r-01, 09:10, r-02, 09:10"
    })
    void seleccionaLaRealizacionMasTemprana(
            String caso,
            String idPrimera,
            String horaPrimera,
            String idSegunda,
            String horaSegunda) {
        registrarSolicitud("s-1", MEDICO, PACIENTE, "TAC", "09:00", "REALIZADA");
        registrarRealizacion(idPrimera, PACIENTE, "TAC", horaPrimera, "s-1");
        registrarRealizacion(idSegunda, PACIENTE, "TAC", horaSegunda, "s-1");

        var resultado = servicio.consultar(MEDICO);

        assertEquals(1, resultado.numeroEsperas(), caso);
        assertEquals(10L, resultado.minimo(), caso);
        assertEquals("10.00", resultado.media().toPlainString(), caso);
        assertEquals(10L, resultado.maximo(), caso);
    }

    @ParameterizedTest(name = "{0}: resuelve el tipo y agrupa por su texto")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-20, TAC, TP-2, TAC, 30, TAC, 30, Sala TAC, Tomógrafo",
        "CP-CU14-21, TP-1, TP-1, Otro tipo, 15, TP-1, 15, Sala TAC, Tomógrafo",
        "CP-CU14-22, SIN-CATALOGO, NULL, NULL, NULL, SIN-CATALOGO, NULL, NULL, NULL",
        "CP-CU14-23, tac, TP-2, TAC, 30, tac, NULL, NULL, NULL",
        "CP-CU14-26, ' TAC ', TP-2, TAC, 30, ' TAC ', NULL, NULL, NULL"
    })
    void resuelveTipoPorNombreExactoPorIdOSinCatalogo(
            String caso,
            String tipoSolicitud,
            String idTipo,
            String nombreTipo,
            String duracionTipo,
            String tipoEsperado,
            String minutosEsperados,
            String salaEsperada,
            String equipoEsperado) {
        registrarSolicitud("s-1", MEDICO, PACIENTE, tipoSolicitud, "09:00", "PENDIENTE");
        if (idTipo != null) {
            registrarTipo(idTipo, nombreTipo, Integer.parseInt(duracionTipo));
        }

        var resultado = servicio.consultar(MEDICO);

        assertEquals(1, resultado.usoRecursos().size(), caso);
        var uso = resultado.usoRecursos().get(0);
        assertEquals(tipoEsperado, uso.tipoPrueba(), caso);
        assertEquals(1L, uso.numeroSolicitudes(), caso);
        assertEquals(
                minutosEsperados == null ? null : Long.valueOf(minutosEsperados),
                uso.minutosEstimados(),
                caso);
        assertEquals(salaEsperada, uso.salaRequerida(), caso);
        assertEquals(equipoEsperado, uso.equipoRequerido(), caso);
    }

    @ParameterizedTest(name = "{0}: incluye canceladas al estimar recursos")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-24, TAC, CANCELADA, TP-2, TAC, 30"
    })
    void incluyeSolicitudesCanceladasEnUsoDeRecursos(
            String caso, String tipoSolicitud, String estado, String idTipo, String nombreTipo, int duracion) {
        registrarSolicitud("s-1", MEDICO, PACIENTE, tipoSolicitud, "09:00", estado);
        registrarTipo(idTipo, nombreTipo, duracion);

        var resultado = servicio.consultar(MEDICO);

        assertEquals(1, resultado.usoRecursos().size(), caso);
        assertEquals(1L, resultado.usoRecursos().get(0).numeroSolicitudes(), caso);
        assertEquals(30L, resultado.usoRecursos().get(0).minutosEstimados(), caso);
    }

    @ParameterizedTest(name = "{0}: ordena grupos por texto")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU14-25, TAC, TP-1, SIN-CATALOGO"
    })
    void ordenaGruposPorTexto(
            String caso, String primerTipo, String segundoTipo, String tercerTipo) {
        registrarSolicitud("s-1", MEDICO, "paciente-1", primerTipo, "09:00", "PENDIENTE");
        registrarSolicitud("s-2", MEDICO, "paciente-2", segundoTipo, "09:00", "PENDIENTE");
        registrarSolicitud("s-3", MEDICO, "paciente-3", tercerTipo, "09:00", "PENDIENTE");
        registrarTipo("TP-2", "TAC", 30);
        registrarTipo("TP-1", "Otro tipo", 15);

        var resultado = servicio.consultar(MEDICO);

        assertEquals(List.of("SIN-CATALOGO", "TAC", "TP-1"),
                resultado.usoRecursos().stream()
                        .map(ServicioEstadisticasSolicitudes.UsoRecursos::tipoPrueba)
                        .toList(),
                caso);
    }

    private ServicioEstadisticasSolicitudes crearServicio() {
        return new ServicioEstadisticasSolicitudes(
                new ServicioPrescripcionesDiagnosticas(
                        solicitudes, RELOJ, (medico, paciente) -> true),
                historial,
                new ServicioPrescripcionesSeguimiento(
                        new RepositorioPrescripcionesSeguimientoMemoria(),
                        new RepositorioNecesidadesCitaSeguimientoMemoria(),
                        RELOJ,
                        (medico, paciente) -> true),
                tipos);
    }

    private void registrarSolicitud(
            String id,
            String medicoId,
            String pacienteId,
            String tipoPrueba,
            String horaSolicitud,
            String estadoTexto) {
        EstadoSolicitudPrueba estado = EstadoSolicitudPrueba.valueOf(estadoTexto);
        SolicitudPruebaDiagnostica solicitud = new SolicitudPruebaDiagnostica(
                id,
                medicoId,
                pacienteId,
                tipoPrueba,
                "Indicación",
                "Justificación",
                PrioridadPrueba.ORDINARIA,
                fechaHora(horaSolicitud));
        if (estado == EstadoSolicitudPrueba.CITADA || estado == EstadoSolicitudPrueba.REALIZADA) {
            solicitud.cambiarEstado(EstadoSolicitudPrueba.CITADA, null);
        }
        if (estado == EstadoSolicitudPrueba.REALIZADA) {
            solicitud.cambiarEstado(EstadoSolicitudPrueba.REALIZADA, null);
        } else if (estado == EstadoSolicitudPrueba.CANCELADA) {
            solicitud.cambiarEstado(EstadoSolicitudPrueba.CANCELADA, "Cancelada");
        }
        solicitudes.guardar(solicitud);
    }

    private void registrarRealizacion(
            String id,
            String pacienteId,
            String tipoPrueba,
            String horaRealizacion,
            String solicitudId) {
        historial.registrar(new PruebaRealizada(
                id, pacienteId, tipoPrueba, fechaHora(horaRealizacion), solicitudId));
    }

    private void registrarTipo(String id, String nombre, int duracionEstimadaMinutos) {
        tipos.guardar(new TipoPrueba(
                id,
                nombre,
                "TAC",
                "Tomógrafo",
                "Sala TAC",
                duracionEstimadaMinutos,
                "Preparación",
                false,
                false,
                "Seguridad",
                PrioridadPrueba.ORDINARIA,
                false,
                true));
    }

    private static LocalDateTime fechaHora(String hora) {
        return LocalDateTime.of(
                LocalDate.of(2026, 12, 10), LocalTime.parse(hora));
    }

    private static void assertEsperas(
            ServicioEstadisticasSolicitudes.EstadisticasSolicitudes resultado,
            int numeroEsperado,
            String minimoEsperado,
            String mediaEsperada,
            String maximoEsperado,
            String caso) {
        assertEquals(numeroEsperado, resultado.numeroEsperas(), caso);
        assertEquals(
                minimoEsperado == null ? null : Long.valueOf(minimoEsperado),
                resultado.minimo(),
                caso);
        assertEquals(mediaEsperada, resultado.media() == null ? null : resultado.media().toPlainString(), caso);
        assertEquals(
                maximoEsperado == null ? null : Long.valueOf(maximoEsperado),
                resultado.maximo(),
                caso);
    }
}
