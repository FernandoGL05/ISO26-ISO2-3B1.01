# Diseño de pruebas · CU13 Registrar la realización de una prueba
 
| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU13 · registro de prueba realizada o de incidencia de realización |
| Actor | Médico |
| Responsable | Diego Calcerrada Romero |
| Issues | #80 (Servidor), #81 (Cliente) |
| Iteración | Integrado fuera de orden antes de la release v0.1.0 (D-027); verificación de autorización planificada en IT7 (D-028) |
| Fecha de diseño | 11/12/2026, retrospectivo |
| Integración original | PR #23, 23/11/2026, versión 1.0.0-SNAPSHOT (commit `a788869`, 22/11/2026) |
| Rama de origen | `feature/cu13-realizacion-prueba` (renumeración CU12 → CU13, D-034) |
| Versión actual | cliente y servidor 1.4.0 |
| Rama diseñada | `bugfix/diagramas-cu11-cu13` |
| Base | `develop` en el commit `b9ef9ed` |
 
Los resultados esperados proceden del contrato documentado en [CU13-realizacion-prueba.md](../CU13-realizacion-prueba.md), del README y de las decisiones D-027, D-028, D-030 y D-034. No se considera correcto un resultado solo porque el código actual lo admita.
 
CU13 registra el resultado de una cita. La solicitud de CU10 no cambia automáticamente de estado (D-034); no se diseñarán casos que lo exijan.
 
## 1. Precondiciones y datos iniciales
 
- Reloj fijo: 22/11/2026 10:00 UTC.
- `cita-1`: `paciente-1`, `medico-1`, RM, 22/11/2026 09:00, estado `PROGRAMADA`.
- `cita-2`: asignada a otro médico (handler). `cita-cancelada`: de `medico-1`, cancelada.
- Identidades del handler: `USR-002 → medico-1`; `USR-003` sin rol médico.
- Integración: usuarios `medico1`, `medico2` y `paciente1` de la demostración.
- Repositorios de citas, historial, incidencias y auditoría en memoria.
 
CE significa clase de equivalencia, VL valor límite y CE-error conjetura de errores.
 
## 2. Valores de prueba
 
| Entrada o condición | Clase | Validez | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Asignado a la cita | Válido | `medico-1` | CE |
| | No asignado | Inválido (404) | `medico-2` | CE |
| | Nulo/vacío/espacios | Inválido | `null`, `""`, `" "` | CE / VL |
| `citaId` | Existente y pendiente | Válido | `cita-1` | CE |
| | Inexistente | Inválido (404) | `desconocida` | CE |
| | Nulo/vacío/espacios | Inválido | `null`, `""`, `" "` | CE / VL |
| Estado de la cita | `PROGRAMADA` / `CONFIRMADA` | Válido | `cita-1`, cita confirmada | CE |
| | `CANCELADA` | Inválido (409) | `cita-cancelada` | CE |
| | `REALIZADA` o con prueba previa | Inválido (409) | segundo registro | CE |
| `resultado` | `REALIZADA`, `INCIDENCIA` | Válido | ambos | CE |
| | Otro / vacío | Inválido | `OTRO`, `""` | CE |
| `descripcion` | Texto con `INCIDENCIA` | Válido | `Fallo del equipo…`, texto con comillas y salto de línea | CE / CE-error |
| | Ausente o vacía con `INCIDENCIA` | Inválido | ausente, `""` | CE / VL |
| | Presente con `REALIZADA` | Inválido | `"x"` | CE-error |
| Cuerpo JSON | `citaId` + `resultado` (+ `descripcion`) | Válido | casos anteriores | CE |
| | Malformado / campo extra / falta `citaId` | Inválido | `{`, `{"citaId":"cita-1","resultado":"REALIZADA","x":"1"}`, `{"resultado":"REALIZADA"}` | CE / CE-error |
| Tamaño del cuerpo | 16384 / 16385 bytes | Válido / inválido | JSON UTF-8 exacto | VL |
| `Content-Type` | `application/json` | Válido | | CE |
| | Ausente u otro | Inválido | `text/plain` | CE |
| Sesión | Bearer válido de médico | Válida | `MEDICO_1` | CE |
| | Ausente / inexistente / expirada / cerrada | Inválida | sin cabecera, `token-inexistente` | CE |
| Rol | Médico asociado / sin rol / médico sin asociación / paciente | Según caso | `USR-002`, `USR-003`, `paciente1` | CE |
| Método y ruta | POST `/api/realizaciones-prueba` | Válido | | CE |
| | GET / ruta con sufijo / query | Inválido | GET, `/api/realizaciones-prueba/x`, `?a=1` | CE |
 
