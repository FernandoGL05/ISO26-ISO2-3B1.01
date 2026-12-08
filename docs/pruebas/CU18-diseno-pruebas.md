# Diseño de pruebas · CU18 Gestionar lista de espera

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU18 · RF18 (gestionar listas de espera según prioridades y huecos de agenda) |
| Iteración | IT5 (Construcción) |
| Módulo y nivel | servidor · unitario y de integración entre servicio y repositorios |
| Responsable | Ernesto Morales Mora |
| Issues | #67 (servidor), #68 (cliente) |
| Fecha de diseño | 08/12/2026 (retrospectivo: el CU se integró el 25/11/2026, PR #29) |
| Versión de referencia | develop `26cae72` (cliente y servidor 1.1.0) |
| Clase JUnit | `servidor/src/test/java/.../servidor/servicio/CU18ListaEsperaParametrizadaTest.java` |

Diseño hecho a posteriori, según el apartado 3 del plan de pruebas: los resultados esperados salen de RF18, de la ficha del CU y de la decisión D-013, no de lo que devuelve hoy el código.

## 1. Precondiciones y datos iniciales

- Reloj fijo: «ahora» es el 25/11/2026 a las 10:00 (UTC).
- Repositorios en memoria vacíos antes de cada caso.
- En las tablas 3 y 5 existe una entrada pendiente de `paciente-1`, `medico-1` y prueba `TAC`.
- Las citas de las tablas 4 y 5 son del 03/12/2026. La nueva cita va de 10:00 a 10:30 (30 minutos).
- El control de acceso por rol (solo ADMISION) se prueba en `ListaEsperaHttpHandlerTest` y queda fuera de este diseño.

## 2. Valores de prueba

CE: clases de equivalencia. VL: valores límite. CE-error: conjetura de errores.

| Entrada o condición | Clase o restricción | Válida/inválida | Valores seleccionados | Técnica | Requisito/flujo |
| --- | --- | --- | --- | --- | --- |
| `pacienteId`, `medicoId`, `tipoPrueba` | Texto con contenido | Válida | `paciente-1`, `medico-1`, `TAC` | CE | Inscribir, flujo principal |
| | Nulo | Inválida | `null` | CE | Inscribir, validación |
| | Vacío (longitud 0) | Inválida | `""` | VL | Inscribir, validación |
| | Solo espacios | Inválida | `"   "` | CE-error | Inscribir, validación |
| `prioridad` | URGENTE, PREFERENTE, ORDINARIA | Válida | Las tres | CE | Inscribir, orden de la lista |
| | Nula | Inválida | `null` | CE | Inscribir, validación |
| Entrada previa del mismo paciente | Pendiente, mismo médico y prueba | Inválida | Duplicada | CE-error | D-013: sin duplicados pendientes |
| | Otra prueba u otro médico | Válida | `RM`, `medico-2` | CE | Inscribir |
| | Cancelada | Válida | Primera cancelada | CE-error | Reinscripción |
| `duracionMinutos` | 1 a 1440 | Válida | 1, 2, 30, 1439, 1440 | VL / CE | Asignar |
| | ≤ 0 | Inválida | 0, −5 | VL / CE | Asignar |
| | > 1440 | Inválida | 1441 | VL | Asignar |
| `fechaHora` | Posterior a «ahora» | Válida | ahora + 1 min, ahora + 8 días | VL / CE | Asignar |
| | Igual o anterior a «ahora» | Inválida | ahora, ahora − 1 min | VL | Asignar |
| | Nula | Inválida | `null` | CE | Asignar |
| | Fin de cita fuera de rango | Inválida | `LocalDateTime.MAX` | CE-error | Asignar |
| Entradas pendientes para médico y prueba | Existe alguna | Válida | `medico-1` / `TAC` | CE | Asignar |
| | Ninguna | Inválida | `medico-2` / `TAC`, `medico-1` / `RM` | CE | Asignar, flujo alternativo |
| Prioridad de dos entradas | Distinta | — | Pares de prioridades | CE | Orden por prioridad |
| | Igual | — | PREFERENTE / PREFERENTE | VL | Orden por antigüedad |
| Cita existente del médico o del paciente | Se solapa | Inválida | Igual, parcial, 1 min de solape | VL / CE | Asignar sin solapamientos |
| | Contigua | Válida | Empieza a las 10:30, termina a las 10:00 | VL | Asignar sin solapamientos |
| | De otro médico y otro paciente | Válida | `medico-9` / `paciente-9` | CE | Asignar |
| | Cancelada | Válida | Cancelada | CE-error | Asignar |
| | Sin duración registrada | Inválida | Sin duración, 09:00 | CE-error | Asignar |

## 3. Estrategia de combinación

- **Inscribir (tabla 1):** *each use* para los valores válidos. Las tres prioridades aparecen una vez cada una con textos válidos. Los cuatro parámetros se validan de forma independiente, así que no hay interacciones que justifiquen *pairwise*. Cada valor no válido se prueba solo, con el resto válidos.
- **Duplicados (tabla 2):** *each use* sobre médico, prueba y estado de la entrada previa. El caso crítico (todo igual y pendiente) se añade de forma explícita.
- **Asignar (tabla 3):** *each use* con valores límite en duración y fecha. Los no válidos se prueban de uno en uno.
- **Orden (tabla 4):** todas las combinaciones relevantes de dos prioridades. Son pocas (6) y es una regla crítica del requisito.
- **Solapamiento (tabla 5):** un caso por cada resultado de cada decisión de `reservar` (caja blanca, apartado 5).

## 4. Tabla de casos de prueba

Resultados: OK = la operación termina bien. ERROR_ARGUMENTO = `IllegalArgumentException`. ERROR_ESTADO = `IllegalStateException`. SIN_PENDIENTES = `NoSuchElementException`. En todos los errores se comprueba además que la entrada sigue PENDIENTE y que no se crea nada.

### Tabla 1 · Inscribir (`ServicioListaEspera.inscribir`)

| ID | Entradas (paciente, médico, prueba, prioridad) | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU18-01 | paciente-1, medico-1, TAC, URGENTE | CE | OK, entrada PENDIENTE con fecha «ahora» |
| CP-CU18-02 | paciente-2, medico-1, TAC, PREFERENTE | CE | OK |
| CP-CU18-03 | paciente-3, medico-1, TAC, ORDINARIA | CE | OK |
| CP-CU18-04 | null, medico-1, TAC, URGENTE | CE | ERROR_ARGUMENTO |
| CP-CU18-05 | "", medico-1, TAC, URGENTE | VL | ERROR_ARGUMENTO |
| CP-CU18-06 | "   ", medico-1, TAC, URGENTE | CE-error | ERROR_ARGUMENTO |
| CP-CU18-07 | paciente-1, null, TAC, URGENTE | CE | ERROR_ARGUMENTO |
| CP-CU18-08 | paciente-1, "", TAC, URGENTE | VL | ERROR_ARGUMENTO |
| CP-CU18-09 | paciente-1, medico-1, null, URGENTE | CE | ERROR_ARGUMENTO |
| CP-CU18-10 | paciente-1, medico-1, "  ", URGENTE | CE-error | ERROR_ARGUMENTO |
| CP-CU18-11 | paciente-1, medico-1, TAC, null | CE | ERROR_ARGUMENTO |

### Tabla 2 · Duplicados (ya existe paciente-1 / medico-1 / TAC)

| ID | Segunda inscripción de paciente-1 | Primera cancelada | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU18-12 | medico-1, TAC | No | CE-error | ERROR_ESTADO, solo 1 pendiente |
| CP-CU18-13 | medico-1, RM | No | CE | OK |
| CP-CU18-14 | medico-2, TAC | No | CE | OK |
| CP-CU18-15 | medico-1, TAC | Sí | CE-error | OK |

### Tabla 3 · Asignar a la siguiente entrada (`ServicioAsignacionListaEspera.asignarSiguiente`)

| ID | Médico, prueba | Fecha | Duración (min) | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- | --- |
| CP-CU18-16 | medico-1, TAC | ahora + 8 días | 30 | CE | OK, entrada CITADA con la cita creada |
| CP-CU18-17 | medico-1, TAC | ahora + 8 días | 1 | VL | OK |
| CP-CU18-18 | medico-1, TAC | ahora + 8 días | 2 | VL | OK |
| CP-CU18-19 | medico-1, TAC | ahora + 8 días | 1439 | VL | OK |
| CP-CU18-20 | medico-1, TAC | ahora + 8 días | 1440 | VL | OK |
| CP-CU18-21 | medico-1, TAC | ahora + 8 días | 0 | VL | ERROR_ARGUMENTO |
| CP-CU18-22 | medico-1, TAC | ahora + 8 días | 1441 | VL | ERROR_ARGUMENTO |
| CP-CU18-23 | medico-1, TAC | ahora + 8 días | −5 | CE | ERROR_ARGUMENTO |
| CP-CU18-24 | medico-1, TAC | ahora + 1 min | 30 | VL | OK |
| CP-CU18-25 | medico-1, TAC | ahora | 30 | VL | ERROR_ARGUMENTO |
| CP-CU18-26 | medico-1, TAC | ahora − 1 min | 30 | VL | ERROR_ARGUMENTO |
| CP-CU18-27 | medico-1, TAC | null | 30 | CE | ERROR_ARGUMENTO |
| CP-CU18-28 | medico-1, TAC | `LocalDateTime.MAX` | 30 | CE-error | ERROR_ARGUMENTO |
| CP-CU18-29 | "", TAC | ahora + 8 días | 30 | VL | ERROR_ARGUMENTO |
| CP-CU18-30 | medico-2, TAC | ahora + 8 días | 30 | CE | SIN_PENDIENTES |
| CP-CU18-31 | medico-1, RM | ahora + 8 días | 30 | CE | SIN_PENDIENTES |

### Tabla 4 · Orden de asignación (la primera entrada se inscribe 1 h antes)

| ID | Prioridad de la primera | Prioridad de la segunda | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU18-32 | URGENTE | ORDINARIA | CE | Se asigna la primera |
| CP-CU18-33 | ORDINARIA | URGENTE | CE | Se asigna la segunda |
| CP-CU18-34 | PREFERENTE | ORDINARIA | CE | Se asigna la primera |
| CP-CU18-35 | ORDINARIA | PREFERENTE | CE | Se asigna la segunda |
| CP-CU18-36 | URGENTE | PREFERENTE | CE | Se asigna la primera |
| CP-CU18-37 | PREFERENTE | PREFERENTE | VL | Se asigna la primera (más antigua) |

### Tabla 5 · Solapamiento (nueva cita de paciente-1 y medico-1, 10:00 a 10:30)

| ID | Cita existente (médico, paciente, inicio, duración) | Cancelada | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU18-38 | medico-1, paciente-9, 10:00, 30 | No | CE | ERROR_ESTADO |
| CP-CU18-39 | medico-1, paciente-9, 09:45, 30 | No | CE | ERROR_ESTADO |
| CP-CU18-40 | medico-1, paciente-9, 10:29, 30 | No | VL | ERROR_ESTADO |
| CP-CU18-41 | medico-9, paciente-1, 10:15, 30 | No | CE | ERROR_ESTADO |
| CP-CU18-42 | medico-1, paciente-9, 10:30, 30 | No | VL | OK |
| CP-CU18-43 | medico-1, paciente-9, 09:30, 30 | No | VL | OK |
| CP-CU18-44 | medico-9, paciente-9, 10:00, 30 | No | CE | OK |
| CP-CU18-45 | medico-1, paciente-9, 10:00, 30 | Sí | CE-error | OK |
| CP-CU18-46 | medico-1, paciente-9, 09:00, sin duración | No | CE-error | ERROR_ESTADO |

## 5. Caja blanca

Criterio: cada decisión toma los valores verdadero y falso. En las decisiones compuestas se razona MC/DC.

| Método | Decisión | Verdadera | Falsa |
| --- | --- | --- | --- |
| `EntradaListaEspera.validarTexto` | `valor == null \|\| valor.isBlank()` | CP-04 (A=V), CP-05 y CP-06 (A=F, B=V) | CP-01 (A=F, B=F) |
| `EntradaListaEspera` (constructor) | `prioridad == null` | CP-11 | CP-01 |
| `RepositorioListaEsperaMemoria.guardar` | ¿Hay otra entrada pendiente del mismo paciente, médico y prueba? | CP-12 | CP-13 (prueba distinta), CP-14 (médico distinto), CP-15 (la otra está cancelada) |
| `RepositorioListaEsperaMemoria.pesoPrioridad` | `switch` URGENTE / PREFERENTE / ORDINARIA | Las tres ramas: CP-32 a CP-36 | — |
| Orden `thenComparing(fechaEntrada)` | Misma prioridad: gana la más antigua | CP-37 | CP-32 a CP-36 (decide la prioridad) |
| `ServicioAsignacionListaEspera.validarPeticion` | `fechaHora == null` | CP-27 | CP-16 |
| | `!fechaHora.isAfter(ahora)` | CP-25, CP-26 | CP-24 |
| | `duracion <= 0 \|\| duracion > 1440` | CP-21, CP-23 (A=V), CP-22 (A=F, B=V) | CP-17, CP-20 (A=F, B=F) |
| | `plusMinutes` lanza `DateTimeException` | CP-28 | CP-16 |
| `seleccionarSiguiente` | `medico.equals && tipo.equals` (`findFirst` vacío) | CP-16 (V y V) | CP-30 (A=F), CP-31 (A=V, B=F) |
| `RepositorioCitasMemoria.reservar` | D1: existente CANCELADA | CP-45 | CP-38 |
| | D2: `!mismoMedico && !mismoPaciente` | CP-44 | CP-38 (mismo médico), CP-41 (mismo paciente) |
| | D3: existente empieza en o después del fin | CP-42 | CP-38 |
| | D4: existente sin duración | CP-46 | CP-38 |
| | D5: `inicio.isBefore(finExistente)` (solapa) | CP-38, CP-39, CP-40, CP-41 | CP-43 |

**Sin cubrir, de forma justificada:** la anulación de la reserva cuando falla el guardado de la entrada (`deshacerReserva`). No se puede provocar con el repositorio en memoria sin dobles de prueba. Se cubre en `ServicioAsignacionListaEsperaTest`.

## 6. Ejecución

| Fecha | Commit base | Casos | Resultado |
| --- | --- | --- | --- |
| 08/12/2026 | develop `26cae72` | CP-CU18-01 a CP-CU18-46 | Superados 46/46. `mvn -B clean verify` en local: servidor 395 y cliente 69 tests sin fallos; JaCoCo: «All coverage checks have been met» en los dos módulos. BUILD SUCCESS |
