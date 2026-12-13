# Diseño de pruebas · CU06 Responder encuestas de satisfacción

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU06 · RF06 |
| Actor | Paciente |
| Iteración | IT8 |
| Responsable | Miguel Gómez-Carreño Rodríguez-Escalona |
| Issue servidor | #137 |
| Issue cliente | #138 |
| Implementación original | PR #15, 22/11/2026 |
| Versión original | 1.0.0-SNAPSHOT |
| Versión actual | cliente y servidor 1.7.0-SNAPSHOT |
| Diseño | 13/12/2026, retrospectivo |
| Pruebas servidor | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU06EncuestasSatisfaccionParametrizadaTest.java` |
| Pruebas cliente | `cliente/src/test/java/es/uclm/esi/iso2/B101/cliente/cu06/CU06ClienteEncuestasParametrizadaTest.java` |

Los resultados esperados se derivan de RF06, las reglas documentadas y el contrato HTTP, no de aceptar automáticamente el comportamiento actual del programa.

## 1. Precondiciones y datos iniciales

- Pruebas nuevas usan repositorios en memoria aislados por invocación.
- El repositorio de encuestas parte con `e1` disponible y `e2` no disponible.
- Pacientes de prueba: `p1`, `p2` y `p-race`.
- El reloj del servicio es fijo: `2026-11-22T09:15:00Z`.
- Las pruebas HTTP cliente usan servidor local temporal; no acceden a sistemas externos.
- El actor API requiere Bearer autenticado, rol `PACIENTE` e identidad clínica asociada.
- Las pruebas existentes de dominio, servicio, repositorio, handler, cliente e integración se conservan.

## 2. Técnicas de diseño

- **Clases de equivalencia:** identificadores obligatorios; roles y asociaciones; encuestas disponibles/no disponibles/inexistentes; puntuación en y fuera de rango.
- **Valores límite:** puntuaciones 0, 1, 5 y 6; comentarios 0, 1, 1999, 2000 y 2001 caracteres; cuerpo HTTP alrededor de 16 KiB.
- **Conjetura de errores:** valores nulos/blancos, JSON malformado, duplicados, identidad del paciente enviada por cliente, codificación URI y fallos de red.
- **Combinación:** Each Use, dado que las reglas se pueden aislar y no hay interacciones de requisitos que justifiquen Pairwise. La concurrencia se verifica en un escenario específico; el repositorio es el árbitro atómico.

## 3. Casos de prueba automatizados: servidor

Todos los siguientes casos se ejecutan en la nueva clase parametrizada salvo indicación distinta. Para cada rechazo se comprueba que no se incorpora una respuesta, cuando corresponde.

| ID | Precondiciones | Entradas | Resultado esperado | Efecto de estado | Automatización |
| --- | --- | --- | --- | --- | --- |
| CP-CU06-01 | Dominio aislado | Puntuación 0 | `IllegalArgumentException` | Sin respuesta | Parametrizada `puntuaciones` |
| CP-CU06-02 | Encuesta `e1`, paciente `p1` | Puntuación 1 | Respuesta válida almacenada | Una respuesta | Parametrizada `puntuaciones` |
| CP-CU06-03 | Igual | Puntuación 2 | Respuesta válida almacenada | Una respuesta | Parametrizada `puntuaciones` |
| CP-CU06-04 | Igual | Puntuación 3 | Respuesta válida almacenada | Una respuesta | Parametrizada `puntuaciones` |
| CP-CU06-05 | Igual | Puntuación 4 | Respuesta válida almacenada | Una respuesta | Parametrizada `puntuaciones` |
| CP-CU06-06 | Igual | Puntuación 5 | Respuesta válida almacenada | Una respuesta | Parametrizada `puntuaciones` |
| CP-CU06-07 | Dominio aislado | Puntuación 6 | `IllegalArgumentException` | Sin respuesta | Parametrizada `puntuaciones` |
| CP-CU06-08 | Dominio aislado | Puntuación -1 | `IllegalArgumentException` | Sin respuesta | Parametrizada `puntuaciones` |
| CP-CU06-09 | Dominio aislado | Comentario `null` | Aceptado | Valor nulo conservado | Parametrizada `limitesComentario` |
| CP-CU06-10 | Dominio aislado | Comentario vacío (0) | Aceptado | Cadena vacía conservada | Parametrizada `limitesComentario` |
| CP-CU06-11 | Dominio aislado | Comentario de 1 carácter | Aceptado | Comentario conservado | Parametrizada `limitesComentario` |
| CP-CU06-12 | Dominio aislado | Comentario de 1999 caracteres | Aceptado | Comentario conservado | Parametrizada `limitesComentario` |
| CP-CU06-13 | Dominio aislado | Comentario de 2000 caracteres | Aceptado | Comentario conservado | Parametrizada `limitesComentario` |
| CP-CU06-14 | Dominio aislado | Comentario de 2001 caracteres | `IllegalArgumentException` | Sin respuesta | Parametrizada `limitesComentario` |
| CP-CU06-15 | Entidad de respuesta | `id=null` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-16 | Entidad de respuesta | `id=""` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-17 | Entidad de respuesta | `id` en blanco | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-18 | Entidad de respuesta | `encuestaId=null` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-19 | Entidad de respuesta | `encuestaId=""` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-20 | Entidad de respuesta | `encuestaId` en blanco | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-21 | Entidad de respuesta | `pacienteId=null` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-22 | Entidad de respuesta | `pacienteId=""` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-23 | Entidad de respuesta | `pacienteId` en blanco | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosRespuesta` |
| CP-CU06-24 | Entidad de encuesta | `id=null` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-25 | Entidad de encuesta | `id=""` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-26 | Entidad de encuesta | `id` en blanco | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-27 | Entidad de encuesta | `titulo=null` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-28 | Entidad de encuesta | `titulo=""` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-29 | Entidad de encuesta | `titulo` en blanco | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-30 | Entidad de encuesta | `descripcion=null` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-31 | Entidad de encuesta | `descripcion=""` | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-32 | Entidad de encuesta | `descripcion` en blanco | `IllegalArgumentException` | No aplica | Parametrizada `identificadoresObligatoriosEncuesta` |
| CP-CU06-33 | Encuesta `e1` disponible | `p1`, `e1`, puntuación 3, comentario `ok` | Respuesta válida con fecha del Clock | Debe hallarse en repositorio por encuesta/paciente y en consulta de `p1` | Parametrizada `respuestaDeServicio` |
| CP-CU06-34 | Solo `e1` y `e2` precargadas | `p1`, encuesta inexistente | `NoSuchElementException` | Sin respuesta | Parametrizada `respuestaDeServicio` |
| CP-CU06-35 | Encuesta `e2` no disponible | `p1`, `e2` | `IllegalStateException` | Sin respuesta | Parametrizada `respuestaDeServicio` |
| CP-CU06-36 | Encuesta `e1` disponible | Paciente nulo | `IllegalArgumentException` | Sin respuesta | Parametrizada `respuestaDeServicio` |
| CP-CU06-37 | Encuesta `e1` disponible | Encuesta ID vacío | `IllegalArgumentException` | Sin respuesta | Parametrizada `respuestaDeServicio` |
| CP-CU06-38 | Encuesta `e1` disponible | Paciente en blanco | `IllegalArgumentException` | Sin respuesta | Parametrizada `respuestaDeServicio` |
| CP-CU06-39 | `e1` disponible, `e2` no disponible | Consulta disponibles y repositorio vacío | Devuelve solo `e1`; vacío cuando no hay encuestas | Sin cambios | `cpCu06_37EncuestasDisponiblesExcluyeNoDisponiblesYVacia` |
| CP-CU06-40 | Entidades válidas | Crear encuesta no disponible y respuesta con todos los atributos; fecha nula | Atributos conservados; fecha nula rechazada | No aplica | `cpCu06_38ConservaAtributosYRechazaFechaNula` |
| CP-CU06-41 | `p1` ya respondió `e1` | Otra respuesta `p1/e1`; también insertar duplicado directamente | Servicio rechaza; repositorio devuelve `false` | Conserva solo la primera respuesta | `cpCu06_39NoSobrescribeDuplicadoEnServicioYPersistencia` |
| CP-CU06-42 | `e1` disponible | `p1/e1`, `p2/e1`, `p1/e3` | Acepta las tres y cada consulta devuelve solo las propias | Tres respuestas, aislamiento por paciente | `cpCu06_40AislaPacientesYPermiteEncuestasDistintas` |
| CP-CU06-43 | Repositorio con dos fechas distintas para `p1` | Fecha anterior y posterior | Orden cronológico ascendente | Sin cambio | `cpCu06_41OrdenaPorFechaAscendente` |
| CP-CU06-44 | Dos respuestas `p1` con idéntica fecha | IDs `z` y `aa` | Orden `aa`, `z` | Sin cambio | `cpCu06_42DesempataPorIdentificadorEnFechaIgual` |
| CP-CU06-45 | `p1` sin respuestas | Consulta vacía; luego respuesta con puntuación 0 | Lista vacía; rechazo | Rechazo no almacena respuesta | `cpCu06_43ConsultaVaciaYRechazoNoModificaEstado` |
| CP-CU06-46 | Servicio y repositorio aislados; `e1` disponible | 32 peticiones concurrentes `p-race/e1` | Una guardada y 31 rechazos por duplicado; excepciones inesperadas fallan el test | Una respuesta | `cpCu06_44UnaPeticionConcurrenteTieneExitoYElRestoEsDuplicado` |

