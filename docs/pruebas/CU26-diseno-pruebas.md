# Diseño de pruebas · CU26 Configurar integraciones hospitalarias

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU26 · RF26 (configurar la integración con los sistemas hospitalarios externos), RT05 y RT06 |
| Iteración | IT6 (cierre de la iteración) |
| Módulo y nivel | servidor · unitario y de integración entre servicio y repositorio |
| Responsable | Ernesto Morales Mora |
| Issues | #122 (servidor), #123 (cliente) |
| Fecha de diseño | 11/12/2026, antes de integrar el caso de uso |
| Versión | servidor y cliente 1.6.0 (cierre de la IT6, D-036) |
| Clase JUnit | `servidor/src/test/java/.../servidor/servicio/CU26IntegracionesParametrizadaTest.java` |

Los resultados esperados salen de RF26, RT05, RT06 y de la decisión D-038. No salen de lo que devuelve el código.

## 1. Precondiciones y datos iniciales

- **Reloj fijo:** hoy es el 11/12/2026 a las 10:00. El usuario que hace los cambios es `admin-1` (o `admin-2` en las modificaciones).
- **Datos de partida:** ya existe la integración «PACS Hospital General» (`RIS_PACS`, `DICOM`, `https://pacs.sescam.es/dicomweb`, 30 s), inactiva y en versión 1.
- **Datos que añaden las tablas 3 a 5:**
  - «HCE Principal» (`HCE`, `FHIR`), inactiva;
  - «PACS Respaldo» (`RIS_PACS`, `HL7`), que en la tabla 4 está activa.
- **Fuera de este diseño:** el control de acceso (solo `ADMINISTRADOR`), la auditoría, los códigos HTTP y el formato JSON. Se prueban en `IntegracionesHttpHandlerTest` y en la integración con el servidor real (`IntegracionesIntegracionTest`).

## 2. Valores de prueba

Abreviaturas de la columna Técnica: CE son clases de equivalencia, VL valores límite y CE-error conjetura de errores.

| Entrada o condición | Clase | Válida/inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `nombre` | 1 a 100 caracteres | Válida | `A` (1), `HCE Toledo`, 100 caracteres | VL / CE |
| | Más de 100 caracteres | Inválida | 101 caracteres | VL |
| | Nulo, vacío o solo espacios | Inválida | `null`, `""`, `"   "` | CE / VL / CE-error |
| | Con espacios alrededor | Válida (se recortan) | `"  RIS Norte  "` | CE-error |
| | Repetido, con o sin mayúsculas | Inválida (conflicto) | `PACS Hospital General`, `pacs hospital general` | CE / CE-error |
| `sistema` × `protocolo` | Combinación admitida (D-038) | Válida | 8 combinaciones | CE (todas las combinaciones) |
| | Combinación no admitida | Inválida | 12 combinaciones | CE (todas las combinaciones) |
| | Sistema o protocolo nulo | Inválida | `null` | CE |
| `urlEndpoint` | `https` con servidor | Válida | `https://hce.sescam.es/hl7`, `HTTPS://…` (mayúsculas) | CE / CE-error |
| | Hasta 500 caracteres | Válida | 500 caracteres | VL |
| | Más de 500 caracteres | Inválida | 501 caracteres | VL |
| | Otro esquema | Inválida | `http://…`, `ftp://…` | CE |
| | Sin servidor | Inválida | `https:///solo-ruta` | CE-error |
| | Con usuario y contraseña | Inválida | `https://usuario:clave@…` | CE-error |
| | Mal formada, nula o vacía | Inválida | `no es una url`, `null`, `""` | CE |
| `timeoutSegundos` | 1 a 120 | Válida | 1, 30, 120 | VL |
| | Fuera de rango | Inválida | 0, 121, -5 | VL |
| Estado al activar o desactivar | Inactiva y sin otra activa del mismo sistema | Válida | H1 | CE |
| | Ya hay otra activa del mismo sistema | Inválida (conflicto) | P1 con P2 activa | CE |
| | Ya está en el estado pedido | Inválida (conflicto) | activar P2, desactivar P1 | CE-error |
| Integración pedida | Existe | Válida | P1, H1 | CE |
| | No existe o identificador nulo | Inválida | `no-existe`, `null` | CE |
| Filtro del listado | Sin filtro o con un sistema | Válida | `null`, `RIS_PACS`, `HCE`, `SSO` (sin resultados) | CE |

