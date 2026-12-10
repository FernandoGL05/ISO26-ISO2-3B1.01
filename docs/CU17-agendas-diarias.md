# CU17: Gestionar agendas diarias (`RF17`)

CU17 permite a Admisión consultar y gestionar la agenda diaria de cada médico. La agenda se genera a partir de los horarios operativos configurados en CU22 y muestra el estado de cada hueco. Admisión gestiona la agenda bloqueando franjas (ausencias, reuniones, averías) y anulando esos bloqueos. Decisión: D-033.

## Operaciones y endpoints

Todas exigen una sesión válida con rol `ADMISION` (CU01) y se registran en la auditoría (CU25).

| Método | Ruta | Resultado |
| --- | --- | --- |
| `GET` | `/api/agendas/diarias?medicoId=&fecha=AAAA-MM-DD` | Agenda del día: huecos con su estado (`LIBRE`, `OCUPADO`, `BLOQUEADO`) y totales (`200`). Sin horario ese día, la agenda no tiene huecos. |
| `POST` | `/api/agendas/diarias/bloqueos` | Bloquea una franja `{medicoId, fecha, horaInicio, horaFin, motivo}` (`201` / `400` / `409`). |
| `GET` | `/api/agendas/diarias/bloqueos/{id}` | Consulta un bloqueo (`200` / `404`). |
| `POST` | `/api/agendas/diarias/bloqueos/{id}/anulacion` | Anula un bloqueo y libera la franja (`200` / `404` / `409` si ya estaba anulado). |

Errores: `401` sin sesión, `403` con otro rol, `405` método no permitido.

## Reglas de negocio

- La agenda usa solo los horarios **activos** del médico (`tipoRecurso = MEDICO`) para el día de la semana de la fecha.
- Un hueco está `OCUPADO` si tiene una cita no cancelada del médico; si la cita no tiene duración, ocupa la del hueco. La cita tiene prioridad sobre el bloqueo.
- Solo se puede bloquear una franja si: está dentro de un horario activo de ese día, la fecha es hoy o posterior, no se solapa con otro bloqueo activo y no tiene citas (deben reprogramarse antes con CU16). El motivo es obligatorio, de 1 a 200 caracteres.

## Componentes

- **Servidor:** `BloqueoAgenda`, `EstadoHuecoAgenda`, `RepositorioBloqueosAgenda(Memoria)`, `ServicioAgendasDiarias`, `AutorizadorAgendasDiarias`, `JsonAgendasDiarias` y `AgendasDiariasHttpHandler`, registrados en `ServidorHTTP` y `AplicacionServidor`.
- **Cliente:** `ClienteAgendasDiariasHttp` (`cliente.cu17`).
- **Reutiliza:** `RepositorioHorarios` (CU22), `RepositorioCitas`, `AutenticadorSesion` (CU01) y `ServicioAuditoria` (CU25).

## Pruebas

- Diseño: [`docs/pruebas/CU17-diseno-pruebas.md`](pruebas/CU17-diseno-pruebas.md), casos CP-CU17-01 a 42 en `CU17AgendasDiariasParametrizadaTest`.
- Además: `BloqueoAgendaTest`, `ServicioAgendasDiariasTest`, `AgendasDiariasHttpHandlerTest`, `ClienteAgendasDiariasHttpTest` y `AgendasDiariasIntegracionTest` (servidor real con login, horario de CU22, rol no autorizado y auditoría).

## Limitaciones

- Los bloqueos todavía no se aplican en la disponibilidad de CU11 ni en la asignación de citas de CU02 o en la lista de espera (CU18). La asignación y reprogramación de CU16 sí consultan los bloqueos activos y los horarios operativos.
- Persistencia en memoria.
