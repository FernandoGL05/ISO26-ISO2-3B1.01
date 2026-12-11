# CU07: Consultar seguimiento y revisiones (`RF07`)

CU07 permite al paciente consultar sus pruebas de seguimiento y revisiones periódicas. Para cada una ve el tipo de prueba, la descripción, la periodicidad, la fecha de la última prueba, la fecha prevista de la próxima revisión y las observaciones de preparación. La fecha prevista es orientativa: **no implica que exista una cita asignada**. El paciente solo puede ver sus propios seguimientos.

Decisión: D-003.

## Análisis

- **Actor principal:** Paciente.
- **Precondición:** sesión válida de CU01 con rol `PACIENTE` y una identidad clínica de paciente asociada.
- **Postcondición de éxito:** el paciente obtiene sus seguimientos, ordenados por la próxima revisión, o el detalle de uno de ellos. Cada consulta queda auditada (CU25). La consulta no modifica ningún dato.
- **Trazabilidad:** issues #115 (servidor) y #116 (cliente), implementación original en la PR #16 (22/11/2026, versión 1.0.0-SNAPSHOT), iteración IT6.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1[Rechazar: 401]
    B -- Sí --> C{Rol PACIENTE con identidad clínica?}
    C -- No --> C1[Auditar rechazo y devolver 403]
    C -- Sí --> D{Operación}
    D -- Consultar mis seguimientos --> E[Buscar los seguimientos del paciente]
    E --> F[Ordenar por próxima revisión; los que no tienen fecha, al final; a igual fecha, por identificador]
    F --> G[Auditar y devolver la lista: 200, puede estar vacía]
    D -- Consultar un seguimiento --> H[Indicar el seguimiento]
    H --> I{Identificador válido?}
    I -- No --> I1[Rechazar: 400]
    I -- Sí --> J{Existe y es del paciente?}
    J -- No --> J1[Auditar y devolver 404]
    J -- Sí --> K[Auditar y devolver el detalle: 200]
    B1 --> Z([Fin])
    C1 --> Z
    G --> Z
    I1 --> Z
    J1 --> Z
    K --> Z
```

El flujo recoge las decisiones de negocio de RF07. Los errores técnicos (método distinto de GET o parámetros de consulta) se tratan en el diseño. CU07 solo consulta. Los seguimientos los registra el propio sistema: en la versión actual, los datos de demostración.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class InterfazSeguimientos {
        <<boundary>>
        consultarMisSeguimientos()
        consultarDetalle()
    }
    class GestorSeguimientos {
        <<control>>
        consultarSeguimientos(paciente)
        consultarDetalle(paciente, seguimiento)
    }
    class Paciente {
        <<entity>>
        identificador
    }
    class SeguimientoPaciente {
        <<entity>>
        tipoPrueba
        descripcion
        periodicidadMeses
        fechaUltimaPrueba
        fechaProximaRevision
        observacionesPreparacion
    }
    InterfazSeguimientos --> GestorSeguimientos
    GestorSeguimientos --> SeguimientoPaciente : consulta
    Paciente "1" --> "0..*" SeguimientoPaciente : tiene
```

La periodicidad, las dos fechas y las observaciones son opcionales. Por ejemplo, una revisión única no tiene periodicidad, y un seguimiento puede no tener todavía una fecha prevista.

## Diseño

### Operaciones y contrato HTTP

| Operación | Método y ruta | Éxito | Errores |
| --- | --- | --- | --- |
| Consultar los seguimientos propios | `GET /api/seguimientos` | 200 (lista, puede estar vacía) | — |
| Consultar el detalle de uno | `GET /api/seguimientos/{id}` | 200 | 404 (inexistente o de otro paciente) |

Respuestas comunes a todas las rutas:
- 401 sin sesión, y 403 sin rol `PACIENTE` o sin identidad clínica, que se audita como `ACCESO_NO_AUTORIZADO`;
- 405 con un método distinto de GET, 400 si llegan parámetros de consulta y 404 si la ruta no existe;
- se auditan `CONSULTAR_SEGUIMIENTOS` y `CONSULTAR_DETALLE_SEGUIMIENTO`.

