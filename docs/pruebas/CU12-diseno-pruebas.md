# Diseño de pruebas · CU12 Gestionar informes de pruebas
 
| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU12 · creación y consulta de informes de pruebas con imagen opcional |
| Actores | Médico, paciente |
| Responsable | Diego Calcerrada Romero |
| Issues | #74 (Servidor), #77 (Cliente) |
| Iteración | Integrado fuera de orden antes de la release v0.1.0 (D-027); verificación de autorización planificada en IT7 (D-028) |
| Fecha de diseño | 11/12/2026, retrospectivo |
| Integración original | PR #23, 23/11/2026, versión 1.0.0-SNAPSHOT (commit `6dd1d73`, 22/11/2026) |
| Rama de origen | `feature/cu12-informes-prueba` (renumeración CU11 → CU12 en `cd4bdbb`, D-034) |
| Versión actual | cliente y servidor 1.4.0 |
| Rama diseñada | `bugfix/diagramas-cu11-cu13` |
| Base | `develop` en el commit `b9ef9ed` |
 
Los resultados esperados proceden del contrato documentado en [CU12-informes-prueba.md](../CU12-informes-prueba.md), del README y de las decisiones D-027, D-028, D-030 y D-034. No se considera correcto un resultado solo porque el código actual lo admita.
 
CU12 documenta una prueba ya registrada en CU13. No se diseñarán casos en los que CU12 registre pruebas o modifique citas.
 
## 1. Precondiciones y datos iniciales
 
- Reloj fijo: 22/11/2026 10:00 UTC.
- `cita-1`: `paciente-1`, `medico-1`, RM, 20/11/2026 09:00, estado `REALIZADA`.
- `prueba-1`: `paciente-1`, RM, 20/11/2026 10:00, vinculada a `cita-1`.
- Datos adicionales según caso: `prueba-sin-cita`, `cita-pendiente` con `prueba-pendiente`, y `prueba-paciente-incoherente` (paciente distinto del de su cita).
- Identidades del handler: `USR-001 → paciente-1`, `USR-002 → medico-1`, `USR-003` sin rol clínico, `USR-005` paciente o médico ajeno.
- Integración: usuarios de demostración `medico1`, `medico2`, `paciente1` y `paciente2`.
- Imagen PNG mínima válida: firma de 8 bytes `89 50 4E 47 0D 0A 1A 0A`.
- Repositorios y auditoría en memoria.
 
CE significa clase de equivalencia, VL valor límite y CE-error conjetura de errores.
 
## 2. Valores de prueba
 
| Entrada o condición | Clase | Validez | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `medicoId` | Asignado a la cita | Válido | `medico-1` | CE |
| | No asignado | Inválido para crear | `medico-2` | CE |
| | Nulo/vacío/espacios | Inválido | `null`, `""`, `" "` | CE / VL |
| `pruebaId` | Existente con cita `REALIZADA` coherente | Válido | `prueba-1` | CE |
| | Nulo/vacío/espacios | Inválido | `null`, `""`, `" "` | CE / VL |
| | Inexistente | Inválido | `inexistente` | CE |
| | Sin cita / cita no realizada / paciente incoherente | Inválido | `prueba-sin-cita`, `prueba-pendiente`, `prueba-paciente-incoherente` | CE |
| | Tipo de prueba distinto del de la cita | Inválido | prueba TAC sobre cita RM | CE-error |
| `hallazgos`, `conclusion` | Texto válido | Válido | `Hallazgos`, `Hallazgos "A"` | CE / CE-error |
| | Nulo/vacío/espacios | Inválido | `null`, `""`, `" "` | CE / VL |
| `informeId` | Propio | Válido | id creado | CE |
| | Ajeno / inexistente | Inválido (404) | id de otro paciente, `informe-inexistente` | CE |
| `tipoImagen` | `image/png`, `image/jpeg` | Válido | ambos | CE |
| | Otro o vacío | Inválido | `image/gif`, `""` | CE |
| `imagenBase64` | PNG o JPEG con firma correcta | Válido | PNG mínimo | CE |
| | Base64 mal formado | Inválido | `%%%` | CE-error |
| | Firma incorrecta | Inválido | `[1,2,3]` declarado PNG | CE-error |
| | Tamaño decodificado | Límite | 0 bytes, 5 MiB, 5 MiB + 1 | VL |
| Imagen previa | Sin imagen / con imagen | Válido / 409 | primer y segundo adjunto | CE |
| Sesión | Bearer válido | Válida | paciente o médico | CE |
| | Ausente / inexistente / expirada / cerrada | Inválida | sin cabecera, `token-inexistente` | CE |
| Rol | Médico / paciente / sin rol clínico | Según operación | `USR-002`, `USR-001`, `USR-003` | CE |
| Ruta y método | Las seis operaciones documentadas | Válido | ver CU12 §2 | CE |
| | Ruta desconocida / método no permitido / query | Inválido | `/api/informes-prueba-inexistente`, `PUT`, `?x=1` | CE |
| Cuerpo HTTP | JSON con los campos exactos | Válido | creación o imagen | CE |
| | Malformado / campos de más o de menos | Inválido | `{` | CE |
| | Tamaño | Límite | 7 MiB, 7 MiB + 1 | VL |
 
