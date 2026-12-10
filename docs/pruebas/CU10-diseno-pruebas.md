# Diseño de pruebas · CU10 Consultar y gestionar solicitudes

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU10 · RF10 (consultar y gestionar el estado de las solicitudes del médico) |
| Iteración | IT5 (Construcción) |
| Módulo y nivel | servidor · unitario y de integración entre servicio, dominio y repositorio |
| Responsable | Diego Calcerrada Romero |
| Issues | #63 (servidor), #62 (cliente) |
| Fecha de diseño | 10/12/2026 |
| Versión de referencia | develop `48ad12e` (cliente y servidor 1.4.0) |
| Clase JUnit | `servidor/src/test/java/.../servidor/servicio/CU10SolicitudesParametrizadaTest.java` |

Los resultados esperados salen de RF10 y de la decisión D-034 (estados, transiciones y motivo obligatorio para cancelar), no de lo que devuelve el código. CU10 trabaja sobre las solicitudes de pruebas que crea CU08: no crea solicitudes ni citas.

## 1. Precondiciones y datos iniciales

- Reloj fijo: «ahora» es el 10/12/2026 a las 10:00 (UTC).
- Repositorio de solicitudes en memoria, vacío antes de cada caso. Los identificadores se generan en orden: `s-0`, `s-1`…
- Toda solicitud nueva empieza en `PENDIENTE` (CU08). Para tener una solicitud en otro estado se sigue el camino permitido (por ejemplo, REALIZADA = PENDIENTE → CITADA → REALIZADA).
- Tabla 1: `medico-1` tiene una solicitud en cada uno de los cuatro estados y `medico-2` tiene una PENDIENTE. `medico-3` no tiene ninguna.
- Tabla 2: `s-0` es de `medico-1` y está PENDIENTE.
- El control de acceso por rol (solo MEDICO), los códigos HTTP y la auditoría se prueban en `PrescripcionesPruebasEstadoHttpHandlerTest` y quedan fuera de este diseño.

## 2. Valores de prueba

CE: clases de equivalencia. VL: valores límite. CE-error: conjetura de errores.

| Entrada o condición | Clase o restricción | Válida/inválida | Valores seleccionados | Técnica | Requisito/flujo |
| --- | --- | --- | --- | --- | --- |
| `medicoId` | Texto con contenido, médico con solicitudes | Válida | `medico-1`, `medico-2` | CE | Consultar y cambiar |
| | Texto con contenido, médico sin solicitudes | Válida | `medico-3` | CE | Consultar, lista vacía |
| | Nulo | Inválida | `null` | CE | Validación |
| | Vacío (longitud 0) | Inválida | `""` | VL | Validación |
| | Solo espacios | Inválida | `"   "` | CE-error | Validación |
| | Médico que no es el autor | Inválida | `medico-2` sobre `s-0` | CE | Solo el autor gestiona sus solicitudes |
| Filtro `estado` (consulta) | Sin filtro | Válida | `null` | CE | Consultar todas |
| | Cada estado definido | Válida | `PENDIENTE`, `CITADA`, `REALIZADA`, `CANCELADA` | CE | Consultar por estado |
| `id` | Solicitud existente | Válida | `s-0` | CE | Cambiar |
| | Inexistente | Inválida | `no-existe` | CE | Cambiar |
| | Nulo | Inválida | `null` | CE | Validación |
| | Vacío (longitud 0) | Inválida | `""` | VL | Validación |
| | Solo espacios | Inválida | `"   "` | CE-error | Validación |
| Nuevo `estado` | Estado definido | Válida | Los cuatro | CE | Cambiar |
| | Nulo | Inválida | `null` | CE | Validación |
| `motivo` al cancelar | Texto con contenido | Válida | `Ya no es necesaria` | CE | D-034: motivo obligatorio |
| | Nulo | Inválida | `null` | CE | D-034 |
| | Vacío (longitud 0) | Inválida | `""` | VL | D-034 |
| | Solo espacios | Inválida | `"   "` | CE-error | D-034 |
| `motivo` en otros estados | Nulo o vacío | Válida | `null`, `""` | CE / VL | D-034: opcional |
| Estado de origen × destino | Transición permitida | Válida | PENDIENTE→CITADA, PENDIENTE→CANCELADA, CITADA→REALIZADA, CITADA→CANCELADA | CE | D-034 |
| | Transición no permitida | Inválida | Las otras 12 combinaciones | CE / CE-error | D-034 |

No hay parámetros numéricos con límites en CU10, así que no se aplican valores límite numéricos. Los valores límite de los textos son la cadena vacía y la cadena de solo espacios.

## 3. Estrategia de combinación

