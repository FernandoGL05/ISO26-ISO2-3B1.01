package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPacientesMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos CP-CU15-xx del diseno de pruebas de CU15
 * (docs/pruebas/CU15-diseno-pruebas.md). Cada fila de @CsvSource
 * identifica una fila del test parametrizado.
 */
class CU15GestionPacientesParametrizadaTest {

    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-12T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate HOY = LocalDate.of(2026, 12, 12);

    private RepositorioPacientesMemoria repositorio;
    private ServicioGestionPacientes servicio;

    @BeforeEach
    void preparar() {
        repositorio = new RepositorioPacientesMemoria();
        servicio = new ServicioGestionPacientes(repositorio, RELOJ);
    }

    @ParameterizedTest(name = "{0}: campo={1}, variante={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU15-01, DNI, MINUSCULAS, OK",
        "CP-CU15-02, DNI, NIE_X, OK",
        "CP-CU15-03, DNI, NIE_Y, OK",
        "CP-CU15-04, DNI, NIE_Z, OK",
        "CP-CU15-05, DNI, LETRA_INCORRECTA, ERROR_ARGUMENTO",
        "CP-CU15-06, DNI, FORMATO_7, ERROR_ARGUMENTO",
        "CP-CU15-06, DNI, FORMATO_9, ERROR_ARGUMENTO",
        "CP-CU15-06, DNI, FORMATO_LETRA, ERROR_ARGUMENTO",
        "CP-CU15-07, DNI, VACIO, ERROR_ARGUMENTO",
        "CP-CU15-08, DNI, ESPACIOS, ERROR_ARGUMENTO",
        "CP-CU15-09, DNI, NULL, ERROR_ARGUMENTO",
        "CP-CU15-10, NOMBRE, LONGITUD_100, OK",
        "CP-CU15-11, NOMBRE, LONGITUD_101, ERROR_ARGUMENTO",
        "CP-CU15-12, NOMBRE, VACIO, ERROR_ARGUMENTO",
        "CP-CU15-12, NOMBRE, ESPACIOS, ERROR_ARGUMENTO",
        "CP-CU15-12, NOMBRE, NULL, ERROR_ARGUMENTO",
        "CP-CU15-13, NOMBRE, CONTROL_INTERIOR, ERROR_ARGUMENTO",
        "CP-CU15-14, APELLIDOS, LONGITUD_150, OK",
        "CP-CU15-15, APELLIDOS, LONGITUD_151, ERROR_ARGUMENTO",
        "CP-CU15-16, APELLIDOS, VACIO, ERROR_ARGUMENTO",
        "CP-CU15-16, APELLIDOS, ESPACIOS, ERROR_ARGUMENTO",
        "CP-CU15-16, APELLIDOS, NULL, ERROR_ARGUMENTO",
        "CP-CU15-17, APELLIDOS, CONTROL_INTERIOR, ERROR_ARGUMENTO",
        "CP-CU15-18, FECHA, NULL, ERROR_ARGUMENTO",
        "CP-CU15-19, FECHA, FUTURA, ERROR_ARGUMENTO",
        "CP-CU15-20, FECHA, HOY, OK",
        "CP-CU15-21, FECHA, DIA_ANTERIOR, OK",
        "CP-CU15-22, TELEFONO, 7_DIGITOS, OK",
        "CP-CU15-23, TELEFONO, 15_DIGITOS, OK",
        "CP-CU15-24, TELEFONO, 6_DIGITOS, ERROR_ARGUMENTO",
        "CP-CU15-25, TELEFONO, 16_DIGITOS, ERROR_ARGUMENTO",
        "CP-CU15-26, TELEFONO, LONGITUD_26, ERROR_ARGUMENTO",
        "CP-CU15-27, TELEFONO, NULL, OK",
        "CP-CU15-27, TELEFONO, VACIO, OK",
        "CP-CU15-27, TELEFONO, ESPACIOS, OK",
        "CP-CU15-28, TELEFONO, LETRA, ERROR_ARGUMENTO",
        "CP-CU15-28, TELEFONO, BARRA, ERROR_ARGUMENTO",
        "CP-CU15-29, TELEFONO, CONTROL_INTERIOR, ERROR_ARGUMENTO",
        "CP-CU15-30, CORREO, VALIDO, OK",
        "CP-CU15-31, CORREO, NULL, OK",
        "CP-CU15-31, CORREO, VACIO, OK",
        "CP-CU15-31, CORREO, ESPACIOS, OK",
        "CP-CU15-32, CORREO, SIN_ARROBA, ERROR_ARGUMENTO",
        "CP-CU15-32, CORREO, SIN_PUNTO, ERROR_ARGUMENTO",
        "CP-CU15-32, CORREO, ARROBA_INICIO, ERROR_ARGUMENTO",
        "CP-CU15-33, CORREO, LONGITUD_254, OK",
        "CP-CU15-34, CORREO, LONGITUD_255, ERROR_ARGUMENTO",
        "CP-CU15-34, CORREO, CONTROL_INTERIOR, ERROR_ARGUMENTO",
        "CP-CU15-35, DIRECCION, LONGITUD_250, OK",
        "CP-CU15-36, DIRECCION, LONGITUD_251, ERROR_ARGUMENTO",
        "CP-CU15-37, DIRECCION, NULL, OK",
        "CP-CU15-37, DIRECCION, VACIO, OK",
        "CP-CU15-37, DIRECCION, ESPACIOS, OK",
        "CP-CU15-38, DIRECCION, CONTROL_INTERIOR, ERROR_ARGUMENTO",
        "CP-CU15-39, DNI, DUPLICADO, ERROR_ESTADO",
        "CP-CU15-56, RECORTE, EXTREMOS, OK",
        "CP-CU15-57, TELEFONO, LONGITUD_25, OK"
    })
    void darDeAlta(
            String caso,
            String campo,
            String variante,
            String esperado) {
        String dni = "12345678Z";
        String nombre = "Ana";
        String apellidos = "García";
        LocalDate fecha = HOY.minusYears(36);
        String telefono = "+34 600 123 456";
        String correo = "persona@example.com";
        String direccion = "Calle Mayor 1";

        if ("DNI".equals(campo)) {
            switch (variante) {
                case "MINUSCULAS" -> dni = "12345678z";
                case "NIE_X" -> dni = "X1234567L";
                case "NIE_Y" -> dni = "Y1234567X";
                case "NIE_Z" -> dni = "Z1234567R";
                case "LETRA_INCORRECTA" -> dni = "12345678A";
                case "FORMATO_7" -> dni = "1234567Z";
                case "FORMATO_9" -> dni = "123456789Z";
                case "FORMATO_LETRA" -> dni = "A1234567Z";
                case "VACIO" -> dni = "";
                case "ESPACIOS" -> dni = " ";
                case "NULL" -> dni = null;
                case null -> dni = null;
                case "DUPLICADO" -> {
                    servicio.darDeAlta(datos(
                            "12345678Z", "Ana", "García",
                            fecha, telefono, correo, direccion));
                }
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("NOMBRE".equals(campo)) {
            switch (variante) {
                case "LONGITUD_100" -> nombre = "A".repeat(100);
                case "LONGITUD_101" -> nombre = "A".repeat(101);
                case "VACIO" -> nombre = "";
                case "ESPACIOS" -> nombre = " ";
                case "NULL" -> nombre = null;
                case null -> nombre = null;
                case "CONTROL_INTERIOR" -> nombre = "An\na";
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("APELLIDOS".equals(campo)) {
            switch (variante) {
                case "LONGITUD_150" -> apellidos = "A".repeat(150);
                case "LONGITUD_151" -> apellidos = "A".repeat(151);
                case "VACIO" -> apellidos = "";
                case "ESPACIOS" -> apellidos = " ";
                case "NULL" -> apellidos = null;
                case null -> apellidos = null;
                case "CONTROL_INTERIOR" -> apellidos = "García\nLópez";
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("FECHA".equals(campo)) {
            switch (variante) {
                case "NULL" -> fecha = null;
                case null -> fecha = null;
                case "FUTURA" -> fecha = HOY.plusDays(1);
                case "HOY" -> fecha = HOY;
                case "DIA_ANTERIOR" -> fecha = HOY.minusDays(1);
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("TELEFONO".equals(campo)) {
            switch (variante) {
                case "7_DIGITOS" -> telefono = "1234567";
                case "15_DIGITOS" -> telefono = "123456789012345";
                case "6_DIGITOS" -> telefono = "123456";
                case "16_DIGITOS" -> telefono = "1234567890123456";
                case "LONGITUD_26" -> telefono = "1234567" + "-".repeat(19);
                case "NULL" -> telefono = null;
                case null -> telefono = null;
                case "VACIO" -> telefono = "";
                case "ESPACIOS" -> telefono = " ";
                case "LETRA" -> telefono = "600123456A";
                case "BARRA" -> telefono = "600/123/456";
                case "CONTROL_INTERIOR" -> telefono = "60012\n3456";
                case "LONGITUD_25" -> telefono = "123456789012345     -----";
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("CORREO".equals(campo)) {
            switch (variante) {
                case "VALIDO" -> correo = "persona@example.com";
                case "NULL" -> correo = null;
                case null -> correo = null;
                case "VACIO" -> correo = "";
                case "ESPACIOS" -> correo = " ";
                case "SIN_ARROBA" -> correo = "correo-invalido";
                case "SIN_PUNTO" -> correo = "persona@example";
                case "ARROBA_INICIO" -> correo = "@example.com";
                case "LONGITUD_254" -> correo = "A".repeat(242) + "@example.com";
                case "LONGITUD_255" -> correo = "A".repeat(243) + "@example.com";
                case "CONTROL_INTERIOR" -> correo = "persona\n@example.com";
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("DIRECCION".equals(campo)) {
            switch (variante) {
                case "LONGITUD_250" -> direccion = "A".repeat(250);
                case "LONGITUD_251" -> direccion = "A".repeat(251);
                case "NULL" -> direccion = null;
                case null -> direccion = null;
                case "VACIO" -> direccion = "";
                case "ESPACIOS" -> direccion = " ";
                case "CONTROL_INTERIOR" -> direccion = "Calle\nMayor";
                default -> throw new IllegalArgumentException(variante);
            }
        } else if ("RECORTE".equals(campo)) {
            nombre = " \nAna\n ";
            apellidos = " \nGarcía López\n ";
            telefono = " \n+34 600 123 456\n ";
        }

        if ("OK".equals(esperado)) {
            Paciente paciente = servicio.darDeAlta(datos(
                    dni, nombre, apellidos, fecha, telefono, correo, direccion));
            assertEquals(dni == null ? null : dni.trim().toUpperCase(java.util.Locale.ROOT),
                    paciente.dni());
            if ("NOMBRE".equals(campo)
                    && "CONTROL_INTERIOR".equals(variante)) {
                throw new AssertionError("Caso inválido no debe alcanzar OK");
            }
            if ("RECORTE".equals(campo)) {
                assertEquals("Ana", paciente.nombre());
                assertEquals("García López", paciente.apellidos());
                assertEquals("+34 600 123 456", paciente.telefono());
            }
        } else {
            String dniFinal = dni;
            String nombreFinal = nombre;
            String apellidosFinal = apellidos;
            LocalDate fechaFinal = fecha;
            String telefonoFinal = telefono;
            String correoFinal = correo;
            String direccionFinal = direccion;
            if ("DUPLICADO".equals(variante)) {
                assertThrows(IllegalStateException.class, () -> servicio.darDeAlta(datos(
                        dniFinal, nombreFinal, apellidosFinal, fechaFinal,
                        telefonoFinal, correoFinal, direccionFinal)));
            } else {
                assertThrows(IllegalArgumentException.class, () -> servicio.darDeAlta(datos(
                        dniFinal, nombreFinal, apellidosFinal, fechaFinal,
                        telefonoFinal, correoFinal, direccionFinal)));
            }
        }
    }

    @ParameterizedTest(name = "{0}: id={1}, variante={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU15-40, EXISTENTE, VALIDO, OK",
        "CP-CU15-41, INEXISTENTE, VALIDO, NO_ENCONTRADO",
        "CP-CU15-42, VACIO, VALIDO, ERROR_ARGUMENTO",
        "CP-CU15-42, ESPACIOS, VALIDO, ERROR_ARGUMENTO",
        "CP-CU15-42, NULL, VALIDO, ERROR_ARGUMENTO",
        "CP-CU15-43, BAJA, VALIDO, ERROR_ESTADO",
        "CP-CU15-44, EXISTENTE_DNI_OTRO, DNI_OTRO, ERROR_ESTADO",
        "CP-CU15-45, EXISTENTE, NOMBRE_101, ERROR_ARGUMENTO"
    })
    void modificar(
            String caso,
            String idVariante,
            String datosVariante,
            String esperado) {
        Paciente primero = servicio.darDeAlta(datos(
                "12345678Z", "Ana", "García", HOY.minusYears(36),
                "+34 600 123 456", "persona@example.com", "Calle Mayor 1"));
        Paciente segundo = servicio.darDeAlta(datos(
                "00000000T", "Luis", "Pérez", HOY.minusYears(46),
                "+34 600 999 999", "luis@example.com", "Calle Nueva 2"));

        String id = primero.id();
        if ("INEXISTENTE".equals(idVariante)) {
            id = "PAC-inexistente";
        } else if ("VACIO".equals(idVariante)) {
            id = "";
        } else if ("ESPACIOS".equals(idVariante)) {
            id = " ";
        } else if ("NULL".equals(idVariante)) {
            id = null;
        } else if (idVariante == null) {
            id = null;
        } else if ("BAJA".equals(idVariante)) {
            servicio.darDeBaja(primero.id());
        } else if ("EXISTENTE_DNI_OTRO".equals(idVariante)) {
            id = segundo.id();
        }

        String dni = "12345678Z";
        String nombre = "Ana María";
        String apellidos = "García López";
        if ("DNI_OTRO".equals(datosVariante)) {
            dni = "12345678Z";
            id = segundo.id();
        } else if ("NOMBRE_101".equals(datosVariante)) {
            nombre = "A".repeat(101);
        }

        String idFinal = id;
        String dniFinal = dni;
        String nombreFinal = nombre;
        String apellidosFinal = apellidos;
        if ("OK".equals(esperado)) {
            Paciente modificado = servicio.modificar(
                    idFinal,
                    datos(dniFinal, nombreFinal, apellidosFinal, HOY.minusYears(36),
                            "+34 600 123 456", "persona@example.com", "Calle Mayor 1"));
            assertEquals(nombreFinal, modificado.nombre());
        } else if ("NO_ENCONTRADO".equals(esperado)) {
            assertThrows(java.util.NoSuchElementException.class, () ->
                    servicio.modificar(idFinal,
                            datos(dniFinal, nombreFinal, apellidosFinal, HOY.minusYears(36),
                                    "+34 600 123 456", "persona@example.com",
                                    "Calle Mayor 1")));
        } else if ("ERROR_ESTADO".equals(esperado)) {
            assertThrows(IllegalStateException.class, () ->
                    servicio.modificar(idFinal,
                            datos(dniFinal, nombreFinal, apellidosFinal, HOY.minusYears(36),
                                    "+34 600 123 456", "persona@example.com",
                                    "Calle Mayor 1")));
        } else {
            assertThrows(IllegalArgumentException.class, () ->
                    servicio.modificar(idFinal,
                            datos(dniFinal, nombreFinal, apellidosFinal, HOY.minusYears(36),
                                    "+34 600 123 456", "persona@example.com",
                                    "Calle Mayor 1")));
        }
    }

    @ParameterizedTest(name = "{0}: operacion={1}, variante={2} -> {3}")
    @CsvSource(nullValues = "NULL", value = {
        "CP-CU15-46, BAJA, ACTIVO, OK",
        "CP-CU15-47, BAJA, INEXISTENTE, NO_ENCONTRADO",
        "CP-CU15-48, BAJA, DOBLE, ERROR_ESTADO",
        "CP-CU15-49, BAJA, VACIO, ERROR_ARGUMENTO",
        "CP-CU15-49, BAJA, ESPACIOS, ERROR_ARGUMENTO",
        "CP-CU15-49, BAJA, NULL, ERROR_ARGUMENTO",
        "CP-CU15-50, CONSULTAR, ACTIVO, OK",
        "CP-CU15-51, CONSULTAR, BAJA, OK",
        "CP-CU15-52, CONSULTAR, INEXISTENTE, NO_ENCONTRADO",
        "CP-CU15-53, CONSULTAR, VACIO, ERROR_ARGUMENTO",
        "CP-CU15-53, CONSULTAR, ESPACIOS, ERROR_ARGUMENTO",
        "CP-CU15-53, CONSULTAR, NULL, ERROR_ARGUMENTO"
    })
    void bajaYConsulta(
            String caso,
            String operacion,
            String variante,
            String esperado) {
        Paciente activo = servicio.darDeAlta(datos(
                "12345678Z", "Ana", "García", HOY.minusYears(36),
                "+34 600 123 456", "persona@example.com", "Calle Mayor 1"));

        String id = activo.id();
        if ("INEXISTENTE".equals(variante)) {
            id = "PAC-inexistente";
        } else if ("VACIO".equals(variante)) {
            id = "";
        } else if ("ESPACIOS".equals(variante)) {
            id = " ";
        } else if ("NULL".equals(variante)) {
            id = null;
        } else if (variante == null) {
            id = null;
        } else if ("BAJA".equals(variante) || "DOBLE".equals(variante)) {
            servicio.darDeBaja(activo.id());
        }

        String idFinal = id;
        if ("BAJA".equals(operacion)) {
            if ("OK".equals(esperado)) {
                Paciente baja = servicio.darDeBaja(idFinal);
                assertFalse(baja.activo());
                assertFalse(servicio.consultar(idFinal).activo());
                assertEquals(List.of(baja), servicio.listar());
            } else if ("NO_ENCONTRADO".equals(esperado)) {
                assertThrows(java.util.NoSuchElementException.class,
                        () -> servicio.darDeBaja(idFinal));
            } else if ("ERROR_ESTADO".equals(esperado)) {
                assertThrows(IllegalStateException.class,
                        () -> servicio.darDeBaja(idFinal));
            } else {
                assertThrows(IllegalArgumentException.class,
                        () -> servicio.darDeBaja(idFinal));
            }
        } else if ("OK".equals(esperado)) {
            Paciente consultado = servicio.consultar(idFinal);
            if ("BAJA".equals(variante)) {
                assertFalse(consultado.activo());
            } else {
                assertTrue(consultado.activo());
            }
        } else if ("NO_ENCONTRADO".equals(esperado)) {
            assertThrows(java.util.NoSuchElementException.class,
                    () -> servicio.consultar(idFinal));
        } else {
            assertThrows(IllegalArgumentException.class,
                    () -> servicio.consultar(idFinal));
        }
    }

    @org.junit.jupiter.api.Test
    void cp541ListaTodosLosPacientesActivosYDeBajaOrdenados() {
        Paciente tercero = servicio.darDeAlta(datos(
                "12345678Z", "Carlos", "Álvarez", HOY.minusYears(20),
                "", "", ""));
        Paciente primero = servicio.darDeAlta(datos(
                "00000000T", "Ana", "García", HOY.minusYears(30),
                "", "", ""));
        Paciente segundo = servicio.darDeAlta(datos(
                "X1234567L", "Beatriz", "García", HOY.minusYears(25),
                "", "", ""));
        Paciente segundoDeBaja = servicio.darDeBaja(segundo.id());

        List<Paciente> esperado = List.of(tercero, primero, segundoDeBaja).stream()
                .sorted(Comparator.comparing(Paciente::apellidos)
                        .thenComparing(Paciente::nombre)
                        .thenComparing(Paciente::id))
                .toList();

        assertEquals(3, servicio.listar().size());
        assertEquals(esperado, servicio.listar());
        assertTrue(servicio.listar().contains(segundoDeBaja));
        assertFalse(servicio.consultar(segundo.id()).activo());
    }

    @org.junit.jupiter.api.Test
    void cp55CambiarDniLiberaElAnteriorParaUnAltaNueva() {
        Paciente creado = servicio.darDeAlta(datos(
                "12345678Z", "Ana", "García", HOY.minusYears(36),
                "+34 600 123 456", "persona@example.com", "Calle Mayor 1"));

        Paciente modificado = servicio.modificar(
                creado.id(),
                datos("00000000T", "Ana", "García", HOY.minusYears(36),
                        "+34 600 123 456", "persona@example.com", "Calle Mayor 1"));
        assertEquals("00000000T", modificado.dni());

        Paciente nuevo = servicio.darDeAlta(datos(
                "12345678Z", "Luis", "Pérez", HOY.minusYears(46),
                "+34 600 999 999", "luis@example.com", "Calle Nueva 2"));
        assertEquals("12345678Z", nuevo.dni());
    }

    private ServicioGestionPacientes.DatosPaciente datos(
            String dni,
            String nombre,
            String apellidos,
            LocalDate fecha,
            String telefono,
            String correo,
            String direccion) {
        return new ServicioGestionPacientes.DatosPaciente(
                dni, nombre, apellidos, fecha, telefono, correo, direccion);
    }
}
