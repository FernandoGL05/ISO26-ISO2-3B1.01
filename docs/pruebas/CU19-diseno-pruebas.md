# Diseño de pruebas · CU19 Generar informes operativos

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU19 · RF19 (informes operativos de ocupación de agendas, tiempos de espera y cancelaciones) |
| Iteración | IT9 |
| Módulo y nivel | servidor (unitario e integración servicio-repositorios y API) y cliente (unitario e integración con el servidor real) |
| Responsable | Ernesto Morales Mora |
| Issues | #140 (servidor), #141 (cliente) |
| Fecha de diseño | 13/12/2026, antes de integrar el caso de uso |
| Clases JUnit | `CU19InformesOperativosParametrizadaTest`, `InformesOperativosHttpHandlerTest`, `ClienteInformesOperativosHttpTest`, `InformesOperativosIntegracionTest` |

Los resultados esperados salen de RF19 y de las reglas de la decisión D-040, calculados a mano sobre los datos de partida. No salen de lo que devuelve el código.

## 1. Precondiciones y datos iniciales

Reloj fijo: 13/12/2026 a las 10:00. Los lunes del periodo de pruebas son el 30/11, el 14/12 y el 21/12 de 2026.

| Dato | Valor |
| --- | --- |
| Horarios (CU22) | `med-A`: lunes de 08:00 a 10:00 en huecos de 30 min (4 huecos) · `med-B`: lunes de 09:00 a 10:00 en un hueco de 60 min · `med-C`: horario **inactivo** · `sala-1`: horario de **sala** (estos dos no cuentan) |
| Bloqueo (CU17) | `med-A`, 14/12, de 09:00 a 09:30 |
| Citas | `c1` med-A, TAC, 14/12 08:00 · `c2` med-A, TAC, 14/12 08:30, **cancelada** · `c3` Ecografía, 21/12 10:00, **realizada** · `c4` Ecografía, 21/12 11:00 · `c5` Resonancia, 14/12 12:00, **cancelada** · `c6` TAC, 30/11 09:00, **cancelada** · `c7` Mamografía, 15/11 10:00 |
| Lista de espera (CU18) | `e1` URGENTE, entra el 10/12 08:00 → `c1` (4 días) · `e2` ORDINARIA, 04/12 11:00 → `c4` (17 días) · `e3` PREFERENTE, 21/12 10:30 → `c3` (la cita es anterior: se descarta) · `e4` pendiente desde el 12/12 · `e5` pendiente desde el 25/12 · `e6` cancelada · `e7` ORDINARIA, 29/11 09:00 → `c6` (1 día) · `e8` citada con una cita que no existe · `e9` PREFERENTE, 15/11 10:00 → `c7` (0 minutos) |

## 2. Valores de prueba

| Parámetro | Clases de equivalencia | Valores seleccionados | Técnica |
| --- | --- | --- | --- |
| `desde`, `hasta` (presencia) | presentes (válida) · nulo o ausente (no válida) | 2026-12-14 · `null` · parámetro que falta · vacío | CE |
| `desde`, `hasta` (formato en la API) | AAAA-MM-DD válida · otro formato o fecha imposible (no válidas) | 2026-12-14 · `14/12/2026` · `2026-02-30` | CE, conjetura de errores |
| Orden | `desde ≤ hasta` (válida) · `desde > hasta` (no válida) | iguales (1 día) · `desde` un día después | VL |
| Longitud del periodo | 1 a 92 días (válida) · más de 92 (no válida) | 1 · 92 · 93 · 92 con 29 de febrero (2028) · cruce de año | VL, conjetura de errores |
| Días con agenda en el periodo | ninguno · uno · varios | 15/12 a 20/12 · 14/12 · 14/12 a 21/12 | CE |
| Estado de los huecos | libre · ocupado · bloqueado · cita cancelada que no ocupa | c1 · bloqueo · c2 | CE, conjetura de errores |
| Horarios que no cuentan | inactivo · de sala | med-C · sala-1 | CE |
| Espera (minutos) | positiva · 0 · negativa (no válida) | 4 y 17 días · 0 min · −30 min | CE, VL |
| Entrada de la lista | citada · pendiente (antes o después del fin del periodo) · cancelada · cita inexistente | e1, e4, e5, e6, e8 | CE, conjetura de errores |
| Cita respecto al periodo | dentro · antes · después | c1 · c6 · c4 | CE |
| Porcentaje (numerador/denominador) | denominador 0 (`null`) · 0 % · 100 % · redondeo hacia arriba y hacia abajo | 0/0 · 0/5 · 5/5 · 1/3 · 2/3 · 1/8 | VL, CE |
| Parámetros de la API | solo `desde` y `hasta` · desconocido · repetido · sin `=` · demasiado largo | `otro=1` · `desde` dos veces · `desde&hasta=…` · 300 caracteres | conjetura de errores |
| Sesión y rol | ADMISION · sin sesión · sesión no válida · otro rol | `admision` · sin cabecera · `otro` · `medico` | CE |
| Método HTTP | GET · otro | GET · POST | CE |

