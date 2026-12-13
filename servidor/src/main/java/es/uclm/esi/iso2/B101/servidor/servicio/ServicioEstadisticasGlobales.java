package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadisticasGlobales;
import es.uclm.esi.iso2.B101.servidor.dominio.HorarioOperativo;
import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import es.uclm.esi.iso2.B101.servidor.dominio.Protocolo;
import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.dominio.ReporteUso;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoResultadoFiltro;
import es.uclm.esi.iso2.B101.servidor.dominio.Usuario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorarios;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegraciones;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEspera;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPacientes;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioProtocolos;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioReportesUso;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuarios;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Servicio de generación de estadísticas globales y reportes de uso del sistema (CU27 / RF27).
 */
public final class ServicioEstadisticasGlobales {
    private static final String CLAVE_DESCONOCIDA = "SIN_CLASIFICAR";

    private final RepositorioUsuarios repositorioUsuarios;
    private final RepositorioPacientes repositorioPacientes;
    private final RepositorioCitas repositorioCitas;
    private final RepositorioTiposPrueba repositorioTiposPrueba;
    private final RepositorioProtocolos repositorioProtocolos;
    private final RepositorioHorarios repositorioHorarios;
    private final RepositorioListaEspera repositorioListaEspera;
    private final RepositorioIntegraciones repositorioIntegraciones;
    private final RepositorioAuditoriaAcceso repositorioAuditoria;
    private final RepositorioReportesUso repositorioReportesUso;
    private final Clock reloj;

    public ServicioEstadisticasGlobales(
            RepositorioUsuarios repositorioUsuarios,
            RepositorioPacientes repositorioPacientes,
            RepositorioCitas repositorioCitas,
            RepositorioTiposPrueba repositorioTiposPrueba,
            RepositorioProtocolos repositorioProtocolos,
            RepositorioHorarios repositorioHorarios,
            RepositorioListaEspera repositorioListaEspera,
            RepositorioIntegraciones repositorioIntegraciones,
            RepositorioAuditoriaAcceso repositorioAuditoria,
            RepositorioReportesUso repositorioReportesUso,
            Clock reloj) {
        this.repositorioUsuarios = Objects.requireNonNull(
                repositorioUsuarios, "repositorioUsuarios no puede ser nulo");
        this.repositorioPacientes = Objects.requireNonNull(
                repositorioPacientes, "repositorioPacientes no puede ser nulo");
        this.repositorioCitas = Objects.requireNonNull(
                repositorioCitas, "repositorioCitas no puede ser nulo");
        this.repositorioTiposPrueba = Objects.requireNonNull(
                repositorioTiposPrueba, "repositorioTiposPrueba no puede ser nulo");
        this.repositorioProtocolos = Objects.requireNonNull(
                repositorioProtocolos, "repositorioProtocolos no puede ser nulo");
        this.repositorioHorarios = Objects.requireNonNull(
                repositorioHorarios, "repositorioHorarios no puede ser nulo");
        this.repositorioListaEspera = Objects.requireNonNull(
                repositorioListaEspera, "repositorioListaEspera no puede ser nulo");
        this.repositorioIntegraciones = Objects.requireNonNull(
                repositorioIntegraciones, "repositorioIntegraciones no puede ser nulo");
        this.repositorioAuditoria = Objects.requireNonNull(
                repositorioAuditoria, "repositorioAuditoria no puede ser nulo");
        this.repositorioReportesUso = Objects.requireNonNull(
                repositorioReportesUso, "repositorioReportesUso no puede ser nulo");
        this.reloj = Objects.requireNonNull(reloj, "reloj no puede ser nulo");
    }

    /**
     * Calcula en tiempo real una instantánea con las estadísticas globales del sistema.
     */
    public synchronized EstadisticasGlobales generarEstadisticasGlobales() {
        List<Usuario> usuarios = repositorioUsuarios.listar();
        Map<String, Integer> usuariosPorRol = new TreeMap<>();
        int usuariosActivos = 0;
        for (Usuario usuario : usuarios) {
            if (usuario.isActivo()) {
                usuariosActivos++;
            }
            usuariosPorRol.merge(usuario.getRol().name(), 1, Integer::sum);
        }

        List<Paciente> pacientes = repositorioPacientes.listar();
        int pacientesActivos = (int) pacientes.stream().filter(Paciente::activo).count();

        List<Cita> citas = repositorioCitas.listarTodas();
        Map<String, Integer> citasPorEstado = new TreeMap<>();
        for (Cita cita : citas) {
            citasPorEstado.merge(cita.getEstado().name(), 1, Integer::sum);
        }

        List<TipoPrueba> tiposPrueba = repositorioTiposPrueba.listarTodos();
        int tiposPruebaActivos = (int) tiposPrueba.stream().filter(TipoPrueba::isActivo).count();

        List<Protocolo> protocolos = repositorioProtocolos.listarTodos();
        int protocolosActivos = (int) protocolos.stream().filter(Protocolo::isActivo).count();

        List<HorarioOperativo> horarios = repositorioHorarios.listarTodos();
        int horariosActivos = (int) horarios.stream().filter(HorarioOperativo::isActivo).count();

        int entradasPendientes = repositorioListaEspera.buscarPendientes().size();

        List<IntegracionHospitalaria> integraciones = repositorioIntegraciones.buscarTodas();
        int integracionesActivas = (int) integraciones.stream().filter(IntegracionHospitalaria::isActiva).count();

        AgregacionAuditoria resumenAuditoria = agregarAuditoria(repositorioAuditoria.obtenerTodos());

        return new EstadisticasGlobales(
                reloj.instant(),
                usuarios.size(),
                usuariosActivos,
                usuariosPorRol,
                pacientes.size(),
                pacientesActivos,
                citas.size(),
                citasPorEstado,
                tiposPrueba.size(),
                tiposPruebaActivos,
                protocolos.size(),
                protocolosActivos,
                horarios.size(),
                horariosActivos,
                entradasPendientes,
                integraciones.size(),
                integracionesActivas,
                resumenAuditoria.total(),
                resumenAuditoria.exitosos(),
                resumenAuditoria.denegados(),
                resumenAuditoria.porOperacion(),
                resumenAuditoria.porTipoRecurso());
    }

