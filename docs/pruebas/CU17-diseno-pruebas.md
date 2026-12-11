# Diseño de pruebas · CU17 Gestionar agendas diarias

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU17 · RF17 (gestionar las agendas diarias de los médicos) |
| Iteración | IT3 (cierre de la iteración) |
| Módulo y nivel | servidor · unitario y de integración entre servicio y repositorios |
| Responsable | Ernesto Morales Mora |
| Issues | #94 (servidor), #95 (cliente) |
| Fecha de diseño | 09/12/2026, antes de integrar el caso de uso |
| Versión | cliente y servidor 1.3.0 |
| Clase JUnit | `servidor/src/test/java/.../servidor/servicio/CU17AgendasDiariasParametrizadaTest.java` |

Los resultados esperados salen de RF17, de la ficha del caso de uso y de la decisión D-033, no de lo que devuelve el código.

## 1. Precondiciones y datos iniciales

- Reloj fijo: hoy es el miércoles 09/12/2026.
- Horarios de `medico-1` configurados en CU22, con huecos de 30 minutos:
  - Lunes de 08:00 a 12:00 y de 16:00 a 18:00 (12 huecos).
  - Martes y miércoles de 08:00 a 10:00.
  - Jueves de 08:00 a 10:00, **inactivo**.
  - Viernes sin horario.
- Citas de `medico-1` el lunes 14/12: `cita-1` a las 09:00 (30 min), `cita-2` a las 10:00 **cancelada** y `cita-3` a las 11:00 **sin duración** (ocupa la duración del hueco, 30 min).
- Repositorio de bloqueos vacío antes de cada caso.
- El control de acceso (solo ADMISION), la auditoría y los códigos HTTP se prueban en `AgendasDiariasHttpHandlerTest` y en la integración del cliente (`AgendasDiariasIntegracionTest`), fuera de este diseño.

## 2. Valores de prueba

CE: clases de equivalencia. VL: valores límite. CE-error: conjetura de errores.

| Entrada o condición | Clase | Válida/inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Texto con contenido | Válida | `medico-1`, `medico-2` (sin horarios) | CE |
| | Nulo, vacío, solo espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `fecha` (consulta) | Día con horario activo | Válida | lunes 14/12 | CE |
| | Día con horario inactivo o sin horario | Válida (agenda vacía) | jueves 17/12, viernes 18/12 | CE |
| | Fecha pasada | Válida (solo consulta) | lunes 07/12 | CE |
| | Nula | Inválida | `null` | CE |
| `fecha` (bloqueo) | Hoy o posterior | Válida | 09/12 (hoy), 14/12 | VL / CE |
| | Anterior a hoy | Inválida | 08/12 (hoy − 1) | VL |
| | Nula | Inválida | `null` | CE |
| Franja `[horaInicio, horaFin)` | Dentro de una franja del horario | Válida | 08:00–09:00, 08:00–08:30, 11:30–12:00, 16:00–18:00 | CE / VL |
| | Fuera del horario | Inválida | 07:59–08:30, 11:30–12:01, 12:00–16:00 | VL / CE |
| | Inicio igual o posterior al fin | Inválida | 08:00–08:00, 09:00–08:00 | VL / CE |
| | Hora nula | Inválida | inicio `null` | CE |
| `motivo` | 1 a 200 caracteres | Válida | texto corto, 200 caracteres | CE / VL |
| | Vacío o más de 200 | Inválida | `null`, `""`, `"   "`, 201 caracteres | CE / VL |
| Citas en la franja | Sin solape | Válida | 08:30–09:00 (termina al empezar la cita), 09:30–10:00 (empieza al terminar) | VL |
| | Con solape | Inválida | 09:00–09:30, 08:30–09:01 (1 min) | CE / VL |
| | Cita cancelada | Válida | 10:00–10:30 | CE-error |
| | Cita sin duración | Inválida | 11:15–11:45 | CE-error |
| Otro bloqueo | Solapado y activo | Inválida | 16:30–17:30 sobre 16:00–17:00 | CE |
| | Contiguo | Válida | 17:00–17:30 | VL |
| | Anulado | Válida | 16:30–17:30 con el anterior anulado | CE-error |
| `bloqueoId` (anular) | Bloqueo activo | Válida | existente | CE |
| | Ya anulado / inexistente | Inválida | existente anulado, `BLQ-NO-EXISTE` | CE |
| | Nulo o vacío | Inválida | `null`, `""` | CE / VL |

