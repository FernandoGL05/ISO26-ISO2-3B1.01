# Diseño de pruebas · CU15 Gestionar pacientes

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU15 · gestión de pacientes |
| Actor | Admisión |
| Responsable | Rubén Humanes de Paz |
| Issues | #58 (Servidor) y #83 (Cliente) |
| Iteración | IT2, diseño retrospectivo |
| Fecha de diseño | 12/12/2026 |
| Versión actual | servidor 1.7.0-SNAPSHOT; cliente 1.7.0-SNAPSHOT |
| Rama diseñada | `test/cu15-pruebas-parametrizadas` |
| Base | `develop` en el commit `1e03276` |

El diseño toma como referencia `ServicioGestionPacientes`, `Paciente`, `RepositorioPacientes` y `RepositorioPacientesMemoria`. Los casos identificados ejercitan directamente el servicio de servidor; HTTP y cliente quedan separados en la sección 7 y no se asignan casos inventados.

CE significa clase de equivalencia, VL valor límite y CE-error conjetura de errores.

## 1. Precondiciones y datos iniciales

- Reloj fijo: 12/12/2026 a las 12:00 UTC.
- Repositorio de pacientes en memoria vacío antes de cada caso, salvo los casos que requieren pacientes existentes.
- Paciente válido de partida: id `PAC-00000000-0000-0000-0000-000000000001`, DNI `12345678Z`, nombre `Ana`, apellidos `García`, fecha de nacimiento `1990-04-12`, teléfono `+34 600 123 456`, correo `persona@example.com`, dirección `Calle Mayor 1` y activo `true`.
- Segundo paciente para conflictos: DNI `00000000T`, nombre `Luis`, apellidos `Pérez`, fecha de nacimiento `1980-01-01`.
- Los DNI se normalizan quitando espacios extremos y convirtiendo letras a mayúsculas antes de validar y almacenar.
- La prueba de baja conserva el paciente en el repositorio con `activo=false`; no elimina el historial.

## 2. Valores de prueba

| Entrada o condición | Clase o restricción | Válida/inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `dni` | NIF español válido | Válido | `12345678Z`, `12345678z` normalizado a mayúsculas | CE / VL |
| | NIE válido | Válido | `X1234567L`, `Y1234567X`, `Z1234567R` | CE |
| | Letra de control errónea | Inválida | `12345678A` | CE |
| | Formato distinto de 8 dígitos + letra o X/Y/Z + 7 dígitos + letra | Inválida | `1234567Z`, `123456789Z`, `A1234567Z` | CE-error |
| | Vacío, solo espacios o nulo | Inválida | `""`, `" "`, `null` | CE / VL |
| `nombre` | Texto obligatorio con longitud entre 1 y 100 tras recortar extremos | Válido | `Ana`, 100 caracteres `A` | CE / VL |
| | Vacío, solo espacios o nulo | Inválido | `""`, `" "`, `null` | CE |
| | 101 caracteres | Inválido | `A`.repeat(101) | VL |
| | Carácter de control | Inválido | `"Ana\n"` | CE-error |
| `apellidos` | Texto obligatorio con longitud entre 1 y 150 tras recortar extremos | Válido | `García López`, 150 caracteres `A` | CE / VL |
| | Vacío, solo espacios o nulo | Inválido | `""`, `" "`, `null` | CE |
| | 151 caracteres | Inválido | `A`.repeat(151) | VL |
| | Carácter de control | Inválido | `"García\n"` | CE-error |
| `fechaNacimiento` | Nula | Inválida | `null` | CE |
| | Posterior al reloj fijo | Inválida | `2026-12-13` | VL |
| | Igual al reloj fijo | Válida | `2026-12-12` | VL |
| | Día anterior | Válida | `2026-12-11` | VL |
| | Fecha pasada cualquiera | Válida | `1990-04-12` | CE |
| `telefono` | Opcional y vacío tras normalizar | Válido | `null`, `""`, `" "` | CE / VL |
| | Entre 7 y 15 dígitos, con longitud máxima de 25 caracteres | Válido | `600123456`, `+34 600 123 456`, 7 dígitos; 15 dígitos | CE / VL |
| | Menos de 7 dígitos | Inválido | `123456` | VL |
| | Más de 15 dígitos | Inválido | `1234567890123456` | VL |
| | Más de 25 caracteres | Inválido | 26 caracteres válidos según el patrón | VL |
| | Caracteres no admitidos | Inválido | `600123456A`, `600/123/456` | CE-error |
| | Carácter de control | Inválido | `"600123456\n"` | CE-error |
| `correo` | Opcional y vacío tras normalizar | Válido | `null`, `""`, `" "` | CE / VL |
| | Formato válido | Válido | `persona@example.com`, `ana.garcia@sub.example.es` | CE |
| | Formato inválido | Inválido | `correo-invalido`, `@example.com`, `persona@example` | CE-error |
| | 254 caracteres como máximo tras recortar extremos | Válido | cadena local y dominio que sumen 254 caracteres | VL |
| | Más de 254 caracteres o carácter de control | Inválido | 255 caracteres; `"persona@example.com\n"` | VL / CE-error |
| `direccion` | Opcional y vacío tras normalizar | Válido | `null`, `""`, `" "` | CE / VL |
| | 250 caracteres como máximo | Válido | `Calle Mayor 1`, 250 caracteres | VL |
| | 251 caracteres | Inválido | 251 caracteres | VL |
| | Carácter de control | Inválido | `"Calle\nMayor"` | CE-error |
| `id` | Texto con contenido | Válido | id generado `PAC-…` o id existente | CE |
| | Vacío, solo espacios o nulo | Inválido | `""`, `" "`, `null` | CE / VL |
| Estado `dni` | DNI no existente | Válido para alta | DNI distinto | CE |
| | DNI duplicado | Inválido para alta | `12345678Z` normalizado ya existente | CE |
| | DNI usado por otro paciente | Inválido para modificar | cambiar el segundo paciente a `12345678Z` | CE |
| Estado paciente | Existente y activo | Válido para modificar, baja y consultar | paciente de partida | CE |
| | Inexistente | Inválido | id desconocido | CE |
| | Activo al consultar | Válido | paciente de partida | CE |
| | De baja al modificar | Inválido | paciente dado de baja | CE |
| | Baja doble | Inválido | dar de baja dos veces al mismo paciente | CE |

