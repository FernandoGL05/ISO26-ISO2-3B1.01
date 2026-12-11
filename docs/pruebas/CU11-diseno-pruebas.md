# Diseño de pruebas · CU11 Consultar disponibilidad de agendas
 
| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU11 · consulta de huecos disponibles de la agenda del médico |
| Actor | Médico |
| Responsable | Diego Calcerrada Romero |
| Issues | #70 (servidor), #71 (cliente) |
| Iteración | Integrado fuera de orden antes de la release v0.1.0 (D-027) |
| Fecha de diseño | 11/12/2026, retrospectivo |
| Integración original | PR #23, 23/11/2026, versión 1.0.0-SNAPSHOT (commit `2313b05`, 22/11/2026) |
| Rama de origen | `feature/cu11-disponibilidad-agendas` (renumeración CU10 → CU11 en `ae3e77c`, D-034) |
| Versión actual | cliente y servidor 1.4.0 |
| Rama diseñada | `bugfix/diagramas-cu11-cu13` |
| Base | `develop` en el commit `b9ef9ed` |
 
Los resultados esperados proceden del contrato documentado en [CU11-disponibilidad-agendas.md](../CU11-disponibilidad-agendas.md), del README y de las decisiones D-027, D-028, D-030 y D-034. No se considera correcto un resultado solo porque el código actual lo admita.
 
CU11 solo consulta; no reserva huecos ni crea citas. La asignación corresponde a CU02 y CU16. No se diseñarán casos que hagan que CU11 modifique citas.
 
## 1. Precondiciones y datos iniciales
 
- Día de referencia: martes 01/12/2026. Intervalo base `desde = 09:00`, `hasta = 11:00`.
- Repositorios en memoria nuevos por prueba.
- Citas de partida en el servicio: `cita-1` de `medico-1` a las 09:30 (RM); `cita-2` de `medico-2` a las 10:00 (RM); `cita-3` de `medico-1` a las 10:30 (TAC), cancelada.
- En el handler, `cita-1` de `medico-1` a las 09:30 (TAC) y consulta `?tipoPrueba=RM&desde=2026-12-01T09:00&hasta=…&duracionMinutos=30`.
- Identidades del handler: `Bearer token-medico` → `medico-1` / `USR-004`; `Bearer token-otro-rol` → sin rol médico / `USR-003`.
- Integración: usuarios de demostración `medico1` y `medico2` autenticados por CU01.
- Auditoría en memoria; se pierde al reiniciar.
 
CE significa clase de equivalencia, VL valor límite y CE-error conjetura de errores.
 
## 2. Valores de prueba
 
| Entrada o condición | Clase | Validez | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Texto válido | Válida | `medico-1`, `medico-2` | CE |
| | Nulo/vacío/espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `tipoPrueba` | Texto válido | Válida | `RM`, `TAC`, `RM con contraste` | CE |
| | Nulo/vacío/espacios | Inválida | `null`, `""`, `" "` | CE / VL / CE-error |
| `desde` / `hasta` | Mismo día y `desde < hasta` | Válido | 09:00–11:00 | CE |
| | `desde == hasta` | Inválido | 09:00–09:00 | VL |
| | `desde > hasta` | Inválido | 11:00–09:00 | CE |
| | Días distintos | Inválido | 01/12 09:00 – 02/12 11:00 | CE |
| | Nulo | Inválido | `null` | CE |
| `duracionMinutos` | 1..1440 | Válido | 1, 30, 1440 | CE / VL |
| | ≤ 0 o > 1440 | Inválido | 0, 1441 | VL |
| | No divide el intervalo | Válido | 45 sobre 09:00–10:00 | VL |
| Citas del médico | Ninguna | Válida | repositorio vacío | CE |
| | Propia activa | Ocupa hueco | `cita-1` 09:30 | CE |
| | De otro médico | No ocupa | `cita-2` 10:00 | CE |
| | Cancelada | No ocupa | `cita-3` 10:30 | CE |
| | Solape parcial | Ocupa dos huecos | cita a las 09:15 con huecos de 30 | CE-error |
| Horarios (CU22) | Repositorio no configurado | Inválido | `null` | CE |
| | Activo / inactivo | Válido | martes 09:30–10:30 activo, 10:30–11:00 inactivo | CE |
| Sesión | Bearer válido de médico | Válida | `token-medico` | CE |
| | Ausente / inválida / expirada / cerrada | Inválida | sin cabecera, `token-inexistente` | CE |
| Rol | Médico con asociación | Válido | `USR-004 → medico-1` | CE |
| | Sin rol médico / sin asociación | Inválido | `USR-003`; médico sin `medicoId` | CE |
| Query HTTP | Cuatro parámetros exactos | Válida | consulta base | CE |
| | Ausente/incompleta/duplicada/extra | Inválida | `?tipoPrueba=RM`, `desde` repetido, `&medicoId=medico-2` | CE / CE-error |
| | Fecha o número mal formados | Inválida | `desde=ayer`, `duracionMinutos=treinta` | CE-error |
| Método HTTP | GET | Válido | GET | CE |
| | Otro | Inválido | POST | CE |
| Ruta HTTP | Exacta | Válida | `/api/agendas/disponibilidad` | CE |
| | Con sufijo | Inválida | `/api/agendas/disponibilidad/x` | CE |
| Cliente | Datos válidos | Válido | `RM con contraste`, 09:00–12:00, 30 | CE |
| | `tipoPrueba` vacío / intervalo de varios días | Inválido | `""`; 01/12–02/12 | CE |
 
