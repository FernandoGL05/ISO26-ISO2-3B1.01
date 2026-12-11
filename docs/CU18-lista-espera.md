# CU18: Gestionar la lista de espera (`RF18`)

CU18 permite a Admisión gestionar la lista de espera de pruebas diagnósticas. Admisión puede:

- inscribir a un paciente para un médico y un tipo de prueba, con una prioridad;
- consultar las entradas pendientes, ordenadas por prioridad y antigüedad;
- cambiar la prioridad de una entrada o cancelarla;
- asignar una cita a la siguiente entrada de la lista para un médico y un tipo de prueba.

Decisión: D-013.

## Análisis

- **Actor principal:** Admisión.
- **Precondición:** sesión válida de CU01 con rol `ADMISION`.
- **Postcondición de éxito:** la entrada queda guardada, actualizada, cancelada o citada. Si se asigna, se crea una cita sin solapamientos para el médico ni para el paciente. Todas las operaciones quedan auditadas (CU25).
- **Trazabilidad:** issues #67 (servidor) y #68 (cliente), integración original del 25/11/2026 (versión 1.0.0-SNAPSHOT), pruebas retrospectivas en el PR #82, decisión D-013.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1[Rechazar: 401]
    B -- Sí --> C{Rol ADMISION?}
    C -- No --> C1[Auditar rechazo y devolver 403]
    C -- Sí --> D{Operación}
    D -- Inscribir --> E[Indicar paciente, médico, tipo de prueba y prioridad]
    E --> F{Datos válidos?}
    F -- No --> F1[Rechazar: 400]
    F -- Sí --> G{Ya tiene una entrada pendiente para ese médico y prueba?}
    G -- Sí --> G1[Rechazar: 409]
    G -- No --> H[Guardar entrada PENDIENTE con la fecha de entrada, auditar y devolver 201]
    D -- Consultar --> I[Filtrar pendientes: todas, por paciente o por médico y prueba]
    I --> J[Ordenar por prioridad configurada y antigüedad, auditar y devolver 200]
    D -- Cambiar prioridad o cancelar --> K{Existe la entrada?}
    K -- No --> K1[Rechazar: 404]
    K -- Sí --> L{Está PENDIENTE?}
    L -- No --> G1
    L -- Sí --> M[Actualizar prioridad o pasar a CANCELADA, auditar y devolver 200]
    D -- Asignar siguiente --> N[Indicar médico, tipo de prueba, fecha y hora y duración]
    N --> O{Fecha futura y duración entre 1 y 1440 min?}
    O -- No --> F1
    O -- Sí --> P{Hay entradas pendientes para ese médico y prueba?}
    P -- No --> K1
    P -- Sí --> Q[Tomar la primera según prioridad y antigüedad]
    Q --> R{La cita se solapa con otra del médico o del paciente?}
    R -- Sí --> G1
    R -- No --> S[Reservar la cita y marcar la entrada CITADA, auditar y devolver 201]
    B1 --> Z([Fin])
    C1 --> Z
    F1 --> Z
    G1 --> Z
    H --> Z
    J --> Z
    K1 --> Z
    M --> Z
    S --> Z
```

El flujo recoge las decisiones de negocio de RF18. Los errores técnicos (método no permitido, JSON mal formado o consultas con parámetros desconocidos) se tratan en el diseño.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class InterfazListaEspera {
        <<boundary>>
        inscribir()
        consultarPendientes()
        cambiarPrioridad()
        cancelar()
        asignarSiguiente()
    }
    class GestorListaEspera {
        <<control>>
        inscribir()
        consultar()
        cambiarPrioridad()
        cancelar()
    }
    class GestorAsignacionListaEspera {
        <<control>>
        asignarSiguiente()
    }
    class EntradaListaEspera {
        <<entity>>
        paciente
        medico
        tipoPrueba
        prioridad
        fechaEntrada
        estado
    }
    class PoliticaCitacion {
        <<entity>>
        ordenPrioridades
    }
    class Cita {
        <<entity>>
        paciente
        medico
        fechaHora
        duracion
    }
    InterfazListaEspera --> GestorListaEspera
    InterfazListaEspera --> GestorAsignacionListaEspera
    GestorListaEspera --> EntradaListaEspera : gestiona
    GestorListaEspera ..> PoliticaCitacion : ordena según
    GestorAsignacionListaEspera --> EntradaListaEspera : selecciona y cita
    GestorAsignacionListaEspera --> Cita : crea
    EntradaListaEspera "0..1" --> "0..1" Cita : citaAsignada
```

`PoliticaCitacion` es la entidad que configura CU23 (D-032). La lista de espera solo la lee para ordenar las entradas pendientes.

## Diseño

### Operaciones y contrato HTTP

