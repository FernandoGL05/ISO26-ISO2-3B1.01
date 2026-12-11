# CU02: Gestionar citas del paciente (`RF02`)

## 1. Análisis

- **Actor principal:** paciente.
- **Objetivo:** consultar citas propias, confirmarlas y solicitar cambios de fecha o cancelaciones sin exponer citas ajenas.
- **Precondiciones:** sesión válida de CU01 con rol `PACIENTE` y asociación clínica usuario-paciente.
- **Postcondiciones:** las citas confirmadas cambian a `CONFIRMADA`; las solicitudes quedan almacenadas en `PENDIENTE`; los errores no modifican la cita ni el repositorio de solicitudes.
- **Versión documentada:** cliente y servidor 1.4.0; documentación retrospectiva sobre la rama `test/CU02-gestion-citas`.

### Diagrama de actividades general

```mermaid
flowchart TD
    A([Inicio]) --> B[Autenticar Bearer]
    B --> C{Sesión válida?}
    C -- No --> D[401 NO_AUTENTICADO]
    C -- Sí --> E{Rol PACIENTE y identidad asociada?}
    E -- No --> F[403 PROHIBIDO]
    E -- Sí --> G{Operación}
    G -- Consultar citas --> H[Recuperar citas del paciente]
    G -- Confirmar --> I{Cita propia existente?}
    I -- No --> J[404 NO_ENCONTRADO]
    I -- Sí --> K{Estado cancelada o realizada?}
    K -- Sí --> L[409 ESTADO_INCOMPATIBLE]
    K -- No --> M[Confirmar y guardar]
    G -- Solicitar cambio --> N[Validar nueva fecha]
    N --> N1{Fecha válida?}
    N1 -- No --> N2[400 SOLICITUD_INVALIDA]
    N1 -- Sí --> O{Cita propia existente?}
    O -- No, ajena o inexistente --> J[404 NO_ENCONTRADO]
    O -- Sí --> O1{Estado CANCELADA?}
    O1 -- Sí --> L[409 ESTADO_INCOMPATIBLE]
    O1 -- No --> P[Guardar solicitud PENDIENTE]
    G -- Solicitar cancelación --> Q{Cita propia existente?}
    Q -- No, ajena o inexistente --> J
    Q -- Sí --> Q1{Estado CANCELADA?}
    Q1 -- Sí --> L
    Q1 -- No --> R[Guardar solicitud PENDIENTE sin cambiar cita]
    G -- Consultar solicitudes --> S[Filtrar por paciente]
    H --> T[200]
    M --> T
    P --> U[201]
    R --> U
    S --> T
    D --> V([Fin])
    F --> V
    N2 --> V
    J --> V
    L --> V
    T --> V
    U --> V
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class InterfazGestionCitas {
        <<boundary>>
        consultarCitas()
        confirmarCita()
        solicitarCambioFecha()
        solicitarCancelacion()
        consultarSolicitudes()
    }
    class GestorCitasPaciente {
        <<control>>
        comprobarPropiedad()
        confirmar()
        crearSolicitudCambio()
        crearSolicitudCancelacion()
    }
    class Paciente {
        <<entity>>
        identificador
    }
    class Cita {
        <<entity>>
        identificador
        fechaHora
        estado
    }
    class SolicitudCita {
        <<entity>>
        identificador
        tipo
        nuevaFechaHora
        estado
    }
    InterfazGestionCitas --> GestorCitasPaciente
    GestorCitasPaciente --> Paciente : identifica
    GestorCitasPaciente --> Cita : consulta y confirma
    GestorCitasPaciente --> SolicitudCita : crea
    Paciente "1" -- "0..*" Cita : posee
    Cita "1" -- "0..*" SolicitudCita : puede recibir
```

Las clases anteriores son conceptuales; no representan clases Java nuevas.

## 2. Contrato HTTP

Todas las operaciones usan `Authorization: Bearer <token>`.