## 3. Estrategia de combinación
 
- **Servicio:** each use sobre médico, cita y estado de la cita, para ambas operaciones.
- **Resultado × descripción:** todas las combinaciones (`REALIZADA`/`INCIDENCIA` × descripción presente/ausente/vacía), porque la validez depende de la pareja.
- **HTTP:** each use para sesión, rol, método, ruta, query, `Content-Type`, tamaño y JSON.
- **Cliente:** each use sobre datos locales y cuerpo enviado.
- **Integración:** sesiones reales de CU01 y propagación a CU04, CU05 y CU12.
 
## 4. Tabla de casos de prueba
 
Convención:
 
- Excepción Java: `IllegalArgumentException`, `NoSuchElementException`, `IllegalStateException`.
- Código HTTP: 201, 400, 401, 403, 404, 405, 409, 500.
- Código de error JSON: `SOLICITUD_INVALIDA`, `NO_AUTENTICADO`, `PROHIBIDO`, `NO_ENCONTRADO`, `METODO_NO_PERMITIDO`, `ESTADO_INCOMPATIBLE`, `ERROR_INTERNO`.
- Motivos de auditoría: `ROL_MEDICO_REQUERIDO`, `MEDICO_NO_ASOCIADO`, `NO_ENCONTRADA_O_NO_AUTORIZADA`, `ESTADO_INCOMPATIBLE`.
 
### Tabla 1 · Registrar realización en el servicio
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-01 | medico-1, cita-1 (PROGRAMADA) | CE | Prueba con cita-1, paciente-1, RM y fecha fija; cita `REALIZADA`; historial actualizado; sin incidencias |
| CP-CU13-02 | medico-1, cita CONFIRMADA | CE | Prueba registrada; cita `REALIZADA` |
| CP-CU13-03 | medico-2, cita-1 | CE/privacidad | NoSuchElementException; cita sin cambios |
| CP-CU13-04 | medico-1, desconocida | CE | NoSuchElementException |
| CP-CU13-05 | medico-1, cita-cancelada | CE | IllegalStateException |
| CP-CU13-06 | Segundo registro sobre cita-1 | CE | IllegalStateException; una sola prueba en el historial |
| CP-CU13-07 | medicoId=null | CE | IllegalArgumentException |
| CP-CU13-08 | medicoId="" | VL | IllegalArgumentException |
| CP-CU13-09 | citaId=" " | CE-error | IllegalArgumentException |
| CP-CU13-10 | Cita no realizada pero con prueba previa en el historial | CE-error | IllegalStateException |
 
### Tabla 2 · Registrar incidencia en el servicio
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-11 | medico-1, cita-1, descripción válida | CE | Incidencia con asunto fijo, cita-1 y paciente-1; cita sigue `PROGRAMADA`; historial vacío |
| CP-CU13-12 | medico-1, cita-cancelada | CE | IllegalStateException |
| CP-CU13-13 | medico-1, cita ya realizada | CE | IllegalStateException |
| CP-CU13-14 | medico-2, cita-1 | CE/privacidad | NoSuchElementException |
| CP-CU13-15 | Dos incidencias sobre la misma cita pendiente | CE | Ambas registradas; la cita sigue pendiente |
 
