# CU10: Consultar y gestionar solicitudes (RF10)

## 1. Contexto y análisis

CU10 permite al médico autenticado consultar las solicitudes de pruebas diagnósticas que ha prescrito (CU08), filtrarlas por estado y cambiar su estado siguiendo las transiciones permitidas. Cubre RF10: «Consultar y gestionar el estado de las solicitudes del médico».

- Actor principal: médico.
- Precondición: sesión válida de CU01 y asociación clínica del médico. Para cambiar el estado, la solicitud debe existir y ser del médico de la sesión.
- Postcondición de éxito: la solicitud queda en el nuevo estado, con el motivo del cambio si se indicó, y la operación queda auditada (CU25).
- Trazabilidad: issues #NN (servidor) y #MM (cliente) <!-- completar -->; decisión D-034. Iteración IT5. Cliente y servidor 1.5.0.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar consultar o cambiar estado]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Médico autorizado y asociado?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Consultar --> H{Filtro de estado indicado?}
    H -- No --> I[Recuperar todas las solicitudes propias]
    H -- Sí --> J{Estado válido?}
    J -- No --> K[Rechazar: 400]
    J -- Sí --> L[Recuperar solicitudes propias en ese estado]
    I --> M[Auditar consulta y devolver 200]
    L --> M
    G -- Cambiar estado --> N[Introducir nuevo estado y motivo]
    N --> O{Datos válidos?}
    O -- No --> K
    O -- Sí --> P{Solicitud existente y propia?}
    P -- No --> Q[Auditar rechazo y devolver 404]
    P -- Sí --> R{Cancelar sin motivo?}
    R -- Sí --> K
    R -- No --> S{Transición permitida?}
    S -- No --> T[Auditar rechazo y devolver 409]
    S -- Sí --> U[Guardar nuevo estado y motivo]
    U --> V[Auditar cambio y devolver 200]
    D --> W([Fin])
    F --> W
    K --> W
    M --> W
    Q --> W
    T --> W
    V --> W
```

El flujo representa las decisiones funcionales principales de CU10; no enumera todos los errores técnicos HTTP. CU10 no crea solicitudes (CU08) ni citas (CU16).

### Diagrama de estados de la solicitud

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE : prescribir (CU08)
    PENDIENTE --> CITADA : citar
    PENDIENTE --> CANCELADA : cancelar con motivo
    CITADA --> REALIZADA : registrar realización
    CITADA --> CANCELADA : cancelar con motivo
    REALIZADA --> [*]
    CANCELADA --> [*]
```

REALIZADA y CANCELADA son estados finales. Cualquier otra transición, incluida pasar al mismo estado, se rechaza y la solicitud no cambia (D-034).

### Diagrama de clases de análisis

Modelo conceptual de CU10 con clases de frontera, control y entidad. Representa las responsabilidades funcionales y las relaciones del dominio, sin imponer clases Java, HTTP ni mecanismos de persistencia.

```mermaid
classDiagram
    direction TB
    class InterfazSolicitudesMedico {
        <<boundary>>
        solicitarListado(filtroEstado)
        solicitarDetalle()
        introducirCambioEstado(estado, motivo)
        mostrarResultado()
    }
    class GestionSolicitudes {
        <<control>>
        consultarSolicitudesPropias(filtroEstado)
        cambiarEstado(solicitud, estado, motivo)
        comprobarAutorizacion()
        comprobarPropiedad()
    }
    class Medico {
        <<entity>>
        identificador
    }
    class SolicitudPruebaDiagnostica {
        <<entity>>
        identificador
        tipoPrueba
        prioridad
        fecha
        estado
        motivoEstado
        cambiarEstado(estado, motivo)
    }
    class EstadoSolicitud {
        <<entity>>
        PENDIENTE
        CITADA
        REALIZADA
        CANCELADA
        puedePasarA(destino)
    }
    InterfazSolicitudesMedico --> GestionSolicitudes : solicita operaciones
    GestionSolicitudes ..> Medico : comprueba identidad
    GestionSolicitudes ..> SolicitudPruebaDiagnostica : consulta y modifica
    Medico "1" -- "0..*" SolicitudPruebaDiagnostica : prescribe y gestiona
    SolicitudPruebaDiagnostica --> "1" EstadoSolicitud : estado actual
```