## 4. Casos de prueba automatizados: cliente HTTP

| ID | Precondiciones | Entradas | Resultado esperado | Efecto de estado | Automatización |
| --- | --- | --- | --- | --- | --- |
| CP-CU06-47 | Servidor local iniciado | URL HTTP válida y token no vacío | Construcción correcta | Sin solicitud hasta invocar operación | Parametrizada cliente `validaUrlBaseYToken` |
| CP-CU06-48 | Igual | URL HTTPS válida y token válido | Construcción correcta | Sin solicitud | Mismo test |
| CP-CU06-49 | Igual | URL base nula | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-50 | Igual | URL base vacía | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-51 | Igual | URL FTP | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-52 | Igual | URL malformada `http://[` | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-53 | URL válida | Token nulo | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-54 | URL válida | Token vacío | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-55 | URL válida | Token solo espacios | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-56 | URL válida | Token con espacios internos | `IllegalArgumentException` | Sin solicitud | Mismo test |
| CP-CU06-57 | Servidor espía | Consultar disponibles | GET `/api/encuestas`, Bearer correcto | Solo lectura | Parametrizada cliente `metodosRutasYBearer` |
| CP-CU06-58 | Servidor espía | Consultar propias | GET `/api/encuestas/mis-respuestas`, Bearer correcto | Solo lectura | Mismo test |
| CP-CU06-59 | Servidor espía | Responder ID `encuesta /#ñ` | POST con segmento UTF-8 percent-encoded y Bearer | Petición recibida | Mismo test |
| CP-CU06-60 | Servidor espía | Comentario nulo | JSON `comentario:null` | Petición recibida | Parametrizada cliente `serializaComentarios` |
| CP-CU06-61 | Servidor espía | Comentario vacío | JSON con cadena vacía | Petición recibida | Mismo test |
| CP-CU06-62 | Servidor espía | Comillas, barra inversa y nueva línea | JSON escapado correctamente | Petición recibida | Mismo test |
| CP-CU06-63 | Servidor responde | HTTP 200 | Conserva código/cuerpo; `esExito=true` | Sin efecto cliente | Parametrizada cliente `conservaCodigoHttp` |
| CP-CU06-64 | Servidor responde | HTTP 201 | Conserva código/cuerpo; `esExito=true` | Sin efecto cliente | Mismo test |
| CP-CU06-65 | Servidor responde | HTTP 400 | Conserva código/cuerpo; no éxito | Sin efecto cliente | Mismo test |
| CP-CU06-66 | Servidor responde | HTTP 401 | Conserva código/cuerpo; no éxito | Sin efecto cliente | Mismo test |
| CP-CU06-67 | Servidor responde | HTTP 403 | Conserva código/cuerpo; no éxito | Sin efecto cliente | Mismo test |
| CP-CU06-68 | Servidor responde | HTTP 404 | Conserva código/cuerpo; no éxito | Sin efecto cliente | Mismo test |
| CP-CU06-69 | Servidor responde | HTTP 405 | Conserva código/cuerpo; no éxito | Sin efecto cliente | Mismo test |
| CP-CU06-70 | Servidor responde | HTTP 409 | Conserva código/cuerpo; no éxito | Sin efecto cliente | Mismo test |
| CP-CU06-71 | Cliente creado; servidor detenido | Consultar encuestas | `IOException` con mensaje genérico, sin token | No modifica estado remoto | Parametrizada cliente `informaErrorDeComunicacionSinExponerToken` |
| CP-CU06-72 | Cliente creado | ID de encuesta nulo | `NullPointerException` de `Objects.requireNonNull` | No se envía solicitud | Parametrizada cliente `rechazaIdentificadoresDeEncuestaNulosOVacios` |
| CP-CU06-73 | Cliente creado | ID vacío | `IllegalArgumentException` | No se envía solicitud | Mismo test |
| CP-CU06-74 | Cliente creado | ID en blanco | `IllegalArgumentException` | No se envía solicitud | Mismo test |

