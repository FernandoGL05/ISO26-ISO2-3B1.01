# Diseño de pruebas · CU08 Prescribir pruebas médicas

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU08 · RF08 (prescribir pruebas médicas) |
| Actor | Médico |
| Responsable | Miguel Gómez-Carreño Rodríguez-Escalona |
| Issues | #100 (servidor), #101 (cliente) |
| Iteración | IT4 — Elaboración |
| Fecha de diseño | 09/12/2026, retrospectivo |
| Integración original | PR #17, 22/11/2026, versión 1.0.0-SNAPSHOT |
| Versión actual | cliente y servidor 1.4.0 |
| Rama diseñada | `test/CU08-prescripciones-diagnosticas` |
| Base original | commit `6590aac` |

Los resultados esperados proceden de RF08, la Wiki, las decisiones D-003, D-007, D-027, D-028 y D-030 y los contratos HTTP documentados. No se considera correcto un resultado porque el código actual lo admita.

CU08 crea y consulta prescripciones diagnósticas. CU09 gestiona el seguimiento periódico. No se diseñarán casos que hagan que CU08 cree citas o necesidades de seguimiento, conforme a D-003 y D-007.

## 1. Precondiciones y datos iniciales

- Reloj fijo en las pruebas unitarias principales y del handler: 22/11/2026 10:00 UTC. Las pruebas de integración usan su propia configuración de reloj; en el servidor real de cliente la primera revisión de CU09 se calcula como fecha local actual + 7 días.
- Repositorios nuevos por prueba, con datos previos cuando el escenario lo requiere.
- `medico-1` vinculado a `paciente-1`; `medico-2` vinculado a `paciente-2`.
- Usuario `USR-002` asociado a `medico-1`; `USR-006` asociado a `medico-2`; `USR-003` sin rol médico.
- Toda solicitud creada empieza en `PENDIENTE`.
- Las consultas propias se ordenan por fecha descendente y, si las fechas coinciden, por `id` ascendente.
- Las referencias `TAC` y `RM` son datos válidos de ejemplo. Su registro en CU20 no se considera probado por estas tablas.
- Auditoría y repositorios son en memoria y se pierden al reiniciar.

CE significa clase de equivalencia, VL valor límite y CE-error conjetura de errores.

## 2. Valores de prueba

| Entrada o condición | Clase | Validez | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Texto válido | Válida | `medico-1`, `medico-2` | CE |
| | Nulo/vacío/espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `pacienteId` | Vinculado al médico | Válida | `paciente-1` con `medico-1` | CE |
| | Sin vínculo | Inválida para esa operación | `paciente-2` con `medico-1` | CE |
| | Nulo/vacío/espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `tipoPrueba` | Texto válido | Válida | `TAC`, `RM` | CE |
| | Nulo/vacío/espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `indicacionClinica` | Texto válido | Válida | `Dolor persistente`, texto escapado | CE / CE-error |
| | Nula/vacía/espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `justificacion` | Texto válido | Válida | `Descartar lesión`, texto escapado | CE / CE-error |
| | Nula/vacía/espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| `PrioridadPrueba` | Enumerado | Válida | `URGENTE`, `PREFERENTE`, `ORDINARIA` | CE |
| | Nula | Inválida | `null` | CE |
| Campo HTTP `prioridad` | Enumerado conocido | Válida | las tres cadenas anteriores | CE |
| | Vacía/desconocida | Inválida | `""`, `"URGENTÍSIMO"` | VL / CE |
| `fecha` | Fecha válida | Válida | 22/11/2026 10:00 UTC | CE |
| | Nula | Inválida | `null` | CE |
| `id` | Con contenido/existente/ajeno | CE | `solicitud-1`, solicitud ajena, inexistente | CE |
| | Nulo/vacío/espacios | Inválido | `null`, `""`, `"   "` | CE / VL |
| Sesión | Bearer válido de médico | Válida | `Bearer medico-1`, `Bearer medico-2` | CE |
| | Ausente/inválida | Inválida | sin cabecera, `Bearer token-invalido` | CE |
| Rol | Médico válido | Válida | usuario con `Rol.MEDICO` y asociación | CE |
| | Sin rol médico | Inválida | usuario sin rol médico | CE |
| Asociación clínica | Existe | Válida | `USR-002 -> medico-1` | CE |
| | No existe | Inválida | médico autenticado sin `medicoId` | CE |
| Ruta HTTP | Colección/detalle/válida | Válidas | las rutas documentadas | CE |
| | Ruta desconocida | Inválida | `/api/prescripciones-pruebas-extra` | CE |
| Método HTTP | Permitido | Válido | GET colección, POST colección, GET detalle | CE |
| | No permitido | Inválido | PUT colección, POST detalle | CE |
| Query HTTP | Ausente | Válida | sin query | CE |
| | Presente | Inválida | `?medicoId=otro` | CE |
| Cuerpo JSON | Objeto con los cinco campos exactos | Válido | creación completa | CE |
| | Malformado/incompleto/extra/duplicado | Inválido | casos HTTP separados | CE / CE-error |
| Tamaño JSON válido | 16383, 16384 bytes | Válidos si parsean como objeto válido | JSON UTF-8 exacto | VL |
| Tamaño JSON válido | 16385 bytes | Inválido por el límite de 16384 bytes | JSON UTF-8 exacto | VL |
| URL base cliente | HTTP/HTTPS válida | Válida | `http://127.0.0.1:puerto` | CE |
| URL base cliente | Nula/vacía/FTP/no HTTP/authority inválida | Inválida | cada caso separado | CE |
| Token cliente | Con contenido sin espacios | Válido | `token-medico-de-prueba` | CE |
| | Nulo/vacío/con espacios | Inválido | `null`, `" "`, `"token con espacios"` | CE / CE-error |
| Código HTTP cliente | Fuera de rango | Inválido | 99, 600 | VL |
| Código HTTP cliente | Extremos válidos | Válido | 100, 599 | VL |
| Código HTTP cliente | Extremos de éxito | Válido/no válido | 199, 200, 299, 300 | VL |

Las peticiones de tamaño exacto se construirán como JSON UTF-8 válido, con los cinco campos de creación y relleno únicamente en `indicacionClinica`. Su longitud se comprobará antes de enviarlas. A 16383 y 16384 bytes debe intentarse el parsing; a 16385 bytes el handler debe rechazarlo antes del parsing por tamaño.

Las prioridades vacías o desconocidas no se pasan al servicio como `PrioridadPrueba`; se prueban mediante JSON HTTP y `DatosPrescripcion.prioridad()` del cliente.

