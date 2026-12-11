package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.InformePrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.PruebaRealizada;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHistorialPruebasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioInformesPruebaMemoria;

/**
 * Casos de prueba CP-CU12-xx del diseño de pruebas de CU12
 * (docs/pruebas/CU12-diseno-pruebas.md), tablas 1 a 4 (servicio, entidad y repositorio).
 * Cada fila de @CsvSource es un caso de la tabla y su identificador aparece en el nombre.
 * Los casos HTTP, de cliente y de integración (tablas 5 a 8) siguen en sus clases propias.
 */
class CU12InformesPruebaParametrizadaTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 11, 22, 10, 0);
    private static final int CINCO_MIB = ServicioInformesPrueba.TAMANO_MAXIMO_IMAGEN_BYTES;

    private RepositorioCitasMemoria repositorioCitas;
    private RepositorioHistorialPruebasMemoria repositorioPruebas;
    private RepositorioInformesPruebaMemoria repositorioInformes;
    private ServicioInformesPrueba servicio;

    @BeforeEach
    void preparar() {
        repositorioCitas = new RepositorioCitasMemoria();
        Cita realizada = new Cita("cita-1", "paciente-1", "medico-1", "RM",
                LocalDateTime.of(2026, 11, 20, 9, 0));
        realizada.marcarRealizada();
        repositorioCitas.guardar(realizada);
        repositorioCitas.guardar(new Cita("cita-pendiente", "paciente-1", "medico-1", "RM",
                LocalDateTime.of(2026, 11, 21, 9, 0)));
        // El historial admite una sola prueba por cita: cada incoherencia usa su propia cita realizada.
        for (String id : List.of("cita-otro-paciente", "cita-otro-tipo")) {
            Cita otra = new Cita(id, "paciente-1", "medico-1", "RM", LocalDateTime.of(2026, 11, 20, 9, 0));
            otra.marcarRealizada();
            repositorioCitas.guardar(otra);
        }

        repositorioPruebas = new RepositorioHistorialPruebasMemoria();
        LocalDateTime f = LocalDateTime.of(2026, 11, 20, 10, 0);
        repositorioPruebas.registrar(new PruebaRealizada("prueba-1", "paciente-1", "RM", f, null, "cita-1"));
        repositorioPruebas.registrar(new PruebaRealizada("prueba-sin-cita", "paciente-1", "RM", f, null));
        repositorioPruebas.registrar(new PruebaRealizada(
                "prueba-pendiente", "paciente-1", "RM", f, null, "cita-pendiente"));
        repositorioPruebas.registrar(new PruebaRealizada(
                "prueba-paciente-incoherente", "paciente-2", "RM", f, null, "cita-otro-paciente"));
        repositorioPruebas.registrar(new PruebaRealizada(
                "prueba-tipo-distinto", "paciente-1", "TAC", f, null, "cita-otro-tipo"));
        repositorioPruebas.registrar(new PruebaRealizada(
                "prueba-cita-inexistente", "paciente-1", "RM", f, null, "cita-inexistente"));

        repositorioInformes = new RepositorioInformesPruebaMemoria();
        servicio = new ServicioInformesPrueba(repositorioCitas, repositorioPruebas, repositorioInformes,
                Clock.fixed(Instant.parse("2026-11-22T10:00:00Z"), ZoneOffset.UTC));
    }

    /** Excepción esperada a partir de la etiqueta de la tabla. */
    private static Class<? extends Throwable> excepcion(String etiqueta) {
        return switch (etiqueta) {
            case "IAE" -> IllegalArgumentException.class;
            case "NSEE" -> NoSuchElementException.class;
            case "ISE" -> IllegalStateException.class;
            case "NO_PERMITIDO" -> InformePruebaNoPermitidoException.class;
            default -> throw new IllegalArgumentException("Etiqueta desconocida: " + etiqueta);
        };
    }

    private static byte[] png(int longitud) {
        byte[] b = new byte[longitud];
        byte[] firma = {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a};
        System.arraycopy(firma, 0, b, 0, Math.min(firma.length, longitud));
        return b;
    }

    private static byte[] jpeg() {
        return new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00};
    }

    private InformePrueba informeSemilla(String id, String paciente, String medico, LocalDateTime fecha) {
        InformePrueba informe = new InformePrueba(id, "prueba-1", paciente, medico,
                "Hallazgos", "Conclusión", fecha, null, null);
        repositorioInformes.guardar(informe);
        return informe;
    }

    // ---------------------------------------------------------------
    // Tabla 1. Crear informe en el servicio (CP-CU12-01 a 12)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, prueba={2} -> {5}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU12-01, medico-1, prueba-1,                   Hallazgos,  Conclusión, OK",
        "CP-CU12-02, NULL,     prueba-1,                   Hallazgos,  Conclusión, IAE",
        "CP-CU12-03, medico-1, '  ',                       Hallazgos,  Conclusión, IAE",
        "CP-CU12-04, medico-1, prueba-1,                   '',         Conclusión, IAE",
        "CP-CU12-05, medico-1, prueba-1,                   Hallazgos,  NULL,       IAE",
        "CP-CU12-06, medico-1, inexistente,                Hallazgos,  Conclusión, NSEE",
        "CP-CU12-07, medico-2, prueba-1,                   Hallazgos,  Conclusión, NO_PERMITIDO",
        "CP-CU12-08, medico-1, prueba-sin-cita,            Hallazgos,  Conclusión, NO_PERMITIDO",
        "CP-CU12-09, medico-1, prueba-pendiente,           Hallazgos,  Conclusión, NO_PERMITIDO",
        "CP-CU12-10, medico-1, prueba-paciente-incoherente, Hallazgos, Conclusión, NO_PERMITIDO",
        "CP-CU12-11, medico-1, prueba-tipo-distinto,       Hallazgos,  Conclusión, NO_PERMITIDO",
        "CP-CU12-12, medico-1, prueba-cita-inexistente,    Hallazgos,  Conclusión, NO_PERMITIDO"
    })
    void crearInforme(String caso, String medicoId, String pruebaId, String hallazgos,
            String conclusion, String esperado) {
        if (esperado.equals("OK")) {
            InformePrueba informe = servicio.crear(medicoId, pruebaId, hallazgos, conclusion);

            assertEquals("paciente-1", informe.getPacienteId(), caso);
            assertEquals("medico-1", informe.getMedicoId(), caso);
            assertEquals(AHORA, informe.getFechaCreacion(), caso);
            assertFalse(informe.tieneImagen(), caso);
            assertEquals(informe, servicio.consultar(informe.getId(), "paciente-1", null), caso);
            assertEquals(informe, servicio.consultar(informe.getId(), null, "medico-1"), caso);
            return;
        }

        assertThrows(excepcion(esperado), () -> servicio.crear(medicoId, pruebaId, hallazgos, conclusion), caso);
        assertTrue(servicio.consultarPorPaciente("paciente-1").isEmpty(), caso + ": nada guardado");
        assertTrue(servicio.consultarPorMedico("medico-1").isEmpty(), caso + ": nada guardado");
    }

    // ---------------------------------------------------------------
    // Tabla 2. Consultar en el servicio (CP-CU12-13 a 19)
    // Informes semilla (si semilla=true): inf-1 (20/11) e inf-2 (22/11), de paciente-1 y medico-1.
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {2} paciente={3} medico={4} informe={5} -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU12-13, false, LISTAR_PACIENTE, paciente-1, NULL,     NULL,               VACIA",
        "CP-CU12-14, true,  LISTAR_PACIENTE, paciente-1, NULL,     NULL,               'ORDEN:inf-2,inf-1'",
        "CP-CU12-15, true,  LISTAR_MEDICO,   NULL,       medico-1, NULL,               'ORDEN:inf-2,inf-1'",
        "CP-CU12-16, true,  DETALLE,         paciente-2, NULL,     inf-1,              NSEE",
        "CP-CU12-17, true,  DETALLE,         NULL,       medico-2, inf-1,              NSEE",
        "CP-CU12-18, true,  DETALLE,         paciente-1, NULL,     informe-inexistente, NSEE",
        "CP-CU12-19, true,  LISTAR_PACIENTE, '',         NULL,     NULL,               IAE",
        "CP-CU12-41, true,  DETALLE,         paciente-1, NULL,     inf-1,              OK",
        "CP-CU12-41, true,  DETALLE,         NULL,       medico-1, inf-1,              OK"
    })
    void consultarInformes(String caso, boolean semilla, String operacion, String pacienteId,
            String medicoId, String informeId, String esperado) {
        if (semilla) {
            informeSemilla("inf-1", "paciente-1", "medico-1", LocalDateTime.of(2026, 11, 20, 10, 0));
            informeSemilla("inf-2", "paciente-1", "medico-1", AHORA);
        }

        if (esperado.equals("IAE") || esperado.equals("NSEE")) {
            assertThrows(excepcion(esperado), () -> ejecutar(operacion, pacienteId, medicoId, informeId), caso);
            return;
        }

        List<InformePrueba> resultado = ejecutar(operacion, pacienteId, medicoId, informeId);
        if (esperado.equals("VACIA")) {
            assertTrue(resultado.isEmpty(), caso);
        } else if (esperado.equals("OK")) {
            assertEquals(1, resultado.size(), caso);
            assertEquals("inf-1", resultado.get(0).getId(), caso);
        } else {
            List<String> ids = Arrays.asList(esperado.substring("ORDEN:".length()).split(","));
            assertEquals(ids, resultado.stream().map(InformePrueba::getId).toList(), caso);
        }
    }

    private List<InformePrueba> ejecutar(String operacion, String pacienteId, String medicoId,
            String informeId) {
        return switch (operacion) {
            case "LISTAR_PACIENTE" -> servicio.consultarPorPaciente(pacienteId);
            case "LISTAR_MEDICO" -> servicio.consultarPorMedico(medicoId);
            case "DETALLE" -> List.of(servicio.consultar(informeId, pacienteId, medicoId));
            default -> throw new IllegalArgumentException("Operación desconocida: " + operacion);
        };
    }

    // ---------------------------------------------------------------
    // Tabla 3. Adjuntar imagen en el servicio (CP-CU12-20 a 29)
    // Informe semilla "inf-1" de medico-1 sin imagen. contenido: PNG, JPEG, PNG_5MIB,
    // PNG_5MIB_MAS_1, RAW_123 (bytes 1,2,3) o NO_BASE64 (%%%).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: medico={1}, tipo={3}, contenido={4}, previa={5} -> {6}")
    @CsvSource({
        "CP-CU12-20, medico-1, inf-1, image/png,  PNG,            false, OK",
        "CP-CU12-21, medico-1, inf-1, image/png,  PNG,            true,  ISE",
        "CP-CU12-22, medico-1, inf-1, image/png,  RAW_123,        false, IAE",
        "CP-CU12-23, medico-2, inf-1, image/png,  PNG,            false, NSEE",
        "CP-CU12-24, medico-1, inf-1, image/jpeg, JPEG,           false, OK",
        "CP-CU12-25, medico-1, inf-1, image/png,  NO_BASE64,      false, IAE",
        "CP-CU12-27, medico-1, inf-1, image/png,  PNG_5MIB,       false, OK",
        "CP-CU12-28, medico-1, inf-1, image/png,  PNG_5MIB_MAS_1, false, IAE",
        "CP-CU12-29, medico-1, inf-1, image/gif,  PNG,            false, IAE"
    })
    void adjuntarImagen(String caso, String medicoId, String informeId, String tipo,
            String contenido, boolean previa, String esperado) {
        informeSemilla("inf-1", "paciente-1", "medico-1", AHORA);
        byte[] bytes = bytes(contenido);
        String base64 = contenido.equals("NO_BASE64") ? "%%%" : Base64.getEncoder().encodeToString(bytes);
        if (previa) {
            servicio.adjuntarImagen("medico-1", informeId, "image/png",
                    Base64.getEncoder().encodeToString(png(16)));
        }

        if (esperado.equals("OK")) {
            servicio.adjuntarImagen(medicoId, informeId, tipo, base64);

            InformePrueba informe = servicio.consultar(informeId, "paciente-1", null);
            assertTrue(informe.tieneImagen(), caso);
            assertEquals(tipo, informe.getTipoImagen(), caso);
            assertArrayEquals(bytes, informe.getImagen(), caso);
            assertNotSame(informe.getImagen(), informe.getImagen(), caso + ": copia defensiva");
            return;
        }

        assertThrows(excepcion(esperado),
                () -> servicio.adjuntarImagen(medicoId, informeId, tipo, base64), caso);
        InformePrueba informe = servicio.consultar(informeId, "paciente-1", null);
        if (previa) {
            assertArrayEquals(png(16), informe.getImagen(), caso + ": se conserva la primera");
        } else {
            assertFalse(informe.tieneImagen(), caso + ": sin imagen");
        }
    }

    private static byte[] bytes(String contenido) {
        return switch (contenido) {
            case "PNG" -> png(16);
            case "JPEG" -> jpeg();
            case "PNG_5MIB" -> png(CINCO_MIB);
            case "PNG_5MIB_MAS_1" -> png(CINCO_MIB + 1);
            case "RAW_123" -> new byte[] {1, 2, 3};
            case "NO_BASE64" -> new byte[0];
            default -> throw new IllegalArgumentException("Contenido desconocido: " + contenido);
        };
    }

    // ---------------------------------------------------------------
    // Tabla 4. Entidad InformePrueba (CP-CU12-30 a 32)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} -> {2}")
    @CsvSource({
        "CP-CU12-30, TIPO_SIN_IMAGEN,       IAE",
        "CP-CU12-31, ID_VACIO,              IAE",
        "CP-CU12-31, PRUEBA_VACIA,          IAE",
        "CP-CU12-31, PACIENTE_VACIO,        IAE",
        "CP-CU12-31, MEDICO_VACIO,          IAE",
        "CP-CU12-31, HALLAZGOS_VACIOS,      IAE",
        "CP-CU12-31, CONCLUSION_VACIA,      IAE",
        "CP-CU12-32, SEGUNDA_IMAGEN,        ISE"
    })
    void entidadInformePrueba(String caso, String escenario, String esperado) {
        assertThrows(excepcion(esperado), () -> {
            switch (escenario) {
                case "TIPO_SIN_IMAGEN" -> nuevo("i", "p", "pa", "m", "H", "C", "image/png", null);
                case "ID_VACIO" -> nuevo(" ", "p", "pa", "m", "H", "C", null, null);
                case "PRUEBA_VACIA" -> nuevo("i", "", "pa", "m", "H", "C", null, null);
                case "PACIENTE_VACIO" -> nuevo("i", "p", " ", "m", "H", "C", null, null);
                case "MEDICO_VACIO" -> nuevo("i", "p", "pa", "", "H", "C", null, null);
                case "HALLAZGOS_VACIOS" -> nuevo("i", "p", "pa", "m", " ", "C", null, null);
                case "CONCLUSION_VACIA" -> nuevo("i", "p", "pa", "m", "H", "", null, null);
                case "SEGUNDA_IMAGEN" -> nuevo("i", "p", "pa", "m", "H", "C", "image/png", png(16))
                        .conImagen("image/png", png(16));
                default -> throw new IllegalArgumentException("Escenario desconocido: " + escenario);
            }
        }, caso);
    }

    private static InformePrueba nuevo(String id, String prueba, String paciente, String medico,
            String hallazgos, String conclusion, String tipo, byte[] imagen) {
        return new InformePrueba(id, prueba, paciente, medico, hallazgos, conclusion, AHORA, tipo, imagen);
    }
}