Cada solicitud tiene un único médico propietario, que es el único que puede consultarla y cambiar su estado. La regla de qué transiciones están permitidas pertenece a la propia solicitud y a su estado, no al control. La identidad clínica procede de CU01 y la auditoría se apoya en CU25. Las clases de frontera y control son abstracciones de análisis, no nuevas clases que deban implementarse.

## 2. Operaciones y contrato HTTP

Todas las operaciones exigen una sesión válida mediante `Authorization: Bearer <token>` y un médico autorizado. La identidad clínica procede de la sesión, no del JSON enviado. CU10 amplía la API de CU08 en lugar de crear otra.

| Método | Ruta | Resultado |
| --- | --- | --- |
| GET | `/api/prescripciones-pruebas` | Lista todas las solicitudes propias: 200 (CU08) |
| GET | `/api/prescripciones-pruebas?estado={ESTADO}` | Lista las solicitudes propias en ese estado: 200 |
| GET | `/api/prescripciones-pruebas/{id}` | Detalle propio, con `estado` y `motivoEstado`: 200 (CU08) |
| POST | `/api/prescripciones-pruebas/{id}/estado` | Cambia el estado de una solicitud propia: 200 |

El filtro admite un único parámetro, `estado`, con los valores `PENDIENTE`, `CITADA`, `REALIZADA` o `CANCELADA`. El POST recibe un objeto JSON con el campo `estado` y, de forma opcional, `motivo`; no se admiten otros campos. Ejemplo: `{"estado":"CANCELADA","motivo":"Ya no es necesaria"}`. La respuesta es el JSON de la solicitud actualizada, que incluye `estado` y `motivoEstado`.

Errores principales: 400 `SOLICITUD_INVALIDA` (estado desconocido, campos incorrectos, cancelación sin motivo o parámetro de consulta no admitido); 401 `NO_AUTENTICADO`; 403 `PROHIBIDO` (sin rol médico); 404 `NO_ENCONTRADO` (solicitud inexistente o de otro médico); 405 `METODO_NO_PERMITIDO`; 409 `CONFLICTO` (transición no permitida); 500 `ERROR_INTERNO`.

## 3. Reglas de negocio

- Transiciones permitidas: PENDIENTE → CITADA o CANCELADA; CITADA → REALIZADA o CANCELADA. REALIZADA y CANCELADA son finales (D-034).
- Cancelar exige un motivo que no sea nulo, vacío ni de solo espacios. En el resto de transiciones el motivo es opcional.
- Se guarda el motivo del último cambio, sin espacios al principio ni al final.
- Una transición no permitida no modifica la solicitud.
- El médico solo ve y gestiona sus propias solicitudes. Una solicitud ajena y una inexistente producen la misma respuesta 404, para no revelar información de otro médico.
- Cada cambio de estado, aceptado o rechazado, queda registrado en CU25 como `CAMBIAR_ESTADO_PRESCRIPCION_PRUEBA`, sin incluir el token ni datos clínicos.

## 4. Diseño: secuencias de las operaciones principales

