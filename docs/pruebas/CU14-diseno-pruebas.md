# Diseño de pruebas · CU14 Consultar estadísticas de solicitudes

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU14 · consultar estadísticas de solicitudes |
| Actor | Médico |
| Responsable | Rubén Humanes de Paz |
| Issues | #133 y #134 |
| Iteración | IT9 |
| Fecha de diseño | 13/12/2026 |
| Versión leída de los pom | servidor 1.7.0-SNAPSHOT; cliente 1.7.0-SNAPSHOT |
| Rama diseñada | `test/cu14-diseno-y-pruebas` |
| Commit base | `92e23e9` |

El diseño se basa en `ServicioEstadisticasSolicitudes` y sus pruebas actuales. Los CP describen verificaciones de servicio; no implican que se hayan ejecutado ni que exista cobertura adicional. CE significa clase de equivalencia y VL valor límite.

## 1. Precondiciones y datos iniciales

- Reloj fijo de las pruebas de servicio: `2026-12-10T10:00:00Z`.
- Los repositorios de solicitudes, historial, catálogo de tipos, prescripciones de seguimiento y necesidades se inicializan en memoria y vacíos para cada caso, salvo los datos indicados en el CP.
- Las solicitudes pertenecen a un médico y paciente, tienen un tipo de prueba en texto, fecha y estado. Para incluir un tiempo de espera, la solicitud debe estar en `REALIZADA` y tener en el historial una `PruebaRealizada` del mismo paciente con el mismo `solicitudId`.
- El historial puede contener más de una realización enlazada a una solicitud. Se considera la de fecha-hora más temprana; si coinciden, se desempata por id.
- El tipo de catálogo `TP-1` tiene nombre `Otro tipo`, duración estimada de 15 minutos, sala `Sala TAC` y equipo `Tomógrafo`. El tipo `TP-2` tiene nombre `TAC`, duración estimada de 30 minutos y los mismos recursos.
- Las necesidades de seguimiento creadas por CU09 quedan en `PENDIENTE_PROGRAMACION`.

## 2. Valores de prueba

| Entrada o condición | Clase o restricción | Válida/inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Texto con contenido | Válida | `medico-1`, `medico-2` | CE |
| `medicoId` | Nulo | Inválida | `null` | CE |
| `medicoId` | Vacío | Inválida | `""` | VL |
| `medicoId` | Solo espacios | Inválida | `" "` | CE-error |
| Solicitud para calcular espera | Estado `REALIZADA` | Válida para espera | `REALIZADA` | CE |
| Solicitud para calcular espera | Estado distinto de `REALIZADA` | No aporta espera | `PENDIENTE`, `CITADA`, `CANCELADA` | CE |
| Realización enlazada | Una o varias realizaciones con el mismo `solicitudId` | Válida | Dos realizaciones: 09:31:30 y 10:00 para solicitud de las 09:00 | CE |
| Duración de espera | Cero o positiva | Incluida | 0 min; 31 min 30 s; 32 min | CE |
| Duración de espera | Negativa | Descartada | Solicitud a las 10:00, realización a las 09:59 | CE-error |
| Realización enlazada | Ausente | Descartada | Solicitud `REALIZADA` sin realización en el historial | CE |
| Realización enlazada | `solicitudId` nulo | No enlazada | Solicitud `s-1`; realización con `solicitudId=null` | CE |
| Realización enlazada | `solicitudId` distinto | No enlazada | Solicitud `s-1`; realización con `solicitudId=s-otro` | CE |
| Realización enlazada | Paciente distinto | No enlazada | Solicitud de `paciente-1`; realización enlazada de `paciente-2` | CE |
| Media | Redondeo a dos decimales, `HALF_UP` | Válida | Esperas de 31 min y 31 min 15 s: media exacta 31.125 min | VL |
| Agrupación de recursos | Texto exacto de `tipoPrueba` | Válida | `TAC`, `TP-1`, `SIN-CATALOGO` | CE |
| Resolución de tipo | Nombre exacto antes del id | Válida | `TAC` resuelve al tipo cuyo nombre es `TAC`; `TP-1` se resuelve por id | CE |
| Resolución de tipo | Otra capitalización o espacios extremos | No coincide por igualdad exacta del servicio | `tac` o ` TAC ` frente al nombre `TAC` | CE |
| Tipo no encontrado | No existe por nombre ni por id | Válida, sin datos de catálogo | `SIN-CATALOGO` | CE |
| Solicitud de recursos | Cualquier estado | Incluida | `CANCELADA` también se cuenta | CE |
| Orden de grupos de recursos | Texto ordenado por `TreeMap` | Válida | `SIN-CATALOGO`, `TAC`, `TP-1` | CE |
| Necesidades de seguimiento | Ninguna | Válida | Total 0; porcentaje `null` | CE |
| Necesidades de seguimiento | Necesidades no programadas | Válida | Total 2; programadas 0; porcentaje `0.00` | CE |

