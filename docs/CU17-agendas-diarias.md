# CU17: Gestionar agendas diarias (`RF17`)

CU17 permite a Admisión consultar y gestionar la agenda diaria de cada médico. La agenda se genera a partir de los horarios operativos configurados en CU22 y muestra el estado de cada hueco. Admisión gestiona la agenda bloqueando franjas (ausencias, reuniones, averías) y anulando esos bloqueos. Decisión: D-033.

## Análisis

- **Actor principal:** Admisión.
- **Precondición:** sesión válida de CU01 con rol `ADMISION`; horarios del médico configurados en CU22.
- **Postcondición de éxito:** la agenda muestra el estado real de cada hueco; los bloqueos quedan guardados (o anulados) y auditados.
- **Trazabilidad:** issues #94 (servidor) y #95 (cliente), PR #96, iteración IT3, decisión D-033.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1[Rechazar: 401]
    B -- Sí --> C{Rol ADMISION?}
    C -- No --> C1[Auditar rechazo y devolver 403]
    C -- Sí --> D{Operación}
    D -- Consultar agenda --> E[Indicar médico y fecha]
    E --> F{Datos válidos?}
    F -- No --> F1[Rechazar: 400]
    F -- Sí --> G[Obtener horarios activos del médico para ese día]
    G --> H[Dividir cada franja en huecos]
    H --> I[Marcar cada hueco: OCUPADO si tiene cita, BLOQUEADO si está bloqueado, LIBRE si no]
    I --> J[Auditar y devolver la agenda: 200]
    D -- Bloquear franja --> K[Indicar médico, fecha, franja y motivo]
    K --> L{Datos válidos y fecha no pasada?}
    L -- No --> L1[Rechazar: 400]
    L -- Sí --> M{Franja dentro de un horario activo?}
    M -- No --> L1
    M -- Sí --> N{Se solapa con otro bloqueo o con citas?}
    N -- Sí --> N1[Rechazar: 409]
    N -- No --> O[Guardar bloqueo activo, auditar y devolver 201]
    D -- Anular bloqueo --> P{Existe el bloqueo?}
    P -- No --> P1[Rechazar: 404]
    P -- Sí --> Q{Está activo?}
    Q -- No --> N1
    Q -- Sí --> R[Anular, auditar y devolver 200]
    B1 --> Z([Fin])
    C1 --> Z
    F1 --> Z
    J --> Z
    L1 --> Z
    N1 --> Z
    O --> Z
    P1 --> Z
    R --> Z
```

El flujo recoge las decisiones de negocio de RF17. Los errores técnicos (método no permitido, JSON mal formado) se tratan en el diseño.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class InterfazAgendaDiaria {
        <<boundary>>
        consultarAgenda(medico, fecha)
        bloquearFranja(medico, fecha, inicio, fin, motivo)
        anularBloqueo(bloqueo)
    }
    class GestorAgendaDiaria {
        <<control>>
        generarAgenda(medico, fecha)
        comprobarFranja(franja)
        bloquear(franja, motivo)
        anular(bloqueo)
    }
    class HorarioOperativo {
        <<entity>>
        diaSemana
        horaInicio
        horaFin
        duracionHueco
        activo
    }
    class Cita {
        <<entity>>
        fechaHora
        duracion
        estado
    }
    class BloqueoAgenda {
        <<entity>>
        fecha
        horaInicio
        horaFin
        motivo
        activo
    }
    class HuecoAgenda {
        <<entity>>
        horaInicio
        horaFin
        estado
    }
    InterfazAgendaDiaria --> GestorAgendaDiaria
    GestorAgendaDiaria --> HorarioOperativo : lee
    GestorAgendaDiaria --> Cita : lee
    GestorAgendaDiaria --> BloqueoAgenda : crea y anula
    GestorAgendaDiaria ..> HuecoAgenda : genera
```

`HorarioOperativo` viene de CU22 y `Cita` de la gestión de citas (CU02, CU16). CU17 solo añade `BloqueoAgenda`; los huecos no se guardan, se calculan en cada consulta.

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

## Diseño

