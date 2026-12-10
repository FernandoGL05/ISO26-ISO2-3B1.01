# CU22 — Diseño de pruebas (RF22: Configurar horarios)

Diseño formal de pruebas de caja negra y caja blanca para la configuración de horarios operativos (`ServicioHorarios.configurarHorario` / `HorarioOperativo`), implementado en [`CU22HorariosParametrizadaTest.java`](../../servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU22HorariosParametrizadaTest.java).

---

## a. Valores de prueba

| Parámetro | Clases de equivalencia y límites | Valores seleccionados (técnica) |
| --- | --- | --- |
| `id` | Válida: texto no vacío y único<br>Inválida: nulo / vacío / espacios / duplicado | `"H-1"`..`"H-6"` (CE); `NULL`, `""`, `"   "` (CE-error); `"H-BASE"` (CE-error duplicado) |
| `tipoRecurso` | Válida: `SALA`, `EQUIPO`, `MEDICO`<br>Inválida: nulo | `SALA`, `EQUIPO`, `MEDICO` (CE); `NULL` (CE-error) |
| `recursoId` | Válida: texto no vacío<br>Inválida: nulo / vacío / espacios | `"sala-1"`, `"tac-1"`, `"medico-1"`, `"sala-base"` (CE); `NULL`, `""`, `"   "` (CE-error) |
| `diaSemana` | Válida: `DayOfWeek` no nulo<br>Inválida: nulo | `MONDAY`, `TUESDAY`, `WEDNESDAY`, `FRIDAY` (CE); `NULL` (CE-error) |
| `horaInicio` / `horaFin` | Válida: no nulos con `horaInicio < horaFin`, contiguo o no solapado si activo<br>Inválida: alguno nulo, iguales, invertidos, o franja solapada cuando `activo=true` | `08:00-14:00` (CE), `14:00-18:00` contiguo tras `08:00-14:00` (VL); `NULL` (CE-error), `09:00-09:00` (VL igual), `14:00-09:00` (CE-error invertido), `10:00-12:00` activo sobre base `08:00-14:00` (CE-error solapamiento) |
| `duracionHuecoMinutos` | Válida: entero en `[1, 1440]`<br>Inválida: `<= 0` o `> 1440` | `1` (VL), `2` (VL), `30` (CE), `1439` (VL), `1440` (VL); `0` (VL), `1441` (VL), `-10` (CE-error) |
| `activo` | Válida: booleano (`true` exige no solapar; `false` no solapa aunque coincida la franja) | `true` (CE), `false` (CE) |
| `observaciones` | Válida: texto o nulo (se normaliza a `""`) | `"Limite inf duracion"` (CE), `NULL` (CE opcional) |

---

## b. Combinación

Se aplica **Each-Use + Valores Límite (VL)** sobre los casos válidos (`CP-CU22-01` a `CP-CU22-06`), cubriendo las tres categorías de recurso (`SALA`, `EQUIPO`, `MEDICO`), franjas contiguas exactas (`14:00` después de `14:00`), horario inactivo superpuesto (`activo=false`), observaciones nulas y todos los valores límite válidos de duración (`1`, `2`, `1439`, `1440`).

Los valores **no válidos** (`CP-CU22-07` a `CP-CU22-23`) se prueban **de uno en uno** con el resto de parámetros válidos.

---

## c. Tabla de casos

*(Precondición: existe un horario activo base `H-BASE` para `SALA / sala-base / MONDAY / 08:00–14:00`.)*

