# CU21 — Diseño de pruebas (RF21: Configurar protocolos)

Diseño formal de pruebas de caja negra y caja blanca para la configuración de protocolos (`ServicioProtocolos.crearProtocolo` y límites de `Protocolo`), implementado en [`CU21ProtocolosParametrizadaTest.java`](../../servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU21ProtocolosParametrizadaTest.java).

---

## a. Valores de prueba

| Parámetro | Clases de equivalencia y límites | Valores seleccionados (técnica) |
| --- | --- | --- |
| `codigo` | Válida: texto no vacío y único (case-insensitive)<br>Inválida: nulo / vacío / espacios / duplicado | `"P-TAC-TORAX"` (CE), `"  P-RM-CONTRASTE  "` (CE trim); `NULL`, `""`, `"   "` (CE-error); `" prot-existente "` (CE-error duplicado) |
| `nombre` | Válida: texto no vacío<br>Inválida: nulo / vacío / espacios | `"Protocolo TAC Torax"`, `"  RM Contraste IV  "` (CE); `NULL`, `""`, `"   "` (CE-error) |
| `tipoPruebaId` | Válida: texto no vacío de tipo de prueba existente<br>Inválida: nulo / vacío / espacios / inexistente | `"TP-1"`, `"TP-2"` (CE); `NULL`, `""`, `"   "` (CE-error); `"TP-INEXISTENTE"` (CE-error recurso inexistente) |
| `descripcion` | Válida: texto no vacío<br>Inválida: nulo / vacío / espacios | `"Estudio toracico estandar"` (CE); `NULL`, `""`, `"   "` (CE-error) |
| `pasosPreparacion` | Válida: texto no vacío<br>Inválida: nulo / vacío / espacios | `"Ayunas 4h"` (CE); `NULL`, `""`, `"   "` (CE-error) |
| `requisitosSeguridad` | Válida: texto no vacío<br>Inválida: nulo / espacios | `"Proteccion radiologica"` (CE); `NULL`, `"   "` (CE-error) |
| `usoContraste` | Válida: booleano | `false` (CE), `true` (CE) |
| `version` (`Protocolo`) | Válida: entero `>= 1`<br>Inválida: entero `< 1` | `1` (VL), `2` (VL), `10` (CE); `0` (VL), `-1` (CE-error) |

---

## b. Combinación

Se utiliza **Each-Use** para las entradas válidas (`CP-CU21-01` y `CP-CU21-02`), cubriendo ambos valores de `usoContraste`, múltiples `tipoPruebaId` válidos y normalización de espacios mediante `trim()`, además de los valores límite de `version >= 1` (`CP-CU21-22` a `CP-CU21-26`).

Los valores **no válidos** (`CP-CU21-03` a `CP-CU21-21`, `CP-CU21-22` y `CP-CU21-23`) se prueban **de uno en uno** con el resto de parámetros válidos.

---

## c. Tabla de casos

*(Precondición en `ServicioProtocolos`: existe protocolo con código `"PROT-EXISTENTE"` y el tipo `"TP-INEXISTENTE"` no existe en catálogo.)*

