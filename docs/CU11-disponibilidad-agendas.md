# CU11: Consultar disponibilidad de agendas

## 1. Contexto y análisis

CU11 permite al médico autenticado consultar los huecos libres de su agenda para un tipo de prueba dentro de un intervalo horario de un único día. Los huecos se calculan a partir de las citas activas del médico (no canceladas) y de una duración de hueco indicada en la consulta.

- Actor principal: médico.
- Precondición: sesión válida de CU01 y asociación clínica del médico.
- Postcondición de éxito: se devuelve la lista de huecos disponibles (tipo de prueba, inicio y fin) del intervalo solicitado. La consulta no modifica ninguna cita ni la agenda.
- Trazabilidad: rama `feature/cu11-disponibilidad-agendas`; renumeración de CU10 a CU11 según D-034. Documentación retrospectiva sobre la base de `develop`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Indicar tipo de prueba, intervalo y duración del hueco]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Médico autorizado y asociado?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Parámetros completos y válidos?}
    G -- No --> H[Rechazar solicitud: 400]
    G -- Sí --> I{Intervalo de un único día y duración entre 1 y 1440 min?}
    I -- No --> H
    I -- Sí --> J[Recuperar citas activas del médico]
    J --> K[Dividir el intervalo en huecos de la duración indicada]
    K --> L[Descartar huecos que se solapan con citas]
    L --> M[Auditar consulta y devolver 200 con huecos]
    D --> N([Fin])
    F --> N
    H --> N
    M --> N
```

El flujo representa las decisiones funcionales principales de CU11; no enumera todos los errores técnicos HTTP. Si no quedan huecos libres, el resultado correcto es una lista vacía. La consulta no reserva huecos: la asignación de citas corresponde a CU02 y CU16.

### Diagrama de clases de análisis

Modelo conceptual de CU11 con clases de frontera, control y entidad. Representa las responsabilidades funcionales y las relaciones del dominio, sin imponer clases Java, HTTP ni mecanismos de persistencia.

```mermaid
classDiagram
    direction TB
    class InterfazDisponibilidad {
        <<boundary>>
        introducirCriterios()
        mostrarHuecos()
    }
    class GestionDisponibilidad {
        <<control>>
        consultarDisponibilidad()
        calcularHuecos()
        comprobarAutorizacion()
    }
    class Medico {
        <<entity>>
        identificador
    }
    class Cita {
        <<entity>>
        identificador
        fechaHora
        tipoPrueba
        estado
    }
    class HuecoDisponible {
        <<entity>>
        tipoPrueba
        desde
        hasta
    }
    InterfazDisponibilidad --> GestionDisponibilidad : solicita consulta
    GestionDisponibilidad ..> Medico : comprueba identidad
    GestionDisponibilidad ..> Cita : consulta citas activas
    GestionDisponibilidad ..> HuecoDisponible : calcula
    Medico "1" -- "0..*" Cita : atiende
    Medico "1" -- "0..*" HuecoDisponible : dispone
```

Un hueco disponible es un valor calculado, no se almacena. Pertenece a la agenda del médico autenticado y no se solapa con ninguna cita activa. La identidad clínica procede de CU01 y la auditoría se apoya en CU25. Las clases de frontera y control son abstracciones de análisis, no nuevas clases que deban implementarse.

## 2. Operaciones y contrato HTTP

La operación exige una sesión válida mediante `Authorization: Bearer <token>` y un médico autorizado. El médico consultado es siempre el de la sesión; no se admite indicar otro médico.

| Método | Ruta | Resultado |
| --- | --- | --- |
| GET | `/api/agendas/disponibilidad?tipoPrueba=…&desde=…&hasta=…&duracionMinutos=…` | Lista de huecos disponibles: 200 |

Los cuatro parámetros son obligatorios, no pueden repetirse ni estar vacíos y no se admiten otros. `desde` y `hasta` siguen el formato ISO `LocalDateTime` (por ejemplo `2026-12-14T09:00`).

Errores principales: 400 `SOLICITUD_INVALIDA`; 401 `NO_AUTENTICADO`; 403 `PROHIBIDO`; 404 `NO_ENCONTRADO` para rutas distintas; 405 `METODO_NO_PERMITIDO`; 500 `ERROR_INTERNO`.

## 3. Reglas de negocio

- `tipoPrueba` no puede ser nulo, vacío ni contener exclusivamente espacios.
- `desde` debe ser estrictamente anterior a `hasta` y ambos deben pertenecer al mismo día.
- `duracionMinutos` debe estar entre 1 y 1440.
- Solo se consideran las citas del médico autenticado que no estén en estado `CANCELADA`.
- Un hueco está ocupado si se solapa con el intervalo de una cita activa (inicio de la cita más la duración del hueco).
- Los huecos se devuelven en orden cronológico y nunca exceden el final del intervalo.
- Las consultas exitosas y los rechazos de autorización quedan registrados en CU25, sin incluir el token.

## 4. Diseño: secuencias de las operaciones principales

### 4.1. Secuencia de consulta de disponibilidad

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteAgendasHttp
    participant H as AgendasHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant S as ServicioAgendas
    participant R as RepositorioCitas
    participant U as ServicioAuditoria
    M->>C: consultarDisponibilidad(tipoPrueba, desde, hasta, duracion)
    C->>C: Validar parámetros locales
    C->>H: GET /api/agendas/disponibilidad?… + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Identidad sin rol médico o sin asociación
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>H: Leer y validar parámetros de consulta
        alt Parámetros ausentes, repetidos o mal formados
            H-->>C: 400 SOLICITUD_INVALIDA
        else Parámetros válidos
            H->>S: consultarDisponibilidad(medicoId, tipoPrueba, desde, hasta, duracion)
            S->>S: Validar intervalo y duración
            alt Intervalo o duración inválidos
                S-->>H: IllegalArgumentException
                H-->>C: 400 SOLICITUD_INVALIDA
            else Datos válidos
                S->>R: buscarPorMedicoId(medicoId)
                R-->>S: Citas del médico
                S->>S: Filtrar citas no canceladas
                S->>S: calcularHuecos(intervalo, duración, citas)
                S-->>H: Lista de HuecoDisponible
                H->>U: registrar consulta exitosa
                H-->>C: 200 JSON de huecos
            end
        end
    end
    C-->>M: ResultadoHttp
```