## 3. Estrategia de combinación
 
- **Servicio:** each use sobre los parámetros de creación y de imagen.
- **Autorización de creación:** cada condición de coherencia cita–prueba–médico se invalida por separado (médico, estado, paciente, tipo).
- **Acceso al informe:** todas las combinaciones paciente propietario/ajeno × médico autor/ajeno.
- **HTTP:** each use para sesión, rol por operación, ruta, método, query y cuerpo.
- **Cliente:** each use sobre datos locales y formación de rutas y cuerpos.
- **Integración:** flujo completo con sesiones CU01 y relación con CU13 y CU04.
 
## 4. Tabla de casos de prueba
 
Convención:
 
- Excepción Java: `IllegalArgumentException`, `NoSuchElementException`, `InformePruebaNoPermitidoException`, `IllegalStateException`.
- Código HTTP: 200, 201, 400, 401, 403, 404, 405, 409, 500.
- Código de error JSON: `SOLICITUD_INVALIDA`, `NO_AUTENTICADO`, `PROHIBIDO`, `NO_ENCONTRADO`, `METODO_NO_PERMITIDO`, `CONFLICTO`, `ERROR_INTERNO`.
- Motivos de auditoría: `ROL_MEDICO_REQUERIDO`, `ROL_PACIENTE_REQUERIDO`, `ROL_PACIENTE_O_MEDICO_REQUERIDO`, `MEDICO_NO_ASOCIADO`, `PACIENTE_NO_ASOCIADO`, `NO_ENCONTRADO_O_NO_AUTORIZADO`, `NO_ENCONTRADA_O_NO_AUTORIZADA`.
 
### Tabla 1 · Crear en el servicio
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-01 | medico-1, prueba-1, Hallazgos, Conclusión | CE | Informe con paciente-1, medico-1 y fecha fija; visible para paciente y médico |
| CP-CU12-02 | medicoId=null | CE | IllegalArgumentException |
| CP-CU12-03 | pruebaId=" " | CE-error | IllegalArgumentException; nada guardado |
| CP-CU12-04 | hallazgos="" | VL | IllegalArgumentException |
| CP-CU12-05 | conclusion=null | CE | IllegalArgumentException |
| CP-CU12-06 | pruebaId=inexistente | CE | NoSuchElementException; nada guardado |
| CP-CU12-07 | medico-2 sobre prueba-1 | CE | InformePruebaNoPermitidoException; nada guardado |
| CP-CU12-08 | prueba sin cita vinculada | CE | InformePruebaNoPermitidoException |
| CP-CU12-09 | prueba con cita no `REALIZADA` | CE | InformePruebaNoPermitidoException |
| CP-CU12-10 | prueba de paciente-2 sobre cita de paciente-1 | CE-error | InformePruebaNoPermitidoException |
| CP-CU12-11 | prueba TAC sobre cita RM | CE-error | InformePruebaNoPermitidoException |
| CP-CU12-12 | cita referida no existe en el repositorio | CE-error | InformePruebaNoPermitidoException |
 
