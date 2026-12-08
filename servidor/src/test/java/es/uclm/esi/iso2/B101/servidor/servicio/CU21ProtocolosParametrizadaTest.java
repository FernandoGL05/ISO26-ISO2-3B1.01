package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.Protocolo;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioProtocolosMemoria;
import java.util.NoSuchElementException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Pruebas parametrizadas de diseño de caja negra y caja blanca para CU21 (RF21).
 */
class CU21ProtocolosParametrizadaTest {

    @ParameterizedTest(
            name = "{0}: codigo={1}, tipo={3}, contraste={7} -> {8}")
    @CsvSource(
            nullValues = "NULL",
            value = {
                "CP-CU21-01, P-TAC-TORAX, Protocolo TAC Torax, TP-1, Estudio toracico estandar, Ayunas 4h, Proteccion radiologica, false, OK",
                "CP-CU21-02, '  P-RM-CONTRASTE  ', '  RM Contraste IV  ', TP-2, Estudio con gadolinio, Funcion renal previa, Control alergias, true, OK",
                "CP-CU21-03, NULL, Nombre valido, TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-04, '', Nombre valido, TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-05, '   ', Nombre valido, TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-06, P-VAL, NULL, TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-07, P-VAL, '', TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-08, P-VAL, '   ', TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-09, P-VAL, Nombre valido, NULL, Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-10, P-VAL, Nombre valido, '', Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-11, P-VAL, Nombre valido, '   ', Desc valida, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-12, P-VAL, Nombre valido, TP-INEXISTENTE, Desc valida, Pasos validos, Seguridad valida, false, ERROR_NO_ENCONTRADO",
                "CP-CU21-13, P-VAL, Nombre valido, TP-1, NULL, Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-14, P-VAL, Nombre valido, TP-1, '', Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-15, P-VAL, Nombre valido, TP-1, '   ', Pasos validos, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-16, P-VAL, Nombre valido, TP-1, Desc valida, NULL, Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-17, P-VAL, Nombre valido, TP-1, Desc valida, '', Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-18, P-VAL, Nombre valido, TP-1, Desc valida, '   ', Seguridad valida, false, ERROR_ARGUMENTO",
                "CP-CU21-19, P-VAL, Nombre valido, TP-1, Desc valida, Pasos validos, NULL, false, ERROR_ARGUMENTO",
                "CP-CU21-20, P-VAL, Nombre valido, TP-1, Desc valida, Pasos validos, '   ', false, ERROR_ARGUMENTO",
                "CP-CU21-21, ' prot-existente ', Nombre valido, TP-1, Desc valida, Pasos validos, Seguridad valida, false, ERROR_CONFLICTO"
            })
    void ejecutaCasosDisenadosParaCrearProtocolo(
            String caso,
            String codigo,
            String nombre,
            String tipoPruebaId,
            String descripcion,
            String pasosPreparacion,
            String requisitosSeguridad,
            boolean usoContraste,
            String resultadoEsperado) {
        ServicioProtocolos servicio = new ServicioProtocolos(
                new RepositorioProtocolosMemoria(),
                id -> !"TP-INEXISTENTE".equals(id));
        servicio.crearProtocolo(
                "PROT-EXISTENTE",
                "Protocolo Base",
                "TP-BASE",
                "Descripcion base",
                "Pasos base",
                "Seguridad base",
                false);

        switch (resultadoEsperado) {
            case "OK" -> {
                Protocolo creado = servicio.crearProtocolo(
                        codigo,
                        nombre,
                        tipoPruebaId,
                        descripcion,
                        pasosPreparacion,
                        requisitosSeguridad,
                        usoContraste);
                assertEquals(1, creado.getVersion(), caso + " debe iniciarse en version 1");
                assertTrue(creado.isActivo(), caso + " debe quedar activo");
                assertEquals(codigo.trim(), creado.getCodigo());
                assertEquals(nombre.trim(), creado.getNombre());
                assertEquals(usoContraste, creado.isUsoContraste());
            }
            case "ERROR_ARGUMENTO" -> assertThrows(
                    IllegalArgumentException.class,
                    () -> servicio.crearProtocolo(
                            codigo,
                            nombre,
                            tipoPruebaId,
                            descripcion,
                            pasosPreparacion,
                            requisitosSeguridad,
                            usoContraste),
                    caso);
            case "ERROR_NO_ENCONTRADO" -> assertThrows(
                    NoSuchElementException.class,
                    () -> servicio.crearProtocolo(
                            codigo,
                            nombre,
                            tipoPruebaId,
                            descripcion,
                            pasosPreparacion,
                            requisitosSeguridad,
                            usoContraste),
                    caso);
            case "ERROR_CONFLICTO" -> assertThrows(
                    IllegalStateException.class,
                    () -> servicio.crearProtocolo(
                            codigo,
                            nombre,
                            tipoPruebaId,
                            descripcion,
                            pasosPreparacion,
                            requisitosSeguridad,
                            usoContraste),
                    caso);
            default -> throw new IllegalArgumentException("Resultado esperado no soportado: " + resultadoEsperado);
        }
    }

    @ParameterizedTest(name = "{0}: version={1} -> {2}")
    @CsvSource({
        "CP-CU21-22, -1, ERROR_ARGUMENTO",
        "CP-CU21-23, 0, ERROR_ARGUMENTO",
        "CP-CU21-24, 1, OK",
        "CP-CU21-25, 2, OK",
        "CP-CU21-26, 10, OK"
    })
    void validaLimitesDeVersionDeProtocolo(String caso, int version, String resultadoEsperado) {
        if ("OK".equals(resultadoEsperado)) {
            Protocolo protocolo = new Protocolo(
                    "PROT-V",
                    "P-V",
                    "Protocolo Versionado",
                    "TP-1",
                    "Desc",
                    "Pasos",
                    "Seguridad",
                    false,
                    version,
                    true);
            assertEquals(version, protocolo.getVersion(), caso);
        } else {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new Protocolo(
                            "PROT-V",
                            "P-V",
                            "Protocolo Versionado",
                            "TP-1",
                            "Desc",
                            "Pasos",
                            "Seguridad",
                            false,
                            version,
                            true),
                    caso);
        }
    }
}
