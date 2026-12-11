# CU24 — Diseño de pruebas (RF24: Gestionar roles y permisos)

Diseño de pruebas para creación, consulta, modificación y eliminación de roles, asignación de permisos del catálogo y asignación de un rol a un usuario, de acuerdo con D-024.

## a. Valores de prueba

| Parámetro | Clases de equivalencia | Valores seleccionados |
| --- | --- | --- |
| Nombre del rol | Disponible; repetido sin distinguir mayúsculas/minúsculas ni espacios exteriores. | `Radiologo`; `RADIOLOGO`; ` radiologo `. |
| Permisos | Permisos del catálogo; valor no reconocido o formato inválido. | `CONSULTAR_CITAS`, `PRESCRIBIR_PRUEBAS`; `NO_EXISTE`; texto vacío. |
| Usuario y rol de asignación | Ambos existentes; usuario o rol inexistente. | `USR-001` y rol válido; identificadores desconocidos. |
| Sesiones tras un cambio de rol | Rol distinto; mismo rol. | Sesión activa antes de la asignación; operación con cambio y sin cambio. |
| Sesiones tras modificar permisos | Permisos distintos; conjunto sin cambios. | Sustituir `PRESCRIBIR_PRUEBAS` por `CONSULTAR_HISTORIAL`; mantener el conjunto actual. |
| Administradores activos | Queda al menos un usuario activo con `GESTIONAR_ROLES`; se intenta quitar el permiso al último. | Dos administradores; uno; usuario inactivo. |

## b. Combinación

Los valores inválidos se prueban individualmente para identificar la regla que los rechaza. Los cambios de rol y permisos se prueban con y sin cambio efectivo, verificando el estado de las sesiones. Las combinaciones de autorización cubren petición sin sesión, sesión válida sin permiso y sesión con permiso suficiente.

## c. Tabla de casos

| Caso | Entrada / precondición | Resultado esperado |
| --- | --- | --- |
| `CP-CU24-01` | Crear un rol con nombre disponible y permisos válidos | Se guarda el rol con identificador y permisos. |
| `CP-CU24-02` | Crear otro rol con el mismo nombre ignorando mayúsculas o espacios exteriores | `IllegalArgumentException`; no se crea un segundo rol. |
| `CP-CU24-03` | Modificar un rol existente con nombre y permisos válidos | Se actualiza el rol. |
| `CP-CU24-04` | Modificar un rol inexistente | `NoSuchElementException`; no hay cambios. |
| `CP-CU24-05` | Asignar un rol existente a un usuario existente | Se actualiza el rol del usuario. |
| `CP-CU24-06` | Asignar un usuario o rol inexistente | `NoSuchElementException`; no se completa la asignación. |
| `CP-CU24-07` | Eliminar rol sin usuarios asignados | El rol deja de existir. |
| `CP-CU24-08` | Eliminar rol asignado a uno o más usuarios | `IllegalStateException`; el rol se conserva. |
| `CP-CU24-09` | Cambiar el rol del usuario | Se invalida su sesión activa. |
| `CP-CU24-10` | Volver a asignar al usuario el mismo rol | No se invalida la sesión por una asignación sin cambio. |
| `CP-CU24-11` | Cambiar los permisos de un rol | Se invalidan las sesiones de los usuarios con ese rol. |
| `CP-CU24-12` | Guardar el mismo conjunto de permisos | No se invalidan sesiones. |
| `CP-CU24-13` | Quitar `GESTIONAR_ROLES` al único administrador activo | `IllegalStateException`; se conserva el permiso. |
| `IT-CU24-01` | Consultar/gestionar sin sesión | HTTP `401`; rechazo auditado. |
| `IT-CU24-02` | Consultar/gestionar con sesión sin permiso | HTTP `403`; rechazo auditado. |
| `IT-CU24-03` | Administrador crea, consulta, modifica y elimina un rol | HTTP `201`, `200`, `200` y `204`; operaciones auditadas. |
| `IT-CU24-04` | Intentar crear rol con nombre duplicado | HTTP `400`; rechazo auditado. |
| `IT-CU24-05` | Asignar un rol a un usuario autenticado previamente | HTTP `200`; la sesión anterior del usuario queda invalidada. |
| `IT-CU24-06` | Cliente llama a cada operación | Envía Bearer, serializa JSON y conserva estado/cuerpo HTTP de respuesta. |
| `IT-CU24-07` | Crear rol con un permiso desconocido o vacío | HTTP `400`; el rol no se crea. |

## d. Caja blanca

| Condición prevista | Caso verdadero | Caso falso |
| --- | --- | --- |
| Nombre duplicado tras normalización | `CP-CU24-02` | `CP-CU24-01` |
| El usuario o el rol no existe | `CP-CU24-04`, `CP-CU24-06` | `CP-CU24-05` |
| El rol tiene usuarios asignados | `CP-CU24-08` | `CP-CU24-07` |
| Cambió el rol o el conjunto de permisos | `CP-CU24-09`, `CP-CU24-11` | `CP-CU24-10`, `CP-CU24-12` |
| Se eliminaría el último administrador activo | `CP-CU24-13` | Dos administradores activos |
| Permiso requerido ausente | `IT-CU24-02` | `IT-CU24-03` |

## e. Ejecución

- **Fecha:** 2026-12-11.
- **Rama:** `docs/cu24-analisis-diseno`.
- **Comando:** `mvn -B clean verify`.
- **Resultado:** `BUILD SUCCESS` en servidor y cliente. Las pruebas focalizadas de CU24 y CU25 ejecutaron 14 casos, sin fallos ni errores.
- **Prueba parametrizada de servicio:** `ServicioGestionRolesParametrizadaTest`.