| Método | Ruta | Resultado |
|---|---|---|
| GET | `/api/citas` | 200 con citas propias |
| POST | `/api/citas/{id}/confirmacion` | 200; 404 ajena/inexistente; 409 estado incompatible |
| POST | `/api/citas/{id}/solicitudes/cambio` | 201; cuerpo `{"nuevaFechaHora":"ISO-8601"}` |
| POST | `/api/citas/{id}/solicitudes/cancelacion` | 201; cita y fecha original intactas |
| GET | `/api/solicitudes-cita` | 200 con solicitudes propias |

Errores principales: 400 solicitud inválida, 401 no autenticado, 403 prohibido, 404 no encontrado, 405 método no permitido, 409 estado incompatible, 500 interno. El cuerpo máximo implementado es 16384 bytes.

## 3. Reglas y dependencias

- Una cita comienza `PROGRAMADA`.
- Confirmar una cita ya confirmada está permitido; cancelar o realizar bloquea confirmación.
- Confirmar una cita cancelada o realizada produce `IllegalStateException`.
- Las solicitudes no modifican citas ni las cancelan automáticamente.
- Cambio exige nueva fecha no nula; cancelación exige nueva fecha nula.
- Toda solicitud comienza `PENDIENTE`.
- Citas ajenas e inexistentes se representan como 404.
- El servicio no valida fecha futura ni rechaza expresamente citas realizadas: quedan pendientes de aclaración.
- Dependencias reales: CU01 para autenticación/sesiones; CU24 para permisos (`CONSULTAR_CITAS`) en `AutorizadorCitasPorSesion`; CU25 para auditoría; CU16 comparte `RepositorioCitas`; la identidad paciente se resuelve desde `AsociacionIdentidadesClinicas`.
- `AplicacionServidor` inyecta el mismo `RepositorioCitasMemoria` en CU02 y `ServicioGestionCitas` (CU16). `AplicacionServidorE2EIntegracionTest.citaCreadaMedianteCu16PuedeConsultarsePorSuPropietarioEnCu02` crea una cita por el cliente CU16 y la consulta por el cliente CU02 con la sesión de su paciente propietario.
- CU02 guarda solicitudes de cita en un repositorio en memoria propio. No se encontró un flujo que las procese o apruebe desde CU16; permanecen `PENDIENTE` y no provocan reprogramación o cancelación automática.
- CU15 no es dependencia directa del handler: la asociación clínica se obtiene mediante `AsociacionIdentidadesClinicas`, no desde el servicio de gestión de pacientes.

## 4. Limitaciones y asuntos para aclaración

- El servicio permite solicitar cambio o cancelación sobre citas `REALIZADA`; confirmar una cita realizada sí produce conflicto. Aclarar con el equipo si las solicitudes sobre citas realizadas deben rechazarse.
- No se exige que `nuevaFechaHora` sea futura. La regla temporal no está definida en el contrato revisado.
- Los repositorios de citas y solicitudes son volátiles; `guardar` reemplaza un elemento con id duplicado.
- El cliente lanza `NullPointerException` para `citaId == null` (`Objects.requireNonNull`) y `IllegalArgumentException` para blanco/vacío. No se normalizan estas excepciones.
- `AutenticacionCasosUsoIntegracionTest.pacienteSinIdentidadClinicaNoPuedeModificarCitasYSeAuditaElRechazo` verifica que una sesión válida de rol paciente sin asociación clínica recibe 403, no modifica la cita ni crea solicitudes y deja auditoría del rechazo.
- La solicitud de cambio/cancelación no es procesada administrativamente por CU16: las solicitudes se guardan como `PENDIENTE`, sin reprogramar ni cancelar automáticamente la cita. El flujo de aprobación queda pendiente de aclaración.

## 5. Secuencias