## 3. Estrategia de combinación

- Los datos de espera, recursos y seguimiento se preparan en repositorios independientes dentro de cada caso, para que el resultado esperado se pueda atribuir a los datos del médico consultado.
- Los tres valores inválidos de `medicoId` se comprueban por separado: cada CP tiene un único valor inválido.
- Los escenarios límite de redondeo de la media se mantienen separados del escenario de agregación existente.
- HTTP y cliente no reciben CP nuevos en este diseño: se referencian las pruebas existentes y se anotan sus huecos en la sección 8.

## 4. Tabla de casos de prueba

Los casos CP-CU14-01 a CP-CU14-03 corresponden a escenarios ya presentes en `ServicioEstadisticasSolicitudesTest`. CP-CU14-01 es el **escenario integral ya cubierto por un test existente** (`calculaEsperasUsoYAdherenciaSobreLosDatosPropios`). Los casos CP-CU14-09 en adelante son casos pequeños propuestos para parametrizar, con un único factor relevante por caso; no afirman que existan pruebas para ellos.

| Caso | Datos y operación | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU14-01 | Consultar como `medico-1`. Fixture completo: `s-1` (`medico-1`, `TAC`, `REALIZADA`, 09:00); `s-2` (`medico-1`, `TAC`, `REALIZADA`, 09:00); `s-cancelada` (`medico-1`, `TAC`, `CANCELADA`, 09:00); `s-3` (`medico-1`, `TP-1`, `PENDIENTE`, 09:00); `s-4` (`medico-1`, `SIN-CATALOGO`, `CANCELADA`, 09:00); `s-negativa` (`medico-1`, `TAC`, `REALIZADA`, 10:00); `s-sin-realizacion` (`medico-1`, `TAC`, `REALIZADA`, 08:00); `s-ajena` (`medico-2`, `TAC`, `REALIZADA`, 09:00). Historial: `s-1` tiene realizaciones a las 10:00 (`r-1-tardia`) y 09:31:30 (`r-1-primera`); `s-2`, a las 09:32; `s-negativa`, a las 09:59; `s-ajena`, a las 09:01. Catálogo: `TP-1` con nombre `Otro tipo` y duración 15; `TP-2` con nombre `TAC` y duración 30. | CE | Se incluyen dos esperas, usando la realización enlazada más temprana de `s-1`; se descartan la espera negativa y `s-sin-realizacion`. Solo las solicitudes `REALIZADA` contribuyen a esperas; `s-ajena` queda fuera al consultar `medico-1`. Esperas: mínimo 31 min, media `31.75`, máximo 32 min. Recursos: `TAC` tiene 5 solicitudes, incluidas `s-cancelada`, `s-negativa` y `s-sin-realizacion`, 150 minutos estimados y los recursos de `TP-2` encontrado por nombre exacto; `TP-1` tiene 1 solicitud y 15 minutos, resuelto por id; `SIN-CATALOGO` tiene 1 solicitud y minutos, sala y equipo `null`. Sin necesidades: porcentaje `null`. |
| CP-CU14-02 | Consultar como `medico-1` con todos los repositorios vacíos. | CE | `numeroEsperas=0`; mínimo, media y máximo `null`; uso de recursos vacío; necesidades totales y programadas 0; porcentaje `null`. |
| CP-CU14-03 | Registrar para `medico-1` una prescripción de seguimiento con primera revisión `2026-12-10` y periodicidad de 12 meses, sin programar sus necesidades; consultar estadísticas. | CE | Se obtienen 2 necesidades, ambas pendientes; programadas 0 y porcentaje `0.00`. |
| CP-CU14-04 | Preparar las solicitudes del CP-CU14-01 y consultar como `medico-2`, que solo tiene `s-ajena` en estado `REALIZADA` y su realización a las 09:01. | CE | Solo se incluye la solicitud de `medico-2`: una espera de 1 minuto; uso de recursos `TAC` con 1 solicitud y 30 minutos estimados. |
| CP-CU14-05 | Consultar dos solicitudes propias `REALIZADA`, iniciadas a las 09:00, con realizaciones enlazadas a las 09:31 y 09:31:15. | VL | Una media exacta de 31.125 minutos se redondea a `31.13` con `HALF_UP`; mínimo y máximo son 31 minutos por `Duration.toMinutes()`. |
| CP-CU14-06 | Consultar con `medicoId=null`. | CE | `IllegalArgumentException`; no se calculan estadísticas. |
| CP-CU14-07 | Consultar con `medicoId=""`. | VL | `IllegalArgumentException`; no se calculan estadísticas. |
| CP-CU14-08 | Consultar con `medicoId=" "`. | CE-error | `IllegalArgumentException`; no se calculan estadísticas. |
| CP-CU14-09 | Una solicitud `REALIZADA` `s-1` de `medico-1`, tipo `TAC`, fecha 09:00; una realización del mismo paciente, `solicitudId=s-1`, a las 09:10. | CE | Una espera de 10 minutos: mínimo 10, media `10.00` y máximo 10. |
| CP-CU14-10 | Como CP-CU14-09, pero la solicitud y su realización enlazada tienen la misma fecha-hora, 09:00. | VL | La espera de duración cero se incluye: una espera; mínimo 0, media `0.00` y máximo 0. |
| CP-CU14-11 | Una solicitud `REALIZADA` a las 09:01 y una realización enlazada del mismo paciente a las 09:00. | VL | La duración es -1 minuto y se descarta: cero esperas; mínimo, media y máximo `null`. |
| CP-CU14-12 | Una solicitud `PENDIENTE` `s-1` a las 09:00 con una realización del mismo paciente, `solicitudId=s-1`, a las 09:10. | CE | No cuenta para esperas: cero esperas y estadísticas de espera `null`. |
| CP-CU14-13 | Una solicitud `CITADA` `s-1` a las 09:00 con una realización del mismo paciente, `solicitudId=s-1`, a las 09:10. | CE | No cuenta para esperas: cero esperas y estadísticas de espera `null`. |
| CP-CU14-14 | Una solicitud `CANCELADA` `s-1` a las 09:00 con una realización del mismo paciente, `solicitudId=s-1`, a las 09:10. | CE | No cuenta para esperas: cero esperas y estadísticas de espera `null`. |
| CP-CU14-15 | Una solicitud `REALIZADA` `s-1` a las 09:00; única realización del mismo paciente a las 09:10 con `solicitudId=null`. | CE | No hay realización enlazada a `s-1`: cero esperas y estadísticas de espera `null`. |
| CP-CU14-16 | Una solicitud `REALIZADA` `s-1` a las 09:00; única realización del mismo paciente a las 09:10 con `solicitudId=s-otro`. | CE | La realización con otro `solicitudId` no se enlaza: cero esperas y estadísticas de espera `null`. |
| CP-CU14-17 | Una solicitud `REALIZADA` `s-1` del paciente `paciente-1` a las 09:00; única realización a las 09:10 con `solicitudId=s-1`, pero paciente `paciente-2`. | CE | La búsqueda del historial del paciente de la solicitud no encuentra esa realización: cero esperas y estadísticas de espera `null`. |
| CP-CU14-18 | Una solicitud `REALIZADA` `s-1` a las 09:00 y dos realizaciones enlazadas del mismo paciente: `r-2` a las 09:20 y `r-1` a las 09:10. | CE | Se usa la más temprana (`r-1`): una espera de 10 minutos; mínimo, media y máximo 10. |
| CP-CU14-19 | Una solicitud `REALIZADA` `s-1` a las 09:00 y dos realizaciones enlazadas del mismo paciente, `r-01` y `r-02`, ambas a las 09:10. | CE | El comparador desempata por id y seleccionaría `r-01`, pero el desempate no es observable en el agregado: cualquiera de las dos realizaciones produce una espera de 10 minutos, con mínimo, media y máximo 10. El caso documenta la regla, pero no la distingue. |
| CP-CU14-20 | Una solicitud `PENDIENTE` de tipo `TAC`; catálogo con un tipo cuyo nombre exacto es `TAC`, id `TP-2` y duración estimada 30 minutos. | CE | Se resuelve por nombre exacto: 1 solicitud, 30 minutos estimados y sala/equipo del tipo. |
| CP-CU14-21 | Una solicitud `PENDIENTE` de tipo `TP-1`; catálogo con id `TP-1`, nombre `Otro tipo` y duración estimada 15 minutos. | CE | No coincide por nombre; se resuelve por id: 1 solicitud, 15 minutos estimados y sala/equipo del tipo. |
| CP-CU14-22 | Una solicitud `PENDIENTE` de tipo `SIN-CATALOGO` y catálogo sin coincidencia por nombre ni por id. | CE | El grupo se conserva con 1 solicitud; minutos estimados, sala y equipo son `null`. |
| CP-CU14-23 | Una solicitud `PENDIENTE` de tipo `tac`; catálogo con nombre `TAC`, id `TP-2`, sin un tipo de id `tac`. | CE | El grupo `tac` conserva 1 solicitud y minutos estimados, sala y equipo `null`. |
| CP-CU14-24 | Una solicitud `CANCELADA` de tipo `TAC`; catálogo con nombre `TAC` y duración estimada de 30 minutos. | CE | Recursos cuenta la solicitud cancelada: 1 solicitud y `1 × 30 = 30` minutos estimados. |
| CP-CU14-25 | Tres solicitudes `PENDIENTE`, una por cada texto `TAC`, `TP-1` y `SIN-CATALOGO`, con tipos de catálogo necesarios para resolver los dos primeros. | CE | Los grupos se devuelven en el orden natural del texto en el `TreeMap`: `SIN-CATALOGO`, `TAC`, `TP-1`. |
| CP-CU14-26 | Una solicitud `PENDIENTE` de tipo ` TAC `; catálogo con nombre `TAC` e id `TP-2`, sin una entrada con id `TAC`. | CE | El repositorio encuentra el nombre al recortar el texto, pero el servicio exige igualdad exacta; el fallback por id no encuentra `TAC`. El grupo conserva 1 solicitud y minutos estimados, sala y equipo son `null`. |

