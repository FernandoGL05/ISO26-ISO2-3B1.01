# CU08: Prescribir pruebas diagnósticas (RF08)

## 1. Contexto y análisis

CU08 permite al médico autenticado crear una solicitud de prueba diagnóstica para un paciente vinculado y consultar las solicitudes propias. Es la parte de RF08 dedicada a las pruebas diagnósticas; el seguimiento periódico corresponde a CU09 (D-003 y D-007).

- Actor principal: médico.
- Precondición: sesión válida de CU01 y asociación clínica del médico. Para crear una solicitud, el paciente debe estar vinculado al médico.
- Postcondición de éxito: solicitud almacenada con identificador, médico propietario, paciente, tipo de prueba, indicación clínica, justificación, prioridad, fecha y estado inicial `PENDIENTE`.
- Trazabilidad: issues #100 (servidor) y #101 (cliente); implementación original PR #17. Iteración IT4. Documentación retrospectiva sobre la base `6590aac`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar crear o consultar prescripción]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Médico autorizado y asociado?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Crear --> H[Introducir datos de la prueba]
    H --> I{Datos válidos?}
    I -- No --> J[Rechazar solicitud: 400]
    I -- Sí --> K{Paciente vinculado?}
    K -- No --> L[Rechazar: 403 y auditar]
    K -- Sí --> M[Crear solicitud PENDIENTE con fecha e id]
    M --> N{Almacenamiento correcto?}
    N -- Sí --> O[Auditar éxito y devolver 201]
    N -- Colisión de id --> P[Devolver 409]
    G -- Listar --> Q[Recuperar y ordenar solicitudes propias]
    Q --> R[Auditar consulta y devolver 200]
    G -- Detalle --> S{Solicitud existente y propia?}
    S -- Sí --> T[Auditar consulta y devolver 200]
    S -- No --> U[Auditar rechazo y devolver 404]
    D --> V([Fin])
    F --> V
    J --> V
    L --> V
    O --> V
    P --> V
    R --> V
    T --> V
    U --> V
```

El flujo representa las decisiones funcionales principales de CU08; no enumera todos los errores técnicos HTTP. No se generan citas ni prescripciones periódicas en este flujo.

### Diagrama de clases de análisis

Modelo conceptual de CU08 con clases de frontera, control y entidad. Representa las responsabilidades funcionales y las relaciones del dominio, sin imponer clases Java, HTTP ni mecanismos de persistencia.

```mermaid
classDiagram
    direction TB
    class InterfazPrescripciones {
        <<boundary>>
        introducirDatos()
        solicitarListado()
        solicitarDetalle()
        mostrarResultado()
    }
    class GestionPrescripciones {
        <<control>>
        crearPrescripcion()
        consultarSolicitudesPropias()
        consultarDetallePropio()
        comprobarAutorizacion()
    }
    class Medico {
        <<entity>>
        identificador
    }
    class Paciente {
        <<entity>>
        identificador
    }
    class SolicitudPruebaDiagnostica {
        <<entity>>
        identificador
        tipoPrueba
        indicacionClinica
        justificacion
        prioridad
        fecha
        estado
    }
    InterfazPrescripciones --> GestionPrescripciones : solicita operaciones
    GestionPrescripciones ..> Medico : comprueba identidad
    GestionPrescripciones ..> Paciente : comprueba vinculo
    GestionPrescripciones ..> SolicitudPruebaDiagnostica : crea y consulta
    Medico "0..*" -- "0..*" Paciente : vinculo clinico
    Medico "1" -- "0..*" SolicitudPruebaDiagnostica : prescribe
    Paciente "1" -- "0..*" SolicitudPruebaDiagnostica : destinatario