### Consulta de citas

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteCitasHttp
    participant H as Cu02HttpHandler
    participant A as AutorizadorCitasPorSesion
    participant S as ServicioCitas
    participant R as RepositorioCitas
    participant U as ServicioAuditoria
    P->>C: consultarCitas()
    C->>H: GET /api/citas + Bearer
    H->>A: autenticar(cabecera)
    alt Ausente o inválida
        H-->>C: 401
    else Sin rol o asociación
        H->>U: registrar rechazo
        H-->>C: 403
    else Identidad válida
        H->>S: consultarCitas(pacienteId)
        S->>R: buscarPorPacienteId
        R-->>S: citas propias
        S-->>H: lista
        H->>U: registrar consulta OK
        H-->>C: 200 JSON
    end
```

### Confirmación

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteCitasHttp
    participant H as Cu02HttpHandler
    participant A as AutorizadorCitas
    participant S as ServicioCitas
    participant R as RepositorioCitas
    participant U as ServicioAuditoria
    P->>C: confirmarCita(id)
    C->>H: POST /api/citas/{id}/confirmacion + Bearer
    H->>A: autenticar
    alt Sesión o rol inválido
        H-->>C: 401/403
    else Válido
        H->>S: confirmarCita(pacienteId,id)
        S->>R: buscarPorId
        alt Ajena o inexistente
            S-->>H: NoSuchElementException
            H->>U: registrar rechazo
            H-->>C: 404
        else CANCELADA o REALIZADA
            S-->>H: IllegalStateException
            H->>U: registrar rechazo
            H-->>C: 409
        else Válida
            S->>S: confirmar
            S->>R: guardar
            H->>U: registrar OK
            H-->>C: 200
        end
    end
```

### Solicitud de cambio

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteCitasHttp
    participant H as Cu02HttpHandler
    participant A as AutorizadorCitas
    participant J as JsonApiCitas
    participant S as ServicioCitas
    participant RC as RepositorioCitas
    participant RS as RepositorioSolicitudesCita
    participant U as ServicioAuditoria
    P->>C: solicitarCambioFecha(id,fecha)
    C->>H: POST cambio + Bearer + JSON
    H->>A: autenticar y autorizar
    alt Sesión ausente/inválida
        H-->>C: 401 NO_AUTENTICADO
    else Rol o identidad clínica no autorizados
        H->>U: registrar rechazo 403
        H-->>C: 403 PROHIBIDO
    else Identidad paciente válida
        H->>J: parsearNuevaFechaHora
        alt JSON o fecha inválidos
            H-->>C: 400 SOLICITUD_INVALIDA
        else JSON válido
            H->>S: solicitarCambioFecha
            S->>RC: buscarPorId y comprobar propietario
            alt Cita ajena o inexistente
                S-->>H: NoSuchElementException
                H->>U: registrar rechazo 404
                H-->>C: 404 NO_ENCONTRADO
            else Estado CANCELADA
                S-->>H: IllegalStateException
                H->>U: registrar rechazo 409
                H-->>C: 409 ESTADO_INCOMPATIBLE
            else Cita admisible
                S->>S: crear solicitud PENDIENTE
                S->>RS: guardar
                H->>U: registrar OK
                H-->>C: 201
            end
        end
    end
```

### Solicitud de cancelación

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteCitasHttp
    participant H as Cu02HttpHandler
    participant A as AutorizadorCitas
    participant S as ServicioCitas
    participant RC as RepositorioCitas
    participant RS as RepositorioSolicitudesCita
    participant U as ServicioAuditoria
    P->>C: solicitarCancelacion(id)
    C->>H: POST cancelacion + Bearer
    H->>A: autenticar y autorizar
    alt Sesión ausente/inválida
        H-->>C: 401 NO_AUTENTICADO
    else Rol o identidad clínica no autorizados
        H->>U: registrar rechazo 403
        H-->>C: 403 PROHIBIDO
    else Identidad paciente válida
        H->>S: solicitarCancelacion
        S->>RC: buscarPorId y comprobar propietario
        alt Cita ajena o inexistente
            S-->>H: NoSuchElementException
            H->>U: registrar rechazo 404
            H-->>C: 404 NO_ENCONTRADO
        else Estado CANCELADA
            S-->>H: IllegalStateException
            H->>U: registrar rechazo 409
            H-->>C: 409 ESTADO_INCOMPATIBLE
        else Cita admisible
            S->>S: crear solicitud PENDIENTE con fecha nula
            S->>RS: guardar
            H->>U: registrar OK
            H-->>C: 201 sin cancelar cita
        end
    end
```

