package es.uclm.esi.iso2.B101.servidor.api;

import java.io.IOException;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import es.uclm.esi.iso2.B101.servidor.integracion.ProveedorSSO;
import es.uclm.esi.iso2.B101.servidor.integracion.ProveedorSSOSimulado;
import es.uclm.esi.iso2.B101.servidor.persistencia.AsociacionIdentidadesClinicas;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioEncuestasSatisfaccionMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIncidenciasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioInformesPruebaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioNecesidadesCitaSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioNotificacionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesSeguimientoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegracionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioProtocolosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioReportesUsoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRespuestasEncuestasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSeguimientosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSesionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSolicitudesCitaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPruebaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPacientesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPoliticasCitacionMemoria;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.GeneradorTokens;
import es.uclm.esi.iso2.B101.servidor.seguridad.GestorContrasenas;
import es.uclm.esi.iso2.B101.servidor.servicio.PoliticaPrescripcionDiagnosticaPorVinculo;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAsignacionListaEspera;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutenticacion;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioCitas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEncuestasSatisfaccion;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasGlobales;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioEstadisticasSolicitudes;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHistorialPruebas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioIncidencias;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesPrueba;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioListaEspera;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioNotificaciones;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesDiagnosticas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesSeguimiento;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioRealizacionPruebas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioSeguimientos;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRolesMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutorizacionPermisos;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionRoles;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionPacientes;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHorarios;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPoliticasCitacion;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioIntegraciones;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioInformesOperativos;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioProtocolos;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioTiposPrueba;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionCitas;

/**
 * Punto de entrada del servidor de Radiodiagnostico del SESCAM.
 */
public class AplicacionServidor {
    public static final int PUERTO_POR_DEFECTO = 8080;

    public static void main(String[] args) throws IOException {
        int puerto = PUERTO_POR_DEFECTO;
        boolean puertoConfigurado = false;
        boolean modoDemostracion = false;

        for (String argumento : args) {
            if ("--demo".equals(argumento)) {
                modoDemostracion = true;
            } else if (!puertoConfigurado) {
                puerto = Integer.parseInt(argumento);
                puertoConfigurado = true;
            } else {
                throw new IllegalArgumentException(
                        "Uso: AplicacionServidor [puerto] [--demo]");
            }
        }

        ServidorHTTP servidor = crearServidor(puerto, modoDemostracion);
        servidor.iniciar();

        System.out.println(
                "Servidor de Radiodiagnóstico escuchando en http://127.0.0.1:"
                + servidor.getPuerto());

        if (modoDemostracion) {
            System.out.println(
                    "Modo de demostración activo: datos ficticios; "
                    + "no apto para uso clínico.");
        }
    }

    public static ServidorHTTP crearServidor(int puerto) throws IOException {
        return crearServidor(
                puerto, Clock.systemUTC(),
                new RepositorioCitasMemoria(), false);
    }

    public static ServidorHTTP crearServidor(
            int puerto,
            boolean modoDemostracion) throws IOException {
        return crearServidor(
                puerto, Clock.systemUTC(),
                new RepositorioCitasMemoria(), modoDemostracion);
    }

    public static ServidorHTTP crearServidor(
            int puerto,
            Clock relojAutenticacion,
            RepositorioCitasMemoria repositorioCitas) throws IOException {
        return crearServidor(
                puerto, relojAutenticacion, repositorioCitas, false);
    }