## 3. Estrategia de combinación

- **Todas las combinaciones** de sistema y protocolo (4 × 5 = 20 casos, tabla 2), porque la regla de compatibilidad es una tabla y cualquier fila puede estar mal.
- **Each use** para el resto de los campos: cada valor inválido aparece en un caso en el que todos los demás son válidos (tablas 1 y 3).
- **Secuencias de estado** en la tabla 4: activar, desactivar y relevar (desactivar una integración y activar otra del mismo sistema), partiendo de estados distintos.
- **Invariante comprobado en todos los casos de la tabla 4:** nunca hay más de una integración activa por sistema.

## 4. Tabla de casos de prueba

### Tabla 1 · Crear una integración

En los casos correctos se comprueba además lo siguiente:
- el nombre se guarda recortado;
- la integración se crea **inactiva**, en **versión 1**, y queda anotado quién la creó y cuándo;
- ya hay 2 integraciones en total.

En los casos de error se comprueba que sigue habiendo 1.

| Caso | Nombre | Sistema / protocolo | URL | Tiempo de espera | Resultado esperado |
| --- | --- | --- | --- | --- | --- |
| CP-CU26-01 | HCE Toledo | HCE / HL7 | https://hce.sescam.es/hl7 | 30 | Correcto |
| CP-CU26-02 | A (1 carácter) | SSO / OIDC | https://sso.sescam.es | 1 (mínimo) | Correcto |
| CP-CU26-03 | 100 caracteres | SSO / SAML | https://sso.sescam.es/saml | 30 | Correcto |
| CP-CU26-04 | 101 caracteres | SSO / SAML | https://sso.sescam.es/saml | 30 | Error de argumento |
| CP-CU26-05 a 07 | nulo / vacío / espacios | HCE / HL7 | https://hce.sescam.es/hl7 | 30 | Error de argumento |
| CP-CU26-08 | HCE Toledo | nulo / HL7 | https://hce.sescam.es/hl7 | 30 | Error de argumento |
| CP-CU26-09 | HCE Toledo | HCE / nulo | https://hce.sescam.es/hl7 | 30 | Error de argumento |
| CP-CU26-10 y 11 | HCE Toledo | HCE / HL7 | nula / vacía | 30 | Error de argumento |
| CP-CU26-12 | HCE Toledo | HCE / HL7 | http://hce.sescam.es/hl7 | 30 | Error de argumento |
| CP-CU26-13 | HCE Toledo | HCE / HL7 | ftp://hce.sescam.es/hl7 | 30 | Error de argumento |
| CP-CU26-14 | HCE Toledo | HCE / HL7 | https:///solo-ruta (sin servidor) | 30 | Error de argumento |
| CP-CU26-15 | HCE Toledo | HCE / HL7 | https://usuario:clave@hce.sescam.es | 30 | Error de argumento (no se guardan credenciales) |
| CP-CU26-16 | HCE Toledo | HCE / HL7 | no es una url | 30 | Error de argumento |
| CP-CU26-17 | RIS 500 | RIS_PACS / HL7 | 500 caracteres | 30 | Correcto |
| CP-CU26-18 | RIS 501 | RIS_PACS / HL7 | 501 caracteres | 30 | Error de argumento |
| CP-CU26-19 | HCE Toledo | HCE / HL7 | https://hce.sescam.es/hl7 | 0 | Error de argumento |
| CP-CU26-20 | HCE Toledo | HCE / HL7 | https://hce.sescam.es/hl7 | 120 (máximo) | Correcto |
| CP-CU26-21 | HCE Toledo | HCE / HL7 | https://hce.sescam.es/hl7 | 121 | Error de argumento |
| CP-CU26-22 | HCE Toledo | HCE / HL7 | https://hce.sescam.es/hl7 | -5 | Error de argumento |
| CP-CU26-23 | PACS Hospital General | RIS_PACS / HL7 | https://ris.sescam.es/hl7 | 30 | Conflicto (nombre repetido) |
| CP-CU26-24 | pacs hospital general | RIS_PACS / HL7 | https://ris.sescam.es/hl7 | 30 | Conflicto (sin distinguir mayúsculas) |
| CP-CU26-25 | "  RIS Norte  " | RIS_PACS / HL7 | https://ris-norte.sescam.es/hl7 | 30 | Correcto, se guarda «RIS Norte» |
| CP-CU26-26 | Admisión Toledo | GESTION_PACIENTES / FHIR | HTTPS://admision.sescam.es/fhir | 30 | Correcto (esquema en mayúsculas) |
| CP-CU26-27 | SSO HL7 | SSO / HL7 | https://sso.sescam.es | 30 | Error de argumento (protocolo no admitido) |