## 5. Contrato API: cobertura heredada y pendientes

Estos casos no se suman a las 74 ejecuciones nuevas; describen el alcance de las pruebas preexistentes y lo que no se considera automatizado. Los resultados esperados se basan en el contrato de CU06.

| ID | Precondiciones | Entrada | Resultado esperado | Estado/prueba |
| --- | --- | --- | --- | --- |
| CP-CU06-75 | Handler con paciente válido y encuesta activa | GET `/api/encuestas` | 200, solo disponibles; auditoría de éxito | Cubierto por `EncuestasSatisfaccionHttpHandlerTest.consultaDisponiblesYGeneraJsonEscapadoValido` |
| CP-CU06-76 | Paciente autenticado | POST respuesta válida | 201, fecha controlada y sin `pacienteId` en JSON | Cubierto por `respondeUnaVezYDevuelveLaRespuestaSinIdentidadDelPaciente` |
| CP-CU06-77 | Ya existe respuesta del mismo paciente | Repetir POST | 409; audita rechazo; primera respuesta permanece | Cubierto por mismo test |
| CP-CU06-78 | Dos pacientes con respuestas | GET mis-respuestas con cada identidad | 200, aislamiento | Cubierto por `misRespuestasSeObtienenDeLaIdentidadAutenticada` |
| CP-CU06-79 | Sin cabecera / token inválido / rol inválido | GET collection | 401 / 401 / 403; rechazos de autenticación/rol auditados | Cubierto por `devuelve401SinAutenticacionOVectorDeTokenInvalidoY403PorRol` |
| CP-CU06-80 | Paciente autenticado | Puntuación 0, comentario 2001, campo `pacienteId`, JSON incompleto | 400; sin guardar respuesta | Cubierto por `rechazaPuntuacionComentarioNoValidoCamposDeIdentidadYCuerpoMalformado` |
| CP-CU06-81 | Paciente autenticado | Responder `e2` y encuesta inexistente | 409 y 404; rechazos auditados | Cubierto por `rechazaEncuestaNoDisponibleEInexistente` |
| CP-CU06-82 | Sesión válida | Método incorrecto, ruta inexistente, query | 405, 404, 400; estos rechazos ocurren antes de autenticación y no se auditan en el handler | Cubierto por `devuelve405404Y400ParaMetodoRutaYConsultaNoAdmitidos` |
| CP-CU06-83 | Handler activo | JSON duplicado o con campo desconocido | 400 `SOLICITUD_INVALIDA` | Pendiente de caso explícito |
| CP-CU06-84 | Handler activo | Content-Type ausente o distinto de application/json | 400 `SOLICITUD_INVALIDA` | Pendiente de caso explícito |
| CP-CU06-85 | Handler activo | Cuerpo UTF-8 malformado | 400 `SOLICITUD_INVALIDA` | Pendiente de caso explícito |
| CP-CU06-86 | Handler activo | Cuerpo de 16383 y 16384 bytes válido | Procesamiento; límite máximo inclusivo | Pendiente de caso explícito |
| CP-CU06-87 | Handler activo | Cuerpo de 16385 bytes | 400 `SOLICITUD_INVALIDA` | Pendiente de caso explícito |
| CP-CU06-88 | Handler activo | Varias cabeceras Authorization o Bearer con espacios | 401 y auditoría `NO_AUTENTICADO` | Pendiente de caso explícito |
| CP-CU06-89 | Sesión de paciente sin asociación clínica | Cualquier ruta válida | 403 `PROHIBIDO`; auditoría `PROHIBIDO` | Pendiente de caso explícito en handler |
| CP-CU06-90 | Handler activo | POST con JSON bien formado pero puntuación/comentario inválidos | 400; auditoría `SOLICITUD_INVALIDA`; sin persistencia | Parcialmente cubierto por CP-CU06-80; casos límite completos pendientes |

