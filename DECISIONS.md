# Registro de decisiones

## D-001 · Agente para implementar
- **Fecha:** 13/10 · It. 0 · Acta: 13/10
- ...
## D-002 · Estructura Maven multimódulo
- **Fecha:** 19/10 · It. 0 · Acta: 19/10 · Issue: #12
- **Contexto:** hay dos aplicaciones, servidor y cliente, en un mismo repositorio.
- **Decisión:** pom padre `radiodiagnostico` con dos módulos: `servidor` y `cliente`.
- **Alternativas:** dos repositorios; un solo módulo.
- **Motivo:** un `mvn verify` construye todo y las versiones se fijan una vez en el padre.
- **Consecuencias:** cada módulo con su versión; al cambiar la del padre, actualizar `<parent>`.

## D-003 · Implementación de casos de uso CU02-CU09
- **Fecha:** 22/11/2026
- **Contexto:** hay que implementar funcionalidades para pacientes y médicos en el sistema.
- **Decisión:** desarrollar de forma independiente:
  - CU02: gestión de citas
  - CU03: notificaciones
  - CU04: historial de pruebas
  - CU05: incidencias
  - CU06: encuestas de satisfacción
  - CU07: consulta de seguimientos
  - CU08: prescripción de pruebas
  - CU09: prescripción de seguimientos periódicos
- **Alternativas:** implementar todas las funcionalidades conjuntamente.
- **Motivo:** facilitar el trabajo en equipo, las pruebas y la revisión del código.
- **Consecuencias en el momento de la decisión:** cada caso de uso dispone de sus propias clases y pruebas. En aquel estado, CU02-CU05 estaban integrados en `develop` y CU06-CU09 tenían pull requests abiertas.
- **Actualización de estado:** en la rama de integración descrita por esta documentación, CU01 está integrado con CU02–CU12. Las pull requests mencionadas arriba son un dato histórico, no el estado actual de integración.

## D-004 · Organización de paquetes
- **Fecha:** 22/11/2026
- **Contexto:** el proyecto necesita una estructura clara que facilite el mantenimiento.
- **Decisión:** organizar el servidor en los paquetes `dominio`, `persistencia`, `servicio` y `api`. Separar los clientes HTTP en paquetes específicos para cada caso de uso.
- **Alternativas:** colocar todas las clases en un único paquete.
- **Motivo:** separar las responsabilidades y evitar dependencias innecesarias.
- **Consecuencias:** código más organizado, reutilizable y fácil de probar.

## D-005 · Persistencia mediante repositorios
- **Fecha:** 22/11/2026
- **Contexto:** es necesario guardar y consultar información de los distintos casos de uso.
- **Decisión:** utilizar interfaces de repositorio con implementaciones en memoria.
- **Alternativas:** conectar directamente una base de datos.
- **Motivo:** simplificar el desarrollo inicial y permitir pruebas independientes.
- **Consecuencias:** los datos se pueden gestionar durante la ejecución, pero queda pendiente incorporar persistencia definitiva.

## D-006 · Autenticación y autorización
- **Fecha:** 22/11/2026
- **Contexto:** pacientes y médicos deben acceder únicamente a la información autorizada.
- **Decisión:** utilizar interfaces de autorización inyectables y comprobar los roles y la identidad de cada usuario.
- **Alternativas:** implementar autenticación independiente en cada caso de uso.
- **Motivo:** evitar duplicar funcionalidades y facilitar la integración con el CU01.
- **Consecuencias en el momento de la decisión:** se podían probar los permisos de acceso, pero quedaba pendiente conectar los módulos con la autenticación real.
- **Actualización de estado:** los handlers CU02–CU12 comparten el servicio y el repositorio de sesiones de CU01. La autorización obtiene el rol y el usuario de la sesión y aplica las asociaciones clínicas y permisos de cada operación.

## D-007 · Separación de prescripciones y citas
- **Fecha:** 22/11/2026
- **Contexto:** una prueba prescrita, una prueba realizada y una cita son conceptos distintos.
- **Decisión:** separar las prescripciones diagnósticas del CU08 y los seguimientos periódicos del CU09 de la gestión de citas.
- **Alternativas:** utilizar una única entidad para prescripciones, pruebas y citas.
- **Motivo:** evitar mezclar responsabilidades médicas y administrativas.
- **Consecuencias:** el CU09 genera necesidades de nuevas citas sin asignar directamente una fecha, sala o profesional. La integración disponible no crea automáticamente citas ni registros CU07; la asignación y programación posterior siguen fuera del alcance implementado.

## D-008 · Pruebas y control de versiones
- **Fecha:** 22/11/2026
- **Contexto:** varios integrantes desarrollan funcionalidades en un mismo repositorio.
- **Decisión:** utilizar Java 21, Maven y JUnit para verificar el código con `mvn clean verify`. Trabajar en ramas `feature` y utilizar pull requests y GitHub Actions.
- **Alternativas:** realizar pruebas manuales y fusionar directamente los cambios.
- **Motivo:** detectar errores antes de integrar el código y facilitar su revisión.
- **Consecuencias en el momento de la decisión:** los casos de uso tenían pruebas automatizadas, se corrigió un test no determinista en CU06 y quedaban pendientes las pruebas conjuntas después de integrar las ramas.
- **Actualización de estado:** el estado documentado registra 298 pruebas superadas (249 de servidor y 49 de cliente), verificaciones JaCoCo correctas y pruebas de integración HTTP/E2E de los flujos principales. No se afirma cobertura exhaustiva ni se publica aquí un porcentaje.

## D-009 · Consulta de disponibilidad de agendas médicas
- **Fecha:** 22/11/2026
- **Contexto:** el servicio debe permitir consultar la disponibilidad de las agendas diarias de trabajo de los médicos para organizar pruebas radiológicas e imagen médica.
- **Decisión:** ofrecer al personal médico una consulta de disponibilidad por tipo de prueba, delimitada por un intervalo de un único día y con la duración de cada hueco indicada en la consulta. La identidad del médico se obtiene de la sesión autenticada. Las citas activas asociadas a ese médico ocupan huecos; las canceladas no.
- **Alternativas:** consultar agendas de pacientes o recursos técnicos; guardar turnos y duraciones como configuración previa de cada agenda.
- **Motivo:** habilitar una primera consulta respetando el modelo de citas existente y restringir la operación al personal médico.
- **Consecuencias:** las citas deben estar asociadas a un médico para afectar a su disponibilidad. Las citas antiguas sin esa asociación no se atribuyen a ninguna agenda. Queda pendiente persistir horarios de trabajo y duraciones específicas por tipo de prueba.

## D-010 · Informes de pruebas e imágenes adjuntas
- **Fecha:** 22/11/2026
- **Contexto:** el CDU11 requiere crear y consultar informes de pruebas diagnósticas e incorporar opcionalmente una imagen.
- **Decisión:** vincular cada informe a una prueba realizada y guardar hallazgos, conclusión y fecha de creación asignada por el servidor. Solo el médico asignado a la cita realizada vinculada a la prueba puede crear el informe y adjuntar una imagen; el paciente propietario y el médico autor pueden consultarlo. La autorización se rechaza si no puede verificarse la relación entre prueba, cita, médico y paciente.
- **Alternativas:** permitir consulta a cualquier usuario médico o almacenar referencias externas a las imágenes.
- **Motivo:** mantener el informe asociado al historial de la prueba y limitar la exposición de información clínica a las identidades relacionadas.
- **Consecuencias:** en esta versión se admiten imágenes PNG o JPEG de hasta 5 MiB en memoria; los datos se pierden al reiniciar. Quedan pendientes la persistencia duradera y formatos de imagen médica como DICOM.

## D-011 · Registrar realización o incidencia de una prueba
- **Fecha:** 22/11/2026
- **Contexto:** es necesario registrar el resultado de las pruebas programadas y dejar constancia cuando no pueden completarse.
- **Decisión:** el médico asignado a la cita registra la prueba realizada o una incidencia de realización. La realización actualiza el estado de la cita y crea una entrada en el historial del paciente; la incidencia se registra en el CU05 y mantiene la cita sin marcar como realizada.
- **Alternativas:** permitir registrar resultados a cualquier médico; guardar las incidencias en un módulo separado del CU05.
- **Motivo:** vincular el registro clínico a la cita y reutilizar el seguimiento de incidencias ya disponible, evitando duplicar su gestión.
- **Consecuencias:** las citas canceladas o asignadas a otro médico no admiten registro de resultado. No se puede registrar dos veces una realización para la misma cita. Los datos se almacenan en memoria y la sesión médica se valida mediante el autorizador inyectado.

