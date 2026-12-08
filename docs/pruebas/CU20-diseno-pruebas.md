# CU20 — Diseño de pruebas (RF20: Configurar tipos de prueba)

Diseño formal de pruebas de caja negra y caja blanca para la operación principal de configuración de tipos de prueba (`ServicioTiposPrueba.crearTipoPrueba` / `TipoPrueba`), implementado en [`CU20TiposPruebaParametrizadaTest.java`](../../servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU20TiposPruebaParametrizadaTest.java).

---

## a. Valores de prueba

| Parámetro | Clases de equivalencia y límites | Valores seleccionados (técnica) |
| --- | --- | --- |
| `nombre` | Válida: texto no vacío y no duplicado (case-insensitive)<br>Inválida: nulo / vacío / espacios / duplicado | `"TAC Toracico"` (CE), `"  Ayunas  "` → recorte trim (CE), `NULL` (CE-error), `""` (CE-error), `"   "` (CE-error), `" rm craneal "` (CE-error duplicado) |
| `modalidad` | Válida: texto no vacío<br>Inválida: nulo / vacío / espacios | `"TAC"`, `"RM"`, `"ECO"` (CE); `NULL`, `""`, `"   "` (CE-error) |
| `equipoRequerido` | Válida: texto no vacío<br>Inválida: nulo / vacío | `"Tomografo-1"`, `"Resonancia-3T"` (CE); `NULL`, `""` (CE-error) |
| `salaRequerida` | Válida: texto no vacío<br>Inválida: nulo / vacío | `"Sala-2"`, `"Sala-RM1"` (CE); `NULL`, `""` (CE-error) |
| `duracionEstimadaMinutos` | Válida: entero en `[1, 1440]`<br>Inválida: `<= 0` o `> 1440` | `1` (VL), `2` (VL), `30` (CE), `1439` (VL), `1440` (VL); `0` (VL), `1441` (VL), `-5` (CE-error) |
| `preparacionPrevia` | Válida: texto no vacío<br>Inválida: nulo / vacío / espacios | `"Ayunas 4h"`, `"   Ayunas   "` (CE); `NULL`, `""`, `"   "` (CE-error) |
| `requiereContraste` + `requiereConsentimientoInformado` | Válida: `(false, false)`, `(false, true)`, `(true, true)`<br>Inválida: `(true, false)` (regla clínica RF20) | `(false, false)` (CE), `(false, true)` (CE), `(true, true)` (CE); `(true, false)` (CE-error) |
| `requisitosSeguridad` | Válida: texto no vacío<br>Inválida: nulo / espacios | `"Proteccion radiologica"` (CE); `NULL`, `"   "` (CE-error) |
| `prioridad` | Válida: `PrioridadPrueba` no nula<br>Inválida: nula | `ORDINARIA`, `PREFERENTE`, `URGENTE` (CE); `NULL` (CE-error) |
| `admiteSeguimientoPeriodico` | Válida: booleano | `false` (CE), `true` (CE) |

---

## b. Combinación

Se aplica **Each-Use + Valores Límite (VL)** para las combinaciones válidas (`CP-CU20-01` a `CP-CU20-05`), asegurando que todos los valores de enumerados (`ORDINARIA`, `PREFERENTE`, `URGENTE`), combinaciones lógicas válidas de contraste/consentimiento y extremos del intervalo `[1, 1440]` (`1`, `2`, `1439`, `1440`) queden cubiertos sin explosión combinatoria innecesaria.

Los valores **no válidos** (`CP-CU20-06` a `CP-CU20-26`) se prueban **de uno en uno**, manteniendo el resto de parámetros en clases válidas para aislar exactamente qué regla o validación provoca el rechazo.

---

## c. Tabla de casos

*(Precondición en `ServicioTiposPrueba`: existe un tipo previo `"RM Craneal"` para probar unicidad.)*