## 3. Estrategia de combinación
 
- **Servicio:** each use. Cada parámetro inválido se prueba con los demás válidos.
- **Citas:** combinación de propia/ajena y activa/cancelada en un único escenario, porque el resultado esperado depende de la mezcla.
- **Límites:** `duracionMinutos` en 0, 1, 1440 y 1441; intervalo vacío (`desde == hasta`).
- **HTTP:** each use para autenticación, rol, método, ruta y parámetros.
- **Cliente:** each use para datos locales y formación de la petición.
- **Integración:** aislamiento entre dos médicos autenticados por CU01 y rechazo de sesiones no válidas.
- No se usa pairwise: las entradas tienen reglas independientes.
 
## 4. Tabla de casos de prueba
 
Convención:
 
- Excepción Java: `IllegalArgumentException`, `IllegalStateException`.
- Código HTTP: 200, 400, 401, 403, 404, 405, 500.
- Código de error JSON: `SOLICITUD_INVALIDA`, `NO_AUTENTICADO`, `PROHIBIDO`, `NO_ENCONTRADO`, `METODO_NO_PERMITIDO`, `ERROR_INTERNO`.
- Motivo de auditoría: `OK`, `ACCESO_NO_AUTORIZADO`.
 
### Tabla 1 · Consultar disponibilidad en el servicio
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU11-01 | medico-1, RM, 09:00–11:00, 30; citas propia 09:30, ajena 10:00 y cancelada 10:30 | CE | Huecos 09:00–09:30, 10:00–10:30, 10:30–11:00 |
| CP-CU11-02 | medico-1, RM, 09:00–11:00, 30; sin citas | CE | Cuatro huecos consecutivos de 30 min |
| CP-CU11-03 | medicoId=""; resto válido | VL | IllegalArgumentException |
| CP-CU11-04 | medicoId=null; resto válido | CE | IllegalArgumentException |
| CP-CU11-05 | tipoPrueba=" "; resto válido | CE-error | IllegalArgumentException |
| CP-CU11-06 | tipoPrueba=null; resto válido | CE | IllegalArgumentException |
| CP-CU11-07 | desde == hasta (09:00) | VL | IllegalArgumentException |
| CP-CU11-08 | hasta al día siguiente | CE | IllegalArgumentException |
| CP-CU11-09 | desde 11:00, hasta 09:00 | CE | IllegalArgumentException |
| CP-CU11-10 | desde=null | CE | IllegalArgumentException |
| CP-CU11-11 | duracionMinutos=0 | VL | IllegalArgumentException |
| CP-CU11-12 | duracionMinutos=1, 09:00–09:03 | VL | Tres huecos de 1 min |
| CP-CU11-13 | duracionMinutos=1440, 09:00–11:00 | VL | Lista vacía (el hueco no cabe) |
| CP-CU11-14 | duracionMinutos=1441 | VL | IllegalArgumentException |
| CP-CU11-15 | 09:00–10:00, duración 45 | VL | Un único hueco 09:00–09:45 |
| CP-CU11-16 | 09:00–10:00, 30; cita propia a las 09:15 | CE-error | Lista vacía (ambos huecos solapan) |
 
### Tabla 2 · Disponibilidad con horarios (CU22)
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU11-17 | Servicio sin repositorio de horarios | CE | IllegalStateException |
| CP-CU11-18 | Horario activo martes 09:30–10:30 (30 min), horario inactivo 10:30–11:00, cita 09:30 | CE | Un hueco 10:00–10:30 |
 
### Tabla 3 · Autenticación y autorización HTTP
 