## 3. Estrategia de combinación

- **Servicio y dominio:** each use. Los parámetros se varían individualmente y cada inválido conserva válidos los demás.
- **Vínculo médico-paciente:** todas las combinaciones relevantes con vínculo presente/ausente y médico propietario/ajeno. Son pocas y son una decisión crítica.
- **Consulta:** each use para propia, ajena e inexistente. Se separa también el orden cronológico del empate por identificador.
- **HTTP:** each use para autenticación, rol, asociación, ruta, método, query y JSON. Las tablas incluyen el cortocircuito de Java.
- **Cliente:** each use para URL, token, datos, id, códigos HTTP, comunicación y `ResultadoHttp`.
- **Integración:** casos separados para CU01 y CU25. CU15 y CU20 aparecen solamente como pendientes hasta que exista una decisión humana.
- No se usa pairwise porque RF08 no define una interacción entre todas las entradas de creación. Cada parámetro tiene una regla independiente y los inválidos se aislan.

## 4. Tabla de casos de prueba

Convención:

- Excepción Java: `IllegalArgumentException`, `PrescripcionNoPermitidaException`, `NoSuchElementException`, `IllegalStateException`, `NullPointerException`, `IOException`.
- Código HTTP: 400, 401, 403, 404, 405, 409, 500.
- Código de error JSON: `SOLICITUD_INVALIDA`, `NO_AUTENTICADO`, `PROHIBIDO`, `NO_ENCONTRADO`, `METODO_NO_PERMITIDO`, `CONFLICTO`, `ERROR_INTERNO`.
- Motivo de auditoría: `PACIENTE_NO_AUTORIZADO`, `ROL_MEDICO_REQUERIDO`, `MEDICO_NO_ASOCIADO`, `NO_ENCONTRADO_O_NO_AUTORIZADO`, u otro motivo definido por el contrato.

### Tabla 1 · Crear en el servicio

| ID | Entradas válidas/inválidas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU08-01 | medico-1, paciente-1, TAC, Dolor, Descartar lesión, URGENTE | CE | OK; PENDIENTE; fecha fija; propietario medico-1 |
| CP-CU08-02 | medico-1, paciente-1, RM, Indicación, Justificación, PREFERENTE | CE | OK; PENDIENTE |
| CP-CU08-03 | medico-1, paciente-1, TAC, Indicación, Justificación, ORDINARIA | CE | OK; PENDIENTE |
| CP-CU08-04 | medicoId=null; paciente-1, TAC, Dolor persistente, Descartar lesión, URGENTE | CE | IllegalArgumentException |
| CP-CU08-05 | medicoId=""; paciente-1, TAC, Dolor persistente, Descartar lesión, URGENTE | VL | IllegalArgumentException |
| CP-CU08-06 | medicoId="   "; paciente-1, TAC, Dolor persistente, Descartar lesión, URGENTE | CE-error | IllegalArgumentException |
| CP-CU08-07 | pacienteId=null; medico-1, TAC, Dolor persistente, Descartar lesión, URGENTE | CE | IllegalArgumentException |
| CP-CU08-08 | pacienteId=""; medico-1, TAC, Dolor persistente, Descartar lesión, URGENTE | VL | IllegalArgumentException |
| CP-CU08-09 | pacienteId="   "; medico-1, TAC, Dolor persistente, Descartar lesión, URGENTE | CE-error | IllegalArgumentException |
| CP-CU08-10 | tipoPrueba=null; medico-1, paciente-1, Dolor persistente, Descartar lesión, URGENTE | CE | IllegalArgumentException |
| CP-CU08-11 | tipoPrueba=""; medico-1, paciente-1, Dolor persistente, Descartar lesión, URGENTE | VL | IllegalArgumentException |
| CP-CU08-12 | tipoPrueba="   "; medico-1, paciente-1, Dolor persistente, Descartar lesión, URGENTE | CE-error | IllegalArgumentException |
| CP-CU08-13 | indicacionClinica=null; medico-1, paciente-1, TAC, Descartar lesión, URGENTE | CE | IllegalArgumentException |
| CP-CU08-14 | indicacionClinica=""; medico-1, paciente-1, TAC, Descartar lesión, URGENTE | VL | IllegalArgumentException |
| CP-CU08-15 | indicacionClinica="   "; medico-1, paciente-1, TAC, Descartar lesión, URGENTE | CE-error | IllegalArgumentException |
| CP-CU08-16 | justificacion=null; medico-1, paciente-1, TAC, Dolor persistente, URGENTE | CE | IllegalArgumentException |
| CP-CU08-17 | justificacion=""; medico-1, paciente-1, TAC, Dolor persistente, URGENTE | VL | IllegalArgumentException |
| CP-CU08-18 | justificacion="   "; medico-1, paciente-1, TAC, Dolor persistente, URGENTE | CE-error | IllegalArgumentException |
| CP-CU08-19 | prioridad=null; medico-1, paciente-1, TAC, Dolor persistente, Descartar lesión | CE | IllegalArgumentException |
| CP-CU08-20 | medico-1, paciente-2, TAC, Dolor persistente, Descartar lesión, URGENTE | CE | PrescripcionNoPermitidaException; sin guardar |
| CP-CU08-21 | medico-2, paciente-1, TAC, Dolor persistente, Descartar lesión, URGENTE | CE | PrescripcionNoPermitidaException; sin guardar |

No se incluyen `""` o cadenas desconocidas de prioridad en el servicio: son cadenas del JSON HTTP, no instancias de `PrioridadPrueba`.

### Tabla 2 · Consultar y aislar solicitudes

| ID | Médico consultante | Solicitud/repositorio | Técnica | Resultado esperado |
| --- | --- | --- | --- | --- |
| CP-CU08-22 | medico-1 | Sin solicitudes | CE | Lista vacía |
| CP-CU08-23 | medico-1 | Dos fechas distintas, 10:00 y 09:00 | CE | Lista en orden descendente |
| CP-CU08-24 | medico-1 | Dos solicitudes con la misma fecha e ids solicitud-b y solicitud-a | VL/empate | solicitud-a antes que solicitud-b |
| CP-CU08-25 | medico-1 | Solicitud propia solicitud-1 | CE | Detalle completo |
| CP-CU08-26 | medico-2 | Solicitud propiedad de medico-1 | CE/privacidad | NoSuchElementException |
| CP-CU08-27 | medico-1 | solicitud-inexistente | CE | NoSuchElementException |
| CP-CU08-28 | medicoId=null | Consulta de lista | CE | IllegalArgumentException |
| CP-CU08-29 | medicoId="" | Consulta de lista | VL | IllegalArgumentException |
| CP-CU08-30 | medicoId="   " | Consulta de lista | CE-error | IllegalArgumentException |
| CP-CU08-31 | medico-1 | id=null en detalle | CE | IllegalArgumentException |
| CP-CU08-32 | medico-1 | id="" en detalle | VL | IllegalArgumentException |
| CP-CU08-33 | medico-1 | id="   " en detalle | CE-error | IllegalArgumentException |

