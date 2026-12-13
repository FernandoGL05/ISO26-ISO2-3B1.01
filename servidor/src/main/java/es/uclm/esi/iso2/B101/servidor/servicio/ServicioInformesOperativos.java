package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoEntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoHuecoAgenda;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorarios;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEspera;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Informes operativos para Admisión (RF19 / CU19): ocupación de agendas, tiempos de espera
 * y cancelaciones en un periodo de fechas.
 *
 * <p>Es una operación de solo lectura: consulta las agendas diarias (CU17), las citas
 * (CU02/CU16) y la lista de espera (CU18) sin modificarlas. Las reglas de cálculo están
 * en la decisión D-040.</p>
 */
public final class ServicioInformesOperativos {
    /** Número máximo de días (ambos incluidos) que puede abarcar un informe. */
    public static final int MAXIMO_DIAS_PERIODO = 92;

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal MINUTOS_POR_DIA = BigDecimal.valueOf(24 * 60);

    private final RepositorioHorarios repositorioHorarios;
    private final RepositorioCitas repositorioCitas;
    private final RepositorioListaEspera repositorioListaEspera;
    private final ServicioAgendasDiarias servicioAgendasDiarias;

    public ServicioInformesOperativos(
            RepositorioHorarios repositorioHorarios,
            RepositorioCitas repositorioCitas,
            RepositorioListaEspera repositorioListaEspera,
            ServicioAgendasDiarias servicioAgendasDiarias) {
        this.repositorioHorarios = Objects.requireNonNull(
                repositorioHorarios, "repositorioHorarios no puede ser nulo");
        this.repositorioCitas = Objects.requireNonNull(
                repositorioCitas, "repositorioCitas no puede ser nulo");
        this.repositorioListaEspera = Objects.requireNonNull(
                repositorioListaEspera, "repositorioListaEspera no puede ser nulo");
        this.servicioAgendasDiarias = Objects.requireNonNull(
                servicioAgendasDiarias, "servicioAgendasDiarias no puede ser nulo");
    }

    /**
     * Genera el informe operativo del periodo [desde, hasta], ambos días incluidos.
     *
     * @throws IllegalArgumentException si falta alguna fecha, si {@code desde} es posterior a
     *         {@code hasta} o si el periodo supera {@link #MAXIMO_DIAS_PERIODO} días
     */
    public InformeOperativo generar(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        return new InformeOperativo(
                desde,
                hasta,
                calcularOcupacion(desde, hasta),
                calcularTiemposEspera(desde, hasta),
                calcularCancelaciones(desde, hasta));
    }

