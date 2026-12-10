# CU16: Gestionar citas (`RF16`)

CU16 permite a Admisión asignar, reprogramar y cancelar citas. Las operaciones se exponen mediante la API HTTP/JSON y requieren una sesión válida con rol `ADMISION` (CU01).

## Operaciones y endpoints

Todas las peticiones incluyen `Authorization: Bearer <token>`. Las operaciones con cuerpo lo reciben como `application/json`.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/gestion-citas` | Asigna una cita y devuelve `201 Created` con sus datos. |
| `PUT` | `/api/gestion-citas/{id}/reprogramacion` | Reprograma una cita y devuelve `200 OK` con sus datos actualizados. |
| `POST` | `/api/gestion-citas/{id}/cancelacion` | Cancela una cita y devuelve `200 OK` con su estado actualizado. No admite cuerpo. |

El alta recibe exactamente `{pacienteId, medicoId, tipoPrueba, fechaHora, duracionMinutos}`. La reprogramación recibe exactamente `{fechaHora}`. `fechaHora` es una cadena ISO-8601 que se interpreta como `LocalDateTime` (sin zona horaria); `duracionMinutos` es un entero. Las respuestas incluyen `id`, `tipoPrueba`, `fechaHora` y `estado`.

## Reglas de negocio

- `pacienteId`, `medicoId` y `tipoPrueba` son obligatorios y no pueden estar vacíos ni contener solo espacios. No se comprueba que esos identificadores existan en otros registros.
- La fecha debe ser posterior al momento actual. Al asignar, la duración debe estar entre 1 y 1440 minutos, ambos incluidos.
- Al asignar o reprogramar, la franja completa debe estar dentro de una franja activa de horario operativo del médico correspondiente. Una cita reprogramada conserva la duración de la cita original.
- No se permite asignar ni reprogramar una cita que solape un bloqueo activo de la agenda del médico. Los bloqueos anulados y los bloqueos de otro médico no interfieren.
- No se permite solapar citas no canceladas del mismo paciente o médico; los intervalos contiguos sí se permiten. Las citas canceladas no cuentan como conflicto. Si una cita relacionada que impide comprobar el intervalo no tiene duración, la operación entra en conflicto.
- Una cita nueva queda en estado `PROGRAMADA`. Solo se puede reprogramar una cita `PROGRAMADA` o `CONFIRMADA`; se conserva su estado, identificador y demás datos. Para comprobar disponibilidad, la cita reprogramada se excluye de la búsqueda de conflictos.
- Se puede cancelar cualquier cita salvo las que están en estado `REALIZADA`. Desde `PROGRAMADA` o `CONFIRMADA` pasa a `CANCELADA`; una cita ya `CANCELADA` puede volver a cancelarse y permanece en ese estado.
- Los estados del dominio son `PROGRAMADA`, `CONFIRMADA`, `REALIZADA` y `CANCELADA`. CU16 crea citas `PROGRAMADA`, conserva `CONFIRMADA` al reprogramar y cambia a `CANCELADA` al cancelar; no ofrece endpoints para confirmar o marcar una cita como realizada.

Errores HTTP: `400` para datos inválidos, fechas no válidas o parámetros de consulta no admitidos; `401` para sesión ausente o inválida; `403` para un rol distinto de admisión; `404` para una ruta o cita inexistente; `405` para un método no permitido; `409` para conflictos de estado o disponibilidad; `413` para cuerpos superiores a 16 KiB y `415` si falta el tipo de contenido JSON o no es admitido.

## Componentes

- **Servidor:** `GestionCitasHttpHandler`, `ServicioGestionCitas`, `Cita`, `EstadoCita`, `RepositorioCitasMemoria`, `RepositorioHorariosMemoria` y `RepositorioBloqueosAgendaMemoria`, registrados o compartidos desde `ServidorHTTP`/`AplicacionServidor`.
- **Cliente:** `ClienteGestionCitasHttp` (`cliente.cu16`).
- **Reutiliza:** `RepositorioCitas`, `RepositorioHorarios` (CU22), `RepositorioBloqueosAgenda` (CU17), `AutenticadorSesion` (CU01) y `ServicioAuditoria` (CU25).

## Pruebas

- Diseño: [`docs/pruebas/CU16-diseno-pruebas.md`](pruebas/CU16-diseno-pruebas.md).
- Implementación: `CU16GestionCitasParametrizadaTest` cubre asignación, reprogramación y cancelación en servicio, valida formatos HTTP y prueba explícitamente horarios operativos y bloqueos activos, anulados o ajenos.

## Limitaciones

- Las citas se conservan en memoria durante la vida del servidor.
- La disponibilidad de CU16 considera citas existentes, horarios operativos activos del médico y bloqueos activos de agenda. Las citas y bloqueos se pierden al reiniciar el servidor.
- Una cita debe caber entera dentro de un único horario operativo; no puede abarcar dos horarios contiguos (por ejemplo, 08:00-12:00 y 12:00-16:00).
- Las citas que cruzan la medianoche no se comprueban contra los bloqueos del día siguiente; solo se consultan los del día de inicio.
- El servicio comprueba que los identificadores de paciente, médico y tipo de prueba tengan contenido; no verifica su existencia ni la disponibilidad en un catálogo de pruebas.
