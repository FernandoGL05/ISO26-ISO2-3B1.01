# CU22: Configurar horarios operativos (`RF22`)

## 1. Contexto y análisis

CU22 permite al administrador del sistema configurar, consultar, listar, modificar, activar o desactivar y eliminar las franjas horarias operativas de salas, equipos y médicos, evitando solapamientos dentro de un mismo recurso y día de la semana, y sirviendo como fuente horaria compartida para la consulta de disponibilidad (`CU11`), la generación de agendas diarias (`CU17`) y la citación (`CU16`).

- Actor principal: administrador (`Rol.ADMINISTRADOR`).
- Precondición: sesión válida de CU01 (`AutenticadorSesion`) con rol `ADMINISTRADOR`.
- Postcondición de éxito: horario operativo almacenado con identificador único, categoría (`SALA`, `EQUIPO`, `MEDICO`), recurso, día de la semana, franja horaria (`horaInicio < horaFin`), duración de hueco (`1..1440` min) y estado activo/inactivo, auditado en CU25.
- Trazabilidad: issues #75 y #78; PR #61; decisión `D-031`. Iteración IT3 (documentación retrospectiva añadida sobre la base `ffad8fb`).

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar operación sobre horarios]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol ADMINISTRADOR?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Crear / Actualizar / Cambiar estado --> H[Introducir datos de franja u operación]
    H --> I{Parámetros y JSON válidos?}
    I -- No --> J[Rechazar solicitud: 400]
    I -- Sí --> K{Horario existente en PUT o PATCH?}
    K -- No --> L[Devolver 404 y auditar]
    K -- Sí --> M{Id duplicado en alta o solapamiento activo?}
    M -- Sí --> N[Rechazar conflicto: 409 y auditar]
    M -- No --> O[Guardar HorarioOperativo en RepositorioHorarios]
    O --> P[Auditar éxito y devolver 201 o 200]
    G -- Listar o Detalle --> Q{Horario encontrado si es detalle?}
    Q -- Sí --> R[Devolver 200]
    Q -- No --> L
    G -- Eliminar --> S{Horario existente?}
    S -- No --> L
    S -- Sí --> T[Eliminar por id, auditar y devolver 204]
    D --> U([Fin])
    F --> U
    J --> U
    L --> U
    N --> U
    P --> U
    R --> U
    T --> U
```

El flujo recoge las decisiones funcionales de CU22; el control de concurrencia mediante métodos sincronizados en `ServicioHorarios` garantiza que dos altas o reactivaciones simultáneas no puedan generar franjas activas solapadas para un mismo recurso y día.

## 2. Operaciones y contrato HTTP

Todas las operaciones exigen `Authorization: Bearer <token>` válida con rol `ADMINISTRADOR`.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/horarios` | Crea una franja horaria operativa: `201 Created` |
| `GET` | `/api/horarios` | Lista horarios (filtros `?tipoRecurso=`, `?recursoId=`, `?soloActivos=`): `200 OK` |
| `GET` | `/api/horarios/{id}` | Consulta un horario por identificador: `200 OK` / `404` |
| `PUT` | `/api/horarios/{id}` | Actualiza los datos de la franja horaria: `200 OK` |
| `PATCH` | `/api/horarios/{id}/estado` | Activa o desactiva mediante `{"activo":true\|false}`: `200 OK` |
| `DELETE` | `/api/horarios/{id}` | Elimina un horario existente: `204 No Content` |

Errores principales: `400` entrada/JSON inválido; `401` sesión ausente o inválida; `403` rol distinto de `ADMINISTRADOR`; `404` horario no encontrado; `405` método no permitido; `409` identificador duplicado o solapamiento horario activo.

## 3. Reglas de negocio

- `id` y `recursoId` son obligatorios tras `trim()`; `tipoRecurso` (`SALA`, `EQUIPO`, `MEDICO`) y `diaSemana` (`DayOfWeek`) no pueden ser nulos.
- `horaInicio` debe ser estrictamente anterior a `horaFin` (`horaInicio.isBefore(horaFin)`).
- `duracionHuecoMinutos` debe estar entre `1` y `1440` minutos.
- No pueden coexistir dos horarios con el mismo `id`, ni dos horarios **activos** del mismo `(tipoRecurso, recursoId, diaSemana)` cuyas franjas se solapen (`horaInicio < otro.horaFin && otro.horaInicio < horaFin`).
- Un horario desactivado (`activo = false`) no produce solapamiento, pero al reactivarse (`PATCH /estado`) vuelve a comprobarse frente a los horarios activos del mismo recurso y día.
- Los rechazos de autorización (`403`), errores de validación/conflicto y mutaciones exitosas quedan auditados en `ServicioAuditoria` (`CU25`).

## 4. Diseño: secuencia de creación