## 6. Caja blanca y resultados de decisión

| Capa | Decisión | Resultado verdadero | Resultado falso | Casos que realmente lo verifican |
| --- | --- | --- | --- | --- |
| Dominio | `puntuacion < 1 || puntuacion > 5` | CP-CU06-01, 07, 08 | CP-CU06-02 a 06 | Test parametrizado de puntuaciones |
| Dominio | comentario no nulo y longitud > 2000 | CP-CU06-14 | CP-CU06-09 a 13 | Test parametrizado de comentarios |
| Dominio respuesta | identificador obligatorio nulo/en blanco | CP-CU06-15 a 23 | Casos de servicio correctos CP-CU06-33 | Test parametrizado de identificadores |
| Dominio encuesta | `id/titulo/descripcion` nulo o en blanco | CP-CU06-24 a 32 | CP-CU06-40 crea atributos válidos | Test parametrizado y caso de atributos |
| Servicio | encuesta inexistente | CP-CU06-34 | CP-CU06-33 | `respuestaDeServicio` |
| Servicio | encuesta no disponible | CP-CU06-35 | CP-CU06-33 | `respuestaDeServicio` |
| Servicio/repositorio | respuesta previa existe | CP-CU06-41 | CP-CU06-33 | duplicados y almacenamiento |
| Repositorio | guarda respuesta sin conflicto | CP-CU06-33, 42 | CP-CU06-41 | persistencia/aislamiento |
| Repositorio | paciente coincide en filtro | CP-CU06-42 (p1 y p2) | CP-CU06-42 (respuestas del otro paciente excluidas) | consulta aislada |
| Repositorio | claves de orden fecha igual / desigual | CP-CU06-43 y 44 | CP-CU06-43 y 44 | orden fechas y desempate, separados |
| Handler | cabecera/identidad/rol autorizados | CP-CU06-75 a 82, éxito | CP-CU06-79 | pruebas handler existentes |
| Handler | errores dentro de responder auditados | CP-CU06-76 éxito | CP-CU06-77, 80, 81 | auditoría en test handler |
| Cliente | URL HTTP/HTTPS valida | CP-CU06-47, 48 | CP-CU06-49 a 52 | test parametrizado cliente |
| Cliente | token no nulo, no vacío y sin whitespace | CP-CU06-47,48 | CP-CU06-53 a 56 | test parametrizado cliente |
| Cliente | identificador de encuesta aceptable | CP-CU06-59 | CP-CU06-72 a 74 | URI encoded y excepciones |
| Cliente | estado HTTP es éxito cuando 200<=código<300 | CP-CU06-63,64 | CP-CU06-65 a 70 | códigos y resultado |