| Operación | Método y ruta | Éxito | Errores |
| --- | --- | --- | --- |
| Inscribir | `POST /api/lista-espera` | 201 | 400, 409 |
| Consultar pendientes | `GET /api/lista-espera` (opcional `?pacienteId=` o `?medicoId=&tipoPrueba=`) | 200 | 400 |
| Consultar una entrada | `GET /api/lista-espera/{id}` | 200 | 404 |
| Cambiar prioridad | `PUT /api/lista-espera/{id}/prioridad` | 200 | 400, 404, 409 |
| Cancelar | `POST /api/lista-espera/{id}/cancelacion` | 200 | 404, 409 |
| Asignar siguiente | `POST /api/lista-espera/asignaciones` | 201 | 400, 404, 409 |

Todas las rutas devuelven 401 sin sesión, 403 sin rol `ADMISION` y 405 con un método no permitido. El 403 se audita como `ACCESO_LISTA_ESPERA`.

### Secuencia: asignar la siguiente entrada

```mermaid
sequenceDiagram
    autonumber
    actor A as Admisión
    participant C as ClienteListaEsperaHttp
    participant H as ListaEsperaHttpHandler
    participant Z as AutorizadorListaEspera
    participant S as ServicioAsignacionListaEspera
    participant L as RepositorioListaEspera
    participant R as RepositorioCitas
    participant AU as ServicioAuditoria
    A->>C: asignarSiguiente(medicoId, tipoPrueba, fechaHora, duracion)
    C->>H: POST /api/lista-espera/asignaciones (Bearer token)
    H->>Z: autorizar(cabecera)
    alt sin sesión o sin rol ADMISION
        Z-->>H: noAutenticado / denegada
        H-->>C: 401 / 403 (403 auditado)
    else permitida
        H->>S: asignarSiguiente(medicoId, tipoPrueba, fechaHora, duracion)
        S->>S: validarPeticion (fecha futura, 1..1440 min)
        S->>L: buscarPendientes() ordenadas por prioridad y antigüedad
        alt sin candidatos
            S-->>H: NoSuchElementException
            H->>AU: registrar(ASIGNAR_SIGUIENTE_LISTA_ESPERA, SIN_CANDIDATOS)
            H-->>C: 404
        else hay candidato
            S->>S: new Cita(...) y entrada.asignarCita(citaId)
            S->>R: reservar(cita)
            alt solapamiento del médico o del paciente
                R-->>S: IllegalStateException
                S-->>H: IllegalStateException
                H->>AU: registrar(..., ESTADO_INCOMPATIBLE)
                H-->>C: 409
            else reservada
                S->>L: guardar(entrada CITADA)
                Note over S,R: si guardar falla, se deshace la reserva
                S-->>H: ResultadoAsignacion(entrada, cita)
                H->>AU: registrar(ASIGNAR_SIGUIENTE_LISTA_ESPERA, OK)
                H-->>C: 201 + entrada y cita
            end
        end
    end
    C-->>A: ResultadoHttp
```

La asignación bloquea a la vez la lista y el repositorio de citas. Así, mientras se asigna una entrada, nadie puede cancelarla ni cambiar su prioridad, y no pueden reservarse dos citas que se solapen.

### Secuencia: inscribir en la lista