```mermaid
sequenceDiagram
    actor A as Administrador
    participant C as ClienteHorariosHttp
    participant H as HorariosHttpHandler
    participant AU as AutorizadorHorarios
    participant S as ServicioHorarios
    participant R as RepositorioHorarios
    participant U as ServicioAuditoria
    A->>C: crearHorario(datos)
    C->>H: POST /api/horarios + Bearer
    H->>AU: autorizar(cabecera)
    AU-->>H: Autorizacion
    alt Sesión ausente o inválida
        H-->>C: 401
    else Rol distinto de ADMINISTRADOR
        H->>U: registrar rechazo (exito=false)
        H-->>C: 403
    else Administrador autorizado
        H->>H: Parsear JSON con JsonHorarios
        alt JSON o formato inválido
            H->>U: registrar fallo
            H-->>C: 400
        else JSON válido
            H->>S: configurarHorario(datos)
            S->>S: Validar HorarioOperativo
            alt Parámetros fuera de rango o horaInicio >= horaFin
                S-->>H: IllegalArgumentException
                H->>U: registrar fallo
                H-->>C: 400
            else Datos válidos
                S->>R: buscarPorId(id) y buscarPorRecurso(...)
                alt Id duplicado o solapamiento activo
                    S-->>H: IllegalStateException
                    H->>U: registrar conflicto
                    H-->>C: 409
                else Sin conflicto
                    S->>R: guardar(copia HorarioOperativo)
                    R-->>S: Guardado
                    S-->>H: HorarioOperativo
                    H->>U: registrar CREAR_HORARIO
                    H-->>C: 201 JSON de horario
                end
            end
        end
    end
    C-->>A: HorarioCliente
```

`JsonHorarios` realiza la conversión JSON y `AutorizadorHorarios.porSesion(AutenticadorSesion)` reutiliza la autenticación común de CU01.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteHorariosHttp {
        +crearHorario(...) HorarioCliente
        +actualizarHorario(...) HorarioCliente
        +cambiarEstado(id, activo) HorarioCliente
        +consultarHorario(id) HorarioCliente
        +listarHorarios(tipoRecurso, recursoId, soloActivos) List
        +eliminarHorario(id)
    }
    class HorariosHttpHandler {
        +registrarEn(server, servicio, autorizador, auditoria)
        +handle(exchange)
    }
    class JsonHorarios
    class AutorizadorHorarios {
        <<interface>>
        +autorizar(cabecera) Autorizacion
    }
    class AutenticadorSesion
    class ServicioAuditoria
    class ServicioHorarios {
        +configurarHorario(...) HorarioOperativo
        +actualizarHorario(...) HorarioOperativo
        +cambiarEstado(id, activo) HorarioOperativo
        +eliminarHorario(id)
        +consultarPorId(id) Optional
        +listarHorarios(tipoRecurso, recursoId, soloActivos) List
    }
    class ServicioAgendas {
        +consultarDisponibilidadConHorarios(medicoId, tipoPrueba, desde, hasta) List
    }
    class RepositorioHorarios {
        <<interface>>
        +guardar(horario) HorarioOperativo
        +buscarPorId(id) Optional
        +listarTodos() List
        +buscarPorRecurso(tipoRecurso, recursoId) List
        +eliminarPorId(id)
    }
    class RepositorioHorariosMemoria
    class HorarioOperativo {
        -String id
        -TipoRecursoHorario tipoRecurso
        -String recursoId
        -DayOfWeek diaSemana
        -LocalTime horaInicio
        -LocalTime horaFin
        -int duracionHuecoMinutos
        -boolean activo
        -String observaciones
        +seSolapaCon(otro) boolean
    }
    class TipoRecursoHorario {
        <<enumeration>>
        SALA
        EQUIPO
        MEDICO
    }
    ClienteHorariosHttp ..> HorariosHttpHandler : HTTP JSON
    HorariosHttpHandler ..> JsonHorarios : serializa y parsea
    HorariosHttpHandler --> AutorizadorHorarios
    AutorizadorHorarios ..> AutenticadorSesion : porSesion
    HorariosHttpHandler --> ServicioAuditoria
    HorariosHttpHandler --> ServicioHorarios
    ServicioHorarios --> RepositorioHorarios
    ServicioAgendas --> RepositorioHorarios : consulta franjas activas
    RepositorioHorariosMemoria ..|> RepositorioHorarios
    RepositorioHorariosMemoria --> HorarioOperativo : almacena copias
    ServicioHorarios ..> HorarioOperativo : crea y valida
    HorarioOperativo --> TipoRecursoHorario
```

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza `AutenticadorSesion` y el control de rol `Rol.ADMINISTRADOR`. |
| CU25 | Registra auditoría de configuraciones, eliminaciones, errores y accesos `403`. |
| CU11 | `ServicioAgendas.consultarDisponibilidadConHorarios(...)` consulta los horarios activos del médico. |
| CU17 | `ServicioAgendasDiarias` genera los huecos diarios a partir de `RepositorioHorarios`. |
| CU16 | `ServicioGestionCitas` valida que las citas asignadas o reprogramadas encajen en un horario activo. |

La persistencia es en memoria (`RepositorioHorariosMemoria` con `ConcurrentHashMap` y copias defensivas).

## 7. Pruebas y trazabilidad

- Diseño de pruebas: [CU22-diseno-pruebas.md](pruebas/CU22-diseno-pruebas.md) (`23` casos parametrizados `CP-CU22-01`..`23` en `CU22HorariosParametrizadaTest`).
- Cobertura adicional: `HorarioOperativoTest`, `ServicioHorariosTest` (incluye prueba concurrente con `CountDownLatch`), `ServicioAgendasTest`, `HorariosHttpHandlerTest`, `ClienteHorariosHttpTest` y `HorariosIntegracionTest`.
- Validación registrada en `CU22-diseno-pruebas.md` (08/12/2026 sobre `c6c2b02`, versiones `1.2.0` / `0.2.0-SNAPSHOT`): `mvn -B clean verify`, `BUILD SUCCESS` (`458` pruebas de servidor y `75` de cliente, cobertura JaCoCo cumplida). Esta documentación retrospectiva de diagramas no modifica código ni versiones según `D-027`.