El caso con adherencia mayor que 0 no se puede construir sin modificar CU09: las necesidades `PROGRAMADA` no se pueden crear con el flujo disponible; CU09 genera necesidades `PENDIENTE_PROGRAMACION`.

## 5. Caja blanca

| Decisión en `ServicioEstadisticasSolicitudes` | Verdadero | Falso |
| --- | --- | --- |
| `medicoId == null || medicoId.isBlank()` | CP-CU14-06 a CP-CU14-08 | CP-CU14-01 a CP-CU14-05 |
| Estado distinto de `REALIZADA` | CP-CU14-01 (`PENDIENTE`, `CANCELADA`), CP-CU14-12 a CP-CU14-14 | CP-CU14-01 (`s-1`, `s-2`), CP-CU14-09 a CP-CU14-11, CP-CU14-15 a CP-CU14-19 |
| No hay realización enlazada | CP-CU14-01 (`s-sin-realizacion`), CP-CU14-15 a CP-CU14-17 | CP-CU14-01 (`s-1`, `s-2`), CP-CU14-09 a CP-CU14-14, CP-CU14-18 y CP-CU14-19 |
| Duración negativa | CP-CU14-01 (`s-negativa`), CP-CU14-11 | CP-CU14-01 (`s-1`, `s-2`), CP-CU14-09, CP-CU14-10 y CP-CU14-18 a CP-CU14-19; CP-CU14-10 cubre duración cero |
| Mínimo por fecha-hora y desempate por id | CP-CU14-18, CP-CU14-19 | CP-CU14-09 a CP-CU14-17 |
| Lista de esperas vacía | CP-CU14-02, CP-CU14-03, CP-CU14-11 a CP-CU14-17, CP-CU14-20 a CP-CU14-26 | CP-CU14-01, CP-CU14-04, CP-CU14-05, CP-CU14-09, CP-CU14-10, CP-CU14-18 y CP-CU14-19 |
| Agrupación por `tipoPrueba` y resolución por nombre exacto | CP-CU14-01 (`TAC`), CP-CU14-20 | CP-CU14-01 (`TP-1`), CP-CU14-21 a CP-CU14-23 |
| Igualdad exacta del nombre después de buscarlo | CP-CU14-20 | CP-CU14-23, CP-CU14-26 |
| Resolución alternativa por id | CP-CU14-01 (`TP-1`), CP-CU14-21 | CP-CU14-01 (`TAC`), CP-CU14-20, CP-CU14-22 a CP-CU14-23, CP-CU14-26 |
| Tipo no encontrado en nombre ni id | CP-CU14-01 (`SIN-CATALOGO`), CP-CU14-22 a CP-CU14-23, CP-CU14-26 | CP-CU14-01 (`TAC`, `TP-1`), CP-CU14-20 a CP-CU14-21 |
| Solicitudes `CANCELADA` incluidas en uso de recursos | CP-CU14-01 (`s-cancelada`, `s-4`), CP-CU14-24 | CP-CU14-01 (`s-1`, `s-2`), CP-CU14-20 a CP-CU14-23 |
| Minutos estimados: cantidad por duración del tipo | CP-CU14-01 (`5 × 30`, `1 × 15`), CP-CU14-24 | CP-CU14-22 a CP-CU14-23 (sin tipo resuelto) |
| Orden natural del `TreeMap` | CP-CU14-25 | No aplica: la colección de salida se construye desde el `TreeMap` |
| Media con redondeo `HALF_UP` a escala 2 | CP-CU14-05 | CP-CU14-01 (media exacta `31.75`) |
| Total de necesidades igual a cero | CP-CU14-01, CP-CU14-02, CP-CU14-04 a CP-CU14-08, CP-CU14-09 a CP-CU14-26 | CP-CU14-03 |
| Necesidad en estado `PROGRAMADA` | Sin caso alcanzable con CU09 actual | CP-CU14-03 (necesidades pendientes) |

