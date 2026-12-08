package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoPrueba;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioTiposPruebaMemoria;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de diseño de caja negra y caja blanca para CU20 (RF20).
 */
class CU20TiposPruebaParametrizadaTest {

    @ParameterizedTest(
            name = "{0}: nombre={1}, dur={5}, contraste={7}, consent={8}, prio={10} -> {12}")
    @CsvSource(
            nullValues = "NULL",
            value = {
                "CP-CU20-01, TAC Toracico, TAC, Tomografo-1, Sala-2, 30, Ayunas 4h, false, false, Proteccion radiologica, ORDINARIA, false, OK",
                "CP-CU20-02, RM Abdominal Contraste, RM, Resonancia-3T, Sala-RM1, 1, Ayunas 6h, true, true, Control metalico, PREFERENTE, true, OK",
                "CP-CU20-03, Eco Doppler, ECO, Ecografo-A, Sala-Eco1, 2, Vejiga llena, false, true, Gel esteril, URGENTE, false, OK",
                "CP-CU20-04, Estudio Largo Limite Inf, RM, Resonancia-1, Sala-RM2, 1439, Sin preparacion, false, false, Supervision continua, ORDINARIA, true, OK",
                "CP-CU20-05, Estudio Jornada Max, RM, Resonancia-1, Sala-RM2, 1440,   Ayunas   , true, true, Control renal, URGENTE, false, OK",
                "CP-CU20-06, NULL, TAC, Tomografo-1, Sala-2, 30, Ayunas 4h, false, false, Proteccion, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-07, '', TAC, Tomografo-1, Sala-2, 30, Ayunas 4h, false, false, Proteccion, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-08, '   ', TAC, Tomografo-1, Sala-2, 30, Ayunas 4h, false, false, Proteccion, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-09, Rx Simple, NULL, Equipo-RX, Sala-1, 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-10, Rx Simple, '', Equipo-RX, Sala-1, 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-11, Rx Simple, '   ', Equipo-RX, Sala-1, 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-12, Rx Simple, RX, NULL, Sala-1, 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-13, Rx Simple, RX, '', Sala-1, 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-14, Rx Simple, RX, Equipo-RX, NULL, 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-15, Rx Simple, RX, Equipo-RX, '', 15, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-16, Rx Simple, RX, Equipo-RX, Sala-1, 0, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-17, Rx Simple, RX, Equipo-RX, Sala-1, 1441, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-18, Rx Simple, RX, Equipo-RX, Sala-1, -5, Ninguna, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-19, Rx Simple, RX, Equipo-RX, Sala-1, 15, NULL, false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-20, Rx Simple, RX, Equipo-RX, Sala-1, 15, '', false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-21, Rx Simple, RX, Equipo-RX, Sala-1, 15, '   ', false, false, Dosimetria, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-22, TAC Contraste Sin Consent, TAC, Tomografo-1, Sala-2, 30, Ayunas 4h, true, false, Proteccion, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-23, Rx Simple, RX, Equipo-RX, Sala-1, 15, Ninguna, false, false, NULL, ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-24, Rx Simple, RX, Equipo-RX, Sala-1, 15, Ninguna, false, false, '   ', ORDINARIA, false, ERROR_ARGUMENTO",
                "CP-CU20-25, Rx Simple, RX, Equipo-RX, Sala-1, 15, Ninguna, false, false, Dosimetria, NULL, false, ERROR_NULO",
                "CP-CU20-26, ' rm craneal ', RM, Resonancia-1, Sala-RM1, 45, Ninguna, false, false, Metal, ORDINARIA, false, ERROR_CONFLICTO"
            })
    void ejecutaCasosDisenadosParaConfigurarTipoPrueba(
            String caso,
            String nombre,
            String modalidad,
            String equipoRequerido,
            String salaRequerida,
            int duracionEstimadaMinutos,
            String preparacionPrevia,
            boolean requiereContraste,
            boolean requiereConsentimientoInformado,
            String requisitosSeguridad,
            PrioridadPrueba prioridad,
            boolean admiteSeguimientoPeriodico,
            String resultadoEsperado) {
        ServicioTiposPrueba servicio = new ServicioTiposPrueba(new RepositorioTiposPruebaMemoria());
        servicio.crearTipoPrueba(
                "RM Craneal",
                "RM",
                "Resonancia-Base",
                "Sala-Base",
                40,
                "Sin metal",
                false,
                false,
                "Seguridad RM",
                PrioridadPrueba.ORDINARIA,
                false);

        switch (resultadoEsperado) {
            case "OK" -> {
                TipoPrueba creado = servicio.crearTipoPrueba(
                        nombre,
                        modalidad,
                        equipoRequerido,
                        salaRequerida,
                        duracionEstimadaMinutos,
                        preparacionPrevia,
                        requiereContraste,
                        requiereConsentimientoInformado,
                        requisitosSeguridad,
                        prioridad,
                        admiteSeguimientoPeriodico);
                assertTrue(creado.isActivo(), caso + " debe quedar activo");
                assertEquals(nombre.trim(), creado.getNombre());
                assertEquals(duracionEstimadaMinutos, creado.getDuracionEstimadaMinutos());
                assertEquals(prioridad, creado.getPrioridad());
                assertEquals(preparacionPrevia.trim(), creado.getPreparacionPrevia());
            }
            case "ERROR_ARGUMENTO" -> assertThrows(
                    IllegalArgumentException.class,
                    () -> servicio.crearTipoPrueba(
                            nombre,
                            modalidad,
                            equipoRequerido,
                            salaRequerida,
                            duracionEstimadaMinutos,
                            preparacionPrevia,
                            requiereContraste,
                            requiereConsentimientoInformado,
                            requisitosSeguridad,
                            prioridad,
                            admiteSeguimientoPeriodico),
                    caso);
            case "ERROR_NULO" -> assertThrows(
                    NullPointerException.class,
                    () -> servicio.crearTipoPrueba(
                            nombre,
                            modalidad,
                            equipoRequerido,
                            salaRequerida,
                            duracionEstimadaMinutos,
                            preparacionPrevia,
                            requiereContraste,
                            requiereConsentimientoInformado,
                            requisitosSeguridad,
                            prioridad,
                            admiteSeguimientoPeriodico),
                    caso);
            case "ERROR_CONFLICTO" -> assertThrows(
                    IllegalStateException.class,
                    () -> servicio.crearTipoPrueba(
                            nombre,
                            modalidad,
                            equipoRequerido,
                            salaRequerida,
                            duracionEstimadaMinutos,
                            preparacionPrevia,
                            requiereContraste,
                            requiereConsentimientoInformado,
                            requisitosSeguridad,
                            prioridad,
                            admiteSeguimientoPeriodico),
                    caso);
            default -> throw new IllegalArgumentException("Resultado esperado no soportado: " + resultadoEsperado);
        }
    }
}
