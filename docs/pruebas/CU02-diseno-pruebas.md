# Diseño formal de pruebas · CU02 Gestionar citas del paciente

Este documento aplica la estrategia de D-028 y toma como referencia los resultados reales de `ServicioCitas`, `Cu02HttpHandler`, `ClienteCitasHttp` y sus repositorios. Los resultados proceden de RF02/CU02 y del contrato implementado. Los conflictos con requisitos pendientes se marcan como aclaración.

## 1. Precondiciones y datos

- Paciente propietario `paciente-1` y paciente ajeno `paciente-2`.
- Sesiones sintéticas `Bearer test-paciente-1`, `Bearer test-paciente-2`, `Bearer test-otro-rol`.
- Cita base `cita-1` de `paciente-1`, fecha fija `2026-12-01T10:30`, tipo `radiografia`, estado inicial `PROGRAMADA`.
- Nueva fecha fija `2026-12-15T11:00`; no se usan fechas relativas.
- Repositorios de citas y solicitudes nuevos antes de cada prueba.
- Estados disponibles: `PROGRAMADA`, `CONFIRMADA`, `CANCELADA`, `REALIZADA`.
- Solicitudes válidas: cambio con nueva fecha no nula; cancelación con nueva fecha nula.

## 2. Tabla de valores

| Parámetro | Clase de equivalencia | Valores representativos | Técnica | Validez | Justificación |
|---|---|---|---|---|---|
| `pacienteId` | Texto no vacío | `paciente-1`, `paciente-2` | CE | Válida | Identifica propietario o ajeno |
| `pacienteId` | Nulo/vacío/blanco | `null`, `""`, `"   "` | CE/VL/CE-error | Inválida | Se rechaza con identificador inválido |
| `citaId` | Existente propio/ajeno/inexistente | `cita-1`, `cita-ajena`, `cita-no-existe` | CE | Mixta | Permite probar privacidad y 404 |
| `citaId` | Nulo/vacío/blanco | `null`, `""`, `"   "` | CE/VL/CE-error | Inválida | El servicio rechaza con IllegalArgumentException; el cliente lanza NPE solo ante null |
| `Cita.id`, `pacienteId`, `tipoPrueba`, `fechaHora` | Obligatorios | Texto no blanco y fecha no nula | CE | Válida | Reglas de constructor `Cita` |
| `Cita.medicoId` | Opcional o texto no blanco | `null`, `medico-1`, `""` | CE/CE-error | Mixta | El constructor admite nulo y rechaza blanco |
| Duración de cita | Desconocida o `[1,1440]` | Sin duración, 1, 1440, 0, 1441 | CE/VL | Mixta | Intervalo explícito del constructor |
| Estado de cita | Programada/confirmada/cancelada/realizada | Los cuatro estados | CE | Mixta | Determina confirmación y solicitud |
| Nueva fecha cambio | Fecha LocalDateTime válida/nula | `2026-12-15T11:00`, `null` | CE/VL | Mixta | Cambio exige fecha no nula |
| Nueva fecha cancelación | Debe ser nula | `null` | CE | Válida | Cancelación no contiene reprogramación |
| Tipo solicitud | Cambio/cancelación | `CAMBIO_FECHA`, `CANCELACION` | CE | Válida | Dos operaciones principales |
| Tipo y nueva fecha en `SolicitudCita` | CAMBIO_FECHA con fecha; CANCELACION sin fecha | Los pares válidos e inválidos | Todas las combinaciones | Mixta | Validación conjunta del constructor |
| Estado solicitud | Inicial | `PENDIENTE` | CE | Válida | Toda solicitud comienza pendiente |
| Identificador duplicado repositorio | Id ya existente | Guardar dos objetos con mismo id | CE-error | Reemplaza | El repositorio real usa un mapa y reemplaza por último valor |
| Cuerpo cambio | Objeto JSON válido/malformado | Campo único válido; `{`, valor número | CE-error | Mixta | Debe contener exactamente `nuevaFechaHora` como cadena |
| Fecha JSON | ISO-8601 LocalDateTime válida/inválida | `2026-12-15T11:00`, `no-es-una-fecha` | CE | Mixta | El parser usa `LocalDateTime.parse` |
| Sesión | Bearer válido/ausente/inválido/otro rol | Token propio, token inválido, sin cabecera | CE | Mixta | El handler responde 200/401/403 |
| Método/ruta | Permitidos/no permitidos | GET/POST documentados; rutas extra | CE | Mixta | `Allow` y 405/404 |
| Cuerpo HTTP | Tamaño máximo real | JSON válido de 16384 bytes; 16385 bytes | VL | Mixta | `MAX_CUERPO_BYTES = 16*1024` |
| Código respuesta cliente | Extremos válidos e inválidos | `100`, `599`, `99`, `600` | VL | Mixta | `ResultadoHttp` exige 100–599 |