## 3. Estrategia de combinación

- Para alta y modificación se aplica **each use / un único valor inválido por caso**: se conserva el resto de campos válido y solo se invalida el campo o estado seleccionado.
- Los límites se prueban alrededor de los máximos reales: nombre 100/101, apellidos 150/151, teléfono 7/15 dígitos y 25/26 caracteres, correo 254/255 y dirección 250/251.
- DNI válido, NIE válido, normalización, letra de control y duplicidad se separan en casos independientes.
- Fecha de nacimiento usa cuatro clases distintas: nula, futura, hoy y día anterior; pasado lejano queda cubierto como clase válida.
- Estados y conflictos se prueban independientemente: inexistente, de baja, DNI ajeno y baja doble.

## 4. Tabla de casos de prueba

Convención: OK = operación correcta; ERROR_ARGUMENTO = `IllegalArgumentException`; NO_ENCONTRADO = `NoSuchElementException`; ERROR_ESTADO = `IllegalStateException`.

Cuando un CP agrupa varias variantes, cada variante es una fila independiente del test parametrizado y conserva el mismo identificador CP.

### Tabla 1 · Alta en el servicio

| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU15-01 | Paciente válido con DNI `12345678z`, nombre y apellidos válidos | CE | OK; DNI almacenado como `12345678Z`, paciente activo |
| CP-CU15-02 | DNI válido NIE `X1234567L` | CE | OK; DNI normalizado y almacenado |
| CP-CU15-03 | DNI válido NIE `Y1234567X` | CE | OK; DNI almacenado |
| CP-CU15-04 | DNI válido NIE `Z1234567R` | CE | OK; DNI almacenado |
| CP-CU15-05 | DNI `12345678A` | CE | ERROR_ARGUMENTO por letra de control |
| CP-CU15-06 | DNI `1234567Z` | CE-error | ERROR_ARGUMENTO por formato |
| CP-CU15-07 | DNI `""` | VL | ERROR_ARGUMENTO por obligatorio |
| CP-CU15-08 | DNI `" "` | CE-error | ERROR_ARGUMENTO por obligatorio |
| CP-CU15-09 | DNI `null` | CE | ERROR_ARGUMENTO por obligatorio |
| CP-CU15-10 | Nombre de 100 caracteres | VL | OK |
| CP-CU15-11 | Nombre de 101 caracteres | VL | ERROR_ARGUMENTO |
| CP-CU15-12 | Nombre `""`, `" "` o `null`, por separado | CE | ERROR_ARGUMENTO por obligatorio |
| CP-CU15-13 | Nombre `An\na` con carácter de control interior | CE-error | ERROR_ARGUMENTO |
| CP-CU15-14 | Apellidos de 150 caracteres | VL | OK |
| CP-CU15-15 | Apellidos de 151 caracteres | VL | ERROR_ARGUMENTO |
| CP-CU15-16 | Apellidos `""`, `" "` o `null`, por separado | CE | ERROR_ARGUMENTO por obligatorio |
| CP-CU15-17 | Apellidos `García\nLópez` con carácter de control interior | CE-error | ERROR_ARGUMENTO |
| CP-CU15-18 | `fechaNacimiento=null` | CE | ERROR_ARGUMENTO |
| CP-CU15-19 | Fecha futura `2026-12-13` | VL | ERROR_ARGUMENTO |
| CP-CU15-20 | Fecha igual a hoy `2026-12-12` | VL | OK |
| CP-CU15-21 | Fecha día anterior `2026-12-11` | VL | OK |
| CP-CU15-22 | Teléfono con 7 dígitos | VL | OK |
| CP-CU15-23 | Teléfono con 15 dígitos | VL | OK |
| CP-CU15-24 | Teléfono con 6 dígitos | VL | ERROR_ARGUMENTO |
| CP-CU15-25 | Teléfono con 16 dígitos | VL | ERROR_ARGUMENTO |
| CP-CU15-26 | Teléfono de 26 caracteres | VL | ERROR_ARGUMENTO |
| CP-CU15-27 | Teléfono `null`, `""` o `" "` | CE / VL | OK; almacenado como cadena vacía |
| CP-CU15-28 | Teléfono con letra o barra | CE-error | ERROR_ARGUMENTO |
| CP-CU15-29 | Teléfono `60012\n3456` con carácter de control interior | CE-error | ERROR_ARGUMENTO |
| CP-CU15-30 | Correo válido | CE | OK |
| CP-CU15-31 | Correo `null`, `""` o `" "` | CE / VL | OK; almacenado como cadena vacía |
| CP-CU15-32 | Correo con formato inválido | CE-error | ERROR_ARGUMENTO |
| CP-CU15-33 | Correo de 254 caracteres | VL | OK |
| CP-CU15-34 | Correo de 255 caracteres o `persona\n@example.com` con carácter de control interior, por separado | VL / CE-error | ERROR_ARGUMENTO |
| CP-CU15-35 | Dirección de 250 caracteres | VL | OK |
| CP-CU15-36 | Dirección de 251 caracteres | VL | ERROR_ARGUMENTO |
| CP-CU15-37 | Dirección `null`, `""` o `" "` | CE / VL | OK; almacenada como cadena vacía |
| CP-CU15-38 | Dirección con carácter de control | CE-error | ERROR_ARGUMENTO |
| CP-CU15-39 | DNI `12345678Z` ya existente | CE | ERROR_ESTADO; no se crea el segundo paciente |
| CP-CU15-56 | Nombre `" \nAna\n "`, apellidos `" \nGarcía López\n "` y teléfono `" \n+34 600 123 456\n "` con espacios y saltos de línea en los extremos | CE / CE-error | OK; trim() deja nombre `Ana`, apellidos `García López` y teléfono `+34 600 123 456` |
| CP-CU15-57 | Teléfono de 25 caracteres con 15 dígitos: `123456789012345----------` | VL | OK |

