# CU16: Gestionar citas (`RF16`)

CU16 permite a Admisión asignar, reprogramar y cancelar citas. Las operaciones se exponen mediante la API HTTP/JSON y requieren una sesión válida con rol `ADMISION` (CU01).

## Análisis

- **Actor principal:** Admisión.
- **Precondición:** sesión válida de CU01 con rol `ADMISION`; para asignar o reprogramar, el médico debe tener horarios operativos activos (CU22).
- **Postcondición de éxito:** la cita queda asignada, reprogramada o cancelada y la operación queda auditada.
- **Trazabilidad:** issues #97 y #98, PR #99, decisión D-034.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1["Rechazar 401"]
    B -- Sí --> C{Rol ADMISION?}
    C -- No --> C1["Auditar rechazo y devolver 403"]
    C -- Sí --> D{Operación}

    D -- Asignar --> E["Indicar paciente, médico, tipo de prueba, fecha y duración"]
    E --> F{Datos válidos y fecha futura?}
    F -- No --> F1["Rechazar: 400"]
    F -- Sí --> G["Validar duración entre 1 y 1440 minutos"]
    G --> H{Duración válida?}
    H -- No --> F1
    H -- Sí --> I["Comprobar horario operativo activo"]
    I --> J{Franja dentro del horario?}
    J -- No --> J1["Rechazar por disponibilidad 409"]
    J -- Sí --> K["Comprobar bloqueos activos"]
    K --> L{Solapa un bloqueo activo?}
    L -- Sí --> J1
    L -- No --> M["Comprobar solapamiento con citas"]
    M --> N{Solapa una cita no cancelada del médico o paciente?}
    N -- Sí --> J1
    N -- No --> O["Crear cita PROGRAMADA, auditar y devolver 201"]

    D -- Reprogramar --> P["Indicar cita y nueva fecha"]
    P --> Q{Cita existente y fecha futura?}
    Q -- No --> Q1["Rechazar 404 o 400"]
    Q -- Sí --> R{PROGRAMADA o CONFIRMADA y con duración?}
    R -- No --> R1["Rechazar por estado o duración 409"]
    R -- Sí --> S["Comprobar horario operativo"]
    S --> T{Nueva franja en horario activo?}
    T -- No --> J1
    T -- Sí --> U["Comprobar bloqueos activos"]
    U --> V{Solapa un bloqueo activo?}
    V -- Sí --> J1
    V -- No --> W["Comprobar solapamientos con otras citas"]
    W --> X{Solapa otra cita?}
    X -- Sí --> J1
    X -- No --> Y["Mover la cita conservando id, duración y estado"]
    Y --> Y1["Auditar y devolver 200"]

    D -- Cancelar --> AA{Existe la cita?}
    AA -- No --> AA1["Rechazar 404"]
    AA -- Sí --> AB{Está REALIZADA?}
    AB -- Sí --> AB1["Rechazar por estado 409"]
    AB -- No --> AC["Pasar a CANCELADA y auditar"]
    AC --> AC1["Devolver 200"]

    B1 --> Z([Fin])
    C1 --> Z
    F1 --> Z
    J1 --> Z
    Q1 --> Z
    R1 --> Z
    AA1 --> Z
    AB1 --> Z
    O --> Z
    Y1 --> Z
    AC1 --> Z
```

El flujo recoge las decisiones de negocio de RF16. Cancelar una cita ya `CANCELADA` permanece sin cambio y devuelve `200`. Los errores técnicos se tratan en el diseño.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class GestionCitasHttpHandler {
        <<boundary>>
        handle(intercambio)
    }
    class ServicioGestionCitas {
        <<control>>
        asignarCita(pacienteId, medicoId, tipoPrueba, fechaHora, duracionMinutos)
        reprogramarCita(citaId, fechaHora)
        cancelarCita(citaId)
    }
    class Cita {
        <<entity>>
        id
        pacienteId
        medicoId
        tipoPrueba
        fechaHora
        duracionMinutos
        estado
    }
    class EstadoCita {
        <<enumeration>>
        PROGRAMADA
        CONFIRMADA
        REALIZADA
        CANCELADA
    }
    class RepositorioCitas {
        <<interface>>
        guardar(cita)
        reservar(cita)
        buscarPorId(id)
        buscarPorPacienteId(pacienteId)
        buscarPorMedicoId(medicoId)
    }
    class RepositorioHorarios {
        <<interface>>
        buscarPorRecurso(tipoRecurso, recursoId)
    }
    class RepositorioBloqueosAgenda {
        <<interface>>
        buscarPorMedicoYFecha(medicoId, fecha)
    }
    class AutenticadorSesion {
        <<boundary>>
        autenticar(cabeceraAutorizacion)
    }
    class ServicioAuditoria {
        <<service>>
        registrar(...)
    }
    GestionCitasHttpHandler --> AutenticadorSesion : autentica
    GestionCitasHttpHandler --> ServicioGestionCitas
    GestionCitasHttpHandler --> ServicioAuditoria : audita
    ServicioGestionCitas --> Cita : crea o modifica
    ServicioGestionCitas --> RepositorioCitas
    ServicioGestionCitas --> RepositorioHorarios
    ServicioGestionCitas --> RepositorioBloqueosAgenda
    Cita --> EstadoCita
```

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