### 4.1. Secuencia de consulta con filtro

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteSolicitudesMedicoHttp
    participant H as PrescripcionesPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioPrescripcionesDiagnosticas
    participant R as RepositorioPrescripcionesDiagnosticas
    participant U as ServicioAuditoria
    M->>C: consultarSolicitudes(estado)
    C->>H: GET /api/prescripciones-pruebas?estado=… + Bearer
    H->>H: Validar parámetro estado
    alt Parámetro no admitido o estado desconocido
        H-->>C: 400 SOLICITUD_INVALIDA
    else Filtro válido o sin filtro
        H->>A: autenticar(cabecera)
        A-->>H: Identidad de sesión
        alt Sesión inválida o ausente
            H-->>C: 401 NO_AUTENTICADO
        else Identidad sin autorización clínica
            H->>U: registrar rechazo
            H-->>C: 403 PROHIBIDO
        else Médico autorizado
            H->>S: consultarSolicitudes(medicoId, estado)
            S->>R: buscarPorMedicoId(medicoId)
            R-->>S: Solicitudes propias
            S->>S: Ordenar y, si hay filtro, quedarse con las de ese estado
            S-->>H: Lista filtrada
            H->>U: registrar consulta exitosa
            H-->>C: 200 JSON de solicitudes
        end
    end
    C-->>M: ResultadoHttp
```

Sin filtro, el resultado es el mismo que en CU08. Si ninguna solicitud tiene ese estado, el resultado correcto es una lista vacía con código 200.

### 4.2. Secuencia de cambio de estado

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteSolicitudesMedicoHttp
    participant H as PrescripcionesPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioPrescripcionesDiagnosticas
    participant R as RepositorioPrescripcionesDiagnosticas
    participant D as SolicitudPruebaDiagnostica
    participant U as ServicioAuditoria
    M->>C: cambiarEstado(id, estado, motivo)
    C->>H: POST /api/prescripciones-pruebas/{id}/estado + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Identidad sin autorización clínica
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>H: Validar JSON y estado
        alt JSON o estado inválidos
            H-->>C: 400 SOLICITUD_INVALIDA
        else Datos válidos
            H->>S: cambiarEstado(medicoId, id, estado, motivo)
            S->>R: buscarPorId(id)
            R-->>S: Solicitud opcional
            S->>S: Comprobar existencia y propiedad
            alt Solicitud inexistente o ajena
                S-->>H: NoSuchElementException
                H->>U: registrar rechazo
                H-->>C: 404 NO_ENCONTRADO
            else Solicitud propia
                S->>D: cambiarEstado(estado, motivo)
                alt Cancelar sin motivo
                    D-->>S: IllegalArgumentException
                    S-->>H: excepción
                    H-->>C: 400 SOLICITUD_INVALIDA
                else Transición no permitida
                    D-->>S: IllegalStateException
                    S-->>H: excepción
                    H->>U: registrar rechazo
                    H-->>C: 409 CONFLICTO
                else Transición permitida
                    D-->>S: estado y motivo actualizados
                    S->>R: actualizar(solicitud)
                    S-->>H: Solicitud actualizada
                    H->>U: registrar cambio exitoso
                    H-->>C: 200 JSON de solicitud
                end
            end
        end
    end
    C-->>M: ResultadoHttp
```

