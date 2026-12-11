# CU09: Generar necesidad de cita de seguimiento (`RF09`)

CU09 permite al médico prescribir un seguimiento periódico a un paciente vinculado: tipo de prueba, motivo clínico, periodicidad en meses, fecha de la primera revisión y prioridad. Con cada prescripción, el sistema **genera automáticamente las necesidades de cita** de las revisiones que caen dentro del horizonte inicial (12 meses). Estas necesidades se pueden ampliar hasta el horizonte máximo (120 meses). El sistema no asigna fecha, sala ni profesional, porque eso corresponde a Admisión.

Decisiones: D-003 y D-007.

## Análisis

- **Actor principal:** Médico.
- **Precondición:** sesión válida de CU01 con rol `MEDICO` y una identidad clínica de médico asociada. El paciente debe estar vinculado con ese médico.
- **Postcondición de éxito:** la prescripción queda `ACTIVA` y existen las necesidades de cita `PENDIENTE_PROGRAMACION` de cada revisión del horizonte, sin duplicados. Todas las operaciones quedan auditadas (CU25).
- **Trazabilidad:** issues #118 (servidor) y #119 (cliente), implementación original en la PR #19 (22/11/2026, versión 1.0.0-SNAPSHOT), iteración IT6.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1[Rechazar: 401]
    B -- Sí --> C{Rol MEDICO con identidad clínica?}
    C -- No --> C1[Auditar rechazo y devolver 403]
    C -- Sí --> D{Operación}
    D -- Prescribir --> E[Indicar paciente, tipo de prueba, motivo, periodicidad, 1.ª revisión y prioridad]
    E --> F{Datos válidos? periodicidad > 0 y 1.ª revisión entre hoy y hoy + 120 meses}
    F -- No --> F1[Rechazar: 400]
    F -- Sí --> G{Paciente vinculado con el médico?}
    G -- No --> G1[Auditar y devolver 403]
    G -- Sí --> H[Guardar prescripción ACTIVA]
    H --> I[Calcular cada revisión desde la 1.ª fecha: 1.ª + n × periodicidad]
    I --> J{Revisión dentro del horizonte inicial de 12 meses?}
    J -- Sí --> K{Ya existe la necesidad de esa fecha?}
    K -- No --> L[Crear necesidad PENDIENTE_PROGRAMACION sin cita]
    K -- Sí --> I
    L --> I
    J -- No --> M[Auditar y devolver 201 con la prescripción]
    D -- Consultar prescripciones --> N[Listar las propias, de la más reciente a la más antigua: 200]
    D -- Consultar detalle o necesidades --> O{Existe y es del médico?}
    O -- No --> O1[Auditar y devolver 404]
    O -- Sí --> P[Devolver el detalle o las necesidades ordenadas por fecha: 200]
    B1 --> Z([Fin])
    C1 --> Z
    F1 --> Z
    G1 --> Z
    M --> Z
    N --> Z
    O1 --> Z
    P --> Z
```

El flujo recoge las decisiones de negocio de RF09. Los errores técnicos (método no permitido, JSON mal formado o parámetros de consulta) se tratan en el diseño. Ampliar el horizonte (`generarNecesidadesHasta`) repite el mismo cálculo de revisiones con otra fecha límite, como mucho hoy + 120 meses. Hoy solo se usa desde el servicio, porque no tiene ruta HTTP.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class InterfazSeguimientoPeriodico {
        <<boundary>>
        prescribir()
        consultarPrescripciones()
        consultarDetalle()
        consultarNecesidades()
    }
    class GestorSeguimientoPeriodico {
        <<control>>
        registrarPrescripcion()
        generarNecesidades()
        consultar()
    }
    class PoliticaVinculoMedicoPaciente {
        <<control>>
        puedePrescribir(medico, paciente)
    }
    class PrescripcionSeguimiento {
        <<entity>>
        medico
        paciente
        tipoPrueba
        motivoClinico
        periodicidadMeses
        fechaPrimeraRevision
        prioridad
        estado
    }
    class NecesidadCitaSeguimiento {
        <<entity>>
        fechaPrevista
        estado
        cita
    }
    InterfazSeguimientoPeriodico --> GestorSeguimientoPeriodico
    GestorSeguimientoPeriodico --> PoliticaVinculoMedicoPaciente : comprueba
    GestorSeguimientoPeriodico --> PrescripcionSeguimiento : crea
    GestorSeguimientoPeriodico --> NecesidadCitaSeguimiento : genera
    PrescripcionSeguimiento "1" --> "0..*" NecesidadCitaSeguimiento : origina
```