### Comprobación con mutaciones

Se mutó `ServicioEstadisticasSolicitudes` una modificación cada vez. Tras cada mutación se ejecutaron únicamente `ServicioEstadisticasSolicitudesTest` y `CU14EstadisticasSolicitudesParametrizadaTest`; después se restauró el fichero con `git checkout -- servidor/src/main/java/es/uclm/esi/iso2/B101/servidor/servicio/ServicioEstadisticasSolicitudes.java`.

| # | Mutación | CP que la detectan | Resultado |
| --- | --- | --- | --- |
| 1 | Quitar el filtro de estado `REALIZADA` en el cálculo de esperas | CP-CU14-12, CP-CU14-13 y CP-CU14-14 | Detectada |
| 2 | Descartar también las duraciones cero | CP-CU14-10 | Detectada |
| 3 | Quitar el descarte de duraciones negativas | CP-CU14-01 y CP-CU14-11 | Detectada |
| 4 | Elegir con `max` en lugar de `min` la realización enlazada | CP-CU14-01 y CP-CU14-18 | Detectada |
| 5 | Quitar el filtro por `solicitudId` de las realizaciones | CP-CU14-15 y CP-CU14-16 | Detectada |
| 6 | Quitar la igualdad exacta del nombre del tipo | CP-CU14-23 y CP-CU14-26 | Detectada |
| 7 | Cambiar `HALF_UP` por `DOWN` en la media | CP-CU14-05 | Detectada |
| 8 | Sumar cantidad de solicitudes y duración en vez de multiplicarlas | CP-CU14-01, CP-CU14-04, CP-CU14-20, CP-CU14-21 y CP-CU14-24 | Detectada |
| 9 | Sustituir `TreeMap` por `LinkedHashMap` en la agrupación | CP-CU14-25 | Detectada |
| 10 | Devolver cero en vez de `null` si no hay necesidades | CP-CU14-01, CP-CU14-02 y CP-CU14-04 | Detectada |
| 11 | Quitar `thenComparing(PruebaRealizada::getId)` | Ninguno | Sobrevive: CP-CU14-19 usa realizaciones con la misma fecha-hora; cualquiera produce la misma espera y las mismas estadísticas agregadas. |
| 12 | Contar todas las necesidades sin filtrar por estado | CP-CU14-03 | Detectada |