```

Cada solicitud corresponde a un único médico propietario y a un único paciente. El médico puede crear varias solicitudes para pacientes vinculados y consultar únicamente las propias. La prioridad es ordinaria, preferente o urgente y el estado inicial es pendiente. La identidad clínica procede de CU01 y la auditoría se apoya en CU25. Las clases de frontera y control son abstracciones de análisis, no nuevas clases que deban implementarse. El tipo de prueba se representa como atributo: la integración con el catálogo de CU20 y con la gestión de pacientes de CU15 permanece pendiente de decisión.

## 2. Operaciones y contrato HTTP

Todas las operaciones exigen una sesión válida mediante `Authorization: Bearer <token>` y un médico autorizado. La identidad clínica procede de la sesión, no del JSON enviado.

| Método | Ruta | Resultado |
| --- | --- | --- |
| POST | `/api/prescripciones-pruebas` | Crea una prescripción diagnóstica: 201 |
| GET | `/api/prescripciones-pruebas` | Lista las solicitudes propias: 200 |
| GET | `/api/prescripciones-pruebas/{id}` | Recupera el detalle propio: 200 |

El POST recibe un objeto JSON con exactamente cinco campos de texto: `pacienteId`, `tipoPrueba`, `indicacionClinica`, `justificacion` y `prioridad`. Se admiten `ORDINARIA`, `PREFERENTE` y `URGENTE`. El cuerpo debe ser JSON UTF-8 y no superar 16384 bytes. No se admiten parámetros de consulta.

Errores principales: 400 `SOLICITUD_INVALIDA`; 401 `NO_AUTENTICADO`; 403 `PROHIBIDO`; 404 `NO_ENCONTRADO`; 405 `METODO_NO_PERMITIDO`; 409 `CONFLICTO` por colisión técnica de identificador; 500 `ERROR_INTERNO`.

## 3. Reglas de negocio

- Los datos textuales obligatorios no pueden ser nulos, vacíos ni contener exclusivamente espacios.
- La prioridad debe pertenecer al enumerado admitido.
- El servicio verifica el vínculo médico-paciente antes de almacenar una solicitud.
- La fecha de creación y el identificador se generan en el servidor; el estado inicial es `PENDIENTE`.
- La lista contiene solicitudes propias, ordenadas por fecha descendente y, en empate, identificador ascendente.
- El detalle inexistente y el ajeno producen 404 para evitar revelar la existencia de información de otro médico.
- Las operaciones clínicas exitosas y determinados rechazos de autorización quedan registrados en CU25, sin incluir el cuerpo clínico completo ni el token.

## 4. Diseño: secuencias de las operaciones principales

### 4.1. Secuencia de creación

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClientePrescripcionesHttp
    participant H as PrescripcionesPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioPrescripcionesDiagnosticas
    participant P as PoliticaPrescripcionDiagnostica
    participant R as RepositorioPrescripcionesDiagnosticas
    participant U as ServicioAuditoria
    M->>C: prescribir(datos)
    C->>H: POST JSON + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Identidad sin autorización clínica
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>H: Validar y deserializar JSON
        alt Datos HTTP inválidos
            H-->>C: 400 SOLICITUD_INVALIDA
        else JSON válido
            H->>S: prescribir(medicoId, pacienteId, datos, prioridad)
            S->>S: Validar parámetros
            alt Parámetros inválidos
                S-->>H: IllegalArgumentException
                H-->>C: 400 SOLICITUD_INVALIDA
            else Parámetros válidos
                S->>P: puedePrescribir(medicoId, pacienteId)
                P-->>S: permitido
                alt Sin vínculo
                    S-->>H: PrescripcionNoPermitidaException
                    H->>U: registrar rechazo de paciente
                    H-->>C: 403 PROHIBIDO
                else Con vínculo
                    S->>S: Crear SolicitudPruebaDiagnostica
                    S->>R: guardar(solicitud)
                    alt Colisión de identificador
                        R-->>S: IllegalStateException
                        S-->>H: excepción
                        H-->>C: 409 CONFLICTO
                    else Almacenamiento correcto
                        R-->>S: Guardado
                        S-->>H: Solicitud creada
                        H->>U: registrar creación exitosa
                        H-->>C: 201 JSON de solicitud
                    end
                end
            end
        end
    end
    C-->>M: ResultadoHttp
```

