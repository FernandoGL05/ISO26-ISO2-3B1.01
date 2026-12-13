package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadisticasGlobales;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.Protocolo;
import es.uclm.esi.iso2.B101.servidor.dominio.ProtocoloIntegracion;
import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.dominio.SistemaExterno;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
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
import es.uclm.esi.iso2.B101.servidor.seguridad.GestorContrasenas;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EstadisticasGlobalesServicioTest {
    private static final Instant AHORA = Instant.parse("2026-12-11T10:00:00Z");
    private static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);

    private RepositorioUsuariosMemoria repoUsuarios;
    private RepositorioPacientesMemoria repoPacientes;
    private RepositorioCitasMemoria repoCitas;
    private RepositorioTiposPruebaMemoria repoTiposPrueba;
    private RepositorioProtocolosMemoria repoProtocolos;
    private RepositorioHorariosMemoria repoHorarios;
    private RepositorioListaEsperaMemoria repoListaEspera;
    private RepositorioIntegracionesMemoria repoIntegraciones;
    private RepositorioAuditoriaAccesoMemoria repoAuditoria;
    private RepositorioReportesUsoMemoria repoReportes;
    private ServicioEstadisticasGlobales servicio;

    @BeforeEach
    void preparar() {
        GestorContrasenas gestor = new GestorContrasenas();
        repoUsuarios = RepositorioUsuariosMemoria.conUsuariosPorDefecto(gestor);
        repoPacientes = new RepositorioPacientesMemoria();
        repoCitas = new RepositorioCitasMemoria();
        repoTiposPrueba = new RepositorioTiposPruebaMemoria();
        repoProtocolos = new RepositorioProtocolosMemoria();
        repoHorarios = new RepositorioHorariosMemoria();
        repoListaEspera = new RepositorioListaEsperaMemoria(new RepositorioPoliticasCitacionMemoria());
        repoIntegraciones = new RepositorioIntegracionesMemoria();
        repoAuditoria = new RepositorioAuditoriaAccesoMemoria();
        repoReportes = new RepositorioReportesUsoMemoria();

        servicio = new ServicioEstadisticasGlobales(
                repoUsuarios,
                repoPacientes,
                repoCitas,
                repoTiposPrueba,
                repoProtocolos,
                repoHorarios,
                repoListaEspera,
                repoIntegraciones,
                repoAuditoria,
                repoReportes,
                RELOJ);
    }

    @Test
    void agregaEstadisticasRealesDeTodosLosRepositorios() {
        GestorContrasenas gestor = new GestorContrasenas();
        repoUsuarios.registrarUsuario("USR-005", "medico2", "Dra. Inés", "clave123", Rol.MEDICO, false, gestor);

        repoPacientes.crear(new Paciente("PAC-1", "11111111A", "Ana", "López",
                LocalDate.of(1990, 1, 1), "600000001", "ana@sescam.es", "C/ Mayor 1", true));
        repoPacientes.crear(new Paciente("PAC-2", "22222222B", "Luis", "Pérez",
                LocalDate.of(1985, 5, 10), "600000002", "luis@sescam.es", "C/ Sol 2", false));

        repoCitas.guardar(new Cita("CIT-1", "PAC-1", "MED-1", "TAC", LocalDateTime.now(RELOJ)));
        Cita cancelada = new Cita("CIT-2", "PAC-2", "MED-1", "Eco", LocalDateTime.now(RELOJ).plusDays(1));
        cancelada.cancelar();
        repoCitas.guardar(cancelada);

        repoTiposPrueba.guardar(new TipoPrueba("TP-1", "TAC", "TAC", "TAC-1", "Sala 1",
                30, "Ayuno", true, true, "Plomo", PrioridadPrueba.PREFERENTE, true, true));
        repoTiposPrueba.guardar(new TipoPrueba("TP-2", "Eco", "ECO", "ECO-1", "Sala 2",
                20, "Sin prep", false, false, "Ninguno", PrioridadPrueba.ORDINARIA, false, false));

        repoProtocolos.guardar(new Protocolo("PRT-1", "PROT-1", "TAC Craneal", "TP-1",
                "Desc", "Prep", "Seg", false, 1, true));
        repoProtocolos.guardar(new Protocolo("PRT-2", "PROT-2", "Eco Abdominal", "TP-2",
                "Desc", "Prep", "Seg", false, 1, false));

        repoHorarios.guardar(new HorarioOperativo("HOR-1", TipoRecursoHorario.SALA, "SALA-1",
                DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(14, 0), 30, true, ""));
        repoHorarios.guardar(new HorarioOperativo("HOR-2", TipoRecursoHorario.SALA, "SALA-2",
                DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(12, 0), 30, false, ""));

        repoListaEspera.guardar(new EntradaListaEspera(
                "LE-1", "PAC-1", "MED-1", "TAC", PrioridadPrueba.PREFERENTE, LocalDateTime.now(RELOJ)));

        repoIntegraciones.guardar(new IntegracionHospitalaria(
                "INT-1", "PACS", SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM,
                "https://pacs.sescam.es", 30, true, 1, "admin1", LocalDateTime.now(RELOJ)));
        repoIntegraciones.guardar(new IntegracionHospitalaria(
                "INT-2", "SSO", SistemaExterno.SSO, ProtocoloIntegracion.OIDC,
                "https://sso.sescam.es", 15, false, 1, "admin1", LocalDateTime.now(RELOJ)));

        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                AHORA, "USR-004", "admin1", true, "OK", "/api/auth/login", "INICIAR_SESION", "AUTENTICACION", ""));
        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                AHORA, "USR-002", "", false, "Denegado", "/api/admin", "", "", ""));

        EstadisticasGlobales stats = servicio.generarEstadisticasGlobales();
        assertEquals(AHORA, stats.generadoEn());
        assertEquals(5, stats.totalUsuarios());
        assertEquals(4, stats.usuariosActivos());
        assertEquals(2, stats.usuariosPorRol().get("MEDICO"));
        assertEquals(2, stats.totalPacientes());
        assertEquals(1, stats.pacientesActivos());
        assertEquals(2, stats.totalCitas());
        assertEquals(1, stats.citasPorEstado().get("PROGRAMADA"));
        assertEquals(1, stats.citasPorEstado().get("CANCELADA"));
        assertEquals(2, stats.totalTiposPrueba());
        assertEquals(1, stats.tiposPruebaActivos());
        assertEquals(2, stats.totalProtocolos());
        assertEquals(1, stats.protocolosActivos());
        assertEquals(2, stats.totalHorarios());
        assertEquals(1, stats.horariosActivos());
        assertEquals(1, stats.entradasListaEsperaPendientes());
        assertEquals(2, stats.totalIntegraciones());
        assertEquals(1, stats.integracionesActivas());
        assertEquals(2, stats.totalEventosAuditoria());
        assertEquals(1, stats.eventosExitosos());
        assertEquals(1, stats.eventosDenegados());
        assertEquals(1, stats.eventosPorOperacion().get("INICIAR_SESION"));
        assertEquals(1, stats.eventosPorOperacion().get("SIN_CLASIFICAR"));
        assertEquals(1, stats.eventosPorTipoRecurso().get("SIN_CLASIFICAR"));
    }

    @Test
    void validaInvariantesDeDominioYListado() {
        assertThrows(IllegalArgumentException.class, () -> new EstadisticasGlobales(
                AHORA, -1, 0, Map.of(), 0, 0, 0, Map.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, Map.of(), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new ReporteUso(
                "REP-1", "Titulo", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10),
                null, null, TipoResultadoFiltro.TODOS, AHORA, "admin1",
                2, 1, 0, 1, Map.of(), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new ReporteUso(
                "REP-1", "Titulo", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10),
                null, null, TipoResultadoFiltro.TODOS, AHORA, "admin1",
                -1, 0, 0, 0, Map.of(), Map.of()));
        assertNull(ReporteUso.normalizarFiltroOpcional("   ", "filtro"));

        ReporteUso rep = servicio.generarReporteUso(
                "Reporte diario",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 11),
                "  ",
                null,
                TipoResultadoFiltro.TODOS,
                "admin1");
        assertNull(rep.getTipoRecursoFiltro());
        assertNull(rep.getOperacionFiltro());
        assertEquals(1, servicio.listarReportesUso().size());
        assertEquals(rep.getId(), servicio.obtenerReporteUso(" " + rep.getId() + " ").getId());
        assertTrue(repoReportes.buscarPorId(" ").isEmpty());
    }

    @Test
    void generaReportesConcurrentementeSinColisionDeIdentificadores() throws Exception {
        repoAuditoria.registrar(new RegistroAuditoriaAcceso(
                AHORA, "", "", true, "Anónimo sin usuario", "/api", "PING", "SISTEMA", ""));
        int hilos = 8;
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        try {
            List<Callable<ReporteUso>> tareas = java.util.stream.IntStream.range(0, hilos)
                    .<Callable<ReporteUso>>mapToObj(i -> () -> {
                        salida.await();
                        return servicio.generarReporteUso(
                                "Reporte concurrente " + i,
                                LocalDate.of(2026, 12, 10),
                                LocalDate.of(2026, 12, 11),
                                null,
                                null,
                                TipoResultadoFiltro.TODOS,
                                "admin1");
                    })
                    .toList();
            List<Future<ReporteUso>> futuros = tareas.stream().map(pool::submit).toList();
            salida.countDown();
            Set<String> ids = new HashSet<>();
            for (Future<ReporteUso> futuro : futuros) {
                ids.add(futuro.get().getId());
            }
            assertEquals(hilos, ids.size());
            assertEquals(hilos, servicio.listarReportesUso().size());
        } finally {
            pool.shutdownNow();
        }
    }
}