No se añaden límites futuros ni longitud de texto para los que el código no los define.

## 3. Combinación

- **Each Use:** cada clase de paciente, cita, estado y tipo se combina por separado.
- **Un inválido por caso:** al probar una fecha o identificador nulo, los demás datos permanecen válidos.
- **Todas las combinaciones relevantes:** estado x operación para confirmación y solicitudes.
- **Cada uso HTTP:** autenticación, método, ruta y JSON se aislan.

## 4. Tabla de casos

Convención: `OK_*` éxito, `ERROR_ARGUMENTO` 400/IllegalArgumentException, `NO_ENCONTRADA` 404/NoSuchElementException, `ERROR_ESTADO` 409/IllegalStateException.

| ID | Operación/requisito | Precondiciones | Entradas | Resultado esperado | Técnica | Módulo/método |
|---|---|---|---|---|---|---|
| CP-CU02-01 | RF02 consulta | Dos citas propias y una ajena | `paciente-1` | Dos citas propias; ninguna ajena | CE | Servidor `CU02GestionCitasParametrizadaTest.comprobarOperacionPrincipal` |
| CP-CU02-02 | Consulta id vacío | Sin citas | `""` | IllegalArgumentException | VL | Servidor método parametrizado |
| CP-CU02-03 | Consulta id blanco | Sin citas | `"   "` | IllegalArgumentException | CE-error | Servidor método parametrizado |
| CP-CU02-04 | Consulta sin citas | Paciente sin citas | `paciente-sin-citas` | Lista vacía | CE | Servidor método parametrizado |
| CP-CU02-05 | Separación pacientes | Cita propia y ajena | `paciente-2` | Solo cita de paciente-2 | Privacidad/CE | Servidor método parametrizado |
| CP-CU02-06 | Confirmar | Cita PROGRAMADA | Propia | CONFIRMADA persistida | CE | Servidor método parametrizado |
| CP-CU02-07 | Confirmar | Cita CONFIRMADA | Propia | Permite confirmar; permanece CONFIRMADA | CE-error | Servidor método parametrizado |
| CP-CU02-08 | Confirmar | Cita CANCELADA | Propia | 409/IllegalStateException; sin cambios | CE | Servidor método parametrizado |
| CP-CU02-09 | Confirmar | Cita REALIZADA | Propia | 409/IllegalStateException; sin cambios | CE | Servidor método parametrizado |
| CP-CU02-10 | Cambio válido | Cita PROGRAMADA | Nueva fecha válida | Solicitud PENDIENTE; cita intacta | CE | Servidor método parametrizado |
| CP-CU02-11 | Cambio | Cita CANCELADA | Nueva fecha válida | 409; no guardar solicitud | CE | Servidor método parametrizado |
| CP-CU02-12 | Cambio ajeno | Cita paciente-2 | paciente-1 | 404; sin revelar ni guardar | CE/privacidad | Servidor método parametrizado |
| CP-CU02-13 | Cambio realizada | Cita REALIZADA | Nueva fecha válida | Implementación actual permite solicitud; pendiente aclarar si debe rechazarse | CE | Servidor método parametrizado |
| CP-CU02-14 | Cancelación válida | Cita propia PROGRAMADA | Sin nueva fecha | Solicitud PENDIENTE; cita sigue PROGRAMADA | CE | Servidor método parametrizado |
| CP-CU02-15 | Cancelación de cita cancelada | Cita propia CANCELADA | Cancelación | 409; no guardar | Estado/operación | Servidor `comprobarOperacionPrincipal` |
| CP-CU02-16 | Cancelación de cita ajena | Cita paciente-2 | paciente-1 | 404; sin guardar | CE/privacidad | Servidor `comprobarOperacionPrincipal` |
| CP-CU02-17 | Cancelación realizada | Cita REALIZADA | Sin nueva fecha | Implementación actual permite solicitud; pendiente aclarar | CE | Servidor método parametrizado |
| CP-CU02-18 | Consultar solicitudes | Repositorio vacío | paciente-1 | Lista vacía | CE | Servidor método parametrizado |
| CP-CU02-19 | Consultar solicitudes | Cambio/cancelación propia y ajena | paciente-1 | Solo propias; campos completos | Privacidad/CE | Servidor método parametrizado |
| CP-CU02-20 | Confirmar inexistente | Sin cita | `cita-no-existe` | 404; estado inexistente | CE | Servidor método parametrizado |
| CP-CU02-21 | Cambio inexistente | Sin cita | `cita-no-existe` | 404; sin solicitud | CE | Servidor método parametrizado |
| CP-CU02-22 | Cancelación inexistente | Sin cita | `cita-no-existe` | 404; sin solicitud | CE | Servidor método parametrizado |
| CP-CU02-23 | Dos solicitudes válidas | Cita propia PROGRAMADA | Cambio y cancelación | Dos PENDIENTES; cita/fecha intactas | Todas combinaciones válidas | Servidor método parametrizado |
| CP-CU02-24 | Cambio con fecha nula | Cita propia | `null` | 400/IllegalArgumentException; sin solicitud | CE | Servidor método parametrizado |
| CP-CU02-25 | Cancelación con id cita blanco | Cita propia PROGRAMADA | `citaId=" "` | IllegalArgumentException; sin solicitud | VL/CE-error | Servidor `comprobarCombinacionDeSolicitudes` |
| CP-CU02-26 | Cancelación con paciente nulo | Cita propia PROGRAMADA | `pacienteId=null` | IllegalArgumentException; sin solicitud | CE-error | Servidor `comprobarCombinacionDeSolicitudes` |
| CP-CU02-27 a 31 | Operaciones cliente | Servidor HTTP sintético | Cinco operaciones | Método, ruta, cabeceras, cuerpo/serialización y 200/201 correctos | CE | `CU02ClienteCitasParametrizadaTest.comprobarOperacionesYRespuestas`; también se verifica codificación de id con espacios/reservados en `ClienteCitasHttpTest.confirmaCitaPorPostYCodificaElIdentificador` |
| CP-CU02-32 a 38 | Respuestas cliente | Servidor devuelve 400/401/403/404/405/409/500 | Consulta | Código y cuerpo exactos conservados; éxito=false; sin token en cuerpo | CE | Método parametrizado cliente |
| CP-CU02-39 y 40 | Identificador cliente | Sin petición | Blanco/vacío | IllegalArgumentException; ninguna petición | CE/VL | Método parametrizado cliente |
| CP-CU02-41 | Identificador cliente | Sin petición | `null` | NullPointerException; ninguna petición | CE-error | Método parametrizado cliente |
| CP-CU02-42 y 43 | ResultadoHttp | Sin comunicación | 99/600 | IllegalArgumentException | VL | Método parametrizado cliente |
| CP-CU02-44 | Consulta HTTP | Repositorio vacío y propio/ajeno | GET `/api/citas` | 200, array JSON vacío o solo propio | CE | `Cu02HttpHandlerTest.devuelveArraysJsonVaciosCuandoNoHayCitasNiSolicitudes`, `consultaCitasPropiasYDevuelveJsonConCaracteresEscapados` |
| CP-CU02-45 | Sin token | Ninguna sesión | GET `/api/citas` | 401 `NO_AUTENTICADO` | CE | `Cu02HttpHandlerTest.rechazaPeticionesSinTokenCon401` |
| CP-CU02-46 | Token inválido | Sesión inexistente | Bearer inválido | 401 `NO_AUTENTICADO` | CE | `Cu02HttpHandlerTest.rechazaTokensInvalidosCon401` |
| CP-CU02-47 | Rol insuficiente | Usuario USR-003 | GET `/api/citas` | 403 `PROHIBIDO`; auditoría | CE | `Cu02HttpHandlerTest.rechazaUsuariosSinRolPacienteCon403` |
| CP-CU02-48 | Sin identidad asociada | Sesión válida de rol PACIENTE sin asociación clínica | POST confirmación de `cita-1` | 403; cita PROGRAMADA intacta; sin solicitudes; auditoría `ACCESO_NO_AUTORIZADO` | Integración/autorización | `AutenticacionCasosUsoIntegracionTest.pacienteSinIdentidadClinicaNoPuedeModificarCitasYSeAuditaElRechazo` |
| CP-CU02-49 | Cita ajena HTTP | Citas de ambos pacientes | Confirmar/cambio/cancelar ajena | 404; sin cambios ni solicitudes | Privacidad/CE | `Cu02HttpHandlerTest.impideConsultarYModificarCitasDeOtroPaciente` |
| CP-CU02-50 | Dominio `Cita` | Constructor | `id` nulo o vacío | IllegalArgumentException | CE/VL | `CitaTest.rechazaIdentificadorNuloOVacio` |
| CP-CU02-51 | Dominio `SolicitudCita` | Constructor | `citaId` nulo, vacío o blanco | IllegalArgumentException | CE/VL/CE-error | `SolicitudCitaTest.rechazaIdentificadorDeCitaNuloVacioOVacios` |
| CP-CU02-52 | JSON nulo/campo erróneo | Cita propia | `nuevaFechaHora:null`, número | 400 `SOLICITUD_INVALIDA` | CE-error | `Cu02HttpHandlerTest.rechazaFechasYJsonMalFormadosCon400` |
| CP-CU02-53 | Fecha inválida | Cita propia | Texto no ISO-8601 | 400 `SOLICITUD_INVALIDA` | CE | `Cu02HttpHandlerTest.rechazaFechasYJsonMalFormadosCon400` |
| CP-CU02-54 | Método no permitido | Ruta válida | POST `/api/citas`; GET confirmación | 405 + `Allow` | CE | `Cu02HttpHandlerTest.rechazaMetodosIncorrectosCon405` |
| CP-CU02-55 | Ruta inválida | Prefijo no exacto | `/api/citas-incorrecto` | 404 | CE-error | `Cu02HttpHandlerTest.rutasQueSoloCoincidenPorPrefijoDevuelven404` |
| CP-CU02-56 | Cuerpo límite válido | Cita propia | JSON válido de exactamente 16384 bytes | 201; solicitud PENDIENTE almacenada | VL | `Cu02HttpHandlerTest.aplicaElLimiteRealDeBytesDelCuerpo` |
| CP-CU02-57 | Cuerpo excesivo | Cita propia | 16385 bytes | 400 antes de parsear; sin solicitud | VL | `Cu02HttpHandlerTest.aplicaElLimiteRealDeBytesDelCuerpo` |
| CP-CU02-58 | Persistencia cita | Repositorio memoria | Guardar/recuperar | Misma instancia por id | CE | `RepositorioCitasMemoriaTest` |
| CP-CU02-59 | Id duplicado cita | Dos citas mismo id | Guardar reemplazo | Último objeto reemplaza al primero | CE-error | `RepositorioCitasMemoriaTest.reemplazaLaCitaConElMismoIdentificador` |
| CP-CU02-60 | Persistencia solicitud | Repositorio memoria | Guardar/recuperar | Misma instancia por id | CE | `RepositorioSolicitudesCitaMemoriaTest` |
| CP-CU02-61 y 62 | ResultadoHttp | Sin comunicación | 100/599 | Aceptados por constructor; no son códigos de éxito | VL | `CU02ClienteCitasParametrizadaTest.comprobarOperacionesYRespuestas` |
| CP-CU02-63 a 67 | Configuración cliente | URL/token | URL nula/vacía/no HTTP; token nulo/blanco | IllegalArgumentException al construir cliente | CE/VL/CE-error | `CU02ClienteCitasParametrizadaTest.rechazaConfiguracionLocalInvalida` |
| CP-CU02-68 a 73 | Estado x operación HTTP | Cita propia cancelada o realizada | Confirmar/cambio/cancelación | 409 y auditoría negativa en incompatibles; 201 para solicitudes a cita realizada actualmente | Todas combinaciones observadas | `Cu02HttpHandlerTest.reflejaElResultadoHttpDeOperacionesSegunElEstado` |
| CP-CU02-74 | Identificador solicitud duplicado | Solicitud guardada | Guardar segundo objeto con mismo id | El segundo reemplaza al primero | CE-error | `RepositorioSolicitudesCitaMemoriaTest.reemplazaLaSolicitudConElMismoIdentificador` |
| CP-CU02-75 | Duración de Cita | Constructor de dominio | 1, 1440, 0, 1441 | Límites aceptados; fuera de rango rechazada | VL | `CitaDuracionTest.aceptaLosLimitesDeDuracion`, `rechazaDuracionesFueraDeLosLimites` |
| CP-CU02-76 | Tipo/nueva fecha de solicitud | Constructor de dominio | Cambio sin fecha; cancelación con fecha | IllegalArgumentException | CE | `SolicitudCitaTest.rechazaCambioDeFechaSinNuevaFechaHora`, `rechazaCancelacionConNuevaFechaHora` |
| CP-CU02-77 | Cambio sobre cita confirmada | Cita propia CONFIRMADA | Nueva fecha válida | Solicitud PENDIENTE; cita sigue CONFIRMADA | Estado x operación | Servidor `comprobarOperacionPrincipal` |
| CP-CU02-78 | Cancelación sobre cita confirmada | Cita propia CONFIRMADA | Solicitar cancelación | Solicitud PENDIENTE; cita sigue CONFIRMADA | Estado x operación | Servidor `comprobarOperacionPrincipal` |
| CP-CU02-79 | Integración CU16→CU02 | Sesión ADMISION crea cita de paciente-1 | Crear mediante `ClienteGestionCitasHttp`; consultar mediante `ClienteCitasHttp` | 201 creación; 200 consulta de la misma cita por propietario | Integración E2E | `AplicacionServidorE2EIntegracionTest.citaCreadaMedianteCu16PuedeConsultarsePorSuPropietarioEnCu02` |
| CP-CU02-80 | Error de comunicación cliente | Servidor de prueba detenido | GET `/api/citas` | Se propaga `IOException`; el mensaje no incluye el token | Error de comunicación | `ClienteCitasHttpTest.comunicaErroresDeConexionSinIncluirElToken` |