### Tabla 2 · Consultar en el servicio
 
| ID | Consultante | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-13 | paciente-1 sin informes | CE | Lista vacía |
| CP-CU12-14 | paciente-1 con dos informes de fechas distintas | CE | Orden descendente por fecha |
| CP-CU12-15 | medico-1 autor | CE | Lista con sus informes |
| CP-CU12-16 | detalle por paciente-2 | CE/privacidad | NoSuchElementException |
| CP-CU12-17 | detalle por medico-2 | CE/privacidad | NoSuchElementException |
| CP-CU12-18 | detalle inexistente | CE | NoSuchElementException |
| CP-CU12-19 | pacienteId vacío en el listado | VL | IllegalArgumentException |
 
### Tabla 3 · Imagen en el servicio
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-20 | PNG válido por el médico autor | CE | Imagen adjunta; `getImagen` devuelve copias defensivas |
| CP-CU12-21 | Segunda imagen sobre el mismo informe | CE | IllegalStateException; se conserva la primera |
| CP-CU12-22 | `[1,2,3]` declarado PNG | CE-error | IllegalArgumentException |
| CP-CU12-23 | Médico no autor | CE | NoSuchElementException; sin imagen |
| CP-CU12-24 | JPEG válido (`FF D8 FF`) | CE | Imagen adjunta |
| CP-CU12-25 | Base64 mal formado | CE-error | IllegalArgumentException |
| CP-CU12-26 | Imagen de 0 bytes | VL | IllegalArgumentException |
| CP-CU12-27 | Imagen de 5 MiB exactos | VL | Adjuntada |
| CP-CU12-28 | Imagen de 5 MiB + 1 byte | VL | IllegalArgumentException |
| CP-CU12-29 | `tipoImagen=image/gif` | CE | IllegalArgumentException |
 
### Tabla 4 · Entidad y repositorio
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-30 | `InformePrueba` con `tipoImagen` sin `imagen` | CE-error | IllegalArgumentException |
| CP-CU12-31 | `InformePrueba` con campos obligatorios vacíos | CE | IllegalArgumentException |
| CP-CU12-32 | `conImagen` sobre un informe que ya la tiene | CE | IllegalStateException |
 
### Tabla 5 · Autenticación y autorización HTTP
 
| ID | Sesión / rol / operación | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-33 | GET listado sin cabecera | CE | 401 |
| CP-CU12-34 | Paciente intenta crear | CE | 403; auditoría `CREAR_INFORME`, `ROL_MEDICO_REQUERIDO` |
| CP-CU12-35 | Sin rol consulta listado de paciente | CE | 403; auditoría `CONSULTAR_INFORMES_PACIENTE`, `ROL_PACIENTE_REQUERIDO` |
| CP-CU12-36 | Sin rol consulta detalle | CE | 403; auditoría `CONSULTAR_INFORME`, `ROL_PACIENTE_O_MEDICO_REQUERIDO` |
| CP-CU12-37 | Paciente consulta `/medico` | CE | 403 |
| CP-CU12-38 | Token inexistente, expirado o cerrado (GET y POST) | CE | 401 |
| CP-CU12-39 | Médico sin asociación clínica crea | CE | 403; motivo `MEDICO_NO_ASOCIADO` |
 
### Tabla 6 · Operaciones HTTP
 
