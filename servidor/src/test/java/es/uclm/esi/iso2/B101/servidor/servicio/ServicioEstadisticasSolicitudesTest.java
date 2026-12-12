package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.NecesidadCitaSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadSeguimiento;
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
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServicioEstadisticasSolicitudesTest {
    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void calculaEsperasUsoYAdherenciaSobreLosDatosPropios() {
        RepositorioPrescripcionesDiagnosticasMemoria solicitudes =
                new RepositorioPrescripcionesDiagnosticasMemoria();
        RepositorioHistorialPruebasMemoria historial =
                new RepositorioHistorialPruebasMemoria();
        RepositorioTiposPruebaMemoria tipos = new RepositorioTiposPruebaMemoria();
        solicitudes.guardar(solicitud(
                "s-1", "medico-1", "paciente-1", "TAC",
                LocalDateTime.of(2026, 12, 10, 9, 0), EstadoSolicitudPrueba.REALIZADA));
        solicitudes.guardar(solicitud(
                "s-2", "medico-1", "paciente-2", "TAC",
                LocalDateTime.of(2026, 12, 10, 9, 0), EstadoSolicitudPrueba.REALIZADA));
        solicitudes.guardar(solicitud(
                "s-cancelada", "medico-1", "paciente-cancelado", "TAC",
                LocalDateTime.of(2026, 12, 10, 9, 0), EstadoSolicitudPrueba.CANCELADA));
        solicitudes.guardar(solicitud(
                "s-3", "medico-1", "paciente-3", "TP-1",
                LocalDateTime.of(2026, 12, 10, 9, 0), EstadoSolicitudPrueba.PENDIENTE));
        solicitudes.guardar(solicitud(
                "s-4", "medico-1", "paciente-4", "SIN-CATALOGO",
                LocalDateTime.of(2026, 12, 10, 9, 0), EstadoSolicitudPrueba.CANCELADA));
        solicitudes.guardar(solicitud(
                "s-negativa", "medico-1", "paciente-negativo", "TAC",
                LocalDateTime.of(2026, 12, 10, 10, 0), EstadoSolicitudPrueba.REALIZADA));
        solicitudes.guardar(solicitud(
                "s-sin-realizacion", "medico-1", "paciente-sin-realizacion", "TAC",
                LocalDateTime.of(2026, 12, 10, 8, 0), EstadoSolicitudPrueba.REALIZADA));
        solicitudes.guardar(solicitud(
                "s-ajena", "medico-2", "paciente-ajeno", "TAC",
                LocalDateTime.of(2026, 12, 10, 9, 0), EstadoSolicitudPrueba.REALIZADA));

        historial.registrar(prueba(
                "r-1-tardia", "paciente-1", "s-1",
                LocalDateTime.of(2026, 12, 10, 10, 0)));
        historial.registrar(prueba(
                "r-1-primera", "paciente-1", "s-1",
                LocalDateTime.of(2026, 12, 10, 9, 31, 30)));
        historial.registrar(prueba(
                "r-2", "paciente-2", "s-2",
                LocalDateTime.of(2026, 12, 10, 9, 32)));
        historial.registrar(prueba(
                "r-negativa", "paciente-negativo", "s-negativa",
                LocalDateTime.of(2026, 12, 10, 9, 59)));
        historial.registrar(prueba(
                "r-ajena", "paciente-ajeno", "s-ajena",
                LocalDateTime.of(2026, 12, 10, 9, 1)));

        tipos.guardar(tipo("TP-1", "Otro tipo", 15));
        tipos.guardar(tipo("TP-2", "TAC", 30));
        ServicioEstadisticasSolicitudes servicio = crearServicio(
                solicitudes, historial, tipos,
                new RepositorioPrescripcionesSeguimientoMemoria(),
                new RepositorioNecesidadesCitaSeguimientoMemoria());

        var resultado = servicio.consultar("medico-1");

        assertEquals(2, resultado.numeroEsperas());
        assertEquals(31L, resultado.minimo());
        assertEquals("31.75", resultado.media().toPlainString());
        assertEquals(32L, resultado.maximo());
        assertEquals(3, resultado.usoRecursos().size());

        var tac = resultado.usoRecursos().stream()
                .filter(uso -> uso.tipoPrueba().equals("TAC"))
                .findFirst()
                .orElseThrow();
        assertEquals(5, tac.numeroSolicitudes());
        assertEquals(150L, tac.minutosEstimados());
        assertEquals("Sala TAC", tac.salaRequerida());
        assertEquals("Tomógrafo", tac.equipoRequerido());

        var idCatalogo = resultado.usoRecursos().stream()
                .filter(uso -> uso.tipoPrueba().equals("TP-1"))
                .findFirst()
                .orElseThrow();
        assertEquals(15L, idCatalogo.minutosEstimados());
        assertEquals("Sala TAC", idCatalogo.salaRequerida());

        var sinCatalogo = resultado.usoRecursos().stream()
                .filter(uso -> uso.tipoPrueba().equals("SIN-CATALOGO"))
                .findFirst()
                .orElseThrow();
        assertEquals(1, sinCatalogo.numeroSolicitudes());
        assertNull(sinCatalogo.minutosEstimados());
        assertNull(sinCatalogo.salaRequerida());
        assertNull(sinCatalogo.equipoRequerido());
        assertEquals(0, resultado.totalNecesidades());
        assertEquals(0, resultado.necesidadesProgramadas());
        assertNull(resultado.porcentajeAdherencia());
    }

    @Test
    void devuelveVaciosCuandoNoHaySolicitudesNiNecesidades() {
        ServicioEstadisticasSolicitudes servicio = crearServicio(
                new RepositorioPrescripcionesDiagnosticasMemoria(),
                new RepositorioHistorialPruebasMemoria(),
                new RepositorioTiposPruebaMemoria(),
                new RepositorioPrescripcionesSeguimientoMemoria(),
                new RepositorioNecesidadesCitaSeguimientoMemoria());

        var resultado = servicio.consultar("medico-1");

        assertEquals(0, resultado.numeroEsperas());
        assertNull(resultado.minimo());
        assertNull(resultado.media());
        assertNull(resultado.maximo());
        assertEquals(List.of(), resultado.usoRecursos());
        assertEquals(0, resultado.totalNecesidades());
        assertEquals(0, resultado.necesidadesProgramadas());
        assertNull(resultado.porcentajeAdherencia());
    }

    @Test
    void devuelveCeroPorCientoCuandoHayNecesidadesNoProgramadas() {
        var repositorioPrescripcionesSeguimiento =
                new RepositorioPrescripcionesSeguimientoMemoria();
        var repositorioNecesidades =
                new RepositorioNecesidadesCitaSeguimientoMemoria();
        ServicioPrescripcionesSeguimiento seguimiento = new ServicioPrescripcionesSeguimiento(
                repositorioPrescripcionesSeguimiento,
                repositorioNecesidades,
                RELOJ,
                (medico, paciente) -> true);
        seguimiento.registrarPrescripcion(
                "medico-1",
                "paciente-1",
                "TAC",
                "Seguimiento",
                12,
                LocalDate.of(2026, 12, 10),
                PrioridadSeguimiento.ORDINARIA);
        ServicioEstadisticasSolicitudes servicio = new ServicioEstadisticasSolicitudes(
                new ServicioPrescripcionesDiagnosticas(
                        new RepositorioPrescripcionesDiagnosticasMemoria(),
                        RELOJ,
                        (medico, paciente) -> true),
                new RepositorioHistorialPruebasMemoria(),
                seguimiento,
                new RepositorioTiposPruebaMemoria());

        var resultado = servicio.consultar("medico-1");

        assertEquals(2, resultado.totalNecesidades());
        assertEquals(0, resultado.necesidadesProgramadas());
        assertEquals("0.00", resultado.porcentajeAdherencia().toPlainString());
    }

    private ServicioEstadisticasSolicitudes crearServicio(
            RepositorioPrescripcionesDiagnosticasMemoria solicitudes,
            RepositorioHistorialPruebasMemoria historial,
            RepositorioTiposPruebaMemoria tipos,
            RepositorioPrescripcionesSeguimientoMemoria prescripcionesSeguimiento,
            RepositorioNecesidadesCitaSeguimientoMemoria necesidades) {
        return new ServicioEstadisticasSolicitudes(
                new ServicioPrescripcionesDiagnosticas(
                        solicitudes, RELOJ, (medico, paciente) -> true),
                historial,
                new ServicioPrescripcionesSeguimiento(
                        prescripcionesSeguimiento,
                        necesidades,
                        RELOJ,
                        (medico, paciente) -> true),
                tipos);
    }

    private static SolicitudPruebaDiagnostica solicitud(
            String id,
            String medicoId,
            String pacienteId,
            String tipo,
            LocalDateTime fecha,
            EstadoSolicitudPrueba estado) {
        SolicitudPruebaDiagnostica solicitud = new SolicitudPruebaDiagnostica(
                id,
                medicoId,
                pacienteId,
                tipo,
                "Indicación",
                "Justificación",
                PrioridadPrueba.ORDINARIA,
                fecha);
        if (estado == EstadoSolicitudPrueba.CITADA
                || estado == EstadoSolicitudPrueba.REALIZADA) {
            solicitud.cambiarEstado(EstadoSolicitudPrueba.CITADA, null);
        }
        if (estado == EstadoSolicitudPrueba.REALIZADA) {
            solicitud.cambiarEstado(EstadoSolicitudPrueba.REALIZADA, null);
        } else if (estado == EstadoSolicitudPrueba.CANCELADA) {
            solicitud.cambiarEstado(EstadoSolicitudPrueba.CANCELADA, "Cancelada");
        }
        return solicitud;
    }

    private static PruebaRealizada prueba(
            String id, String pacienteId, String solicitudId, LocalDateTime fecha) {
        return new PruebaRealizada(id, pacienteId, "TAC", fecha, solicitudId);
    }

    private static TipoPrueba tipo(String id, String nombre, int minutos) {
        return new TipoPrueba(
                id,
                nombre,
                "TAC",
                "Tomógrafo",
                "Sala TAC",
                minutos,
                "Preparación",
                false,
                false,
                "Seguridad",
                PrioridadPrueba.ORDINARIA,
                false,
                true);
    }
}