Los casos CP-CU02-15 y 25, y CP-CU02-16 y 26, cubren entradas distintas: estado cancelado frente a id de cita blanco, y propiedad ajena frente a paciente nulo. CP-CU02-77/78 completan la combinación de estados para operaciones de cambio/cancelación. CP-CU02-68 a 73 verifican las respuestas HTTP/auditoría para los estados incompatibles y las solicitudes actualmente admitidas sobre citas realizadas, sin cambiar reglas de negocio.

## 5. Caja blanca

| Método/decisión | Verdadero | Falso | Casos asociados |
|---|---|---|---|
| `validarIdentificador`: `null \|\| isBlank()` | CP-02,03; pruebas convencionales de servicio para null | CP-01,04,05 | Servicio/cliente |
| `confirmar`: cita CANCELADA | CP-08,68 | CP-06,07 | Confirmación |
| `confirmar`: cita REALIZADA | CP-09,69 | CP-06,07 | Confirmación |
| `buscarCitaParaSolicitud`: propiedad distinta | CP-12,16,49 | CP-10,14 | Privacidad |
| `buscarCitaParaSolicitud`: estado CANCELADA | CP-11,15,70,71 | CP-10,13,14,17,72,73,77,78 | Solicitudes |
| Solicitud cambio: nueva fecha nula | CP-24,52 | CP-10,13 | Cambio |
| Solicitud cancelación: nueva fecha no nula | CP-76 | CP-14 | Dominio |
| Filtro defensivo `consultarSolicitudes`: paciente coincide | CP-19 con repositorio de prueba que devuelve lista mixta | CP-19 con solicitud ajena en esa misma lista | El test comprueba explícitamente el filtro defensivo; el repositorio en memoria también filtra su consulta |
| Autenticación: cabecera ausente/token inválido | CP-45,46 | CP-44,48 | HTTP; combinaciones observadas, no MC/DC completa |
| Autorización compuesta: rol PACIENTE e identidad clínica | CP-47 (rol incompatible), CP-48 (paciente sin identidad clínica) | CP-44 (paciente asociado) | Respuestas y auditoría verificadas; no se afirma cobertura MC/DC completa |
| `buscarRuta`: ruta exacta o patrón reconocido | CP-44,49,52–54 | CP-55 (`/api/citas-incorrecto`) | HTTP; CP-54 confirma que la ruta de confirmación se reconoce aunque el método incorrecto devuelva 405 |