| ID | Petición | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-40 | POST válido por médico asignado | CE | 201; `fechaCreacion`; `tieneImagen=false` |
| CP-CU12-41 | GET detalle por paciente propietario y por médico autor | CE | 200 en ambos |
| CP-CU12-42 | GET detalle por usuario ajeno | CE/privacidad | 404; auditoría `NO_ENCONTRADO_O_NO_AUTORIZADO` |
| CP-CU12-43 | GET listado de paciente y `/medico` | CE | 200; auditoría de consulta del paciente |
| CP-CU12-44 | POST imagen PNG por el autor y GET imagen por el paciente | CE | 200; `tieneImagen=true`; `Content-Type: image/png`; bytes exactos |
| CP-CU12-45 | GET imagen por usuario ajeno | CE/privacidad | 404; auditoría `NO_ENCONTRADA_O_NO_AUTORIZADA` |
| CP-CU12-46 | POST imagen a informe inexistente | CE | 404; auditoría `ADJUNTAR_IMAGEN_INFORME`, `NO_ENCONTRADO_O_NO_AUTORIZADO` |
| CP-CU12-47 | POST con cuerpo `{` | CE-error | 400 |
| CP-CU12-48 | GET a ruta desconocida | CE | 404 |
| CP-CU12-49 | Listado del paciente no expone el identificador del médico | CE/privacidad | Cuerpo sin `medico-1` |
| CP-CU12-50 | Segunda imagen sobre el mismo informe | CE | 409 `CONFLICTO` |
| CP-CU12-51 | GET imagen de informe sin imagen | CE | 404 |
| CP-CU12-52 | PUT a la colección | CE | 405 `METODO_NO_PERMITIDO` |
| CP-CU12-53 | Query en cualquier ruta | CE | 400 |
| CP-CU12-54 | Cuerpo de 7 MiB + 1 byte | VL | 400 |
| CP-CU12-55 | POST sin `Content-Type: application/json` | CE | 400 |
 
### Tabla 7 · Contrato del cliente
 
| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-56 | `crearInforme("prueba 1", "Hallazgos \"A\"", …)` | CE-error | POST a `/api/informes-prueba` con JSON escapado; listado por GET |
| CP-CU12-57 | `adjuntarImagen("informe 1", PNG)` y `consultarImagen` | CE | Ruta codificada `informe%201`; Base64 en el cuerpo; bytes devueltos como copia |
| CP-CU12-58 | `pruebaId=""`; `tipoImagen=""` | CE | IllegalArgumentException; no se envía petición |
 
### Tabla 8 · Integración real
 
| ID | Escenario | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU12-59 | `medico1` crea; `paciente1` y `medico1` consultan; `paciente2` y `medico2` no; solo el autor adjunta | CE/privacidad | 201, 200, 404 y 200 según actor |
| CP-CU12-60 | `medico2` no asignado intenta crear | CE | 403 `PROHIBIDO`; sin informes; historial intacto |
| CP-CU12-61 | Prueba sin cita acreditable | CE | 403; listado vacío |
| CP-CU12-62 | Tokens inexistente, expirado y cerrado | CE | 401 en GET y POST |
| CP-CU12-63 | Paciente en operaciones de médico | CE | 403 |
| CP-CU12-64 | Flujo E2E CU13 → CU12 desde el cliente | CE | Informe 201 y visible para el paciente |
 
## 5. Caja blanca
 
### 5.1. Decisiones concretas
 
| Método | Decisión | Casos verdadero | Casos falso |
| --- | --- | --- | --- |
| `validarObligatorio` | `valor == null \|\| valor.isBlank()` | CP-CU12-02, 05 (A=true); CP-CU12-03, 04 (A=false, B=true) | CP-CU12-01 |
| `crear` | prueba inexistente | CP-CU12-06 | CP-CU12-01 |
| `validarAutorizacionCreacion` | `citaId == null` | CP-CU12-08 | CP-CU12-01 |
| `validarAutorizacionCreacion` | cita no encontrada | CP-CU12-12 | CP-CU12-01 |
| `validarAutorizacionCreacion` | `estado != REALIZADA \|\| médico distinto \|\| paciente distinto \|\| tipo distinto` | CP-CU12-09 (A); 07 (B); 10 (C); 11 (D) | CP-CU12-01 |
| `consultar` | `!esPacientePropietario && !esMedicoAutor` | CP-CU12-16, 17 | CP-CU12-01, 41 |
| `adjuntarImagen` | longitud 0 o > 5 MiB | CP-CU12-26, 28 | CP-CU12-27 |
| `validarTipoYContenido` | `!png && !jpeg` | CP-CU12-22, 29 | CP-CU12-20, 24 |
| `adjuntarImagen` | médico distinto del autor | CP-CU12-23 | CP-CU12-20 |
| `RepositorioInformesPruebaMemoria.adjuntarImagen` | informe ya con imagen | CP-CU12-21, 50 | CP-CU12-20 |
| `InformesPruebaHttpHandler.procesar` | query presente | CP-CU12-53 | CP-CU12-40 |
| `buscarRuta` | ruta desconocida | CP-CU12-48 | CP-CU12-40 a 46 |
| `exigirMedico` / `exigirPaciente` / `exigirPacienteOMedico` | rol no adecuado | CP-CU12-34, 35, 36, 37 | CP-CU12-40, 41, 43 |
| `leerCuerpo` | tamaño > 7 MiB | CP-CU12-54 | CP-CU12-44 |
 
