# Diseño de pruebas · CU01 Iniciar sesión

| Campo | Valor |
| --- | --- |
| Caso de uso / requisito | CU01 · RF01 (iniciar sesión local y SSO, validar sesión y cerrar sesión) |
| Iteración | IT1 (documentación y pruebas retrospectivas en IT10, rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`) |
| Módulo y nivel | servidor · unitario y servicio |
| Responsable | Javier Herreros Pinilla (regularización retrospectiva de equipo) |
| Versión base | servidor y cliente 1.7.0 |
| Clase JUnit parametrizada | `servidor/src/test/java/es/uclm/esi/iso2/B101/servidor/servicio/CU01AutenticacionParametrizadaTest.java` |

## a. Valores de prueba

Abreviaturas de técnica: **CE** (clases de equivalencia), **VL** (valores límite), **CE-error** (conjetura de errores).

| Parámetro / condición | Clase / situación | Válida / Inválida | Valores seleccionados | Técnica |
| --- | --- | --- | --- | --- |
| `username` | Usuario existente y activo | Válida | `"paciente1"`, `"  medico1  "` (recorte) | CE / CE-error |
| `username` | Nulo, vacío o solo espacios | Inválida (`CREDENCIALES_VACIAS`) | `null`, `""`, `"   "` | CE / CE-error |
| `username` | Usuario inexistente | Inválida (`CREDENCIALES_INVALIDAS`) | `"desconocido"` | CE |
| `password` | Contraseña correcta | Válida | `"paciente123"` | CE |
| `password` | Nula, vacía o solo espacios | Inválida (`CREDENCIALES_VACIAS`) | `null`, `""`, `"   "` | CE / CE-error |
| `password` | Contraseña errónea | Inválida (`CREDENCIALES_INVALIDAS`) | `"incorrecta"` | CE |
| Estado de cuenta | Activa (`activo=true`, no bloqueada) | Válida | `paciente1` | CE |
| Estado de cuenta | Desactivada (`activo=false`) | Inválida (`CUENTA_INACTIVA`) | `inactivo1` | CE |
| Estado de cuenta | Bloqueada (`intentosFallidos >= 5`) | Inválida (`CUENTA_BLOQUEADA`) | `bloqueado1` (5 fallos previos) | VL |
| `ssoToken` | Token reconocido en `ProveedorSSOSimulado` | Válida | `"sso-sescam-medico1"` | CE |
| `ssoToken` | Nulo, vacío, espacios o desconocido | Inválida (`SSO_INVALIDO`) | `null`, `""`, `"   "`, `"sso-desconocido"` | CE / CE-error |
| `ssoToken` | Token de usuario existente pero inactivo | Inválida (`CUENTA_INACTIVA`) | `"sso-inactivo"` | CE-error |
| `token` (sesión) | Sesión vigente tras login | Válida | token emitido por `iniciarSesion` | CE |
| `token` (sesión) | Nulo, vacío o inexistente | Inválida | `null`, `""`, `"   "`, `"tok-falso"` | CE / CE-error |

## b. Combinación

Se utiliza estrategia **each-use** y **error único por caso** para `iniciarSesion` y `iniciarSesionSSO`, manteniendo el resto de parámetros y estado del usuario nominales salvo la condición bajo prueba, más casos de validación y cierre de sesión (`validarSesion` / `cerrarSesion`).

## c. Tabla de casos

| Caso | Operación | Entrada 1 (`username` / `ssoToken` / `token`) | Entrada 2 (`password`) | Resultado esperado (según RF01) |
| --- | --- | --- | --- | --- |
| `CP-CU01-01` | `iniciarSesion` | `"paciente1"` | `"paciente123"` | `EXITO` (sesión `PACIENTE`, auditoría `OK`) |
| `CP-CU01-02` | `iniciarSesion` | `"  medico1  "` | `"medico123"` | `EXITO` (sesión `MEDICO`, recorta espacios) |
| `CP-CU01-03` | `iniciarSesion` | `null` | `"paciente123"` | `CREDENCIALES_VACIAS` |
| `CP-CU01-04` | `iniciarSesion` | `""` | `"paciente123"` | `CREDENCIALES_VACIAS` |
| `CP-CU01-05` | `iniciarSesion` | `"   "` | `"paciente123"` | `CREDENCIALES_VACIAS` |
| `CP-CU01-06` | `iniciarSesion` | `"paciente1"` | `null` | `CREDENCIALES_VACIAS` |
| `CP-CU01-07` | `iniciarSesion` | `"paciente1"` | `""` | `CREDENCIALES_VACIAS` |
| `CP-CU01-08` | `iniciarSesion` | `"paciente1"` | `"   "` | `CREDENCIALES_VACIAS` |
| `CP-CU01-09` | `iniciarSesion` | `"desconocido"` | `"clave123"` | `CREDENCIALES_INVALIDAS` |
| `CP-CU01-10` | `iniciarSesion` | `"paciente1"` | `"incorrecta"` | `CREDENCIALES_INVALIDAS` |
| `CP-CU01-11` | `iniciarSesion` | `"inactivo1"` | `"inactivo123"` | `CUENTA_INACTIVA` |
| `CP-CU01-12` | `iniciarSesion` | `"bloqueado1"` | `"bloqueado123"` | `CUENTA_BLOQUEADA` |
| `CP-CU01-13` | `iniciarSesionSSO` | `"sso-sescam-medico1"` | — | `EXITO` (sesión `MEDICO`, origen `SSO`) |
| `CP-CU01-14` | `iniciarSesionSSO` | `null` | — | `SSO_INVALIDO` |
| `CP-CU01-15` | `iniciarSesionSSO` | `""` | — | `SSO_INVALIDO` |
| `CP-CU01-16` | `iniciarSesionSSO` | `"   "` | — | `SSO_INVALIDO` |
| `CP-CU01-17` | `iniciarSesionSSO` | `"sso-desconocido"` | — | `SSO_INVALIDO` |
| `CP-CU01-18` | `iniciarSesionSSO` | `"sso-huerfano"` | — | `CREDENCIALES_INVALIDAS` |
| `CP-CU01-19` | `iniciarSesionSSO` | `"sso-inactivo"` | — | `CUENTA_INACTIVA` |
| `CP-CU01-20` | `validarSesion` / `cerrarSesion` | `"TOKEN_VALIDO"` | — | Vigente `true` antes de logout; `cerrarSesion=true`; inválida después |
| `CP-CU01-21` | `validarSesion` / `cerrarSesion` | `null` | — | Vigente `false`; `cerrarSesion=false` |
| `CP-CU01-22` | `validarSesion` / `cerrarSesion` | `""` | — | Vigente `false`; `cerrarSesion=false` |
| `CP-CU01-23` | `validarSesion` / `cerrarSesion` | `"   "` | — | Vigente `false`; `cerrarSesion=false` |
| `CP-CU01-24` | `validarSesion` / `cerrarSesion` | `"tok-falso"` | — | Vigente `false`; `cerrarSesion=false` |

## d. Caja blanca

| Método | Condición / rama | Caso Verdadero | Caso Falso |
| --- | --- | --- | --- |
| `iniciarSesion` | `if (username == null \|\| isBlank \|\| password == null \|\| isBlank)` | `CP-CU01-03` .. `CP-CU01-08` | `CP-CU01-01` |
| `iniciarSesion` | `if (usuarioOpt.isEmpty())` | `CP-CU01-09` | `CP-CU01-01` |
| `iniciarSesion` | `if (!usuario.isActivo())` | `CP-CU01-11` | `CP-CU01-01` |
| `iniciarSesion` | `if (usuario.estaBloqueado(ahora))` | `CP-CU01-12` | `CP-CU01-01` |
| `iniciarSesion` | `if (!valida)` | `CP-CU01-10` | `CP-CU01-01` |
| `iniciarSesionSSO` | `if (ssoToken == null \|\| ssoToken.isBlank())` | `CP-CU01-14` .. `CP-CU01-16` | `CP-CU01-13` |
| `iniciarSesionSSO` | `if (usernameOpt.isEmpty())` | `CP-CU01-17` | `CP-CU01-13` |
| `iniciarSesionSSO` | `if (usuarioOpt.isEmpty())` | `CP-CU01-18` | `CP-CU01-13` |
| `iniciarSesionSSO` | `if (!usuario.isActivo())` | `CP-CU01-19` | `CP-CU01-13` |
| `cerrarSesion` | `if (sesionOpt.isPresent())` | `CP-CU01-20` | `CP-CU01-21` .. `CP-CU01-24` |

## e. Ejecución

- **Fecha:** `13/12/2026` · **Rama:** `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`
- **Comando:** `mvn -B clean verify` → `BUILD SUCCESS` (`1604` pruebas totales, `0` fallos, `0` errores, `0` omisiones)
- **`servidor` (`1.7.0`):** `Tests run: 1398, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`86,28 %` líneas)
- **`cliente` (`1.7.0`):** `Tests run: 206, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`82,57 %` líneas)