### Secuencia: bloquear una franja

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteAgendasDiariasHttp
    participant H as AgendasDiariasHttpHandler
    participant Z as AutorizadorAgendasDiarias
    participant J as JsonAgendasDiarias
    participant S as ServicioAgendasDiarias
    participant RH as RepositorioHorarios
    participant RB as RepositorioBloqueosAgenda
    participant RC as RepositorioCitas
    participant U as ServicioAuditoria
    A->>C: bloquearFranja(medico, fecha, inicio, fin, motivo)
    C->>H: POST /api/agendas/diarias/bloqueos + Bearer
    H->>Z: autorizar(cabecera)
    Z-->>H: Autorizacion
    alt Sin sesión
        H-->>C: 401
    else Rol distinto de ADMISION
        H->>U: registrar(rechazo)
        H-->>C: 403
    else ADMISION
        H->>J: parseBloqueo(cuerpo)
        J-->>H: SolicitudBloqueo
        H->>S: bloquearFranja(medico, fecha, inicio, fin, motivo, usuario)
        S->>S: new BloqueoAgenda(...) valida datos
        S->>S: fecha no anterior a hoy (Clock)
        S->>RH: buscarPorRecurso(MEDICO, medico)
        RH-->>S: horarios
        S->>RB: buscarPorMedicoYFecha(medico, fecha)
        RB-->>S: bloqueos
        S->>RC: buscarPorMedicoId(medico)
        RC-->>S: citas
        alt Datos inválidos, fecha pasada o fuera de horario
            S-->>H: IllegalArgumentException
            H->>U: registrar(fallo)
            H-->>C: 400
        else Solapa con bloqueo activo o con citas
            S-->>H: IllegalStateException
            H->>U: registrar(fallo)
            H-->>C: 409
        else Franja libre
            S->>RB: guardar(bloqueo)
            S-->>H: BloqueoAgenda
            H->>U: registrar(BLOQUEAR_FRANJA_AGENDA)
            H->>J: bloqueo(bloqueo)
            H-->>C: 201 JSON del bloqueo
        end
    end
    C-->>A: BloqueoCliente o ErrorAgendasClienteException
```

### Secuencia: consultar la agenda diaria

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteAgendasDiariasHttp
    participant H as AgendasDiariasHttpHandler
    participant S as ServicioAgendasDiarias
    participant RH as RepositorioHorarios
    participant RC as RepositorioCitas
    participant RB as RepositorioBloqueosAgenda
    participant U as ServicioAuditoria
    A->>C: consultarAgenda(medico, fecha)
    C->>H: GET /api/agendas/diarias?medicoId=&fecha= + Bearer
    Note over H: Autorización igual que en el bloqueo (401 / 403)
    H->>S: consultarAgendaDiaria(medico, fecha)
    S->>RC: buscarPorMedicoId(medico)
    RC-->>S: citas no canceladas del día
    S->>RB: buscarPorMedicoYFecha(medico, fecha)
    RB-->>S: bloqueos activos
    S->>RH: buscarPorRecurso(MEDICO, medico)
    RH-->>S: horarios activos del día de la semana
    loop Cada franja y cada hueco
        S->>S: construirHueco: OCUPADO, BLOQUEADO o LIBRE
    end
    S-->>H: AgendaDiaria
    H->>U: registrar(CONSULTAR_AGENDA_DIARIA)
    H-->>C: 200 JSON de la agenda
    C-->>A: AgendaCliente
```