El JSON de cada seguimiento lleva `id`, `tipoPrueba`, `descripcion`, `periodicidadMeses`, `fechaUltimaPrueba`, `fechaProximaRevision` y `observacionesPreparacion`. Los opcionales que no tienen valor se envían como `null`.

### Secuencia: consultar los seguimientos propios

```mermaid
sequenceDiagram
    autonumber
    actor P as Paciente
    participant C as ClienteSeguimientosHttp
    participant H as SeguimientosHttpHandler
    participant Z as AutorizadorSeguimientosPorSesion
    participant S as ServicioSeguimientos
    participant R as RepositorioSeguimientos
    participant AU as ServicioAuditoria
    P->>C: consultarSeguimientos()
    C->>H: GET /api/seguimientos (Bearer token)
    H->>Z: autenticar(cabecera)
    alt sin sesión
        Z-->>H: vacío
        H-->>C: 401
    else sin rol PACIENTE o sin identidad clínica
        Z-->>H: IdentidadPaciente(tieneRolPaciente = false)
        H->>AU: registrar(CONSULTAR_SEGUIMIENTOS, ACCESO_NO_AUTORIZADO)
        H-->>C: 403
    else paciente válido
        Z-->>H: IdentidadPaciente(pacienteId)
        H->>S: consultarSeguimientos(pacienteId)
        S->>R: buscarPorPacienteId(pacienteId)
        R-->>S: seguimientos del paciente
        S->>S: ordenar por próxima revisión (sin fecha al final) e id
        S-->>H: List<SeguimientoPaciente>
        H->>AU: registrar(CONSULTAR_SEGUIMIENTOS, OK)
        H-->>C: 200 + lista JSON
    end
    C-->>P: ResultadoHttp
```

### Secuencia: consultar el detalle de un seguimiento

```mermaid
sequenceDiagram
    autonumber
    actor P as Paciente
    participant C as ClienteSeguimientosHttp
    participant H as SeguimientosHttpHandler
    participant Z as AutorizadorSeguimientosPorSesion
    participant S as ServicioSeguimientos
    participant R as RepositorioSeguimientos
    participant AU as ServicioAuditoria
    P->>C: consultarDetalle(seguimientoId)
    C->>H: GET /api/seguimientos/{id} (Bearer token)
    H->>Z: autenticar(cabecera)
    Z-->>H: IdentidadPaciente(pacienteId)
    H->>S: consultarDetalle(pacienteId, id)
    S->>R: buscarPorId(id)
    alt no existe o es de otro paciente
        S-->>H: NoSuchElementException
        H->>AU: registrar(CONSULTAR_DETALLE_SEGUIMIENTO, NO_ENCONTRADO_O_NO_AUTORIZADO)
        H-->>C: 404
    else propio
        S-->>H: SeguimientoPaciente
        H->>AU: registrar(CONSULTAR_DETALLE_SEGUIMIENTO, OK)
        H-->>C: 200 + seguimiento JSON
    end
    C-->>P: ResultadoHttp
```