### Tabla 2 · Protocolos admitidos por cada sistema (todas las combinaciones)

| Sistema | OIDC | SAML | HL7 | FHIR | DICOM |
| --- | --- | --- | --- | --- | --- |
| SSO | CP-CU26-28 ✔ | CP-CU26-29 ✔ | CP-CU26-30 ✘ | CP-CU26-31 ✘ | CP-CU26-32 ✘ |
| HCE | CP-CU26-33 ✘ | CP-CU26-34 ✘ | CP-CU26-35 ✔ | CP-CU26-36 ✔ | CP-CU26-37 ✘ |
| GESTION_PACIENTES | CP-CU26-38 ✘ | CP-CU26-39 ✘ | CP-CU26-40 ✔ | CP-CU26-41 ✔ | CP-CU26-42 ✘ |
| RIS_PACS | CP-CU26-43 ✘ | CP-CU26-44 ✘ | CP-CU26-45 ✔ | CP-CU26-46 ✘ | CP-CU26-47 ✔ |

✔ se crea correctamente; ✘ error de argumento.

### Tabla 3 · Modificar una integración

| Caso | Integración | Nombre | Protocolo | URL | Tiempo | Resultado esperado |
| --- | --- | --- | --- | --- | --- | --- |
| CP-CU26-48 | PACS | PACS Hospital General (el suyo) | HL7 | https://pacs.sescam.es/hl7 | 60 | Correcto, versión 2, mismo sistema |
| CP-CU26-49 | PACS | PACS HGT (nombre nuevo) | DICOM | https://pacs.sescam.es/dicomweb | 30 | Correcto, versión 2 |
| CP-CU26-50 | PACS | pacs hospital general (el suyo, en minúsculas) | DICOM | https://pacs.sescam.es/dicomweb | 30 | Correcto, versión 2 |
| CP-CU26-51 | PACS | HCE Principal (de otra) | DICOM | https://pacs.sescam.es/dicomweb | 30 | Conflicto |
| CP-CU26-52 | PACS | PACS Hospital General | FHIR | https://pacs.sescam.es/fhir | 30 | Error de argumento (RIS_PACS no admite FHIR) |
| CP-CU26-53 | PACS | PACS Hospital General | DICOM | http://pacs.sescam.es/dicomweb | 30 | Error de argumento |
| CP-CU26-54 | PACS | PACS Hospital General | DICOM | https://pacs.sescam.es/dicomweb | 0 | Error de argumento |
| CP-CU26-55 | no existe | — | — | — | — | No encontrada |
| CP-CU26-56 | identificador nulo | — | — | — | — | Error de argumento |
| CP-CU26-57 | HCE | HCE Principal | HL7 | https://hce.sescam.es/hl7 | 45 | Correcto, versión 2 |

En los casos de error se comprueba que PACS sigue con su nombre y en versión 1.

### Tabla 4 · Activar y desactivar

P1 = «PACS Hospital General» (inactiva, v1); P2 = «PACS Respaldo» (`RIS_PACS`, activa, v2); H1 = «HCE Principal» (`HCE`, inactiva, v1).

| Caso | Operación | Integración | Resultado esperado | Activa después | Versión después |
| --- | --- | --- | --- | --- | --- |
| CP-CU26-58 | Activar | H1 | Correcto (no hay otra HCE activa) | sí | 2 |
| CP-CU26-59 | Activar | P1 | Conflicto: P2 ya está activa en RIS_PACS | no | 1 |
| CP-CU26-60 | Activar | P2 | Conflicto: ya está activa | sí | 2 |
| CP-CU26-61 | Desactivar | P2 | Correcto | no | 3 |
| CP-CU26-62 | Desactivar | P1 | Conflicto: ya está inactiva | no | 1 |
| CP-CU26-63 | Desactivar P2 y activar P1 | P1 | Correcto (relevo) | sí | 2 |
| CP-CU26-64 | Activar | no-existe | No encontrada | — | — |
| CP-CU26-65 | Desactivar | identificador nulo | Error de argumento | — | — |

En todos los casos se comprueba que no hay más de una integración RIS_PACS activa.