## 7. Mutaciones ejecutadas

Se cambió una condición cada vez, se ejecutó el test indicado y se restauró el código de producción inmediatamente después. «Detectada» significa que la ejecución falló por el caso indicado.

| Mutación temporal | Test ejecutado y resultado observado | Conclusión |
| --- | --- | --- |
| Permitir puntuación 0 (`< 1` a `< 0`) | Clase parametrizada; CP-CU06-01 falla al aceptar valor inválido | Detectada |
| Permitir puntuación 6 (`> 5` a `> 6`) | Clase parametrizada; CP-CU06-07 falla al aceptar valor inválido | Detectada |
| Rechazar puntuación válida 1 (`< 1` a `<= 1`) | 46 invocaciones; error únicamente en CP-CU06-02 | Detectada |
| Rechazar puntuación válida 5 (`> 5` a `>= 5`) | 46 invocaciones; error únicamente en CP-CU06-06 | Detectada |
| Permitir comentario 2001 (`> 2000` a `> 2001`) | Clase parametrizada; CP-CU06-14 falla al aceptar valor inválido | Detectada |
| Rechazar comentario nulo | La clase parametrizada falla en CP-CU06-09 | Detectada |
| Quitar la comprobación previa del duplicado del servicio y conservar `guardarSiNoExiste` | 46 invocaciones pasan; el servicio sigue usando la protección atómica del repositorio | Redundante respecto al resultado y estado bajo el contrato del repositorio; no es la mutación de eliminar protección |
| Quitar la protección por `(encuestaId,pacienteId)` del repositorio | Clase parametrizada detecta el duplicado secuencial en CP-CU06-41 y múltiples éxitos en CP-CU06-46 | Detectada |
| Eliminar filtrado de respuestas por paciente | CP-CU06-42 devuelve respuestas del otro paciente | Detectada |
| Eliminar comparación secundaria por ID | CP-CU06-44 no conserva el orden esperado `aa`, `z` con fecha idéntica | Detectada |
| Permitir encuesta no disponible | Clase parametrizada; CP-CU06-35 falla | Detectada |
| Quitar autorización del handler | La prueba de handler esperaba 403 y recibió 200 tras retirar la comprobación del rol | Detectada |
| Quitar restricción de esquema HTTP/HTTPS | CP-CU06-51 acepta URL `ftp://` | Detectada |
| Quitar validación del token | CP-CU06-55 acepta token solo con espacios | Detectada |
| Quitar validación de ID no vacío del cliente | CP-CU06-73/74 dejan de lanzar `IllegalArgumentException` | Detectada |