    /**
     * Genera y persiste un reporte de uso filtrando los registros de auditoría del intervalo indicado.
     */
    public synchronized ReporteUso generarReporteUso(
            String titulo,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tipoRecursoFiltro,
            String operacionFiltro,
            TipoResultadoFiltro resultadoFiltro,
            String generadoPor) {
        if (resultadoFiltro == null) {
            throw new IllegalArgumentException("resultadoFiltro no puede ser nulo");
        }
        if (fechaDesde == null || fechaHasta == null) {
            throw new IllegalArgumentException("fechaDesde y fechaHasta son obligatorias");
        }
        String recursoNormalizado = ReporteUso.normalizarFiltroOpcional(
                tipoRecursoFiltro, "tipoRecursoFiltro");
        String operacionNormalizada = ReporteUso.normalizarFiltroOpcional(
                operacionFiltro, "operacionFiltro");

        ZoneId zona = reloj.getZone();
        List<RegistroAuditoriaAcceso> filtrados = repositorioAuditoria.obtenerTodos().stream()
                .filter(registro -> estaEnRango(registro, zona, fechaDesde, fechaHasta))
                .filter(registro -> coincideTexto(registro.tipoRecurso(), recursoNormalizado))
                .filter(registro -> coincideTexto(registro.operacion(), operacionNormalizada))
                .filter(registro -> coincideResultado(registro, resultadoFiltro))
                .toList();

        AgregacionAuditoria resumen = agregarAuditoria(filtrados);
        ReporteUso reporte = new ReporteUso(
                repositorioReportesUso.siguienteId(),
                titulo,
                fechaDesde,
                fechaHasta,
                recursoNormalizado,
                operacionNormalizada,
                resultadoFiltro,
                reloj.instant(),
                generadoPor,
                resumen.total(),
                resumen.exitosos(),
                resumen.denegados(),
                resumen.usuariosUnicos(),
                resumen.porOperacion(),
                resumen.porTipoRecurso());
        return repositorioReportesUso.guardar(reporte);
    }

    public synchronized List<ReporteUso> listarReportesUso() {
        return repositorioReportesUso.listarTodos();
    }

    public synchronized ReporteUso obtenerReporteUso(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id no puede ser nulo ni estar vacío");
        }
        String idLimpio = id.trim();
        return repositorioReportesUso.buscarPorId(idLimpio)
                .orElseThrow(() -> new ReporteUsoNoEncontradoException(idLimpio));
    }

    private static boolean estaEnRango(
            RegistroAuditoriaAcceso registro, ZoneId zona, LocalDate desde, LocalDate hasta) {
        LocalDate fecha = registro.fechaHora().atZone(zona).toLocalDate();
        return !fecha.isBefore(desde) && !fecha.isAfter(hasta);
    }

    private static boolean coincideTexto(String valorRegistro, String filtro) {
        if (filtro == null) {
            return true;
        }
        return valorRegistro != null && valorRegistro.trim().equalsIgnoreCase(filtro);
    }

    private static boolean coincideResultado(
            RegistroAuditoriaAcceso registro, TipoResultadoFiltro resultadoFiltro) {
        return switch (resultadoFiltro) {
            case TODOS -> true;
            case EXITO -> registro.exito();
            case DENEGADO -> !registro.exito();
        };
    }

    private AgregacionAuditoria agregarAuditoria(List<RegistroAuditoriaAcceso> registros) {
        int total = 0;
        int exitosos = 0;
        int denegados = 0;
        Set<String> usuarios = new HashSet<>();
        Map<String, Integer> porOperacion = new TreeMap<>();
        Map<String, Integer> porTipoRecurso = new TreeMap<>();

        for (RegistroAuditoriaAcceso registro : registros) {
            total++;
            if (registro.exito()) {
                exitosos++;
            } else {
                denegados++;
            }
            String identificadorUsuario = identificadorUsuario(registro);
            if (!identificadorUsuario.isEmpty()) {
                usuarios.add(identificadorUsuario);
            }
            porOperacion.merge(claveNormalizada(registro.operacion()), 1, Integer::sum);
            porTipoRecurso.merge(claveNormalizada(registro.tipoRecurso()), 1, Integer::sum);
        }
        return new AgregacionAuditoria(
                total, exitosos, denegados, usuarios.size(), porOperacion, porTipoRecurso);
    }

    private String identificadorUsuario(RegistroAuditoriaAcceso registro) {
        if (registro.usuarioId() != null && !registro.usuarioId().isBlank()) {
            return registro.usuarioId().trim();
        }
        if (registro.username() != null && !registro.username().isBlank()) {
            String usernameLimpio = registro.username().trim();
            return repositorioUsuarios.buscarPorUsername(usernameLimpio)
                    .map(Usuario::getId)
                    .orElse(usernameLimpio);
        }
        return "";
    }

    private static String claveNormalizada(String valor) {
        return valor == null || valor.isBlank() ? CLAVE_DESCONOCIDA : valor.trim();
    }

    private record AgregacionAuditoria(
            int total,
            int exitosos,
            int denegados,
            int usuariosUnicos,
            Map<String, Integer> porOperacion,
            Map<String, Integer> porTipoRecurso) {
    }
}