    private static ServidorHTTP crearServidor(
            int puerto,
            Clock relojAutenticacion,
            RepositorioCitasMemoria repositorioCitas,
            boolean modoDemostracion) throws IOException {
        Objects.requireNonNull(
                relojAutenticacion, "relojAutenticacion no puede ser nulo");
        Objects.requireNonNull(
                repositorioCitas, "repositorioCitas no puede ser nulo");

        GestorContrasenas gestorContrasenas = new GestorContrasenas();

        RepositorioUsuariosMemoria repositorioUsuarios =
                RepositorioUsuariosMemoria.conUsuariosPorDefecto(
                        gestorContrasenas);
        RepositorioRolesMemoria repositorioRoles =
                RepositorioRolesMemoria.conRolesPorDefecto();
        ServicioAutorizacionPermisos servicioAutorizacionPermisos =
                new ServicioAutorizacionPermisos(
                        repositorioUsuarios, repositorioRoles);

        ProveedorSSO proveedorSSO = modoDemostracion
                ? new ProveedorSSOSimulado()
                : token -> Optional.empty();

        RepositorioSesionesMemoria repositorioSesiones = new RepositorioSesionesMemoria();

        RepositorioAuditoriaAccesoMemoria repositorioAuditoria = new RepositorioAuditoriaAccesoMemoria();

        ServicioAuditoria servicioAuditoria = new ServicioAuditoria(repositorioAuditoria);

        ServicioGestionRoles servicioGestionRoles = new ServicioGestionRoles(repositorioRoles,
                                                        repositorioUsuarios, repositorioSesiones);

        ServicioAutenticacion servicioAutenticacion =
                new ServicioAutenticacion(
                        repositorioUsuarios,
                        repositorioSesiones,
                        repositorioAuditoria,
                        gestorContrasenas,
                        new GeneradorTokens(),
                        proveedorSSO,
                        relojAutenticacion,
                        ServicioAutenticacion.MAX_INTENTOS_FALLIDOS_POR_DEFECTO,
                        ServicioAutenticacion.DURACION_BLOQUEO_POR_DEFECTO,
                        ServicioAutenticacion.DURACION_SESION_POR_DEFECTO);

        AsociacionIdentidadesClinicas asociaciones =
                new AsociacionIdentidadesClinicas(
                        Map.of("USR-001", "paciente-1"),
                        Map.of("USR-002", "medico-1"));

        AutenticadorSesion autenticadorSesion =
                new AutenticadorSesion(servicioAutenticacion);

        ServicioCitas servicioCitas = new ServicioCitas(
                repositorioCitas, new RepositorioSolicitudesCitaMemoria());

        RepositorioPrescripcionesDiagnosticasMemoria repositorioPrescripciones =
                new RepositorioPrescripcionesDiagnosticasMemoria();
        ServicioPrescripcionesDiagnosticas servicioPrescripciones =
                new ServicioPrescripcionesDiagnosticas(
                        repositorioPrescripciones,
                        Clock.systemDefaultZone(),
                        new PoliticaPrescripcionDiagnosticaPorVinculo(
                                Map.of("medico-1", Set.of("paciente-1"))));

        RepositorioNotificacionesMemoria repositorioNotificaciones =
                new RepositorioNotificacionesMemoria();

        ServicioNotificaciones servicioNotificaciones =
                new ServicioNotificaciones(repositorioNotificaciones);

        RepositorioHistorialPruebasMemoria repositorioHistorialPruebas =
                new RepositorioHistorialPruebasMemoria();

        ServicioHistorialPruebas servicioHistorialPruebas =
                new ServicioHistorialPruebas(repositorioHistorialPruebas, servicioAuditoria);

        RepositorioIncidenciasMemoria repositorioIncidencias =
                new RepositorioIncidenciasMemoria();

        ServicioIncidencias servicioIncidencias =
                new ServicioIncidencias(repositorioIncidencias);

        RepositorioEncuestasSatisfaccionMemoria repositorioEncuestas =
                new RepositorioEncuestasSatisfaccionMemoria();

        ServicioEncuestasSatisfaccion servicioEncuestas =
                new ServicioEncuestasSatisfaccion(
                        repositorioEncuestas,
                        new RepositorioRespuestasEncuestasMemoria());

        RepositorioSeguimientosMemoria repositorioSeguimientos =
                new RepositorioSeguimientosMemoria();

        ServicioSeguimientos servicioSeguimientos =
                new ServicioSeguimientos(repositorioSeguimientos);

        if (modoDemostracion) {
            DatosDemostracion.cargar(
                    Clock.systemDefaultZone(),
                    repositorioCitas,
                    repositorioNotificaciones,
                    repositorioHistorialPruebas,
                    repositorioIncidencias,
                    repositorioEncuestas,
                    repositorioSeguimientos);
        }

        Map<String, Set<String>> pacientesPorMedico =
                Map.of("medico-1", Set.of("paciente-1"));

        ServicioPrescripcionesSeguimiento servicioPrescripcionesSeguimiento =
                new ServicioPrescripcionesSeguimiento(
                        new RepositorioPrescripcionesSeguimientoMemoria(),
                        new RepositorioNecesidadesCitaSeguimientoMemoria(),
                        Clock.systemDefaultZone(),
                        (medicoId, pacienteId) ->
                                pacientesPorMedico.getOrDefault(
                                        medicoId, Set.of()).contains(pacienteId));

        RepositorioHorariosMemoria repositorioHorarios =
                new RepositorioHorariosMemoria();
        RepositorioBloqueosAgendaMemoria repositorioBloqueosAgenda =
                new RepositorioBloqueosAgendaMemoria();
        ServicioHorarios servicioHorarios =
                new ServicioHorarios(repositorioHorarios);

        ServicioAgendas servicioAgendas =
                new ServicioAgendas(repositorioCitas, repositorioHorarios);

        ServicioInformesPrueba servicioInformesPrueba =
                new ServicioInformesPrueba(
                        repositorioCitas,
                        repositorioHistorialPruebas,
                        new RepositorioInformesPruebaMemoria());

        ServicioRealizacionPruebas servicioRealizacionPruebas =
                new ServicioRealizacionPruebas(
                        repositorioCitas,
                        repositorioHistorialPruebas,
                        repositorioIncidencias);

        AutorizadorPrescripcionesPorSesion autorizadorPrescripciones =
                new AutorizadorPrescripcionesPorSesion(
                        autenticadorSesion, asociaciones);

        ServidorHTTP servidor = new ServidorHTTP(
                puerto,
                servicioAutenticacion,
                servicioCitas,
                new AutorizadorCitasPorSesion(
                        autenticadorSesion,
                        asociaciones,
                        servicioAutorizacionPermisos),
                servicioPrescripciones,
                autorizadorPrescripciones,
                servicioNotificaciones,
                new AutorizadorNotificacionesPorSesion(
                        autenticadorSesion, asociaciones),
                servicioHistorialPruebas,
                new AutorizadorHistorialPruebasPorSesion(
                        autenticadorSesion, asociaciones),
                servicioIncidencias,
                new AutorizadorIncidenciasPorSesion(
                        autenticadorSesion, asociaciones),
                servicioEncuestas,
                new AutorizadorEncuestasPorSesion(
                        autenticadorSesion, asociaciones),
                servicioSeguimientos,
                new AutorizadorSeguimientosPorSesion(
                        autenticadorSesion, asociaciones),
                servicioPrescripcionesSeguimiento,
                new AutorizadorPrescripcionesSeguimientoPorSesion(
                        autenticadorSesion, asociaciones),
                servicioAgendas,
                servicioInformesPrueba,
                new AutorizadorInformesPruebaPorSesion(
                        autenticadorSesion, asociaciones),
                servicioRealizacionPruebas,
                servicioAuditoria);

        RepositorioPoliticasCitacionMemoria repositorioPoliticasCitacion =
                new RepositorioPoliticasCitacionMemoria();
        ServicioPoliticasCitacion servicioPoliticasCitacion =
                new ServicioPoliticasCitacion(repositorioPoliticasCitacion);
        servidor.registrarPoliticasCitacion(
                servicioPoliticasCitacion,
                AutorizadorPoliticasCitacion.porSesion(autenticadorSesion),
                servicioAuditoria);

                servidor.registrarGestionRoles(
                        servicioGestionRoles,
                        autenticadorSesion,
                        servicioAutorizacionPermisos,
                        servicioAuditoria);

                RepositorioPacientesMemoria repositorioPacientes =
                        new RepositorioPacientesMemoria();
                ServicioGestionPacientes servicioGestionPacientes =
                        new ServicioGestionPacientes(
                                repositorioPacientes,
                                relojAutenticacion);
                servidor.registrarGestionPacientes(
                        servicioGestionPacientes,
                        autenticadorSesion,
                        servicioAuditoria);

                servidor.registrarAuditoria(
                        servicioAuditoria,
                        autenticadorSesion,
                        servicioAutorizacionPermisos);

        RepositorioListaEsperaMemoria repositorioListaEspera =
                new RepositorioListaEsperaMemoria(
                        repositorioPoliticasCitacion);

        Clock relojListaEspera =
                relojAutenticacion.withZone(ZoneId.systemDefault());

        ServicioListaEspera servicioListaEspera =
                new ServicioListaEspera(
                        repositorioListaEspera, relojListaEspera);

        ServicioAsignacionListaEspera servicioAsignacion =
                new ServicioAsignacionListaEspera(
                        repositorioListaEspera,
                        repositorioCitas,
                        relojListaEspera);

        ServicioGestionCitas servicioGestionCitas =
                new ServicioGestionCitas(
                        repositorioCitas,
                        repositorioHorarios,
                        repositorioBloqueosAgenda,
                        relojAutenticacion.withZone(ZoneId.systemDefault()));
        servidor.registrarGestionCitas(
                servicioGestionCitas,
                AutorizadorGestionCitas.porSesion(autenticadorSesion),
                servicioAuditoria);

        servidor.registrarListaEspera(
                servicioListaEspera,
                servicioAsignacion,
                AutorizadorListaEspera.porSesion(autenticadorSesion),
                servicioAuditoria);

        servidor.registrarHorarios(
                servicioHorarios,
                AutorizadorHorarios.porSesion(autenticadorSesion),
                servicioAuditoria);

        ServicioAgendasDiarias servicioAgendasDiarias =
                new ServicioAgendasDiarias(
                        repositorioHorarios,
                        repositorioCitas,
                        repositorioBloqueosAgenda,
                        Clock.systemDefaultZone());
        servidor.registrarAgendasDiarias(
                servicioAgendasDiarias,
                AutorizadorAgendasDiarias.porSesion(autenticadorSesion),
                servicioAuditoria);
        servidor.registrarInformesOperativos(
                new ServicioInformesOperativos(
                        repositorioHorarios,
                        repositorioCitas,
                        repositorioListaEspera,
                        servicioAgendasDiarias),
                AutorizadorInformesOperativos.porSesion(autenticadorSesion),
                servicioAuditoria);

        RepositorioTiposPruebaMemoria repositorioTiposPrueba =
                new RepositorioTiposPruebaMemoria();
        ServicioTiposPrueba servicioTiposPrueba =
                new ServicioTiposPrueba(repositorioTiposPrueba);
        servidor.registrarTiposPrueba(
                servicioTiposPrueba,
                AutorizadorTiposPrueba.porSesion(autenticadorSesion),
                servicioAuditoria);
        servidor.registrarEstadisticasSolicitudes(
                new ServicioEstadisticasSolicitudes(
                        servicioPrescripciones,
                        repositorioHistorialPruebas,
                        servicioPrescripcionesSeguimiento,
                        repositorioTiposPrueba),
                autorizadorPrescripciones,
                servicioAuditoria);

        RepositorioProtocolosMemoria repositorioProtocolos =
                new RepositorioProtocolosMemoria();
        ServicioProtocolos servicioProtocolos =
                new ServicioProtocolos(
                        repositorioProtocolos,
                        id -> repositorioTiposPrueba.buscarPorId(id).isPresent());
        servidor.registrarProtocolos(
                servicioProtocolos,
                AutorizadorProtocolos.porSesion(autenticadorSesion),
                servicioAuditoria);

        RepositorioIntegracionesMemoria repositorioIntegraciones =
                new RepositorioIntegracionesMemoria();
        servidor.registrarIntegraciones(
                new ServicioIntegraciones(
                        repositorioIntegraciones,
                        Clock.systemDefaultZone()),
                AutorizadorIntegraciones.porSesion(autenticadorSesion),
                servicioAuditoria);

        ServicioEstadisticasGlobales servicioEstadisticasGlobales =
                new ServicioEstadisticasGlobales(
                        repositorioUsuarios,
                        repositorioPacientes,
                        repositorioCitas,
                        repositorioTiposPrueba,
                        repositorioProtocolos,
                        repositorioHorarios,
                        repositorioListaEspera,
                        repositorioIntegraciones,
                        repositorioAuditoria,
                        new RepositorioReportesUsoMemoria(),
                        relojAutenticacion.withZone(ZoneId.systemDefault()));
        servidor.registrarEstadisticasGlobales(
                servicioEstadisticasGlobales,
                AutorizadorEstadisticasGlobales.porSesion(autenticadorSesion),
                servicioAuditoria);

        return servidor;
    }
}