### Tabla 3 · Entidad `PruebaRealizada`
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-16 | Datos básicos sin solicitud ni cita | CE | Campos asignados; `solicitudId` y `citaId` nulos |
| CP-CU13-17 | Con `citaId=cita-1` | CE | `getCitaId()` devuelve cita-1 |
| CP-CU13-18 | `citaId=" "` | CE-error | IllegalArgumentException |
| CP-CU13-19 | id, paciente o tipo vacíos; fecha nula; `solicitudId=" "` | CE / VL | IllegalArgumentException por cada uno |
 
### Tabla 4 · Autenticación y autorización HTTP
 
| ID | Sesión / rol | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-20 | Sin cabecera | CE | 401 |
| CP-CU13-21 | Usuario sin rol médico | CE | 403; auditoría `REGISTRAR_RESULTADO_REALIZACION`, `ROL_MEDICO_REQUERIDO` |
| CP-CU13-22 | Médico sin asociación clínica | CE | 403; motivo `MEDICO_NO_ASOCIADO` |
| CP-CU13-23 | Paciente autenticado | CE | 403 |
| CP-CU13-24 | Token inexistente, expirado o cerrado | CE | 401 |
 
### Tabla 5 · Registrar por HTTP
 
| ID | Petición | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-25 | `REALIZADA` sobre cita-1 | CE | 201 JSON con citaId y tipo; cita `REALIZADA`; historial con 1 prueba; auditoría de éxito |
| CP-CU13-26 | `INCIDENCIA` con descripción | CE | 201 JSON con asunto fijo; 1 incidencia; historial vacío; auditoría de éxito |
| CP-CU13-27 | Cita de otro médico | CE/privacidad | 404; auditoría `NO_ENCONTRADA_O_NO_AUTORIZADA` |
| CP-CU13-28 | Cita inexistente | CE | 404 |
| CP-CU13-29 | Cuerpo `{` | CE-error | 400 |
| CP-CU13-30 | `resultado=OTRO` | CE | 400 |
| CP-CU13-31 | `INCIDENCIA` sin descripción | CE | 400 |
| CP-CU13-32 | Segunda `REALIZADA` sobre la misma cita | CE | 409 `ESTADO_INCOMPATIBLE`; sin datos de otros pacientes |
| CP-CU13-33 | GET a la ruta | CE | 405 |
| CP-CU13-34 | `REALIZADA` con descripción | CE-error | 400 |
| CP-CU13-35 | `INCIDENCIA` con descripción vacía o solo espacios | VL | 400 |
| CP-CU13-36 | Campo JSON extra | CE-error | 400 |
| CP-CU13-37 | Falta `citaId` | CE | 400 |
| CP-CU13-38 | `Content-Type: text/plain` | CE | 400 |
| CP-CU13-39 | Cuerpo de 16384 bytes válido | VL | Se procesa (201 o error de dominio, no 400 por tamaño) |
| CP-CU13-40 | Cuerpo de 16385 bytes | VL | 400 |
| CP-CU13-41 | Query presente | CE | 400 |
| CP-CU13-42 | Ruta `/api/realizaciones-prueba/x` | CE | 404 |
| CP-CU13-43 | Cita cancelada por HTTP | CE | 409; auditoría `ESTADO_INCOMPATIBLE` |
 
### Tabla 6 · Contrato del cliente
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-44 | `registrarRealizacion("cita-1")` | CE | POST a `/api/realizaciones-prueba`; Bearer; cuerpo exacto `{"citaId":"cita-1","resultado":"REALIZADA"}`; 201 y `esExito` |
| CP-CU13-45 | `registrarIncidenciaRealizacion` con comillas y salto de línea | CE-error | `resultado=INCIDENCIA`; descripción escapada |
| CP-CU13-46 | `citaId=" "`; descripción vacía | CE | IllegalArgumentException; no se envía petición |
 
### Tabla 7 · Integración real
 