| ID | Sesión / rol | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU11-19 | Sin cabecera `Authorization` | CE | 401 `NO_AUTENTICADO`; sin auditoría |
| CP-CU11-20 | `Bearer token-inexistente` | CE | 401 `NO_AUTENTICADO` |
| CP-CU11-21 | Usuario sin rol médico (`USR-003`) | CE | 403 `PROHIBIDO`; auditoría `CONSULTAR_DISPONIBILIDAD_AGENDA`, fallo, `ACCESO_NO_AUTORIZADO` |
| CP-CU11-22 | Rol médico sin `medicoId` asociado | CE | 403 `PROHIBIDO`; auditoría `ACCESO_NO_AUTORIZADO` |
| CP-CU11-23 | Sesión expirada o cerrada (CU01) | CE | 401 |
 
### Tabla 4 · Consulta, parámetros y rutas HTTP
 
| ID | Petición | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU11-24 | GET con los cuatro parámetros, médico válido | CE | 200; huecos JSON; excluye 09:30; auditoría `OK` con `USR-004`, `MEDICO`, `medico-1` |
| CP-CU11-25 | Solo `?tipoPrueba=RM` | CE | 400 `SOLICITUD_INVALIDA` |
| CP-CU11-26 | `desde` repetido | CE-error | 400 `SOLICITUD_INVALIDA` |
| CP-CU11-27 | Parámetro extra `medicoId=medico-2` | CE-error | 400; no se consulta otra agenda |
| CP-CU11-28 | Sin query | CE | 400 `SOLICITUD_INVALIDA` |
| CP-CU11-29 | `desde=ayer` | CE-error | 400 `SOLICITUD_INVALIDA` |
| CP-CU11-30 | `duracionMinutos=treinta` | CE-error | 400 `SOLICITUD_INVALIDA` |
| CP-CU11-31 | POST a la ruta | CE | 405 `METODO_NO_PERMITIDO`; cabecera `Allow: GET` |
| CP-CU11-32 | GET `/api/agendas/disponibilidad/x` | CE | 404 `NO_ENCONTRADO` |
 
### Tabla 5 · Contrato del cliente
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU11-33 | `RM con contraste`, 09:00–12:00, 30 | CE | GET a `/api/agendas/disponibilidad?…`, `tipoPrueba=RM+con+contraste`, `Bearer` enviado; 200 y `esExito` |
| CP-CU11-34 | `tipoPrueba=""` | CE | IllegalArgumentException; no se envía petición |
| CP-CU11-35 | Intervalo 01/12 09:00 – 02/12 09:00 | CE | IllegalArgumentException; no se envía petición |
 
### Tabla 6 · Integración real
 
| ID | Escenario | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU11-36 | `medico1` y `medico2` consultan la misma franja | CE/privacidad | Cada uno ve solo los huecos de su agenda |
| CP-CU11-37 | Token inexistente, cerrado o caducado en el servidor completo | CE | 401 |
| CP-CU11-38 | Flujo E2E del médico CU08 → CU13 desde el cliente | CE | La consulta de disponibilidad devuelve 200 |
 
## 5. Caja blanca
 
### 5.1. Decisiones concretas
 
| Método | Decisión | Casos verdadero | Casos falso |
| --- | --- | --- | --- |
| `validarIdentificador(valor,nombre)` | `valor == null \|\| valor.isBlank()` | CP-CU11-04, 06 (A=true); CP-CU11-03, 05 (A=false, B=true) | CP-CU11-01 (A=false, B=false) |
| `consultarDisponibilidad` | `desde == null \|\| hasta == null \|\| !desde.isBefore(hasta) \|\| !mismoDía` | CP-CU11-10 (A); CP-CU11-07, 09 (C); CP-CU11-08 (D) | CP-CU11-01 |
| `consultarDisponibilidad` | `duracion <= 0 \|\| duracion > 1440` | CP-CU11-11 (A); CP-CU11-14 (A=false, B=true) | CP-CU11-12, 13 |
| `consultarDisponibilidad` | filtro `estado != CANCELADA` | CP-CU11-01 (cita-1 incluida) | CP-CU11-01 (cita-3 excluida) |
| `calcularHuecos` | bucle `!finHueco.isAfter(hasta)` | CP-CU11-01, 02, 12 | CP-CU11-13 (ninguna iteración); CP-CU11-15 (sale con resto) |
| `calcularHuecos` | hueco ocupado por solape | CP-CU11-01 (09:30), 16 | CP-CU11-01 (09:00, 10:00, 10:30) |
| `consultarDisponibilidadConHorarios` | `repositorioHorarios == null` | CP-CU11-17 | CP-CU11-18 |
| `consultarDisponibilidadConHorarios` | horario activo y del mismo día | CP-CU11-18 (activo) | CP-CU11-18 (inactivo) |
| `AgendasHttpHandler.procesar` | ruta distinta | CP-CU11-32 | CP-CU11-24 |
| `AgendasHttpHandler.procesar` | método distinto de GET | CP-CU11-31 | CP-CU11-24 |
| `autenticarMedico` | cabecera ausente o Bearer mal formado | CP-CU11-19 | CP-CU11-24 |
| `autenticarMedico` | `autorizador.autenticar` vacío | CP-CU11-20, 23 | CP-CU11-24 |
| `autenticarMedico` | `!tieneRolMedico \|\| medicoId == null \|\| medicoId.isBlank()` | CP-CU11-21 (A=true); CP-CU11-22 (A=false, B=true) | CP-CU11-24 |
| `leerParametros` | query nula o vacía | CP-CU11-28 | CP-CU11-24 |
| `leerParametros` | nombre desconocido, valor vacío o repetido | CP-CU11-26, 27 | CP-CU11-24 |
| `leerParametros` | conjunto de claves distinto del esperado | CP-CU11-25 | CP-CU11-24 |
 