No se añadieron pruebas para las mutaciones.

## 6. Trazabilidad JUnit

| Caso(s) | Clase de prueba | Método JUnit |
| --- | --- | --- |
| CP-CU14-01 | `ServicioEstadisticasSolicitudesTest` | `calculaEsperasUsoYAdherenciaSobreLosDatosPropios` |
| CP-CU14-02 | `ServicioEstadisticasSolicitudesTest` | `devuelveVaciosCuandoNoHaySolicitudesNiNecesidades` |
| CP-CU14-03 | `ServicioEstadisticasSolicitudesTest` | `devuelveCeroPorCientoCuandoHayNecesidadesNoProgramadas` |
| CP-CU14-04 | `CU14EstadisticasSolicitudesParametrizadaTest` | `aislaLasEstadisticasPorMedico` |
| CP-CU14-05 | `CU14EstadisticasSolicitudesParametrizadaTest` | `redondeaLaMediaDeLasEsperas` |
| CP-CU14-06 a CP-CU14-08 | `CU14EstadisticasSolicitudesParametrizadaTest` | `rechazaUnMedicoIdInvalido` |
| CP-CU14-09 a CP-CU14-14 | `CU14EstadisticasSolicitudesParametrizadaTest` | `filtraLasEsperasPorEstadoYDuracion` |
| CP-CU14-15 a CP-CU14-17 | `CU14EstadisticasSolicitudesParametrizadaTest` | `requiereSolicitudIdYPacienteEnlazados` |
| CP-CU14-18 y CP-CU14-19 | `CU14EstadisticasSolicitudesParametrizadaTest` | `seleccionaLaRealizacionMasTemprana` |
| CP-CU14-20 a CP-CU14-23 y CP-CU14-26 | `CU14EstadisticasSolicitudesParametrizadaTest` | `resuelveTipoPorNombreExactoPorIdOSinCatalogo` |
| CP-CU14-24 | `CU14EstadisticasSolicitudesParametrizadaTest` | `incluyeSolicitudesCanceladasEnUsoDeRecursos` |
| CP-CU14-25 | `CU14EstadisticasSolicitudesParametrizadaTest` | `ordenaGruposPorTexto` |