## 3. Estrategia de combinación

- **Servicio (tablas 1 a 5):** *each use*. Cada fila cambia un único valor del periodo respecto a un caso válido, y los datos de partida ya combinan todos los estados de huecos, citas y entradas. Así cada valor no válido se prueba por separado y se sabe qué lo hace fallar.
- **API (tabla 6):** *each use* sobre método, consulta y sesión, partiendo de la petición válida CP-CU19-34.
- **Cliente (tabla 7):** *each use* de los códigos HTTP de respuesta y de las validaciones de URL, token y fechas.
- En JUnit, cada fila de `@CsvSource` es un caso.

## 4. Tabla de casos de prueba

### Tabla 1 · Validación del periodo (`CU19InformesOperativosParametrizadaTest`)

| Caso | desde | hasta | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU19-01 | 2026-12-14 | 2026-12-14 | Informe (1 día) |
| CP-CU19-02 | null | 2026-12-14 | `IllegalArgumentException` |
| CP-CU19-03 | 2026-12-14 | null | `IllegalArgumentException` |
| CP-CU19-04 | null | null | `IllegalArgumentException` |
| CP-CU19-05 | 2026-12-15 | 2026-12-14 | `IllegalArgumentException` |
| CP-CU19-06 | 2026-12-01 | 2027-03-02 | Informe (92 días) |
| CP-CU19-07 | 2026-12-01 | 2027-03-03 | `IllegalArgumentException` (93 días) |
| CP-CU19-08 | 2026-12-31 | 2027-01-01 | Informe (cruce de año) |
| CP-CU19-09 | 2028-02-01 | 2028-05-02 | Informe (92 días con el 29/02) |

### Tabla 2 · Ocupación de agendas

| Caso | Periodo | Libres | Ocupados | Bloqueados | % global | % med-A |
| --- | --- | --- | --- | --- | --- | --- |
| CP-CU19-10 | 14/12 | 3 | 1 | 1 | 25.00 | 33.33 |
| CP-CU19-11 | 15/12 a 20/12 | 0 | 0 | 0 | null | null |
| CP-CU19-12 | 14/12 a 21/12 | 8 | 1 | 1 | 11.11 | 14.29 |
| CP-CU19-13 | 21/12 | 5 | 0 | 0 | 0.00 | 0.00 |
| CP-CU19-14 | 30/11 | 5 | 0 | 0 | 0.00 | 0.00 |

En todos los casos la lista de médicos es exactamente `med-A, med-B`: ni el horario inactivo ni el de sala cuentan.

### Tabla 3 · Tiempos de espera (en días)

| Caso | Periodo | Esperas | Media | Mín. | Máx. | Pendientes | Descartadas | URG/PREF/ORD |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| CP-CU19-15 | 01/12 a 31/12 | 2 | 10.50 | 4.00 | 17.00 | 2 | 1 | 1/0/1 |
| CP-CU19-16 | 14/12 | 1 | 4.00 | 4.00 | 4.00 | 1 | 0 | 1/0/0 |
| CP-CU19-17 | 15/12 a 20/12 | 0 | null | null | null | 1 | 0 | 0/0/0 |
| CP-CU19-18 | 30/11 | 1 | 1.00 | 1.00 | 1.00 | 0 | 0 | 0/0/1 |
| CP-CU19-19 | 21/12 | 1 | 17.00 | 17.00 | 17.00 | 1 | 1 | 0/0/1 |
| CP-CU19-19b | 15/11 | 1 | 0.00 | 0.00 | 0.00 | 0 | 0 | 0/1/0 |

