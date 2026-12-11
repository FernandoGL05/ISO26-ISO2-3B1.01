# CU25 — Diseño de pruebas (RF25: Auditoría de actividades y accesos)

Diseño de pruebas del registro y consulta de eventos de auditoría, de acuerdo con D-025.

## a. Valores de prueba

| Parámetro | Clases de equivalencia | Valores seleccionados |
| --- | --- | --- |
| Resultado del evento | Operación correcta; operación rechazada. | `exito=true`, motivo `OK`; `exito=false`, motivo `PROHIBIDO` o `NO_AUTENTICADO`. |
| Recurso auditado | Recurso clínico; configuración; consulta de auditoría. | `HISTORIAL_CLINICO`, `ROL`, `AUDITORIA`. |
| Credencial de consulta | Ausente; inválida; sesión válida sin permiso; sesión con permiso. | Sin `Authorization`; token desconocido; paciente; administrador. |
| Método / ruta | Método permitido y ruta válida; método o ruta no admitidos. | `GET /api/auditoria`; `POST`; ruta desconocida. |

## b. Combinación

Los tipos de credencial se prueban uno por uno para verificar el estado HTTP y el motivo auditado. Los registros de éxito y rechazo se combinan con distintos tipos de recurso para asegurar que la metadata se conserva. Se comprueba que una consulta autorizada devuelve registros y que los rechazos no revelan información de los registros.

## c. Tabla de casos

| Caso | Entrada / precondición | Resultado esperado |
| --- | --- | --- |
| `CP-CU25-01` | Registrar una operación correcta con fecha fija | Se almacenan fecha, usuario, resultado, origen, operación y recurso. |
| `CP-CU25-02` | Registrar un rechazo de autorización | Se almacenan `exito=false` y el motivo; no se añade token ni cuerpo de petición. |
| `CP-CU25-03` | Consultar todos los registros | Se obtiene una lista no modificable por el llamador. |
| `IT-CU25-01` | GET sin cabecera de autorización | HTTP `401`; se registra `NO_AUTENTICADO`. |
| `IT-CU25-02` | GET con token inválido | HTTP `401`; se registra `NO_AUTENTICADO`. |
| `IT-CU25-03` | GET con sesión válida sin `CONSULTAR_AUDITORIA` | HTTP `403`; se registra `PROHIBIDO` con el usuario identificado. |
| `IT-CU25-04` | GET con permiso de consulta y registros existentes | HTTP `200`; JSON incluye los registros y la consulta queda auditada. |
| `IT-CU25-05` | POST a `/api/auditoria` | HTTP `405`; se indica `Allow: GET`. |
| `IT-CU25-06` | GET a una ruta desconocida o con parámetros | HTTP `404` o `400`, respectivamente. |

## d. Caja blanca

| Condición prevista | Caso verdadero | Caso falso |
| --- | --- | --- |
| No hay credencial o no es válida | `IT-CU25-01`, `IT-CU25-02` | `IT-CU25-03`, `IT-CU25-04` |
| El usuario no tiene permiso de consulta | `IT-CU25-03` | `IT-CU25-04` |
| El método no es GET | `IT-CU25-05` | `IT-CU25-04` |
| El evento es un rechazo | `CP-CU25-02` | `CP-CU25-01` |

## e. Ejecución

- **Fecha:** 2026-12-11.
- **Rama:** `docs/cu24-analisis-diseno`.
- **Comando:** `mvn -B clean verify`.
- **Resultado:** `BUILD SUCCESS` en servidor y cliente. Las pruebas focalizadas de CU24 y CU25 ejecutaron 14 casos, sin fallos ni errores.
- **Pruebas parametrizadas de autorización:** `AuditoriaHttpHandlerIntegracionTest`.
