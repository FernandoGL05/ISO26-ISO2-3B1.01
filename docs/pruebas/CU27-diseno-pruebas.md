# Diseño de pruebas · CU27 Generar estadísticas globales y reportes de uso

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU27 · RF27 (generar estadísticas globales y reportes de uso) |
| Iteración | IT9 (trabajo adelantado en local, pendiente de apertura oficial de IT9) |
| Módulo y nivel | servidor · unitario y de integración entre servicio y repositorios |
| Responsable | Javier Herreros Pinilla |
| Issues | Pendiente de creación al abrir IT9 |
| Fecha de diseño | 11/12/2026 |
| Versión base | servidor y cliente 1.6.0 (develop actual, sin modificar `pom.xml`) |
| Clase JUnit parametrizada | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU27EstadisticasGlobalesParametrizadaTest.java` |

Los resultados esperados se derivan del requisito **RF27**, las reglas de negocio de generación de estadísticas y reportes de uso definidas en `D-039`, y no del comportamiento previo del código.

## a. Valores de prueba

Abreviaturas de técnica: **CE** (clases de equivalencia), **VL** (valores límite), **CE-error** (conjetura de errores).

| Parámetro / condición | Clase / situación | Válida / Inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `titulo` | Longitud entre 1 y 120 caracteres | Válida | `"A"` (1), `"Reporte diario"` (14), `"T" * 120` (120) | VL / CE |
| `titulo` | Recortable con espacios extremos | Válida | `"  Uso semanal  "` | CE-error |
| `titulo` | Nulo, vacío o solo espacios | Inválida | `null`, `""`, `"   "` | CE / CE-error |
| `titulo` | Más de 120 caracteres | Inválida | `"T" * 121` (121) | VL |
| `fechaDesde` / `fechaHasta` | Intervalo de 0 días (mismo día) | Válida | `2026-12-10` .. `2026-12-10` | VL |
| `fechaDesde` / `fechaHasta` | Intervalo de 1 día y varios días | Válida | `2026-12-09` .. `2026-12-10` (1), `2026-12-01` .. `2026-12-11` (10) | VL / CE |
| `fechaDesde` / `fechaHasta` | Intervalo máximo de 366 días | Válida | `2025-12-10` .. `2026-12-11` (366 días) | VL |
| `fechaDesde` / `fechaHasta` | Intervalo de 367 días | Inválida | `2025-12-09` .. `2026-12-11` (367 días) | VL |
| `fechaDesde` / `fechaHasta` | `fechaHasta` anterior a `fechaDesde` | Inválida | `2026-12-11` .. `2026-12-10` | CE-error |
| `fechaDesde` o `fechaHasta` | Nula | Inválida | `null` | CE |
| `tipoRecursoFiltro` | Opcional nulo, vacío o espacios (sin filtro) | Válida | `null`, `""`, `"   "` | CE / CE-error |
| `tipoRecursoFiltro` | Valor entre 1 y 60 caracteres (insensible a mayúsculas) | Válida | `"autenticacion"`, `"R" * 60` | CE / VL |
| `tipoRecursoFiltro` | Más de 60 caracteres | Inválida | `"R" * 61` | VL |
| `operacionFiltro` | Opcional nulo, vacío o espacios (sin filtro) | Válida | `null`, `""`, `"   "` | CE / CE-error |
| `operacionFiltro` | Valor entre 1 y 60 caracteres (insensible a mayúsculas) | Válida | `"iniciar_sesion"`, `"O" * 60` | CE / VL |
| `operacionFiltro` | Más de 60 caracteres | Inválida | `"O" * 61` | VL |
| `resultadoFiltro` | Enum válido | Válida | `TODOS`, `EXITO`, `DENEGADO` | CE |
| `resultadoFiltro` | Nulo | Inválida | `null` | CE |
| `generadoPor` | Identificador válido hasta 60 caracteres | Válida | `"admin1"`, `"U" * 60` | CE / VL |
| `generadoPor` | Nulo, vacío, solo espacios o > 60 | Inválida | `null`, `""`, `"   "`, `"U" * 61` | CE / VL / CE-error |
| `id` (consulta `obtenerReporteUso`) | Identificador existente | Válida | `"REP-0001"` | CE |
| `id` (consulta `obtenerReporteUso`) | Nulo, vacío o espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `id` (consulta `obtenerReporteUso`) | Identificador inexistente | Inválida (`ReporteUsoNoEncontradoException`) | `"REP-9999"` | CE |

## b. Combinación

Se aplica **each-use** para valores válidos y estrategia de **error único por caso** para los valores inválidos: en cada caso de prueba inválido solo se modifica un parámetro con el valor no válido manteniendo el resto en valores nominales válidos (`titulo = "Uso general"`, `fechaDesde = 2026-12-09`, `fechaHasta = 2026-12-11`, `resultadoFiltro = TODOS`, `generadoPor = "admin1"`), evitando que un error previo enmascare el motivo de rechazo probado. Para los filtros (`tipoRecursoFiltro`, `operacionFiltro`, `resultadoFiltro`), se combinan los tres criterios (`TODOS`, `EXITO`, `DENEGADO`) con filtros activos y nulos para comprobar las intersecciones sobre el conjunto base de 4 eventos de auditoría cargados en `@BeforeEach`:

1. `2026-12-09T09:00:00Z` · `admin1` · `exito=true` · `INICIAR_SESION` · `AUTENTICACION`
2. `2026-12-10T10:00:00Z` · `medico1` · `exito=false` · `INICIAR_SESION` · `AUTENTICACION`
3. `2026-12-10T12:00:00Z` · `admin1` · `exito=true` · `CREAR_PROTOCOLO` · `PROTOCOLO`
4. `2026-12-12T08:00:00Z` · `admision1` · `exito=true` · `CREAR_PACIENTE` · `PACIENTE` (fuera del intervalo `09`–`11`)

## c. Tabla de casos

| Caso | Operación | `titulo` / `id` | `fechaDesde` | `fechaHasta` | `tipoRecursoFiltro` | `operacionFiltro` | `resultadoFiltro` | `generadoPor` | Resultado esperado (según requisito RF27) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `CP-CU27-01` | `generarReporteUso` | `"Uso global 3 dias"` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `OK` (`total=3, exitos=2, denegados=1, usuarios=2`) |
| `CP-CU27-02` | `generarReporteUso` | `"A"` (1 car.) | `2026-12-10` | `2026-12-10` | `null` | `null` | `EXITO` | `"admin1"` | `OK` (`total=1, exitos=1, denegados=0, usuarios=1`) |
| `CP-CU27-03` | `generarReporteUso` | `T120` (120 car.) | `2026-12-09` | `2026-12-10` | `""` | `"   "` | `DENEGADO` | `"admin1"` | `OK` (`total=1, exitos=0, denegados=1, usuarios=1`) |
| `CP-CU27-04` | `generarReporteUso` | `"  Uso Auth  "` | `2026-12-09` | `2026-12-11` | `"autenticacion"` | `"iniciar_sesion"` | `TODOS` | `"admin1"` | `OK` (`total=2, exitos=1, denegados=1, usuarios=2`) |
| `CP-CU27-05` | `generarReporteUso` | `"Rango maximo 366"` | `2025-12-10` | `2026-12-11` | `R60` (60 car.) | `O60` (60 car.) | `TODOS` | `"admin1"` | `OK` (`total=0, exitos=0, denegados=0, usuarios=0`) |
| `CP-CU27-06` | `generarReporteUso` | `null` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`titulo` nulo) |
| `CP-CU27-07` | `generarReporteUso` | `""` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`titulo` vacío) |
| `CP-CU27-08` | `generarReporteUso` | `"   "` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`titulo` espacios) |
| `CP-CU27-09` | `generarReporteUso` | `T121` (121 car.) | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`titulo` > 120) |
| `CP-CU27-10` | `generarReporteUso` | `"Uso"` | `null` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`fechaDesde` nula) |
| `CP-CU27-11` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `null` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`fechaHasta` nula) |
| `CP-CU27-12` | `generarReporteUso` | `"Uso"` | `2026-12-11` | `2026-12-10` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`fechaHasta < fechaDesde`) |
| `CP-CU27-13` | `generarReporteUso` | `"Uso"` | `2025-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (367 días > 366) |
| `CP-CU27-14` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `R61` (61 car.) | `null` | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`tipoRecursoFiltro` > 60) |
| `CP-CU27-15` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `null` | `O61` (61 car.) | `TODOS` | `"admin1"` | `ERROR_ARGUMENTO` (`operacionFiltro` > 60) |
| `CP-CU27-16` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `null` | `null` | `null` | `"admin1"` | `ERROR_ARGUMENTO` (`resultadoFiltro` nulo) |
| `CP-CU27-17` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `null` | `ERROR_ARGUMENTO` (`generadoPor` nulo) |
| `CP-CU27-18` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `""` | `ERROR_ARGUMENTO` (`generadoPor` vacío) |
| `CP-CU27-19` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `"   "` | `ERROR_ARGUMENTO` (`generadoPor` espacios) |
| `CP-CU27-20` | `generarReporteUso` | `"Uso"` | `2026-12-09` | `2026-12-11` | `null` | `null` | `TODOS` | `U61` (61 car.) | `ERROR_ARGUMENTO` (`generadoPor` > 60) |
| `CP-CU27-21` | `generarReporteUso` | `"Protocolos"` | `2026-12-09` | `2026-12-11` | `"PROTOCOLO"` | `null` | `EXITO` | `"admin1"` | `OK` (`total=1, exitos=1, denegados=0, usuarios=1`) |
| `CP-CU27-22` | `generarReporteUso` | `"Sin coincidencias"` | `2026-12-09` | `2026-12-11` | `"PROTOCOLO"` | `null` | `DENEGADO` | `"admin1"` | `OK` (`total=0, exitos=0, denegados=0, usuarios=0`) |
| `CP-CU27-23` | `generarReporteUso` | `"Solo dia 12"` | `2026-12-12` | `2026-12-12` | `"PACIENTE"` | `"CREAR_PACIENTE"` | `TODOS` | `"admin1"` | `OK` (`total=1, exitos=1, denegados=0, usuarios=1`) |
| `CP-CU27-24` | `obtenerReporteUso` | `"REP-0001"` | — | — | — | — | — | — | `OK` (devuelve reporte existente) |
| `CP-CU27-25` | `obtenerReporteUso` | `null` | — | — | — | — | — | — | `ERROR_ARGUMENTO` (`id` nulo) |
| `CP-CU27-26` | `obtenerReporteUso` | `""` | — | — | — | — | — | — | `ERROR_ARGUMENTO` (`id` vacío) |
| `CP-CU27-27` | `obtenerReporteUso` | `"   "` | — | — | — | — | — | — | `ERROR_ARGUMENTO` (`id` espacios) |
| `CP-CU27-28` | `obtenerReporteUso` | `"REP-9999"` | — | — | — | — | — | — | `NO_ENCONTRADO` (`ReporteUsoNoEncontradoException`) |

