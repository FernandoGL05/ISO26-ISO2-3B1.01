package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.BloqueoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEspera;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos.InformeOperativo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos de prueba CP-CU19-xx del diseño de pruebas de CU19
 * (docs/pruebas/CU19-diseno-pruebas.md). Cada fila de un {@code @CsvSource} es un caso.
 *
 * <p>Datos de partida (lunes 30/11, 14/12 y 21/12 de 2026):
 * <ul>
 * <li>Horarios: med-A los lunes de 08:00 a 10:00 en huecos de 30 min (4 huecos); med-B los
 * lunes de 09:00 a 10:00 en un hueco de 60 min; med-C con horario inactivo y una sala
 * (no cuentan).</li>
 * <li>Bloqueo de med-A el 14/12 de 09:00 a 09:30.</li>
 * <li>Citas: c1 (med-A, TAC, 14/12 08:00), c2 (med-A, TAC, 14/12 08:30, cancelada),
 * c3 (Ecografía, 21/12 10:00, realizada), c4 (Ecografía, 21/12 11:00), c5 (Resonancia,
 * 14/12 12:00, cancelada) y c6 (TAC, 30/11 09:00, cancelada).</li>
 * <li>Lista de espera: e1 URGENTE → c1 (4 días), e2 ORDINARIA → c4 (17 días),
 * e3 PREFERENTE → c3 (entrada posterior a la cita: se descarta), e4 y e5 pendientes desde
 * el 12/12 y el 25/12, e6 cancelada, e7 ORDINARIA → c6 (1 día), e8 citada con una cita
 * que no existe y e9 PREFERENTE → c7 (Mamografía, 15/11 10:00) con espera de 0 minutos.</li>
 * </ul>
 */
class CU19InformesOperativosParametrizadaTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    private ServicioInformesOperativos servicio;

    @BeforeEach
    void preparar() {
        RepositorioHorariosMemoria horarios = new RepositorioHorariosMemoria();
        horarios.guardar(horario("H1", TipoRecursoHorario.MEDICO, "med-A", "08:00", "10:00", 30, true));
        horarios.guardar(horario("H2", TipoRecursoHorario.MEDICO, "med-B", "09:00", "10:00", 60, true));
        horarios.guardar(horario("H3", TipoRecursoHorario.MEDICO, "med-C", "08:00", "09:00", 30, false));
        horarios.guardar(horario("H4", TipoRecursoHorario.SALA, "sala-1", "08:00", "10:00", 30, true));

        RepositorioBloqueosAgendaMemoria bloqueos = new RepositorioBloqueosAgendaMemoria();
        bloqueos.guardar(new BloqueoAgenda("B1", "med-A", LocalDate.of(2026, 12, 14),
                LocalTime.of(9, 0), LocalTime.of(9, 30), "Formación", "admision-1"));

        RepositorioCitasMemoria citas = new RepositorioCitasMemoria();
        citas.guardar(cita("c1", "pac-1", "med-A", "TAC", "2026-12-14T08:00"));
        Cita c2 = cita("c2", "pac-2", "med-A", "TAC", "2026-12-14T08:30");
        c2.cancelar();
        citas.guardar(c2);
        Cita c3 = cita("c3", "pac-3", "med-Z", "Ecografía", "2026-12-21T10:00");
        c3.marcarRealizada();
        citas.guardar(c3);
        citas.guardar(cita("c4", "pac-4", "med-Z", "Ecografía", "2026-12-21T11:00"));
        Cita c5 = cita("c5", "pac-5", "med-Z", "Resonancia", "2026-12-14T12:00");
        c5.cancelar();
        citas.guardar(c5);
        Cita c6 = cita("c6", "pac-6", "med-Z", "TAC", "2026-11-30T09:00");
        c6.cancelar();
        citas.guardar(c6);
        citas.guardar(cita("c7", "pac-11", "med-Z", "Mamografía", "2026-11-15T10:00"));

        RepositorioListaEsperaMemoria lista = new RepositorioListaEsperaMemoria();
        lista.guardar(entrada("e1", "pac-1", "TAC", PrioridadPrueba.URGENTE, "2026-12-10T08:00").asignarCita("c1"));
        lista.guardar(entrada("e2", "pac-4", "Ecografía", PrioridadPrueba.ORDINARIA, "2026-12-04T11:00").asignarCita("c4"));
        lista.guardar(entrada("e3", "pac-3", "Ecografía", PrioridadPrueba.PREFERENTE, "2026-12-21T10:30").asignarCita("c3"));
        lista.guardar(entrada("e4", "pac-7", "TAC", PrioridadPrueba.ORDINARIA, "2026-12-12T09:00"));
        lista.guardar(entrada("e5", "pac-8", "TAC", PrioridadPrueba.ORDINARIA, "2026-12-25T09:00"));
        lista.guardar(entrada("e6", "pac-9", "TAC", PrioridadPrueba.URGENTE, "2026-12-01T09:00").cancelar());
        lista.guardar(entrada("e7", "pac-6", "TAC", PrioridadPrueba.ORDINARIA, "2026-11-29T09:00").asignarCita("c6"));
        lista.guardar(entrada("e8", "pac-10", "TAC", PrioridadPrueba.URGENTE, "2026-12-01T09:00").asignarCita("c-inexistente"));
        lista.guardar(entrada("e9", "pac-11", "Mamografía", PrioridadPrueba.PREFERENTE, "2026-11-15T10:00").asignarCita("c7"));

        servicio = new ServicioInformesOperativos(horarios, citas, lista,
                new ServicioAgendasDiarias(horarios, citas, bloqueos, RELOJ));
    }

    // ---------------------------------------------------------------
    // Tabla 1. Validación del periodo (CP-CU19-01 a 09)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: desde={1}, hasta={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU19-01, 2026-12-14, 2026-12-14, OK",
        "CP-CU19-02, NULL,       2026-12-14, ERROR",
        "CP-CU19-03, 2026-12-14, NULL,       ERROR",
        "CP-CU19-04, NULL,       NULL,       ERROR",
        "CP-CU19-05, 2026-12-15, 2026-12-14, ERROR",
        "CP-CU19-06, 2026-12-01, 2027-03-02, OK",
        "CP-CU19-07, 2026-12-01, 2027-03-03, ERROR",
        "CP-CU19-08, 2026-12-31, 2027-01-01, OK",
        "CP-CU19-09, 2028-02-01, 2028-05-02, OK",
    })
    void validaElPeriodo(String caso, String desde, String hasta, String esperado) {
        LocalDate d = desde == null ? null : LocalDate.parse(desde);
        LocalDate h = hasta == null ? null : LocalDate.parse(hasta);
        if ("OK".equals(esperado)) {
            InformeOperativo informe = servicio.generar(d, h);
            assertEquals(d, informe.desde(), caso);
            assertEquals(h, informe.hasta(), caso);
        } else {
            assertThrows(IllegalArgumentException.class, () -> servicio.generar(d, h), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Ocupación de agendas (CP-CU19-10 a 14)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1}..{2} -> L={3} O={4} B={5} %={6}; med-A %={7}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU19-10, 2026-12-14, 2026-12-14, 3, 1, 1, 25.00, 33.33",
        "CP-CU19-11, 2026-12-15, 2026-12-20, 0, 0, 0, NULL,  NULL",
        "CP-CU19-12, 2026-12-14, 2026-12-21, 8, 1, 1, 11.11, 14.29",
        "CP-CU19-13, 2026-12-21, 2026-12-21, 5, 0, 0, 0.00,  0.00",
        "CP-CU19-14, 2026-11-30, 2026-11-30, 5, 0, 0, 0.00,  0.00",
    })
    void calculaLaOcupacion(String caso, String desde, String hasta, long libres, long ocupados,
            long bloqueados, String porcentaje, String porcentajeMedicoA) {
        var ocupacion = servicio.generar(LocalDate.parse(desde), LocalDate.parse(hasta)).ocupacion();
        assertEquals(libres, ocupacion.huecosLibres(), caso);
        assertEquals(ocupados, ocupacion.huecosOcupados(), caso);
        assertEquals(bloqueados, ocupacion.huecosBloqueados(), caso);
        assertDecimal(porcentaje, ocupacion.porcentajeOcupacion(), caso);
        assertEquals("med-A,med-B", ocupacion.medicos().stream()
                .map(ServicioInformesOperativos.OcupacionMedico::medicoId)
                .collect(Collectors.joining(",")), caso);
        assertDecimal(porcentajeMedicoA, ocupacion.medicos().get(0).porcentajeOcupacion(), caso);
    }

    // ---------------------------------------------------------------
    // Tabla 3. Tiempos de espera (CP-CU19-15 a 19b)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1}..{2} -> n={3} media={4} min={5} max={6} pend={7} desc={8}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU19-15, 2026-12-01, 2026-12-31, 2, 10.50, 4.00,  17.00, 2, 1, 1, 0, 1",
        "CP-CU19-16, 2026-12-14, 2026-12-14, 1, 4.00,  4.00,  4.00,  1, 0, 1, 0, 0",
        "CP-CU19-17, 2026-12-15, 2026-12-20, 0, NULL,  NULL,  NULL,  1, 0, 0, 0, 0",
        "CP-CU19-18, 2026-11-30, 2026-11-30, 1, 1.00,  1.00,  1.00,  0, 0, 0, 0, 1",
        "CP-CU19-19, 2026-12-21, 2026-12-21, 1, 17.00, 17.00, 17.00, 1, 1, 0, 0, 1",
        "CP-CU19-19b, 2026-11-15, 2026-11-15, 1, 0.00,  0.00,  0.00,  0, 0, 0, 1, 0",
    })
    void calculaLosTiemposDeEspera(String caso, String desde, String hasta, int numero, String media,
            String minimo, String maximo, int pendientes, int descartadas,
            int urgentes, int preferentes, int ordinarias) {
        var esperas = servicio.generar(LocalDate.parse(desde), LocalDate.parse(hasta)).tiemposEspera();
        assertEquals(numero, esperas.numeroEsperas(), caso);
        assertDecimal(media, esperas.mediaDias(), caso);
        assertDecimal(minimo, esperas.minimoDias(), caso);
        assertDecimal(maximo, esperas.maximoDias(), caso);
        assertEquals(pendientes, esperas.pendientes(), caso);
        assertEquals(descartadas, esperas.descartadas(), caso);
        assertEquals(List.of(urgentes, preferentes, ordinarias), esperas.porPrioridad().stream()
                .map(ServicioInformesOperativos.EsperaPorPrioridad::numeroEsperas).toList(), caso);
    }

    // ---------------------------------------------------------------
    // Tabla 4. Cancelaciones (CP-CU19-20 a 24)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1}..{2} -> total={3} canceladas={4} %={5} tipos={6}")
    @CsvSource(nullValues = "NULL", delimiter = '|', value = {
        "CP-CU19-20 | 2026-12-01 | 2026-12-31 | 5 | 2 | 40.00  | Ecografía:2:0:0.00;Resonancia:1:1:100.00;TAC:2:1:50.00",
        "CP-CU19-21 | 2026-12-14 | 2026-12-14 | 3 | 2 | 66.67  | Resonancia:1:1:100.00;TAC:2:1:50.00",
        "CP-CU19-22 | 2026-12-15 | 2026-12-20 | 0 | 0 | NULL   | ''",
        "CP-CU19-23 | 2026-12-21 | 2026-12-21 | 2 | 0 | 0.00   | Ecografía:2:0:0.00",
        "CP-CU19-24 | 2026-11-30 | 2026-11-30 | 1 | 1 | 100.00 | TAC:1:1:100.00",
    })
    void calculaLasCancelaciones(String caso, String desde, String hasta, int total, int canceladas,
            String porcentaje, String porTipo) {
        var cancelaciones = servicio.generar(LocalDate.parse(desde), LocalDate.parse(hasta)).cancelaciones();
        assertEquals(total, cancelaciones.totalCitas(), caso);
        assertEquals(canceladas, cancelaciones.canceladas(), caso);
        assertDecimal(porcentaje, cancelaciones.porcentajeCancelacion(), caso);
        assertEquals(porTipo == null ? "" : porTipo, cancelaciones.porTipoPrueba().stream()
                .map(t -> t.tipoPrueba() + ":" + t.totalCitas() + ":" + t.canceladas() + ":"
                        + t.porcentajeCancelacion().toPlainString())
                .collect(Collectors.joining(";")), caso);
    }

    // ---------------------------------------------------------------
    // Tabla 5. Cálculo del porcentaje (CP-CU19-25 a 30)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1}/{2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU19-25, 1, 3, 33.33",
        "CP-CU19-26, 2, 3, 66.67",
        "CP-CU19-27, 0, 5, 0.00",
        "CP-CU19-28, 5, 5, 100.00",
        "CP-CU19-29, 0, 0, NULL",
        "CP-CU19-30, 1, 8, 12.50",
    })
    void calculaElPorcentaje(String caso, long numerador, long denominador, String esperado) {
        assertDecimal(esperado, ServicioInformesOperativos.porcentaje(numerador, denominador), caso);
    }

    // ---------------------------------------------------------------
    // Casos sueltos: dependencias nulas y repositorios que no listan
    // ---------------------------------------------------------------
    @Test
    void cpCu19_31_rechazaDependenciasNulas() {
        var horarios = new RepositorioHorariosMemoria();
        var citas = new RepositorioCitasMemoria();
        var lista = new RepositorioListaEsperaMemoria();
        var agendas = new ServicioAgendasDiarias(horarios, citas, new RepositorioBloqueosAgendaMemoria(), RELOJ);
        assertThrows(NullPointerException.class, () -> new ServicioInformesOperativos(null, citas, lista, agendas));
        assertThrows(NullPointerException.class, () -> new ServicioInformesOperativos(horarios, null, lista, agendas));
        assertThrows(NullPointerException.class, () -> new ServicioInformesOperativos(horarios, citas, null, agendas));
        assertThrows(NullPointerException.class, () -> new ServicioInformesOperativos(horarios, citas, lista, null));
    }

    @Test
    void cpCu19_32_losRepositoriosQueNoListanLanzanUnsupported() {
        RepositorioCitas citasSinListar = new RepositorioCitas() {
            @Override public void guardar(Cita cita) { }
            @Override public Optional<Cita> buscarPorId(String id) { return Optional.empty(); }
            @Override public List<Cita> buscarPorPacienteId(String pacienteId) { return List.of(); }
            @Override public List<Cita> buscarPorMedicoId(String medicoId) { return List.of(); }
        };
        RepositorioListaEspera listaSinListar = new RepositorioListaEspera() {
            @Override public void guardar(EntradaListaEspera entrada) { }
            @Override public Optional<EntradaListaEspera> buscarPorId(String id) { return Optional.empty(); }
            @Override public List<EntradaListaEspera> buscarPendientes() { return List.of(); }
            @Override public List<EntradaListaEspera> buscarPorPacienteId(String pacienteId) { return List.of(); }
        };
        assertThrows(UnsupportedOperationException.class, citasSinListar::listarTodas);
        assertThrows(UnsupportedOperationException.class, listaSinListar::listarTodas);
    }

    @Test
    void cpCu19_33_sinMedicosConHorarioLaOcupacionEstaVacia() {
        var horarios = new RepositorioHorariosMemoria();
        var citas = new RepositorioCitasMemoria();
        var vacio = new ServicioInformesOperativos(horarios, citas, new RepositorioListaEsperaMemoria(),
                new ServicioAgendasDiarias(horarios, citas, new RepositorioBloqueosAgendaMemoria(), RELOJ));
        InformeOperativo informe = vacio.generar(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14));
        assertEquals(0, informe.ocupacion().medicos().size());
        assertNull(informe.ocupacion().porcentajeOcupacion());
        assertNull(informe.cancelaciones().porcentajeCancelacion());
        assertEquals(0, informe.tiemposEspera().numeroEsperas());
    }

    // ---------------------------------------------------------------
    // Utilidades
    // ---------------------------------------------------------------
    private static void assertDecimal(String esperado, BigDecimal real, String caso) {
        if (esperado == null) {
            assertNull(real, caso);
        } else {
            assertEquals(new BigDecimal(esperado), real, caso);
        }
    }

    private static HorarioOperativo horario(String id, TipoRecursoHorario tipo, String recurso,
            String inicio, String fin, int duracion, boolean activo) {
        return new HorarioOperativo(id, tipo, recurso, DayOfWeek.MONDAY,
                LocalTime.parse(inicio), LocalTime.parse(fin), duracion, activo, "");
    }

    private static Cita cita(String id, String paciente, String medico, String tipo, String fechaHora) {
        return new Cita(id, paciente, medico, tipo, LocalDateTime.parse(fechaHora), 30);
    }

    private static EntradaListaEspera entrada(String id, String paciente, String tipo,
            PrioridadPrueba prioridad, String fechaEntrada) {
        return new EntradaListaEspera(id, paciente, "med-Z", tipo, prioridad, LocalDateTime.parse(fechaEntrada));
    }
}