| ID | Escenario | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU13-47 | `medico1` sobre cita ajena y sobre su cita | CE/privacidad | 404 en la ajena; 201 en la propia; 400 con datos inválidos |
| CP-CU13-48 | Tokens inexistente, expirado y cerrado | CE | 401 |
| CP-CU13-49 | Paciente intenta registrar | CE | 403 |
| CP-CU13-50 | E2E: CU13 → CU04 (historial) y CU13 → CU05 (incidencias) | CE | La prueba aparece en el historial y la incidencia en las del paciente |
 
## 5. Caja blanca
 
### 5.1. Decisiones concretas
 
| Método | Decisión | Casos verdadero | Casos falso |
| --- | --- | --- | --- |
| `validarIdentificador` | `valor == null \|\| valor.isBlank()` | CP-CU13-07 (A=true); CP-CU13-08, 09 (A=false, B=true) | CP-CU13-01 |
| `buscarCitaAsignada` | cita inexistente | CP-CU13-04 | CP-CU13-01 |
| `buscarCitaAsignada` | médico distinto | CP-CU13-03, 14 | CP-CU13-01 |
| `validarPendiente` | `estado == CANCELADA` | CP-CU13-05, 12 | CP-CU13-01 |
| `validarPendiente` | `estado == REALIZADA \|\| existe prueba para la cita` | CP-CU13-06, 13 (A=true); CP-CU13-10 (A=false, B=true) | CP-CU13-01, 11 |
| `RealizacionPruebasHttpHandler.procesar` | `switch(resultado)` | REALIZADA: CP-CU13-25; INCIDENCIA: 26 | default: CP-CU13-30 |
| `procesar` (REALIZADA) | `descripcion != null` | CP-CU13-34 | CP-CU13-25 |
| `procesar` (INCIDENCIA) | `descripcion == null \|\| descripcion.isBlank()` | CP-CU13-31 (A=true); 35 (A=false, B=true) | CP-CU13-26 |
| `procesar` | ruta distinta | CP-CU13-42 | CP-CU13-25 |
| `procesar` | método distinto de POST | CP-CU13-33 | CP-CU13-25 |
| `procesar` | query presente | CP-CU13-41 | CP-CU13-25 |
| `autenticarMedico` | cabecera ausente o inválida | CP-CU13-20, 24 | CP-CU13-25 |
| `autenticarMedico` | sin rol médico o sin `medicoId` | CP-CU13-21, 22, 23 | CP-CU13-25 |
| `leerCuerpo` | `Content-Type` no JSON | CP-CU13-38 | CP-CU13-25 |
| `leerCuerpo` | tamaño > 16384 | CP-CU13-40 | CP-CU13-39 |
| `JsonRealizacionPruebas.parsear` | claves no permitidas o faltantes | CP-CU13-36, 37 | CP-CU13-25, 26 |
 
### 5.2. Cortocircuito y MC/DC
 
`estado == REALIZADA || repositorioHistorial.buscarPorCitaId(id).isPresent()`:
 
- CP-CU13-06: A=true; la consulta al historial no se evalúa.
- CP-CU13-10: A=false, B=true (prueba previa sin cita marcada).
- CP-CU13-01: A=false, B=false.
 
`descripcion == null || descripcion.isBlank()` para `INCIDENCIA`:
 
- CP-CU13-31: A=true.
- CP-CU13-35: A=false, B=true.
- CP-CU13-26: A=false, B=false.
 
CP-CU13-10 queda cubierto por `CU13RealizacionPruebasParametrizadaTest.registrarRealizacion`, lo que demuestra la independencia de la segunda condición de `validarPendiente`. CP-CU13-35 sigue sin prueba automatizada (capa HTTP); sin él no se demuestra la independencia de la segunda condición del handler.
 
## 6. Trazabilidad JUnit
 