### Tabla 3 · Entidad y repositorio

| ID | Operación/dato | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU08-34 | Guardar solicitud nula | CE | IllegalArgumentException; repositorio vacío |
| CP-CU08-35 | Guardar solicitud id=s-1 | CE | OK; recuperable por id |
| CP-CU08-36 | Guardar dos solicitudes con ids s-1 y s-2 | CE | OK; ambas recuperables |
| CP-CU08-37 | Guardar solicitud s-1 y luego solicitud con el mismo id | CE | IllegalStateException; primera conserva sus datos |
| CP-CU08-38 | Buscar por id=null | CE | IllegalArgumentException |
| CP-CU08-39 | Buscar por medicoId="" | VL | IllegalArgumentException |
| CP-CU08-40 | Crear entidad con fecha=null | CE | IllegalArgumentException |
| CP-CU08-41 | Crear entidad con prioridad=null | CE | IllegalArgumentException |
| CP-CU08-42 | Crear entidad con id="" | VL | IllegalArgumentException |
| CP-CU08-43 | Recuperar lista y ejecutar clear() | CE-error | UnsupportedOperationException; repositorio intacto |

### Tabla 4 · Autenticación y autorización HTTP

| ID | Operación/ruta | Cabecera/sesión | Resultado HTTP/JSON | Auditoría |
| --- | --- | --- | --- | --- |
| CP-CU08-44 | GET colección | Sin Authorization | 401; `NO_AUTENTICADO` | Sesión no válida no genera motivo de rol |
| CP-CU08-45 | GET colección | `Bearer token-invalido` | 401; `NO_AUTENTICADO` | Sin sesión válida |
| CP-CU08-46 | GET colección | Bearer válido de USR-003 sin rol médico | 403; `PROHIBIDO` | `ROL_MEDICO_REQUERIDO` |
| CP-CU08-47 | GET colección | Bearer válido de médico sin asociación a medicoId | 403; `PROHIBIDO` | `MEDICO_NO_ASOCIADO` |
| CP-CU08-48 | POST colección con paciente sin vínculo | Bearer valido medico-1 | 403; `PROHIBIDO` | `PACIENTE_NO_AUTORIZADO` |
| CP-CU08-49 | GET detalle ajeno | Bearer valido otro médico | 404; `NO_ENCONTRADO` | `NO_ENCONTRADO_O_NO_AUTORIZADO` |
| CP-CU08-50 | GET detalle inexistente | Bearer valido médico | 404; `NO_ENCONTRADO` | Auditoría de rechazo por detalle |
| CP-CU08-131 | GET colección | Bearer válido de médico con `medicoId=""` | 403; `PROHIBIDO` | `MEDICO_NO_ASOCIADO` |

### Tabla 5 · Crear por HTTP

| ID | Cuerpo JSON concreto | Resultado HTTP/JSON |
| --- | --- | --- |
| CP-CU08-51 | Objeto válido de los cinco campos, paciente-1, TAC, URGENTE | 201; JSON serializado; PENDIENTE |
| CP-CU08-52 | Objeto válido con PREFERENTE | 201 |
| CP-CU08-53 | Objeto válido con ORDINARIA | 201 |
| CP-CU08-54 | `{"pacienteId":"p"}` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-55 | JSON malformado `{` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-56 | Los cinco campos más `"medicoId":"medico-2"` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-57 | Los cinco campos con `"pacienteId"` repetido | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-58 | Prioridad `"URGENTÍSIMO"` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-59 | Prioridad `""` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-60 | Campo `pacienteId=null` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-61 | Campo `pacienteId=""` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-62 | Campo `pacienteId="   "` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-63 | Campo `tipoPrueba=""` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-64 | Campo `indicacionClinica=""` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-65 | Campo `justificacion=""` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-66 | Content-Type ausente | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-67 | Content-Type `text/plain` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-68 | Cuerpo con secuencia UTF-8 malformada | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-69 | JSON válido UTF-8 calculado dinámicamente con longitud exacta 16383 bytes (VL/CE) | 201 |
| CP-CU08-70 | JSON válido UTF-8 calculado dinámicamente con longitud exacta 16384 bytes (VL/CE) | 201 |
| CP-CU08-71 | JSON válido UTF-8 calculado dinámicamente con longitud exacta 16385 bytes (VL/CE-error) | 400; `SOLICITUD_INVALIDA` por cuerpo excesivo |

La prueba calcula el relleno en `indicacionClinica` hasta conseguir la longitud exacta y verifica `byte[] length` antes de enviar. No se fija el número de caracteres por una estimación manual.

### Tabla 6 · Rutas y métodos HTTP

| ID | Método/ruta/query | Resultado HTTP/JSON |
| --- | --- | --- |
| CP-CU08-72 | GET `/api/prescripciones-pruebas` | 200 |
| CP-CU08-73 | POST `/api/prescripciones-pruebas` con objeto válido | 201 |
| CP-CU08-74 | GET `/api/prescripciones-pruebas/solicitud-1` | 200 |
| CP-CU08-75 | PUT `/api/prescripciones-pruebas` | 405; `METODO_NO_PERMITIDO`; Allow=GET, POST |
| CP-CU08-76 | POST `/api/prescripciones-pruebas/solicitud-1` | 405; `METODO_NO_PERMITIDO`; Allow=GET |
| CP-CU08-77 | GET `/api/prescripciones-pruebas-extra` | 404; `NO_ENCONTRADO` |
| CP-CU08-78 | GET `/api/prescripciones-pruebas?medicoId=otro` | 400; `SOLICITUD_INVALIDA` |
| CP-CU08-79 | GET `/api/prescripciones-pruebas/desconocida` | 404; `NO_ENCONTRADO` |
| CP-CU08-80 | Colisión técnica de id en POST | 409; `CONFLICTO` |

### Tabla 7 · Auditoría

