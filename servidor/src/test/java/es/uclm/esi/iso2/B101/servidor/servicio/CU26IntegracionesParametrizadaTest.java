package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.dominio.IntegracionHospitalaria;
import es.uclm.esi.iso2.B101.servidor.dominio.ProtocoloIntegracion;
import es.uclm.esi.iso2.B101.servidor.dominio.SistemaExterno;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioIntegracionesMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos de prueba CP-CU26-xx del diseño de pruebas de CU26
 * (docs/pruebas/CU26-diseno-pruebas.md). Cada fila es un caso de la tabla.
 *
 * <p>Datos iniciales: hoy es el 11/12/2026 a las 10:00. Ya existe la integración
 * «PACS Hospital General» (RIS_PACS, DICOM), inactiva.
 */
class CU26IntegracionesParametrizadaTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 11, 10, 0);
    private static final String ADMIN = "admin-1";

    private RepositorioIntegracionesMemoria repositorio;
    private ServicioIntegraciones servicio;
    private IntegracionHospitalaria pacs;

    @BeforeEach
    void preparar() {
        repositorio = new RepositorioIntegracionesMemoria();
        AtomicInteger siguiente = new AtomicInteger();
        servicio = new ServicioIntegraciones(repositorio, RELOJ, () -> "int-" + siguiente.incrementAndGet());
        pacs = servicio.crear("PACS Hospital General", SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM,
                "https://pacs.sescam.es/dicomweb", 30, ADMIN);
    }

    /** N100 y N101 son nombres de 100 y 101 caracteres; U500 y U501, URL de 500 y 501. */
    private static String expandir(String valor) {
        if (valor == null) {
            return null;
        }
        return switch (valor) {
            case "N100" -> "N".repeat(100);
            case "N101" -> "N".repeat(101);
            case "U500" -> "https://ris.sescam.es/" + "a".repeat(500 - 22);
            case "U501" -> "https://ris.sescam.es/" + "a".repeat(501 - 22);
            default -> valor;
        };
    }

    // ---------------------------------------------------------------
    // Tabla 1. Crear una integración (CP-CU26-01 a 27)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: nombre={1}, {2}/{3}, url={4}, timeout={5} -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU26-01, HCE Toledo,            HCE,      HL7,   https://hce.sescam.es/hl7,              30,  OK",
        "CP-CU26-02, A,                     SSO,      OIDC,  https://sso.sescam.es,                  1,   OK",
        "CP-CU26-03, N100,                  SSO,      SAML,  https://sso.sescam.es/saml,             30,  OK",
        "CP-CU26-04, N101,                  SSO,      SAML,  https://sso.sescam.es/saml,             30,  ERROR_ARGUMENTO",
        "CP-CU26-05, NULL,                  HCE,      HL7,   https://hce.sescam.es/hl7,              30,  ERROR_ARGUMENTO",
        "CP-CU26-06, '',                    HCE,      HL7,   https://hce.sescam.es/hl7,              30,  ERROR_ARGUMENTO",
        "CP-CU26-07, '   ',                 HCE,      HL7,   https://hce.sescam.es/hl7,              30,  ERROR_ARGUMENTO",
        "CP-CU26-08, HCE Toledo,            NULL,     HL7,   https://hce.sescam.es/hl7,              30,  ERROR_ARGUMENTO",
        "CP-CU26-09, HCE Toledo,            HCE,      NULL,  https://hce.sescam.es/hl7,              30,  ERROR_ARGUMENTO",
        "CP-CU26-10, HCE Toledo,            HCE,      HL7,   NULL,                                   30,  ERROR_ARGUMENTO",
        "CP-CU26-11, HCE Toledo,            HCE,      HL7,   '',                                     30,  ERROR_ARGUMENTO",
        "CP-CU26-12, HCE Toledo,            HCE,      HL7,   http://hce.sescam.es/hl7,               30,  ERROR_ARGUMENTO",
        "CP-CU26-13, HCE Toledo,            HCE,      HL7,   ftp://hce.sescam.es/hl7,                30,  ERROR_ARGUMENTO",
        "CP-CU26-14, HCE Toledo,            HCE,      HL7,   https:///solo-ruta,                     30,  ERROR_ARGUMENTO",
        "CP-CU26-15, HCE Toledo,            HCE,      HL7,   https://usuario:clave@hce.sescam.es,    30,  ERROR_ARGUMENTO",
        "CP-CU26-16, HCE Toledo,            HCE,      HL7,   no es una url,                          30,  ERROR_ARGUMENTO",
        "CP-CU26-17, RIS 500,               RIS_PACS, HL7,   U500,                                   30,  OK",
        "CP-CU26-18, RIS 501,               RIS_PACS, HL7,   U501,                                   30,  ERROR_ARGUMENTO",
        "CP-CU26-19, HCE Toledo,            HCE,      HL7,   https://hce.sescam.es/hl7,              0,   ERROR_ARGUMENTO",
        "CP-CU26-20, HCE Toledo,            HCE,      HL7,   https://hce.sescam.es/hl7,              120, OK",
        "CP-CU26-21, HCE Toledo,            HCE,      HL7,   https://hce.sescam.es/hl7,              121, ERROR_ARGUMENTO",
        "CP-CU26-22, HCE Toledo,            HCE,      HL7,   https://hce.sescam.es/hl7,              -5,  ERROR_ARGUMENTO",
        "CP-CU26-23, PACS Hospital General, RIS_PACS, HL7,   https://ris.sescam.es/hl7,              30,  CONFLICTO",
        "CP-CU26-24, pacs hospital general, RIS_PACS, HL7,   https://ris.sescam.es/hl7,              30,  CONFLICTO",
        "CP-CU26-25, '  RIS Norte  ',       RIS_PACS, HL7,   https://ris-norte.sescam.es/hl7,        30,  OK",
        "CP-CU26-26, Admisión Toledo,       GESTION_PACIENTES, FHIR, HTTPS://admision.sescam.es/fhir, 30,  OK",
        "CP-CU26-27, SSO HL7,               SSO,      HL7,   https://sso.sescam.es,                  30,  ERROR_ARGUMENTO"
    })
    void crear(String caso, String nombre, SistemaExterno sistema, ProtocoloIntegracion protocolo,
            String url, int timeout, String esperado) {
        String nombreReal = expandir(nombre);
        String urlReal = expandir(url);
        switch (esperado) {
            case "OK" -> {
                IntegracionHospitalaria creada = servicio.crear(nombreReal, sistema, protocolo, urlReal, timeout, ADMIN);
                assertEquals(nombreReal.trim(), creada.getNombre(), caso);
                assertEquals(sistema, creada.getSistema(), caso);
                assertEquals(protocolo, creada.getProtocolo(), caso);
                assertEquals(timeout, creada.getTimeoutSegundos(), caso);
                assertFalse(creada.isActiva(), caso);
                assertEquals(1, creada.getVersion(), caso);
                assertEquals(ADMIN, creada.getActualizadaPor(), caso);
                assertEquals(AHORA, creada.getFechaActualizacion(), caso);
                assertEquals(2, servicio.listar(null).size(), caso);
            }
            case "ERROR_ARGUMENTO" -> {
                assertThrows(IllegalArgumentException.class,
                        () -> servicio.crear(nombreReal, sistema, protocolo, urlReal, timeout, ADMIN), caso);
                assertEquals(1, servicio.listar(null).size(), caso);
            }
            case "CONFLICTO" -> {
                assertThrows(IllegalStateException.class,
                        () -> servicio.crear(nombreReal, sistema, protocolo, urlReal, timeout, ADMIN), caso);
                assertEquals(1, servicio.listar(null).size(), caso);
            }
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 2. Protocolos admitidos por cada sistema: todas las combinaciones (CP-CU26-28 a 47)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} con {2} -> {3}")
    @CsvSource({
        "CP-CU26-28, SSO,               OIDC,  OK",
        "CP-CU26-29, SSO,               SAML,  OK",
        "CP-CU26-30, SSO,               HL7,   ERROR_ARGUMENTO",
        "CP-CU26-31, SSO,               FHIR,  ERROR_ARGUMENTO",
        "CP-CU26-32, SSO,               DICOM, ERROR_ARGUMENTO",
        "CP-CU26-33, HCE,               OIDC,  ERROR_ARGUMENTO",
        "CP-CU26-34, HCE,               SAML,  ERROR_ARGUMENTO",
        "CP-CU26-35, HCE,               HL7,   OK",
        "CP-CU26-36, HCE,               FHIR,  OK",
        "CP-CU26-37, HCE,               DICOM, ERROR_ARGUMENTO",
        "CP-CU26-38, GESTION_PACIENTES, OIDC,  ERROR_ARGUMENTO",
        "CP-CU26-39, GESTION_PACIENTES, SAML,  ERROR_ARGUMENTO",
        "CP-CU26-40, GESTION_PACIENTES, HL7,   OK",
        "CP-CU26-41, GESTION_PACIENTES, FHIR,  OK",
        "CP-CU26-42, GESTION_PACIENTES, DICOM, ERROR_ARGUMENTO",
        "CP-CU26-43, RIS_PACS,          OIDC,  ERROR_ARGUMENTO",
        "CP-CU26-44, RIS_PACS,          SAML,  ERROR_ARGUMENTO",
        "CP-CU26-45, RIS_PACS,          HL7,   OK",
        "CP-CU26-46, RIS_PACS,          FHIR,  ERROR_ARGUMENTO",
        "CP-CU26-47, RIS_PACS,          DICOM, OK"
    })
    void protocolosPorSistema(String caso, SistemaExterno sistema, ProtocoloIntegracion protocolo, String esperado) {
        String nombre = "Integración " + caso;
        if ("OK".equals(esperado)) {
            assertEquals(protocolo, servicio.crear(nombre, sistema, protocolo,
                    "https://externo.sescam.es", 30, ADMIN).getProtocolo(), caso);
        } else {
            assertThrows(IllegalArgumentException.class, () -> servicio.crear(nombre, sistema, protocolo,
                    "https://externo.sescam.es", 30, ADMIN), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 3. Modificar una integración (CP-CU26-48 a 57)
    // Además de «PACS Hospital General» existe «HCE Principal» (HCE, FHIR).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} -> nombre={2}, {3}, url={4}, timeout={5} -> {6}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU26-48, PACS,     PACS Hospital General, HL7,   https://pacs.sescam.es/hl7,      60, OK",
        "CP-CU26-49, PACS,     PACS HGT,              DICOM, https://pacs.sescam.es/dicomweb, 30, OK",
        "CP-CU26-50, PACS,     pacs hospital general, DICOM, https://pacs.sescam.es/dicomweb, 30, OK",
        "CP-CU26-51, PACS,     HCE Principal,         DICOM, https://pacs.sescam.es/dicomweb, 30, CONFLICTO",
        "CP-CU26-52, PACS,     PACS Hospital General, FHIR,  https://pacs.sescam.es/fhir,     30, ERROR_ARGUMENTO",
        "CP-CU26-53, PACS,     PACS Hospital General, DICOM, http://pacs.sescam.es/dicomweb,  30, ERROR_ARGUMENTO",
        "CP-CU26-54, PACS,     PACS Hospital General, DICOM, https://pacs.sescam.es/dicomweb, 0,  ERROR_ARGUMENTO",
        "CP-CU26-55, NOEXISTE, PACS Hospital General, DICOM, https://pacs.sescam.es/dicomweb, 30, NO_ENCONTRADA",
        "CP-CU26-56, NULL,     PACS Hospital General, DICOM, https://pacs.sescam.es/dicomweb, 30, ERROR_ARGUMENTO",
        "CP-CU26-57, HCE,      HCE Principal,         HL7,   https://hce.sescam.es/hl7,       45, OK"
    })
    void modificar(String caso, String cual, String nombre, ProtocoloIntegracion protocolo, String url,
            int timeout, String esperado) {
        IntegracionHospitalaria hce = servicio.crear("HCE Principal", SistemaExterno.HCE, ProtocoloIntegracion.FHIR,
                "https://hce.sescam.es/fhir", 30, ADMIN);
        String id = cual == null ? null
                : switch (cual) {
                    case "PACS" -> pacs.getId();
                    case "HCE" -> hce.getId();
                    default -> "no-existe";
                };
        switch (esperado) {
            case "OK" -> {
                IntegracionHospitalaria modificada = servicio.actualizar(id, nombre, protocolo, url, timeout, "admin-2");
                assertEquals(nombre, modificada.getNombre(), caso);
                assertEquals(protocolo, modificada.getProtocolo(), caso);
                assertEquals(url, modificada.getUrlEndpoint(), caso);
                assertEquals(timeout, modificada.getTimeoutSegundos(), caso);
                assertEquals(2, modificada.getVersion(), caso);
                assertEquals("admin-2", modificada.getActualizadaPor(), caso);
                assertEquals(modificada.getSistema(), servicio.consultar(id).getSistema(), caso);
                assertEquals(2, servicio.consultar(id).getVersion(), caso);
            }
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class,
                    () -> servicio.actualizar(id, nombre, protocolo, url, timeout, "admin-2"), caso);
            case "CONFLICTO" -> assertThrows(IllegalStateException.class,
                    () -> servicio.actualizar(id, nombre, protocolo, url, timeout, "admin-2"), caso);
            case "NO_ENCONTRADA" -> assertThrows(NoSuchElementException.class,
                    () -> servicio.actualizar(id, nombre, protocolo, url, timeout, "admin-2"), caso);
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
        if (!"OK".equals(esperado)) {
            assertEquals(1, servicio.consultar(pacs.getId()).getVersion(), caso);
            assertEquals("PACS Hospital General", servicio.consultar(pacs.getId()).getNombre(), caso);
        }
    }

    // ---------------------------------------------------------------
    // Tabla 4. Activar y desactivar (CP-CU26-58 a 65)
    // P1 = «PACS Hospital General» (RIS_PACS, inactiva, versión 1);
    // P2 = «PACS Respaldo» (RIS_PACS, activa, versión 2); H1 = «HCE Principal» (HCE, inactiva).
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: {1} {2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU26-58, ACTIVAR,    H1,       OK,              true,  2",
        "CP-CU26-59, ACTIVAR,    P1,       CONFLICTO,       false, 1",
        "CP-CU26-60, ACTIVAR,    P2,       CONFLICTO,       true,  2",
        "CP-CU26-61, DESACTIVAR, P2,       OK,              false, 3",
        "CP-CU26-62, DESACTIVAR, P1,       CONFLICTO,       false, 1",
        "CP-CU26-63, RELEVAR,    P1,       OK,              true,  2",
        "CP-CU26-64, ACTIVAR,    NOEXISTE, NO_ENCONTRADA,   false, 0",
        "CP-CU26-65, DESACTIVAR, NULL,     ERROR_ARGUMENTO, false, 0"
    })
    void activarYDesactivar(String caso, String operacion, String cual, String esperado,
            boolean activaEsperada, int versionEsperada) {
        IntegracionHospitalaria p2 = servicio.crear("PACS Respaldo", SistemaExterno.RIS_PACS,
                ProtocoloIntegracion.HL7, "https://pacs2.sescam.es/hl7", 30, ADMIN);
        servicio.activar(p2.getId(), ADMIN);
        IntegracionHospitalaria h1 = servicio.crear("HCE Principal", SistemaExterno.HCE, ProtocoloIntegracion.FHIR,
                "https://hce.sescam.es/fhir", 30, ADMIN);
        String id = cual == null ? null
                : switch (cual) {
                    case "P1" -> pacs.getId();
                    case "P2" -> p2.getId();
                    case "H1" -> h1.getId();
                    default -> "no-existe";
                };
        Runnable accion = switch (operacion) {
            case "ACTIVAR" -> () -> servicio.activar(id, "admin-2");
            case "DESACTIVAR" -> () -> servicio.desactivar(id, "admin-2");
            case "RELEVAR" -> () -> {
                servicio.desactivar(p2.getId(), "admin-2");
                servicio.activar(id, "admin-2");
            };
            default -> throw new IllegalArgumentException("Operación no prevista: " + operacion);
        };
        switch (esperado) {
            case "OK" -> accion.run();
            case "CONFLICTO" -> assertThrows(IllegalStateException.class, accion::run, caso);
            case "NO_ENCONTRADA" -> assertThrows(NoSuchElementException.class, accion::run, caso);
            case "ERROR_ARGUMENTO" -> assertThrows(IllegalArgumentException.class, accion::run, caso);
            default -> throw new IllegalArgumentException("Resultado no previsto: " + esperado);
        }
        if (versionEsperada > 0) {
            IntegracionHospitalaria resultado = servicio.consultar(id);
            assertEquals(activaEsperada, resultado.isActiva(), caso);
            assertEquals(versionEsperada, resultado.getVersion(), caso);
        }
        long activasRisPacs = servicio.listar(SistemaExterno.RIS_PACS).stream()
                .filter(IntegracionHospitalaria::isActiva).count();
        assertEquals(true, activasRisPacs <= 1, caso + ": como mucho una activa por sistema");
    }

    // ---------------------------------------------------------------
    // Tabla 5. Listar integraciones (CP-CU26-66 a 69)
    // ---------------------------------------------------------------
    @ParameterizedTest(name = "{0}: filtro={1} -> [{2}]")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU26-66, NULL,     HCE Principal;PACS Hospital General;PACS Respaldo",
        "CP-CU26-67, RIS_PACS, PACS Hospital General;PACS Respaldo",
        "CP-CU26-68, HCE,      HCE Principal",
        "CP-CU26-69, SSO,      ''"
    })
    void listar(String caso, SistemaExterno filtro, String nombresEsperados) {
        servicio.crear("PACS Respaldo", SistemaExterno.RIS_PACS, ProtocoloIntegracion.HL7,
                "https://pacs2.sescam.es/hl7", 30, ADMIN);
        servicio.crear("HCE Principal", SistemaExterno.HCE, ProtocoloIntegracion.FHIR,
                "https://hce.sescam.es/fhir", 30, ADMIN);
        String nombres = servicio.listar(filtro).stream()
                .map(IntegracionHospitalaria::getNombre)
                .collect(Collectors.joining(";"));
        assertEquals(nombresEsperados, nombres, caso);
    }
}