Se representa la operación de creación; `JsonPrescripcionesPruebas` realiza la conversión JSON y el autorizador reutiliza la autenticación de CU01 y la asociación de identidades clínicas. El actor médico representa al usuario de la aplicación, no una clase Java de interfaz gráfica.

### 4.2. Secuencia de consulta del listado

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClientePrescripcionesHttp
    participant H as PrescripcionesPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioPrescripcionesDiagnosticas
    participant R as RepositorioPrescripcionesDiagnosticas
    participant U as ServicioAuditoria
    M->>C: consultarSolicitudes()
    C->>H: GET /api/prescripciones-pruebas + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Identidad sin autorización clínica
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>S: consultarSolicitudes(medicoId)
        S->>R: buscarPorMedicoId(medicoId)
        R-->>S: Solicitudes propias
        S->>S: Ordenar por fecha descendente e id ascendente
        S-->>H: Lista ordenada
        H->>U: registrar consulta exitosa
        H-->>C: 200 JSON de solicitudes
    end
    C-->>M: ResultadoHttp
```

Si el médico no tiene solicitudes, el resultado correcto es una lista vacía con código 200. No se consultan solicitudes de otros médicos.

### 4.3. Secuencia de consulta de detalle

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClientePrescripcionesHttp
    participant H as PrescripcionesPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioPrescripcionesDiagnosticas
    participant R as RepositorioPrescripcionesDiagnosticas
    participant U as ServicioAuditoria
    M->>C: consultarDetalle(id)
    C->>H: GET /api/prescripciones-pruebas/{id} + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Identidad sin autorización clínica
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>S: consultarDetalle(medicoId, id)
        S->>R: buscarPorId(id)
        R-->>S: Solicitud opcional
        S->>S: Comprobar existencia y propiedad
        alt Solicitud inexistente o ajena
            S-->>H: NoSuchElementException
            H->>U: registrar rechazo
            H-->>C: 404 NO_ENCONTRADO
        else Solicitud propia
            S-->>H: Solicitud encontrada
            H->>U: registrar consulta exitosa
            H-->>C: 200 JSON de solicitud
        end
    end
    C-->>M: ResultadoHttp
```