| ID | Operación | Resultado | Registro esperado |
| --- | --- | --- | --- |
| CP-CU08-81 | Crear prescripción válida | Éxito | USR-002, `CREAR_PRESCRIPCION_PRUEBA`, `PRESCRIPCION_PRUEBA`, id creado, éxito=true |
| CP-CU08-82 | Crear para paciente sin vínculo | Rechazo | USR-002, `CREAR_PRESCRIPCION_PRUEBA`, recurso=pacienteId, éxito=false, `PACIENTE_NO_AUTORIZADO` |
| CP-CU08-83 | Consultar lista | Éxito | USR-002, `CONSULTAR_PRESCRIPCIONES_PRUEBA`, recurso=medicoId, éxito=true |
| CP-CU08-84 | Consultar detalle propio | Éxito | USR-002, `CONSULTAR_PRESCRIPCION_PRUEBA`, recurso=id, éxito=true |
| CP-CU08-85 | Consultar detalle ajeno | Rechazo | USR-006, `CONSULTAR_PRESCRIPCION_PRUEBA`, recurso=id, éxito=false, `NO_ENCONTRADO_O_NO_AUTORIZADO` |
| CP-CU08-86 | Consultar sin rol médico | Rechazo | USR-003, operación consultada, recurso=ruta, éxito=false, `ROL_MEDICO_REQUERIDO` |
| CP-CU08-87 | Consultar como médico sin asociación | Rechazo | usuario, operación consultada, recurso=ruta, éxito=false, `MEDICO_NO_ASOCIADO` |
| CP-CU08-88 | Revisar registros de operaciones clínicas | Privacidad | Sin token, contraseña, cuerpo HTTP ni datos clínicos innecesarios |

### Tabla 8 · Contrato del cliente

| ID | Entrada/operación | Resultado esperado |
| --- | --- | --- |
| CP-CU08-89 | URL base=null, token válido | IllegalArgumentException |
| CP-CU08-90 | URL base="", token válido | IllegalArgumentException |
| CP-CU08-91 | URL base="ftp://localhost", token válido | IllegalArgumentException |
| CP-CU08-92 | URL base válida, token=null | IllegalArgumentException |
| CP-CU08-93 | URL base válida, token="" | IllegalArgumentException |
| CP-CU08-94 | URL base válida, token="token con espacios" | IllegalArgumentException |
| CP-CU08-95 | DatosPrescripcion con pacienteId="" | IllegalArgumentException |
| CP-CU08-96 | DatosPrescripcion con prioridad="URGENTE-PLUS" | IllegalArgumentException |
| CP-CU08-97 | consultarDetalle(null) | IllegalArgumentException |
| CP-CU08-98 | consultarDetalle("") | IllegalArgumentException |
| CP-CU08-99 | consultarDetalle("   ") | IllegalArgumentException |
| CP-CU08-100 | prescribir con datos válidos | POST; Bearer; JSON; ruta `/api/prescripciones-pruebas` |
| CP-CU08-101 | consultarSolicitudes con datos válidos | GET colección; Bearer |
| CP-CU08-102 | consultarDetalle("solicitud +1") | GET `/api/prescripciones-pruebas/solicitud%20%2B1` |
| CP-CU08-103 | ResultadoHttp con código 99 | IllegalArgumentException |
| CP-CU08-104 | ResultadoHttp con código 100 | OK; construible; esExito false |
| CP-CU08-105 | ResultadoHttp con código 599 | OK; construible; esExito false |
| CP-CU08-106 | ResultadoHttp con código 600 | IllegalArgumentException |
| CP-CU08-107 | ResultadoHttp con código 199 | OK; construible; esExito false |
| CP-CU08-108 | ResultadoHttp con código 200 | OK; construible; esExito true |
| CP-CU08-109 | ResultadoHttp con código 299 | OK; construible; esExito true |
| CP-CU08-110 | ResultadoHttp con código 300 | OK; construible; esExito false |
| CP-CU08-111 | ResultadoHttp con cuerpo=null | NullPointerException por `Objects.requireNonNull` |
| CP-CU08-112 | Código 400 conservando cuerpo JSON | ResultadoHttp no exitoso; código y cuerpo intactos |
| CP-CU08-113 | Código 401 conservando cuerpo JSON | ResultadoHttp no exitoso; código y cuerpo intactos |
| CP-CU08-114 | Código 403 conservando cuerpo JSON | ResultadoHttp no exitoso; código y cuerpo intactos |
| CP-CU08-115 | Código 404 conservando cuerpo JSON | ResultadoHttp no exitoso; código y cuerpo intactos |
| CP-CU08-116 | Código 405 conservando cuerpo JSON | ResultadoHttp no exitoso; código y cuerpo intactos |
| CP-CU08-117 | Código 409 conservando cuerpo JSON | ResultadoHttp no exitoso; código y cuerpo intactos |
| CP-CU08-118 | Servidor no disponible | IOException("No se pudo conectar con el servidor"), sin token en el mensaje |

### Tabla 9 · Integración real

| ID | Flujo | Resultado esperado |
| --- | --- | --- |
| CP-CU08-119 | Login médico real + crear + consultar lista | 201 y 200; la lista contiene solo datos propios |
| CP-CU08-120 | Login médico real + crear para paciente no vinculado | 403 `PROHIBIDO`, motivo `PACIENTE_NO_AUTORIZADO` |
| CP-CU08-121 | Dos médicos autenticados consultan detalle ajeno | Propietario 200; ajeno 404 `NO_ENCONTRADO` |
| CP-CU08-122 | Token inexistente en CU08 | 401 `NO_AUTENTICADO` |
| CP-CU08-123 | Sesión expirada en CU08 | 401 `NO_AUTENTICADO` |
| CP-CU08-124 | Sesión cerrada en CU08 | 401 `NO_AUTENTICADO` |
| CP-CU08-125 | Paciente autenticado consulta CU08 | 403 `PROHIBIDO`, motivo `ROL_MEDICO_REQUERIDO` |
| CP-CU08-126 | Operación CU08 genera auditoría | Evidencia de operación, usuario, recurso, éxito y motivo |
| CP-CU08-127 | Registro previo CU09 con primera revisión hoy + 7 días; ejecutar CU08 y volver a consultar CU09 | CU08 y CU09 mantienen registros independientes |

Los siguientes casos no tienen resultado cerrado hasta decisión humana y no se consideran ejecutables ni superados:

| ID | Integración pendiente | Razón |
| --- | --- | --- |
| CP-CU08-128 | Paciente CU15 dado de alta o baja intenta recibir prescripción | No hay integración CU08-CU15 ni regla documentada sobre baja |
| CP-CU08-129 | Tipo no registrado en CU20 | No existe consulta del catálogo desde el servicio CU08 |
| CP-CU08-130 | Tipo CU20 que exige consentimiento informado | No está definido si CU08 rechaza, avisa o delega esa regla |

