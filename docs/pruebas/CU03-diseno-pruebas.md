# Diseño de pruebas · CU03 Recibir notificaciones y recordatorios

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU03 · RF03 (notificaciones y recordatorios del paciente) |
| Iteración | IT7 (regularización retrospectiva en IT10, rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`) |
| Módulo y nivel | servidor · unitario y servicio |
| Responsable | Javier Herreros Pinilla (regularización retrospectiva de equipo) |
| Versión base | servidor y cliente 1.7.0 |
| Clase JUnit parametrizada | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU03NotificacionesParametrizadaTest.java` |

## a. Valores de prueba

Abreviaturas de técnica: **CE** (clases de equivalencia), **VL** (valores límite), **CE-error** (conjetura de errores).

| Parámetro / condición | Clase / situación | Válida / Inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `pacienteId` | Identificador no vacío del propietario | Válida | `"paciente-1"`, `"paciente-2"` | CE |
| `pacienteId` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `referenciaId` (`pruebaId` / `informeId`) | Identificador válido | Válida | `"PRU-1"`, `"INF-1"` | CE |
| `referenciaId` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `instrucciones` | Texto no vacío | Válida | `"Ayuno 6 horas"` | CE |
| `instrucciones` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `notificacionId` (`marcarComoLeida`) | Existente del paciente | Válida | `notif-paciente-1` | CE |
| `notificacionId` (`marcarComoLeida`) | Existente de otro paciente | Inválida (`NoSuchElementException`) | `notif-paciente-2` | CE-error |
| `notificacionId` (`marcarComoLeida`) | Inexistente | Inválida (`NoSuchElementException`) | `"no-existe"` | CE |
| `notificacionId` (`marcarComoLeida`) | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |

## b. Combinación

Se aplica **each-use** para casos válidos (registro de preparación, informe disponible, consulta y marcado como leído) y **error único por caso** para cada entrada inválida en `registrarPreparacionPrueba`, `consultarNotificaciones` y `marcarComoLeida`.

## c. Tabla de casos

| Caso | Operación | `pacienteId` | `referenciaId` / `notificacionId` | `instrucciones` | Resultado esperado (según RF03) |
| --- | --- | --- | --- | --- | --- |
| `CP-CU03-01` | `registrarPreparacionPrueba` | `"paciente-1"` | `"PRU-1"` | `"Ayuno 6 horas"` | `OK` (`PREPARACION_PRUEBA`, `leida=false`) |
| `CP-CU03-02` | `registrarPreparacionPrueba` | `null` | `"PRU-1"` | `"Ayuno"` | `ERROR_ARGUMENTO` |
| `CP-CU03-03` | `registrarPreparacionPrueba` | `""` | `"PRU-1"` | `"Ayuno"` | `ERROR_ARGUMENTO` |
| `CP-CU03-04` | `registrarPreparacionPrueba` | `"   "` | `"PRU-1"` | `"Ayuno"` | `ERROR_ARGUMENTO` |
| `CP-CU03-05` | `registrarPreparacionPrueba` | `"paciente-1"` | `null` | `"Ayuno"` | `ERROR_ARGUMENTO` |
| `CP-CU03-06` | `registrarPreparacionPrueba` | `"paciente-1"` | `""` | `"Ayuno"` | `ERROR_ARGUMENTO` |
| `CP-CU03-07` | `registrarPreparacionPrueba` | `"paciente-1"` | `"   "` | `"Ayuno"` | `ERROR_ARGUMENTO` |
| `CP-CU03-08` | `registrarPreparacionPrueba` | `"paciente-1"` | `"PRU-1"` | `null` | `ERROR_ARGUMENTO` |
| `CP-CU03-09` | `registrarPreparacionPrueba` | `"paciente-1"` | `"PRU-1"` | `""` | `ERROR_ARGUMENTO` |
| `CP-CU03-10` | `registrarPreparacionPrueba` | `"paciente-1"` | `"PRU-1"` | `"   "` | `ERROR_ARGUMENTO` |
| `CP-CU03-11` | `consultarNotificaciones` | `"paciente-1"` | — | — | `OK` (1 notificación propia) |
| `CP-CU03-12` | `consultarNotificaciones` | `null` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU03-13` | `consultarNotificaciones` | `""` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU03-14` | `consultarNotificaciones` | `"   "` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU03-15` | `marcarComoLeida` | `"paciente-1"` | `"PROPIA"` | — | `OK` (devuelve notificación y marca leída) |
| `CP-CU03-16` | `marcarComoLeida` | `null` | `"PROPIA"` | — | `ERROR_ARGUMENTO` |
| `CP-CU03-17` | `marcarComoLeida` | `""` | `"PROPIA"` | — | `ERROR_ARGUMENTO` |
| `CP-CU03-18` | `marcarComoLeida` | `"   "` | `"PROPIA"` | — | `ERROR_ARGUMENTO` |
| `CP-CU03-19` | `marcarComoLeida` | `"paciente-1"` | `null` | — | `ERROR_ARGUMENTO` |
| `CP-CU03-20` | `marcarComoLeida` | `"paciente-1"` | `""` | — | `ERROR_ARGUMENTO` |
| `CP-CU03-21` | `marcarComoLeida` | `"paciente-1"` | `"   "` | — | `ERROR_ARGUMENTO` |
| `CP-CU03-22` | `marcarComoLeida` | `"paciente-1"` | `"NO_EXISTE"` | — | `NO_ENCONTRADO` |
| `CP-CU03-23` | `marcarComoLeida` | `"paciente-1"` | `"AJENA"` | — | `NO_ENCONTRADO` (privacidad entre pacientes) |

## d. Caja blanca

| Método | Condición / rama | Caso Verdadero | Caso Falso |
| --- | --- | --- | --- |
| `ServicioNotificaciones.validarIdentificador` | `if (valor == null \|\| valor.isBlank())` | `CP-CU03-02..04`, `CP-CU03-12..14`, `CP-CU03-16..21` | `CP-CU03-01`, `CP-CU03-11`, `CP-CU03-15` |
| `Notificacion.<init>` | `if (mensaje == null \|\| mensaje.isBlank())` | `CP-CU03-08..10` | `CP-CU03-01` |
| `ServicioNotificaciones.marcarComoLeida` | `orElseThrow(NoSuchElementException)` | `CP-CU03-22` | `CP-CU03-15`, `CP-CU03-23` |
| `ServicioNotificaciones.marcarComoLeida` | `if (!pacienteId.equals(notificacion.getPacienteId()))` | `CP-CU03-23` | `CP-CU03-15` |

## e. Ejecución

- **Fecha:** `13/12/2026` · **Rama:** `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`
- **Comando:** `mvn -B clean verify` → `BUILD SUCCESS` (`1604` pruebas totales, `0` fallos, `0` errores, `0` omisiones)
- **`servidor` (`1.7.0`):** `Tests run: 1398, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`86,28 %` líneas)
- **`cliente` (`1.7.0`):** `Tests run: 206, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`82,57 %` líneas)
