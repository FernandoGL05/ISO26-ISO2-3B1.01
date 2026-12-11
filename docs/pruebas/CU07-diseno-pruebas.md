# Diseño de pruebas · CU07 Consultar seguimiento y revisiones

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU07 · RF07 (consultar información sobre pruebas de seguimiento y revisiones periódicas) |
| Iteración | IT6 |
| Módulo y nivel | servidor · unitario de dominio y de integración entre servicio y repositorio |
| Responsable | Miguel (issues), pruebas y documentación preparadas por Ernesto Morales Mora |
| Issues | #115 (servidor), #116 (cliente) |
| Fecha de diseño | 11/12/2026, diseño retrospectivo (la implementación original es del 22/11/2026, PR #16) |
| Versión | servidor y cliente 1.6.0-SNAPSHOT (las pruebas no modifican la versión, D-036) |
| Clase JUnit | `servidor/src/test/java/.../servidor/servicio/CU07SeguimientosParametrizadaTest.java` |

Los resultados esperados salen de RF07 y de la ficha del caso de uso: el paciente consulta **solo sus** seguimientos y revisiones, ordenados por la próxima revisión. La fecha prevista **no implica** que exista una cita. No salen de lo que devuelve el código.

## 1. Precondiciones y datos iniciales

- **Consultas (tablas 3 y 4):** repositorio en memoria con cinco seguimientos.
  - `paciente-1` tiene cuatro: `seg-1`, con próxima revisión el 01/03/2027; `seg-9` y `seg-10`, los dos el 15/01/2027; y `seg-3`, sin fecha prevista.
  - `paciente-2` tiene uno: `seg-7`.
  - `paciente-3` no tiene ninguno.
- **Desempate:** `seg-9` y `seg-10` comparten fecha a propósito, y el repositorio (un `ConcurrentHashMap`) los recorre en el orden `seg-9`, `seg-10`. Así el caso CP-CU07-26 solo pasa si el servicio desempata por identificador, en orden alfabético (`seg-10` antes que `seg-9`).
- **Fuera de este diseño:** el control de acceso (solo `PACIENTE` con identidad clínica asociada), la auditoría y los códigos HTTP. Se prueban en `SeguimientosHttpHandlerTest` y en `ClienteSeguimientosHttpTest`.

## 2. Valores de prueba

Abreviaturas de la columna Técnica: CE son clases de equivalencia, VL valores límite y CE-error conjetura de errores.

| Entrada o condición | Clase | Válida/inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `id`, `pacienteId`, `tipoPrueba`, `descripcion` | Texto con contenido | Válida | `seg-1`, `paciente-1`, `TAC`/`RM`/`ECO`, `Control anual` | CE |
| | Nulo, vacío o solo espacios | Inválida | `null`, `""`, `"  "` | CE / VL / CE-error |
| `periodicidadMeses` (opcional) | Sin periodicidad | Válida | `null` | CE |
| | Positiva | Válida | 1 (mínimo), 3, 12 | VL / CE |
| | Cero o negativa | Inválida | 0, -1 | VL |
| `fechaUltimaPrueba`, `fechaProximaRevision` (opcionales) | Con fecha | Válida | 10/01/2026, 10/01/2027 | CE |
| | Sin fecha | Válida | `null` | CE |
| | Próxima revisión anterior a la última prueba | Válida (el dominio no las relaciona) | 01/12/2026 y 01/11/2026 | CE-error |
| `observacionesPreparacion` (opcional) | Sin observaciones | Válida | `null` | CE |
| | Texto con contenido | Válida | `Ayunas 6 h`, `x` (1 carácter) | CE / VL |
| | Vacío o solo espacios | Inválida | `""`, `"   "` | VL / CE-error |
| Registro | Identificador nuevo | Válida | `seg-2` | CE |
| | Identificador repetido | Inválida (conflicto) | `seg-1` otra vez, de otro paciente | CE-error |
| | Seguimiento nulo | Inválida | `null` | CE |
| Paciente consultado | Con varios seguimientos | Válida | `paciente-1` | CE |
| | Con uno | Válida | `paciente-2` | VL |
| | Sin ninguno | Válida (lista vacía) | `paciente-3` | VL |
| Seguimiento consultado | Propio, con o sin fecha | Válida | `seg-1`, `seg-3` | CE |
| | De otro paciente o inexistente | Inválida (404) | `seg-1` consultado por `paciente-2`, `no-existe` | CE / CE-error |

## 3. Estrategia de combinación

- **Each use** para todos los campos del seguimiento: cada valor inválido aparece en un caso en el que el resto de los campos es válido (tabla 1).
- **Todos los opcionales a la vez:** un caso con todos los opcionales nulos (CP-CU07-20) comprueba que ninguno es obligatorio.
- **Orden de la consulta:** se diseñan datos con las tres situaciones que deciden el orden a la vez, en un único caso (CP-CU07-26): fechas distintas, fechas iguales y fecha nula.

## 4. Tabla de casos de prueba

### Tabla 1 · Datos de un seguimiento (`SeguimientoPaciente`)

Si no se indica otra cosa, el seguimiento es `seg-1` de `paciente-1`, `TAC`, `Control anual`, cada 12 meses, con última prueba el 10/01/2026, próxima revisión el 10/01/2027 y observaciones `Ayunas 6 h`.

| Caso | Valor que cambia | Resultado esperado |
| --- | --- | --- |
| CP-CU07-01 | — (todos válidos) | Correcto |
| CP-CU07-02 | periodicidad 1 | Correcto (mínimo) |
| CP-CU07-03 | periodicidad nula | Correcto (opcional) |
| CP-CU07-04 | periodicidad 0 | Error de argumento |
| CP-CU07-05 | periodicidad -1 | Error de argumento |
| CP-CU07-06 | última prueba nula | Correcto |
| CP-CU07-07 | próxima revisión nula | Correcto |
| CP-CU07-08 | observaciones nulas | Correcto |
| CP-CU07-09 | observaciones `""` | Error de argumento |
| CP-CU07-10 | observaciones `"   "` | Error de argumento |
| CP-CU07-11 a 13 | `id` nulo / vacío / espacios | Error de argumento |
| CP-CU07-14 y 15 | `pacienteId` nulo / vacío | Error de argumento |
| CP-CU07-16 y 17 | `tipoPrueba` nulo / espacios | Error de argumento |
| CP-CU07-18 y 19 | `descripcion` nula / vacía | Error de argumento |
| CP-CU07-20 | `RM`, `Revisión única`, todos los opcionales nulos | Correcto |
| CP-CU07-21 | `ECO`, última prueba 01/12/2026 y próxima 01/11/2026 | Correcto: el dominio no exige orden entre fechas |
| CP-CU07-22 | observaciones `x` | Correcto (un carácter) |

En los casos correctos se comprueba que los valores opcionales se guardan tal como llegan.

### Tabla 2 · Registrar un seguimiento (ya existe `seg-1` de `paciente-1`)

| Caso | Situación | Resultado esperado | Seguimientos de paciente-1 / paciente-2 después |
| --- | --- | --- | --- |
| CP-CU07-23 | `seg-2` nuevo de `paciente-1` | Correcto | 2 / 0 |
| CP-CU07-24 | `seg-1` otra vez, ahora de `paciente-2` | Conflicto: no sobrescribe el existente | 1 / 0 |
| CP-CU07-25 | seguimiento nulo | Error | 1 / 0 |

### Tabla 3 · Consultar los seguimientos propios (`consultarSeguimientos`)

| Caso | Paciente | Resultado esperado | Orden esperado |
| --- | --- | --- | --- |
| CP-CU07-26 | paciente-1 | Correcto | seg-10, seg-9 (15/01/2027, desempate por id), seg-1 (01/03/2027), seg-3 (sin fecha, al final) |
| CP-CU07-27 | paciente-2 | Correcto | seg-7 |
| CP-CU07-28 | paciente-3 | Correcto | lista vacía |
| CP-CU07-29 a 31 | nulo / vacío / espacios | Error de argumento | — |

### Tabla 4 · Consultar el detalle (`consultarDetalle`)

| Caso | Paciente | Seguimiento | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU07-32 | paciente-1 | seg-1 | Correcto |
| CP-CU07-33 | paciente-1 | seg-3 (sin fecha prevista) | Correcto |
| CP-CU07-34 | paciente-2 | seg-7 | Correcto |
| CP-CU07-35 | paciente-2 | seg-1 (de paciente-1) | No encontrado (no revela que existe) |
| CP-CU07-36 | paciente-1 | no-existe | No encontrado |
| CP-CU07-37 | paciente-3 | seg-1 | No encontrado |
| CP-CU07-38 | nulo | seg-1 | Error de argumento |
| CP-CU07-39 y 40 | paciente-1 | nulo / espacios | Error de argumento |

## 5. Caja blanca

| Decisión | Verdadero | Falso |
| --- | --- | --- |
| Texto obligatorio nulo o en blanco (`validarObligatorio`, dominio) | CP-CU07-11 a 19 | CP-CU07-01 |
| `periodicidadMeses != null && periodicidadMeses <= 0` | CP-CU07-04, 05 | CP-CU07-01 (positiva), 03 (nula) |
| `observaciones != null && observaciones.isBlank()` | CP-CU07-09, 10 | CP-CU07-01 (con texto), 08 (nulas) |
| Seguimiento nulo al registrar | CP-CU07-25 | CP-CU07-23 |
| `putIfAbsent` encuentra el identificador (repositorio) | CP-CU07-24 | CP-CU07-23 |
| Identificador nulo o en blanco en la consulta | CP-CU07-29 a 31, 38 a 40 | CP-CU07-26 |
| Comparador: fecha nula (`nullsLast`) | CP-CU07-26 (seg-3) | CP-CU07-26 (resto) |
| Comparador: fechas iguales, desempate por id | CP-CU07-26 (seg-9 y seg-10) | CP-CU07-26 (seg-1) |
| El seguimiento no existe (`buscarPorId` vacío) | CP-CU07-36 | CP-CU07-32 |
| El seguimiento es de otro paciente | CP-CU07-35, 37 | CP-CU07-32 a 34 |

### Comprobación con mutaciones

| Mutación (cambio introducido a propósito) | Casos que la detectan |
| --- | --- |
| Admitir periodicidad 0 (`<= 0` → `< 0`) | CP-CU07-04 |
| Admitir observaciones en blanco | CP-CU07-09, 10 |
| No validar la descripción | CP-CU07-18, 19 |
| Poner al principio los seguimientos sin fecha | CP-CU07-26 |
| Ordenar de la revisión más lejana a la más próxima | CP-CU07-26 |
| Quitar el desempate por identificador | CP-CU07-26 |
| Permitir ver el detalle de un seguimiento ajeno | CP-CU07-35, 37 |
| Sobrescribir un seguimiento con el mismo identificador | CP-CU07-24 |
| No filtrar por paciente en el repositorio | CP-CU07-23, 24 y 28, entre otros |
| Quitar la validación del `pacienteId` en el servicio | Ninguno: **mutación equivalente**, porque el repositorio vuelve a validarlo y lanza el mismo error |

## 6. Ejecución

| Fecha | Versión | Comando | Resultado |
| --- | --- | --- | --- |
| 11/12/2026 | 1.6.0-SNAPSHOT | Ejecución local de `CU07SeguimientosParametrizadaTest` | 40 de 40 casos correctos; 9 de 10 mutaciones detectadas (la otra es equivalente) |
| 11/12/2026 | 1.6.0-SNAPSHOT | `mvn -B clean verify` (responsable, antes del PR) | Resultado y cobertura en la descripción del PR y en el CI |