| Caso | `id` | `tipoRecurso` | `recursoId` | `diaSemana` | `horaInicio` | `horaFin` | `duracion` | `activo` | `observaciones` | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `CP-CU22-01` | `H-1` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `14:00` | `1` | `true` | `Limite inf duracion` | `OK` |
| `CP-CU22-02` | `H-2` | `EQUIPO` | `tac-1` | `TUESDAY` | `09:00` | `13:00` | `2` | `true` | `Limite inf+1` | `OK` |
| `CP-CU22-03` | `H-3` | `MEDICO` | `medico-1` | `WEDNESDAY` | `08:30` | `14:30` | `1439` | `true` | `Limite sup-1` | `OK` |
| `CP-CU22-04` | `H-4` | `SALA` | `sala-base` | `MONDAY` | `14:00` | `18:00` | `1440` | `true` | `Contiguo limite sup` | `OK` |
| `CP-CU22-05` | `H-5` | `SALA` | `sala-base` | `MONDAY` | `09:00` | `12:00` | `30` | `false` | `Inactivo no solapa` | `OK` |
| `CP-CU22-06` | `H-6` | `MEDICO` | `medico-2` | `FRIDAY` | `10:00` | `12:00` | `20` | `true` | `NULL` | `OK` |
| `CP-CU22-07` | `NULL` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-08` | `""` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-09` | `"   "` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-10` | `H-ERR` | `NULL` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-11` | `H-ERR` | `SALA` | `NULL` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-12` | `H-ERR` | `SALA` | `""` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-13` | `H-ERR` | `SALA` | `"   "` | `MONDAY` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-14` | `H-ERR` | `SALA` | `sala-1` | `NULL` | `08:00` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-15` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `NULL` | `12:00` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-16` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `NULL` | `20` | `true` | `Obs` | `ERROR_ARGUMENTO` |
| `CP-CU22-17` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `09:00` | `09:00` | `20` | `true` | `Inicio igual fin` | `ERROR_ARGUMENTO` |
| `CP-CU22-18` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `14:00` | `09:00` | `20` | `true` | `Inicio posterior fin` | `ERROR_ARGUMENTO` |
| `CP-CU22-19` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `0` | `true` | `Duracion cero` | `ERROR_ARGUMENTO` |
| `CP-CU22-20` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `1441` | `true` | `Duracion sobre limite` | `ERROR_ARGUMENTO` |
| `CP-CU22-21` | `H-ERR` | `SALA` | `sala-1` | `MONDAY` | `08:00` | `12:00` | `-10` | `true` | `Duracion negativa` | `ERROR_ARGUMENTO` |
| `CP-CU22-22` | `H-BASE` | `EQUIPO` | `eq-otro` | `SUNDAY` | `10:00` | `11:00` | `30` | `true` | `Id duplicado` | `ERROR_CONFLICTO` |
| `CP-CU22-23` | `H-SOLAP` | `SALA` | `' SALA-BASE '` | `MONDAY` | `10:00` | `12:00` | `30` | `true` | `Solapamiento activo` | `ERROR_CONFLICTO` |

---

## d. Caja blanca

| Clase / Método | Condición (`if` / decisión) | Caso que la hace verdadera (`true`) | Caso que la hace falsa (`false`) |
| --- | --- | --- | --- |
| `HorarioOperativo.validarTextoObligatorio` | `valor == null \|\| valor.isBlank()` | `CP-CU22-07`..`CP-CU22-09`, `CP-CU22-11`..`CP-CU22-13` | `CP-CU22-01` |
| `HorarioOperativo.asignarDatos` | `tipoRecurso == null` | `CP-CU22-10` | `CP-CU22-01` |
| `HorarioOperativo.asignarDatos` | `diaSemana == null` | `CP-CU22-14` | `CP-CU22-01` |
| `HorarioOperativo.asignarDatos` | `horaInicio == null \|\| horaFin == null \|\| !horaInicio.isBefore(horaFin)` | `CP-CU22-15`..`CP-CU22-18` | `CP-CU22-01` |
| `HorarioOperativo.asignarDatos` | `duracionHuecoMinutos < 1 \|\| duracionHuecoMinutos > 1440` | `CP-CU22-19`..`CP-CU22-21` | `CP-CU22-01`..`CP-CU22-04` |
| `ServicioHorarios.configurarHorario` | `repositorioHorarios.buscarPorId(nuevo.getId()).isPresent()` | `CP-CU22-22` | `CP-CU22-01` |
| `ServicioHorarios.validarSinSolapamientos` | `!candidato.isActivo()` | `CP-CU22-05` | `CP-CU22-04`, `CP-CU22-23` |
| `HorarioOperativo.seSolapaCon` | `candidato.seSolapaCon(otro)` | `CP-CU22-23` | `CP-CU22-04` |

---

## e. Ejecución

- **Fecha:** 2026-12-08
- **Rama / Commit verificado:** `feature/CU22-configurar-horarios` (sincronizada con `origin/develop` `c6c2b02`)
- **Comando:** `mvn -B clean verify`
- **Resultado:** `BUILD SUCCESS`
  - `servidor` (`1.2.0`): `Tests run: 458, Failures: 0, Errors: 0, Skipped: 0` (`23` casos parametrizados en `CU22HorariosParametrizadaTest`); JaCoCo (`202` clases): `All coverage checks have been met.`
  - `cliente` (`1.2.0`): `Tests run: 75, Failures: 0, Errors: 0, Skipped: 0`; JaCoCo (`46` clases): `All coverage checks have been met.`