| Casos | Clase y método JUnit | Modalidad | Aserciones verificadas y alcance |
| --- | --- | --- | --- |
| CP-CU13-01 | `ServicioRealizacionPruebasTest.registraRealizacionActualizaLaCitaYElHistorial` | Individual | Datos de la prueba, estado de la cita, historial e incidencias vacías. |
| CP-CU13-03, CP-CU13-04, CP-CU13-05, CP-CU13-12 | `ServicioRealizacionPruebasTest.noPermiteRegistrarResultadosDeCitasAjenasInexistentesOCanceladas` | Agrupada | Excepciones esperadas. |
| CP-CU13-06 | `ServicioRealizacionPruebasTest.evitaRegistrarDosVecesLaRealizacionDeLaMismaCita` | Individual | Excepción y una sola prueba. |
| CP-CU13-11 | `ServicioRealizacionPruebasTest.registraIncidenciaAsociadaALaCitaSinDeclararlaRealizada` | Individual | Asunto, cita, paciente, estado `PROGRAMADA` e historial vacío. |
| CP-CU13-16 | `PruebaRealizadaTest.creaPruebaRealizadaConDatosBasicosYRelacionOpcional` | Individual | Todos los campos. |
| CP-CU13-17 | `PruebaRealizadaTest.admiteVinculoOpcionalConCita` | Individual | `citaId`. |
| CP-CU13-18 | `PruebaRealizadaTest.rechazaIdentificadorDeCitaVacio` | Individual | Excepción. |
| CP-CU13-19 | `PruebaRealizadaTest.rechazaIdentificadoresYCamposObligatoriosInvalidos` | Agrupada | Cinco excepciones. |
| CP-CU13-20, CP-CU13-21, CP-CU13-27, CP-CU13-28, CP-CU13-33 | `RealizacionPruebasHttpHandlerTest.exigeAutenticacionMedicaYAccesoSobreLaCitaAsignada` | Agrupada | 401, 403, 404, 405 y auditoría de rol y cita ajena. No comprueba códigos JSON. |
| CP-CU13-25 | `RealizacionPruebasHttpHandlerTest.registraPruebaRealizadaYActualizaSuCita` | Individual | 201, JSON, `Content-Type`, cita, historial y auditoría. |
| CP-CU13-26 | `RealizacionPruebasHttpHandlerTest.registraIncidenciaDeRealizacionEnElCualculoDeIncidenciasDelPaciente` | Individual | 201, asunto, incidencias, historial y auditoría. |
| CP-CU13-29, CP-CU13-30, CP-CU13-31, CP-CU13-32 | `RealizacionPruebasHttpHandlerTest.rechazaJsonInvalidosResultadosInvalidosYRealizacionesDuplicadas` | Agrupada | 400, 201, 409 y ausencia de datos ajenos. |
| CP-CU13-44 | `ClienteRealizacionPruebasHttpTest.registraRealizacionYEnviaSesionMedica` | Individual | Método, ruta, Bearer y cuerpo exacto. |
| CP-CU13-45 | `ClienteRealizacionPruebasHttpTest.registraIncidenciaYEscapaDescripcion` | Individual | Resultado y escape. |
| CP-CU13-46 | `ClienteRealizacionPruebasHttpTest.rechazaDatosInvalidosAntesDeEnviarLaPeticion` | Agrupada | Excepciones y ausencia de petición. |
| CP-CU13-47 | `AutenticacionInformesRealizacionIntegracionTest.medicoRealizaSoloLasCitasQueTieneAsignadas` | Integración | 404, 201 y 400. |
| CP-CU13-48 | `AutenticacionInformesRealizacionIntegracionTest.rechazaTokensInexistentesExpiradosYCerradosEnCu11YCu12` | Integración | 401 en POST de realización. El nombre conserva la numeración anterior a D-034. |
| CP-CU13-49 | `AutenticacionInformesRealizacionIntegracionTest.rechazaCon403OperacionesQueExigenRolMedico` | Integración | 403. |
| CP-CU13-50 | `AplicacionServidorE2EIntegracionTest.medicoCompletaCu08ACu12YLosRepositoriosCompartidosPropaganLosResultados` | Integración | Historial e incidencias del paciente; 403 para el paciente en CU13. |
| CP-CU13-01 a CP-CU13-10 | `CU13RealizacionPruebasParametrizadaTest.registrarRealizacion` | Parametrizada (`@CsvSource`) | Registro correcto sobre cita `PROGRAMADA` y `CONFIRMADA` (prueba con cita, paciente, tipo y fecha fija; cita `REALIZADA`; historial actualizado; sin incidencias) y, en cada caso inválido, la excepción esperada (`IllegalArgumentException`, `NoSuchElementException` o `IllegalStateException`) con historial y cita sin cambios. Incluye médico ajeno, cita inexistente, cancelada, segundo registro (una sola prueba) y cita con prueba previa en el historial. |
| CP-CU13-11 a CP-CU13-15 | `CU13RealizacionPruebasParametrizadaTest.registrarIncidencia` | Parametrizada (`@CsvSource`) | Incidencia con asunto fijo, cita y paciente; la cita sigue pendiente y el historial vacío; dos incidencias sobre la misma cita; excepciones para cita cancelada, ya realizada y médico ajeno, sin incidencias guardadas. |
| CP-CU13-16 a CP-CU13-19 | `CU13RealizacionPruebasParametrizadaTest.entidadPruebaRealizada` | Parametrizada (`@CsvSource`) | Campos asignados con y sin `citaId`; `IllegalArgumentException` con `citaId` en blanco, id, paciente o tipo vacíos, fecha nula y `solicitudId` en blanco. |
 