## 3. Estrategia de combinación

- **Consulta (tabla 1):** *each use*. Cada clase de `medicoId` y de `fecha` aparece al menos una vez; las inválidas se prueban de una en una con la otra entrada válida.
- **Bloqueo (tabla 2):** *each use* con valores límite en las horas, la fecha y la longitud del motivo. Cada valor no válido se prueba solo, con el resto válidos, para saber qué regla lo rechaza. Las reglas de conflicto (citas) se prueban con valores límite de solape, porque es donde se esconden los errores de comparación (`<` frente a `<=`).
- **Solape entre bloqueos (tabla 3):** todas las combinaciones relevantes de posición (solapado o contiguo) y estado del bloqueo existente (activo o anulado).
- **Anulación (tabla 4):** un caso por cada clase de `bloqueoId`.

## 4. Tabla de casos de prueba

Resultados: OK = la operación termina bien. ERROR_ARGUMENTO = `IllegalArgumentException` (HTTP 400). ERROR_ESTADO = `IllegalStateException` (HTTP 409). ERROR_NO_ENCONTRADO = `NoSuchElementException` (HTTP 404). En los errores se comprueba además que no se ha guardado ningún bloqueo.

### Tabla 1 · Consultar la agenda diaria (`ServicioAgendasDiarias.consultarAgendaDiaria`)

| ID | Médico | Fecha | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU17-01 | medico-1 | lunes 14/12 | CE | OK: 12 huecos, 2 OCUPADOS (09:00 y 11:00), 10 LIBRES; la cita cancelada no ocupa |
| CP-CU17-02 | medico-1 | jueves 17/12 (horario inactivo) | CE | OK: 0 huecos |
| CP-CU17-03 | medico-1 | viernes 18/12 (sin horario) | CE | OK: 0 huecos |
| CP-CU17-04 | medico-2 | lunes 14/12 | CE | OK: 0 huecos |
| CP-CU17-05 | null | lunes 14/12 | CE | ERROR_ARGUMENTO |
| CP-CU17-06 | "" | lunes 14/12 | VL | ERROR_ARGUMENTO |
| CP-CU17-07 | "   " | lunes 14/12 | CE-error | ERROR_ARGUMENTO |
| CP-CU17-08 | medico-1 | null | CE | ERROR_ARGUMENTO |
| CP-CU17-09 | medico-1 | lunes 07/12 (pasado) | CE | OK: 12 huecos, 0 ocupados |

### Tabla 2 · Bloquear una franja (`ServicioAgendasDiarias.bloquearFranja`)