La necesidad de cita es una entidad distinta de la cita (D-007). Admisión la convertirá en una cita fuera de CU09, por eso nace sin cita asignada.

## Diseño

### Operaciones y contrato HTTP

| Operación | Método y ruta | Éxito | Errores |
| --- | --- | --- | --- |
| Prescribir seguimiento | `POST /api/prescripciones-seguimiento` | 201 | 400, 403 (paciente no vinculado) |
| Consultar prescripciones propias | `GET /api/prescripciones-seguimiento` | 200 | — |
| Consultar el detalle | `GET /api/prescripciones-seguimiento/{id}` | 200 | 404 (inexistente o de otro médico) |
| Consultar las necesidades de cita | `GET /api/prescripciones-seguimiento/{id}/necesidades-cita` | 200 | 404 |

Respuestas comunes a todas las rutas:
- 401 sin sesión, y 403 sin rol `MEDICO` o sin identidad clínica, que se audita como `ACCESO_NO_AUTORIZADO`;
- 405 con un método no permitido y 400 si llegan parámetros de consulta;
- se auditan `REGISTRAR_PRESCRIPCION_SEGUIMIENTO`, `CONSULTAR_PRESCRIPCIONES_SEGUIMIENTO`, `CONSULTAR_DETALLE_PRESCRIPCION_SEGUIMIENTO` y `CONSULTAR_NECESIDADES_CITA_SEGUIMIENTO`.

### Secuencia: prescribir un seguimiento

```mermaid
sequenceDiagram
    autonumber
    actor M as Médico
    participant C as ClienteSeguimientoPeriodicoHttp
    participant H as PrescripcionesSeguimientoHttpHandler
    participant Z as AutorizadorPrescripcionesSeguimientoPorSesion
    participant S as ServicioPrescripcionesSeguimiento
    participant P as PoliticaPrescripcionSeguimiento
    participant RP as RepositorioPrescripcionesSeguimiento
    participant RN as RepositorioNecesidadesCitaSeguimiento
    participant AU as ServicioAuditoria
    M->>C: registrarPrescripcion(DatosPrescripcion)
    C->>H: POST /api/prescripciones-seguimiento (Bearer token)
    H->>Z: autenticar(cabecera)
    alt sin sesión, sin rol MEDICO o sin identidad clínica
        Z-->>H: vacío / IdentidadMedico no válida
        H-->>C: 401 / 403 (403 auditado)
    else médico válido
        Z-->>H: IdentidadMedico(medicoId)
        H->>H: parsear JSON, prioridad y fecha ISO
        H->>S: registrarPrescripcion(medicoId, pacienteId, ...)
        S->>S: validar campos, periodicidad y fecha (hoy .. hoy + 120 meses)
        alt datos no válidos
            S-->>H: IllegalArgumentException
            H-->>C: 400
        else datos válidos
            S->>P: puedePrescribir(medicoId, pacienteId)
            alt paciente no vinculado
                P-->>S: false
                S-->>H: PrescripcionSeguimientoNoPermitidaException
                H->>AU: registrar(REGISTRAR_..., PACIENTE_NO_AUTORIZADO)
                H-->>C: 403
            else vinculado
                P-->>S: true
                S->>RP: guardar(prescripción ACTIVA)
                loop cada revisión hasta hoy + 12 meses
                    S->>RN: guardarSiNoExiste(necesidad PENDIENTE_PROGRAMACION)
                end
                S-->>H: PrescripcionSeguimiento
                H->>AU: registrar(REGISTRAR_PRESCRIPCION_SEGUIMIENTO, OK)
                H-->>C: 201 + prescripción
            end
        end
    end
    C-->>M: ResultadoHttp
```

### Secuencia: consultar las necesidades de cita

```mermaid
sequenceDiagram
    autonumber
    actor M as Médico
    participant C as ClienteSeguimientoPeriodicoHttp
    participant H as PrescripcionesSeguimientoHttpHandler
    participant Z as AutorizadorPrescripcionesSeguimientoPorSesion
    participant S as ServicioPrescripcionesSeguimiento
    participant RP as RepositorioPrescripcionesSeguimiento
    participant RN as RepositorioNecesidadesCitaSeguimiento
    participant AU as ServicioAuditoria
    M->>C: consultarNecesidadesCita(prescripcionId)
    C->>H: GET /api/prescripciones-seguimiento/{id}/necesidades-cita
    H->>Z: autenticar(cabecera)
    Z-->>H: IdentidadMedico(medicoId)
    H->>S: consultarNecesidadesCita(medicoId, id)
    S->>RP: buscarPorId(id)
    alt no existe o es de otro médico
        S-->>H: NoSuchElementException
        H->>AU: registrar(CONSULTAR_NECESIDADES_..., NO_ENCONTRADA_O_NO_AUTORIZADA)
        H-->>C: 404
    else propia
        S->>RN: buscarPorPrescripcionId(id)
        S->>S: ordenar por fecha prevista e id
        S-->>H: List<NecesidadCitaSeguimiento>
        H->>AU: registrar(CONSULTAR_NECESIDADES_CITA_SEGUIMIENTO, OK)
        H-->>C: 200 + necesidades
    end
    C-->>M: ResultadoHttp
```