Los casos del servicio y de la entidad (tablas 1 a 3, CP-CU13-01 a 19) tienen ya evidencia parametrizada en `CU13RealizacionPruebasParametrizadaTest`.
 
**Casos sin evidencia automatizada (pendientes de implementar):** CP-CU13-22, 23 (en el handler aislado), 24 (en el handler aislado) y 34 a 43, todos de la capa HTTP. Se recomienda añadirlos en una clase parametrizada del handler (`RealizacionPruebasHttpHandler`) con servidor HTTP temporal, `@ParameterizedTest` y `@CsvSource`, como en `RealizacionPruebasHttpHandlerTest`.
 
## 7. Dependencias y posibles defectos
 
- **CU04:** la prueba registrada aparece en el historial del paciente.
- **CU05:** la incidencia aparece en las incidencias del paciente.
- **CU10:** la solicitud de prueba no pasa automáticamente a `REALIZADA` (D-034).
- **CU12:** usa el id de la prueba para crear el informe.
 
Posibles defectos separados:
 
1. No se valida que la fecha de la cita haya llegado antes de registrarla como realizada.
2. Se permiten incidencias ilimitadas sobre la misma cita.
3. `solicitudId` queda vacío, por lo que no hay trazabilidad directa con la prescripción de CU08.
4. El 409 usa el código `ESTADO_INCOMPATIBLE`, distinto del `CONFLICTO` de CU08 y CU12.
 
## 8. Ejecución
 
- Comando: `mvn -B -pl servidor test`.
- Fecha y entorno: 11/12/2026, en local, con Maven 3.9.9 y Java 21 (`release 21`).
- Resultado del servidor: `BUILD SUCCESS`. La clase nueva `CU13RealizacionPruebasParametrizadaTest` ejecuta 23 pruebas sin fallos.
- Cliente: **no ejecutado** en esta pasada. `mvn -B clean verify` se detuvo en local sin terminar en `CU08ClientePrescripcionesParametrizadaTest` (módulo cliente), que no pertenece a CU13, por lo que no hay cifras del cliente.
 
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
 
- `servidor/.../servicio/CU13RealizacionPruebasParametrizadaTest.java`
- `servidor/.../servicio/ServicioRealizacionPruebasTest.java`
- `servidor/.../dominio/PruebaRealizadaTest.java`
- `servidor/.../api/RealizacionPruebasHttpHandlerTest.java`
- `servidor/.../api/AutenticacionInformesRealizacionIntegracionTest.java`
- `cliente/.../cu13/ClienteRealizacionPruebasHttpTest.java`
- `cliente/.../AplicacionServidorE2EIntegracionTest.java`
 