| Caso | `codigo` | `nombre` | `tipoPruebaId` | `descripcion` | `pasosPreparacion` | `requisitosSeguridad` | `usoContraste` | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `CP-CU21-01` | `P-TAC-TORAX` | `Protocolo TAC Torax` | `TP-1` | `Estudio toracico estandar` | `Ayunas 4h` | `Proteccion radiologica` | `false` | `OK` (`version=1`) |
| `CP-CU21-02` | `'  P-RM-CONTRASTE  '` | `'  RM Contraste IV  '` | `TP-2` | `Estudio con gadolinio` | `Funcion renal previa` | `Control alergias` | `true` | `OK` (`version=1`) |
| `CP-CU21-03` | `NULL` | `Nombre valido` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-04` | `""` | `Nombre valido` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-05` | `"   "` | `Nombre valido` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-06` | `P-VAL` | `NULL` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-07` | `P-VAL` | `""` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-08` | `P-VAL` | `"   "` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-09` | `P-VAL` | `Nombre valido` | `NULL` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-10` | `P-VAL` | `Nombre valido` | `""` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-11` | `P-VAL` | `Nombre valido` | `"   "` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-12` | `P-VAL` | `Nombre valido` | `TP-INEXISTENTE` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_NO_ENCONTRADO` |
| `CP-CU21-13` | `P-VAL` | `Nombre valido` | `TP-1` | `NULL` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-14` | `P-VAL` | `Nombre valido` | `TP-1` | `""` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-15` | `P-VAL` | `Nombre valido` | `TP-1` | `"   "` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-16` | `P-VAL` | `Nombre valido` | `TP-1` | `Desc valida` | `NULL` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-17` | `P-VAL` | `Nombre valido` | `TP-1` | `Desc valida` | `""` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-18` | `P-VAL` | `Nombre valido` | `TP-1` | `Desc valida` | `"   "` | `Seguridad valida` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-19` | `P-VAL` | `Nombre valido` | `TP-1` | `Desc valida` | `Pasos validos` | `NULL` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-20` | `P-VAL` | `Nombre valido` | `TP-1` | `Desc valida` | `Pasos validos` | `"   "` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU21-21` | `" prot-existente "` | `Nombre valido` | `TP-1` | `Desc valida` | `Pasos validos` | `Seguridad valida` | `false` | `ERROR_CONFLICTO` |

Casos de límites de versión sobre `Protocolo`:

| Caso | `version` | Resultado esperado |
| --- | --- | --- |
| `CP-CU21-22` | `-1` | `ERROR_ARGUMENTO` |
| `CP-CU21-23` | `0` | `ERROR_ARGUMENTO` |
| `CP-CU21-24` | `1` | `OK` |
| `CP-CU21-25` | `2` | `OK` |
| `CP-CU21-26` | `10` | `OK` |

---

## d. Caja blanca

| Clase / Método | Condición (`if` / decisión) | Caso que la hace verdadera (`true`) | Caso que la hace falsa (`false`) |
| --- | --- | --- | --- |
| `ServicioProtocolos.validarTipoPruebaExiste` | `tipoPruebaId == null \|\| tipoPruebaId.isBlank()` | `CP-CU21-09`, `CP-CU21-10`, `CP-CU21-11` | `CP-CU21-01` |
| `ServicioProtocolos.validarTipoPruebaExiste` | `!existeTipoPrueba.test(tipoPruebaId.trim())` | `CP-CU21-12` | `CP-CU21-01` |
| `ServicioProtocolos.validarCodigoUnico` | `codigo == null \|\| codigo.isBlank()` | `CP-CU21-03`, `CP-CU21-04`, `CP-CU21-05` | `CP-CU21-01` |
| `ServicioProtocolos.validarCodigoUnico` | Colisión por código existente y distinto `id` | `CP-CU21-21` | `CP-CU21-01` |
| `Protocolo.validarTexto` | `valor == null \|\| valor.isBlank()` | `CP-CU21-06`, `CP-CU21-13`, `CP-CU21-16`, `CP-CU21-19` | `CP-CU21-01` |
| `Protocolo.<init>` | `version < 1` | `CP-CU21-22`, `CP-CU21-23` | `CP-CU21-24`, `CP-CU21-25` |

---

## e. Ejecución

- **Fecha:** 2026-12-11
- **Rama / Commit verificado:** `feature/CU21-configurar-protocolos` (sincronizada con `origin/develop` `e0752c4`)
- **Comando:** `mvn -B clean verify`
- **Resultado:** `BUILD SUCCESS`
  - `servidor` (`1.5.0`): `Tests run: 799, Failures: 0, Errors: 0, Skipped: 0` (`26` casos parametrizados en `CU21ProtocolosParametrizadaTest`); JaCoCo (`234` clases): `All coverage checks have been met.`
  - `cliente` (`1.5.0`): `Tests run: 158, Failures: 0, Errors: 0, Skipped: 0` (incluye integración real con catálogo `CU20` en `ProtocolosIntegracionTest`); JaCoCo (`60` clases): `All coverage checks have been met.`