## 5. Caja blanca

### 5.1. Decisiones concretas

| Método | Decisión | Casos verdadero | Casos falso |
| --- | --- | --- | --- |
| `validarObligatorio(valor,nombre)` | `valor == null \|\| valor.isBlank()` | CP-CU08-04, 07, 10, 13, 16, 28, 31: A=true (B no se evalúa); CP-CU08-05, 29: A=false y B=true | CP-CU08-01, 23, 25: A=false y B=false |
| `ServicioPrescripcionesDiagnosticas.prescribir` | `prioridad == null` | CP-CU08-19: true | CP-CU08-01 a 03: false |
| `ServicioPrescripcionesDiagnosticas.prescribir` | `!politica.puedePrescribir(medicoId,pacienteId)` | CP-CU08-20, 21, 48: true | CP-CU08-01 a 03, 51: false |
| `SolicitudPruebaDiagnostica` | `fecha == null` | CP-CU08-40: true | CP-CU08-01: false |
| `SolicitudPruebaDiagnostica` | `prioridad == null` | CP-CU08-41: true | CP-CU08-01: false |
| `ServicioPrescripcionesDiagnosticas.consultarDetalle` | solicitud inexistente | CP-CU08-27, 50: true | CP-CU08-25, 74: false |
| `ServicioPrescripcionesDiagnosticas.consultarDetalle` | médico distinto del propietario | CP-CU08-26, 49: true | CP-CU08-25: false |
| `RepositorioPrescripcionesDiagnosticasMemoria.guardar` | solicitud nula | CP-CU08-34: true | CP-CU08-35: false |
| `RepositorioPrescripcionesDiagnosticasMemoria.guardar` | id duplicado por `putIfAbsent` | CP-CU08-37: true | CP-CU08-35, 36: false |
| `RepositorioPrescripcionesDiagnosticasMemoria.buscarPorMedicoId` | solicitud de otro médico | CP-CU08-36 y 121 (exclusión de solicitudes ajenas) | CP-CU08-35, 36 (inclusión de propias) |
| `PrescripcionesPruebasHttpHandler.buscarRuta` | ruta desconocida | CP-CU08-77: true | CP-CU08-72 a 76: false |
| `Ruta.metodoPermitido` colección | `GET \|\| POST` | CP-CU08-72, 73: true | CP-CU08-75: false |
| `Ruta.metodoPermitido` detalle | `GET` | CP-CU08-74: true | CP-CU08-76: false |
| `PrescripcionesPruebasHttpHandler.procesar` | query presente | CP-CU08-78: true | CP-CU08-72 a 74: false |
| `PrescripcionesPruebasHttpHandler.parsearCuerpo` | cabecera Content-Type no JSON o ausente | CP-CU08-66, 67: true | CP-CU08-51: false |
| `PrescripcionesPruebasHttpHandler.parsearCuerpo` | `cuerpo.length > 16384` | CP-CU08-71: true | CP-CU08-69, 70: false |
| `PrescripcionesPruebasHttpHandler.parsearCuerpo` | secuencia UTF-8 inválida dentro de un campo | CP-CU08-68: true | CP-CU08-51: false |
| `JsonPrescripcionesPruebas.parsearCreacion` | claves faltantes, extra o duplicadas | CP-CU08-54, 56, 57: true | CP-CU08-51: false |
| Conversión de prioridad HTTP | `valueOf` retorna un valor o lanza excepción (no es decisión booleana propia) | CP-CU08-51 a 53: true | CP-CU08-58, 59: false |
| `PrescripcionesPruebasHttpHandler.autenticarMedico` | cabecera ausente o Bearer inválido | CP-CU08-44, 45: true | CP-CU08-46 a 49, 51: false |
| `autenticarMedico` | Predicado equivalente de autorización: `tieneRolMedico && medicoId != null && !medicoId.isBlank()` (el código comprueba su negación) | CP-CU08-51, 72, 73, 74 (A=true,B=true,C=true) | CP-CU08-46 (A=false); CP-CU08-47 (A=true,B=false); CP-CU08-131 (A=true,B=true,C=false) |
| `PoliticaPrescripcionDiagnosticaPorVinculo.puedePrescribir` | existe vínculo médico-paciente | CP-CU08-01 a 03: true | CP-CU08-20, 21: false |
| Autorización HTTP integrada por sesión | usuario con sesión válida pero sin rol médico | CP-CU08-125: true | CP-CU08-119, 120: false |

| `ClientePrescripcionesHttp.validarUrlBase` | URL nula, vacía o con esquema/autoridad inválidos | CP-CU08-89 a 91: true | CP-CU08-100: false |
| `ClientePrescripcionesHttp` | token nulo, vacío o con espacios | CP-CU08-92 a 94: true | CP-CU08-100: false |
| `ClientePrescripcionesHttp.consultarDetalle` | id nulo, vacío o solo espacios | CP-CU08-97 a 99: true | CP-CU08-102: false |
| `ResultadoHttp` constructor | `codigoHttp < 100 \|\| codigoHttp > 599` | CP-CU08-103 (A=true); 106 (A=false,B=true) | CP-CU08-104, 105 (A=false,B=false) |
| `ResultadoHttp.esExito` | `codigoHttp >= 200 && codigoHttp < 300` | CP-CU08-108, 109 (A=true,B=true) | CP-CU08-107 (A=false); 110 (A=true,B=false) |

La independencia de CU08 y CU09 se comprueba como escenario de integración CP-CU08-127 (igualdad de la lista de CU09 antes y después), no como una decisión booleana del código CU08.

### 5.2. Cortocircuito y MC/DC

`validarObligatorio(valor,nombre)` evalúa `valor == null || valor.isBlank()`.

- CP-CU08-04 usa `A=true`, por lo que `B` no se evalúa.
- CP-CU08-05 usa `A=false, B=true`.
- CP-CU08-01 usa `A=false, B=false`.
Este conjunto demuestra independencia entre las dos condiciones bajo el cortocircuito.

`tieneRolMedico && medicoId != null && !medicoId.isBlank()` contiene tres condiciones:

- CP-CU08-46: `A=false`, por lo que B y C no se evalúan; auditoría `ROL_MEDICO_REQUERIDO`.
- CP-CU08-47: `A=true, B=false`, porque el médico tiene rol pero `medicoId == null`; C no se evalúa y se audita `MEDICO_NO_ASOCIADO`.
- CP-CU08-131: `A=true, B=true, C=false`; este caso modifica la tercera condición. No se declara MC/DC completo sobre la expresión sin una matriz independiente de todas las condiciones.
- CP-CU08-51: `A=true, B=true, C=true`.

