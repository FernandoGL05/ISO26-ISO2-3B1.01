# Diseño de pruebas · CU09 Generar necesidad de cita de seguimiento

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU09 · RF09 (generar automáticamente la necesidad de nuevas citas a partir del seguimiento prescrito) |
| Iteración | IT6 |
| Módulo y nivel | servidor · unitario y de integración entre servicio y repositorios |
| Responsable | Ernesto Morales Mora |
| Issues | #118 (servidor), #119 (cliente) |
| Fecha de diseño | 11/12/2026, diseño retrospectivo (la implementación original es del 22/11/2026, PR #19) |
| Versión | servidor y cliente 1.6.0-SNAPSHOT (las pruebas no modifican la versión, D-036) |
| Clase JUnit | `servidor/src/test/java/.../servidor/servicio/CU09SeguimientosPeriodicosParametrizadaTest.java` |

Los resultados esperados salen de RF09, de la ficha del caso de uso y de las decisiones D-003 y D-007. No salen de lo que devuelve el código. RF09 dice que el seguimiento prescrito genera **necesidades** de cita, y no citas: la asignación corresponde a Admisión.

## 1. Precondiciones y datos iniciales

- **Reloj fijo:** hoy es el viernes 11/12/2026.
- **Horizontes:** el horizonte inicial es de 12 meses (hasta el 11/12/2027) y el máximo de 120 meses (hasta el 11/12/2036). Son los valores que usa `AplicacionServidor`.
- **Vínculos médico-paciente** (política `PoliticaPrescripcionSeguimiento`):
  - `medico-1` está vinculado con `paciente-1` y `paciente-2`;
  - `medico-2` está vinculado con `paciente-3`;
  - `paciente-9` no está vinculado con nadie.
- **Repositorios:** prescripciones y necesidades en memoria, vacíos antes de cada caso. Los identificadores son deterministas (`id-1`, `id-2`…).
- **Fuera de este diseño:** el control de acceso (solo `MEDICO` con identidad clínica asociada), la auditoría y los códigos HTTP. Se prueban en `PrescripcionesSeguimientoHttpHandlerTest` y en `ClienteSeguimientoPeriodicoHttpTest`.

## 2. Valores de prueba

Abreviaturas de la columna Técnica: CE son clases de equivalencia, VL valores límite y CE-error conjetura de errores.

| Entrada o condición | Clase | Válida/inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Texto con contenido | Válida | `medico-1`, `medico-2`, `medico-3` (sin prescripciones) | CE |
| | Nulo, vacío o solo espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `pacienteId` | Vinculado con el médico | Válida | `paciente-1`, `paciente-2` | CE |
| | No vinculado | Inválida (403) | `paciente-9` | CE |
| | Nulo o vacío | Inválida | `null`, `""` | CE / VL |
| `tipoPrueba`, `motivoClinico` | Texto con contenido | Válida | `TAC`, `RM`, `ECO`; `Control de nódulo` | CE |
| | Nulo, vacío o solo espacios | Inválida | `null`, `""`, `"  "` | CE / VL / CE-error |
| `periodicidadMeses` | Positiva | Válida | 1 (mínimo), 3, 6, 12, 120 | VL / CE |
| | Cero o negativa | Inválida | 0, -1 | VL |
| `fechaPrimeraRevision` | Entre hoy y hoy + 120 meses | Válida | 11/12/2026 (hoy), 12/12/2026, 11/12/2036 (máximo) | VL |
| | Anterior a hoy | Inválida | 10/12/2026 | VL |
| | Posterior al horizonte máximo | Inválida | 12/12/2036 | VL |
| | Nula | Inválida | `null` | CE |
| | Día 31 o 29/02 (fin de mes y año bisiesto) | Válida | 31/01/2027, 31/12/2026, 31/03/2027, 29/02/2028 | CE-error |
| `prioridad` | Valor del enumerado | Válida | `URGENTE`, `PREFERENTE`, `ORDINARIA` | CE (todos los valores) |
| | Nula | Inválida | `null` | CE |
| `fechaLimite` (ampliar) | Hasta hoy + 120 meses | Válida | 11/12/2026, 14/12/2027, 15/12/2027, 15/06/2028, 11/12/2036 | VL |
| | Posterior al máximo o nula | Inválida | 12/12/2036, `null` | VL / CE |
| Prescripción consultada | Propia | Válida | P1 de `medico-1` | CE |
| | De otro médico o inexistente | Inválida (404) | P1 consultada por `medico-2`, `no-existe` | CE / CE-error |
| Ampliar dos veces seguidas | Mismo límite | Válida, sin duplicados | 15/06/2028 dos veces | CE-error |
| Horizontes del servicio | `1 ≤ inicial ≤ máximo ≤ 120` | Válida | (12, 120), (1, 1), (120, 120) | VL |
| | Fuera de rango | Inválida | (0, 12), (13, 12), (12, 121), (12, 0) | VL |

## 3. Estrategia de combinación

- **Each use** para los campos de texto, la periodicidad, la prioridad y la fecha: cada valor inválido aparece en un caso en el que todos los demás campos son válidos. Así, si el caso falla, se sabe qué campo lo ha provocado.
- **Pairwise** entre la periodicidad y la fecha de la primera revisión, porque juntas deciden cuántas necesidades se generan (CP-CU09-01 a 05, 11, 22 y 23).
- **Todas las combinaciones** que interesan en las fechas especiales: fin de mes con periodicidad 1 y 2, año bisiesto con periodicidad 1 y 12 (tabla 2).
- **Orden de las validaciones:** un caso combina un paciente no vinculado con una fecha pasada (CP-CU09-25) para comprobar que los datos se validan antes de consultar la política.

## 4. Tabla de casos de prueba

### Tabla 1 · Registrar una prescripción (`registrarPrescripcion`)

Columna «Necesidades»: número de necesidades de cita generadas automáticamente dentro del horizonte inicial (hasta el 11/12/2027, incluido).

| Caso | Médico | Paciente | Tipo | Motivo | Periodicidad | 1.ª revisión | Prioridad | Resultado esperado | Necesidades |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| CP-CU09-01 | medico-1 | paciente-1 | TAC | Control de nódulo | 1 | 11/12/2026 (hoy) | ORDINARIA | Prescripción ACTIVA | 13 |
| CP-CU09-02 | medico-1 | paciente-1 | RM | Control de lesión | 3 | 15/01/2027 | ORDINARIA | ACTIVA | 4 |
| CP-CU09-03 | medico-1 | paciente-1 | TAC | Revisión anual | 12 | 12/12/2026 | ORDINARIA | ACTIVA (la 2.ª cae el 12/12/2027, fuera) | 1 |
| CP-CU09-04 | medico-1 | paciente-1 | TAC | Revisión anual | 12 | 11/12/2026 | ORDINARIA | ACTIVA (la 2.ª cae justo en el límite) | 2 |
| CP-CU09-05 | medico-1 | paciente-1 | TAC | Revisión lejana | 6 | 11/12/2036 (máximo) | ORDINARIA | ACTIVA, sin necesidades todavía | 0 |
| CP-CU09-06 | medico-1 | paciente-1 | TAC | Revisión lejana | 6 | 12/12/2036 | ORDINARIA | Error de argumento | — |
| CP-CU09-07 | medico-1 | paciente-1 | TAC | Revisión pasada | 6 | 10/12/2026 | ORDINARIA | Error de argumento | — |
| CP-CU09-08 | medico-1 | paciente-1 | TAC | Sin fecha | 6 | nula | ORDINARIA | Error de argumento | — |
| CP-CU09-09 | medico-1 | paciente-1 | TAC | — | 0 | hoy | ORDINARIA | Error de argumento | — |
| CP-CU09-10 | medico-1 | paciente-1 | TAC | — | -1 | hoy | ORDINARIA | Error de argumento | — |
| CP-CU09-11 | medico-1 | paciente-1 | TAC | Periodicidad alta | 120 | hoy | ORDINARIA | ACTIVA | 1 |
| CP-CU09-12 a 14 | nulo / vacío / espacios | paciente-1 | TAC | Control | 1 | hoy | ORDINARIA | Error de argumento | — |
| CP-CU09-15 y 16 | medico-1 | nulo / vacío | TAC | Control | 1 | hoy | ORDINARIA | Error de argumento | — |
| CP-CU09-17 y 18 | medico-1 | paciente-1 | nulo / espacios | Control | 1 | hoy | ORDINARIA | Error de argumento | — |
| CP-CU09-19 y 20 | medico-1 | paciente-1 | TAC | nulo / vacío | 1 | hoy | ORDINARIA | Error de argumento | — |
| CP-CU09-21 | medico-1 | paciente-1 | TAC | Control | 1 | hoy | nula | Error de argumento | — |
| CP-CU09-22 | medico-1 | paciente-2 | TAC | Control urgente | 6 | hoy | URGENTE | ACTIVA | 3 |
| CP-CU09-23 | medico-1 | paciente-2 | ECO | Control | 6 | hoy | PREFERENTE | ACTIVA | 3 |
| CP-CU09-24 | medico-1 | paciente-9 | TAC | Control | 6 | hoy | ORDINARIA | Prescripción no permitida (403) | — |
| CP-CU09-25 | medico-1 | paciente-9 | TAC | Control | 6 | 10/12/2026 | ORDINARIA | Error de argumento (se valida antes que la política) | — |

En los casos con resultado ACTIVA se comprueba además lo siguiente:
- la fecha de creación es hoy;
- la prioridad es la indicada;
- todas las necesidades están en `PENDIENTE_PROGRAMACION`, sin cita asignada, son del mismo paciente y caen entre hoy y el horizonte inicial.

En los casos de error se comprueba que no se ha guardado ninguna prescripción.

### Tabla 2 · Fecha de cada revisión: fin de mes y año bisiesto

Se registra la prescripción y se amplía el horizonte hasta el 31/03/2029. La revisión 0 es la primera. Además, se comprueba que las fechas salen ordenadas y sin repetirse.

| Caso | 1.ª revisión | Cada | Revisión | Fecha esperada | Qué comprueba |
| --- | --- | --- | --- | --- | --- |
| CP-CU09-26 | 11/12/2026 | 1 mes | 0 | 11/12/2026 | La primera revisión genera necesidad |
| CP-CU09-27 | 31/01/2027 | 1 mes | 1 | 28/02/2027 | Fin de mes en febrero no bisiesto |
| CP-CU09-28 | 31/01/2027 | 1 mes | 2 | 31/03/2027 | Se calcula desde la fecha original, no desde la anterior |
| CP-CU09-29 | 31/01/2027 | 1 mes | 13 | 29/02/2028 | Año bisiesto |
| CP-CU09-30 | 29/02/2028 | 12 meses | 1 | 28/02/2029 | Del 29/02 a un año no bisiesto |
| CP-CU09-31 | 31/12/2026 | 2 meses | 1 | 28/02/2027 | Fin de mes con periodicidad 2 |
| CP-CU09-32 | 31/12/2026 | 2 meses | 2 | 30/04/2027 | Vuelve a la fecha original (no al día 28) |
| CP-CU09-33 | 31/03/2027 | 1 mes | 1 | 30/04/2027 | Mes de 30 días |

### Tabla 3 · Ampliar el horizonte (`generarNecesidadesHasta`)

Prescripción de `medico-1` con primera revisión el 15/12/2026, cada 6 meses. Al registrarla se generan 2 necesidades: el 15/12/2026 y el 15/06/2027.

| Caso | Médico | Prescripción | Límite | Veces | Resultado esperado | Nuevas | Total |
| --- | --- | --- | --- | --- | --- | --- | --- |
| CP-CU09-34 | medico-1 | propia | 15/12/2027 | 1 | Correcto | 1 | 3 |
| CP-CU09-35 | medico-1 | propia | 14/12/2027 | 1 | Correcto (justo antes de la siguiente) | 0 | 2 |
| CP-CU09-36 | medico-1 | propia | 11/12/2026 (hoy) | 1 | Correcto, no borra ni duplica | 0 | 2 |
| CP-CU09-37 | medico-1 | propia | 15/06/2028 | 1 | Correcto | 2 | 4 |
| CP-CU09-38 | medico-1 | propia | 15/06/2028 | 2 | Correcto; la segunda vez no duplica | 0 | 4 |
| CP-CU09-39 | medico-1 | propia | 11/12/2036 (máximo) | 1 | Correcto | 18 | 20 |
| CP-CU09-40 | medico-1 | propia | 12/12/2036 | 1 | Error de argumento | — | 2 |
| CP-CU09-41 | medico-1 | propia | nulo | 1 | Error de argumento | — | 2 |
| CP-CU09-42 | medico-2 | de medico-1 | 15/12/2027 | 1 | No encontrada (404) | — | 2 |
| CP-CU09-43 | medico-1 | no-existe | 15/12/2027 | 1 | No encontrada (404) | — | 2 |

### Tabla 4 · Consultas

`medico-1` tiene dos prescripciones: P1 (mensual desde hoy, 13 necesidades) y P2 (anual desde mañana). `medico-2` tiene una prescripción, P3.

| Caso | Operación | Médico | Prescripción | Resultado esperado | Cantidad |
| --- | --- | --- | --- | --- | --- |
| CP-CU09-44 | Listar prescripciones | medico-1 | — | Correcto | 2 |
| CP-CU09-45 | Listar prescripciones | medico-2 | — | Correcto | 1 |
| CP-CU09-46 | Listar prescripciones | medico-3 | — | Correcto (lista vacía) | 0 |
| CP-CU09-47 y 48 | Listar prescripciones | nulo / vacío | — | Error de argumento | — |
| CP-CU09-49 | Detalle | medico-1 | P1 | Correcto | 1 |
| CP-CU09-50 | Detalle | medico-2 | P1 | No encontrada (no revela que existe) | — |
| CP-CU09-51 | Detalle | medico-1 | no-existe | No encontrada | — |
| CP-CU09-52 | Detalle | medico-1 | nulo | Error de argumento | — |
| CP-CU09-53 | Necesidades | medico-1 | P1 | Correcto | 13 |
| CP-CU09-54 | Necesidades | medico-2 | P1 | No encontrada | — |
| CP-CU09-55 | Necesidades | medico-1 | no-existe | No encontrada | — |

### Tabla 5 · Configuración de los horizontes del servicio

| Caso | Horizonte inicial | Horizonte máximo | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU09-56 | 12 | 120 | Correcto (configuración de la aplicación) |
| CP-CU09-57 | 1 | 1 | Correcto (mínimos) |
| CP-CU09-58 | 120 | 120 | Correcto (máximos) |
| CP-CU09-59 | 0 | 12 | Error de argumento |
| CP-CU09-60 | 13 | 12 | Error de argumento (inicial mayor que máximo) |
| CP-CU09-61 | 12 | 121 | Error de argumento |
| CP-CU09-62 | 12 | 0 | Error de argumento |

## 5. Caja blanca

Decisiones de `ServicioPrescripcionesSeguimiento` y casos que cubren cada resultado:

| Decisión | Verdadero | Falso |
| --- | --- | --- |
| `horizonteMaximoMeses <= 0 \|\| > 120` (constructor) | CP-CU09-61, 62 | CP-CU09-56 a 58 |
| `horizonteInicialMeses <= 0 \|\| > horizonteMaximo` (constructor) | CP-CU09-59, 60 | CP-CU09-56 a 58 |
| Campo de texto nulo o en blanco (`validarObligatorio`) | CP-CU09-12 a 20, 47, 48, 52 | CP-CU09-01 |
| `periodicidadMeses <= 0` | CP-CU09-09, 10 | CP-CU09-01 |
| `fechaPrimeraRevision == null` | CP-CU09-08 | CP-CU09-01 |
| `prioridad == null` | CP-CU09-21 | CP-CU09-01 |
| `fechaPrimeraRevision.isBefore(hoy)` | CP-CU09-07, 25 | CP-CU09-01 |
| `fechaPrimeraRevision.isAfter(limiteMaximo)` | CP-CU09-06 | CP-CU09-05 |
| `!politica.puedePrescribir(...)` | CP-CU09-24 | CP-CU09-01 |
| Prescripción no existe (`buscarPorId` vacío) | CP-CU09-43, 51, 55 | CP-CU09-49 |
| Prescripción de otro médico | CP-CU09-42, 50, 54 | CP-CU09-49, 53 |
| Bucle de generación: `!fecha.isAfter(fechaLimite)` | CP-CU09-01 (entra 13 veces) | CP-CU09-05 (no entra) |
| `guardarSiNoExiste` devuelve `true` / `false` | CP-CU09-37 | CP-CU09-36, 38 |
| `fechaLimite == null` | CP-CU09-41 | CP-CU09-34 |
| `fechaLimite.isAfter(hoy + horizonte máximo)` | CP-CU09-40 | CP-CU09-39 |

Hay tres ramas que no se pueden alcanzar con datos válidos y no tienen caso:
- **El bucle que salta las fechas anteriores a hoy:** al registrar, la primera revisión nunca es anterior a hoy. La rama solo se ejecuta con el método global `generarNecesidadesHasta(LocalDate)` cuando el reloj avanza.
- **La protección `examinadas >= horizonteMaximo + 1`:** con periodicidad 1 y el horizonte máximo se examinan como mucho 121 fechas.
- **El `catch` de desbordamiento de `fechaDeRecurrencia`:** queda cubierto por los límites del horizonte.

### Comprobación con mutaciones

Para comprobar que las pruebas detectan errores reales, se cambió el código del servicio a propósito, un cambio cada vez:

| Mutación | Casos que la detectan |
| --- | --- |
| Quitar la comprobación de fecha anterior a hoy | CP-CU09-07, 25 |
| Mover el límite máximo de la 1.ª revisión un día antes | CP-CU09-05 |
| Ignorar la política médico-paciente | CP-CU09-24 |
| Límite de generación exclusivo en vez de inclusivo | CP-CU09-01, 38, 53 |
| Horizonte inicial de 13 meses en vez de 12 | CP-CU09-36, 37, 39 |
| Calcular cada revisión desde la anterior y no desde la original | CP-CU09-28, 29, 32 |
| Permitir consultar prescripciones de otro médico | CP-CU09-42, 50, 54 |
| Admitir un límite de ampliación un día mayor | CP-CU09-40 |
| Admitir un horizonte máximo de 121 meses | CP-CU09-61 |
| Admitir un horizonte inicial mayor que el máximo | CP-CU09-60 |
| Contar como nuevas las necesidades repetidas | CP-CU09-37, 38, 39 |
| Cambiar `periodicidadMeses <= 0` por `< 0` en el servicio | Ninguno: **mutación equivalente**, porque el constructor de `PrescripcionSeguimiento` repite la comprobación y rechaza la periodicidad 0 igualmente |

## 6. Ejecución

| Fecha | Versión | Comando | Resultado |
| --- | --- | --- | --- |
| 11/12/2026 | 1.6.0-SNAPSHOT | Ejecución local de `CU09SeguimientosPeriodicosParametrizadaTest` | 62 de 62 casos correctos; 11 de 12 mutaciones detectadas (la otra es equivalente) |
| 11/12/2026 | 1.6.0-SNAPSHOT | `mvn -B clean verify` (responsable, antes del PR) | Resultado y cobertura en la descripción del PR y en el CI |