## Diseño

### Secuencia: asignar una cita

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteGestionCitasHttp
    participant H as GestionCitasHttpHandler
    participant Z as AutorizadorGestionCitas
    participant S as ServicioGestionCitas
    participant RH as RepositorioHorarios
    participant RB as RepositorioBloqueosAgenda
    participant RC as RepositorioCitas
    participant J as JsonApiCitas
    participant U as ServicioAuditoria
    A->>C: asignarCita(paciente, medico, tipoPrueba, fechaHora, duracion)
    C->>H: POST /api/gestion-citas + Bearer
    H->>Z: autenticar(cabecera)
    Z-->>H: IdentidadAutenticada o vacío
    alt Sin sesión
        H-->>C: 401
    else Rol distinto de ADMISION
        H->>U: registrar(rechazo)
        H-->>C: 403
    else ADMISION
        H->>H: Validar método, consulta y cuerpo JSON
        alt Petición mal formada
            H-->>C: 400 / 413 / 415
        else Petición correcta
            H->>S: asignarCita(paciente, medico, tipoPrueba, fechaHora, duracion)
            alt Datos inválidos o fecha no futura
                S-->>H: IllegalArgumentException
                H-->>C: 400
            else Datos válidos
                S->>S: Validar duración
                S->>RH: buscarPorRecurso(MEDICO, medico)
                RH-->>S: horarios
                S->>RB: buscarPorMedicoYFecha(medico, fecha)
                RB-->>S: bloqueos
                alt Fuera de horario activo o con bloqueo activo
                    S-->>H: IllegalStateException
                    H-->>C: 409
                else Franja permitida
                    S->>RC: reservar(cita)
                    alt Solapa otra cita del médico o del paciente
                        RC-->>S: IllegalStateException
                        S-->>H: IllegalStateException
                        H-->>C: 409
                    else Sin solapamiento
                        S-->>H: Cita PROGRAMADA
                        H->>U: registrar(ASIGNAR_CITA)
                        H->>J: cita(cita)
                        H-->>C: 201 JSON de la cita
                    end
                end
            end
        end
    end
    C-->>A: ResultadoHttp
