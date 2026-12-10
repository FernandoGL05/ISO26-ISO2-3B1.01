# Diseño de pruebas · CU16 Gestionar citas

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU16 · RF16 (asignar, reprogramar y cancelar citas) |
| Iteración | IT4 (Construcción) |
| Módulo y nivel | servidor · unitario del servicio e integración puntual del handler HTTP |
| Responsable | Rubén Humanes de Paz |
| Issues | #97 (servidor), #98 (cliente) |
| Fecha de diseño | 09/12/2026 |
| Versión de referencia | Implementación vigente en `c7086e7dd6ef8fa98be289b09c7465f7b368ea8b` |
| Clase JUnit | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU16GestionCitasParametrizadaTest.java` |

El diseño toma como referencia el código de `ServicioGestionCitas` y `GestionCitasHttpHandler`: asignar, reprogramar y cancelar citas usando `Cita` y `RepositorioCitas`. No se añade ni se prueba una relación con `SolicitudPruebaDiagnostica`. Las filas que invocan el handler se indican explícitamente; el resto comprueba el servicio directamente.

## 1. Precondiciones y datos iniciales

- Reloj fijo: «ahora» es el 09/12/2026 a las 10:00.
- Repositorio de citas en memoria vacío antes de cada caso, salvo los casos que requieren citas existentes.
- Cita válida de referencia: `paciente-1`, `medico-1`, prueba `TAC`, fecha «ahora» + 1 día y duración de 30 minutos.
- Para los casos de solapamiento, la cita nueva ocupa de 11:00 a 11:30.
- Para reprogramación y cancelación, se prepara `cita-1` con paciente `paciente-1`, médico `medico-1`, prueba `TAC`, duración 30 minutos y estado indicado en cada caso.
- En el test parametrizado, los casos de formato de fecha y duración nula pasan por `GestionCitasHttpHandler`; las demás operaciones invocan el servicio directamente. Autorización, autenticación, método no permitido y límites de cuerpo quedan fuera de esta tabla.

## 2. Valores de prueba

CE: clases de equivalencia. VL: valores límite. CE-error: conjetura de errores.

| Entrada o condición | Clase o restricción | Válida/inválida | Valores seleccionados | Técnica | Requisito/flujo |
| --- | --- | --- | --- | --- | --- |
| `pacienteId` | Texto con contenido | Válida | `paciente-1` | CE | Asignar |
| | Nulo | Inválida | `null` | CE | Asignar |
| | Vacío (longitud 0) | Inválida | `""` | VL | Asignar |
| | Solo espacios | Inválida | `" "` | CE-error | Asignar |
| `medicoId` | Texto con contenido | Válida | `medico-1` | CE | Asignar |
| | Nulo | Inválida | `null` | CE | Asignar |
| | Vacío (longitud 0) | Inválida | `""` | VL | Asignar |
| | Solo espacios | Inválida | `" "` | CE-error | Asignar |
| `tipoPrueba` | Texto con contenido | Válida | `TAC` | CE | Asignar |
| | Nulo | Inválida | `null` | CE | Asignar |
| | Vacío (longitud 0) | Inválida | `""` | VL | Asignar |
| | Solo espacios | Inválida | `" "` | CE-error | Asignar |
| `fechaHora` | Cadena ISO-8601 posterior a «ahora» | Válida | ahora + 1 minuto; ahora + 1 día | VL / CE | Asignar y reprogramar |
| | Nula | Inválida | `null` | CE | Asignar y reprogramar |
| | Vacía | Inválida | `""` | VL | Asignar y reprogramar |
| | Solo espacios | Inválida | `" "` | CE-error | Asignar y reprogramar |
| | Formato no ISO-8601 | Inválida | `"15/12/2026 10:00"` | CE-error | Asignar y reprogramar |
| | Igual o anterior a «ahora» | Inválida | ahora; ahora − 1 minuto | VL | Asignar y reprogramar |
| `duracionMinutos` | Entre 1 y 1440 inclusive | Válida | 1, 2, 30, 1439, 1440 | VL / CE | Asignar |
| | Menor o igual que 0 | Inválida | 0, −1 | VL | Asignar |
| | Mayor que 1440 | Inválida | 1441 | VL | Asignar |
| | Nula o ausente | Inválida | `null`, propiedad omitida | CE | Asignar |
| Solapamiento con cita activa | Mismo médico | Inválida | Cita existente del mismo médico en el intervalo | CE | Asignar y reprogramar |
| | Mismo paciente | Inválida | Cita existente del mismo paciente en el intervalo | CE | Asignar y reprogramar |
| | Contigua, sin solapamiento | Válida | La nueva empieza a las 10:30 | VL | Asignar y reprogramar |
| | Cita existente cancelada | Válida | Intervalos coincidentes | CE-error | Asignar y reprogramar |
| | Cita existente sin duración | Inválida | Empieza antes del fin de la nueva cita | CE-error | Asignar y reprogramar |
| `citaId` | Cita existente | Válida | `cita-1` | CE | Reprogramar y cancelar |
| | Cita inexistente | Inválida | `cita-no-existe` | CE-error | Reprogramar y cancelar |
| | Nulo (prueba directa del servicio) | Inválida | `null` | CE | Reprogramar y cancelar |
| | Vacío (prueba directa del servicio) | Inválida | `""` | VL | Reprogramar y cancelar |
| | Solo espacios (prueba directa del servicio) | Inválida | `" "` | CE-error | Reprogramar y cancelar |
| Estado de cita | PROGRAMADA o CONFIRMADA | Válida | Ambos estados | CE | Reprogramar y cancelar |
| | CANCELADA o REALIZADA | Inválida para reprogramar | Ambos estados | CE-error | Reprogramar |
| | REALIZADA | Inválida para cancelar | Estado REALIZADA | CE-error | Cancelar |
| | CANCELADA | Válida para cancelar de nuevo | Estado CANCELADA | CE | Cancelar |

## 3. Estrategia de combinación

- **Asignar:** *each use* para los campos obligatorios que recibe el servicio. Se usa una entrada válida y se invalida un campo cada vez, incluyendo `null`, `""` y `" "` para cada parámetro textual. Las cadenas de fecha vacía, con espacios o con formato no ISO se validan en el handler HTTP, no en `ServicioGestionCitas`.
- **Fecha y hora:** cada forma inválida se prueba independientemente; los límites «ahora» y «ahora − 1 minuto» se distinguen de una fecha válida «ahora + 1 minuto».
- **Solapamiento:** un caso por cada condición relevante: médico coincidente, paciente coincidente, contigüidad, cita cancelada y cita sin duración.
- **Reprogramar:** se prueban ambos estados permitidos, fecha inválida, cita inexistente, estados no permitidos y conflicto. En todos los fallos, la cita original debe permanecer sin cambios.
- **Cancelar:** se prueba el cambio a CANCELADA desde PROGRAMADA y CONFIRMADA, la cancelación repetida, el rechazo desde REALIZADA y el identificador inexistente.
- Las comprobaciones de autorización, autenticación, método HTTP y límites del cuerpo quedan fuera del alcance de esta clase parametrizada.

## 4. Tabla de casos de prueba

Resultados: OK = termina bien. ERROR_ARGUMENTO = `IllegalArgumentException` / HTTP 400. ERROR_ESTADO = `IllegalStateException` / HTTP 409. NO_ENCONTRADA = `NoSuchElementException` / HTTP 404. En errores de asignación o reprogramación no se crea ni modifica una cita.

### Tabla 1 · Asignar (`ServicioGestionCitas` y `GestionCitasHttpHandler`)

| ID | Entrada / condición | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU16-01 | paciente-1, medico-1, TAC, ahora + 1 día, 30 min | CE | OK; cita PROGRAMADA con ID generado |
| CP-CU16-02 | Igual que CP-CU16-01, duración 1 | VL | OK |
| CP-CU16-03 | Igual que CP-CU16-01, duración 2 | VL | OK |
| CP-CU16-04 | Igual que CP-CU16-01, duración 1439 | VL | OK |
| CP-CU16-05 | Igual que CP-CU16-01, duración 1440 | VL | OK |
| CP-CU16-06 | `pacienteId = null` | CE | ERROR_ARGUMENTO |
| CP-CU16-07 | `pacienteId = ""` | VL | ERROR_ARGUMENTO |
| CP-CU16-08 | `pacienteId = " "` | CE-error | ERROR_ARGUMENTO |
| CP-CU16-09 | `medicoId = null` | CE | ERROR_ARGUMENTO |
| CP-CU16-10 | `medicoId = ""` | VL | ERROR_ARGUMENTO |
| CP-CU16-11 | `medicoId = " "` | CE-error | ERROR_ARGUMENTO |
| CP-CU16-12 | `tipoPrueba = null` | CE | ERROR_ARGUMENTO |
| CP-CU16-13 | `tipoPrueba = ""` | VL | ERROR_ARGUMENTO |
| CP-CU16-14 | `tipoPrueba = " "` | CE-error | ERROR_ARGUMENTO |
| CP-CU16-15 | `fechaHora = null` | CE | ERROR_ARGUMENTO |
| CP-CU16-16 | Fecha vacía enviada por HTTP | VL | HTTP 400 |
| CP-CU16-17 | Fecha con espacios enviada por HTTP | CE-error | HTTP 400 |
| CP-CU16-18 | Fecha con formato no ISO-8601 enviada por HTTP | CE-error | HTTP 400 |
| CP-CU16-19 | `fechaHora = ahora + 1 minuto` | VL | OK |
| CP-CU16-20 | `fechaHora = ahora` | VL | ERROR_ARGUMENTO |
| CP-CU16-21 | `fechaHora = ahora − 1 minuto` | VL | ERROR_ARGUMENTO |
| CP-CU16-22 | Duración 0 | VL | ERROR_ARGUMENTO |
| CP-CU16-23 | Duración −1 | VL | ERROR_ARGUMENTO |
| CP-CU16-24 | Duración 1441 | VL | ERROR_ARGUMENTO |
| CP-CU16-25 | Duración `null` enviada por HTTP | CE | HTTP 400 |
| CP-CU16-26 | Se solapa con una cita activa del mismo médico | CE | ERROR_ESTADO; no se crea cita |
| CP-CU16-27 | Se solapa con una cita activa del mismo paciente y otro médico | CE | ERROR_ESTADO; no se crea cita |
| CP-CU16-28 | La cita existente termina a las 11:00, cuando empieza la nueva | VL | OK |
| CP-CU16-29 | Intervalo coincidente con una cita cancelada | CE-error | OK |
| CP-CU16-30 | Cita existente sin duración relevante para comprobar el intervalo | CE-error | ERROR_ESTADO; no se crea cita |

### Tabla 2 · Reprogramar (`ServicioGestionCitas` y `GestionCitasHttpHandler`)

| ID | Cita y nueva fecha/hora | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU16-31 | `cita-1` PROGRAMADA, fecha futura válida sin solapamiento | CE | OK; mismo ID y datos, fecha actualizada |
| CP-CU16-32 | `cita-1` CONFIRMADA, fecha futura válida sin solapamiento | CE | OK; conserva el estado CONFIRMADA |
| CP-CU16-33 | Fecha `null` | CE | ERROR_ARGUMENTO; cita sin cambios |
| CP-CU16-34 | Fecha `""` enviada por HTTP | VL | HTTP 400; cita sin cambios |
| CP-CU16-35 | Fecha `" "` enviada por HTTP | CE-error | HTTP 400; cita sin cambios |
| CP-CU16-36 | Fecha con formato no ISO-8601 enviada por HTTP | CE-error | HTTP 400; cita sin cambios |
| CP-CU16-37 | Fecha igual a «ahora» | VL | ERROR_ARGUMENTO; cita sin cambios |
| CP-CU16-38 | Fecha anterior a «ahora» | VL | ERROR_ARGUMENTO; cita sin cambios |
| CP-CU16-39 | Nueva franja solapada con otra cita activa del médico o paciente | CE | ERROR_ESTADO; cita original sin cambios |
| CP-CU16-40 | `cita-no-existe` | CE-error | NO_ENCONTRADA |
| CP-CU16-41 | Cita existente en estado CANCELADA | CE-error | ERROR_ESTADO; cita sin cambios |
| CP-CU16-42 | Cita existente en estado REALIZADA | CE-error | ERROR_ESTADO; cita sin cambios |
| CP-CU16-43 | `citaId = null` (prueba directa del servicio) | CE | ERROR_ARGUMENTO |
| CP-CU16-44 | `citaId = ""` (prueba directa del servicio) | VL | ERROR_ARGUMENTO |
| CP-CU16-45 | `citaId = " "` (prueba directa del servicio) | CE-error | ERROR_ARGUMENTO |

### Tabla 3 · Cancelar (`ServicioGestionCitas`)

| ID | Cita inicial | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU16-46 | `cita-1` en estado PROGRAMADA | CE | OK; estado CANCELADA |
| CP-CU16-47 | `cita-1` en estado CONFIRMADA | CE | OK; estado CANCELADA |
| CP-CU16-48 | `cita-1` en estado REALIZADA | CE-error | ERROR_ESTADO; permanece REALIZADA |
| CP-CU16-49 | `cita-no-existe` | CE-error | NO_ENCONTRADA |
| CP-CU16-50 | `citaId = null` (prueba directa del servicio) | CE | ERROR_ARGUMENTO |
| CP-CU16-51 | `citaId = ""` (prueba directa del servicio) | VL | ERROR_ARGUMENTO |
| CP-CU16-52 | `citaId = " "` (prueba directa del servicio) | CE-error | ERROR_ARGUMENTO |
| CP-CU16-53 | `cita-1` inicialmente en estado CANCELADA | CE | OK; permanece CANCELADA |

## 5. Caja blanca basada en la implementación

Las decisiones y condiciones siguientes corresponden a `ServicioGestionCitas`. Los CP 16–18, 25 y 34–36 pasan por `GestionCitasHttpHandler`; las demás referencias son pruebas directas del servicio.

| Operación / condición real | Rama tomada / CP | Rama no tomada / CP |
| --- | --- | --- |
| `validarTexto`: valor nulo o `isBlank()` para paciente, médico, tipo de prueba o ID | CP-CU16-06 a 14, 43 a 45, 50 a 52 | CP-CU16-01, 31, 46 |
| `validarFechaFutura`: fecha nula | CP-CU16-15, 33 | CP-CU16-01, 31 |
| `validarFechaFutura`: fecha no posterior al reloj fijo | CP-CU16-20, 21, 37, 38 | CP-CU16-19, 31 |
| `validarDuracion`: duración menor que 1 o mayor que 1440 | CP-CU16-22 a 24 | CP-CU16-01 a 05 |
| `calcularFin`: suma de fecha y duración fuera del rango de `LocalDateTime` | Sin CP | Sin CP |
| Disponibilidad: cita relacionada del mismo médico o paciente y con intervalo solapado | CP-CU16-26, 27, 39 | CP-CU16-28 |
| Disponibilidad: se omite la cita excluida al reprogramar o una cita CANCELADA | CP-CU16-29; CP-CU16-31, 32 (cita actual excluida) | CP-CU16-26 a 28 |
| Disponibilidad: cita relacionada activa sin duración, que empieza antes del fin propuesto | CP-CU16-30 | CP-CU16-26 a 29 |
| Reprogramación: estado distinto de PROGRAMADA y CONFIRMADA | CP-CU16-41, 42 | CP-CU16-31, 32 |
| Reprogramación: cita actual sin duración | Sin CP | Sin CP |
| Búsqueda por ID sin resultado | CP-CU16-40, 49 | CP-CU16-31, 46 |
| Cancelación: el estado de dominio impide cancelar la cita | CP-CU16-48 | CP-CU16-46, 47, 53 |

### Correspondencia y límites de cobertura

- El JUnit parametrizado contiene 53 filas identificadas de CP-CU16-01 a CP-CU16-53. Los casos CP-CU16-16 a 18 estaban ausentes de las tablas de diseño; se incorporan arriba. No falta ningún CP ya listado en las tablas al compararlo con las filas parametrizadas.
- CP-CU16-25 prueba la duración JSON `null`; el valor omitido que aparecía en el diseño anterior no tiene una fila parametrizada propia.
- CP-CU16-01, 31, 46 y 53 comprueban directamente el servicio y el estado de las citas; no verifican las respuestas HTTP 201/200. Por eso las tablas ya no atribuyen esos códigos a dichos casos.
- No hay CP parametrizado para reprogramar una cita sin duración ni para el desbordamiento al calcular el fin de una cita. Son ramas existentes en la implementación, fuera de la cobertura actual.

## 6. Ejecución

| Fecha | Commit base | Casos | Resultado |
| --- | --- | --- | --- |
| 10/12/2026 | `c7086e7dd6ef8fa98be289b09c7465f7b368ea8b` | CP-CU16-01 a CP-CU16-53 (53 casos parametrizados) | BUILD SUCCESS (`mvn test`; 53 casos CU16, sin fallos) |