| Caso | `nombre` | `modalidad` | `equipoRequerido` | `salaRequerida` | `duracion` | `preparacionPrevia` | `contraste` | `consentimiento` | `seguridad` | `prioridad` | `seguim.` | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `CP-CU20-01` | `TAC Toracico` | `TAC` | `Tomografo-1` | `Sala-2` | `30` | `Ayunas 4h` | `false` | `false` | `Proteccion radiologica` | `ORDINARIA` | `false` | `OK` |
| `CP-CU20-02` | `RM Abdominal Contraste` | `RM` | `Resonancia-3T` | `Sala-RM1` | `1` | `Ayunas 6h` | `true` | `true` | `Control metalico` | `PREFERENTE` | `true` | `OK` |
| `CP-CU20-03` | `Eco Doppler` | `ECO` | `Ecografo-A` | `Sala-Eco1` | `2` | `Vejiga llena` | `false` | `true` | `Gel esteril` | `URGENTE` | `false` | `OK` |
| `CP-CU20-04` | `Estudio Largo Limite Inf` | `RM` | `Resonancia-1` | `Sala-RM2` | `1439` | `Sin preparacion` | `false` | `false` | `Supervision continua` | `ORDINARIA` | `true` | `OK` |
| `CP-CU20-05` | `Estudio Jornada Max` | `RM` | `Resonancia-1` | `Sala-RM2` | `1440` | `'   Ayunas   '` | `true` | `true` | `Control renal` | `URGENTE` | `false` | `OK` |
| `CP-CU20-06` | `NULL` | `TAC` | `Tomografo-1` | `Sala-2` | `30` | `Ayunas 4h` | `false` | `false` | `Proteccion` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-07` | `""` | `TAC` | `Tomografo-1` | `Sala-2` | `30` | `Ayunas 4h` | `false` | `false` | `Proteccion` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-08` | `"   "` | `TAC` | `Tomografo-1` | `Sala-2` | `30` | `Ayunas 4h` | `false` | `false` | `Proteccion` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-09` | `Rx Simple` | `NULL` | `Equipo-RX` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-10` | `Rx Simple` | `""` | `Equipo-RX` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-11` | `Rx Simple` | `"   "` | `Equipo-RX` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-12` | `Rx Simple` | `RX` | `NULL` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-13` | `Rx Simple` | `RX` | `""` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-14` | `Rx Simple` | `RX` | `Equipo-RX` | `NULL` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-15` | `Rx Simple` | `RX` | `Equipo-RX` | `""` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-16` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `0` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-17` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `1441` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-18` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `-5` | `Ninguna` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-19` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `15` | `NULL` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-20` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `15` | `""` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-21` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `15` | `"   "` | `false` | `false` | `Dosimetria` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-22` | `TAC Contraste Sin Consent` | `TAC` | `Tomografo-1` | `Sala-2` | `30` | `Ayunas 4h` | `true` | `false` | `Proteccion` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-23` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `NULL` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-24` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `"   "` | `ORDINARIA` | `false` | `ERROR_ARGUMENTO` |
| `CP-CU20-25` | `Rx Simple` | `RX` | `Equipo-RX` | `Sala-1` | `15` | `Ninguna` | `false` | `false` | `Dosimetria` | `NULL` | `false` | `ERROR_NULO` |
| `CP-CU20-26` | `" rm craneal "` | `RM` | `Resonancia-1` | `Sala-RM1` | `45` | `Ninguna` | `false` | `false` | `Metal` | `ORDINARIA` | `false` | `ERROR_CONFLICTO` |

---

## d. Caja blanca

Condiciones y decisiones en `TipoPrueba` y `ServicioTiposPrueba`:

| Clase / Método | Condición (`if` / decisión) | Caso que la hace verdadera (`true`) | Caso que la hace falsa (`false`) |
| --- | --- | --- | --- |
| `TipoPrueba.validarTexto` | `valor == null \|\| valor.isBlank()` | `CP-CU20-09`, `CP-CU20-10`, `CP-CU20-11` | `CP-CU20-01` |
| `TipoPrueba.<init>` | `duracionEstimadaMinutos <= 0` (rama izquierda del `\|\|`) | `CP-CU20-16` (`0`), `CP-CU20-18` (`-5`) | `CP-CU20-02` (`1`), `CP-CU20-05` (`1440`) |
| `TipoPrueba.<init>` | `duracionEstimadaMinutos > 24 * 60` (rama derecha del `\|\|`) | `CP-CU20-17` (`1441`) | `CP-CU20-04` (`1439`), `CP-CU20-05` (`1440`) |
| `TipoPrueba.<init>` | `requiereContraste && !requiereConsentimientoInformado` | `CP-CU20-22` (`true && !false`) | `CP-CU20-01` (`false && !false`), `CP-CU20-02` (`true && !true`) |
| `TipoPrueba.<init>` | `Objects.requireNonNull(prioridad, ...)` (nulo vs no nulo) | `CP-CU20-25` | `CP-CU20-01` |
| `ServicioTiposPrueba.validarNombreUnico` | `nombre == null \|\| nombre.isBlank()` | `CP-CU20-06`, `CP-CU20-07`, `CP-CU20-08` | `CP-CU20-01` |
| `ServicioTiposPrueba.validarNombreUnico` | Colisión por nombre existente y distinto `id` (`filter(...).ifPresent(...)`) | `CP-CU20-26` | `CP-CU20-01` |

---

## e. Ejecución

- **Fecha:** 2026-12-08
- **Rama / Commit verificado:** `feature/CU20-configurar-tipos-prueba` (código y tests sobre `c70878b`)
- **Comando:** `mvn -B clean verify`
- **Resultado:** `BUILD SUCCESS`
  - `servidor` (`1.2.0`): `Tests run: 382, Failures: 0, Errors: 0, Skipped: 0` (`26` casos parametrizados en `CU20TiposPruebaParametrizadaTest`); JaCoCo (`192` clases): `All coverage checks have been met.`
  - `cliente` (`1.2.0`): `Tests run: 73, Failures: 0, Errors: 0, Skipped: 0`; JaCoCo (`42` clases): `All coverage checks have been met.`