### Tabla 2 · Modificar el servicio

| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU15-40 | Id válido existente y datos válidos | CE | OK; devuelve el paciente activo actualizado |
| CP-CU15-41 | Id inexistente | CE | NO_ENCONTRADO |
| CP-CU15-42 | Id `""`, `" "` o `null` | CE / VL | ERROR_ARGUMENTO |
| CP-CU15-43 | Paciente existente pero dado de baja | CE | ERROR_ESTADO; no se modifica |
| CP-CU15-44 | Datos válidos pero DNI del otro paciente | CE | ERROR_ESTADO; ambos pacientes conservan su DNI |
| CP-CU15-45 | Datos inválidos de un solo campo | CE | ERROR_ARGUMENTO; no se modifica el paciente |
| CP-CU15-55 | Modificar el DNI de un paciente a uno libre; después dar de alta con el DNI antiguo | CE | OK en ambas operaciones; el DNI antiguo queda disponible y puede asignarse al nuevo paciente |

### Tabla 3 · Baja y consulta en el servicio

| ID | Entradas | Técnica | Resultado esperado |
| --- | --- | --- | --- |
| CP-CU15-46 | Baja de paciente activo existente | CE | OK; `activo=false` y el paciente permanece en la lista |
| CP-CU15-47 | Baja de paciente inexistente | CE | NO_ENCONTRADO |
| CP-CU15-48 | Segunda baja del mismo paciente | CE | ERROR_ESTADO |
| CP-CU15-49 | Baja con id `""`, `" "` o `null` | CE / VL | ERROR_ARGUMENTO |
| CP-CU15-50 | Consulta de paciente activo existente | CE | OK; devuelve el paciente |
| CP-CU15-51 | Consulta de paciente dado de baja | CE | OK; devuelve el paciente con `activo=false` |
| CP-CU15-52 | Consulta de paciente inexistente | CE | NO_ENCONTRADO |
| CP-CU15-53 | Consulta con id `""`, `" "` o `null` | CE / VL | ERROR_ARGUMENTO |
| CP-CU15-54 | Listado con varios pacientes activos y dados de baja | CE | OK; incluye todos los pacientes y los ordena por apellidos, nombre e id |