### 5.2. Cortocircuito y MC/DC
 
La condición de autorización de creación es una disyunción de cuatro condiciones. Con la cita y la prueba base válidas:
 
- CP-CU12-09: A=true (cita no realizada); el resto no se evalúa.
- CP-CU12-07: A=false, B=true (médico no asignado).
- CP-CU12-10: A=false, B=false, C=true (paciente incoherente).
- CP-CU12-11: A=false, B=false, C=false, D=true (tipo incoherente).
- CP-CU12-01: todas false.
 
Este conjunto demuestra la independencia de cada condición. CP-CU12-11 queda cubierto por `CU12InformesPruebaParametrizadaTest.crearInforme`.
 
`validarTipoYContenido` combina tipo declarado y firma binaria: CP-CU12-20 (PNG válido), CP-CU12-24 (JPEG válido), CP-CU12-22 (tipo PNG con firma incorrecta) y CP-CU12-29 (tipo no admitido).
 
## 6. Trazabilidad JUnit
 
| Casos | Clase y método JUnit | Modalidad | Aserciones verificadas y alcance |
| --- | --- | --- | --- |
| CP-CU12-01, CP-CU12-15 | `ServicioInformesPruebaTest.creaInformeVinculadoALaPruebaYLoExponeAlPacienteYMedicoAutor` | Individual | Paciente, médico, fecha y visibilidad por ambos actores. |
| CP-CU12-03, CP-CU12-06 | `ServicioInformesPruebaTest.validaPruebaYCamposObligatoriosAlCrear` | Agrupada | Excepciones y ausencia de informes. |
| CP-CU12-07 | `ServicioInformesPruebaTest.rechazaAlMedicoNoAsignadoSinGuardarInforme` | Individual | Excepción y listas vacías. |
| CP-CU12-08 | `ServicioInformesPruebaTest.rechazaPruebaSinCitaVinculadaSinGuardarInforme` | Individual | Excepción y lista vacía. |
| CP-CU12-09, CP-CU12-10 | `ServicioInformesPruebaTest.rechazaCitaNoRealizadaOIncoherenteSinGuardarInforme` | Agrupada | Excepción y listas vacías. |
| CP-CU12-16, CP-CU12-17 | `ServicioInformesPruebaTest.ocultaInformeDePacientesYMedicosNoRelacionados` | Agrupada | `NoSuchElementException`. |
| CP-CU12-20, CP-CU12-21 | `ServicioInformesPruebaTest.adjuntaUnaImagenPngYDevuelveCopiasDefensivas` | Agrupada | Tipo, bytes, copia defensiva y rechazo de segunda imagen. |
| CP-CU12-22, CP-CU12-23 | `ServicioInformesPruebaTest.rechazaImagenInvalidaOAdjuntaPorMedicoAjeno` | Agrupada | Excepciones e informe sin imagen. |
| CP-CU12-33, CP-CU12-34, CP-CU12-47, CP-CU12-48, CP-CU12-49 | `InformesPruebaHttpHandlerTest.exigeAutenticacionRolesYFormatoValido` | Agrupada | Códigos HTTP; no comprueba los códigos JSON. |
| CP-CU12-34 | `InformesPruebaHttpHandlerTest.registraElRechazoCuandoUnPacienteIntentaCrearUnInforme` | Individual | 403 y registro de auditoría completo. |
| CP-CU12-35 | `InformesPruebaHttpHandlerTest.registraElRechazoCuandoUnUsuarioSinRolConsultaLosInformes` | Individual | 403 y auditoría `ROL_PACIENTE_REQUERIDO`. |
| CP-CU12-36 | `InformesPruebaHttpHandlerTest.registraElRechazoAlConsultarElDetalleSinRolClinico` | Individual | 403 y auditoría `ROL_PACIENTE_O_MEDICO_REQUERIDO`. |
| CP-CU12-40, CP-CU12-41, CP-CU12-42, CP-CU12-43 | `InformesPruebaHttpHandlerTest.creaInformeYPermiteConsultarloSoloAlPacientePropietarioOMedicoAutor` | Agrupada | 201, 200 y 404 según actor. |
| CP-CU12-42 | `InformesPruebaHttpHandlerTest.registraElIntentoDeConsultarUnInformeAjenoSinRevelarSuExistencia` | Individual | 404 y auditoría del rechazo. |
| CP-CU12-43 | `InformesPruebaHttpHandlerTest.registraEnAuditoriaLaConsultaDeInformesDelPaciente` | Individual | 200 y auditoría de la consulta. |
| CP-CU12-44, CP-CU12-45 | `InformesPruebaHttpHandlerTest.permiteAdjuntarYConsultarImagenConAccesoAutorizado` | Agrupada | 200, `Content-Type`, longitud y 404 ajeno. |
| CP-CU12-45 | `InformesPruebaHttpHandlerTest.registraElIntentoDeConsultarUnaImagenAjena` | Individual | 404 y auditoría `NO_ENCONTRADA_O_NO_AUTORIZADA`. |
| CP-CU12-46 | `InformesPruebaHttpHandlerTest.registraElIntentoDeAdjuntarImagenAUnInformeInexistente` | Individual | 404 y auditoría completa. |
| CP-CU12-56 | `ClienteInformesPruebaHttpTest.creaInformeConJsonSeguroYConsultaSusRutas` | Agrupada | Método, ruta y escape JSON. |
| CP-CU12-57 | `ClienteInformesPruebaHttpTest.adjuntaImagenCodificadaYPuedeDescargarla` | Agrupada | Ruta codificada, Base64 y bytes. |
| CP-CU12-58 | `ClienteInformesPruebaHttpTest.rechazaCamposInvalidosAntesDeEnviarPeticion` | Agrupada | Excepción y ausencia de petición. |
| CP-CU12-59 | `AutenticacionInformesRealizacionIntegracionTest.medicoCreaInformeYSoloPacientePropietarioOMedicoAutorPuedeConsultarOModificarlo` | Integración | Matriz de acceso completa con sesiones reales. |
| CP-CU12-60 | `AutenticacionInformesRealizacionIntegracionTest.medicoNoAsignadoRecibe403YNoModificaInformesNiHistorial` | Integración | 403, `PROHIBIDO`, listas vacías e historial intacto. |
| CP-CU12-61 | `AutenticacionInformesRealizacionIntegracionTest.deniegaInformeCuandoNoPuedeAcreditarseLaCitaDeLaPrueba` | Integración | 403 y listado vacío. |
| CP-CU12-62 | `AutenticacionInformesRealizacionIntegracionTest.rechazaTokensInexistentesExpiradosYCerradosEnCu11YCu12` | Integración | 401. El nombre conserva la numeración anterior a D-034. |
| CP-CU12-63 | `AutenticacionInformesRealizacionIntegracionTest.rechazaCon403OperacionesQueExigenRolMedico` | Integración | 403. |
| CP-CU12-64 | `AplicacionServidorE2EIntegracionTest.medicoCompletaCu08ACu12YLosRepositoriosCompartidosPropaganLosResultados` | Integración | 201 y contenido visible para el paciente. |
| CP-CU12-01 a CP-CU12-12 | `CU12InformesPruebaParametrizadaTest.crearInforme` | Parametrizada (`@CsvSource`) | Creación correcta (paciente, médico, fecha fija, sin imagen y visible para ambos actores) y, en cada caso inválido con el resto válido, la excepción esperada (`IllegalArgumentException`, `NoSuchElementException` o `InformePruebaNoPermitidoException`) sin informes guardados. Incluye médico no asignado, cita pendiente, paciente incoherente, tipo distinto y cita inexistente. |
| CP-CU12-13 a CP-CU12-19, CP-CU12-41 (nivel servicio) | `CU12InformesPruebaParametrizadaTest.consultarInformes` | Parametrizada (`@CsvSource`) | Listado vacío, orden descendente por fecha, listado del médico autor, detalle por paciente propietario y médico autor, `NoSuchElementException` para paciente o médico ajeno e informe inexistente, y `IllegalArgumentException` con `pacienteId` vacío. |
| CP-CU12-20 a CP-CU12-25, CP-CU12-27 a CP-CU12-29 | `CU12InformesPruebaParametrizadaTest.adjuntarImagen` | Parametrizada (`@CsvSource`) | Imagen PNG y JPEG adjuntadas con copia defensiva; PNG de 5 MiB exactos adjuntado; rechazo de segunda imagen (conservando la primera), firma incorrecta, Base64 mal formado, 5 MiB + 1 byte, tipo `image/gif` y médico no autor. |
| CP-CU12-30, CP-CU12-31, CP-CU12-32 | `CU12InformesPruebaParametrizadaTest.entidadInformePrueba` | Parametrizada (`@CsvSource`) | `IllegalArgumentException` con `tipoImagen` sin imagen y con cada campo obligatorio vacío; `IllegalStateException` al llamar a `conImagen` sobre un informe que ya tiene imagen. |
 
