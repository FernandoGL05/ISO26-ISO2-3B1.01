# CU13: Registrar la realización de una prueba

## 1. Contexto y análisis

CU13 permite al médico asignado a una cita registrar su resultado: la prueba se ha realizado o se ha producido una incidencia que impide realizarla. Registrar la realización crea una entrada en el historial de pruebas y marca la cita como `REALIZADA`; registrar una incidencia la deja asociada al paciente y a la cita.

- Actor principal: médico.
- Precondición: sesión válida de CU01, asociación clínica del médico y cita existente asignada al médico, no cancelada y sin resultado previo.
- Postcondición de éxito (realizada): `PruebaRealizada` almacenada con identificador, paciente, tipo de prueba, fecha y hora de realización y cita; la cita pasa a `REALIZADA`.
- Postcondición de éxito (incidencia): `Incidencia` almacenada con asunto fijo, descripción, paciente, cita y fecha de creación.
- Trazabilidad: rama `feature/cu13-realizacion-prueba`; renumeración de CU12 a CU13 según D-034. Flujos integrados CU13 → CU04, CU13 → CU12 y CU13 → CU05. Documentación retrospectiva sobre la base de `develop`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar cita e indicar resultado]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Médico autorizado y asociado?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Datos válidos para el resultado?}
    G -- No --> H[Rechazar solicitud: 400]
    G -- Sí --> I{Cita existente y asignada al médico?}
    I -- No --> J[Auditar y devolver 404]
    I -- Sí --> K{Cita cancelada o ya realizada?}
    K -- Sí --> L[Auditar y devolver 409]
    K -- No --> M{Resultado}
    M -- REALIZADA --> N[Registrar prueba en el historial]
    N --> O[Marcar cita como REALIZADA]
    O --> P[Auditar y devolver 201 con la prueba]
    M -- INCIDENCIA --> Q[Registrar incidencia asociada a la cita]
    Q --> R[Auditar y devolver 201 con la incidencia]
    D --> S([Fin])
    F --> S
    H --> S
    J --> S
    L --> S
    P --> S
    R --> S
```

El flujo representa las decisiones funcionales principales de CU13; no enumera todos los errores técnicos HTTP. Registrar una incidencia no cambia el estado de la cita.

### Diagrama de clases de análisis

Modelo conceptual de CU13 con clases de frontera, control y entidad. Representa las responsabilidades funcionales y las relaciones del dominio, sin imponer clases Java, HTTP ni mecanismos de persistencia.

```mermaid
classDiagram
    direction TB
    class InterfazRealizacion {
        <<boundary>>
        seleccionarCita()
        indicarResultado()
        mostrarResultado()
    }
    class GestionRealizacion {
        <<control>>
        registrarRealizacion()
        registrarIncidencia()
        comprobarAsignacion()
        comprobarEstadoCita()
    }
    class Medico {
        <<entity>>
        identificador
    }
    class Paciente {
        <<entity>>
        identificador
    }
    class Cita {
        <<entity>>
        identificador
        tipoPrueba
        fechaHora
        estado
    }
    class PruebaRealizada {
        <<entity>>
        identificador
        tipoPrueba
        fechaHoraRealizacion
    }
    class Incidencia {
        <<entity>>
        identificador
        asunto
        descripcion
        fechaHoraCreacion
        estado
    }
    InterfazRealizacion --> GestionRealizacion : solicita registro
    GestionRealizacion ..> Medico : comprueba asignación
    GestionRealizacion ..> Cita : consulta y actualiza
    GestionRealizacion ..> PruebaRealizada : crea
    GestionRealizacion ..> Incidencia : crea
    Medico "1" -- "0..*" Cita : asignado
    Paciente "1" -- "0..*" Cita : titular
    Cita "1" -- "0..1" PruebaRealizada : resultado
    Cita "1" -- "0..*" Incidencia : incidencias
    Paciente "1" -- "0..*" PruebaRealizada : historial
    Paciente "1" -- "0..*" Incidencia : afectado