## d. Caja blanca

Cobertura de todas las decisiones (`if`, `switch` y validaciones) en `ServicioEstadisticasGlobales` y `ReporteUso`:

| Método / clase | Condición / rama | Caso Verdadero | Caso Falso |
| --- | --- | --- | --- |
| `ServicioEstadisticasGlobales.generarReporteUso` | `if (resultadoFiltro == null)` | `CP-CU27-16` | `CP-CU27-01` |
| `ServicioEstadisticasGlobales.generarReporteUso` | `if (fechaDesde == null \|\| fechaHasta == null)` | `CP-CU27-10`, `CP-CU27-11` | `CP-CU27-01` |
| `ServicioEstadisticasGlobales.estaEnRango` | `!fecha.isBefore(desde) && !fecha.isAfter(hasta)` | `CP-CU27-01` (registros 09 y 10) | `CP-CU27-01` (registro 12), `CP-CU27-23` (registros 09 y 10) |
| `ServicioEstadisticasGlobales.coincideTexto` | `if (filtro == null)` | `CP-CU27-01`, `CP-CU27-03` | `CP-CU27-04`, `CP-CU27-21` |
| `ServicioEstadisticasGlobales.coincideTexto` | `valorRegistro != null && equalsIgnoreCase(filtro)` | `CP-CU27-04` | `CP-CU27-21` (registros de `AUTENTICACION`) |
| `ServicioEstadisticasGlobales.coincideResultado` | `switch (resultadoFiltro)` (`TODOS` / `EXITO` / `DENEGADO`) | `CP-CU27-01`, `CP-CU27-02`, `CP-CU27-03` | `CP-CU27-22` (`exito=true` con `DENEGADO`) |
| `ServicioEstadisticasGlobales.agregarAuditoria` | `if (registro.exito())` | `CP-CU27-01` (reg. 1 y 3) | `CP-CU27-01` (reg. 2) |
| `ServicioEstadisticasGlobales.obtenerReporteUso` | `if (id == null \|\| id.isBlank())` | `CP-CU27-25`, `CP-CU27-26`, `CP-CU27-27` | `CP-CU27-24`, `CP-CU27-28` |
| `ServicioEstadisticasGlobales.obtenerReporteUso` | `orElseThrow(ReporteUsoNoEncontradoException)` | `CP-CU27-28` | `CP-CU27-24` |
| `ReporteUso.validarTextoObligatorio` | `if (valor == null \|\| valor.isBlank())` | `CP-CU27-06..08`, `CP-CU27-17..19` | `CP-CU27-01` |
| `ReporteUso.validarTextoObligatorio` | `if (limpio.length() > maxLongitud)` | `CP-CU27-09`, `CP-CU27-20` | `CP-CU27-03` (`T120`), `CP-CU27-05` |
| `ReporteUso.<init>` | `if (fechaHasta.isBefore(fechaDesde))` | `CP-CU27-12` | `CP-CU27-01`, `CP-CU27-02` |
| `ReporteUso.<init>` | `if (DAYS.between(desde, hasta) > 366)` | `CP-CU27-13` (367 días) | `CP-CU27-05` (366 días) |
| `ReporteUso.normalizarFiltroOpcional` | `if (valor == null \|\| valor.isBlank())` | `CP-CU27-01`, `CP-CU27-03` | `CP-CU27-04`, `CP-CU27-14`, `CP-CU27-15` |
| `ReporteUso.normalizarFiltroOpcional` | `if (limpio.length() > 60)` | `CP-CU27-14`, `CP-CU27-15` | `CP-CU27-05` (`R60`, `O60`) |

## e. Ejecución

- **Fecha:** `11/12/2026`
- **Rama local:** `feature/CU27-estadisticas-globales` (basada en `origin/develop` `0d3bca6`, sin subir a remoto ni abrir PR)
- **Comando ejecutado:** `mvn -B clean verify`
- **Resultado global:** `BUILD SUCCESS` (`0` fallos, `0` errores, `0` omisiones en `1259` pruebas totales)
- **Módulo `servidor` (`1.6.0`):** `Tests run: 1096, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo: `All coverage checks have been met.` (`85,74 %` de cobertura de líneas, `7823` cubiertas / `1301` no cubiertas)
- **Módulo `cliente` (`1.6.0`):** `Tests run: 163, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo: `All coverage checks have been met.` (`81,80 %` de cobertura de líneas, `2112` cubiertas / `470` no cubiertas)