Un seguimiento de otro paciente responde igual que uno inexistente (404). Así no se revela que existe.

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteSeguimientosHttp {
        +consultarSeguimientos() ResultadoHttp
        +consultarDetalle(seguimientoId) ResultadoHttp
    }
    class ResultadoHttp {
        <<record>>
        codigoHttp
        cuerpoJson
        +esExito() boolean
    }
    class SeguimientosHttpHandler {
        -RUTA = "/api/seguimientos"
        +handle(intercambio)
    }
    class AutorizadorSeguimientos {
        <<interface>>
        +autenticar(cabecera) Optional~IdentidadPaciente~
    }
    class IdentidadPaciente {
        <<record>>
        tieneRolPaciente
        pacienteId
        usuarioId
    }
    class AutorizadorSeguimientosPorSesion
    class AsociacionIdentidadesClinicas {
        +pacienteIdDe(usuarioId) Optional
    }
    class JsonSeguimientos
    class ServicioSeguimientos {
        -ORDEN_POR_PROXIMA_REVISION$
        +registrarSeguimiento(seguimiento) SeguimientoPaciente
        +consultarSeguimientos(pacienteId) List
        +consultarDetalle(pacienteId, seguimientoId) SeguimientoPaciente
    }
    class RepositorioSeguimientos {
        <<interface>>
        +registrar(seguimiento)
        +buscarPorId(id) Optional
        +buscarPorPacienteId(pacienteId) List
    }
    class RepositorioSeguimientosMemoria
    class SeguimientoPaciente {
        -String id
        -String pacienteId
        -String tipoPrueba
        -String descripcion
        -Integer periodicidadMeses
        -LocalDate fechaUltimaPrueba
        -LocalDate fechaProximaRevision
        -String observacionesPreparacion
    }
    class ServicioAuditoria
    class AutenticadorSesion
    ClienteSeguimientosHttp ..> SeguimientosHttpHandler : HTTP JSON
    ClienteSeguimientosHttp ..> ResultadoHttp
    SeguimientosHttpHandler --> AutorizadorSeguimientos
    SeguimientosHttpHandler --> ServicioSeguimientos
    SeguimientosHttpHandler --> ServicioAuditoria
    SeguimientosHttpHandler ..> JsonSeguimientos : serializa
    AutorizadorSeguimientos ..> IdentidadPaciente
    AutorizadorSeguimientosPorSesion ..|> AutorizadorSeguimientos
    AutorizadorSeguimientosPorSesion --> AutenticadorSesion
    AutorizadorSeguimientosPorSesion --> AsociacionIdentidadesClinicas
    ServicioSeguimientos --> RepositorioSeguimientos
    RepositorioSeguimientosMemoria ..|> RepositorioSeguimientos
    RepositorioSeguimientos ..> SeguimientoPaciente : almacena
```

### Reglas de negocio

1. **Privacidad.** El paciente solo ve sus seguimientos. El identificador de paciente sale de la sesión (CU01) y no de la petición. Un seguimiento ajeno se trata como inexistente.
2. **Orden.** Los seguimientos se ordenan por la próxima revisión, de la más cercana a la más lejana. Los que no tienen fecha van al final, y a igual fecha se ordenan por identificador.
3. **Datos opcionales.** La periodicidad (si existe, al menos 1 mes), las fechas y las observaciones son opcionales. Las observaciones, si se indican, no pueden estar en blanco.
4. **Fecha orientativa.** La fecha de la próxima revisión no es una cita ni la crea.
5. **Identificador único.** No se pueden registrar dos seguimientos con el mismo identificador.

## Dependencias y limitaciones

- Depende de CU01 (sesión, rol e identidad clínica) y de CU25 (auditoría).
- Ningún caso de uso registra seguimientos desde la API: solo se cargan con los datos de demostración. CU09 genera necesidades de cita, pero no crea seguimientos de CU07.
- Los datos se guardan en memoria y se pierden al reiniciar el servidor.

## Pruebas y trazabilidad

- El diseño de pruebas está en `docs/pruebas/CU07-diseno-pruebas.md` (casos CP-CU07-01 a 40) y se ejecuta con `CU07SeguimientosParametrizadaTest`.
- Otras pruebas: `SeguimientoPacienteTest`, `ServicioSeguimientosTest`, `RepositorioSeguimientosMemoriaTest`, `SeguimientosHttpHandlerTest` y `ClienteSeguimientosHttpTest`.
- Versión de la documentación: servidor y cliente 1.6.0-SNAPSHOT y proyecto 0.2.0-SNAPSHOT. Es documentación retrospectiva: no modifica el código ni las versiones (D-036).