### Tabla 5 · Listar

Existen «PACS Hospital General» y «PACS Respaldo» (RIS_PACS) y «HCE Principal» (HCE). El orden es por sistema (SSO, HCE, GESTION_PACIENTES, RIS_PACS) y después por nombre.

| Caso | Filtro | Resultado esperado |
| --- | --- | --- |
| CP-CU26-66 | ninguno | HCE Principal; PACS Hospital General; PACS Respaldo |
| CP-CU26-67 | RIS_PACS | PACS Hospital General; PACS Respaldo |
| CP-CU26-68 | HCE | HCE Principal |
| CP-CU26-69 | SSO | lista vacía |

## 5. Caja blanca

| Decisión | Verdadero | Falso |
| --- | --- | --- |
| Texto obligatorio nulo o en blanco | CP-CU26-05 a 07, 10, 11 | CP-CU26-01 |
| `nombre.length() > 100` | CP-CU26-04 | CP-CU26-03 |
| Sistema nulo / protocolo nulo | CP-CU26-08 / 09 | CP-CU26-01 |
| `!sistema.admite(protocolo)` | 12 casos ✘ de la tabla 2, CP-CU26-27, 52 | 8 casos ✔ de la tabla 2 |
| `url.length() > 500` | CP-CU26-18 | CP-CU26-17 |
| URI mal formada (`URISyntaxException`) | CP-CU26-16 | CP-CU26-01 |
| Esquema distinto de `https` | CP-CU26-12, 13, 53 | CP-CU26-01, 26 |
| Sin servidor | CP-CU26-14 | CP-CU26-01 |
| Con usuario y contraseña | CP-CU26-15 | CP-CU26-01 |
| `timeout < 1 \|\| timeout > 120` | CP-CU26-19, 21, 22, 54 | CP-CU26-02, 20 |
| Nombre repetido (sin contar la propia integración) | CP-CU26-23, 24, 51 | CP-CU26-01, 48, 50 |
| Integración inexistente o identificador nulo | CP-CU26-55, 64 / 56, 65 | CP-CU26-48 |
| Ya activa al activar / ya inactiva al desactivar | CP-CU26-60 / 62 | CP-CU26-58 / 61 |
| Otra activa del mismo sistema | CP-CU26-59 | CP-CU26-58, 63 |
| Filtro del listado nulo | CP-CU26-66 | CP-CU26-67 a 69 |

### Comprobación con mutaciones

| Mutación (cambio introducido a propósito) | Casos que la detectan |
| --- | --- |
| Admitir nombres de 101 caracteres | CP-CU26-04 |
| No comprobar la compatibilidad sistema-protocolo | 14 casos (todos los ✘ de la tabla 2, CP-CU26-27 y 52) |
| Que RIS_PACS admita FHIR | CP-CU26-46, 52 |
| Que SSO no admita SAML | CP-CU26-03, 29 |
| Admitir URL de 501 caracteres | CP-CU26-18 |
| Admitir `http` | CP-CU26-12, 53 |
| No comprobar el servidor de la URL | CP-CU26-14 |
| Admitir usuario y contraseña en la URL | CP-CU26-15 |
| Admitir tiempo de espera 0 | CP-CU26-19, 54 |
| Admitir tiempo de espera 121 | CP-CU26-21 |
| No recortar el nombre | CP-CU26-25 |
| Distinguir mayúsculas en el nombre repetido | CP-CU26-24 |
| Contar el propio nombre como repetido al modificar | CP-CU26-48, 50, 57 |
| Crear las integraciones activas | 15 casos (todos los correctos de la tabla 1, entre otros) |
| Permitir varias activas por sistema | CP-CU26-59 |
| Bloquear la activación por una activa de otro sistema | CP-CU26-58 |
| No incrementar la versión al modificar | CP-CU26-48, 49, 50, 57 |
| Ignorar el filtro del listado | CP-CU26-67 a 69, entre otros |

Las 18 mutaciones quedan detectadas.

## 6. Ejecución

| Fecha | Versión | Comando | Resultado |
| --- | --- | --- | --- |
| 11/12/2026 | 1.6.0 | Ejecución local de `CU26IntegracionesParametrizadaTest` | 69 de 69 casos correctos; 18 de 18 mutaciones detectadas |
| 11/12/2026 | 1.6.0 | `mvn -B clean verify` (responsable, antes del PR) | Resultado y cobertura en la descripción del PR y en el CI |