## 7. Dependencias y posibles defectos

- CU13 (`ServicioRealizacionPruebas`) crea `PruebaRealizada` con `solicitudId=null`.
- CU09 (`ServicioPrescripcionesSeguimiento`) genera necesidades `PENDIENTE_PROGRAMACION`; no genera necesidades `PROGRAMADA`.
- Los grupos de recursos se almacenan en un `TreeMap` por el texto de tipo; sus claves distinguen mayúsculas y minúsculas.
- El desempate por id entre realizaciones con la misma fecha-hora, descrito en CP-CU14-19, no es observable en el agregado: ambas producen la misma duración y las mismas estadísticas.

## 8. Pruebas HTTP y cliente existentes

No se añaden casos HTTP o de cliente a este diseño. Se toman como referencia únicamente las pruebas existentes:

| Nivel | Clase de prueba | Métodos existentes |
| --- | --- | --- |
| HTTP del servidor | `EstadisticasSolicitudesHttpHandlerTest` | `responde401CuandoFaltaLaSesionOEsInvalida`; `responde403YAuditaCuandoNoEsMedicoONoTieneAsociacion`; `respondeLasEstadisticasVaciasYRegistraLaConsulta` |
| Cliente HTTP | `ClienteEstadisticasSolicitudesHttpTest` | `consultaLaRutaConLaSesionMedica`; `devuelveLosErroresHttpYValidaUrlYToken` |
| Integración cliente-servidor | `EstadisticasSolicitudesIntegracionTest` | `consultaEstadisticasConLoginRealDeMedicoYDevuelveVaciosSinDatos` |

Huecos observables en esas pruebas existentes:

- HTTP: no hay aserciones de una respuesta con estadísticas no vacías; la prueba de éxito comprueba el cuerpo vacío, el tipo de contenido y la auditoría.
- HTTP: no se comprueban expresamente la ruta inexistente, método no permitido, parámetros de consulta, respuestas 400/404/405/500 ni cabeceras de seguridad.
- Cliente: no hay validación/deserialización del JSON de estadísticas; el cliente conserva el código HTTP y el cuerpo como texto.
- Integración: solo se consulta el estado vacío y la respuesta tras cerrar sesión; no contiene datos de solicitudes, historial, tipos ni necesidades.

## 9. Ejecución

| Fecha | Versión | Comando | Resultado |
| --- | --- | --- | --- |
| 13/12/2026 | 1.7.0-SNAPSHOT | `mvn -B -pl servidor -Dtest=ServicioEstadisticasSolicitudesTest,CU14EstadisticasSolicitudesParametrizadaTest test` | 26/26 correctas: 23 parametrizadas y 3 de servicio. |
| 13/12/2026 | 1.7.0-SNAPSHOT | `mvn -B -pl servidor -Dtest=ServicioEstadisticasSolicitudesTest,CU14EstadisticasSolicitudesParametrizadaTest test` (tras cada una de las 12 mutaciones) | 11 de 12 mutaciones detectadas; la 11 sobrevive por equivalencia en el agregado. El servicio se restauró con `git checkout --` tras cada ejecución. |
| 13/12/2026 | 1.7.0-SNAPSHOT | `mvn -B clean verify` | `BUILD SUCCESS`: 1334 pruebas correctas (servidor 1171, cliente 163), 0 fallos, 0 errores y 0 omitidas. |