```

### Secuencia: reprogramar una cita

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteGestionCitasHttp
    participant H as GestionCitasHttpHandler
    participant Z as AutorizadorGestionCitas
    participant S as ServicioGestionCitas
    participant RH as RepositorioHorarios
    participant RB as RepositorioBloqueosAgenda
    participant RC as RepositorioCitas
    participant U as ServicioAuditoria
    A->>C: reprogramarCita(citaId, fechaHora)
    C->>H: PUT /api/gestion-citas/{id}/reprogramacion + Bearer
    H->>Z: autenticar(cabecera)
    Z-->>H: IdentidadAutenticada o vacío
    alt Sin sesión
        H-->>C: 401
    else Rol distinto de ADMISION
        H->>U: registrar(rechazo)
        H-->>C: 403
    else ADMISION
        H->>H: Validar método, consulta y cuerpo JSON
        H->>S: reprogramarCita(citaId, fechaHora)
        alt Identificador o fecha inválidos
            S-->>H: IllegalArgumentException
            H-->>C: 400
        else Datos válidos
            S->>RC: buscarPorId(citaId)
            RC-->>S: cita o vacío
            alt La cita no existe
                S-->>H: NoSuchElementException
                H-->>C: 404
            else Estado distinto de PROGRAMADA o CONFIRMADA
                S-->>H: IllegalStateException
                H-->>C: 409
            else Sin duración
                S-->>H: IllegalStateException
                H-->>C: 409
            else Cita reprogramable
                S->>RH: buscarPorRecurso(MEDICO, médico de la cita)
                RH-->>S: horarios
                S->>RB: buscarPorMedicoYFecha(médico, fecha)
                RB-->>S: bloqueos
                S->>RC: buscarPorPacienteId(pacienteId)
                RC-->>S: citas relacionadas
                S->>RC: buscarPorMedicoId(medicoId)
                RC-->>S: citas relacionadas
                alt Fuera de horario, con bloqueo o solapada
                    S-->>H: IllegalStateException
                    H-->>C: 409
                else Franja disponible
                    S->>S: Nueva Cita con misma id, duración y estado
                    S->>RC: guardar(citaReprogramada)
                    S-->>H: Cita reprogramada
                    H->>U: registrar(REPROGRAMAR_CITA)
                    H-->>C: 200 JSON de la cita
                end
            end
        end
    end
    C-->>A: ResultadoHttp
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteGestionCitasHttp {
        +asignarCita(pacienteId, medicoId, tipoPrueba, fechaHora, duracionMinutos) ResultadoHttp
        +reprogramarCita(citaId, fechaHora) ResultadoHttp
        +cancelarCita(citaId) ResultadoHttp
        +close()
    }
    class ResultadoHttp {
        <<record>>
        +codigoHttp int
        +cuerpoJson String
        +esExito() boolean
    }
    class GestionCitasHttpHandler {
        +registrarEn(servidor, servicio, autorizador, auditoria)$
        +handle(intercambio)
    }
    class AutorizadorGestionCitas {
        <<interface>>
        +autenticar(cabecera) Optional~IdentidadAutenticada~
        +porSesion(autenticador)$ AutorizadorGestionCitas
    }
    class AutenticadorSesion {
        +autenticar(cabecera) Optional~IdentidadAutenticada~
    }
    class JsonApiCitas {
        ~cita(cita)$ String
    }
    class ServicioAuditoria {
        +registrar(...)
    }
    class ServicioGestionCitas {
        -reloj Clock
        +asignarCita(pacienteId, medicoId, tipoPrueba, fechaHora, duracionMinutos) Cita
        +reprogramarCita(citaId, fechaHora) Cita
        +cancelarCita(citaId) Cita
    }
    class RepositorioCitas {
        <<interface>>
        +guardar(cita)
        +reservar(cita)
        +buscarPorId(id) Optional~Cita~
        +buscarPorPacienteId(pacienteId) List~Cita~
        +buscarPorMedicoId(medicoId) List~Cita~
    }
    class RepositorioHorarios {
        <<interface>>
        +buscarPorRecurso(tipo, recursoId) List~HorarioOperativo~
    }
    class RepositorioBloqueosAgenda {
        <<interface>>
        +buscarPorMedicoYFecha(medicoId, fecha) List~BloqueoAgenda~
    }
    class RepositorioCitasMemoria
    class RepositorioHorariosMemoria
    class RepositorioBloqueosAgendaMemoria
    class Cita {
        +getEstado() EstadoCita
        +confirmar()
        +cancelar()
        +marcarRealizada()
    }
    class EstadoCita {
        <<enumeration>>
        PROGRAMADA
        CONFIRMADA
        REALIZADA
        CANCELADA
    }
    class HorarioOperativo {
        +isActivo() boolean
        +getDiaSemana() DayOfWeek
        +getHoraInicio() LocalTime
        +getHoraFin() LocalTime
    }
    class BloqueoAgenda {
        +isActivo() boolean
        +seSolapaCon(inicio, fin) boolean
    }
    ClienteGestionCitasHttp ..> GestionCitasHttpHandler : HTTP y JSON
    ClienteGestionCitasHttp ..> ResultadoHttp : devuelve
    GestionCitasHttpHandler --> AutorizadorGestionCitas
    GestionCitasHttpHandler --> ServicioGestionCitas
    GestionCitasHttpHandler --> ServicioAuditoria
    GestionCitasHttpHandler ..> JsonApiCitas
    AutorizadorGestionCitas ..> AutenticadorSesion : porSesion delega
    ServicioGestionCitas --> RepositorioCitas
    ServicioGestionCitas --> RepositorioHorarios
    ServicioGestionCitas --> RepositorioBloqueosAgenda
    ServicioGestionCitas ..> Cita : crea y modifica
    RepositorioCitasMemoria ..|> RepositorioCitas
    RepositorioHorariosMemoria ..|> RepositorioHorarios
    RepositorioBloqueosAgendaMemoria ..|> RepositorioBloqueosAgenda
    RepositorioCitas ..> Cita
    RepositorioHorarios ..> HorarioOperativo
    RepositorioBloqueosAgenda ..> BloqueoAgenda
    Cita --> EstadoCita
```

`RepositorioHorarios` (CU22) y `RepositorioBloqueosAgenda` (CU17) son los mismos repositorios compartidos por esos casos de uso. En el diagrama solo se muestran los métodos usados por CU16.

## Pruebas

- Diseño: [`docs/pruebas/CU16-diseno-pruebas.md`](pruebas/CU16-diseno-pruebas.md).
- Implementación: `CU16GestionCitasParametrizadaTest` cubre asignación, reprogramación y cancelación en servicio, valida formatos HTTP y prueba explícitamente horarios operativos y bloqueos activos, anulados o ajenos.

## Limitaciones

- Las citas se conservan en memoria durante la vida del servidor.
- La disponibilidad de CU16 considera citas existentes, horarios operativos activos del médico y bloqueos activos de agenda. Las citas y bloqueos se pierden al reiniciar el servidor.
- Una cita debe caber entera dentro de un único horario operativo; no puede abarcar dos horarios contiguos (por ejemplo, 08:00-12:00 y 12:00-16:00).
- Las citas que cruzan la medianoche no se comprueban contra los bloqueos del día siguiente; solo se consultan los del día de inicio.
- El servicio comprueba que los identificadores de paciente, médico y tipo de prueba tengan contenido; no verifica su existencia ni la disponibilidad en un catálogo de pruebas.