`JsonAgendas` realiza la serialización de los huecos y de los errores. El autorizador reutiliza la autenticación de CU01 y la asociación de identidades clínicas, igual que CU08. El actor médico representa al usuario de la aplicación, no una clase Java de interfaz gráfica.

### 4.2. Secuencia interna de cálculo de huecos

```mermaid
sequenceDiagram
    participant S as ServicioAgendas
    participant L as Lista de citas activas
    S->>S: finHueco = desde + duración
    loop Mientras finHueco no supere hasta
        S->>S: inicioHueco = finHueco - duración
        S->>L: ¿Alguna cita se solapa con [inicioHueco, finHueco)?
        L-->>S: ocupado / libre
        opt Hueco libre
            S->>S: Añadir HuecoDisponible(tipoPrueba, inicioHueco, finHueco)
        end
        S->>S: finHueco = finHueco + duración
    end
    S-->>S: Lista inmutable de huecos
```

El servicio dispone además de `consultarDisponibilidadConHorarios`, que recorta el intervalo a las franjas de los horarios operativos activos del médico (CU22) y usa la duración de hueco de cada horario. Esta variante no está expuesta por el endpoint HTTP actual.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteAgendasHttp {
        +consultarDisponibilidad(tipoPrueba, desde, hasta, duracionMinutos) ResultadoHttp
    }
    class AgendasHttpHandler {
        +handle(intercambio)
    }
    class JsonAgendas {
        +disponibilidad(huecos) String
        +error(codigo, mensaje) String
    }
    class AutorizadorPrescripcionesDiagnosticas {
        <<interface>>
        +autenticar(cabecera)
    }
    class AutorizadorPrescripcionesPorSesion
    class AutenticadorSesion
    class AsociacionIdentidadesClinicas
    class ServicioAuditoria
    class ServicioAgendas {
        +consultarDisponibilidad(medicoId, tipoPrueba, desde, hasta, duracionMinutos) List
        +consultarDisponibilidadConHorarios(medicoId, tipoPrueba, desde, hasta) List
        -calcularHuecos(tipoPrueba, desde, hasta, duracionMinutos, citas) List
    }
    class HuecoDisponible {
        <<record>>
        String tipoPrueba
        LocalDateTime desde
        LocalDateTime hasta
    }
    class RepositorioCitas {
        <<interface>>
        +buscarPorMedicoId(medicoId) List
    }
    class RepositorioCitasMemoria
    class RepositorioHorarios {
        <<interface>>
        +buscarPorRecurso(tipo, recursoId) List
    }
    class Cita {
        -String id
        -String pacienteId
        -String medicoId
        -String tipoPrueba
        -LocalDateTime fechaHora
        -EstadoCita estado
    }
    class EstadoCita {
        <<enumeration>>
        PROGRAMADA
        CONFIRMADA
        REALIZADA
        CANCELADA
    }
    ClienteAgendasHttp ..> AgendasHttpHandler : HTTP JSON
    AgendasHttpHandler ..> JsonAgendas : serializa
    AgendasHttpHandler --> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion ..|> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion --> AutenticadorSesion
    AutorizadorPrescripcionesPorSesion --> AsociacionIdentidadesClinicas
    AgendasHttpHandler --> ServicioAuditoria
    AgendasHttpHandler --> ServicioAgendas
    ServicioAgendas --> RepositorioCitas
    ServicioAgendas --> RepositorioHorarios : opcional
    RepositorioCitasMemoria ..|> RepositorioCitas
    ServicioAgendas ..> HuecoDisponible : crea
    ServicioAgendas ..> Cita : consulta
    Cita --> EstadoCita
```

Vista simplificada de clases: se omiten métodos auxiliares, constructores y clases internas. `HuecoDisponible` es un `record` anidado en `ServicioAgendas`. La relación cliente-servidor es una dependencia de comunicación HTTP, no una dependencia Java directa entre clases.

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza autenticación y sesión. |
| CU25 | Auditoría de consultas y rechazos de autorización. |
| CU02 / CU16 | Las citas que crean o reprograman ocupan huecos de la agenda. |
| CU17 | Los bloqueos de agenda todavía no se aplican en la disponibilidad de CU11. |
| CU22 | Los horarios operativos solo se usan en `consultarDisponibilidadConHorarios`, no expuesta por HTTP. |

La persistencia es en memoria. El cálculo de solapamiento usa la duración del hueco solicitado como duración de cada cita existente. No se valida el tipo de prueba contra el catálogo de CU20.

## 7. Pruebas y trazabilidad

- Pruebas existentes: `ServicioAgendasTest`, `AgendasHttpHandlerTest` y `AutenticacionPrescripcionesAgendasIntegracionTest` en el servidor; pruebas de `ClienteAgendasHttp` en el cliente.
- Diseño de pruebas: [CU11-diseno-pruebas.md](pruebas/CU11-diseno-pruebas.md).

Los diagramas son documentación retrospectiva del código existente. Deben revisarse junto con la ficha de requisitos de la Wiki antes de considerar cerradas las disciplinas de análisis y diseño.