```

Cada cita admite como máximo una prueba realizada. Las incidencias no cierran la cita. La identidad clínica procede de CU01, el historial lo consulta CU04, el informe se crea en CU12, las incidencias se consultan en CU05 y la auditoría se apoya en CU25. Las clases de frontera y control son abstracciones de análisis, no nuevas clases que deban implementarse.

## 2. Operaciones y contrato HTTP

La operación exige una sesión válida mediante `Authorization: Bearer <token>` y un médico autorizado. El médico es siempre el de la sesión.

| Método | Ruta | Resultado |
| --- | --- | --- |
| POST | `/api/realizaciones-prueba` | Registra la prueba realizada o la incidencia: 201 |

El cuerpo JSON contiene `citaId` y `resultado` (obligatorios) y `descripcion` (opcional). `resultado` admite `REALIZADA` o `INCIDENCIA`. `descripcion` es obligatoria con `INCIDENCIA` y no se admite con `REALIZADA`. El cuerpo debe ser JSON UTF-8 y no superar 16384 bytes. No se admiten parámetros de consulta.

Errores principales: 400 `SOLICITUD_INVALIDA`; 401 `NO_AUTENTICADO`; 403 `PROHIBIDO`; 404 `NO_ENCONTRADO`; 405 `METODO_NO_PERMITIDO`; 409 `ESTADO_INCOMPATIBLE`; 500 `ERROR_INTERNO`.

## 3. Reglas de negocio

- `citaId` no puede ser nulo, vacío ni contener solo espacios.
- La cita debe existir y estar asignada al médico de la sesión; la cita inexistente y la ajena producen 404 para no revelar información.
- No se registra resultado para una cita `CANCELADA`.
- No se registra resultado si la cita ya está `REALIZADA` o ya existe una prueba asociada a ella.
- La fecha de realización y los identificadores se generan en el servidor.
- Registrar la realización marca la cita como `REALIZADA`; la incidencia se crea con el asunto fijo «Incidencia durante realización de prueba».
- Las operaciones exitosas, los rechazos de autorización, las citas no encontradas y los estados incompatibles quedan registrados en CU25, sin incluir la descripción clínica ni el token.

## 4. Diseño: secuencias de las operaciones principales

### 4.1. Secuencia de registro de prueba realizada

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteRealizacionPruebasHttp
    participant H as RealizacionPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioRealizacionPruebas
    participant RC as RepositorioCitas
    participant RH as RepositorioHistorialPruebas
    participant U as ServicioAuditoria
    M->>C: registrarRealizacion(citaId)
    C->>H: POST {citaId, resultado: REALIZADA} + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Sin rol médico o sin asociación
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>H: Validar y deserializar JSON
        alt Datos HTTP inválidos o descripción presente
            H-->>C: 400 SOLICITUD_INVALIDA
        else JSON válido
            H->>S: registrarRealizacion(medicoId, citaId)
            S->>RC: buscarPorId(citaId)
            RC-->>S: Cita opcional
            alt Cita inexistente o de otro médico
                S-->>H: NoSuchElementException
                H->>U: registrar rechazo
                H-->>C: 404 NO_ENCONTRADO
            else Cita asignada
                S->>RH: buscarPorCitaId(citaId)
                RH-->>S: Prueba opcional
                alt Cita cancelada, realizada o con prueba previa
                    S-->>H: IllegalStateException
                    H->>U: registrar estado incompatible
                    H-->>C: 409 ESTADO_INCOMPATIBLE
                else Cita pendiente
                    S->>S: Crear PruebaRealizada con id y fecha
                    S->>RH: registrar(prueba)
                    S->>S: cita.marcarRealizada()
                    S->>RC: guardar(cita)
                    S-->>H: Prueba registrada
                    H->>U: registrar realización exitosa
                    H-->>C: 201 JSON de la prueba
                end
            end
        end
    end
    C-->>M: ResultadoHttp
```

`JsonRealizacionPruebas` realiza la conversión JSON. El autorizador reutiliza la autenticación de CU01 y la asociación de identidades clínicas, igual que CU08 y CU11. El identificador de la prueba devuelta se usa en CU12 para crear el informe.

### 4.2. Secuencia de registro de incidencia

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteRealizacionPruebasHttp
    participant H as RealizacionPruebasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioRealizacionPruebas
    participant RC as RepositorioCitas
    participant RH as RepositorioHistorialPruebas
    participant RI as RepositorioIncidencias
    participant U as ServicioAuditoria
    M->>C: registrarIncidenciaRealizacion(citaId, descripcion)
    C->>H: POST {citaId, resultado: INCIDENCIA, descripcion} + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Sin rol médico o sin asociación
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>H: Validar JSON y descripción obligatoria
        alt Datos inválidos
            H-->>C: 400 SOLICITUD_INVALIDA
        else Datos válidos
            H->>S: registrarIncidencia(medicoId, citaId, descripcion)
            S->>RC: buscarPorId(citaId)
            alt Cita inexistente o de otro médico
                S-->>H: NoSuchElementException
                H->>U: registrar rechazo
                H-->>C: 404 NO_ENCONTRADO
            else Cita asignada
                S->>RH: buscarPorCitaId(citaId)
                alt Cita cancelada o ya realizada
                    S-->>H: IllegalStateException
                    H->>U: registrar estado incompatible
                    H-->>C: 409 ESTADO_INCOMPATIBLE
                else Cita pendiente
                    S->>S: Crear Incidencia con asunto fijo
                    S->>RI: guardar(incidencia)
                    S-->>H: Incidencia registrada
                    H->>U: registrar incidencia exitosa
                    H-->>C: 201 JSON de la incidencia
                end
            end
        end
    end
    C-->>M: ResultadoHttp