- **Consultar (tabla 1):** *each use*. Cada estado del filtro aparece una vez con `medico-1`, y se añaden el caso sin filtro y el aislamiento entre médicos (`medico-2`, `medico-3`). Los dos parámetros son independientes, así que no hace falta *pairwise*. Cada valor no válido de `medicoId` se prueba solo.
- **Cambiar el estado (tabla 2):** *each use* para los valores válidos (cancelar con motivo, y citar sin motivo o con motivo vacío para comprobar que solo es obligatorio al cancelar). Cada valor no válido se prueba de uno en uno, con el resto válidos. En todos los errores se comprueba además que `s-0` sigue PENDIENTE y sin motivo.
- **Transiciones (tabla 3):** **todas** las combinaciones de origen y destino (4 × 4 = 16). Son pocas y es la regla central del requisito, así que se prueban completas.

## 4. Tabla de casos de prueba

Resultados: OK = la operación termina bien. ERROR_ARGUMENTO = `IllegalArgumentException`. ERROR_ESTADO = `IllegalStateException`. NO_ENCONTRADA = `NoSuchElementException`. Un número = cantidad de solicitudes devueltas, todas del médico y estado pedidos.

### Tabla 1 · Consultar solicitudes con filtro (`ServicioPrescripcionesDiagnosticas.consultarSolicitudes(medicoId, estado)`)

| ID | Médico | Estado | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU10-01 | medico-1 | null | CE | 4 (todas las suyas) |
| CP-CU10-02 | medico-1 | PENDIENTE | CE | 1 |
| CP-CU10-03 | medico-1 | CITADA | CE | 1 |
| CP-CU10-04 | medico-1 | REALIZADA | CE | 1 |
| CP-CU10-05 | medico-1 | CANCELADA | CE | 1 |
| CP-CU10-06 | medico-2 | null | CE | 1 (no ve las de medico-1) |
| CP-CU10-07 | medico-3 | null | CE | 0 |
| CP-CU10-08 | null | null | CE | ERROR_ARGUMENTO |
| CP-CU10-09 | "" | null | VL | ERROR_ARGUMENTO |
| CP-CU10-10 | "   " | null | CE-error | ERROR_ARGUMENTO |

### Tabla 2 · Cambiar el estado: validación de entradas (`ServicioPrescripcionesDiagnosticas.cambiarEstado`)

| ID | Médico | Id | Estado | Motivo | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- |
| CP-CU10-11 | medico-1 | s-0 | CANCELADA | Ya no es necesaria | CE | OK, CANCELADA con ese motivo |
| CP-CU10-12 | medico-1 | s-0 | CITADA | null | CE | OK, CITADA sin motivo |
| CP-CU10-13 | medico-1 | s-0 | CITADA | "" | VL | OK, CITADA sin motivo |
| CP-CU10-14 | null | s-0 | CANCELADA | Ya no es necesaria | CE | ERROR_ARGUMENTO |
| CP-CU10-15 | "" | s-0 | CANCELADA | Ya no es necesaria | VL | ERROR_ARGUMENTO |
| CP-CU10-16 | "   " | s-0 | CANCELADA | Ya no es necesaria | CE-error | ERROR_ARGUMENTO |
| CP-CU10-17 | medico-1 | null | CANCELADA | Ya no es necesaria | CE | ERROR_ARGUMENTO |
| CP-CU10-18 | medico-1 | "" | CANCELADA | Ya no es necesaria | VL | ERROR_ARGUMENTO |
| CP-CU10-19 | medico-1 | "   " | CANCELADA | Ya no es necesaria | CE-error | ERROR_ARGUMENTO |
| CP-CU10-20 | medico-1 | s-0 | null | Ya no es necesaria | CE | ERROR_ARGUMENTO |
| CP-CU10-21 | medico-1 | s-0 | CANCELADA | null | CE | ERROR_ARGUMENTO |
| CP-CU10-22 | medico-1 | s-0 | CANCELADA | "" | VL | ERROR_ARGUMENTO |
| CP-CU10-23 | medico-1 | s-0 | CANCELADA | "   " | CE-error | ERROR_ARGUMENTO |
| CP-CU10-24 | medico-2 | s-0 | CANCELADA | Ya no es necesaria | CE | NO_ENCONTRADA (no revela solicitudes ajenas) |
| CP-CU10-25 | medico-1 | no-existe | CANCELADA | Ya no es necesaria | CE | NO_ENCONTRADA |

### Tabla 3 · Transiciones de estado (solicitud de medico-1, motivo «Motivo del cambio»)

