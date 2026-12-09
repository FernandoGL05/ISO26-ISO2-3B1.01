package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import es.uclm.esi.iso2.B101.servidor.api.JsonPoliticasCitacion;
import es.uclm.esi.iso2.B101.servidor.dominio.EntradaListaEspera;
import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioListaEsperaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPoliticasCitacionMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CU23PoliticasCitacionParametrizadaTest {

    private static final Clock RELOJ = Clock.fixed(
            Instant.parse("2026-12-09T09:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime FECHA_CITA =
            LocalDateTime.of(2026, 12, 10, 10, 0);
    private static final List<PrioridadPrueba> ORDEN_DEFECTO = List.of(
            PrioridadPrueba.URGENTE,
            PrioridadPrueba.PREFERENTE,
            PrioridadPrueba.ORDINARIA);

    @ParameterizedTest(name = "{0}: {1} -> {4}")
    @CsvSource(
            nullValues = "NULL",
            value = {
                "CP-CU23-01, DEFAULT, URGENTE|PREFERENTE|ORDINARIA, URGENTE, OK",
                "CP-CU23-02, '[\"URGENTE\",\"PREFERENTE\",\"ORDINARIA\"]', URGENTE|PREFERENTE|ORDINARIA, URGENTE, OK",
                "CP-CU23-03, '[\"URGENTE\",\"ORDINARIA\",\"PREFERENTE\"]', URGENTE|ORDINARIA|PREFERENTE, URGENTE, OK",
                "CP-CU23-04, '[\"PREFERENTE\",\"URGENTE\",\"ORDINARIA\"]', PREFERENTE|URGENTE|ORDINARIA, PREFERENTE, OK",
                "CP-CU23-05, '[\"PREFERENTE\",\"ORDINARIA\",\"URGENTE\"]', PREFERENTE|ORDINARIA|URGENTE, PREFERENTE, OK",
                "CP-CU23-06, '[\"ORDINARIA\",\"URGENTE\",\"PREFERENTE\"]', ORDINARIA|URGENTE|PREFERENTE, ORDINARIA, OK",
                "CP-CU23-07, '[\"ORDINARIA\",\"PREFERENTE\",\"URGENTE\"]', ORDINARIA|PREFERENTE|URGENTE, ORDINARIA, OK",
                "CP-CU23-08, EMPATE, URGENTE|PREFERENTE|ORDINARIA, urgente-antigua, OK",
                "CP-CU23-09, 'null', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-10, '[]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-11, '[\"URGENTE\",\"PREFERENTE\"]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-12, '[\"URGENTE\",\"URGENTE\",\"ORDINARIA\"]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-13, '[\"URGENTE\",\"CRITICA\",\"ORDINARIA\"]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-14, '[\"URGENTE\",null,\"ORDINARIA\"]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-15, '[\"URGENTE\",\"\",\"ORDINARIA\"]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO",
                "CP-CU23-16, '[\"URGENTE\",\"   \",\"ORDINARIA\"]', URGENTE|PREFERENTE|ORDINARIA, -, ERROR_ARGUMENTO"
            })
    void ejecutaCasosDeConfiguracionYSeleccion(
            String caso,
            String entrada,
            String ordenEsperado,
            String seleccionEsperada,
            String resultadoEsperado) {
        RepositorioPoliticasCitacionMemoria repositorioPoliticas =
                new RepositorioPoliticasCitacionMemoria();
        ServicioPoliticasCitacion servicio =
                new ServicioPoliticasCitacion(repositorioPoliticas);
        RepositorioListaEsperaMemoria lista =
                new RepositorioListaEsperaMemoria(repositorioPoliticas);

        cargarEntradas(lista, caso);

        if ("ERROR_ARGUMENTO".equals(resultadoEsperado)) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> servicio.actualizarOrden(
                            JsonPoliticasCitacion.parsearOrden(entrada)),
                    caso);
            assertEquals(
                    ORDEN_DEFECTO,
                    servicio.consultarOrden(),
                    caso + ": la configuración no debe cambiar");
            return;
        }

        if (!"DEFAULT".equals(entrada) && !"EMPATE".equals(entrada)) {
            servicio.actualizarOrden(
                    JsonPoliticasCitacion.parsearOrden(entrada));
        }

        assertEquals(
                separarOrden(ordenEsperado),
                nombres(servicio.consultarOrden()),
                caso);

        EntradaListaEspera seleccionada = asignarSiguiente(lista);
        if ("CP-CU23-08".equals(caso)) {
            assertEquals(seleccionEsperada, seleccionada.getId(), caso);
        } else {
            assertEquals(
                    seleccionEsperada,
                    seleccionada.getPrioridad().name(),
                    caso);
        }
    }

    private static void cargarEntradas(
            RepositorioListaEsperaMemoria lista,
            String caso) {
        if ("CP-CU23-08".equals(caso)) {
            guardar(lista, "urgente-antigua", PrioridadPrueba.URGENTE, 1);
            guardar(lista, "urgente-reciente", PrioridadPrueba.URGENTE, 2);
        } else {
            guardar(lista, "urgente", PrioridadPrueba.URGENTE, 1);
        }

        guardar(lista, "preferente", PrioridadPrueba.PREFERENTE, 3);
        guardar(lista, "ordinaria", PrioridadPrueba.ORDINARIA, 4);
    }

    private static void guardar(
            RepositorioListaEsperaMemoria lista,
            String id,
            PrioridadPrueba prioridad,
            int dia) {
        lista.guardar(new EntradaListaEspera(
                id,
                "paciente-" + id,
                "medico-1",
                "TAC",
                prioridad,
                LocalDateTime.of(2026, 12, dia, 9, 0)));
    }

    private static EntradaListaEspera asignarSiguiente(
            RepositorioListaEsperaMemoria lista) {
        return new ServicioAsignacionListaEspera(
                lista, new RepositorioCitasMemoria(), RELOJ)
                .asignarSiguiente(
                        "medico-1", "TAC", FECHA_CITA, 30)
                .entrada();
    }

    private static List<String> nombres(List<PrioridadPrueba> orden) {
        return orden.stream().map(Enum::name).toList();
    }

    private static List<String> separarOrden(String orden) {
        return Arrays.asList(orden.split("\\|"));
    }
}
