# CU15: Gestión de pacientes

CU15 permite al personal de admisión dar de alta un paciente, consultar pacientes, modificar sus datos y darles de baja. Se implementa sobre la API HTTP/JSON existente y comparte la autenticación de CU01. Solo una sesión válida con rol `ADMISION` puede utilizar las operaciones.

## Endpoints

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/pacientes` | Da de alta y devuelve `201 Created` con el registro y su identificador. |
| `GET` | `/api/pacientes` | Devuelve todos los registros, incluidos los dados de baja. |
| `GET` | `/api/pacientes/{id}` | Consulta un registro existente. |
| `PUT` | `/api/pacientes/{id}` | Sustituye sus datos editables. |
| `DELETE` | `/api/pacientes/{id}` | Da de baja lógicamente el registro; devuelve `activo: false`. |

Todas las peticiones incluyen `Authorization: Bearer <token>`. Las altas y modificaciones reciben JSON con `dni`, `nombre`, `apellidos` y `fechaNacimiento` obligatorios; `telefono`, `correo` y `direccion` son opcionales. La fecha usa el formato ISO `YYYY-MM-DD`.

Los DNIs y NIEs se normalizan a mayúsculas y se valida su letra de control. También se validan fecha de nacimiento no futura, longitudes, formato de correo y teléfono y unicidad de DNI. La baja conserva el registro y el DNI para mantener su trazabilidad; no elimina una cuenta de autenticación ni permite modificar o dar de baja dos veces un registro ya inactivo.

Respuestas de error principales: `400` para datos inválidos, `401` para sesión ausente o inválida, `403` para un rol distinto de admisión, `404` para un paciente inexistente, `409` para DNI duplicado o conflicto de estado, `413` para cuerpos superiores a 16 KiB y `415` para un tipo de contenido distinto de JSON.

## Concurrencia y persistencia

El repositorio en memoria sincroniza las operaciones de alta, modificación y baja junto con el índice de DNI, evitando duplicados bajo peticiones concurrentes. Los datos se conservan solo durante la vida del servidor. Las pruebas cubren la carrera por el mismo DNI, validaciones y el recorrido cliente-servidor con sesión real de admisión.
