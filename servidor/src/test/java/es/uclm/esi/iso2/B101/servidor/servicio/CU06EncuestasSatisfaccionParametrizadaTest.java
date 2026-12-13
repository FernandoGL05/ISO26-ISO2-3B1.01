package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.EncuestaSatisfaccion;
import es.uclm.esi.iso2.B101.servidor.dominio.RespuestaEncuestaSatisfaccion;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioEncuestasSatisfaccionMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRespuestasEncuestasMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CU06EncuestasSatisfaccionParametrizadaTest {
    private static final LocalDateTime FECHA =
            LocalDateTime.of(2026, 11, 22, 9, 15);

    private RepositorioEncuestasSatisfaccionMemoria encuestas;
    private RepositorioRespuestasEncuestasMemoria respuestas;
    private ServicioEncuestasSatisfaccion servicio;

    @BeforeEach
    void preparar() {
        encuestas = new RepositorioEncuestasSatisfaccionMemoria();
        respuestas = new RepositorioRespuestasEncuestasMemoria();
        encuestas.guardar(new EncuestaSatisfaccion("e1", "Atención", "Valore el servicio", true));
        encuestas.guardar(new EncuestaSatisfaccion("e2", "Cerrada", "No disponible", false));
        servicio = new ServicioEncuestasSatisfaccion(encuestas, respuestas,
                Clock.fixed(Instant.parse("2026-11-22T09:15:00Z"), ZoneOffset.UTC));
    }

    @ParameterizedTest(name = "{0}: puntuacion={1} -> {2}")
    @CsvSource({
        "CP-CU06-01, 0, INVALIDA",
        "CP-CU06-02, 1, VALIDA",
        "CP-CU06-03, 2, VALIDA",
        "CP-CU06-04, 3, VALIDA",
        "CP-CU06-05, 4, VALIDA",
        "CP-CU06-06, 5, VALIDA",
        "CP-CU06-07, 6, INVALIDA",
        "CP-CU06-08, -1, INVALIDA"
    })
    void puntuaciones(String caso, int puntuacion, String resultado) {
        if ("VALIDA".equals(resultado)) {
            RespuestaEncuestaSatisfaccion creada = servicio.responderEncuesta("p1", "e1", puntuacion, null);
            assertEquals(puntuacion, creada.getPuntuacion(), caso);
            assertEquals(creada, respuestas.buscarPorEncuestaYPaciente("e1", "p1").orElseThrow(), caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.responderEncuesta("p1", "e1", puntuacion, null), caso);
            assertTrue(respuestas.buscarPorPaciente("p1").isEmpty(), caso);
        }
    }

    @ParameterizedTest(name = "{0}: comentario longitud={1} -> {2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU06-09, NULL, VALIDO",
        "CP-CU06-10, 0, VALIDO",
        "CP-CU06-11, 1, VALIDO",
        "CP-CU06-12, 1999, VALIDO",
        "CP-CU06-13, 2000, VALIDO",
        "CP-CU06-14, 2001, INVALIDO"
    })
    void limitesComentario(String caso, String longitud, String resultado) {
        String comentario = longitud == null ? null : "x".repeat(Integer.parseInt(longitud));
        if ("VALIDO".equals(resultado)) {
            RespuestaEncuestaSatisfaccion creada =
                    servicio.responderEncuesta("p1", "e1", 3, comentario);
            assertEquals(comentario, creada.getComentario(), caso);
            assertEquals(creada,
                    respuestas.buscarPorEncuestaYPaciente("e1", "p1").orElseThrow(), caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.responderEncuesta("p1", "e1", 3, comentario), caso);
            assertTrue(respuestas.buscarPorPaciente("p1").isEmpty(), caso);
        }
    }

    @ParameterizedTest(name = "{0}: {1}={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU06-15, responseId, NULL",
        "CP-CU06-16, responseId, ''",
        "CP-CU06-17, responseId, '   '",
        "CP-CU06-18, surveyId, NULL",
        "CP-CU06-19, surveyId, ''",
        "CP-CU06-20, surveyId, '   '",
        "CP-CU06-21, patientId, NULL",
        "CP-CU06-22, patientId, ''",
        "CP-CU06-23, patientId, '   '"
    })
    void identificadoresObligatoriosRespuesta(String caso, String campo, String valor) {
        assertThrows(IllegalArgumentException.class, () -> new RespuestaEncuestaSatisfaccion(
                "responseId".equals(campo) ? valor : "r1",
                "surveyId".equals(campo) ? valor : "e1",
                "patientId".equals(campo) ? valor : "p1",
                3, null, FECHA), caso);
    }

    @ParameterizedTest(name = "{0}: {1}={2}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU06-24, id, NULL",
        "CP-CU06-25, id, ''",
        "CP-CU06-26, id, '   '",
        "CP-CU06-27, titulo, NULL",
        "CP-CU06-28, titulo, ''",
        "CP-CU06-29, titulo, '   '",
        "CP-CU06-30, descripcion, NULL",
        "CP-CU06-31, descripcion, ''",
        "CP-CU06-32, descripcion, '   '"
    })
    void identificadoresObligatoriosEncuesta(String caso, String campo, String valor) {
        assertThrows(IllegalArgumentException.class, () -> new EncuestaSatisfaccion(
                "id".equals(campo) ? valor : "e3",
                "titulo".equals(campo) ? valor : "Título",
                "descripcion".equals(campo) ? valor : "Descripción",
                true), caso);
    }

    @ParameterizedTest(name = "{0}: encuesta={1}, paciente={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU06-33, e1, p1, OK",
        "CP-CU06-34, missing, p1, NO_EXISTE",
        "CP-CU06-35, e2, p1, NO_DISPONIBLE",
        "CP-CU06-36, e1, NULL, IDENTIFICADOR_INVALIDO",
        "CP-CU06-37, '', p1, IDENTIFICADOR_INVALIDO",
        "CP-CU06-38, e1, '   ', IDENTIFICADOR_INVALIDO"
    })
    void respuestaDeServicio(String caso, String encuestaId, String pacienteId, String esperado) {
        if ("OK".equals(esperado)) {
            RespuestaEncuestaSatisfaccion creada =
                    servicio.responderEncuesta(pacienteId, encuestaId, 3, "ok");
            assertEquals("e1", creada.getEncuestaId(), caso);
            assertEquals("p1", creada.getPacienteId(), caso);
            assertEquals(3, creada.getPuntuacion(), caso);
            assertEquals("ok", creada.getComentario(), caso);
            assertEquals(FECHA, creada.getFechaRespuesta(), caso);
            assertEquals(creada, respuestas.buscarPorEncuestaYPaciente("e1", "p1").orElseThrow(), caso);
            assertEquals(List.of(creada), respuestas.buscarPorPaciente("p1"), caso);
        } else if ("NO_EXISTE".equals(esperado)) {
            assertThrows(NoSuchElementException.class,
                    () -> servicio.responderEncuesta(pacienteId, encuestaId, 3, null), caso);
        } else if ("NO_DISPONIBLE".equals(esperado)) {
            assertThrows(IllegalStateException.class,
                    () -> servicio.responderEncuesta(pacienteId, encuestaId, 3, null), caso);
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.responderEncuesta(pacienteId, encuestaId, 3, null), caso);
        }
        if (!"OK".equals(esperado)) {
            assertTrue(respuestas.buscarPorPaciente("p1").isEmpty(), caso);
        }
    }

    @Test
    void cpCu06_37EncuestasDisponiblesExcluyeNoDisponiblesYVacia() {
        assertEquals(List.of("e1"), servicio.consultarEncuestasDisponibles().stream()
                .map(EncuestaSatisfaccion::getId).toList(), "CP-CU06-39");
        assertTrue(new RepositorioEncuestasSatisfaccionMemoria()
                .buscarDisponibles().isEmpty(), "CP-CU06-39");
    }

    @Test
    void cpCu06_38ConservaAtributosYRechazaFechaNula() {
        EncuestaSatisfaccion encuesta = new EncuestaSatisfaccion("e3", "Título", "Detalle", false);
        assertEquals("e3", encuesta.getId(), "CP-CU06-40");
        assertEquals("Título", encuesta.getTitulo(), "CP-CU06-40");
        assertEquals("Detalle", encuesta.getDescripcion(), "CP-CU06-40");
        assertFalse(encuesta.estaDisponible(), "CP-CU06-40");

        RespuestaEncuestaSatisfaccion respuesta =
                new RespuestaEncuestaSatisfaccion("r1", "e1", "p1", 4, "texto", FECHA);
        assertEquals("r1", respuesta.getId(), "CP-CU06-40");
        assertEquals("e1", respuesta.getEncuestaId(), "CP-CU06-40");
        assertEquals("p1", respuesta.getPacienteId(), "CP-CU06-40");
        assertEquals(4, respuesta.getPuntuacion(), "CP-CU06-40");
        assertEquals("texto", respuesta.getComentario(), "CP-CU06-40");
        assertEquals(FECHA, respuesta.getFechaRespuesta(), "CP-CU06-40");
        assertThrows(IllegalArgumentException.class,
                () -> new RespuestaEncuestaSatisfaccion("r2", "e1", "p1", 4, null, null),
                "CP-CU06-40");
    }

    @Test
    void cpCu06_39NoSobrescribeDuplicadoEnServicioYPersistencia() {
        RespuestaEncuestaSatisfaccion primera = servicio.responderEncuesta("p1", "e1", 3, "primera");
        assertThrows(IllegalStateException.class,
                () -> servicio.responderEncuesta("p1", "e1", 2, "duplicada"), "CP-CU06-41");
        assertEquals(List.of(primera), respuestas.buscarPorPaciente("p1"), "CP-CU06-41");

        RespuestaEncuestaSatisfaccion segunda =
                new RespuestaEncuestaSatisfaccion("r2", "e1", "p1", 3, null, FECHA);
        assertFalse(respuestas.guardarSiNoExiste(segunda), "CP-CU06-41");
        assertEquals(List.of(primera), respuestas.buscarPorPaciente("p1"), "CP-CU06-41");
    }

    @Test
    void cpCu06_40AislaPacientesYPermiteEncuestasDistintas() {
        RespuestaEncuestaSatisfaccion p1e1 = servicio.responderEncuesta("p1", "e1", 4, null);
        RespuestaEncuestaSatisfaccion p2e1 = servicio.responderEncuesta("p2", "e1", 3, null);
        encuestas.guardar(new EncuestaSatisfaccion("e3", "Otra", "Descripción", true));
        RespuestaEncuestaSatisfaccion p1e3 = servicio.responderEncuesta("p1", "e3", 4, null);
        assertEquals(Set.of(p1e1, p1e3), Set.copyOf(servicio.consultarMisRespuestas("p1")),
                "CP-CU06-42");
        assertEquals(List.of(p2e1), servicio.consultarMisRespuestas("p2"), "CP-CU06-42");
    }

    @Test
    void cpCu06_41OrdenaPorFechaAscendente() {
        RespuestaEncuestaSatisfaccion posterior =
                new RespuestaEncuestaSatisfaccion("r-posterior", "e1", "p1", 2, null, FECHA);
        RespuestaEncuestaSatisfaccion anterior =
                new RespuestaEncuestaSatisfaccion("r-anterior", "e2", "p1", 3, null, FECHA.minusMinutes(1));
        respuestas.guardarSiNoExiste(posterior);
        respuestas.guardarSiNoExiste(anterior);
        assertEquals(List.of(anterior, posterior), respuestas.buscarPorPaciente("p1"), "CP-CU06-43");
    }

    @Test
    void cpCu06_42DesempataPorIdentificadorEnFechaIgual() {
        RespuestaEncuestaSatisfaccion b =
                new RespuestaEncuestaSatisfaccion("z", "e1", "p1", 2, null, FECHA);
        RespuestaEncuestaSatisfaccion a =
                new RespuestaEncuestaSatisfaccion("aa", "e2", "p1", 4, null, FECHA);
        respuestas.guardarSiNoExiste(b);
        respuestas.guardarSiNoExiste(a);
        assertEquals(List.of(a, b), respuestas.buscarPorPaciente("p1"), "CP-CU06-44");
    }

    @Test
    void cpCu06_43ConsultaVaciaYRechazoNoModificaEstado() {
        assertTrue(servicio.consultarMisRespuestas("p1").isEmpty(), "CP-CU06-45");
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responderEncuesta("p1", "e1", 0, null), "CP-CU06-45");
        assertTrue(servicio.consultarMisRespuestas("p1").isEmpty(), "CP-CU06-45");
    }

    @Test
    void cpCu06_44UnaPeticionConcurrenteTieneExitoYElRestoEsDuplicado() throws Exception {
        RepositorioRespuestasEncuestasMemoria concurrente = new RepositorioRespuestasEncuestasMemoria();
        ServicioEncuestasSatisfaccion servicioConcurrente =
                new ServicioEncuestasSatisfaccion(encuestas, concurrente,
                        Clock.fixed(Instant.parse("2026-11-22T09:15:00Z"), ZoneOffset.UTC));
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<String>> operaciones = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                operaciones.add(() -> {
                    try {
                        servicioConcurrente.responderEncuesta("p-race", "e1", 4, null);
                        return "GUARDADA";
                    } catch (IllegalStateException duplicada) {
                        if (!"El paciente ya ha respondido a esta encuesta".equals(duplicada.getMessage())) {
                            throw new AssertionError("Rechazo concurrente inesperado", duplicada);
                        }
                        return "DUPLICADA";
                    }
                });
            }
            List<Future<String>> resultados = executor.invokeAll(operaciones);
            List<String> estados = new ArrayList<>();
            for (Future<String> resultado : resultados) {
                estados.add(resultado.get());
            }
            assertEquals(1, estados.stream().filter("GUARDADA"::equals).count(), "CP-CU06-46");
            assertEquals(31, estados.stream().filter("DUPLICADA"::equals).count(), "CP-CU06-46");
            assertEquals(1, concurrente.buscarPorPaciente("p-race").size(), "CP-CU06-46");
        } finally {
            executor.shutdown();
        }
    }
}