## D-012 · Integración del servidor y demostración local
- **Fecha:** 24/11/2026
- **Contexto:** presentar conjuntamente CU01–CU12 y permitir comprobar sus flujos con datos controlados, sin cambiar el comportamiento de las pruebas automatizadas ni incorporar servicios externos.
- **Decisión:** conservar una única fábrica y cableado de servicios/repositorios; ofrecer la carga de fixtures ficticias como opción explícita `--demo`. La fábrica habitual no carga esas fixtures. El servidor de demostración enlaza a `127.0.0.1`; el SSO simulado solo se habilita en modo demo. Los cuerpos de login y SSO están limitados a 16 KiB y responden `413` si superan el límite.
- **Alternativas:** duplicar la configuración para demo, precargar fixtures en toda ejecución o habilitar el proveedor SSO simulado en el modo normal.
- **Motivo:** hacer reproducibles los flujos de presentación y conservar el aislamiento de las pruebas con datos propios, reduciendo la exposición accidental del servidor.
- **Consecuencias y límites:** la sesión se comparte entre casos de uso y los repositorios relacionados enlazan citas, historial e incidencias. Los datos siguen siendo volátiles, las identidades y cuentas son ficticias, el transporte no usa TLS y la configuración es académica, no clínica. La cobertura de las operaciones no es exhaustiva.


## D-013 · Gestión de lista de espera (CU18)
- **Fecha:** 25/11/2026 · **Responsable:** Ernesto
- **Contexto:** gestionar la lista de espera y asignar citas desde admisión.
- **Decisión:** implementar servidor y cliente HTTP con repositorios en memoria y autenticación común, restringiendo el acceso al rol ADMISION. Ordenar las entradas por prioridad y antigüedad, evitar duplicados pendientes y comprobar solapamientos mediante la duración de las citas.
- **Alternativas:** persistencia en base de datos y asignación automática de huecos.
- **Motivo:** mantener la arquitectura existente y desarrollar un primer incremento verificable.
- **Validación:** `mvn -B clean verify`: 345 pruebas superadas, 47 nuevas y comprobaciones JaCoCo correctas.
- **Limitaciones:** almacenamiento temporal, sin interfaz gráfica ni validación contra horarios configurados. Admisión indica el intervalo. La comprobación de solapamientos se aplica a `reservar`, no al método general `guardar`.

### Uso de IA
Se utilizó ChatGPT como apoyo al desarrollo y las pruebas.
Prompt resumido de la conversación:

“Implementa el CU18 en Java 21 siguiendo la arquitectura
cliente-servidor existente. Permite gestionar la lista por
prioridad y antigüedad, asignar citas sin solapamientos y
reutilizar la autenticación común. Incluye validaciones,
pruebas de concurrencia e integración y verifica el proyecto
con Maven.”


## D-024 · Gestión de roles y permisos (CU24)
- **Fecha:** 29/11/2026 · **Responsable:** Ainhoa
- **Contexto:** el administrador del sistema necesita gestionar los roles, los permisos asociados y el rol de cada usuario.
- **Decisión:** permitir la creación, consulta, modificación y eliminación de roles, la asignación de permisos de un catálogo definido por el sistema y la asignación de un único rol a cada usuario. La autorización se basa en permisos dinámicos: `GESTIONAR_ROLES` permite gestionar roles y `ASIGNAR_ROL_A_USUARIO` permite asignarlos. El rol inicial `ADMINISTRADOR` dispone de ambos permisos; cualquier rol al que se asignen estos permisos podrá realizar las operaciones correspondientes. No se podrá eliminar un rol mientras tenga usuarios asignados; estos deberán reasignarse primero. Los cambios de asignación o permisos invalidarán las sesiones de los usuarios afectados. No se podrá dejar el sistema sin ningún usuario activo con `GESTIONAR_ROLES`. La implementación inicial reutiliza la autorización común y los repositorios en memoria existentes.
| Permiso | PACIENTE | MEDICO | ADMISION | ADMINISTRADOR |
|---|---|---|---|---|
| `citas.consultar` | sí | no | no | no |
| `historial.consultar` | sí | no | no | no |
| `pruebas.prescribir` | no | sí | no | no |
| `lista_espera.gestionar` | no | no | sí | no |
| `roles.gestionar` | no | no | no | sí |
| `usuarios.asignar_rol` | no | no | no | sí |
- **Alternativas:** conservar los roles fijos en un `enum`; permitir varios roles por usuario; eliminar roles aunque tengan usuarios asignados; permitir que los administradores definan permisos arbitrarios.
- **Motivo:** permitir administrar el acceso desde el sistema sin duplicar la autorización, mantener el modelo de un rol por usuario y evitar dejar el sistema sin una persona autorizada para gestionar roles.
- **Validación:** se han añadido pruebas de servicio, del manejador HTTP, del cliente HTTP y de integración extremo a extremo para las operaciones, los permisos y la invalidación de sesiones. La usuaria confirmó `BUILD SUCCESS` para `mvn -B clean verify` el 30/11/2026.
- **Limitaciones:** los datos se conservarán en memoria y se perderán al reiniciar. El catálogo de permisos será definido por el sistema; esta versión no permitirá crear permisos arbitrarios ni asignar varios roles a un usuario.

### Uso de IA
Se utilizó Copilot como apoyo para concretar el alcance y planificar la implementación del CU24.
Prompt resumido de la conversación:

“Ayúdame a concretar e implementar el CU24 de gestión de roles y permisos, incluyendo la asignación de permisos a roles y de un único rol a cada usuario, siguiendo la arquitectura existente y documentando las decisiones y validaciones.”

## D-025 · Auditoría de actividades y accesos (CU25)
- **Contexto:** el sistema debe registrar actividades relevantes y accesos a datos clínicos, y permitir su consulta por el administrador.
- **Decisión:** reutilizar el registro y repositorio de auditoría existentes. Registrar fecha y hora, usuario, operación, tipo e identificador del recurso, resultado y motivo del rechazo cuando corresponda. Incluir accesos y operaciones sobre datos clínicos, inicios y cierres de sesión, y cambios relevantes de configuración, como la gestión de roles. Permitir que el administrador consulte los registros mediante una operación protegida con un permiso específico de auditoría.
- **Privacidad:** no guardar cuerpos de peticiones, contenido clínico, contraseñas ni tokens.
- **Persistencia y límites:** almacenamiento en memoria; los registros se pierden al reiniciar el servidor.
- **Motivo:** poder investigar quién accedió o intentó acceder a un recurso y qué operación realizó, evitando guardar información clínica innecesaria.
- **Validación:** la usuaria confirmó `BUILD SUCCESS` para `mvn -pl servidor -am test` el 01/12/2026 tras instrumentar los accesos clínicos, la autenticación, la gestión de roles y la consulta de auditoría.

 ## D-026 · Concreción del plan de gestión de la calidad

- **Fecha:** 04/12/2026.
- **Iteración:** IT7 — Construcción.
- **Issue:** #49.
- **Contexto:** el Trabajo Teórico 1 establece ocho características de calidad basadas en la ISO/IEC 25010. Tras las observaciones de la profesora, se identifica la necesidad de concretar las características prioritarias, sus requisitos medibles, los mecanismos objetivos de verificación y su impacto en la planificación.

- **Decisión:** priorizar las siguientes características y subcaracterísticas de calidad:

  - Seguridad — Confidencialidad.
  - Fiabilidad — Tolerancia a fallos.
  - Mantenibilidad — Testabilidad.

  Se definen los siguientes requisitos no funcionales de calidad:

  - RNF-CAL-01: el 100 % de las operaciones protegidas debe validar los permisos correspondientes.
  - RNF-CAL-02: el 100 % de los cuatro escenarios de fallo de comunicación y recuperación definidos en el plan debe resolverse correctamente.
  - RNF-CAL-03: alcanzar una cobertura de líneas mínima del 75 % por módulo, con cero fallos y errores en las pruebas automatizadas.

