package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Notificacion;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoNotificacion;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioNotificacionesMemoria;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de CU03 basadas en {@code docs/pruebas/CU03-diseno-pruebas.md}.
 */
class CU03NotificacionesParametrizadaTest {
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    private RepositorioNotificacionesMemoria repositorio;
    private ServicioNotificaciones servicio;
    private Notificacion notifPropia;
    private Notificacion notifAjena;

    @BeforeEach
    void preparar() {
        repositorio = new RepositorioNotificacionesMemoria();
        servicio = new ServicioNotificaciones(repositorio, RELOJ, Duration.ofHours(24));
        notifPropia = servicio.registrarInformeDisponible("paciente-1", "INF-1");
        notifAjena = servicio.registrarInformeDisponible("paciente-2", "INF-2");
    }

    @ParameterizedTest(name = "{0}: registrarPreparacionPrueba({1}, {2}, {3}) -> {4}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU03-01, paciente-1, PRU-1, Ayuno 6 horas, OK",
        "CP-CU03-02, NULL, PRU-1, Ayuno, ERROR_ARGUMENTO",
        "CP-CU03-03, '', PRU-1, Ayuno, ERROR_ARGUMENTO",
        "CP-CU03-04, '   ', PRU-1, Ayuno, ERROR_ARGUMENTO",
        "CP-CU03-05, paciente-1, NULL, Ayuno, ERROR_ARGUMENTO",
        "CP-CU03-06, paciente-1, '', Ayuno, ERROR_ARGUMENTO",
        "CP-CU03-07, paciente-1, '   ', Ayuno, ERROR_ARGUMENTO",
        "CP-CU03-08, paciente-1, PRU-1, NULL, ERROR_ARGUMENTO",
        "CP-CU03-09, paciente-1, PRU-1, '', ERROR_ARGUMENTO",
        "CP-CU03-10, paciente-1, PRU-1, '   ', ERROR_ARGUMENTO"
    })
    void casosRegistrarPreparacion(
            String caso, String pacienteId, String pruebaId, String instrucciones, String esperado) {
        if ("ERROR_ARGUMENTO".equals(esperado)) {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.registrarPreparacionPrueba(pacienteId, pruebaId, instrucciones));
            return;
        }
        Notificacion creada = servicio.registrarPreparacionPrueba(pacienteId, pruebaId, instrucciones);
        assertEquals(TipoNotificacion.PREPARACION_PRUEBA, creada.getTipo());
        assertFalse(creada.estaLeida());
    }

    @ParameterizedTest(name = "{0}: consultarNotificaciones({1}) -> {2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU03-11, paciente-1, OK",
        "CP-CU03-12, NULL, ERROR_ARGUMENTO",
        "CP-CU03-13, '', ERROR_ARGUMENTO",
        "CP-CU03-14, '   ', ERROR_ARGUMENTO"
    })
    void casosConsultarNotificaciones(String caso, String pacienteId, String esperado) {
        if ("ERROR_ARGUMENTO".equals(esperado)) {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultarNotificaciones(pacienteId));
            return;
        }
        assertEquals(1, servicio.consultarNotificaciones(pacienteId).size());
    }

    @ParameterizedTest(name = "{0}: marcarComoLeida({1}, {2}) -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU03-15, paciente-1, PROPIA, OK",
        "CP-CU03-16, NULL, PROPIA, ERROR_ARGUMENTO",
        "CP-CU03-17, '', PROPIA, ERROR_ARGUMENTO",
        "CP-CU03-18, '   ', PROPIA, ERROR_ARGUMENTO",
        "CP-CU03-19, paciente-1, NULL, ERROR_ARGUMENTO",
        "CP-CU03-20, paciente-1, '', ERROR_ARGUMENTO",
        "CP-CU03-21, paciente-1, '   ', ERROR_ARGUMENTO",
        "CP-CU03-22, paciente-1, NO_EXISTE, NO_ENCONTRADO",
        "CP-CU03-23, paciente-1, AJENA, NO_ENCONTRADO"
    })
    void casosMarcarComoLeida(String caso, String pacienteId, String tipoId, String esperado) {
        String id = switch (tipoId == null ? "NULL_KEY" : tipoId) {
            case "PROPIA" -> notifPropia.getId();
            case "AJENA" -> notifAjena.getId();
            case "NO_EXISTE" -> "no-existe";
            case "NULL_KEY" -> null;
            default -> tipoId;
        };

        switch (esperado) {
            case "OK" -> {
                Notificacion leida = servicio.marcarComoLeida(pacienteId, id);
                assertTrue(leida.estaLeida());
            }
            case "ERROR_ARGUMENTO" -> assertThrows(
                    IllegalArgumentException.class, () -> servicio.marcarComoLeida(pacienteId, id));
            case "NO_ENCONTRADO" -> assertThrows(
                    NoSuchElementException.class, () -> servicio.marcarComoLeida(pacienteId, id));
            default -> throw new IllegalStateException("Esperado no soportado: " + esperado);
        }
    }
}