Los casos del servicio, la entidad y el repositorio (tablas 1 a 4) tienen ya evidencia parametrizada en `CU12InformesPruebaParametrizadaTest`, salvo CP-CU12-26.
 
**Casos sin evidencia automatizada (pendientes de implementar):**
 
- CP-CU12-37, 39 y 50 a 55, de la capa HTTP. Se recomienda añadirlos en una clase parametrizada del handler (`InformesPruebaHttpHandler`) con servidor HTTP temporal, `@ParameterizedTest` y `@CsvSource`, como en `InformesPruebaHttpHandlerTest`.
- CP-CU12-26 (imagen de 0 bytes): no se puede ejercitar tal como está diseñado. Una cadena Base64 vacía o en blanco se rechaza antes de decodificar, en `validarObligatorio`, y ninguna otra entrada Base64 válida decodifica a 0 bytes. La rama `imagen.length == 0` de `adjuntarImagen` no es alcanzable; conviene revisar el diseño o el código.
 
## 7. Dependencias y posibles defectos
 
- **CU13:** proporciona la prueba y deja la cita `REALIZADA`. Sin CU13 no se puede crear un informe válido.
- **CU04:** el historial no cambia al crear un informe (CP-CU12-60).
- **CU25:** auditoría de operaciones y rechazos.
 