```mermaid
sequenceDiagram
    autonumber
    actor A as Admisión
    participant C as ClienteListaEsperaHttp
    participant H as ListaEsperaHttpHandler
    participant Z as AutorizadorListaEspera
    participant S as ServicioListaEspera
    participant L as RepositorioListaEspera
    participant AU as ServicioAuditoria
    A->>C: inscribir(pacienteId, medicoId, tipoPrueba, prioridad)
    C->>H: POST /api/lista-espera (Bearer token)
    H->>Z: autorizar(cabecera)
    Z-->>H: permitida (ADMISION)
    H->>S: inscribir(pacienteId, medicoId, tipoPrueba, prioridad)
    S->>S: new EntradaListaEspera(PENDIENTE, fechaEntrada = ahora)
    alt datos no válidos
        S-->>H: IllegalArgumentException
        H-->>C: 400
    else datos válidos
        S->>L: guardar(entrada)
        alt ya hay una entrada pendiente igual
            L-->>S: IllegalStateException
            H->>AU: registrar(INSCRIBIR_LISTA_ESPERA, CONFLICTO)
            H-->>C: 409
        else guardada
            H->>AU: registrar(INSCRIBIR_LISTA_ESPERA, OK)
            H-->>C: 201 + entrada
        end
    end
    C-->>A: ResultadoHttp
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteListaEsperaHttp {
        +inscribir(pacienteId, medicoId, tipoPrueba, prioridad) ResultadoHttp
        +consultarPendientes() ResultadoHttp
        +consultarPorPaciente(pacienteId) ResultadoHttp
        +consultarEntrada(id) ResultadoHttp
        +cambiarPrioridad(id, prioridad) ResultadoHttp
        +cancelar(id) ResultadoHttp
        +asignarSiguiente(medicoId, tipoPrueba, fechaHora, duracion) ResultadoHttp
    }
    class ListaEsperaHttpHandler {
        -RUTA_BASE = "/api/lista-espera"
        +handle(intercambio)
        +registrarEn(servidor, ...)$
    }
    class AutorizadorListaEspera {
        <<interface>>
        +porSesion(AutenticadorSesion)$
    }
    class JsonListaEspera
    class ParserJsonListaEspera
    class ServicioListaEspera {
        +inscribir(...) EntradaListaEspera
        +consultarEntrada(id) EntradaListaEspera
        +consultarPendientes() List
        +consultarPendientes(medicoId, tipoPrueba) List
        +consultarPorPaciente(pacienteId) List
        +cambiarPrioridad(id, prioridad) EntradaListaEspera
        +cancelar(id) EntradaListaEspera
    }
    class ServicioAsignacionListaEspera {
        +asignarSiguiente(medicoId, tipoPrueba, fechaHora, duracion) ResultadoAsignacion
    }
    class ResultadoAsignacion {
        <<record>>
        entrada
        cita
    }
    class RepositorioListaEspera {
        <<interface>>
        +guardar(entrada)
        +buscarPorId(id) Optional
        +buscarPendientes() List
        +buscarPorPacienteId(pacienteId) List
    }
    class RepositorioListaEsperaMemoria
    class RepositorioPoliticasCitacion {
        <<interface>>
        +consultarOrden() List
    }
    class RepositorioCitas {
        <<interface>>
        +reservar(cita)
        +deshacerReserva(cita)
    }
    class EntradaListaEspera {
        -String id
        -String pacienteId
        -String medicoId
        -String tipoPrueba
        -PrioridadPrueba prioridad
        -LocalDateTime fechaEntrada
        -EstadoEntradaListaEspera estado
        -String citaId
        +cambiarPrioridad(prioridad) EntradaListaEspera
        +asignarCita(citaId) EntradaListaEspera
        +cancelar() EntradaListaEspera
    }
    class EstadoEntradaListaEspera {
        <<enumeration>>
        PENDIENTE
        CITADA
        CANCELADA
    }
    class PrioridadPrueba {
        <<enumeration>>
        URGENTE
        PREFERENTE
        ORDINARIA
    }
    class ServicioAuditoria
    class AutenticadorSesion
    ClienteListaEsperaHttp ..> ListaEsperaHttpHandler : HTTP JSON
    ListaEsperaHttpHandler --> AutorizadorListaEspera
    ListaEsperaHttpHandler --> ServicioListaEspera
    ListaEsperaHttpHandler --> ServicioAsignacionListaEspera
    ListaEsperaHttpHandler --> ServicioAuditoria
    ListaEsperaHttpHandler ..> JsonListaEspera : serializa
    ListaEsperaHttpHandler ..> ParserJsonListaEspera : parsea
    AutorizadorListaEspera ..> AutenticadorSesion
    ServicioListaEspera --> RepositorioListaEspera
    ServicioAsignacionListaEspera --> RepositorioListaEspera
    ServicioAsignacionListaEspera --> RepositorioCitas
    ServicioAsignacionListaEspera ..> ResultadoAsignacion : crea
    RepositorioListaEsperaMemoria ..|> RepositorioListaEspera
    RepositorioListaEsperaMemoria --> RepositorioPoliticasCitacion : orden de prioridades
    RepositorioListaEspera ..> EntradaListaEspera : almacena
    EntradaListaEspera --> EstadoEntradaListaEspera
    EntradaListaEspera --> PrioridadPrueba
```

### Reglas de negocio

1. **Una entrada pendiente por combinación.** Un paciente no puede tener dos entradas pendientes para el mismo médico y tipo de prueba (409).
2. **Orden de la lista.** Primero por la prioridad, según el orden que configura CU23 (por defecto URGENTE, PREFERENTE, ORDINARIA). Después por la fecha de entrada y, como último desempate, por el identificador.
3. **Solo se modifican entradas pendientes.** Cambiar la prioridad, cancelar o asignar una entrada CITADA o CANCELADA devuelve 409.
4. **Datos originales inmutables.** El paciente, el médico, el tipo de prueba y la fecha de entrada no cambian después de la inscripción.
5. **Asignación.** La cita debe ser futura, durar entre 1 y 1440 minutos y no solaparse con otra cita activa del médico ni del paciente. Si falla al guardar la entrada, se deshace la reserva.

## Dependencias y limitaciones

- Depende de CU01 (sesión y rol), de CU25 (auditoría) y de CU23 (orden de prioridades).
- Todavía no tiene en cuenta los horarios operativos de CU22 ni los bloqueos de agenda de CU17 al asignar una cita (D-033). Admisión indica la fecha, la hora y la duración.
- Los datos se guardan en memoria y se pierden al reiniciar el servidor.

## Pruebas y trazabilidad

- El diseño de pruebas está en `docs/pruebas/CU18-diseno-pruebas.md` (casos CP-CU18-01 a 46) y se ejecuta con `CU18ListaEsperaParametrizadaTest`.
- Otras pruebas: `ServicioListaEsperaTest`, `ServicioAsignacionListaEsperaTest`, `ListaEsperaHttpHandlerTest`, `ClienteListaEsperaHttpTest` y `ListaEsperaIntegracionTest`.
- Versión de la documentación: servidor y cliente 1.5.0-SNAPSHOT y proyecto 0.2.0-SNAPSHOT. Es documentación retrospectiva: no modifica el código ni las versiones (D-036).