Cada mutación se ejecutó por separado y el cambio temporal se restauró antes de continuar. La variante de servicio solo retiró la consulta previa `buscarPorEncuestaYPaciente(...).isPresent()`; no retiró la protección atómica `guardarSiNoExiste` del repositorio. La suite confirmó que esa protección conserva la respuesta y el estado esperados en el escenario probado. La mutación de repositorio, distinta, eliminó el bloqueo por clave paciente/encuesta y sí fue detectada por la prueba secuencial y la concurrente.

## 8. Ejecución y limitaciones

### Verificación definitiva

- Comando desde la raíz: `mvn -B clean verify` — `BUILD SUCCESS`.
- Servidor: 1194 ejecuciones; 0 fallos, 0 errores, 0 omitidas.
- Cliente: 191 ejecuciones; 0 fallos, 0 errores, 0 omitidas.
- Casos nuevos CU06: 46 ejecuciones de servidor y 28 de cliente; 74 casos automatizados nuevos.
- JaCoCo servidor: 7624/8933 líneas cubiertas, **85,35 %**.
- JaCoCo cliente: 1974/2416 líneas cubiertas, **81,71 %**.
- Los dos módulos superan el umbral del 75 %. No se modificó ningún `pom.xml`.

El diseño contiene 90 casos consecutivos: 74 automatizados nuevos, 8 cubiertos por pruebas previas y 8 pendientes explícitos. Las pruebas HTTP de límite exacto del cuerpo, UTF-8 inválido, Content-Type y campos JSON duplicados permanecen pendientes; no se contabilizan como automatizadas.