### 5.2. Cortocircuito y MC/DC
 
`duracionMinutos <= 0 || duracionMinutos > 1440`:
 
- CP-CU11-11 (0): A=true, B no se evalúa.
- CP-CU11-14 (1441): A=false, B=true.
- CP-CU11-12 (1) y CP-CU11-13 (1440): A=false, B=false. Son los límites válidos.
 
La condición del intervalo tiene cuatro condiciones encadenadas con `||`. CP-CU11-10, 07, 08 y 01 hacen variar una condición cada vez con las anteriores a `false`, lo que demuestra su independencia bajo cortocircuito. La condición `hasta == null` no tiene un caso propio; añadirlo completaría MC/DC.
 
## 6. Trazabilidad JUnit
 
| Casos | Clase y método JUnit | Modalidad | Aserciones verificadas y alcance |
| --- | --- | --- | --- |
| CP-CU11-01 | `ServicioAgendasTest.calculaHuecosLibresYExcluyeCitasDeOtrosMedicosYCitasCanceladas` | Individual | Lista exacta de tres huecos. |
| CP-CU11-03, CP-CU11-05, CP-CU11-07, CP-CU11-08, CP-CU11-11 | `ServicioAgendasTest.rechazaIdentificadoresIntervalosYDuracionesInvalidos` | Agrupada | Una aserción `IllegalArgumentException` por caso. |
| CP-CU11-17, CP-CU11-18 | `ServicioAgendasTest.consultaDisponibilidadRespetandoHorariosActivosConfigurados` | Agrupada | `IllegalStateException` sin horarios y lista exacta con horarios. |
| CP-CU11-19, CP-CU11-21 | `AgendasHttpHandlerTest.exigeSesionValidaYRolMedico` | Agrupada | 401 y 403; auditoría de rechazo con usuario, operación y motivo. No comprueba el código JSON del 401. |
| CP-CU11-24 | `AgendasHttpHandlerTest.devuelveHuecosDeLaAgendaDelMedicoAutenticado` | Individual | 200, huecos esperados y no esperados, registro de auditoría completo. |
| CP-CU11-25, CP-CU11-26 | `AgendasHttpHandlerTest.rechazaParametrosDuplicadosOIncompletos` | Agrupada | 400; no comprueba el código JSON. |
| CP-CU11-27, CP-CU11-36 | `AutenticacionPrescripcionesAgendasIntegracionTest.medicoAutenticadoConsultaSoloLaDisponibilidadDeSuAgendaEnCu10` | Integración | Agendas aisladas entre `medico1` y `medico2`; 400 con `medicoId` extra. El nombre del método conserva la numeración anterior a D-034. |
| CP-CU11-33 | `ClienteAgendasHttpTest.consultaDisponibilidadCodificandoLosParametrosYEnviandoElToken` | Individual | Método, ruta, codificación y Bearer. |
| CP-CU11-34, CP-CU11-35 | `ClienteAgendasHttpTest.rechazaConsultaInvalidaAntesDeEnviarLaPeticion` | Agrupada | Excepción y ausencia de petición. |
| CP-CU11-37 | `AplicacionServidorE2EIntegracionTest.todosLosEndpointsDeCasosDeUsoRequierenUnaSesionValidaYLogoutLaRevoca` | Integración | 401 en la ruta de disponibilidad con token inexistente, cerrado y caducado. |
| CP-CU11-38 | `AplicacionServidorE2EIntegracionTest.medicoCompletaCu08ACu12YLosRepositoriosCompartidosPropaganLosResultados` | Integración | 200 en la consulta del cliente. |
| CP-CU11-01, CP-CU11-02, CP-CU11-12, CP-CU11-13, CP-CU11-15, CP-CU11-16 | `CU11DisponibilidadAgendasParametrizadaTest.calculaHuecos` | Parametrizada (`@CsvSource`) | Lista exacta de huecos por caso: mezcla de citas propia, ajena y cancelada; sin citas; duraciones límite 1 y 1440; duración que no divide el intervalo; solape parcial a las 09:15. |
| CP-CU11-03, CP-CU11-04, CP-CU11-05, CP-CU11-06, CP-CU11-07, CP-CU11-09, CP-CU11-10, CP-CU11-11, CP-CU11-14 | `CU11DisponibilidadAgendasParametrizadaTest.rechazaEntradasInvalidas` | Parametrizada (`@CsvSource`) | `IllegalArgumentException` por cada entrada inválida con el resto válido (each use): `medicoId` y `tipoPrueba` nulos, vacíos o en blanco; intervalo vacío o invertido; `desde` nulo; duración 0 y 1441. |
| CP-CU11-08 | `CU11DisponibilidadAgendasParametrizadaTest.rechazaIntervaloDeVariosDias` | Parametrizada (`@CsvSource`) | `IllegalArgumentException` si `hasta` cae al día siguiente. |
| CP-CU11-17, CP-CU11-18 | `CU11DisponibilidadAgendasParametrizadaTest.respetaHorariosOperativos` | Parametrizada (`@CsvSource`) | `IllegalStateException` sin repositorio de horarios; con horarios, solo el hueco 10:00–10:30 (activo, sin cita). |
 