La regla de transición se comprueba en la entidad `SolicitudPruebaDiagnostica`, que pregunta a `EstadoSolicitudPrueba` si el destino está permitido. El cliente valida antes de enviar que el estado exista y que la cancelación lleve motivo, pero el servidor vuelve a comprobarlo. El actor médico representa al usuario de la aplicación, no una clase Java de interfaz gráfica.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteSolicitudesMedicoHttp {
        +consultarSolicitudes(estado) ResultadoHttp
        +consultarDetalle(id) ResultadoHttp
        +cambiarEstado(id, estado, motivo) ResultadoHttp
    }
    class PrescripcionesPruebasHttpHandler {
        +handle(intercambio)
        -leerFiltroEstado(ruta, metodo, consulta)
        -cambiarEstado(intercambio, identidad, id)
    }
    class JsonPrescripcionesPruebas {
        parsearCambioEstado(json) DatosCambioEstado
        serializar(solicitud) String
    }
    class AutorizadorPrescripcionesDiagnosticas {
        <<interface>>
        +autenticar(cabecera)
    }
    class AutorizadorPrescripcionesPorSesion
    class ServicioAuditoria
    class ServicioPrescripcionesDiagnosticas {
        +consultarSolicitudes(medicoId, estado) List
        +consultarDetalle(medicoId, id) SolicitudPruebaDiagnostica
        +cambiarEstado(medicoId, id, estado, motivo) SolicitudPruebaDiagnostica
    }
    class RepositorioPrescripcionesDiagnosticas {
        <<interface>>
        +guardar(solicitud)
        +actualizar(solicitud)
        +buscarPorId(id) Optional
        +buscarPorMedicoId(medicoId) List
    }
    class RepositorioPrescripcionesDiagnosticasMemoria
    class SolicitudPruebaDiagnostica {
        -String id
        -String medicoId
        -String pacienteId
        -EstadoSolicitudPrueba estado
        -String motivoEstado
        +cambiarEstado(nuevo, motivo)
        +getEstado() EstadoSolicitudPrueba
        +getMotivoEstado() String
    }
    class EstadoSolicitudPrueba {
        <<enumeration>>
        PENDIENTE
        CITADA
        REALIZADA
        CANCELADA
        +destinosPermitidos() Set
        +puedePasarA(destino) boolean
        +esFinal() boolean
    }
    ClienteSolicitudesMedicoHttp ..> PrescripcionesPruebasHttpHandler : HTTP JSON
    PrescripcionesPruebasHttpHandler ..> JsonPrescripcionesPruebas : serializa y parsea
    PrescripcionesPruebasHttpHandler --> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion ..|> AutorizadorPrescripcionesDiagnosticas
    PrescripcionesPruebasHttpHandler --> ServicioAuditoria
    PrescripcionesPruebasHttpHandler --> ServicioPrescripcionesDiagnosticas
    ServicioPrescripcionesDiagnosticas --> RepositorioPrescripcionesDiagnosticas
    RepositorioPrescripcionesDiagnosticasMemoria ..|> RepositorioPrescripcionesDiagnosticas
    RepositorioPrescripcionesDiagnosticasMemoria --> SolicitudPruebaDiagnostica : almacena
    ServicioPrescripcionesDiagnosticas ..> SolicitudPruebaDiagnostica : consulta y cambia estado
    SolicitudPruebaDiagnostica --> EstadoSolicitudPrueba
```

Vista simplificada de las clases que intervienen en CU10: se omiten los atributos y operaciones de CU08 que no cambian (creación, prioridad, política de vínculo), los constructores y las clases internas. La relación cliente-servidor es una dependencia de comunicación HTTP, no una dependencia Java directa entre clases.

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza autenticación y sesión. |
| CU08 | Crea las solicitudes que gestiona CU10; CU10 amplía su API y su modelo. |
| CU25 | Auditoría de los cambios de estado y de los rechazos. |
| CU16 | Citar no pasa todavía la solicitud a CITADA de forma automática; lo hace el médico. |
| CU13 | Registrar la realización no pasa todavía la solicitud a REALIZADA de forma automática. |

La persistencia es en memoria y los cambios de estado se pierden al reiniciar el servidor. Solo se guarda el motivo del último cambio, no el historial completo. La conexión automática con CU16 y CU13 queda pendiente (D-034).

## 7. Pruebas y trazabilidad

- Diseño de pruebas: [CU10-diseno-pruebas.md](pruebas/CU10-diseno-pruebas.md).
- 41 casos (CP-CU10-01 a CP-CU10-41) en `CU10SolicitudesParametrizadaTest`, una fila de `@CsvSource` por caso.
- Pruebas adicionales: `SolicitudPruebaDiagnosticaEstadoTest` (dominio), `RepositorioPrescripcionesDiagnosticasActualizarTest` (repositorio), `PrescripcionesPruebasEstadoHttpHandlerTest` (HTTP, autorización y auditoría) y `ClienteSolicitudesMedicoHttpTest` (cliente).
- Validación local: `mvn -B clean verify`, BUILD SUCCESS. <!-- completar: número de pruebas del servidor y del cliente y cobertura -->
- Versiones: cliente y servidor 1.4.0 → 1.5.0; proyecto raíz 0.2.0-SNAPSHOT.