| ID | Estado de origen | Estado de destino | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU10-26 | PENDIENTE | PENDIENTE | CE-error | ERROR_ESTADO, sigue PENDIENTE |
| CP-CU10-27 | PENDIENTE | CITADA | CE | OK |
| CP-CU10-28 | PENDIENTE | REALIZADA | CE | ERROR_ESTADO (no se puede realizar sin citar) |
| CP-CU10-29 | PENDIENTE | CANCELADA | CE | OK |
| CP-CU10-30 | CITADA | PENDIENTE | CE | ERROR_ESTADO |
| CP-CU10-31 | CITADA | CITADA | CE-error | ERROR_ESTADO |
| CP-CU10-32 | CITADA | REALIZADA | CE | OK |
| CP-CU10-33 | CITADA | CANCELADA | CE | OK |
| CP-CU10-34 | REALIZADA | PENDIENTE | CE | ERROR_ESTADO (estado final) |
| CP-CU10-35 | REALIZADA | CITADA | CE | ERROR_ESTADO |
| CP-CU10-36 | REALIZADA | REALIZADA | CE-error | ERROR_ESTADO |
| CP-CU10-37 | REALIZADA | CANCELADA | CE | ERROR_ESTADO (una prueba realizada no se cancela) |
| CP-CU10-38 | CANCELADA | PENDIENTE | CE | ERROR_ESTADO (estado final) |
| CP-CU10-39 | CANCELADA | CITADA | CE | ERROR_ESTADO |
| CP-CU10-40 | CANCELADA | REALIZADA | CE | ERROR_ESTADO |
| CP-CU10-41 | CANCELADA | CANCELADA | CE-error | ERROR_ESTADO |

En todos los ERROR_ESTADO se comprueba además que la solicitud conserva su estado de origen.

## 5. Caja blanca

Criterio: cada decisión toma los valores verdadero y falso. En las decisiones compuestas se razona MC/DC.

| Método | Decisión | Verdadera | Falsa |
| --- | --- | --- | --- |
| `ServicioPrescripcionesDiagnosticas.validarObligatorio` (`medicoId`) | `valor == null \|\| valor.isBlank()` | CP-08, CP-14 (A=V); CP-09, CP-10, CP-15, CP-16 (A=F, B=V) | CP-01, CP-11 (A=F, B=F) |
| `validarObligatorio` (`id`, en `consultarDetalle`) | `valor == null \|\| valor.isBlank()` | CP-17 (A=V); CP-18, CP-19 (A=F, B=V) | CP-11 (A=F, B=F) |
| `consultarSolicitudes(medicoId, estado)` | `estado == null` | CP-01, CP-06, CP-07 | CP-02 a CP-05 |
| | Filtro `getEstado() == estado` | CP-02 a CP-05 (la que coincide) | CP-02 a CP-05 (las otras tres de medico-1) |
| `consultarDetalle` | `buscarPorId` vacío | CP-25 | CP-11 |
| | `!getMedicoId().equals(medicoId)` | CP-24 | CP-11 |
| `SolicitudPruebaDiagnostica.cambiarEstado` | `nuevo == null` | CP-20 | CP-11 |
| | `nuevo == CANCELADA && (motivo == null \|\| motivo.isBlank())` | CP-21 (A=V, B=V); CP-22, CP-23 (A=V, B=F, C=V) | CP-12 (A=F); CP-11 (A=V, B=F, C=F) |
| | `!estado.puedePasarA(nuevo)` | CP-26, CP-28, CP-30, CP-31, CP-34 a CP-41 | CP-27, CP-29, CP-32, CP-33 |
| | `motivo == null \|\| motivo.isBlank()` (guardar sin motivo) | CP-12 (A=V), CP-13 (A=F, B=V) | CP-11 (A=F, B=F) |
| `EstadoSolicitudPrueba.destinosPermitidos` | `switch`: PENDIENTE / CITADA / REALIZADA y CANCELADA | PENDIENTE: CP-26 a 29; CITADA: CP-30 a 33; finales: CP-34 a 41 | — |
| `EstadoSolicitudPrueba.puedePasarA` | `destino != null && contiene(destino)` | CP-27 (V y V) | CP-26 (A=V, B=F) |

**Sin cubrir desde el servicio, de forma justificada:**
- `puedePasarA(null)` (A=F): no se alcanza desde el servicio porque `cambiarEstado` rechaza antes el estado nulo (CP-20). Se cubre en `SolicitudPruebaDiagnosticaEstadoTest`.
- `RepositorioPrescripcionesDiagnosticasMemoria.actualizar` con solicitud nula o inexistente: el servicio solo actualiza solicitudes que acaba de leer. Se cubre en `RepositorioPrescripcionesDiagnosticasActualizarTest`.

## 6. Ejecución

| Fecha | Commit base | Casos | Resultado |
| --- | --- | --- | --- |
| 10/12/2026 | `ef4edf2` | CP-CU10-01 a CP-CU10-41 | Superados 41/41. `mvn -B clean verify` en local: servidor 722 y cliente 129 tests sin fallos, errores ni omitidos; JaCoCo: «All coverage checks have been met» en los dos módulos. BUILD SUCCESS |