| ID | Médico | Fecha | Franja | Motivo | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- |
| CP-CU17-10 | medico-1 | 14/12 | 08:00–09:00 | Reunión de servicio | CE | OK, los huecos aparecen BLOQUEADOS |
| CP-CU17-11 | medico-1 | 14/12 | 08:00–08:30 | Reunión | VL | OK (empieza con el horario) |
| CP-CU17-12 | medico-1 | 14/12 | 11:30–12:00 | Reunión | VL | OK (termina con el horario) |
| CP-CU17-13 | medico-1 | 14/12 | 07:59–08:30 | Reunión | VL | ERROR_ARGUMENTO (fuera de horario) |
| CP-CU17-14 | medico-1 | 14/12 | 11:30–12:01 | Reunión | VL | ERROR_ARGUMENTO (fuera de horario) |
| CP-CU17-15 | medico-1 | 14/12 | 12:00–16:00 | Reunión | CE | ERROR_ARGUMENTO (entre dos franjas) |
| CP-CU17-16 | medico-1 | 14/12 | 16:00–18:00 | Formación | CE | OK (segunda franja completa) |
| CP-CU17-17 | medico-1 | 09/12 (hoy) | 08:00–08:30 | Imprevisto | VL | OK |
| CP-CU17-18 | medico-1 | 08/12 (hoy − 1) | 08:00–08:30 | Imprevisto | VL | ERROR_ARGUMENTO (fecha pasada) |
| CP-CU17-19 | medico-1 | 14/12 | 08:00–08:30 | null | CE | ERROR_ARGUMENTO |
| CP-CU17-20 | medico-1 | 14/12 | 08:00–08:30 | "" | VL | ERROR_ARGUMENTO |
| CP-CU17-21 | medico-1 | 14/12 | 08:00–08:30 | "   " | CE-error | ERROR_ARGUMENTO |
| CP-CU17-22 | medico-1 | 14/12 | 08:00–08:30 | 200 caracteres | VL | OK |
| CP-CU17-23 | medico-1 | 14/12 | 08:00–08:30 | 201 caracteres | VL | ERROR_ARGUMENTO |
| CP-CU17-24 | medico-1 | 14/12 | 08:00–08:00 | Reunión | VL | ERROR_ARGUMENTO |
| CP-CU17-25 | medico-1 | 14/12 | 09:00–08:00 | Reunión | CE | ERROR_ARGUMENTO |
| CP-CU17-26 | medico-1 | 14/12 | null–08:30 | Reunión | CE | ERROR_ARGUMENTO |
| CP-CU17-27 | medico-1 | null | 08:00–08:30 | Reunión | CE | ERROR_ARGUMENTO |
| CP-CU17-28 | null | 14/12 | 08:00–08:30 | Reunión | CE | ERROR_ARGUMENTO |
| CP-CU17-29 | medico-1 | 14/12 | 09:00–09:30 | Reunión | CE | ERROR_ESTADO (coincide con `cita-1`) |
| CP-CU17-30 | medico-1 | 14/12 | 08:30–09:01 | Reunión | VL | ERROR_ESTADO (1 min de solape) |
| CP-CU17-31 | medico-1 | 14/12 | 08:30–09:00 | Reunión | VL | OK (termina cuando empieza la cita) |
| CP-CU17-32 | medico-1 | 14/12 | 09:30–10:00 | Reunión | VL | OK (empieza cuando termina la cita) |
| CP-CU17-33 | medico-1 | 14/12 | 10:00–10:30 | Reunión | CE-error | OK (la cita está cancelada) |
| CP-CU17-34 | medico-1 | 14/12 | 11:15–11:45 | Reunión | CE-error | ERROR_ESTADO (cita sin duración: ocupa 30 min) |

### Tabla 3 · Solape con otro bloqueo (existe uno el 14/12 de 16:00 a 17:00)

| ID | Nueva franja | Bloqueo existente | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU17-35 | 16:30–17:30 | activo | CE | ERROR_ESTADO, sigue habiendo un solo bloqueo |
| CP-CU17-36 | 17:00–17:30 | activo | VL | OK (contiguo) |
| CP-CU17-37 | 16:30–17:30 | anulado | CE-error | OK |

### Tabla 4 · Anular un bloqueo (existe uno activo el 14/12 de 08:00 a 09:00)

| ID | Bloqueo | Anulado antes | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU17-38 | existente | no | CE | OK: antes hay 2 huecos BLOQUEADOS y después 0 |
| CP-CU17-39 | existente | sí | CE | ERROR_ESTADO |
| CP-CU17-40 | BLQ-NO-EXISTE | no | CE | ERROR_NO_ENCONTRADO |
| CP-CU17-41 | null | no | CE | ERROR_ARGUMENTO |
| CP-CU17-42 | "" | no | VL | ERROR_ARGUMENTO |

## 5. Caja blanca

Criterio: cada decisión toma los valores verdadero y falso. En las decisiones compuestas se razona MC/DC.