La anulación sigue el mismo esquema: `anularBloqueo(id)` busca el bloqueo (404 si no existe), llama a `BloqueoAgenda.anular()` (409 si ya estaba anulado), lo guarda y lo audita como `ANULAR_BLOQUEO_AGENDA`.

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteAgendasDiariasHttp {
        +conToken(token) ClienteAgendasDiariasHttp
        +consultarAgenda(medicoId, fecha) AgendaCliente
        +bloquearFranja(medicoId, fecha, horaInicio, horaFin, motivo) BloqueoCliente
        +consultarBloqueo(id) BloqueoCliente
        +anularBloqueo(id) BloqueoCliente
    }
    class AgendasDiariasHttpHandler {
        +registrarEn(servidor, servicio, autorizador, auditoria)$
        +handle(intercambio)
    }
    class AutorizadorAgendasDiarias {
        <<interface>>
        +autorizar(cabecera) Autorizacion
        +porSesion(autenticador)$ AutorizadorAgendasDiarias
    }
    class JsonAgendasDiarias {
        ~parseBloqueo(json)$ SolicitudBloqueo
        ~agenda(agenda)$ String
        ~bloqueo(bloqueo)$ String
    }
    class ServicioAgendasDiarias {
        -reloj Clock
        +consultarAgendaDiaria(medicoId, fecha) AgendaDiaria
        +bloquearFranja(medicoId, fecha, inicio, fin, motivo, usuarioId) BloqueoAgenda
        +anularBloqueo(id) BloqueoAgenda
        +consultarBloqueo(id) BloqueoAgenda
    }
    class AgendaDiaria {
        <<record>>
        +medicoId String
        +fecha LocalDate
        +huecos List~HuecoAgendaDiaria~
        +contar(estado) long
    }
    class HuecoAgendaDiaria {
        <<record>>
        +horaInicio LocalTime
        +horaFin LocalTime
        +estado EstadoHuecoAgenda
        +citaId String
        +bloqueoId String
    }
    class EstadoHuecoAgenda {
        <<enumeration>>
        LIBRE
        OCUPADO
        BLOQUEADO
    }
    class BloqueoAgenda {
        -id String
        -medicoId String
        -fecha LocalDate
        -horaInicio LocalTime
        -horaFin LocalTime
        -motivo String
        -activo boolean
        +anular()
        +seSolapaCon(inicio, fin) boolean
    }
    class RepositorioBloqueosAgenda {
        <<interface>>
        +guardar(bloqueo)
        +buscarPorId(id) Optional
        +buscarPorMedicoYFecha(medicoId, fecha) List
    }
    class RepositorioBloqueosAgendaMemoria
    class RepositorioHorarios {
        <<interface>>
    }
    class RepositorioCitas {
        <<interface>>
    }
    class ServicioAuditoria
    class AutenticadorSesion

    ClienteAgendasDiariasHttp ..> AgendasDiariasHttpHandler : HTTP /api/agendas/diarias
    AgendasDiariasHttpHandler --> ServicioAgendasDiarias
    AgendasDiariasHttpHandler --> AutorizadorAgendasDiarias
    AgendasDiariasHttpHandler --> ServicioAuditoria
    AgendasDiariasHttpHandler ..> JsonAgendasDiarias
    AutorizadorAgendasDiarias ..> AutenticadorSesion : CU01
    ServicioAgendasDiarias --> RepositorioHorarios : CU22
    ServicioAgendasDiarias --> RepositorioCitas
    ServicioAgendasDiarias --> RepositorioBloqueosAgenda
    ServicioAgendasDiarias ..> AgendaDiaria : crea
    AgendaDiaria *-- HuecoAgendaDiaria
    HuecoAgendaDiaria --> EstadoHuecoAgenda
    RepositorioBloqueosAgenda <|.. RepositorioBloqueosAgendaMemoria
    RepositorioBloqueosAgenda o-- BloqueoAgenda
```

Capas como en el resto del proyecto (D-004, D-005): API (`api`), lógica (`servicio`), dominio (`dominio`) y persistencia en memoria (`persistencia`). `AplicacionServidor` crea el servicio con los repositorios compartidos de horarios y citas y lo registra en `ServidorHTTP`.

## Pruebas

- Diseño: [`docs/pruebas/CU17-diseno-pruebas.md`](pruebas/CU17-diseno-pruebas.md), casos CP-CU17-01 a 42 en `CU17AgendasDiariasParametrizadaTest`.
- Además: `BloqueoAgendaTest`, `ServicioAgendasDiariasTest`, `AgendasDiariasHttpHandlerTest`, `ClienteAgendasDiariasHttpTest` y `AgendasDiariasIntegracionTest` (servidor real con login, horario de CU22, rol no autorizado y auditoría).

## Limitaciones

- Los bloqueos todavía no se aplican en la disponibilidad de CU11 ni en la asignación de citas de CU02 o en la lista de espera (CU18). La asignación y reprogramación de CU16 sí consultan los bloqueos activos y los horarios operativos.
- Persistencia en memoria.