Las tablas anteriores no definen respuestas HTTP ni contratos JSON. Esos comportamientos se referencian por las pruebas existentes en las secciones 6 y 7.

## 5. Caja blanca

### 5.1. Decisiones concretas

| Método | Decisión | Casos verdadero | Casos falso |
| --- | --- | --- | --- |
| `exigirTexto` | `valor == null \|\| valor.isBlank()` | CP-CU15-07 a 09, 12, 16, 42, 49, 53 | CP-CU15-01, 40, 46, 50 |
| `normalizarDni` | `dni` nulo o vacío | CP-CU15-07 a 09 | CP-CU15-01 |
| `normalizarDni` | normalización trim + mayúsculas | CP-CU15-01 | resto con DNI válido |
| `validarDni` | patrón `\d{8}[A-Z]` | CP-CU15-01, 05, 39 | CP-CU15-02 a 04 |
| `validarDni` | patrón NIE `[XYZ]\d{7}[A-Z]` | CP-CU15-02 a 04 | CP-CU15-06 |
| `validarDni` | letra calculada distinta de letra recibida | CP-CU15-05 | CP-CU15-01 a 04 |
| `validarCampo` | texto nulo o blanco | CP-CU15-12, 16 | CP-CU15-10, 14 |
| `validarCampo` | longitud mayor del máximo | CP-CU15-11, 15 | CP-CU15-10, 14 |
| `validarCampo` | carácter ISO control | CP-CU15-13, 17 | CP-CU15-10, 14 |
| `validar` | fecha nula | CP-CU15-18 | CP-CU15-20 |
| `validar` | fecha posterior al reloj | CP-CU15-19 | CP-CU15-20, 21 |
| `opcional` teléfono/correo/dirección | valor nulo o normalizado vacío | CP-CU15-27, 31, 37 | CP-CU15-22, 30, 35 |
| `opcional` | longitud mayor del máximo | CP-CU15-26, 34, 36 | CP-CU15-22, 33, 35 |
| `opcional` | carácter ISO control | CP-CU15-29, 34, 38 | CP-CU15-22, 30, 35 |
| `!telefono.isEmpty()` | teléfono opcional no vacío | CP-CU15-22 a 26, 28, 29, 56, 57 | CP-CU15-27 |
| `!correo.isEmpty() && !CORREO.matcher(correo).matches()` | correo no vacío con formato inválido | CP-CU15-32, 34 | CP-CU15-30, 31, 33 |
| teléfono | patrón completo no válido | CP-CU15-28, 29 | CP-CU15-22, 23 |
| teléfono | cantidad de dígitos menor que 7 | CP-CU15-24 | CP-CU15-22, 23 |
| teléfono | cantidad de dígitos mayor que 15 | CP-CU15-25 | CP-CU15-22, 23 |
| correo | patrón completo no válido | CP-CU15-32, 34 | CP-CU15-30, 33 |
| `RepositorioPacientesMemoria.crear` | id ya existente | Sin CP directo; el servicio genera UUID único | Sin CP directo |
| `RepositorioPacientesMemoria.crear` | DNI ya asociado | CP-CU15-39 | CP-CU15-01 |
| `modificar` | id vacío | CP-CU15-42 | CP-CU15-40 |
| `RepositorioPacientesMemoria.actualizar` | paciente inexistente | CP-CU15-41 | CP-CU15-40 |
| `RepositorioPacientesMemoria.actualizar` | paciente dado de baja | CP-CU15-43 | CP-CU15-40 |
| `RepositorioPacientesMemoria.actualizar` | DNI pertenece a otro id | CP-CU15-44 | CP-CU15-40 |
| `RepositorioPacientesMemoria.actualizar` | DNI cambiado respecto del actual | CP-CU15-55 | CP-CU15-40 |
| `darDeBaja` | id vacío | CP-CU15-49 | CP-CU15-46 |
| `RepositorioPacientesMemoria.darDeBaja` | paciente inexistente | CP-CU15-47 | CP-CU15-46 |
| `RepositorioPacientesMemoria.darDeBaja` | paciente ya dado de baja | CP-CU15-48 | CP-CU15-46 |
| `consultar` | id vacío | CP-CU15-53 | CP-CU15-50 |
| `RepositorioPacientesMemoria.buscarPorId` | no encuentra el id | CP-CU15-52 | CP-CU15-50, 51 |

