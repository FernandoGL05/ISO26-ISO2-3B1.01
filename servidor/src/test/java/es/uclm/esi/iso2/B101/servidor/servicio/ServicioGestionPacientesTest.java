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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.Test;

class ServicioGestionPacientesTest {
    private final ServicioGestionPacientes servicio =
            new ServicioGestionPacientes(
                    new RepositorioPacientesMemoria(),
                    Clock.fixed(
                            Instant.parse("2026-12-03T12:00:00Z"),
                            ZoneOffset.UTC));

    @Test
    void permiteAltaModificacionYBajaSinEliminarElHistorial() {
        Paciente creado = servicio.darDeAlta(datos(
                "12345678z", "Ana", "García", LocalDate.of(1990, 4, 12)));

        assertTrue(creado.activo());
        assertEquals("12345678Z", creado.dni());

        Paciente actualizado = servicio.modificar(
                creado.id(),
                datos("12345678Z", "Ana María", "García López",
                        LocalDate.of(1990, 4, 12)));
        assertEquals("Ana María", actualizado.nombre());

        Paciente baja = servicio.darDeBaja(creado.id());
        assertFalse(baja.activo());
        assertFalse(servicio.consultar(creado.id()).activo());
        assertEquals(List.of(baja), servicio.listar());
    }

    @Test
    void validaDniFechaCorreoTelefonoYLongitudes() {
        comprobarError(
                IllegalArgumentException.class,
                "La letra de control del dni no es válida",
                () -> servicio.darDeAlta(datos(
                        "12345678A", "Ana", "García",
                        LocalDate.of(1990, 4, 12))));
        comprobarError(
                IllegalArgumentException.class,
                "fechaNacimiento debe ser una fecha válida y no futura",
                () -> servicio.darDeAlta(datos(
                        "12345678Z", "Ana", "García",
                        LocalDate.of(2026, 12, 4))));
        comprobarError(
                IllegalArgumentException.class,
                "telefono no tiene un formato válido",
                () -> servicio.darDeAlta(new ServicioGestionPacientes.DatosPaciente(
                        "12345678Z", "Ana", "García",
                        LocalDate.of(1990, 4, 12),
                        "123", "persona@example.com", "")));
        comprobarError(
                IllegalArgumentException.class,
                "correo no tiene un formato válido",
                () -> servicio.darDeAlta(new ServicioGestionPacientes.DatosPaciente(
                        "12345678Z", "Ana", "García",
                        LocalDate.of(1990, 4, 12),
                        "+34600123456", "correo-invalido", "")));
        comprobarError(
                IllegalArgumentException.class,
                "nombre supera el límite permitido",
                () -> servicio.darDeAlta(datos(
                        "12345678Z", "A".repeat(101), "García",
                        LocalDate.of(1990, 4, 12))));
        assertTrue(servicio.listar().isEmpty());
    }

    @Test
    void impideDuplicarDniYModificarPacientesDadosDeBaja() {
        Paciente creado = servicio.darDeAlta(datos(
                "12345678Z", "Ana", "García", LocalDate.of(1990, 4, 12)));
        comprobarError(
                IllegalStateException.class,
                "Ya existe un paciente con ese DNI",
                () -> servicio.darDeAlta(datos(
                        "12345678z", "Otra", "Persona",
                        LocalDate.of(1980, 1, 1))));

        servicio.darDeBaja(creado.id());
        comprobarError(
                IllegalStateException.class,
                "No se puede modificar un paciente dado de baja",
                () -> servicio.modificar(
                        creado.id(),
                        datos("12345678Z", "Ana", "García",
                                LocalDate.of(1990, 4, 12))));
        comprobarError(
                IllegalStateException.class,
                "El paciente ya está dado de baja",
                () -> servicio.darDeBaja(creado.id()));
    }

    @Test
    void altasConcurrentesConElMismoDniSoloCreanUnRegistro() throws Exception {
        int participantes = 32;
        ExecutorService ejecutor = Executors.newVirtualThreadPerTaskExecutor();
        CountDownLatch preparados = new CountDownLatch(participantes);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Boolean>> resultados = new ArrayList<>();
        try {
            for (int i = 0; i < participantes; i++) {
                int numero = i;
                resultados.add(ejecutor.submit(() -> {
                    preparados.countDown();
                    if (!salida.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("No se liberó la barrera");
                    }
                    try {
                        servicio.darDeAlta(datos(
                                "12345678Z", "Paciente" + numero, "Prueba",
                                LocalDate.of(1990, 4, 12)));
                        return true;
                    } catch (IllegalStateException conflicto) {
                        return false;
                    }
                }));
            }

            assertTrue(preparados.await(5, TimeUnit.SECONDS));
            salida.countDown();
            long altasCorrectas = 0;
            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(5, TimeUnit.SECONDS)) {
                    altasCorrectas++;
                }
            }
            assertEquals(1, altasCorrectas);
            assertEquals(1, servicio.listar().size());
        } finally {
            salida.countDown();
            ejecutor.shutdownNow();
        }
    }

    @Test
    void rechazaActualizacionesQueUsarianElDniDeOtroPaciente() {
        Paciente primero = servicio.darDeAlta(datos(
                "12345678Z", "Ana", "García", LocalDate.of(1990, 4, 12)));
        Paciente segundo = servicio.darDeAlta(datos(
                "00000000T", "Luis", "Pérez", LocalDate.of(1980, 1, 1)));

        comprobarError(
                IllegalStateException.class,
                "Ya existe un paciente con ese DNI",
                () -> servicio.modificar(
                        segundo.id(),
                        datos("12345678Z", "Luis", "Pérez",
                                LocalDate.of(1980, 1, 1))));
        assertEquals("00000000T", servicio.consultar(segundo.id()).dni());
        assertEquals("12345678Z", servicio.consultar(primero.id()).dni());
    }

    private static <T extends Throwable> void comprobarError(
            Class<T> tipo, String mensaje, Executable operacion) {
        T error = assertThrows(tipo, operacion);
        assertEquals(mensaje, error.getMessage());
    }

    private static ServicioGestionPacientes.DatosPaciente datos(
            String dni, String nombre, String apellidos, LocalDate nacimiento) {
        return new ServicioGestionPacientes.DatosPaciente(
                dni, nombre, apellidos, nacimiento,
                "+34 600 123 456", "persona@example.com", "Calle Mayor 1");
    }
}