| Método | Decisión | Verdadera | Falsa |
| --- | --- | --- | --- |
| `ServicioAgendasDiarias.validarTexto` | `valor == null \|\| valor.isBlank()` | CP-05 (A=V), CP-06 y CP-07 (A=F, B=V) | CP-01 (A=F, B=F) |
| `ServicioAgendasDiarias.validarFecha` | `fecha == null` | CP-08 | CP-01 |
| `horariosDelDia` | horario activo | CP-01 | CP-02 (jueves inactivo) |
| | mismo día de la semana | CP-01 | CP-03 (viernes) |
| `citasActivasDelDia` | estado distinto de CANCELADA | CP-29 | CP-33 (cita cancelada) |
| | cita del mismo día | CP-01 | `ServicioAgendasDiariasTest` (cita de otro día) |
| Bucle de huecos | `!(inicio + duración).isAfter(fin)` | CP-01 (genera 12 huecos) | CP-01 (para al llegar a 12:00 y a 18:00) |
| | `(inicio + duración).isAfter(inicio)` | CP-01 | `ServicioAgendasDiariasTest` (franja que acaba a las 23:59) |
| `construirHueco` | hay cita en el hueco | CP-01 (09:00 y 11:00) | CP-01 (resto) |
| | hay bloqueo en el hueco | CP-10, CP-38 | CP-01 |
| `seSolapa` (cita y franja) | `inicioCita < fin && inicio < finCita` | CP-29, CP-30 (A=V, B=V) | CP-31 (A=F: la cita empieza en el fin), CP-32 (B=F: la franja empieza en el fin de la cita) |
| | cita sin duración (usa la del hueco) | CP-34 | CP-29 |
| `BloqueoAgenda` (constructor) | `fecha == null` | CP-27 | CP-10 |
| | `horaInicio/horaFin nula \|\| !inicio.isBefore(fin)` | CP-26 (nula), CP-24 (igual), CP-25 (invertida) | CP-10 |
| | motivo vacío | CP-19, CP-20, CP-21 | CP-10 |
| | `motivo.length() > 200` | CP-23 | CP-22 |
| `bloquearFranja` | `fecha.isBefore(hoy)` | CP-18 | CP-17 |
| | ningún horario contiene la franja | CP-13, CP-14, CP-15 | CP-11, CP-12, CP-16 |
| | solapa con un bloqueo activo | CP-35 | CP-36, CP-37 |
| | solapa con una cita activa | CP-29, CP-30, CP-34 | CP-31, CP-32, CP-33 |
| `BloqueoAgenda.seSolapaCon` | `activo && inicioB < fin && inicio < finB` | CP-35 | CP-37 (activo=F), CP-36 (tercera=F), `BloqueoAgendaTest` (segunda=F) |
| `BloqueoAgenda.anular` | ya anulado | CP-39 | CP-38 |
| `consultarBloqueo` | identificador vacío | CP-41, CP-42 | CP-38 |
| | no existe | CP-40 | CP-38 |

**Comprobación de las pruebas:** se introdujeron seis defectos a propósito (fecha pasada, límite final del horario, borde de solape con citas, longitud del motivo, citas canceladas y duración por defecto de las citas). En todos los casos falló al menos un caso parametrizado, el que cubre esa regla (CP-18, CP-14, CP-38 a 42, CP-22, CP-01 y CP-33, CP-34).

## 6. Ejecución

| Fecha | Commit base | Casos | Resultado |
| --- | --- | --- | --- |
| 09/12/2026, 14:54 | develop `e37f4f7` + rama `feature/CU17-gestionar-agendas-diarias` (`5613896`) | CP-CU17-01 a CP-CU17-42 | Superados 42/42. `mvn -B clean verify` en local: servidor 530 tests y cliente 83, sin fallos ni omitidos; JaCoCo «All coverage checks have been met» (líneas: servidor 84,7 %, cliente 79,0 %). Clases de CU17: `ServicioAgendasDiarias`, `BloqueoAgenda` y `AgendasDiariasHttpHandler` al 100 % de líneas. BUILD SUCCESS |
