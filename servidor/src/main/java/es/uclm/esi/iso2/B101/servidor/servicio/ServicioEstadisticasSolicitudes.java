package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.EstadoNecesidadCitaSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.NecesidadCitaSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.PruebaRealizada;
import es.uclm.esi.iso2.B101.servidor.dominio.PrescripcionSeguimiento;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudPruebaDiagnostica;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPrueba;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class ServicioEstadisticasSolicitudes {
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal NANOS_POR_MINUTO = BigDecimal.valueOf(60_000_000_000L);
    private static final BigDecimal NANOS_POR_SEGUNDO = BigDecimal.valueOf(1_000_000_000L);

    private final ServicioPrescripcionesDiagnosticas servicioSolicitudes;
    private final RepositorioHistorialPruebas repositorioHistorial;
    private final ServicioPrescripcionesSeguimiento servicioSeguimiento;
    private final RepositorioTiposPrueba repositorioTiposPrueba;

    public ServicioEstadisticasSolicitudes(
            ServicioPrescripcionesDiagnosticas servicioSolicitudes,
            RepositorioHistorialPruebas repositorioHistorial,
            ServicioPrescripcionesSeguimiento servicioSeguimiento,
            RepositorioTiposPrueba repositorioTiposPrueba) {
        this.servicioSolicitudes = Objects.requireNonNull(
                servicioSolicitudes, "servicioSolicitudes no puede ser nulo");
        this.repositorioHistorial = Objects.requireNonNull(
                repositorioHistorial, "repositorioHistorial no puede ser nulo");
        this.servicioSeguimiento = Objects.requireNonNull(
                servicioSeguimiento, "servicioSeguimiento no puede ser nulo");
        this.repositorioTiposPrueba = Objects.requireNonNull(
                repositorioTiposPrueba, "repositorioTiposPrueba no puede ser nulo");
    }

    public EstadisticasSolicitudes consultar(String medicoId) {
        exigirTexto(medicoId, "medicoId");
        List<SolicitudPruebaDiagnostica> solicitudes =
                servicioSolicitudes.consultarSolicitudes(medicoId);
        EstadisticasEspera espera = calcularEsperas(solicitudes);
        List<UsoRecursos> usoRecursos = calcularUsoRecursos(solicitudes);
        EstadisticasSeguimiento seguimiento = calcularAdherencia(medicoId);
        return new EstadisticasSolicitudes(
                espera.numeroEsperas(),
                espera.minimo(),
                espera.media(),
                espera.maximo(),
                usoRecursos,
                seguimiento.totalNecesidades(),
                seguimiento.necesidadesProgramadas(),
                seguimiento.porcentaje());
    }

    private EstadisticasEspera calcularEsperas(List<SolicitudPruebaDiagnostica> solicitudes) {
        List<Duration> esperas = new ArrayList<>();
        for (SolicitudPruebaDiagnostica solicitud : solicitudes) {
            if (solicitud.getEstado() != EstadoSolicitudPrueba.REALIZADA) {
                continue;
            }
            Optional<PruebaRealizada> realizacion = repositorioHistorial
                    .buscarPorPacienteId(solicitud.getPacienteId())
                    .stream()
                    .filter(prueba -> solicitud.getId().equals(prueba.getSolicitudId()))
                    .min(Comparator.comparing(PruebaRealizada::getFechaHoraRealizacion)
                            .thenComparing(PruebaRealizada::getId));
            if (realizacion.isEmpty()) {
                continue;
            }
            Duration duracion = Duration.between(
                    solicitud.getFecha(),
                    realizacion.orElseThrow().getFechaHoraRealizacion());
            if (duracion.isNegative()) {
                continue;
            }
            esperas.add(duracion);
        }

        if (esperas.isEmpty()) {
            return new EstadisticasEspera(0, null, null, null);
        }
        long minimo = esperas.stream().mapToLong(Duration::toMinutes).min().orElseThrow();
        long maximo = esperas.stream().mapToLong(Duration::toMinutes).max().orElseThrow();
        BigDecimal sumaNanos = esperas.stream()
                .map(ServicioEstadisticasSolicitudes::nanosegundos)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal divisor = NANOS_POR_MINUTO.multiply(BigDecimal.valueOf(esperas.size()));
        BigDecimal media = sumaNanos.divide(divisor, 2, RoundingMode.HALF_UP);
        return new EstadisticasEspera(esperas.size(), minimo, media, maximo);
    }

    private List<UsoRecursos> calcularUsoRecursos(List<SolicitudPruebaDiagnostica> solicitudes) {
        Map<String, List<SolicitudPruebaDiagnostica>> porTipo = solicitudes.stream()
                .collect(Collectors.groupingBy(
                        SolicitudPruebaDiagnostica::getTipoPrueba,
                        TreeMap::new,
                        Collectors.toList()));
        List<UsoRecursos> resultado = new ArrayList<>();
        porTipo.forEach((tipoTexto, solicitudesTipo) -> {
            Optional<TipoPrueba> tipo = repositorioTiposPrueba.buscarPorNombre(tipoTexto)
                    .filter(encontrado -> encontrado.getNombre().equals(tipoTexto))
                    .or(() -> repositorioTiposPrueba.buscarPorId(tipoTexto));
            if (tipo.isEmpty()) {
                resultado.add(new UsoRecursos(
                        tipoTexto, solicitudesTipo.size(), null, null, null));
                return;
            }
            TipoPrueba encontrado = tipo.orElseThrow();
            long minutosEstimados = Math.multiplyExact(
                    (long) solicitudesTipo.size(),
                    encontrado.getDuracionEstimadaMinutos());
            resultado.add(new UsoRecursos(
                    tipoTexto,
                    solicitudesTipo.size(),
                    minutosEstimados,
                    encontrado.getSalaRequerida(),
                    encontrado.getEquipoRequerido()));
        });
        return List.copyOf(resultado);
    }

    private EstadisticasSeguimiento calcularAdherencia(String medicoId) {
        List<PrescripcionSeguimiento> prescripciones =
                servicioSeguimiento.consultarPrescripciones(medicoId);
        List<NecesidadCitaSeguimiento> necesidades = prescripciones.stream()
                .flatMap(prescripcion -> servicioSeguimiento
                        .consultarNecesidadesCita(medicoId, prescripcion.getId())
                        .stream())
                .toList();
        long totalNecesidades = necesidades.size();
        long necesidadesProgramadas = necesidades.stream()
                .filter(necesidad ->
                        necesidad.getEstado() == EstadoNecesidadCitaSeguimiento.PROGRAMADA)
                .count();
        BigDecimal porcentaje = totalNecesidades == 0
                ? null
                : BigDecimal.valueOf(necesidadesProgramadas)
                        .multiply(CIEN)
                        .divide(BigDecimal.valueOf(totalNecesidades), 2, RoundingMode.HALF_UP);
        return new EstadisticasSeguimiento(
                totalNecesidades, necesidadesProgramadas, porcentaje);
    }

    private static void exigirTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " no puede ser nulo ni estar vacío");
        }
    }

    private static BigDecimal nanosegundos(Duration duracion) {
        return BigDecimal.valueOf(duracion.getSeconds())
                .multiply(NANOS_POR_SEGUNDO)
                .add(BigDecimal.valueOf(duracion.getNano()));
    }

    private record EstadisticasEspera(
            long numeroEsperas, Long minimo, BigDecimal media, Long maximo) {
    }

    private record EstadisticasSeguimiento(
            long totalNecesidades, long necesidadesProgramadas, BigDecimal porcentaje) {
    }

    public record EstadisticasSolicitudes(
            long numeroEsperas,
            Long minimo,
            BigDecimal media,
            Long maximo,
            List<UsoRecursos> usoRecursos,
            long totalNecesidades,
            long necesidadesProgramadas,
            BigDecimal porcentajeAdherencia) {
        public EstadisticasSolicitudes {
            usoRecursos = List.copyOf(usoRecursos);
        }
    }

    public record UsoRecursos(
            String tipoPrueba,
            long numeroSolicitudes,
            Long minutosEstimados,
            String salaRequerida,
            String equipoRequerido) {
    }
}