### 5.2. Cortocircuito y MC/DC

`valor == null || valor.isBlank()` en `exigirTexto`:

- CP-CU15-09: A=true; B no se evalúa.
- CP-CU15-08: A=false, B=true.
- CP-CU15-01: A=false, B=false.

`datos.fechaNacimiento() == null || datos.fechaNacimiento().isAfter(LocalDate.now(reloj))`:

- CP-CU15-18: A=true; B no se evalúa.
- CP-CU15-19: A=false, B=true.
- CP-CU15-20 y CP-CU15-21: A=false, B=false.

Teléfono compuesto:

- `!TELEFONO.matcher(telefono).matches()` se cubre por CP-CU15-28.
- Cantidad menor que 7 se cubre por CP-CU15-24.
- Cantidad mayor que 15 se cubre por CP-CU15-25.
- El caso CP-CU15-22 conserva las tres condiciones falsas para el camino válido.

MC/DC requiere que se distingan la independencia de cada término, no solo la combinación completa. Los casos anteriores establecen los pares necesarios para nulo/blanco, fecha nula/futura/presente, patrón telefónico y límites numéricos.

## 6. Trazabilidad JUnit

| CP | Clase JUnit | Método JUnit |
| --- | --- | --- |
| CP-CU15-01 a CP-CU15-39, CP-CU15-56 y CP-CU15-57 | `CU15GestionPacientesParametrizadaTest` | `darDeAlta` |
| CP-CU15-40 a CP-CU15-45 | `CU15GestionPacientesParametrizadaTest` | `modificar` |
| CP-CU15-46 a CP-CU15-53 | `CU15GestionPacientesParametrizadaTest` | `bajaYConsulta` |
| CP-CU15-54 | `CU15GestionPacientesParametrizadaTest` | `cp541ListaTodosLosPacientesActivosYDeBajaOrdenados` |
| CP-CU15-55 | `CU15GestionPacientesParametrizadaTest` | `cp55CambiarDniLiberaElAnteriorParaUnAltaNueva` |

## 7. Dependencias y posibles defectos

- Dependencia: `Paciente` exige que teléfono, correo y dirección sean no nulos; el servicio los convierte a cadenas vacías antes de construir la entidad.
- Dependencia: la generación de id es `PAC-` más un UUID aleatorio.
- Dependencia: baja de un paciente conserva el registro y permite consultas con `activo=false`.
- HTTP: existe una prueba integrada del ciclo completo en `GestionPacientesClienteServidorIntegracionTest.gestionaElCicloDelPacienteYAplicaLaAutorizacion`, que cubre alta, consulta, modificación, listado, baja, baja doble, duplicado y acceso de paciente.
- HTTP: existe una prueba integrada de datos inválidos y falta de autenticación en `GestionPacientesClienteServidorIntegracionTest.rechazaDatosInvalidosYFaltaDeAutenticacion`.
- Cliente: existe integración real mediante `ClienteGestionPacientesHttp` en `GestionPacientesClienteServidorIntegracionTest`.
- Hueco: no hay pruebas parametrizadas específicas de CU15 para estos casos HTTP ni para los límites por campo del servicio.
- Hueco: no hay una tabla aislada de pruebas de `PacientesHttpHandler`; las pruebas existentes no cubren expresamente el tamaño de cuerpo, campos extra, tipos de contenido, rutas, métodos no permitidos ni todos los límites individuales.
- Hueco: no existe evidencia equivalente de `ClienteGestionPacientesHttp` para validación previa de URL, token, id, DNI, nombres, fecha y demás campos antes de enviar.
- Nota: `trim()` recorta espacios y saltos de línea situados en los extremos antes de validar longitud y caracteres de control; solo un salto de línea interior provoca `IllegalArgumentException` en `validarCampo` u `opcional`.

## 8. Ejecución

- Fecha: 12/12/2026.
- Clase aislada: `mvn -B -pl servidor test -Dtest=CU15GestionPacientesParametrizadaTest`
- Resultado aislado: `BUILD SUCCESS`; 79 pruebas ejecutadas, 0 fallos, 0 errores y 0 omitidas.
- Verificación completa: `mvn -B clean verify`
- Resultado completo: `BUILD SUCCESS`; la clase CU15 ejecutó 79 pruebas, con 0 fallos, 0 errores y 0 omitidas.