La decisión compuesta del constructor `codigoHttp < 100 || codigoHttp > 599` puede cubrirse con CP-CU08-103 (99, `A=true` y corta), CP-CU08-106 (600, `A=false`, `B=true`), CP-CU08-104 (100, `A=false`, `B=false`) y CP-CU08-105 (599, `A=false`, `B=false`). Los casos 100 y 599 son límites válidos.

`esExito()` utiliza `codigoHttp >=200 && codigoHttp <300`:

- CP-CU08-108 (200): A=true, B=true.
- CP-CU08-109 (299): A=true, B=true.
- CP-CU08-107 (199): A=false, por lo que B no se evalúa.
- CP-CU08-110 (300): A=true, B=false.

La decisión de autorización por vínculo es independiente:

- `puedePrescribir(medico,paciente)=true`: CP-CU08-01 a 03 (política real); CP-CU08-51 utiliza una política simulada.
- `false`: CP-CU08-20 y CP-CU08-21 (política real); CP-CU08-48 utiliza una política simulada.

## 6. Trazabilidad JUnit

Cada identificador ejecutable se asocia a su método de referencia real. Las filas agrupadas indican varios casos o comprobaciones de un mismo método; no equivalen a ejecuciones independientes. Los identificadores duplicados o imprecisos de anotaciones antiguas no se utilizan como evidencia principal.

