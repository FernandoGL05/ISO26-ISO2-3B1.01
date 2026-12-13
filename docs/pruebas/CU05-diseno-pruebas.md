# Diseño de pruebas · CU05 Comunicar incidencias

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU05 · RF05 (comunicar, listar y consultar detalle de incidencias) |
| Iteración | IT8 (regularización retrospectiva en IT10, rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`) |
| Módulo y nivel | servidor · unitario y servicio |
| Responsable | Javier Herreros Pinilla (regularización retrospectiva de equipo) |
| Versión base | servidor y cliente 1.7.0 |
| Clase JUnit parametrizada | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU05IncidenciasParametrizadaTest.java` |

## a. Valores de prueba

Abreviaturas de técnica: **CE** (clases de equivalencia), **VL** (valores límite), **CE-error** (conjetura de errores).

| Parámetro / condición | Clase / situación | Válida / Inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `pacienteId` | Identificador válido | Válida | `"paciente-1"` | CE |
| `pacienteId` | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |
| `asunto` | Longitud entre 1 y 120 caracteres | Válida | `"A"` (1), `"Retraso"` (7), `"A" * 120` (120) | VL / CE |
| `asunto` | Nulo, vacío, espacios o > 120 caracteres | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "`, `"A" * 121` | CE / VL / CE-error |
| `descripcion` | Longitud entre 1 y 2000 caracteres | Válida | `"D"` (1), `"Detalle completo"`, `"D" * 2000` (2000) | VL / CE |
| `descripcion` | Nulo, vacío, espacios o > 2000 caracteres | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "`, `"D" * 2001` | CE / VL / CE-error |
| `citaId` | Opcional (`null` o identificador no vacío) | Válida | `null`, `"CIT-1"` | CE |
| `citaId` | Cadena vacía o espacios | Inválida (`IllegalArgumentException`) | `""`, `"   "` | CE-error |
| `incidenciaId` (`consultarDetalle`) | Propia existente | Válida | `incidencia-paciente-1` | CE |
| `incidenciaId` (`consultarDetalle`) | Existente de otro paciente / inexistente | Inválida (`NoSuchElementException`) | `incidencia-paciente-2`, `"no-existe"` | CE / CE-error |
| `incidenciaId` (`consultarDetalle`) | Nulo, vacío o solo espacios | Inválida (`IllegalArgumentException`) | `null`, `""`, `"   "` | CE / CE-error |

## b. Combinación

Se aplica **each-use** para casos válidos (comunicación con valores límite 1, 120, 2000 y `citaId` nulo/informado, más consulta de lista y detalle) y **error único por caso** para cada parámetro inválido.

## c. Tabla de casos

| Caso | Operación | `pacienteId` | `asunto` / `incidenciaId` | `descripcion` | `citaId` | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- |
| `CP-CU05-01` | `comunicarIncidencia` | `"paciente-1"` | `"Retraso en sala"` | `"Espera de 45 minutos"` | `"CIT-1"` | `OK` (`RECIBIDA`) |
| `CP-CU05-02` | `comunicarIncidencia` | `"paciente-1"` | `"A"` (1 car.) | `"D"` (1 car.) | `null` | `OK` (`RECIBIDA`) |
| `CP-CU05-03` | `comunicarIncidencia` | `"paciente-1"` | `A120` (120 car.) | `D2000` (2000 car.) | `"CIT-2"` | `OK` (`RECIBIDA`) |
| `CP-CU05-04` | `comunicarIncidencia` | `null` | `"Asunto"` | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-05` | `comunicarIncidencia` | `""` | `"Asunto"` | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-06` | `comunicarIncidencia` | `"   "` | `"Asunto"` | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-07` | `comunicarIncidencia` | `"paciente-1"` | `null` | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-08` | `comunicarIncidencia` | `"paciente-1"` | `""` | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-09` | `comunicarIncidencia` | `"paciente-1"` | `"   "` | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-10` | `comunicarIncidencia` | `"paciente-1"` | `A121` (121 car.) | `"Descripción"` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-11` | `comunicarIncidencia` | `"paciente-1"` | `"Asunto"` | `null` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-12` | `comunicarIncidencia` | `"paciente-1"` | `"Asunto"` | `""` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-13` | `comunicarIncidencia` | `"paciente-1"` | `"Asunto"` | `"   "` | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-14` | `comunicarIncidencia` | `"paciente-1"` | `"Asunto"` | `D2001` (2001 car.) | `"CIT-1"` | `ERROR_ARGUMENTO` |
| `CP-CU05-15` | `comunicarIncidencia` | `"paciente-1"` | `"Asunto"` | `"Descripción"` | `""` | `ERROR_ARGUMENTO` |
| `CP-CU05-16` | `comunicarIncidencia` | `"paciente-1"` | `"Asunto"` | `"Descripción"` | `"   "` | `ERROR_ARGUMENTO` |
| `CP-CU05-17` | `consultarDetalle` | `"paciente-1"` | `"PROPIA"` | — | — | `OK` |
| `CP-CU05-18` | `consultarDetalle` | `null` | `"PROPIA"` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU05-19` | `consultarDetalle` | `""` | `"PROPIA"` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU05-20` | `consultarDetalle` | `"   "` | `"PROPIA"` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU05-21` | `consultarDetalle` | `"paciente-1"` | `null` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU05-22` | `consultarDetalle` | `"paciente-1"` | `""` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU05-23` | `consultarDetalle` | `"paciente-1"` | `"   "` | — | — | `ERROR_ARGUMENTO` |
| `CP-CU05-24` | `consultarDetalle` | `"paciente-1"` | `"NO_EXISTE"` | — | — | `NO_ENCONTRADO` |
| `CP-CU05-25` | `consultarDetalle` | `"paciente-1"` | `"AJENA"` | — | — | `NO_ENCONTRADO` |

## d. Caja blanca

| Método | Condición / rama | Caso Verdadero | Caso Falso |
| --- | --- | --- | --- |
| `Incidencia.validarObligatorio` | `if (valor == null \|\| valor.isBlank())` | `CP-CU05-04..09`, `CP-CU05-11..13` | `CP-CU05-01` |
| `Incidencia.<init>` | `if (asunto.length() > 120)` | `CP-CU05-10` (121) | `CP-CU05-03` (120) |
| `Incidencia.<init>` | `if (descripcion.length() > 2000)` | `CP-CU05-14` (2001) | `CP-CU05-03` (2000) |
| `Incidencia.<init>` | `if (citaId != null && citaId.isBlank())` | `CP-CU05-15`, `CP-CU05-16` | `CP-CU05-01`, `CP-CU05-02` |
| `ServicioIncidencias.validarIdentificador` | `if (valor == null \|\| valor.isBlank())` | `CP-CU05-18..23` | `CP-CU05-17` |
| `ServicioIncidencias.consultarDetalle` | `orElseThrow(NoSuchElementException)` | `CP-CU05-24` | `CP-CU05-17`, `CP-CU05-25` |
| `ServicioIncidencias.consultarDetalle` | `if (!pacienteId.equals(incidencia.getPacienteId()))` | `CP-CU05-25` | `CP-CU05-17` |

## e. Ejecución

- **Fecha:** `13/12/2026` · **Rama:** `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`
- **Comando:** `mvn -B clean verify` → `BUILD SUCCESS` (`1604` pruebas totales, `0` fallos, `0` errores, `0` omisiones)
- **`servidor` (`1.7.0`):** `Tests run: 1398, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`86,28 %` líneas)
- **`cliente` (`1.7.0`):** `Tests run: 206, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`82,57 %` líneas)