Los casos del servicio (tablas 1 y 2, CP-CU11-01 a 18) tienen ya evidencia parametrizada en `CU11DisponibilidadAgendasParametrizadaTest`.
 
**Casos sin evidencia automatizada (pendientes de implementar):** CP-CU11-20, 22, 23 (en el servidor aislado), 28, 29, 30, 31 y 32, todos de la capa HTTP. Se recomienda añadirlos en una clase parametrizada del handler (`AgendasHttpHandler`) con servidor HTTP temporal, `@ParameterizedTest` y `@CsvSource`, como en `AgendasHttpHandlerTest`.
 
## 7. Dependencias y posibles defectos
 
- **CU17:** los bloqueos de agenda no se aplican en la disponibilidad. Un hueco bloqueado aparece como libre.
- **CU22:** la variante con horarios no está expuesta por HTTP; el endpoint ignora los horarios operativos.
- **CU20:** `tipoPrueba` no se valida contra el catálogo.
 
Posibles defectos separados:
 
1. El solape de una cita se calcula con la duración del hueco consultado, no con la duración real de la cita (`Cita.duracionMinutos`).
2. Un hueco libre según CU11 puede estar bloqueado en CU17.
 
## 8. Ejecución
 
- Comando: `mvn -B -pl servidor test`.
- Fecha y entorno: 11/12/2026, en local, con Maven 3.9.9 y Java 21 (`release 21`).
- Resultado del servidor: `BUILD SUCCESS`. La clase nueva `CU11DisponibilidadAgendasParametrizadaTest` ejecuta 18 pruebas sin fallos.
- Cliente: **no ejecutado** en esta pasada. `mvn -B clean verify` se detuvo en local sin terminar en `CU08ClientePrescripcionesParametrizadaTest` (módulo cliente), que no pertenece a CU11, por lo que no hay cifras del cliente.
 
| Módulo | Pruebas | Fallos | Errores | Omitidas |
| --- | ---: | ---: | ---: | ---: |
| Servidor | 878 | 0 | 0 | 0 |
| Cliente | no ejecutado | | | |
 
| Métrica JaCoCo | Servidor | Cliente |
| --- | ---: | ---: |
| Líneas | pendiente | no ejecutado |
| Ramas | pendiente | no ejecutado |
 
La cobertura se completa con la fila Total de `servidor/target/site/jacoco/index.html` tras `mvn -B clean verify`.
 
Las clases JUnit asociadas son:
 
- `servidor/.../servicio/CU11DisponibilidadAgendasParametrizadaTest.java`
- `servidor/.../servicio/ServicioAgendasTest.java`
- `servidor/.../api/AgendasHttpHandlerTest.java`
- `servidor/.../api/AutenticacionPrescripcionesAgendasIntegracionTest.java`
- `cliente/.../cu11/ClienteAgendasHttpTest.java`
- `cliente/.../AplicacionServidorE2EIntegracionTest.java`