| Casos | Clase y método JUnit | Modalidad | Aserciones verificadas y alcance |
| --- | --- | --- | --- |
| CP-CU08-01, CP-CU08-02, CP-CU08-03 | `CU08PrescripcionesDiagnosticasParametrizadaTest.creaPrescripcionValidaConCadaPrioridad` | Parametrizada | Datos completos, fecha, prioridad, estado y presencia en repositorio. |
| CP-CU08-04, CP-CU08-05, CP-CU08-06, CP-CU08-07, CP-CU08-08, CP-CU08-09, CP-CU08-10, CP-CU08-11, CP-CU08-12, CP-CU08-13, CP-CU08-14, CP-CU08-15, CP-CU08-16, CP-CU08-17, CP-CU08-18 | `CU08PrescripcionesDiagnosticasParametrizadaTest.rechazaParametroObligatorioInvalido` | Parametrizada | Un campo inválido por fila; excepción y lista del médico de referencia vacía. |
| CP-CU08-19 | `CU08PrescripcionesDiagnosticasParametrizadaTest.rechazaPrioridadNulaEnElServicio` | Parametrizada | Excepción por prioridad nula. |
| CP-CU08-20, CP-CU08-21 | `CU08PrescripcionesDiagnosticasParametrizadaTest.rechazaPacientesFueraDelVinculo` | Parametrizada | Excepción y lista del médico consultado vacía. |
| CP-CU08-22, CP-CU08-28, CP-CU08-29, CP-CU08-30 | `CU08PrescripcionesDiagnosticasParametrizadaTest.consultaListasYValidaMedico` | Parametrizada | Lista vacía o identificador de médico inválido. |
| CP-CU08-23 | `CU08PrescripcionesDiagnosticasParametrizadaTest.ordenaConsultaPorFechaDescendente` | Parametrizada | La primera solicitud es la más reciente. |
| CP-CU08-24 | `CU08PrescripcionesDiagnosticasParametrizadaTest.desempataFechaIgualPorIdentificadorAscendente` | Parametrizada | La primera solicitud es solicitud-a. |
| CP-CU08-25, CP-CU08-26, CP-CU08-27, CP-CU08-31, CP-CU08-32, CP-CU08-33 | `CU08PrescripcionesDiagnosticasParametrizadaTest.consultaDetalleAislado` | Parametrizada | Detalle propio o excepción esperada por propiedad, inexistencia o id inválido. |
| CP-CU08-34, CP-CU08-37 | `RepositorioPrescripcionesDiagnosticasMemoriaTest.rechazaSolicitudesNulasIdsDuplicadosEIdentificadoresInvalidos` | Agrupada | Excepción por nulo y duplicado; conservación de la primera solicitud. |
| CP-CU08-35 | `RepositorioPrescripcionesDiagnosticasMemoriaTest.guardaYRecuperaUnaSolicitudPorIdentificador` | Individual | Recuperación por id y médico. |
| CP-CU08-36 | `RepositorioPrescripcionesDiagnosticasMemoriaTest.guardaDosSolicitudesConIdsDistintos` | Individual | Recuperación de ambas solicitudes y filtrado por médico. |
| CP-CU08-38, CP-CU08-39 | `RepositorioPrescripcionesDiagnosticasMemoriaTest.rechazaIdentificadoresInvalidos` | Parametrizada | Excepción por identificador inválido. |
| CP-CU08-40, CP-CU08-41, CP-CU08-42 | `SolicitudPruebaDiagnosticaTest.rechazaFechaPrioridadOIdInvalidos` | Parametrizada | Excepción por fecha, prioridad o id inválido. |
| CP-CU08-43 | `RepositorioPrescripcionesDiagnosticasMemoriaTest.listaRecuperadaNoPermiteClearYRepositorioPermaneceIntacto` | Individual | Lista inmutable y datos conservados. |
| CP-CU08-44 | `PrescripcionesPruebasHttpHandlerTest.exigeSesionVálida` | Individual | 401 y auditoría vacía; no comprueba el código JSON. |
| CP-CU08-45, CP-CU08-46, CP-CU08-86 | `PrescripcionesPruebasHttpHandlerTest.rechazaSesionInvalidaOUsuarioSinRol` | Parametrizada | 401 o 403, código JSON y auditoría según fila (86 comparte la fila 46). |
| CP-CU08-47, CP-CU08-87, CP-CU08-131 | `PrescripcionesPruebasHttpHandlerTest.rechazaMedicoSinAsociacionClinica` | Parametrizada | 403, PROHIBIDO y motivo MEDICO_NO_ASOCIADO; no verifica usuarioId del registro. |
| CP-CU08-48, CP-CU08-82 | `PrescripcionesPruebasHttpHandlerTest.rechazaPacienteSinVinculoSinModificaciones` | Agrupada | 403, código JSON, auditoría y lista vacía. |
| CP-CU08-49, CP-CU08-85 | `PrescripcionesPruebasHttpHandlerTest.registraElRechazoAlConsultarUnaSolicitudDeOtroMedico` | Agrupada | 404 y auditoría; privacidad complementada por aislaListasYDetallesPorMedicoSinConfirmarSolicitudesAjenas. No se comprueba explícitamente el código JSON del 404. |
| CP-CU08-50 | `PrescripcionesPruebasHttpHandlerTest.rechazaConsultaDeSolicitudInexistente` | Individual | 404, NO_ENCONTRADO, auditoría y lista vacía. |
| CP-CU08-51, CP-CU08-72, CP-CU08-73, CP-CU08-74, CP-CU08-81, CP-CU08-83, CP-CU08-84 | `PrescripcionesPruebasHttpHandlerTest.creaConPrioridadFechaEstadoYJsonEscapadoYPermiteConsultarla` | Agrupada | 201/200, JSON escapado, fecha, estado y tres registros de auditoría. El detalle usa solicitud-0. |
| CP-CU08-52 | `PrescripcionesPruebasHttpHandlerTest.soportaTodasLasPrioridadesDefinidas` | Bucle | 201 y prioridad devuelta; bucle sobre las tres prioridades. |
| CP-CU08-53 | `PrescripcionesPruebasHttpHandlerTest.aceptaPrioridadOrdinaria` | Individual | 201, prioridad ORDINARIA y estado PENDIENTE. |
| CP-CU08-54 | `PrescripcionesPruebasHttpHandlerTest.rechazaJsonInvalidoCamposFaltantesPrioridadInvalidaYCuerposGrandes` | Agrupada | JSON incompleto devuelve 400; no se comprueba el código JSON en esta petición. |
| CP-CU08-55, CP-CU08-56, CP-CU08-57, CP-CU08-60, CP-CU08-61, CP-CU08-62, CP-CU08-63, CP-CU08-64, CP-CU08-65, CP-CU08-66, CP-CU08-67 | `PrescripcionesPruebasHttpHandlerTest.rechazaEntradasInvalidasIndividuales` | Parametrizada | 400, SOLICITUD_INVALIDA y lista vacía; entrada inválida por fila. |
| CP-CU08-58, CP-CU08-59 | `PrescripcionesPruebasHttpHandlerTest.rechazaPrioridadesVaciasODesconocidasPorHttp` | Parametrizada | 400 y SOLICITUD_INVALIDA. |
| CP-CU08-68 | `PrescripcionesPruebasHttpHandlerTest.rechazaSecuenciaUtf8Malformada` | Individual | Cinco campos y secuencia UTF-8 inválida en justificación; 400, código JSON y lista vacía. |
| CP-CU08-69, CP-CU08-70, CP-CU08-71 | `PrescripcionesPruebasHttpHandlerTest.validaLosLimitesExactosDelCuerpoHttp` | Parametrizada | Longitud UTF-8 exacta; 201, 201 o 400 con código JSON. |
| CP-CU08-75 | `PrescripcionesPruebasHttpHandlerTest.rechazaMetodoPutEnColeccion` | Individual | 405, Allow y código JSON. |
| CP-CU08-76, CP-CU08-77, CP-CU08-78, CP-CU08-79 | `PrescripcionesPruebasHttpHandlerTest.validaRutasMetodosYParametros` | Parametrizada | 405/404/400, código JSON, Allow cuando corresponde y lista vacía. |
| CP-CU08-80 | `PrescripcionesPruebasHttpHandlerTest.conservaSolicitudOriginalTrasColisionDeIdentificador` | Individual | 409, CONFLICTO, datos originales y una sola solicitud. |
| CP-CU08-88 | `PrescripcionesPruebasHttpHandlerTest.mantienePrivadosLosDatosClinicosEnLosRegistrosDeAuditoria` | Individual | Registro real de creación; ausencia de Bearer, token simulado y datos clínicos de ejemplo. No prueba contraseña real ni cuerpo íntegro. |
| CP-CU08-89, CP-CU08-90, CP-CU08-91, CP-CU08-92, CP-CU08-93, CP-CU08-94 | `CU08ClientePrescripcionesParametrizadaTest.validaUrlYToken` | Parametrizada | URL o token inválido. |
| CP-CU08-95, CP-CU08-96 | `CU08ClientePrescripcionesParametrizadaTest.validaDatosPrescripcion` | Parametrizada | Paciente vacío o prioridad desconocida. |
| CP-CU08-97, CP-CU08-98, CP-CU08-99 | `CU08ClientePrescripcionesParametrizadaTest.validaIdentificadorDetalle` | Parametrizada | Id nulo, vacío o espacios. |
| CP-CU08-100, CP-CU08-101, CP-CU08-102 | `CU08ClientePrescripcionesParametrizadaTest.verificaRutasCabeceraYSerializacion` | Parametrizada | Método, Bearer, JSON completo de POST y rutas GET exactas; POST verifica la ruta base o un subpath. |
| CP-CU08-103, CP-CU08-104, CP-CU08-105, CP-CU08-106, CP-CU08-107, CP-CU08-108, CP-CU08-109, CP-CU08-110 | `CU08ClientePrescripcionesParametrizadaTest.validaLimitesResultadoHttp` | Parametrizada | Límites de código HTTP y esExito. |
| CP-CU08-111 | `CU08ClientePrescripcionesParametrizadaTest.rechazaCuerpoNuloEnResultadoHttp` | Parametrizada | Excepción por cuerpo nulo. |
| CP-CU08-112, CP-CU08-113, CP-CU08-114, CP-CU08-115, CP-CU08-116, CP-CU08-117 | `CU08ClientePrescripcionesParametrizadaTest.conservaCodigosYCuerposHttp` | Parametrizada | Código, cuerpo exacto de error simulado y esExito false. |
| CP-CU08-118 | `CU08ClientePrescripcionesParametrizadaTest.informaErrorDeConexionSinFiltrarToken` | Parametrizada | IOException y ausencia de token en mensaje. |
| CP-CU08-119 | `ClienteAutenticacionCasosUsoIntegracionTest.reutilizaElTokenDeCu01ParaAccederACu02YCu08` | Integración | Login real, creación 201 y lista 200 con médico propio; no verifica exclusividad de la lista. |
| CP-CU08-120, CP-CU08-126, CP-CU08-127 | `ClienteAutenticacionCasosUsoIntegracionTest.cu08IntegraAislamientoPacienteAutorizacionAuditoriaYCU09` | Integración | 403 para paciente sin vínculo; auditoría de éxito y rechazo asociadas a sus recursos; CU09 preexistente idéntico antes y después. |
| CP-CU08-121 | `AutenticacionPrescripcionesAgendasIntegracionTest.aislaDetalleEntreDosMedicosAutenticadosEnCu08` | Integración | Detalle ajeno 404, lista ajena vacía, propietario 200; no comprueba código JSON del 404. |
| CP-CU08-122, CP-CU08-123, CP-CU08-124 | `AutenticacionPrescripcionesAgendasIntegracionTest.rechazaSesionExpiradaYCerradaEnCu08` | Integración | 401 para token inexistente, expirado y cerrado; no verifica código JSON. |
| CP-CU08-125 | `AutenticacionPrescripcionesAgendasIntegracionTest.rechazaCon403AUsuarioSinRolMedicoEnCu08` | Integración | 403, PROHIBIDO y auditoría con usuario, recurso y motivo. |