- **Alternativas:** mantener las ocho características con una descripción general o seleccionar características prioritarias con requisitos específicos, medibles y verificables.

- **Motivo:** concentrar los esfuerzos en aspectos relevantes para un sistema sanitario, facilitar la comprobación objetiva de los requisitos y aprovechar las herramientas de calidad existentes en el proyecto.

- **Herramientas:** JUnit 6, Maven Surefire, JaCoCo, Maven Site y GitHub Actions. Se complementan mediante la revisión por pares y el seguimiento de tareas en GitHub Issues.

- **Impacto en la planificación:**
  - IT7: verificar la autorización de CU03, CU04, CU12 y CU13.
  - IT7: verificar los escenarios de fallo de comunicación y recuperación de CU03 y CU04.
  - IT7 y siguientes: comprobar la cobertura de los módulos modificados.
  - IT8: verificar la autorización de CU05 y CU06.
  - IT10: realizar la verificación global de los requisitos de calidad, las pruebas de regresión y los informes definitivos.

- **Consecuencias:** actualización de la página de Gestión de la calidad de la Wiki, incorporación de tareas de verificación a la planificación y publicación de los resultados en la página de Informes de pruebas.

- **Estado:** actualización documental realizada. Pendiente de ratificación por el equipo, incorporación de las tareas a la planificación y ejecución de las comprobaciones correspondientes.

- **Evidencias:**
  - Issue #49.
  - Trabajo Teórico 1, apartado de Gestión de la calidad.
  - Observaciones de la profesora.
  - [Página de Gestión de la calidad](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/wiki/Gesti%C3%B3n-de-la-calidad).
  - [Configuración Maven y JaCoCo](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/blob/develop/pom.xml).

### Uso de IA

Se ha utilizado ChatGPT como apoyo para revisar el apartado de calidad del Trabajo Teórico 1, interpretar las indicaciones de la profesora, definir requisitos medibles y redactar la actualización de la Wiki y el registro de esta decisión.

El responsable de la tarea ha revisado el contenido, actualizado la Wiki y comprobado su correcta visualización.

La utilización de IA no sustituye la aprobación de las decisiones por parte del equipo ni la ejecución de las pruebas necesarias para verificar los requisitos de calidad. 

## D-027 · Replanificación hasta el 14/12 y política de versiones y releases

- **Fecha:** 08/12/2026.
- **Iteración:** cierre de IT2 y planificación de IT3 a IT10.
- **Contexto:** la profesora indicó que no se estaba siguiendo el PUD (se integraron casos de uso de IT5 a IT8 antes que los de IT1 a IT4), que faltaba replanificar con fechas, fin real, versión y horas, que la versión de los módulos debía subir en cada iteración y que, tras la release v0.1.0, develop debía pasar a 0.2.0-SNAPSHOT mediante una rama `chore/`.

- **Decisión 1 · Orden y fechas.** Los casos de uso pendientes se integran en el orden de iteraciones del plan. Las fechas previstas originales se conservan como histórico; las nuevas son:

  | Iteración | Casos de uso pendientes | Fin previsto (nuevo) | Versión al cerrar (cliente y servidor) | Release |
  | --- | --- | --- | --- | --- |
  | IT2 | CU15, CU20 | 07/12 (fin real 08/12) | 1.2.0 | — |
  | IT3 | CU22, CU23, CU17 | 09/12 | 1.3.0 | — |
  | IT4 | CU16 | 09/12 | 1.4.0 | — |
  | IT5 | CU10, CU21 | 10/12 | 1.5.0 | — |
  | IT6 | CU26 | 10/12 | 1.6.0 | v0.2.0 |
  | IT9 | CU14, CU19, CU27 | 11/12 | 1.7.0 | — |
  | IT10 | Pruebas, correcciones y documentación | 14/12 | 1.7.x | v1.0.0 |

  Los casos de uso ya integrados fuera de orden (CU01–CU09, CU11–CU13, CU18, CU24 y CU25) se documentan con su fecha real de integración, sin modificarla.

- **Decisión 2 · Versión de los módulos.** Cliente y servidor se versionan juntos y con el mismo número, porque se integran y prueban como un único incremento. El PR que cierra cada iteración sube el número intermedio (1.2.0 → 1.3.0). Las correcciones posteriores suben el último número (1.3.0 → 1.3.1). Las iteraciones anteriores a la release v0.1.0 no incrementaron la versión y quedan registradas con su versión real, 1.0.0-SNAPSHOT.

- **Decisión 3 · Releases.** Solo se publican releases en `main` en los hitos de entrega: v0.1.0 (04/12, línea base), v0.2.0 (10/12, funcionalidades integradas) y v1.0.0 (14/12, entrega). Cada release sigue el procedimiento indicado por la profesora: rama `release/X.Y.Z`, PR a `main`, etiqueta `vX.Y.Z`, Release en GitHub, PR de vuelta a `develop` y rama `chore/version-<siguiente>-SNAPSHOT` con su PR.

- **Decisión 4 · Pruebas por caso de uso.** Los casos de uso pendientes no se consideran terminados sin su diseño de pruebas y sus pruebas parametrizadas (D-028). Los ya integrados se documentan a posteriori, en paralelo, por su responsable.

#### Aclaración retrospectiva sobre las releases por fases (15/12/2026)