Una prescripción de otro médico responde igual que una inexistente (404). Así no se revela que existe.

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteSeguimientoPeriodicoHttp {
        +registrarPrescripcion(DatosPrescripcion) ResultadoHttp
        +consultarPrescripciones() ResultadoHttp
        +consultarDetalle(id) ResultadoHttp
        +consultarNecesidadesCita(id) ResultadoHttp
    }
    class DatosPrescripcion {
        <<record>>
        pacienteId
        tipoPrueba
        motivoClinico
        periodicidadMeses
        fechaPrimeraRevision
        prioridad
    }
    class PrescripcionesSeguimientoHttpHandler {
        -RUTA = "/api/prescripciones-seguimiento"
        +handle(intercambio)
    }
    class AutorizadorPrescripcionesSeguimiento {
        <<interface>>
        +autenticar(cabecera) Optional~IdentidadMedico~
    }
    class AutorizadorPrescripcionesSeguimientoPorSesion
    class AsociacionIdentidadesClinicas {
        +medicoIdDe(usuarioId) Optional
    }
    class JsonPrescripcionesSeguimiento
    class ServicioPrescripcionesSeguimiento {
        +HORIZONTE_INICIAL_PREDETERMINADO_MESES = 12$
        +HORIZONTE_MAXIMO_MESES = 120$
        +registrarPrescripcion(...) PrescripcionSeguimiento
        +consultarPrescripciones(medicoId) List
        +consultarDetalle(medicoId, id) PrescripcionSeguimiento
        +consultarNecesidadesCita(medicoId, id) List
        +generarNecesidadesHasta(medicoId, id, fechaLimite) int
        +generarNecesidadesHasta(fechaLimite) int
        -generarNecesidades(prescripcion, limite, hoy) int
        -fechaDeRecurrencia(prescripcion, indice) LocalDate
    }
    class PoliticaPrescripcionSeguimiento {
        <<interface>>
        +puedePrescribir(medicoId, pacienteId) boolean
    }
    class PrescripcionSeguimientoNoPermitidaException
    class RepositorioPrescripcionesSeguimiento {
        <<interface>>
        +guardar(prescripcion)
        +buscarPorId(id) Optional
        +buscarPorMedicoId(medicoId) List
        +buscarTodas() List
    }
    class RepositorioNecesidadesCitaSeguimiento {
        <<interface>>
        +guardarSiNoExiste(necesidad) boolean
        +buscarPorPrescripcionYFecha(id, fecha) Optional
        +buscarPorPrescripcionId(id) List
    }
    class RepositorioPrescripcionesSeguimientoMemoria
    class RepositorioNecesidadesCitaSeguimientoMemoria
    class PrescripcionSeguimiento {
        -String id
        -String medicoId
        -String pacienteId
        -String tipoPrueba
        -String motivoClinico
        -int periodicidadMeses
        -LocalDate fechaPrimeraRevision
        -PrioridadSeguimiento prioridad
        -LocalDate fechaCreacion
        -EstadoPrescripcionSeguimiento estado
    }
    class NecesidadCitaSeguimiento {
        -String id
        -String prescripcionId
        -LocalDate fechaPrevista
        -EstadoNecesidadCitaSeguimiento estado
        -String citaId
    }
    class PrioridadSeguimiento {
        <<enumeration>>
        URGENTE
        PREFERENTE
        ORDINARIA
    }
    class EstadoPrescripcionSeguimiento {
        <<enumeration>>
        ACTIVA
    }
    class EstadoNecesidadCitaSeguimiento {
        <<enumeration>>
        PENDIENTE_PROGRAMACION
        PROGRAMADA
    }
    class ServicioAuditoria
    class AutenticadorSesion
    ClienteSeguimientoPeriodicoHttp ..> PrescripcionesSeguimientoHttpHandler : HTTP JSON
    ClienteSeguimientoPeriodicoHttp ..> DatosPrescripcion
    PrescripcionesSeguimientoHttpHandler --> AutorizadorPrescripcionesSeguimiento
    PrescripcionesSeguimientoHttpHandler --> ServicioPrescripcionesSeguimiento
    PrescripcionesSeguimientoHttpHandler --> ServicioAuditoria
    PrescripcionesSeguimientoHttpHandler ..> JsonPrescripcionesSeguimiento : serializa y parsea
    AutorizadorPrescripcionesSeguimientoPorSesion ..|> AutorizadorPrescripcionesSeguimiento
    AutorizadorPrescripcionesSeguimientoPorSesion --> AutenticadorSesion
    AutorizadorPrescripcionesSeguimientoPorSesion --> AsociacionIdentidadesClinicas
    ServicioPrescripcionesSeguimiento --> PoliticaPrescripcionSeguimiento
    ServicioPrescripcionesSeguimiento --> RepositorioPrescripcionesSeguimiento
    ServicioPrescripcionesSeguimiento --> RepositorioNecesidadesCitaSeguimiento
    ServicioPrescripcionesSeguimiento ..> PrescripcionSeguimientoNoPermitidaException : lanza
    RepositorioPrescripcionesSeguimientoMemoria ..|> RepositorioPrescripcionesSeguimiento
    RepositorioNecesidadesCitaSeguimientoMemoria ..|> RepositorioNecesidadesCitaSeguimiento
    RepositorioPrescripcionesSeguimiento ..> PrescripcionSeguimiento : almacena
    RepositorioNecesidadesCitaSeguimiento ..> NecesidadCitaSeguimiento : almacena
    PrescripcionSeguimiento --> PrioridadSeguimiento
    PrescripcionSeguimiento --> EstadoPrescripcionSeguimiento
    NecesidadCitaSeguimiento --> EstadoNecesidadCitaSeguimiento
