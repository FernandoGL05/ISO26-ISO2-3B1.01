package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoCita;
import es.uclm.esi.iso2.B101.servidor.dominio.EstadoSolicitudCita;
import es.uclm.esi.iso2.B101.servidor.dominio.SolicitudCita;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoSolicitudCita;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSolicitudesCita;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSolicitudesCitaMemoria;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos CP-CU02-xx de {@code docs/pruebas/CU02-diseno-pruebas.md}.
 * Cada fila identifica una ejecucion independiente y reinicializa los datos.
 */
class CU02GestionCitasParametrizadaTest {
    private static final LocalDateTime FECHA_BASE =
            LocalDateTime.of(2026, 12, 1, 10, 30);
    private static final LocalDateTime NUEVA_FECHA =
            LocalDateTime.of(2026, 12, 15, 11, 0);

    private RepositorioCitasMemoria citas;
    private RepositorioSolicitudesCitaMemoria solicitudes;
    private ServicioCitas servicio;

    @BeforeEach
    void prepararDatos() {
        citas = new RepositorioCitasMemoria();
        solicitudes = new RepositorioSolicitudesCitaMemoria();
        servicio = new ServicioCitas(citas, solicitudes);
    }

    @ParameterizedTest(name = "{0}: {1}/{2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU02-01, CONSULTAR, paciente-1, OK_PROPIAS",
        "CP-CU02-02, CONSULTAR, '', ERROR_ARGUMENTO",
        "CP-CU02-03, CONSULTAR, ' ', ERROR_ARGUMENTO",
        "CP-CU02-04, CONSULTAR, paciente-sin-citas, OK_VACIO",
        "CP-CU02-05, CONSULTAR, paciente-2, OK_SEPARACION",
        "CP-CU02-06, CONFIRMAR, PROGRAMADA, OK_CONFIRMADA",
        "CP-CU02-07, CONFIRMAR, CONFIRMADA, OK_CONFIRMADA",
        "CP-CU02-08, CONFIRMAR, CANCELADA, ERROR_ESTADO",
        "CP-CU02-09, CONFIRMAR, REALIZADA, ERROR_ESTADO",
        "CP-CU02-10, CAMBIO, PROPIA, OK_CAMBIO",
        "CP-CU02-11, CAMBIO, CANCELADA, ERROR_ESTADO",
        "CP-CU02-12, CAMBIO, AJENA, NO_ENCONTRADA",
        "CP-CU02-13, CAMBIO, REALIZADA, OK_ESTADO_ACTUAL",
        "CP-CU02-14, CANCELACION, PROPIA, OK_CANCELACION",
        "CP-CU02-15, CANCELACION, CANCELADA, ERROR_ESTADO",
        "CP-CU02-16, CANCELACION, AJENA, NO_ENCONTRADA",
        "CP-CU02-17, CANCELACION, REALIZADA, OK_ESTADO_ACTUAL",
        "CP-CU02-18, SOLICITUDES, SIN_SOLICITUDES, OK_VACIO",
        "CP-CU02-19, SOLICITUDES, VARIAS, OK_PRIVACIDAD",
        "CP-CU02-20, INEXISTENTE, CONFIRMAR, NO_ENCONTRADA",
        "CP-CU02-21, INEXISTENTE, CAMBIO, NO_ENCONTRADA",
        "CP-CU02-22, INEXISTENTE, CANCELACION, NO_ENCONTRADA",
        "CP-CU02-77, CAMBIO, CONFIRMADA, OK_ESTADO_ACTUAL",
        "CP-CU02-78, CANCELACION, CONFIRMADA, OK_CANCELACION"
    })
    void comprobarOperacionPrincipal(
            String caso,
            String operacion,
            String condicion,
            String esperado) {
        if ("CONSULTAR".equals(operacion)) {
            comprobarConsulta(caso, condicion, esperado);
            return;
        }
        if ("SOLICITUDES".equals(operacion)) {
            comprobarSolicitudes(condicion, esperado);
            return;
        }
        if ("INEXISTENTE".equals(operacion) || "AJENA".equals(condicion)) {
            comprobarInexistenteOAjena(operacion, condicion, esperado);
            return;
        }
        comprobarTransicion(operacion, condicion, esperado);
    }

    @ParameterizedTest(name = "{0}: cambio={1}, cancelacion={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU02-23, VALIDA, VALID_CANCELA, OK_DOS_SOLICITUDES",
        "CP-CU02-24, NULL, VALIDA, ERROR_ARGUMENTO",
        "CP-CU02-25, VALIDA, INVALID_CITA_ID, ERROR_ARGUMENTO",
        "CP-CU02-26, VALIDA, INVALID_PACIENTE_ID, ERROR_ARGUMENTO"
    })
    void comprobarCombinacionDeSolicitudes(
            String caso,
            String cambio,
            String cancelacion,
            String esperado) {
        Cita cita = nuevaCita("cita-1", "paciente-1", EstadoCita.PROGRAMADA);

        if (cambio == null) {
            assertEquals("ERROR_ARGUMENTO", esperado);
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.solicitarCambioFecha("paciente-1", "cita-1", null));
            assertTrue(solicitudes.buscarPorCitaId("cita-1").isEmpty());
            return;
        }
        if ("INVALID_CITA_ID".equals(cancelacion)) {
            assertEquals("ERROR_ARGUMENTO", esperado);
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.solicitarCancelacion("paciente-1", " "));
            assertTrue(solicitudes.buscarPorCitaId("cita-1").isEmpty());
            return;
        }
        if ("INVALID_PACIENTE_ID".equals(cancelacion)) {
            assertEquals("ERROR_ARGUMENTO", esperado);
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.solicitarCancelacion(null, "cita-1"));
            assertTrue(solicitudes.buscarPorCitaId("cita-1").isEmpty());
            return;
        }
        assertEquals("OK_DOS_SOLICITUDES", esperado);

        SolicitudCita cambioCreado =
                servicio.solicitarCambioFecha("paciente-1", "cita-1", NUEVA_FECHA);
        SolicitudCita cancelacionCreada =
                servicio.solicitarCancelacion("paciente-1", "cita-1");

        assertSolicitudRegistrada(
                cambioCreado, TipoSolicitudCita.CAMBIO_FECHA,
                NUEVA_FECHA, cita, EstadoCita.PROGRAMADA);
        assertSolicitudRegistrada(
                cancelacionCreada, TipoSolicitudCita.CANCELACION,
                null, cita, EstadoCita.PROGRAMADA);
        assertNotEquals(cambioCreado.getId(), cancelacionCreada.getId());
    }

    private void comprobarConsulta(String caso, String condicion, String esperado) {
        if ("ERROR_ARGUMENTO".equals(esperado)) {
            String valor = "".equals(condicion) || " ".equals(condicion) ? condicion : null;
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarCitas(valor));
            return;
        }
        if ("OK_VACIO".equals(esperado)) {
            assertTrue(servicio.consultarCitas(condicion).isEmpty());
            return;
        }
        Cita propia = nuevaCita("cita-1", "paciente-1", EstadoCita.PROGRAMADA);
        Cita segunda = nuevaCita("cita-varias", "paciente-1", EstadoCita.CONFIRMADA);
        Cita ajena = nuevaCita("cita-2", "paciente-2", EstadoCita.PROGRAMADA);
        String pacienteConsultado =
                "OK_SEPARACION".equals(esperado) ? "paciente-2" : "paciente-1";
        List<Cita> resultado = servicio.consultarCitas(pacienteConsultado);
        if ("OK_SEPARACION".equals(esperado)) {
            assertEquals(List.of(ajena), resultado);
            assertFalse(resultado.contains(propia));
            return;
        }
        assertEquals(2, resultado.size());
        assertTrue(resultado.contains(propia));
        assertTrue(resultado.contains(segunda));
        assertFalse(resultado.contains(ajena));
    }

    private void comprobarSolicitudes(String condicion, String esperado) {
        if ("OK_VACIO".equals(esperado)) {
            assertTrue(servicio.consultarSolicitudes("paciente-1").isEmpty());
            return;
        }
        SolicitudCita cambio = new SolicitudCita(
                "solicitud-1", "cita-1", "paciente-1",
                TipoSolicitudCita.CAMBIO_FECHA, NUEVA_FECHA);
        SolicitudCita cancelacion = new SolicitudCita(
                "solicitud-2", "cita-2", "paciente-1",
                TipoSolicitudCita.CANCELACION, null);
        SolicitudCita ajena = new SolicitudCita(
                "solicitud-3", "cita-3", "paciente-2",
                TipoSolicitudCita.CAMBIO_FECHA, NUEVA_FECHA);
        solicitudes.guardar(cambio);
        solicitudes.guardar(cancelacion);
        solicitudes.guardar(ajena);

        List<SolicitudCita> propias = servicio.consultarSolicitudes("paciente-1");
        assertEquals(2, propias.size());
        assertTrue(propias.contains(cambio));
        assertTrue(propias.contains(cancelacion));
        assertFalse(propias.contains(ajena));
        assertNotNull(cambio.getNuevaFechaHora());
        assertNull(cancelacion.getNuevaFechaHora());

        RepositorioSolicitudesCita repositorioConResultadoMixto =
                new RepositorioSolicitudesCita() {
                    @Override
                    public void guardar(SolicitudCita solicitud) {
                    }

                    @Override
                    public Optional<SolicitudCita> buscarPorId(String id) {
                        return Optional.empty();
                    }

                    @Override
                    public List<SolicitudCita> buscarPorPacienteId(String pacienteId) {
                        return List.of(cambio, cancelacion, ajena);
                    }

                    @Override
                    public List<SolicitudCita> buscarPorCitaId(String citaId) {
                        return List.of(cambio, cancelacion, ajena);
                    }
                };
        List<SolicitudCita> filtradasDefensivamente =
                new ServicioCitas(citas, repositorioConResultadoMixto)
                        .consultarSolicitudes("paciente-1");
        assertEquals(2, filtradasDefensivamente.size());
        assertTrue(filtradasDefensivamente.contains(cambio));
        assertTrue(filtradasDefensivamente.contains(cancelacion));
        assertFalse(filtradasDefensivamente.contains(ajena));
    }

    private void comprobarInexistenteOAjena(
            String operacion,
            String condicion,
            String esperado) {
        String operacionReal = "INEXISTENTE".equals(operacion) ? condicion : operacion;
        if ("INEXISTENTE".equals(operacion)) {
            assertThrows(NoSuchElementException.class, () -> {
                switch (operacionReal) {
                    case "CONFIRMAR" -> servicio.confirmarCita("paciente-1", "cita-no-existe");
                    case "CAMBIO" -> servicio.solicitarCambioFecha(
                            "paciente-1", "cita-no-existe", NUEVA_FECHA);
                    case "CANCELACION" -> servicio.solicitarCancelacion(
                            "paciente-1", "cita-no-existe");
                    default -> throw new AssertionError("Operacion no contemplada");
                }
            });
            assertEquals("NO_ENCONTRADA", esperado);
            assertTrue(solicitudes.buscarPorCitaId("cita-no-existe").isEmpty());
            return;
        }
        citas.guardar(nuevaCita("cita-ajena", "paciente-2", EstadoCita.PROGRAMADA));
        assertThrows(NoSuchElementException.class, () -> {
            switch (operacionReal) {
                case "CONFIRMAR" -> servicio.confirmarCita("paciente-1", "cita-ajena");
                case "CAMBIO" -> servicio.solicitarCambioFecha(
                        "paciente-1", "cita-ajena", NUEVA_FECHA);
                case "CANCELACION" -> servicio.solicitarCancelacion(
                        "paciente-1", "cita-ajena");
                default -> throw new AssertionError("Operacion no contemplada");
            }
        });
        assertEquals("NO_ENCONTRADA", esperado);
        assertTrue(solicitudes.buscarPorCitaId("cita-ajena").isEmpty());
    }

    private void comprobarTransicion(
            String operacion,
            String condicion,
            String esperado) {
        if ("AJENA".equals(condicion)) {
            citas.guardar(nuevaCita("cita-1", "paciente-2", EstadoCita.PROGRAMADA));
            assertThrows(NoSuchElementException.class, () -> {
                switch (operacion) {
                    case "CAMBIO" -> servicio.solicitarCambioFecha(
                            "paciente-1", "cita-1", NUEVA_FECHA);
                    case "CANCELACION" -> servicio.solicitarCancelacion("paciente-1", "cita-1");
                    default -> throw new AssertionError("Operacion no contemplada");
                }
            });
            assertEquals("NO_ENCONTRADA", esperado);
            assertTrue(solicitudes.buscarPorCitaId("cita-1").isEmpty());
            return;
        }
        EstadoCita estado =
                "PROPIA".equals(condicion)
                        ? EstadoCita.PROGRAMADA
                        : EstadoCita.valueOf(condicion);
        Cita cita = nuevaCita("cita-1", "paciente-1", estado);

        if ("ERROR_ESTADO".equals(esperado)) {
            assertEquals("ERROR_ESTADO", esperado);
            assertThrows(IllegalStateException.class, () -> {
                switch (operacion) {
                    case "CONFIRMAR" -> servicio.confirmarCita("paciente-1", "cita-1");
                    case "CAMBIO" -> servicio.solicitarCambioFecha(
                            "paciente-1", "cita-1", NUEVA_FECHA);
                    case "CANCELACION" -> servicio.solicitarCancelacion("paciente-1", "cita-1");
                    default -> throw new AssertionError("Operacion no contemplada");
                }
            });
            assertTrue(solicitudes.buscarPorCitaId("cita-1").isEmpty());
            assertEquals(estado, cita.getEstado());
            return;
        }

        if ("CONFIRMAR".equals(operacion)) {
            assertEquals("OK_CONFIRMADA", esperado);
            servicio.confirmarCita("paciente-1", "cita-1");
            assertEquals(EstadoCita.CONFIRMADA, cita.getEstado());
            assertEquals(EstadoCita.CONFIRMADA,
                    citas.buscarPorId("cita-1").orElseThrow().getEstado());
            return;
        }
        if ("CAMBIO".equals(operacion)) {
            if ("PROPIA".equals(condicion)) {
                assertEquals("OK_CAMBIO", esperado);
                SolicitudCita solicitud =
                        servicio.solicitarCambioFecha("paciente-1", "cita-1", NUEVA_FECHA);
                assertSolicitudRegistrada(
                        solicitud, TipoSolicitudCita.CAMBIO_FECHA,
                        NUEVA_FECHA, cita, EstadoCita.PROGRAMADA);
            } else if ("REALIZADA".equals(condicion)) {
                assertEquals("OK_ESTADO_ACTUAL", esperado);
                SolicitudCita solicitud =
                        servicio.solicitarCambioFecha("paciente-1", "cita-1", NUEVA_FECHA);
                assertSolicitudRegistrada(
                        solicitud, TipoSolicitudCita.CAMBIO_FECHA,
                        NUEVA_FECHA, cita, EstadoCita.REALIZADA);
            } else if ("CONFIRMADA".equals(condicion)) {
                assertEquals("OK_ESTADO_ACTUAL", esperado);
                SolicitudCita solicitud =
                        servicio.solicitarCambioFecha("paciente-1", "cita-1", NUEVA_FECHA);
                assertSolicitudRegistrada(
                        solicitud, TipoSolicitudCita.CAMBIO_FECHA,
                        NUEVA_FECHA, cita, EstadoCita.CONFIRMADA);
            }
            return;
        }
        if ("CANCELACION".equals(operacion)) {
            assertEquals(
                    "REALIZADA".equals(condicion)
                            ? "OK_ESTADO_ACTUAL" : "OK_CANCELACION",
                    esperado);
            SolicitudCita solicitud =
                    servicio.solicitarCancelacion("paciente-1", "cita-1");
            assertSolicitudRegistrada(
                    solicitud, TipoSolicitudCita.CANCELACION,
                    null, cita, estado);
        }
    }

    private void assertSolicitudRegistrada(
            SolicitudCita solicitud,
            TipoSolicitudCita tipo,
            LocalDateTime fechaSolicitada,
            Cita cita,
            EstadoCita estadoOriginal) {
        assertNotNull(solicitud.getId());
        assertFalse(solicitud.getId().isBlank());
        assertSame(solicitud, solicitudes.buscarPorId(solicitud.getId()).orElseThrow());
        assertTrue(solicitudes.buscarPorCitaId(cita.getId()).contains(solicitud));
        assertEquals(cita.getId(), solicitud.getCitaId());
        assertEquals("paciente-1", solicitud.getPacienteId());
        assertEquals(tipo, solicitud.getTipo());
        assertEquals(fechaSolicitada, solicitud.getNuevaFechaHora());
        assertEquals(EstadoSolicitudCita.PENDIENTE, solicitud.getEstado());
        assertEquals(FECHA_BASE, cita.getFechaHora());
        assertEquals(estadoOriginal, cita.getEstado());
    }

    private Cita nuevaCita(String id, String pacienteId, EstadoCita estado) {
        Cita cita = new Cita(id, pacienteId, "radiografia", FECHA_BASE);
        switch (estado) {
            case CONFIRMADA -> cita.confirmar();
            case CANCELADA -> cita.cancelar();
            case REALIZADA -> cita.marcarRealizada();
            case PROGRAMADA -> { }
        }
        citas.guardar(cita);
        return cita;
    }
}
