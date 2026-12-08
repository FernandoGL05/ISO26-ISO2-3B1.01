# CU22 — Configurar horarios (RF22)

## Objetivo
Permitir al actor **Administrador** configurar, consultar, actualizar, activar/desactivar y eliminar las franjas horarias operativas de salas, equipos y médicos, evitando solapamientos dentro de un mismo recurso y día de la semana, e integrando dicha configuración con el cálculo de disponibilidad en agendas (`ServicioAgendas`).

## Componentes implementados

### Servidor
- **Dominio**:
  - `TipoRecursoHorario` (`SALA`, `EQUIPO`, `MEDICO`).
  - `HorarioOperativo` (`id`, `tipoRecurso`, `recursoId`, `diaSemana`, `horaInicio < horaFin`, `duracionHuecoMinutos` en `[1, 1440]`, `activo`, `observaciones`, detección de solapamientos `seSolapaCon`).
- **Persistencia**:
  - `RepositorioHorarios` y `RepositorioHorariosMemoria` (`ConcurrentHashMap` con copias defensivas y orden determinista).
- **Servicio**:
  - `ServicioHorarios` con métodos `synchronized` (`configurarHorario`, `actualizarHorario`, `cambiarEstado`, `eliminarHorario`, `consultarPorId`, `listarHorarios`).
  - Integración en `ServicioAgendas`: constructor adicional `ServicioAgendas(RepositorioCitas, RepositorioHorarios)` y operación `consultarDisponibilidadConHorarios(medicoId, tipoPrueba, desde, hasta)` que restringe los huecos libres a las franjas activas del médico en ese día de la semana.
- **API HTTP y seguridad**:
  - `AutorizadorHorarios.porSesion(AutenticadorSesion)` exigiendo rol `Rol.ADMINISTRADOR`.
  - `HorariosHttpHandler` en `/api/horarios` (`GET`, `POST`, `PUT`, `PATCH /{id}/estado`, `DELETE`) con registro de auditoría mediante `ServicioAuditoria` (CU25).
  - Cableado en `ServidorHTTP.registrarHorarios(...)` y `AplicacionServidor.crearPorDefecto(...)`.

### Cliente
- `ClienteHorariosHttp`: cliente Java HTTP (`AutoCloseable`) para operar contra `/api/horarios` usando token Bearer de sesión.

## Reglas y contratos
- Solo el rol `ADMINISTRADOR` está autorizado (`401` si no hay sesión válida, `403` con auditoría si el rol no es administrador).
- No se permiten identificadores duplicados ni dos horarios activos que se solapen en `(tipoRecurso, recursoId, diaSemana)` (`409 Conflict`).
- Un horario desactivado (`activo = false`) no produce conflicto de solapamiento, pero al reactivarlo (`PATCH /api/horarios/{id}/estado`) vuelve a validarse contra las franjas activas existentes.