Los escenarios de integración se agrupan para conservar una misma sesión y estado del servidor durante el flujo completo. Las pruebas unitarias y de contrato que ya están parametrizadas utilizan `@ParameterizedTest` y `@CsvSource`. Otras pruebas preexistentes siguen siendo individuales o agrupadas; no se declara una fila CSV independiente para cada uno de los 128 casos.

La tabla documenta la evidencia realmente presente, incluidas las limitaciones de algunas aserciones. Los resultados esperados de la sección 4 se mantienen; una ejecución satisfactoria no demuestra automáticamente cada detalle no comprobado por una aserción. CP-CU08-128, CP-CU08-129 y CP-CU08-130 siguen pendientes de decisión.

## 7. Dependencias con CU15, CU20 y separación CU09

- **CU15 pendiente:** no existe integración probada entre alta/baja de pacientes y el vínculo usado por CU08. No se presume qué ocurre con pacientes dados de baja.
- **CU20 pendiente:** CU08 acepta texto no vacío en `tipoPrueba` y no consulta el catálogo.
- **CU09:** el contrato separa la prescripción diagnóstica del seguimiento periódico, citas y necesidades de cita. CP-CU08-127 verifica la conservación exacta de la lista de prescripciones periódicas; no verifica directamente los repositorios de citas o necesidades de cita.

Posibles defectos separados:

1. El vínculo se define con mapas estáticos y puede quedar desfasado respecto a CU15.
2. No se verifica la existencia, estado o baja de un paciente.
3. No se verifica el catálogo, estado o consentimiento asociado a un tipo de CU20.
4. El 409 actual de HTTP puede representar una colisión técnica de id, no un duplicado clínico.
5. El límite HTTP de 16384 bytes no está definido por RF08 y debe mantenerse como límite técnico del contrato.
6. RF08 no define longitud máxima de texto clínico ni paginación.

## 8. Ejecución

- Fecha de la última ejecución satisfactoria: 10/12/2026 (hora peninsular española).
- Rama: `test/CU08-prescripciones-diagnosticas`.
- Commit base: `6590aac`.
- Versión del proyecto: `0.2.0-SNAPSHOT`.
- Versiones de cliente y servidor: `1.4.0`.
- Comando: `mvn -B clean verify`.
- Resultado: BUILD SUCCESS.

### Resultados Surefire

| Módulo | Pruebas | Fallos | Errores | Omitidas |
| --- | ---: | ---: | ---: | ---: |
| Servidor | 655 | 0 | 0 | 0 |
| Cliente | 122 | 0 | 0 | 0 |
| Total | 777 | 0 | 0 | 0 |

### Resultados JaCoCo

| Métrica | Servidor | Cliente |
| --- | ---: | ---: |
| Líneas | 84,20 % | 80,10 % |
| Instrucciones | 83,47 % | 79,20 % |
| Ramas | 65,99 % | 59,71 % |
| Complejidad | 63,51 % | 50,20 % |
| Métodos | 95,00 % | 94,43 % |
| Clases | 98,66 % | 96,43 % |

Ambos módulos superan el umbral obligatorio del 75 % de cobertura de líneas establecido en RNF-CAL-03 y D-030. Las comprobaciones automáticas de JaCoCo han finalizado satisfactoriamente.

### Trazabilidad

Se han localizado y asociado documentalmente los 128 identificadores correspondientes a los casos ejecutables previstos (no equivalen a 128 ejecuciones JUnit independientes): CP-CU08-01 a CP-CU08-127 y CP-CU08-131.

La ejecución global ha finalizado sin fallos, errores ni pruebas omitidas. La presencia de los identificadores se ha comprobado mediante PowerShell.

Los casos CP-CU08-128, CP-CU08-129 y CP-CU08-130 permanecen pendientes de decisión sobre las integraciones con CU15 y CU20.

La comprobación Git aportada antes de la última corrección no mostró modificaciones en código de producción ni POM. Las correcciones manuales posteriores se limitaron a pruebas; se comprobará de nuevo el diff antes de la PR. Los cambios se limitan a las pruebas automatizadas y su documentación.

### Comprobación temporal de defectos

Resultados históricos comunicados por Copilot durante la revisión anterior. No se conservan aquí los registros originales de las ejecuciones con mutaciones; por tanto, se documentan como observaciones comunicadas, no como una validación independiente de la ejecución final.

| Mutación temporal | Resultado observado | Restauración |
| --- | --- | --- |
| Validación: se eliminó la comprobación de `valor == null` | CP-CU08-04, 07, 10, 13, 16, 28 y 31 fallaron esperando `IllegalArgumentException` y recibiendo `NullPointerException` | Restaurado |
| Aislamiento: se eliminó la comprobación del médico propietario en detalle | CP-CU08-26 y los detalles ajenos HTTP devolvieron acceso incorrecto en lugar de 404/NoSuchElementException | Restaurado |
| Política: `puedePrescribir` pasó a devolver siempre true | CP-CU08-20 y 21 dejaron de lanzar `PrescripcionNoPermitidaException` | Restaurado |
| Prioridad: el handler convirtió prioridades desconocidas en `ORDINARIA` | CP-CU08-58 y 59 dejaron de devolver 400 y crearon con 201 | Restaurado |
| Rol: se desactivó la comprobación de rol/asociación | CP-CU08-46, 47 y 131 fallaron devolviendo 200/400 en vez de 403 | Restaurado |
| Límite: el handler pasó a rechazar 16384 como si superara el máximo | CP-CU08-70 dejó de devolver 201 y devolvió 400 | Restaurado |

Las clases JUnit asociadas a los casos implementados son:

- `servidor/.../servicio/CU08PrescripcionesDiagnosticasParametrizadaTest.java`
- `servidor/.../api/PrescripcionesPruebasHttpHandlerTest.java`
- `cliente/.../cu08/CU08ClientePrescripcionesParametrizadaTest.java`
- `cliente/.../ClienteAutenticacionCasosUsoIntegracionTest.java`
