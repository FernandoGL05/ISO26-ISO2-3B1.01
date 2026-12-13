# Diseño de pruebas · CU04 Consultar historial de pruebas realizadas

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU04 · RF04 (consultar historial de pruebas realizadas) |
| Iteración | IT7 (regularización retrospectiva en IT10, rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`) |
| Módulo y nivel | servidor · unitario y servicio |
| Responsable | Javier Herreros Pinilla (regularización retrospectiva de equipo) |
| Versión base | servidor y cliente 1.7.0 |
| Clase JUnit parametrizada | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU04HistorialPruebasParametrizadaTest.java` |

## a. Valores de prueba

Abreviaturas de técnica: **CE** (clases de equivalencia), **VL** (valores límite), **CE-error** (conjetura de errores).

| Parámetro / condición | Clase / situación | Válida / Inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `id` | Identificador obligatorio | Válida | `"PRU-1"` | CE |
| `id` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `pacienteId` | Paciente con pruebas o sin pruebas | Válida | `"paciente-1"`, `"paciente-sin-pruebas"` | CE / VL |
| `pacienteId` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `tipoPrueba` | Nombre o código de prueba | Válida | `"TAC"` | CE |
| `tipoPrueba` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `fechaHoraRealizacion` | Fecha y hora válidas | Válida | `2026-12-10T10:00` | CE |
| `fechaHoraRealizacion` | Nula | Inválida (`IllegalArgumentException`) | `null` | CE |
| `solicitudId` | Opcional (`null` o identificador válido) | Válida | `null`, `"SOL-1"` | CE |
| `solicitudId` | Cadena vacía o espacios | Inválida (`IllegalArgumentException`) | `""`, `"   "` | CE-error |
| `usuarioId` (`consultarHistorial`) | Identificador de usuario autenticado | Válida | `"USR-001"` | CE |
| `usuarioId` (`consultarHistorial`) | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |

## b. Combinación

Se aplica **each-use** para casos válidos (registro con y sin `solicitudId`, consulta ordenada de paciente con 2 pruebas y consulta vacía) y **error único por caso** para los valores inválidos.

## c. Tabla de casos

| Caso | Operación | Param 1 | Param 2 | Param 3 | Param 4 | Param 5 | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `CP-CU04-01` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `OK` |
| `CP-CU04-02` | `registrarPruebaRealizada` | `"PRU-11"` | `"paciente-1"` | `"ECO"` | `2026-12-10T11:00` | `null` | `OK` |
| `CP-CU04-03` | `registrarPruebaRealizada` | `null` | `"paciente-1"` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-04` | `registrarPruebaRealizada` | `""` | `"paciente-1"` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-05` | `registrarPruebaRealizada` | `"   "` | `"paciente-1"` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-06` | `registrarPruebaRealizada` | `"PRU-10"` | `null` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-07` | `registrarPruebaRealizada` | `"PRU-10"` | `""` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-08` | `registrarPruebaRealizada` | `"PRU-10"` | `"   "` | `"TAC"` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-09` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `null` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-10` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `""` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-11` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `"   "` | `2026-12-10T10:00` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-12` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `"TAC"` | `null` | `"SOL-1"` | `ERROR_ARGUMENTO` |
| `CP-CU04-13` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `"TAC"` | `2026-12-10T10:00` | `""` | `ERROR_ARGUMENTO` |
| `CP-CU04-14` | `registrarPruebaRealizada` | `"PRU-10"` | `"paciente-1"` | `"TAC"` | `2026-12-10T10:00` | `"   "` | `ERROR_ARGUMENTO` |
| `CP-CU04-15` | `consultarHistorial(p, u)` | `"paciente-1"` | `"USR-001"` | — | — | — | `OK` (`2` pruebas ordenadas, audita) |
| `CP-CU04-16` | `consultarHistorial(p, u)` | `"paciente-vacio"` | `"USR-009"` | — | — | — | `OK` (`0` pruebas, audita) |
| `CP-CU04-17` | `consultarHistorial(p, u)` | `null` | `"USR-001"` | — | — | — | `ERROR_ARGUMENTO` |
| `CP-CU04-18` | `consultarHistorial(p, u)` | `""` | `"USR-001"` | — | — | — | `ERROR_ARGUMENTO` |
| `CP-CU04-19` | `consultarHistorial(p, u)` | `"   "` | `"USR-001"` | — | — | — | `ERROR_ARGUMENTO` |
| `CP-CU04-20` | `consultarHistorial(p, u)` | `"paciente-1"` | `null` | — | — | — | `ERROR_ARGUMENTO` |
| `CP-CU04-21` | `consultarHistorial(p, u)` | `"paciente-1"` | `""` | — | — | — | `ERROR_ARGUMENTO` |
| `CP-CU04-22` | `consultarHistorial(p, u)` | `"paciente-1"` | `"   "` | — | — | — | `ERROR_ARGUMENTO` |

## d. Caja blanca

| Método | Condición / rama | Caso Verdadero | Caso Falso |
| --- | --- | --- | --- |
| `PruebaRealizada.validarObligatorio` | `if (valor == null \|\| valor.isBlank())` | `CP-CU04-03..11` | `CP-CU04-01` |
| `PruebaRealizada.<init>` | `if (fechaHoraRealizacion == null)` | `CP-CU04-12` | `CP-CU04-01` |
| `PruebaRealizada.<init>` | `if (solicitudId != null && solicitudId.isBlank())` | `CP-CU04-13`, `CP-CU04-14` | `CP-CU04-01`, `CP-CU04-02` |
| `ServicioHistorialPruebas.consultarHistorial(p)` | `if (pacienteId == null \|\| pacienteId.isBlank())` | `CP-CU04-17..19` | `CP-CU04-15`, `CP-CU04-16` |
| `ServicioHistorialPruebas.consultarHistorial(p, u)` | `if (usuarioId == null \|\| usuarioId.isBlank())` | `CP-CU04-20..22` | `CP-CU04-15`, `CP-CU04-16` |

## e. Ejecución

- **Fecha:** `13/12/2026` · **Rama:** `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`
- **Comando:** `mvn -B clean verify` → `BUILD SUCCESS` (`1604` pruebas totales, `0` fallos, `0` errores, `0` omisiones)
- **`servidor` (`1.7.0`):** `Tests run: 1398, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`86,28 %` líneas)
- **`cliente` (`1.7.0`):** `Tests run: 206, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`82,57 %` líneas)