### Consulta de solicitudes

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteCitasHttp
    participant H as Cu02HttpHandler
    participant A as AutorizadorCitas
    participant S as ServicioCitas
    participant R as RepositorioSolicitudesCita
    participant U as ServicioAuditoria
    P->>C: consultarSolicitudes()
    C->>H: GET /api/solicitudes-cita + Bearer
    H->>A: autenticar
    alt Sin permiso
        H-->>C: 401/403
    else Válido
        H->>S: consultarSolicitudes(pacienteId)
        S->>R: buscarPorPacienteId
        R-->>S: solicitudes
        S-->>S: filtro defensivo por paciente
        H->>U: registrar consulta
        H-->>C: 200 JSON
    end
```

## 6. Diagrama de clases de diseño

```mermaid
classDiagram
    direction LR
    class Cu02HttpHandler {
        <<boundary>>
        -ServicioCitas servicioCitas
        -AutorizadorCitas autorizador
        -ServicioAuditoria servicioAuditoria
        handle(HttpExchange)
        buscarRuta(String) Ruta
    }
    class ClienteCitasHttp {
        <<boundary>>
        -URI urlBase
        -String token
        consultarCitas() ResultadoHttp
        confirmarCita(String) ResultadoHttp
        solicitarCambioFecha(String,LocalDateTime) ResultadoHttp
        solicitarCancelacion(String) ResultadoHttp
        consultarSolicitudes() ResultadoHttp
    }
    class ServicioCitas {
        <<control>>
        consultarCitas(String)
        confirmarCita(String,String)
        solicitarCambioFecha(String,String,LocalDateTime)
        solicitarCancelacion(String,String)
        consultarSolicitudes(String)
    }
    class Cita {
        <<entity>>
        -String id
        -EstadoCita estado
        confirmar()
        cancelar()
        marcarRealizada()
    }
    class SolicitudCita {
        <<entity>>
        -TipoSolicitudCita tipo
        -EstadoSolicitudCita estado
        -LocalDateTime nuevaFechaHora
    }
    class RepositorioCitas
    class RepositorioSolicitudesCita
    class JsonApiCitas
    class AutorizadorCitas
    class ServicioAuditoria
    Cu02HttpHandler --> ServicioCitas
    Cu02HttpHandler --> AutorizadorCitas
    Cu02HttpHandler --> ServicioAuditoria
    Cu02HttpHandler --> JsonApiCitas
    ClienteCitasHttp ..> Cu02HttpHandler : HTTP
    ServicioCitas --> RepositorioCitas
    ServicioCitas --> RepositorioSolicitudesCita
    ServicioCitas --> Cita
    ServicioCitas --> SolicitudCita
```

## 7. Trazabilidad

- Diseño formal: [CU02-diseno-pruebas.md](pruebas/CU02-diseno-pruebas.md).
- Issues: servidor #106 y cliente #107.
- D-003, D-027, D-028 y D-030.
- CU01: `ClienteAutenticacionCasosUsoIntegracionTest.reutilizaElTokenDeCu01ParaAccederACu02YCu08`; CU24: permiso en `AutorizadorCitasPorSesion`; CU25: `ServicioAuditoria` y aserciones de auditoría de `Cu02HttpHandlerTest`.
- CU16: `AplicacionServidor` comparte `repositorioCitas`; CP-CU02-79 verifica con servidor real que una cita creada mediante CU16 se consulta después mediante CU02 por su paciente propietario: [prueba de integración E2E](../cliente/src/test/java/es/uclm/esi/iso2/B101/cliente/AplicacionServidorE2EIntegracionTest.java).
- Referencias de implementación: `Cu02HttpHandler`, `ServicioCitas`, `ClienteCitasHttp`, repositorios y entidades existentes.
- No se modificó código de producción ni POM.