    private static void validarPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("Las fechas desde y hasta son obligatorias");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha desde no puede ser posterior a hasta");
        }
        long dias = ChronoUnit.DAYS.between(desde, hasta) + 1;
        if (dias > MAXIMO_DIAS_PERIODO) {
            throw new IllegalArgumentException(
                    "El periodo no puede superar " + MAXIMO_DIAS_PERIODO + " días");
        }
    }

    // ---------------------------------------------------------------- ocupación de agendas

    private OcupacionAgendas calcularOcupacion(LocalDate desde, LocalDate hasta) {
        List<String> medicos = repositorioHorarios.listarTodos().stream()
                .filter(h -> h.getTipoRecurso() == TipoRecursoHorario.MEDICO)
                .filter(HorarioOperativo::isActivo)
                .map(HorarioOperativo::getRecursoId)
                .distinct()
                .sorted()
                .toList();
        List<OcupacionMedico> porMedico = new ArrayList<>();
        long libres = 0;
        long ocupados = 0;
        long bloqueados = 0;
        for (String medicoId : medicos) {
            long libresMedico = 0;
            long ocupadosMedico = 0;
            long bloqueadosMedico = 0;
            for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
                ServicioAgendasDiarias.AgendaDiaria agenda =
                        servicioAgendasDiarias.consultarAgendaDiaria(medicoId, dia);
                libresMedico += agenda.contar(EstadoHuecoAgenda.LIBRE);
                ocupadosMedico += agenda.contar(EstadoHuecoAgenda.OCUPADO);
                bloqueadosMedico += agenda.contar(EstadoHuecoAgenda.BLOQUEADO);
            }
            porMedico.add(new OcupacionMedico(
                    medicoId, libresMedico, ocupadosMedico, bloqueadosMedico,
                    porcentaje(ocupadosMedico, libresMedico + ocupadosMedico)));
            libres += libresMedico;
            ocupados += ocupadosMedico;
            bloqueados += bloqueadosMedico;
        }
        return new OcupacionAgendas(
                libres, ocupados, bloqueados,
                porcentaje(ocupados, libres + ocupados),
                List.copyOf(porMedico));
    }

    // ---------------------------------------------------------------- tiempos de espera

    private TiemposEspera calcularTiemposEspera(LocalDate desde, LocalDate hasta) {
        List<EntradaListaEspera> entradas = repositorioListaEspera.listarTodas();
        Map<PrioridadPrueba, List<Long>> esperasPorPrioridad = new TreeMap<>();
        List<Long> esperas = new ArrayList<>();
        int descartadas = 0;
        int pendientes = 0;
        for (EntradaListaEspera entrada : entradas) {
            if (entrada.getEstado() == EstadoEntradaListaEspera.PENDIENTE) {
                if (!entrada.getFechaEntrada().toLocalDate().isAfter(hasta)) {
                    pendientes++;
                }
                continue;
            }
            if (entrada.getEstado() != EstadoEntradaListaEspera.CITADA) {
                continue;
            }
            Optional<Cita> cita = repositorioCitas.buscarPorId(entrada.getCitaId());
            if (cita.isEmpty() || !dentroDelPeriodo(cita.get().getFechaHora().toLocalDate(), desde, hasta)) {
                continue;
            }
            long minutos = Duration.between(
                    entrada.getFechaEntrada(), cita.get().getFechaHora()).toMinutes();
            if (minutos < 0) {
                descartadas++;
                continue;
            }
            esperas.add(minutos);
            esperasPorPrioridad
                    .computeIfAbsent(entrada.getPrioridad(), p -> new ArrayList<>())
                    .add(minutos);
        }
        List<EsperaPorPrioridad> porPrioridad = new ArrayList<>();
        for (PrioridadPrueba prioridad : PrioridadPrueba.values()) {
            List<Long> lista = esperasPorPrioridad.getOrDefault(prioridad, List.of());
            porPrioridad.add(new EsperaPorPrioridad(prioridad, lista.size(), mediaEnDias(lista)));
        }
        return new TiemposEspera(
                esperas.size(),
                mediaEnDias(esperas),
                esperas.isEmpty() ? null : enDias(esperas.stream().mapToLong(Long::longValue).min().orElseThrow()),
                esperas.isEmpty() ? null : enDias(esperas.stream().mapToLong(Long::longValue).max().orElseThrow()),
                pendientes,
                descartadas,
                List.copyOf(porPrioridad));
    }

    // ---------------------------------------------------------------- cancelaciones

    private Cancelaciones calcularCancelaciones(LocalDate desde, LocalDate hasta) {
        Map<String, int[]> porTipo = new TreeMap<>();
        int total = 0;
        int canceladas = 0;
        for (Cita cita : repositorioCitas.listarTodas()) {
            if (!dentroDelPeriodo(cita.getFechaHora().toLocalDate(), desde, hasta)) {
                continue;
            }
            boolean cancelada = cita.getEstado() == EstadoCita.CANCELADA;
            int[] contadores = porTipo.computeIfAbsent(cita.getTipoPrueba(), t -> new int[2]);
            contadores[0]++;
            total++;
            if (cancelada) {
                contadores[1]++;
                canceladas++;
            }
        }
        List<CancelacionesPorTipo> lista = new ArrayList<>();
        for (Map.Entry<String, int[]> entrada : porTipo.entrySet()) {
            int[] c = entrada.getValue();
            lista.add(new CancelacionesPorTipo(entrada.getKey(), c[0], c[1], porcentaje(c[1], c[0])));
        }
        return new Cancelaciones(total, canceladas, porcentaje(canceladas, total), List.copyOf(lista));
    }

    // ---------------------------------------------------------------- utilidades

    private static boolean dentroDelPeriodo(LocalDate fecha, LocalDate desde, LocalDate hasta) {
        return !fecha.isBefore(desde) && !fecha.isAfter(hasta);
    }

    /** Porcentaje con dos decimales (HALF_UP), o {@code null} si el denominador es cero. */
    static BigDecimal porcentaje(long numerador, long denominador) {
        if (denominador == 0) {
            return null;
        }
        return BigDecimal.valueOf(numerador).multiply(CIEN)
                .divide(BigDecimal.valueOf(denominador), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal mediaEnDias(List<Long> minutos) {
        if (minutos.isEmpty()) {
            return null;
        }
        long suma = minutos.stream().mapToLong(Long::longValue).sum();
        return BigDecimal.valueOf(suma)
                .divide(MINUTOS_POR_DIA.multiply(BigDecimal.valueOf(minutos.size())), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal enDias(long minutos) {
        return BigDecimal.valueOf(minutos).divide(MINUTOS_POR_DIA, 2, RoundingMode.HALF_UP);
    }

    /** Informe completo del periodo. */
    public record InformeOperativo(
            LocalDate desde,
            LocalDate hasta,
            OcupacionAgendas ocupacion,
            TiemposEspera tiemposEspera,
            Cancelaciones cancelaciones) {
    }

    /** Ocupación global de las agendas de los médicos con horario activo. */
    public record OcupacionAgendas(
            long huecosLibres,
            long huecosOcupados,
            long huecosBloqueados,
            BigDecimal porcentajeOcupacion,
            List<OcupacionMedico> medicos) {
    }

    /** Ocupación de la agenda de un médico en el periodo. */
    public record OcupacionMedico(
            String medicoId,
            long huecosLibres,
            long huecosOcupados,
            long huecosBloqueados,
            BigDecimal porcentajeOcupacion) {
    }

    /** Tiempos de espera, en días con dos decimales, desde la entrada en lista hasta la cita. */
    public record TiemposEspera(
            int numeroEsperas,
            BigDecimal mediaDias,
            BigDecimal minimoDias,
            BigDecimal maximoDias,
            int pendientes,
            int descartadas,
            List<EsperaPorPrioridad> porPrioridad) {
    }

    /** Esperas de una prioridad. */
    public record EsperaPorPrioridad(PrioridadPrueba prioridad, int numeroEsperas, BigDecimal mediaDias) {
    }

    /** Cancelaciones de las citas del periodo. */
    public record Cancelaciones(
            int totalCitas,
            int canceladas,
            BigDecimal porcentajeCancelacion,
            List<CancelacionesPorTipo> porTipoPrueba) {
    }

    /** Cancelaciones de un tipo de prueba. */
    public record CancelacionesPorTipo(
            String tipoPrueba,
            int totalCitas,
            int canceladas,
            BigDecimal porcentajeCancelacion) {
    }
}