### Tabla 4 · Cancelaciones

| Caso | Periodo | Citas | Canceladas | % | Por tipo (total:canceladas:%) |
| --- | --- | --- | --- | --- | --- |
| CP-CU19-20 | 01/12 a 31/12 | 5 | 2 | 40.00 | Ecografía 2:0:0.00 · Resonancia 1:1:100.00 · TAC 2:1:50.00 |
| CP-CU19-21 | 14/12 | 3 | 2 | 66.67 | Resonancia 1:1:100.00 · TAC 2:1:50.00 |
| CP-CU19-22 | 15/12 a 20/12 | 0 | 0 | null | (vacío) |
| CP-CU19-23 | 21/12 | 2 | 0 | 0.00 | Ecografía 2:0:0.00 |
| CP-CU19-24 | 30/11 | 1 | 1 | 100.00 | TAC 1:1:100.00 |

### Tabla 5 · Cálculo del porcentaje

| Caso | Numerador | Denominador | Esperado |
| --- | --- | --- | --- |
| CP-CU19-25 | 1 | 3 | 33.33 |
| CP-CU19-26 | 2 | 3 | 66.67 |
| CP-CU19-27 | 0 | 5 | 0.00 |
| CP-CU19-28 | 5 | 5 | 100.00 |
| CP-CU19-29 | 0 | 0 | null |
| CP-CU19-30 | 1 | 8 | 12.50 |

Casos sueltos: CP-CU19-31 (dependencias nulas: `NullPointerException`), CP-CU19-32 (repositorios sin `listarTodas()`: `UnsupportedOperationException`) y CP-CU19-33 (sin médicos ni datos: listas vacías y porcentajes `null`).

### Tabla 6 · API HTTP (`InformesOperativosHttpHandlerTest`)

| Caso | Petición | Sesión | Esperado |
| --- | --- | --- | --- |
| CP-CU19-34 | `GET ?desde=2026-12-14&hasta=2026-12-14` | admision | 200 |
| CP-CU19-35 | igual | sin cabecera | 401 |
| CP-CU19-36 | igual | sesión no válida | 401 |
| CP-CU19-37 | igual | medico | 403 (auditado) |
| CP-CU19-38 | `POST` | admision | 405 con `Allow: GET` |
| CP-CU19-39 | sin parámetros | admision | 400 |
| CP-CU19-40 / 41 | solo `desde` / solo `hasta` | admision | 400 |
| CP-CU19-42 | `desde=14/12/2026` | admision | 400 |
| CP-CU19-43 | `desde` posterior a `hasta` | admision | 400 |
| CP-CU19-44 | 93 días | admision | 400 |
| CP-CU19-45 | parámetro desconocido | admision | 400 |
| CP-CU19-46 | `desde` repetido | admision | 400 |
| CP-CU19-47 / 48 | `desde` sin `=` / vacío | admision | 400 |
| CP-CU19-49 | `desde=2026-02-30` | admision | 400 |
| CP-CU19-50 | fallo interno del autorizador | — | 500 |
| CP-CU19-51 | informe correcto | admision | JSON con los tres apartados, texto escapado, `Cache-Control: no-store` y auditoría `GENERAR_INFORME_OPERATIVO` con el periodo |
| CP-CU19-52 | rechazo por rol / sin sesión / ruta desconocida | — | Solo se audita el rechazo por rol · 404 |
| CP-CU19-53 | `leerParametros` | — | Acepta los dos parámetros en cualquier orden; rechaza nulo, vacío, `=x` y más de 256 caracteres |

### Tabla 7 · Cliente (`ClienteInformesOperativosHttpTest`) e integración (`InformesOperativosIntegracionTest`)