```

La incidencia se serializa con `JsonIncidencias`, el mismo formato que usa CU05. Las secuencias muestran el flujo principal y los rechazos de acceso, no todos los errores técnicos o las validaciones locales del cliente.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteRealizacionPruebasHttp {
        +registrarRealizacion(citaId) ResultadoHttp
        +registrarIncidenciaRealizacion(citaId, descripcion) ResultadoHttp
    }
    class RealizacionPruebasHttpHandler {
        +handle(intercambio)
    }
    class JsonRealizacionPruebas
    class JsonIncidencias
    class AutorizadorPrescripcionesDiagnosticas {
        <<interface>>
        +autenticar(cabecera)
    }
    class AutorizadorPrescripcionesPorSesion
    class AutenticadorSesion
    class AsociacionIdentidadesClinicas
    class ServicioAuditoria
    class ServicioRealizacionPruebas {
        +registrarRealizacion(medicoId, citaId) PruebaRealizada
        +registrarIncidencia(medicoId, citaId, descripcion) Incidencia
        -buscarCitaAsignada(medicoId, citaId) Cita
        -validarPendiente(cita)
    }
    class RepositorioCitas {
        <<interface>>
        +buscarPorId(id) Optional
        +guardar(cita)
    }
    class RepositorioHistorialPruebas {
        <<interface>>
        +registrar(prueba)
        +buscarPorCitaId(citaId) Optional
    }
    class RepositorioIncidencias {
        <<interface>>
        +guardar(incidencia)
    }
    class RepositorioCitasMemoria
    class RepositorioHistorialPruebasMemoria
    class RepositorioIncidenciasMemoria
    class Cita {
        -String id
        -String pacienteId
        -String medicoId
        -String tipoPrueba
        -LocalDateTime fechaHora
        -EstadoCita estado
        +marcarRealizada()
    }
    class PruebaRealizada {
        -String id
        -String pacienteId
        -String tipoPrueba
        -LocalDateTime fechaHoraRealizacion
        -String solicitudId
        -String citaId
    }
    class Incidencia {
        -String id
        -String pacienteId
        -String asunto
        -String descripcion
        -String citaId
        -LocalDateTime fechaHoraCreacion
        -EstadoIncidencia estado
    }
    class EstadoCita {
        <<enumeration>>
        PROGRAMADA
        CONFIRMADA
        REALIZADA
        CANCELADA
    }
    ClienteRealizacionPruebasHttp ..> RealizacionPruebasHttpHandler : HTTP JSON
    RealizacionPruebasHttpHandler ..> JsonRealizacionPruebas : parsea y serializa
    RealizacionPruebasHttpHandler ..> JsonIncidencias : serializa
    RealizacionPruebasHttpHandler --> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion ..|> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion --> AutenticadorSesion
    AutorizadorPrescripcionesPorSesion --> AsociacionIdentidadesClinicas
    RealizacionPruebasHttpHandler --> ServicioAuditoria
    RealizacionPruebasHttpHandler --> ServicioRealizacionPruebas
    ServicioRealizacionPruebas --> RepositorioCitas
    ServicioRealizacionPruebas --> RepositorioHistorialPruebas
    ServicioRealizacionPruebas --> RepositorioIncidencias
    RepositorioCitasMemoria ..|> RepositorioCitas
    RepositorioHistorialPruebasMemoria ..|> RepositorioHistorialPruebas
    RepositorioIncidenciasMemoria ..|> RepositorioIncidencias
    ServicioRealizacionPruebas ..> Cita : consulta y actualiza
    ServicioRealizacionPruebas ..> PruebaRealizada : crea
    ServicioRealizacionPruebas ..> Incidencia : crea
    Cita --> EstadoCita
    PruebaRealizada --> Cita : citaId
    Incidencia --> Cita : citaId
```

Vista simplificada de clases: se omiten métodos auxiliares, constructores, el reloj inyectable y clases internas. La relación cliente-servidor es una dependencia de comunicación HTTP, no una dependencia Java directa entre clases.

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza autenticación y sesión. |
| CU04 | La prueba registrada aparece en el historial del paciente. |
| CU05 | La incidencia registrada aparece en las incidencias del paciente. |
| CU10 | La solicitud asociada no pasa automáticamente a `REALIZADA` (D-034). |
| CU12 | El médico asignado crea el informe sobre la prueba registrada. |
| CU25 | Auditoría de operaciones, rechazos y estados incompatibles. |

La persistencia es en memoria. No se valida la fecha de la cita respecto al momento del registro (validación temporal pendiente). El campo `solicitudId` de la prueba se deja vacío en este flujo.

## 7. Pruebas y trazabilidad

- Pruebas existentes: `ServicioRealizacionPruebasTest`, `RealizacionPruebasHttpHandlerTest`, `PruebaRealizadaTest` y `AutenticacionInformesRealizacionIntegracionTest` en el servidor; pruebas de `ClienteRealizacionPruebasHttp` en el cliente.
- Diseño de pruebas: [CU13-diseno-pruebas.md](pruebas/CU13-diseno-pruebas.md).

Los diagramas son documentación retrospectiva del código existente. Deben revisarse junto con la ficha de requisitos de la Wiki antes de considerar cerradas las disciplinas de análisis y diseño.