```

### Reglas de negocio

1. **Vínculo médico-paciente.** Solo se prescribe a pacientes vinculados con el médico (`PoliticaPrescripcionSeguimiento`). Si no lo están, la respuesta es 403. Los datos se validan antes de consultar la política.
2. **Fechas admitidas.** La primera revisión debe estar entre hoy y hoy + 120 meses, ambos incluidos. La periodicidad debe ser de al menos 1 mes.
3. **Cálculo de cada revisión.** Cada revisión se calcula desde la fecha original: 1.ª revisión + n × periodicidad. Si el día no existe en un mes, se toma el último día de ese mes (31/01 → 28/02 → 31/03). Así una revisión no se va adelantando mes a mes.
4. **Horizonte.** Al prescribir se generan las revisiones hasta hoy + 12 meses (incluido). Ampliar admite como mucho hoy + 120 meses y nunca crea dos necesidades para la misma prescripción y la misma fecha.
5. **Necesidad, no cita.** Las necesidades nacen `PENDIENTE_PROGRAMACION` y sin cita (D-007). La asignación de la cita queda fuera de CU09.

## Dependencias y limitaciones

- Depende de CU01 (sesión, rol e identidad clínica) y de CU25 (auditoría).
- Los vínculos médico-paciente de la aplicación están fijados en `AplicacionServidor` (`medico-1` con `paciente-1`). No se leen de CU15.
- Ampliar el horizonte no tiene ruta HTTP. Tampoco hay una tarea programada que llame a `generarNecesidadesHasta(LocalDate)`.
- Ningún caso de uso convierte las necesidades en citas: el estado `PROGRAMADA` existe, pero ningún caso de uso lo asigna todavía. CU09 tampoco crea registros de CU07.
- Los datos se guardan en memoria y se pierden al reiniciar el servidor.

## Pruebas y trazabilidad

- El diseño de pruebas está en `docs/pruebas/CU09-diseno-pruebas.md` (casos CP-CU09-01 a 62) y se ejecuta con `CU09SeguimientosPeriodicosParametrizadaTest`.
- Otras pruebas: `ServicioPrescripcionesSeguimientoTest`, `PrescripcionSeguimientoTest`, `RepositorioPrescripcionesSeguimientoMemoriaTest`, `PrescripcionesSeguimientoHttpHandlerTest` y `ClienteSeguimientoPeriodicoHttpTest`.
- Versión de la documentación: servidor y cliente 1.6.0-SNAPSHOT y proyecto 0.2.0-SNAPSHOT. Es documentación retrospectiva: no modifica el código ni las versiones (D-036).