| Caso | Entrada | Esperado |
| --- | --- | --- |
| CP-CU19-54 | `generar(14/12, 21/12)` | `GET /api/informes-operativos?desde=2026-12-14&hasta=2026-12-21` con `Bearer` |
| CP-CU19-55 a 58 | el servidor responde 400, 401, 403 o 500 | Se devuelve el código sin lanzar excepción |
| CP-CU19-59 | fechas nulas o `desde > hasta` | `IllegalArgumentException` sin llamar al servidor |
| CP-CU19-60 a 63 | URL `ftp`, token con espacios, URL nula, URL con consulta | `IllegalArgumentException` |
| CP-CU19-64 | código HTTP 99 o 600, cuerpo nulo | Excepción |
| CP-CU19-65 | servidor real: admin crea un horario (CU22), admisión genera el informe, un médico lo intenta y se pide un periodo de 93 días | 200 con 4 huecos libres del médico, 403, 400 y auditoría con el periodo |

## 5. Caja blanca

| Decisión | Verdadero | Falso |
| --- | --- | --- |
| `desde == null \|\| hasta == null` | CP-CU19-02 a 04 | CP-CU19-01 |
| `desde.isAfter(hasta)` | CP-CU19-05 | CP-CU19-01 |
| `dias > 92` | CP-CU19-07 | CP-CU19-06, 09 |
| Horario de médico y activo | med-A, med-B | med-C, sala-1 (todos los casos de la tabla 2) |
| Entrada `PENDIENTE` y entró antes del fin | e4 en CP-CU19-15 a 17 | e5 en CP-CU19-16 |
| Entrada no `CITADA` | e6 | e1 |
| Cita inexistente o fuera del periodo | e8, e7 en CP-CU19-15 | e1 en CP-CU19-16 |
| `minutos < 0` | e3 en CP-CU19-15 y 19 | e9 (0 min) en CP-CU19-19b |
| Cita cancelada | c2, c5, c6 | c1, c3, c4 |
| `denominador == 0` | CP-CU19-29, 11, 17, 22 | CP-CU19-25 a 28 |
| Parámetro desconocido / repetido / sin `=` | CP-CU19-45 / 46 / 47 | CP-CU19-34 |
| Autenticado / permitido | CP-CU19-34 | CP-CU19-35, 36 / 37 |

### Comprobación con mutaciones

| Mutación (cambio introducido a propósito) | Casos que la detectan |
| --- | --- |
| Invertir `desde.isAfter(hasta)` | 11 casos (todos los periodos de más de un día) |
| `dias >= 92` en lugar de `> 92` | CP-CU19-06, 09 |
| No sumar 1 al contar los días | CP-CU19-07, 44 |
| Contar horarios inactivos | Tabla 2 |
| Contar horarios de sala | Tabla 2 |
| Contar los bloqueados en el denominador de la ocupación | CP-CU19-10, 12 |
| Contar todos los pendientes, sin mirar la fecha | CP-CU19-16 a 19b |
| Descartar también las esperas de 0 minutos | CP-CU19-19b |
| No descartar las esperas negativas | CP-CU19-15, 19 |
| Contar también las entradas canceladas | 19 casos (la entrada cancelada no tiene cita y el informe falla) |
| Olvidar el fin del periodo / el inicio del periodo | 6 casos / 8 casos |
| Contar como cancelada cualquier cita no realizada | CP-CU19-20, 21, 23 y 51 |
| `denominador <= 1` en lugar de `== 0` | CP-CU19-20, 21, 24 y 51 |
| Redondear hacia abajo | CP-CU19-12, 21 y 26 |
| Tomar el mínimo como máximo | CP-CU19-15 |
| Admitir parámetros repetidos | CP-CU19-46 |
| Admitir parámetros desconocidos | CP-CU19-45 |
| No auditar el rechazo por rol | CP-CU19-52 |
| No comprobar si la cita existe | 19 casos |

Las 20 mutaciones quedan detectadas. La de las esperas de 0 minutos sobrevivía al principio y por eso se añadió el caso CP-CU19-19b.

## 6. Ejecución

| Fecha | Comando | Resultado |
| --- | --- | --- |
| 13/12/2026 | Ejecución local de las cuatro clases | 33 + 1 casos del servicio, 20 de la API, 12 del cliente y 1 de integración, todos correctos; 20 de 20 mutaciones detectadas |
| 13/12/2026 | `mvn clean verify` (responsable, antes del PR) | Resultado y cobertura en la descripción del PR y en el CI |