- La release [v0.1.0](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/releases/tag/v0.1.0), publicada el 04/12/2026, constituyó la línea base de las funcionalidades integradas hasta esa fecha. Se publicó antes del cierre completo de la fase de Elaboración, cuya IT4 terminó el 09/12/2026.
- La release [v0.2.0](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/releases/tag/v0.2.0), publicada el 11/12/2026, se realizó después del cierre de IT6 y antes de completar la fase de Construcción.
- La release final [v1.0.0](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/releases/tag/v1.0.0), publicada el 13/12/2026, se realizó durante la fase de Transición, después de completar IT9 y las actividades de regularización.
- Estas desviaciones respecto de la planificación original del Proceso Unificado de Desarrollo se produjeron por el desarrollo de casos de uso fuera del orden inicialmente planificado y por la posterior replanificación del proyecto.
- Antes de la primera release, el proyecto raíz estaba en `0.1.0-SNAPSHOT` y los módulos cliente y servidor en `1.0.0-SNAPSHOT`; en la release v0.1.0, el proyecto raíz pasó a `0.1.0` y los módulos cliente y servidor a `1.1.0`. Son versiones distintas: `0.1.0-SNAPSHOT` identifica el proyecto raíz anterior a la primera release, `1.0.0-SNAPSHOT` identifica los módulos previos a ella y `1.1.0` identifica los módulos publicados con la línea base v0.1.0.
- Las fechas, versiones y etiquetas históricas reales se conservan sin modificar retrospectivamente el historial. Las fechas y hitos previstos inicialmente en las decisiones anteriores se mantienen como registro de la planificación original.
- Evidencias: PR [#53](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/53), PR [#128](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/128), PR [#148](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/148), PR [#149](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/149).

- **Alternativas:** publicar una release por cada iteración o versionar cliente y servidor por separado.
- **Motivo:** cumplir las indicaciones de la profesora (releases solo en hitos, versión del módulo por iteración), mantener la trazabilidad entre iteración, versión y PR, y reducir el trabajo de integración en el tiempo disponible.
- **Consecuencias:** actualización de la tabla de iteraciones de la página Planificación de la wiki (inicio, fin previsto, fin real, versión, release y horas reales), de la guía de versionado del equipo y de los títulos de los issues con la versión correspondiente.
- **Evidencias:** releases [v0.1.0](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/releases/tag/v0.1.0), [v0.2.0](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/releases/tag/v0.2.0) y [v1.0.0](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/releases/tag/v1.0.0); PR #59 (cierre de IT2, versión 1.2.0); PR #87 (develop a 0.2.0-SNAPSHOT); PR [#53](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/53), PR [#128](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/128), PR [#148](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/148) y PR [#149](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/149); acta de la reunión correspondiente.

### Uso de IA
Se utilizó Claude para analizar las indicaciones de la profesora y el estado del repositorio y para proponer la replanificación y la política de versiones. El equipo revisó y aprobó el contenido; la decisión no sustituye la aprobación del equipo.

## D-028 · Definición del plan y estrategia de pruebas

- **Fecha:** 04/12/2026.
- **Iteración:** IT7 — Construcción.
- **Issue:** #52.
- **Contexto:** el proyecto dispone de pruebas automatizadas, pero necesita una estrategia común conforme a las indicaciones de la profesora.
- **Decisión:** establecer un procedimiento común de diseño, implementación, ejecución y documentación de pruebas basado en:
  - Clases de equivalencia.
  - Análisis de valores límite.
  - Conjetura de errores.
  - Each Use, Pairwise y todas las combinaciones.
  - Cobertura de decisiones, condiciones y MC/DC.
  - Tablas de casos de prueba.
  - Pruebas automatizadas con JUnit 6.
  - Informes Surefire y JaCoCo.
- **Alternativas:** mantener las pruebas existentes sin una estrategia común o establecer un procedimiento sistemático y trazable.
- **Motivo:** verificar los requisitos, detectar defectos y establecer criterios objetivos de aceptación.
- **Criterios de aceptación:** cobertura mínima de líneas del 75 % por módulo, cero fallos y errores, trazabilidad, revisión humana y CI correcto.
- **Consecuencias:** cada responsable aplicará la estrategia a sus casos de uso. Los tests existentes se revisarán y documentarán retrospectivamente.
- **Impacto en la planificación:** aplicación prioritaria en IT7, continuación en las siguientes iteraciones y verificación global en IT10.
- **Estado:** propuesta documental pendiente de ratificación por el equipo.
- **Evidencias:**
  - Issue #52.
  - Decisión D-026.
  - Material docente T4 y S.04.02.
  - [Plan y estrategia de pruebas](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/wiki/Plan-y-estrategia-de-pruebas).

### Uso de IA

Se ha utilizado ChatGPT como apoyo para revisar las indicaciones de la profesora, analizar la configuración de pruebas y redactar la estrategia y las plantillas comunes.

El responsable ha revisado el contenido. El uso de IA no sustituye la revisión humana ni la ejecución efectiva de las pruebas.

## D-029 · Configuración del catálogo de tipos de prueba (CU20)
- **Fecha:** 08/12/2026 · **Responsable:** Javier Herreros Pinilla
- **Contexto:** el actor Administrador necesita configurar el catálogo de tipos de prueba diagnóstica y sus atributos (`RF20`/`CU20`) siguiendo la plantilla `agente.md`, integrado con la autenticación común (`CU01`) y la auditoría (`CU25`), con versionado de módulos `1.1.0 → 1.2.0` en `servidor` y `cliente` (manteniendo `0.1.0` en `pom.xml` raíz y `<parent>`) y PR independiente.
- **Decisión:** implementar `TipoPrueba` (reutilizando `PrioridadPrueba` y exigiendo consentimiento informado si requiere contraste), `RepositorioTiposPrueba` en memoria, `ServicioTiposPrueba` sincronizado frente a peticiones concurrentes, `TiposPruebaHttpHandler` (`/api/tipos-prueba`) protegido con `AutorizadorTiposPrueba.porSesion(AutenticadorSesion)` para `Rol.ADMINISTRADOR` y conectado a `ServicioAuditoria`, y `ClienteTiposPruebaHttp` (`AutoCloseable`) en `cliente.cu20`, registrado en `ServidorHTTP` y `AplicacionServidor`.
- **Alternativas:** persistencia en base de datos o autorización desacoplada sin auditoría.
- **Motivo:** respetar `agente.md` y la arquitectura existente (`D-004`, `D-005`, `D-006`, `D-025`, `D-028`) manteniendo una PR independiente por CDU.
- **Consecuencias:** incremento de versión de módulos `1.1.0 → 1.2.0` en `servidor` y `cliente` (manteniendo `0.1.0` en `pom.xml` raíz y `<parent>`); almacenamiento volátil en memoria.

### Uso de IA
Se ha utilizado un agente de IA siguiendo la plantilla `agente.md` para implementar, integrar y probar el caso de uso CU20 en una rama y PR independiente.

## D-030 · Activación obligatoria del umbral de cobertura de JaCoCo

- **Fecha:** 08/12/2026.
- **Responsable:** Fernando Gallego López.
- **Iteración:** IT7 — Construcción.
- **Issue:** #86.
- **Contexto:** la profesora solicita que el CI falle cuando no se alcance el mínimo del 75 % de cobertura de líneas por módulo.
- **Decisión:** modificar haltOnFailure de false a true en la configuración de JaCoCo del pom.xml raíz, manteniendo el umbral mínimo en 0.75 y el contador LINE.
- **Alternativas:** mantener la comprobación como advertencia o establecerla como requisito obligatorio.
- **Motivo:** garantizar el cumplimiento del requisito RNF-CAL-03 e impedir la integración de cambios que incumplan el umbral de cobertura.
- **Consecuencias:** Maven y GitHub Actions deberán fallar cuando un módulo no alcance la cobertura mínima exigida.
- **Versionado:** cambio de configuración que no modifica las versiones de los módulos.
- **Validación prevista:** ejecutar mvn -B clean verify y comprobar los resultados de ambos módulos y del CI.
- **Trazabilidad:** D-026, D-028, issue #76 e issue #86.
- - **Validación realizada:** ejecución de mvn -B clean verify el 08/12/2026 sobre la rama chore/jacoco-cobertura-obligatoria. BUILD SUCCESS, 501 pruebas superadas (428 del servidor y 73 del cliente), cero fallos, errores y pruebas omitidas. Ambos módulos superan el control obligatorio de cobertura de líneas del 75 %.
- **Estado:** implementado y verificado localmente. Pendiente de revisión, CI y fusión mediante Pull Request.

### Uso de IA

Se ha utilizado ChatGPT como apoyo para revisar la configuración existente de JaCoCo, preparar la modificación y documentar la decisión. El responsable revisará el cambio y comprobará los resultados reales de Maven.

---

## D-031 · Configuración de horarios operativos (CU22 / RF22)

- **Contexto:** Tras la línea base de `develop`, se implementa de forma aislada en su propia rama y Pull Request el caso de uso **CU22 (Configurar horarios)** para el actor **Administrador**, siguiendo la plantilla común `agente.md` y manteniendo la versión de módulos de `develop` (`1.2.0`) hasta el cierre de IT3 conforme a `D-027`.
- **Decisión:**
  1. Modelar `HorarioOperativo` y `TipoRecursoHorario` (`SALA`, `EQUIPO`, `MEDICO`) con validación de franja (`horaInicio < horaFin`) y duración de hueco en `[1, 1440]`.
  2. Proteger concurrencia mediante `ConcurrentHashMap` con copias defensivas en `RepositorioHorariosMemoria` y sincronización en `ServicioHorarios` para evitar altas o reactivaciones simultáneas con id duplicado o solapamiento horario (`409`).
  3. Integrar `RepositorioHorarios` con `ServicioAgendas` manteniendo el constructor previo y añadiendo `consultarDisponibilidadConHorarios(...)`, de modo que las agendas médicas respeten las franjas activas del médico sin romper los casos de uso existentes.
  4. Exponer `/api/horarios` restringido a `Rol.ADMINISTRADOR` vía `AutenticadorSesion`, registrando auditoría en `ServicioAuditoria` y proporcionando `ClienteHorariosHttp` respaldado por pruebas unitarias, de concurrencia, de diseño/parametrizadas, de contrato HTTP y de integración real con login.
- **Prompt utilizado:** Reimplementación de CU20, CU21 y CU22 en ramas/PR independientes según la wiki del proyecto, `agente.md` y normativa de versionado del equipo (`D-027`, con revisión responsable y verificación Maven/JaCoCo).


## D-032 · Configuración del orden de prioridades de citación (CU23)
- **Fecha:** 09/12/2026.
- **Iteración:** IT3 — Construcción.
- **Responsable:** Ainhoa.
- **Issues:** #91 (servidor) y #92 (cliente).
- **Acta:** [Acta de asignación de IT3 (08/12/2026)](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/wiki/Actas-de-reuniones)

- **Contexto:** RF23 requiere configurar políticas de citación y prioridades. El sistema ya utiliza las prioridades `URGENTE`, `PREFERENTE` y `ORDINARIA`, y actualmente su orden está fijado en el código de la lista de espera.

- **Decisión:**
  1. Mantener una única configuración global con las tres prioridades existentes; no se podrán crear ni eliminar categorías.
  2. Permitir consultar y actualizar su orden mediante `GET /api/politicas-citacion` y `PUT /api/politicas-citacion`.
  3. Inicializarla con el orden actual: `URGENTE`, `PREFERENTE`, `ORDINARIA`. La actualización debe incluir cada prioridad exactamente una vez.
  4. Aplicar el orden configurado al seleccionar la siguiente entrada de la lista de espera; mantener la antigüedad como criterio de desempate. Los cambios no alteran prioridades ya asignadas ni citas existentes.
  5. Proteger las operaciones para el rol `ADMINISTRADOR` mediante la sesión común y registrar los cambios en la auditoría de CU25.
  6. Mantener la configuración en memoria, siguiendo el patrón del proyecto.

- **Alternativas:** permitir prioridades arbitrarias o reglas distintas por tipo de prueba; se descartan en este incremento porque no están concretadas en el enunciado y requieren ampliar los flujos que usan las prioridades.
- **Consecuencias:** el cambio debe integrarse con la selección de la lista de espera de CU18; si la configuración no se conecta a esa selección, no tendrá efecto funcional. Se mantendrá el comportamiento actual por defecto.

- **Trazabilidad:** D-025, D-027, D-028, issues #91 y #92.
## D-033 · Gestión de agendas diarias (CU17)
- **Fecha:** 09/12/2026.
- **Iteración:** IT3 — Elaboración (último caso de uso de la iteración).
- **Responsable:** Ernesto Morales Mora.
- **Issues:** #94 (servidor) y #95 (cliente).
- **Acta:** [Acta de asignación de IT3 (08/12/2026)](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/wiki/Actas-de-reuniones)

- **Contexto:** RF17 requiere que Admisión gestione las agendas diarias de los médicos. Desde CU22 los horarios operativos de cada médico (franjas por día de la semana y duración de los huecos) ya se configuran en el sistema, y las citas se guardan en el repositorio común de citas. La rama `feature/CU17-agendas-diarias` (22/11) creaba agendas y huecos a mano, lo que duplicaría la configuración de CU22 y no tenía en cuenta las citas.

- **Decisión:**
  1. La agenda diaria no se crea a mano: se **genera** a partir de los horarios activos del médico para ese día de la semana (CU22), dividiendo cada franja en huecos de la duración configurada.
  2. Cada hueco tiene un estado: `OCUPADO` si tiene una cita no cancelada del médico (si la cita no tiene duración, ocupa la del hueco), `BLOQUEADO` si Admisión ha bloqueado la franja y `LIBRE` en otro caso. La cita tiene prioridad sobre el bloqueo.
  3. Admisión gestiona la agenda **bloqueando franjas** (ausencias, reuniones, averías) y **anulando bloqueos**. Una franja solo se puede bloquear si está dentro de un horario activo de ese día, la fecha es hoy o posterior, no se solapa con otro bloqueo activo y no tiene citas: las citas deben reprogramarse antes (CU16). El motivo es obligatorio (máximo 200 caracteres).
  4. API `/api/agendas/diarias` (`GET ?medicoId=&fecha=`, `POST /bloqueos`, `GET /bloqueos/{id}`, `POST /bloqueos/{id}/anulacion`), protegida para el rol `ADMISION` con la sesión común (CU01) y con auditoría de cada operación y de los accesos denegados (CU25).
  5. Cliente `ClienteAgendasDiariasHttp` en `cliente.cu17`. Bloqueos en memoria, siguiendo el patrón del proyecto.
  6. Como es el último caso de uso de IT3 (CU22 y CU23 ya integrados), el PR sube cliente y servidor de 1.2.0 a 1.3.0 (D-027).

- **Alternativas:** mantener la rama del 22/11 (agendas y huecos creados a mano) o incorporar a la agenda la edición de los horarios; se descartan porque duplican CU22. Se abandona la rama `feature/CU17-agendas-diarias` y se rehace el caso de uso sobre develop.
- **Consecuencias:** los bloqueos todavía no los tiene en cuenta la consulta de disponibilidad (CU11) ni la asignación de citas de CU02 o la lista de espera (CU18). CU16 sí se integra con los repositorios compartidos de horarios y bloqueos al asignar y reprogramar citas. Los bloqueos se pierden al reiniciar el servidor.

- **Pruebas:** diseño en `docs/pruebas/CU17-diseno-pruebas.md` (casos CP-CU17-01 a 42) y `CU17AgendasDiariasParametrizadaTest`; además, pruebas de dominio, servicio, API, cliente e integración con el servidor real.

- **Trazabilidad:** D-004, D-005, D-006, D-025, D-027, D-028, D-031, issues #94 y #95.

### Uso de IA
Se utilizó Claude para analizar el código existente de CU11, CU22 y CU23, proponer el diseño (agenda generada desde los horarios en lugar de huecos manuales), implementar el caso de uso, diseñar las pruebas y comprobar que detectan defectos introducidos a propósito. Ernesto revisó el diseño, los resultados esperados según RF17 y ejecutó `mvn -B clean verify`.

## D-034 · Gestión de citas (CU16)
- **Fecha:** 09/12/2026.
- **Iteración:** IT4 — Construcción.
- **Responsable:** Rubén Humanes de Paz
- **Issues:** #97 (servidor) y #98 (cliente)
- **Acta:** [Acta de asignación de IT3 (08/12/2026)](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/wiki/Actas-de-reuniones)

- **Contexto:** RF16 requiere que Admisión pueda asignar, reprogramar y cancelar citas. CU02 ya dispone de funciones de gestión de citas y, para evitar solapar responsabilidades o contratos incompatibles, CU16 necesita exponer su API de forma diferenciada sin modificar ni duplicar el contrato de CU02.

- **Decisión:**
  1. Exponer las operaciones de asignación, reprogramación y cancelación de CU16 bajo `/api/gestion-citas` (`POST`, `PUT /{id}/reprogramacion` y `POST /{id}/cancelacion`). Esta ruta es distinta de la API de CU02 y permite conservar ambas responsabilidades sin conflictos de endpoints ni duplicidad de reglas.
  2. Restringir las operaciones de CU16 exclusivamente al rol `ADMISION` mediante la sesión común de CU01. Otros roles recibirán `403 Forbidden`; una sesión ausente o inválida recibirá `401 Unauthorized`.
  3. Comprobar disponibilidad integrada: la asignación y reprogramación validarán que la franja esté dentro de un horario operativo activo del médico, no solape un bloqueo activo de CU17 y no solape citas no canceladas del mismo paciente o médico. En la reprogramación se excluye la cita actual de su propia búsqueda de solapamientos.
  4. Mantener la configuración de almacenamiento en memoria y reutilizar `AutenticadorSesion` (CU01) y `ServicioAuditoria` (CU25), siguiendo el patrón de los casos de uso HTTP del proyecto.

- **Alternativas:** reutilizar los endpoints o la ruta de CU02, o ampliar CU02 con el contrato de CU16; se descartan para evitar mezclas de responsabilidades y conflictos de implementación entre ambos casos de uso.
- **Consecuencias:** CU16 queda disponible como un contrato independiente para Admisión e integra los repositorios compartidos de CU22 y CU17 al asignar y reprogramar. Rechaza franjas fuera de horarios activos y franjas que solapen bloqueos activos; tampoco permite solapamientos con citas existentes del paciente o médico. Los horarios, citas y bloqueos siguen siendo datos en memoria y se pierden al reiniciar el servidor.

- **Pruebas:** diseño en `docs/pruebas/CU16-diseno-pruebas.md` (casos CP-CU16-01 a CP-CU16-60) y pruebas parametrizadas de servicio, API y cliente según el patrón de IT4.

- **Validación:** `mvn -B clean verify` ejecutado el 10/12/2026. BUILD SUCCESS. Cliente y servidor superan las pruebas automatizadas y las comprobaciones de cobertura configuradas en el proyecto.

- **Trazabilidad:** D-004, D-005, D-006, D-025, D-027, D-028, D-031, D-033.


## D-035 · CU10: estados y gestión de las solicitudes del médico

- **Fecha:** 10/12/2026.
- **Iteración:** IT5 — Construcción.
- **Responsable:** Diego Calcerrada Romero
- **Issues:** #63 (servidor) y #62 (cliente).

- **Contexto:** RF10 requiere que el médico consulte y gestione el estado de sus solicitudes. Las solicitudes de pruebas diagnósticas de CU08 solo tenían el estado `PENDIENTE` y no se podían modificar.

- **Decisión:**
  1. `EstadoSolicitudPrueba` pasa a tener `PENDIENTE`, `CITADA`, `REALIZADA` y `CANCELADA`. Transiciones permitidas: PENDIENTE → CITADA o CANCELADA; CITADA → REALIZADA o CANCELADA. REALIZADA y CANCELADA son finales.
  2. Cancelar exige un motivo; en el resto de transiciones es opcional. Se guarda el motivo del último cambio (`motivoEstado`).
  3. La regla de transición vive en el dominio (`SolicitudPruebaDiagnostica.cambiarEstado`), no en el handler.
  4. Se amplía la API de CU08 en lugar de crear otra: `GET /api/prescripciones-pruebas?estado=` y `POST /api/prescripciones-pruebas/{id}/estado` con `{"estado":…, "motivo":…}`. Respuestas: 200, 400 (datos inválidos o falta el motivo), 401, 403 (sin rol médico), 404 (inexistente o de otro médico, como en el detalle de CU08, para no revelar solicitudes ajenas) y 409 (transición no permitida).
  5. Cada cambio de estado, aceptado o rechazado, se audita como `CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA` (CU25).
  6. Cliente `ClienteSolicitudesMedicoHttp` en `cliente.cu10`.
  7. El PR sube cliente y servidor a 1.5.0 (D-027).

- **Alternativas:** un setter libre de estado (sin reglas); 403 para solicitudes ajenas (revelaría que existen); 400 para transiciones no permitidas (409 describe mejor el conflicto con el estado actual y es el código que ya usaba el handler).
- **Consecuencias:** CU16 y CU13 todavía no cambian automáticamente la solicitud a `CITADA` o `REALIZADA` al citar o realizar la prueba; el médico lo hace manualmente. Queda pendiente conectarlo.

- **Pruebas:** diseño en `docs/pruebas/CU10-diseno-pruebas.md` y `CU10SolicitudesParametrizadaTest`; además, pruebas de dominio, repositorio, API y cliente.

- **Trazabilidad:** D-027, D-028, CU08, issues #63 y #62.

### Uso de IA
Se utilizó Claude para analizar el código de CU08, proponer los estados y transiciones, implementar el caso de uso y diseñar las pruebas.
El responsable revisó que se cumplieran los requisitos especificados y que la construcción se realizara de forma clara y limpia.
mvn -B clean verify pasa correctamente todos los test y el programa se ejecuta correctamente.


## D-036 · Versiones -SNAPSHOT en develop y dependencia del cliente con el servidor

- **Fecha:** 11/12/2026.
- **Iteración:** IT5 (en curso).
- **Contexto:** la profesora revisó el repositorio el 11/12 e hizo tres observaciones. En develop, los módulos estaban en una versión sin `-SNAPSHOT` (`1.4.0`, y después `1.5.0`) aunque había trabajo en desarrollo. El cliente dependía del servidor con `${project.version}`, que es la versión del propio cliente y solo funcionaba porque ambas coincidían. La regla de versiones de la página Planificación tenía que decir lo mismo que los pom. En un segundo correo aclaró que cada módulo tiene su propia versión y que el cliente debe depender de la versión del servidor, mediante una propiedad `servidor.version` en el pom raíz o escribiendo la versión directamente. Además, el PR #105 (CU10) subió los módulos a `1.5.0` antes de cerrar la IT5, porque el CU21 (PR #60) todavía no se había integrado. Esta decisión modifica la Decisión 2 de D-027.

- **Decisión 1 · -SNAPSHOT en desarrollo.** Mientras una iteración está abierta, cliente y servidor llevan en develop la versión de esa iteración con `-SNAPSHOT`. El `-SNAPSHOT` solo se quita en el PR que cierra la iteración (`X.Y.0`) o en una release. Inmediatamente después, una rama `chore/version-X.(Y+1).0-SNAPSHOT` con su PR pasa develop a la siguiente versión en desarrollo. Los PR de cada caso de uso no modifican la versión; solo lo hace el PR que cierra la iteración.

- **Decisión 2 · Corrección de la IT5.** La `1.5.0` no se publicó en ninguna release ni etiqueta, así que los módulos vuelven a `1.5.0-SNAPSHOT`. El PR del CU21 (#60), último caso de uso de la IT5, deja los módulos y `servidor.version` en `1.5.0` y cierra la iteración. Después, `chore/version-1.6.0-SNAPSHOT`.

- **Decisión 3 · Dependencia del cliente.** El pom raíz define la propiedad `servidor.version`, y la dependencia del cliente con el servidor usa `${servidor.version}`. Cada módulo conserva su propia `<version>`. Cuando cambia la versión del servidor, `servidor.version` se actualiza en el mismo commit.

- **Decisión 4 · Versión del proyecto y versión de los módulos.** El pom raíz (`radiodiagnostico`) sigue la numeración de las releases de `main`: `0.1.0`, `0.2.0` y `1.0.0`, con `-SNAPSHOT` entre una y otra. Los módulos siguen la de las iteraciones (`1.x.0`). Son dos números distintos a propósito: el primero identifica el entregable publicado y el segundo el incremento de cada iteración (D-027). Antes de la primera release, el proyecto raíz estaba en `0.1.0-SNAPSHOT` y los módulos en `1.0.0-SNAPSHOT`; en la release v0.1.0, el proyecto raíz pasó a `0.1.0` y los módulos cliente y servidor a `1.1.0`. Plan restante: IT6 cierra en `1.6.0` → release `v0.2.0` (proyecto `0.2.0`, módulos `1.6.0`) → develop pasa a proyecto `1.0.0-SNAPSHOT` y módulos `1.7.0-SNAPSHOT` → IT9 cierra en `1.7.0` → release `v1.0.0`. Las releases reales se registraron el 04/12/2026 (`v0.1.0`), el 11/12/2026 (`v0.2.0`) y el 13/12/2026 (`v1.0.0`); estas fechas no renumeran ni modifican las etiquetas históricas.

- **Alternativas:** mantener `${project.version}`; usar `${project.parent.version}`, que la profesora descartó en su segundo correo; o igualar la numeración de los módulos con la del proyecto, lo que obligaría a renumerar las iteraciones ya cerradas.
- **Motivo:** que develop indique en todo momento qué está en desarrollo y qué está cerrado, y que la dependencia del cliente apunte de forma explícita a la versión del servidor.
- **Consecuencias:** se actualizan los pom (módulos en `1.5.0-SNAPSHOT` y propiedad `servidor.version`), la regla de versiones de la página Planificación, el dibujo de ramas de la página Home de la wiki (`release/X.Y.Z`) y la guía de versionado del equipo. El PR del CU21 renumera su decisión a D-037. Se corrige también la referencia a la decisión del CU10 en `docs/CU10-gestionar-solicitudes.md` (D-035).
- **Trazabilidad:** D-027, D-035, PR #87, PR #105, PR #60.

### Uso de IA
Se utilizó Claude para analizar los correos de la profesora y los pom y para proponer los cambios. El equipo los revisó antes de integrarlos.

## D-037 · Configuración de protocolos clínicos y técnicos (CU21)
- **Fecha:** 11/12/2026 · **Responsable:** Javier Herreros Pinilla · **Issues:** #66 y #72
- **Contexto:** el actor Administrador necesita configurar protocolos clínicos y técnicos asociados a tipos de prueba (`RF21`/`CU21`) siguiendo la plantilla `agente.md`, integrado con la autenticación común (`CU01`), el catálogo real de tipos de prueba (`CU20`) y la auditoría (`CU25`), e incluyendo los diagramas de análisis y diseño homogéneos con el resto del proyecto (PR `#110`). Como último caso de uso de IT5, esta PR cierra la iteración pasando los módulos y `servidor.version` de `1.5.0-SNAPSHOT` a `1.5.0` conforme a `D-036`.
- **Decisión:** implementar `Protocolo` con versionado incremental al actualizar, `RepositorioProtocolos` en memoria, `ServicioProtocolos` sincronizado conectado en `AplicacionServidor` mediante `id -> repositorioTiposPrueba.buscarPorId(id).isPresent()` con el catálogo de `CU20`, `ProtocolosHttpHandler` (`/api/protocolos`) protegido con `AutorizadorProtocolos.porSesion(AutenticadorSesion)` para `Rol.ADMINISTRADOR` y conectado a `ServicioAuditoria`, `ClienteProtocolosHttp` (`AutoCloseable`) en `cliente.cu21`, documentación con diagramas Mermaid (`flowchart TD`, `sequenceDiagram`, `classDiagram`) en `docs/CU21-protocolos.md`, y cierre de IT5 fijando `1.5.0` en `servidor/pom.xml`, `cliente/pom.xml` y `<servidor.version>` del `pom.xml` raíz.
- **Alternativas:** mantener el predicado genérico sin validar contra `RepositorioTiposPruebaMemoria` o dejar las versiones en `1.5.0-SNAPSHOT` tras cerrar IT5.
- **Motivo:** garantizar la integración efectiva entre `CU21` y `CU20` en `develop`, completar los diagramas de análisis y diseño y cerrar IT5 en `1.5.0` según `D-027` y `D-036`.
- **Consecuencias:** se actualizan `servidor/pom.xml`, `cliente/pom.xml` y `<servidor.version>` en `pom.xml` raíz de `1.5.0-SNAPSHOT` a `1.5.0` (manteniendo el raíz y `<parent>` en `0.2.0-SNAPSHOT`); las pruebas de integración crean primero un tipo de prueba real de `CU20` antes de configurar el protocolo; almacenamiento volátil en memoria.
- **Trazabilidad:** D-004, D-005, D-006, D-025, D-027, D-028, D-029, D-030, D-034, D-035, D-036; issues #66 y #72; PR #60 y PR #110.

### Uso de IA
Se ha utilizado un agente de IA siguiendo la plantilla `agente.md` para implementar CU21, integrarlo con `CU20`, añadir los diagramas de análisis y diseño en `docs/CU21-protocolos.md`, diseñar y parametrizar pruebas, cerrar IT5 en `1.5.0` y registrar `D-037` sobre `develop`.

## D-038 · Configuración de integraciones hospitalarias (CU26)

- **Fecha:** 11/12/2026 · **Responsable:** Ernesto Morales Mora · **Issues:** #122 (servidor) y #123 (cliente)
- **Iteración:** IT6. Es el último caso de uso de la iteración y su PR la cierra en `1.6.0` (D-036).
- **Contexto:** RF26 pide que el administrador configure la integración con los sistemas hospitalarios externos. RT05 nombra esos sistemas: SSO corporativo, Historia Clínica Electrónica (HCE), gestión de pacientes y admisión, y RIS/PACS. RT06 exige interoperabilidad mediante DICOM, HL7 y FHIR, según la integración. La página de requisitos de la wiki indica que hay que separar la configuración administrativa de las integraciones del intercambio de datos.

- **Decisión 1 · Alcance.** CU26 solo guarda y gestiona la **configuración** de cada integración: nombre, sistema externo, protocolo, URL del punto de conexión, tiempo de espera y si está activa. El intercambio real de datos (mensajes HL7, recursos FHIR, estudios DICOM o el inicio de sesión SSO) se describirá en los casos de uso afectados y queda fuera de CU26.

- **Decisión 2 · Protocolos por sistema.** Cada sistema admite solo los protocolos que le corresponden, y cualquier otra combinación se rechaza con 400:

  | Sistema | Protocolos admitidos |
  | --- | --- |
  | `SSO` | `OIDC`, `SAML` |
  | `HCE` | `HL7`, `FHIR` |
  | `GESTION_PACIENTES` | `HL7`, `FHIR` |
  | `RIS_PACS` | `DICOM`, `HL7` |

  En RIS/PACS se admite HL7 porque es lo habitual para el intercambio de órdenes y resultados. En SSO se usan los protocolos de identidad federada (OIDC y SAML) en lugar de los de datos clínicos.

- **Decisión 3 · Reglas de configuración:**
  - La URL debe usar `https` e indicar un servidor, y tiene como máximo 500 caracteres.
  - La URL **no puede incluir usuario ni contraseña**, porque CU26 no guarda credenciales.
  - El tiempo de espera debe estar entre 1 y 120 segundos.
  - El nombre es obligatorio, tiene como máximo 100 caracteres y es único sin distinguir mayúsculas.
  - Las integraciones se crean **inactivas**, y solo puede haber **una activa por sistema** (409 si ya hay otra).
  - El sistema de una integración no se cambia; para otro sistema se crea otra integración.
  - Cada cambio (modificar, activar o desactivar) incrementa la versión y guarda quién lo hizo y cuándo.

- **Decisión 4 · Arquitectura.** Se sigue el mismo patrón que CU17 y CU21:
  - dominio inmutable: `IntegracionHospitalaria`, con los enumerados `SistemaExterno` y `ProtocoloIntegracion`;
  - `RepositorioIntegraciones` en memoria, `ServicioIntegraciones` sincronizado e `IntegracionesHttpHandler` en `/api/integraciones`;
  - `AutorizadorIntegraciones.porSesion` (solo `ADMINISTRADOR`), auditoría con CU25 y `ClienteIntegracionesHttp` en `cliente.cu26`.

- **Alternativas:**
  - implementar también el intercambio de datos, descartado por el alcance de RF26 y por el plazo;
  - guardar las credenciales de cada integración, descartado por seguridad: se tendrían que gestionar en un almacén de secretos;
  - permitir varias integraciones activas por sistema, descartado porque el sistema no sabría cuál usar.
- **Consecuencias:**
  - los datos se guardan en memoria y se pierden al reiniciar el servidor;
  - ningún caso de uso usa todavía las integraciones activas;
  - el PR sube servidor, cliente y `servidor.version` a `1.6.0` y cierra la IT6, y después se abre la release `v0.2.0`.
- **Pruebas:** diseño en `docs/pruebas/CU26-diseno-pruebas.md` (casos CP-CU26-xx) y `CU26IntegracionesParametrizadaTest`. Además, pruebas de dominio, del handler HTTP, del cliente y de integración con el servidor real.
- **Trazabilidad:** RF26, RT05, RT06, D-025, D-027, D-028, D-036, issues #122 y #123.

### Uso de IA
Se utilizó Claude para analizar RF26, RT05 y RT06, proponer el alcance y las reglas, implementar el caso de uso y diseñar las pruebas. El responsable revisó que las reglas se correspondan con los requisitos y ejecutó la construcción completa en local.

## D-039 · Consulta de estadísticas de solicitudes (CU14)

- **Fecha:** 12/12/2026 · **Responsable:** Rubén Humanes de Paz · **Issues:** #133 (servidor) y #134 (cliente)
- **Iteración:** IT9.
- **Contexto:** RF14 requiere que un médico consulte estadísticas de sus solicitudes, con acceso limitado a su identidad clínica y sin filtro de fechas.
- **Decisión 1 · Ruta y autorización.** Se expone `GET /api/estadisticas-solicitudes`. Se reutilizan `AutorizadorPrescripcionesPorSesion` y la asociación clínica para derivar `medicoId` de la sesión. La operación es de solo lectura y se audita con CU25.
- **Decisión 2 · Esperas.** Para solicitudes propias `REALIZADA`, el servicio consulta el historial del paciente y filtra realizaciones por `solicitudId`. Usa la realización enlazada más temprana, descarta duraciones negativas y devuelve `numeroEsperas`, mínimo y máximo enteros en minutos y media con dos decimales. Sin observaciones, las tres métricas de duración son `null`.
- **Decisión 3 · Recursos.** Se cuentan todas las solicitudes propias de todos los estados, agrupadas por el texto exacto de `tipoPrueba`. El tipo se busca primero por nombre exacto y luego por id. Si no existe, el recuento se conserva y los valores de sala, equipo y minutos estimados son `null`.
- **Decisión 4 · Seguimiento.** La adherencia es el porcentaje de necesidades `PROGRAMADA` sobre el total de necesidades de las prescripciones propias, con dos decimales entre 0 y 100. Si el denominador es cero, el porcentaje es `null`. CU14 solo consulta CU09; no genera necesidades.
- **Alternativas descartadas:** modificar `RepositorioHistorialPruebas`, CU13 o CU09 para generar enlaces/estados, añadir datos demo CU14 o introducir un tipo de prueba de demostración. Esos cambios se excluyen del alcance aprobado.
- **Consecuencias y limitaciones:** CU13 deja `solicitudId` nulo en su flujo actual, por lo que esas realizaciones no producen esperas. CU09 no genera `PROGRAMADA`, por lo que la adherencia solo puede resultar 0 % o `null`; el caso positivo queda sin cubrir. Incluir solicitudes canceladas puede sobreestimar el uso de recursos. En modo demo, sin datos CU14, las estadísticas salen vacías.
- **Redondeo:** se usa `HALF_UP` para los dos decimales; el requisito no especifica modo de redondeo.
- **Pruebas:** servicio, handler (401/403/200), cliente e integración cliente-servidor con sesión médica real.
- **Documentación:** `docs/CU14-estadisticas-solicitudes.md`. Los diagramas se añadirán posteriormente en una rama de documentación.

## D-040 · Informes operativos de Admisión (CU19)

- **Fecha:** 13/12/2026 · **Responsable:** Ernesto Morales Mora · **Issues:** #140 (servidor) y #141 (cliente)
- **Iteración:** IT9.
- **Contexto:** RF19 pide que Admisión genere informes operativos sobre ocupación de agendas, tiempos de espera y cancelaciones. El requisito no fija el periodo, las fórmulas ni el formato.
- **Decisión 1 · Ruta, rol y periodo.** Se expone `GET /api/informes-operativos?desde=AAAA-MM-DD&hasta=AAAA-MM-DD`, solo para el rol `ADMISION`, de solo lectura y auditado con CU25 (`GENERAR_INFORME_OPERATIVO`, con el periodo como recurso). Las dos fechas son obligatorias, ambas incluidas, con `desde ≤ hasta` y como mucho 92 días (un trimestre), para acotar el coste de recorrer las agendas.
- **Decisión 2 · Ocupación.** Se reutiliza la agenda diaria de CU17 para cada médico con algún horario `MEDICO` activo de CU22 y cada día del periodo. El porcentaje es `ocupados / (libres + ocupados) · 100`: los huecos bloqueados no se ofrecen a los pacientes y no cuentan como capacidad.
- **Decisión 3 · Tiempos de espera.** Se miden en días con dos decimales, desde la entrada en la lista de espera (CU18) hasta la fecha y hora de la cita asignada, para las entradas `CITADA` cuya cita existe y cae en el periodo. Si la cita es anterior a la entrada, la espera se descarta y se informa en `descartadas`. También se informa de las entradas `PENDIENTE` que entraron como muy tarde el último día del periodo y del desglose por prioridad.
- **Decisión 4 · Cancelaciones.** Se cuentan todas las citas cuya fecha cae en el periodo, en cualquier estado, y las canceladas, en total y por tipo de prueba en orden alfabético.
- **Decisión 5 · Repositorios.** Se añade `listarTodas()` a `RepositorioCitas` y `RepositorioListaEspera` como método por defecto que lanza `UnsupportedOperationException`, con su implementación en memoria. No cambia ningún caso de uso existente.
- **Redondeo:** `HALF_UP` con dos decimales, como en D-039. Con denominador 0 el valor es `null`.
- **Alternativas descartadas:** pedir el informe de un solo día (no permite ver tendencias); incluir los bloqueados en el denominador (rebajaría la ocupación por franjas que nadie puede usar); medir las esperas hasta hoy para las pendientes (el informe dejaría de ser reproducible para un periodo cerrado).
- **Consecuencias y limitaciones:** las citas sin médico o de médicos sin horario no cuentan en la ocupación, aunque sí en las cancelaciones. Los datos están en memoria. CU19 no cambia las versiones de los módulos: lo hará el PR que cierre la IT9 (D-036).
- **Pruebas:** `docs/pruebas/CU19-diseno-pruebas.md` (CP-CU19-01 a 65): servicio, API, cliente e integración con el servidor real; 20 de 20 mutaciones detectadas.
- **Documentación:** `docs/CU19-informes-operativos.md`, con los diagramas de actividades, de clases de análisis, de secuencia y de clases de diseño.

## D-041 · Generación de estadísticas globales y reportes de uso (CU27)
- **Fecha:** 13/12/2026 · **Responsable:** Javier Herreros Pinilla · **Iteración:** IT9 (último caso de uso de IT9; cierra la iteración en `1.7.0` conforme a `D-036`)
- **Contexto:** el requisito funcional `RF27` (`CU27`) solicita al administrador generar estadísticas globales y reportes de uso del sistema. Con `CU14` (`D-039`) y `CU19` (`D-040`) ya integrados en `develop` (`1.7.0-SNAPSHOT`), el servidor dispone también de `RepositorioCitas.listarTodas()` y `RepositorioListaEspera.listarTodas()`.
- **Decisión:**
  - Implementar `EstadisticasGlobales` (instantánea inmutable calculada en tiempo real sobre los 9 repositorios reales compartidos en `AplicacionServidor`: usuarios, pacientes, citas con desglose por estado, tipos de prueba, protocolos, horarios, lista de espera pendiente, integraciones hospitalarias y auditoría) y `ReporteUso` (entidad inmutable persistida en `RepositorioReportesUsoMemoria` con secuencia `REP-xxxx`).
  - Unificar el conteo de `usuariosUnicos` en los reportes de uso resolviendo `usuarioId` o buscando por `username` en `RepositorioUsuarios` para evitar duplicar un mismo usuario entre eventos de autenticación y operaciones HTTP.
  - Restringir los reportes de uso a rangos válidos de fechas (`fechaHasta >= fechaDesde`, máximo `366` días), `titulo` obligatorio de hasta `120` caracteres, filtros opcionales de `tipoRecurso` y `operacion` de hasta `60` caracteres (insensibles a mayúsculas) y `resultadoFiltro` (`TODOS`, `EXITO`, `DENEGADO`).
  - Exponer `EstadisticasGlobalesHttpHandler` bajo `/api/estadisticas` (`GET /globales`, `POST /reportes`, `GET /reportes`, `GET /reportes/{id}`), protegido con `AutorizadorEstadisticasGlobales.porSesion(AutenticadorSesion)` para `Rol.ADMINISTRADOR`, auditado en `ServicioAuditoria` (`CU25`), junto con el cliente HTTP `ClienteEstadisticasGlobalesHttp` (`AutoCloseable`) en `cliente.cu27`.
  - Al ser CU27 el último caso de uso de IT9, actualizar `servidor/pom.xml`, `cliente/pom.xml` y `<servidor.version>` del `pom.xml` raíz de `1.7.0-SNAPSHOT` a `1.7.0` (manteniendo `<version>1.0.0-SNAPSHOT</version>` en el raíz y `<parent>`, conforme a `D-036`).
- **Alternativas:** calcular estadísticas con datos simulados o desacoplados, o excluir el repositorio de citas pese a disponer ya de `RepositorioCitas.listarTodas()` tras `D-040`; descartadas para asegurar integración real completa en IT9.
- **Consecuencias:** todas las métricas reflejan datos reales en memoria en tiempo de ejecución; la versión de los módulos pasa a `1.7.0` y cierra la IT9 dejando paso a IT10 (pruebas globales, aceptación y release `1.0.0`).
- **Pruebas:** diseño formal en `docs/pruebas/CU27-diseno-pruebas.md` (`CP-CU27-01` a `CP-CU27-28`), `CU27EstadisticasGlobalesParametrizadaTest`, `EstadisticasGlobalesServicioTest`, `EstadisticasGlobalesHttpHandlerTest`, `ClienteEstadisticasGlobalesHttpTest` y `Cu27EstadisticasGlobalesIntegracionTest`.
- **Trazabilidad:** RF27, D-025, D-027, D-028, D-030, D-036, D-037, D-038, D-039, D-040.

### Uso de IA
Se utilizó un agente de IA siguiendo la plantilla `agente.md` para analizar el estado de `develop` (`1.7.0-SNAPSHOT`), integrar `RepositorioCitas` junto al resto de repositorios reales en `CU27`, elaborar la documentación y los diagramas en `docs/CU27-estadisticas-globales.md`, completar el diseño de pruebas `D-028`, cerrar IT9 en `1.7.0` y verificar compilación, tests y cobertura JaCoCo con Maven.