Las condiciones compuestas de autenticación no se consideran demostración MC/DC: los casos cubren resultados representativos 401/403 y un paciente sin asociación, pero no aíslan de forma independiente todos los operandos en pares de pruebas. Tampoco se atribuye cobertura de ramas de autorización que no se haya ejercitado directamente.

## 6. Resultados y limitaciones

### 6.1. Validación final

- **Fecha:** 11/12/2026, 12:01:24.
- **Rama:** `test/CU02-gestion-citas`.
- **Commit base de develop:** `ffad8fb`.
- **Comando:** `mvn -B clean verify`.
- **Resultado:** BUILD SUCCESS.
- **Versiones:** servidor y cliente 1.4.0.
- **Tiempo de ejecución:** 21,848 segundos.

| Módulo | Pruebas | Fallos | Errores | Omitidas | Instrucciones | Ramas | Líneas |
|---|---:|---:|---:|---:|---:|---:|---:|
| Servidor | 699 | 0 | 0 | 0 | 83,78 % | 66,36 % | 84,54 % |
| Cliente | 147 | 0 | 0 | 0 | 79,46 % | 60,40 % | 80,29 % |
| Total | 846 | 0 | 0 | 0 | — | — | — |

Ambos módulos superan el umbral obligatorio del 75 % de cobertura de líneas establecido en RNF-CAL-03 y el control automático de JaCoCo.

El trabajo de CU02 incorpora 62 nuevas ejecuciones de prueba respecto a la base inicial. Las siete ejecuciones adicionales proceden de la integración de la PR #108 correspondiente a CU16.

### 6.2. Incidencia durante la integración

Tras sincronizar la rama con `develop` (`ffad8fb`), CP-CU02-79 devolvió HTTP 409 en lugar de HTTP 201 durante la creación de una cita mediante CU16.

La prueba se adaptó configurando previamente un horario operativo activo para el médico, conforme a las nuevas validaciones introducidas en la PR #108.

La ejecución posterior confirmó que la cita se crea correctamente mediante CU16 y puede consultarse mediante CU02 por su paciente propietario.

No fue necesario modificar código de producción, POM ni versiones.