El detalle ajeno y el inexistente reciben la misma respuesta 404 para no revelar información de otro médico. Las secuencias de consulta muestran el flujo principal y los rechazos de acceso, no todos los errores técnicos o las validaciones locales del cliente.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClientePrescripcionesHttp {
        +prescribir(datos) ResultadoHttp
        +consultarSolicitudes() ResultadoHttp
        +consultarDetalle(id) ResultadoHttp
    }
    class PrescripcionesPruebasHttpHandler {
        +handle(intercambio)
    }
    class JsonPrescripcionesPruebas
    class AutorizadorPrescripcionesDiagnosticas {
        <<interface>>
        +autenticar(cabecera)
    }
    class AutorizadorPrescripcionesPorSesion
    class AutenticadorSesion
    class AsociacionIdentidadesClinicas
    class ServicioAuditoria
    class ServicioPrescripcionesDiagnosticas {
        +prescribir(medicoId, pacienteId, tipoPrueba, indicacionClinica, justificacion, prioridad) SolicitudPruebaDiagnostica
        +consultarSolicitudes(medicoId) List
        +consultarDetalle(medicoId, id) SolicitudPruebaDiagnostica
    }
    class PoliticaPrescripcionDiagnostica {
        <<interface>>
        +puedePrescribir(medicoId, pacienteId) boolean
    }
    class PoliticaPrescripcionDiagnosticaPorVinculo
    class RepositorioPrescripcionesDiagnosticas {
        <<interface>>
        +guardar(solicitud)
        +buscarPorId(id) Optional
        +buscarPorMedicoId(medicoId) List
    }
    class RepositorioPrescripcionesDiagnosticasMemoria
    class SolicitudPruebaDiagnostica {
        -String id
        -String medicoId
        -String pacienteId
        -String tipoPrueba
        -String indicacionClinica
        -String justificacion
        -LocalDateTime fecha
        -PrioridadPrueba prioridad
        -EstadoSolicitudPrueba estado
    }
    class PrioridadPrueba {
        <<enumeration>>
        ORDINARIA
        PREFERENTE
        URGENTE
    }
    class EstadoSolicitudPrueba {
        <<enumeration>>
        PENDIENTE
    }
    ClientePrescripcionesHttp ..> PrescripcionesPruebasHttpHandler : HTTP JSON
    PrescripcionesPruebasHttpHandler ..> JsonPrescripcionesPruebas : serializa y parsea
    PrescripcionesPruebasHttpHandler --> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion ..|> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion --> AutenticadorSesion
    AutorizadorPrescripcionesPorSesion --> AsociacionIdentidadesClinicas
    PrescripcionesPruebasHttpHandler --> ServicioAuditoria
    PrescripcionesPruebasHttpHandler --> ServicioPrescripcionesDiagnosticas
    ServicioPrescripcionesDiagnosticas --> PoliticaPrescripcionDiagnostica
    PoliticaPrescripcionDiagnosticaPorVinculo ..|> PoliticaPrescripcionDiagnostica
    ServicioPrescripcionesDiagnosticas --> RepositorioPrescripcionesDiagnosticas
    RepositorioPrescripcionesDiagnosticasMemoria ..|> RepositorioPrescripcionesDiagnosticas
    RepositorioPrescripcionesDiagnosticasMemoria --> SolicitudPruebaDiagnostica : almacena
    ServicioPrescripcionesDiagnosticas ..> SolicitudPruebaDiagnostica : crea y consulta
    SolicitudPruebaDiagnostica --> PrioridadPrueba
    SolicitudPruebaDiagnostica --> EstadoSolicitudPrueba
```

Vista simplificada de clases: se omiten métodos auxiliares, constructores, clases internas y otros estados del dominio que no intervienen en el flujo de creación. La relación cliente-servidor es una dependencia de comunicación HTTP, no una dependencia Java directa entre clases.

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza autenticación y sesión. |
| CU25 | Auditoría de operaciones clínicas y rechazos de autorización. |
| CU09 | Prescripciones periódicas independientes; CU08 no las modifica. |
| CU15 | Integración con alta/baja de pacientes pendiente de decisión. |
| CU20 | Consulta del catálogo y reglas de consentimiento pendientes de decisión. |

La persistencia es en memoria. El vínculo médico-paciente actual se configura mediante una política basada en mapas. No se presupone que CU08 valide el alta/baja del paciente ni el catálogo de tipos. Una colisión de identificador no equivale a detectar una prescripción clínica duplicada.

## 7. Pruebas y trazabilidad

- Diseño de pruebas: [CU08-diseno-pruebas.md](pruebas/CU08-diseno-pruebas.md).
- 128 identificadores ejecutables diseñados (CP-CU08-01 a CP-CU08-127 y CP-CU08-131); varios comparten métodos de prueba. CP-CU08-128 a CP-CU08-130 pendientes de decisión.
- Validación local del 10/12/2026: `mvn -B clean verify`, BUILD SUCCESS; 655 pruebas del servidor y 122 del cliente, sin fallos, errores ni omitidas. Cobertura de líneas global por módulo: servidor 84,20 %, cliente 80,10 % (D-030, RNF-CAL-03).
- Versiones de la validación: cliente y servidor 1.4.0; proyecto raíz 0.2.0-SNAPSHOT. Esta documentación y las pruebas retrospectivas no requieren modificar versiones según D-027.

Los diagramas son documentación retrospectiva del código existente. Deben revisarse junto con la ficha de requisitos de la Wiki antes de considerar cerradas las disciplinas de análisis y diseño.