Posibles defectos separados:
 
1. Se pueden crear varios informes para la misma prueba; no está definido si es correcto.
2. No hay edición ni borrado de informes, ni de la imagen adjunta.
3. El orden de los listados no tiene desempate cuando dos informes comparten fecha.
4. Las imágenes se guardan en memoria; un volumen alto puede agotar la memoria del servidor.
 
## 8. Ejecución
 
- Comando: `mvn -B -pl servidor test`.
- Fecha y entorno: 11/12/2026, en local, con Maven 3.9.9 y Java 21 (`release 21`).
- Resultado del servidor: `BUILD SUCCESS`. La clase nueva `CU12InformesPruebaParametrizadaTest` ejecuta 38 pruebas sin fallos.
- Cliente: **no ejecutado** en esta pasada. `mvn -B clean verify` se detuvo en local sin terminar en `CU08ClientePrescripcionesParametrizadaTest` (módulo cliente), que no pertenece a CU12, por lo que no hay cifras del cliente.
 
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
 
- `servidor/.../servicio/CU12InformesPruebaParametrizadaTest.java`
- `servidor/.../servicio/ServicioInformesPruebaTest.java`
- `servidor/.../api/InformesPruebaHttpHandlerTest.java`
- `servidor/.../api/AutenticacionInformesRealizacionIntegracionTest.java`
- `cliente/.../cu12/ClienteInformesPruebaHttpTest.java`
- `cliente/.../AplicacionServidorE2EIntegracionTest.java`
 
