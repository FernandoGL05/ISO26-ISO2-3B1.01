# CU05: Comunicar incidencias (RF05)

## 1. Contexto y análisis

CU05 permite al paciente autenticado comunicar incidencias relacionadas con su atención o sus citas, consultar la lista de sus incidencias y ver el detalle de cada una de ellas.

- **Actor principal:** Paciente (`Rol.PACIENTE`).
- **Precondición:** sesión válida autenticada mediante `CU01` con asociación clínica de paciente.
- **Postcondición de éxito:** incidencia creada con estado inicial `RECIBIDA`, consultada o detallada exclusivamente para su propietario, quedando registrada en `ServicioAuditoria` (`CU25`).
- **Trazabilidad:** `RF05`, iteración `IT8` (regularización retrospectiva en `IT10`), rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar comunicar, listar o ver detalle de incidencia]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol PACIENTE con pacienteId?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Comunicar --> H[Introducir asunto, descripción y citaId opcional]
    H --> I{Datos y longitudes válidos?}
    I -- No --> J[Rechazar solicitud: 400]
    I -- Sí --> K[Crear Incidencia RECIBIDA y auditar: 201]
    G -- Listar --> L[Recuperar incidencias de pacienteId, auditar: 200]
    G -- Detalle --> M{Incidencia existe y pertenece al paciente?}
    M -- Sí --> N[Auditar consulta y devolver 200]
    M -- No --> O[Auditar rechazo y devolver 404]
    D --> P([Fin])
    F --> P
    J --> P
    K --> P
    L --> P
    N --> P
    O --> P
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction TB
    class InterfazIncidencias {
        <<boundary>>
        comunicarIncidencia()
        listarIncidencias()
        verDetalleIncidencia(id)
    }
    class GestorIncidencias {
        <<control>>
        comunicarIncidencia(pacienteId, asunto, descripcion, citaId)
        consultarIncidencias(pacienteId)
        consultarDetalle(pacienteId, incidenciaId)
    }
    class Paciente {
        <<entity>>
        pacienteId
    }
    class Incidencia {
        <<entity>>
        id
        asunto
        descripcion
        citaId
        fechaHoraCreacion
        estado
    }
    InterfazIncidencias --> GestorIncidencias
    GestorIncidencias ..> Paciente : filtra propietario
    GestorIncidencias ..> Incidencia : crea y consulta
    Paciente "1" -- "0..*" Incidencia : comunica
```

## 2. Operaciones y contrato HTTP

| Método | Ruta | Operación | Respuesta éxito |
| --- | --- | --- | --- |
| `POST` | `/api/incidencias` | Registra una nueva incidencia para el paciente autenticado | `201 Created` |
| `GET` | `/api/incidencias` | Lista las incidencias del paciente autenticado | `200 OK` |
| `GET` | `/api/incidencias/{id}` | Obtiene el detalle de una incidencia propia | `200 OK` |

Errores principales: `400` (cuerpo inválido, > 16 KiB, longitudes excedidas o parámetros de consulta), `401` (sin sesión válida), `403` (rol distinto de `PACIENTE`), `404` (incidencia inexistente o de otro paciente), `405` (método HTTP no permitido con cabecera `Allow`).

## 3. Reglas de negocio

- `asunto` es obligatorio, no en blanco y con longitud máxima de `120` caracteres.
- `descripcion` es obligatoria, no en blanco y con longitud máxima de `2000` caracteres.
- `citaId` es opcional (`null`), pero si se informa no puede estar vacío ni compuesto solo por espacios.
- Toda incidencia nueva nace con estado `EstadoIncidencia.RECIBIDA` y marca temporal del servidor.
- `consultarDetalle` exige que la incidencia pertenezca al `pacienteId` autenticado; si es ajena o no existe responde `404`.

## 4. Diseño: secuencias de las operaciones principales

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteIncidenciasHttp
    participant H as IncidenciasHttpHandler
    participant A as AutorizadorIncidencias
    participant S as ServicioIncidencias
    participant R as RepositorioIncidencias
    participant AU as ServicioAuditoria

    P->>C: comunicarIncidencia(asunto, descripcion, citaId)
    C->>H: POST /api/incidencias + JSON + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: IdentidadPaciente(pacienteId, usuarioId)
    H->>S: comunicarIncidencia(pacienteId, asunto, descripcion, citaId)
    S->>R: guardar(Incidencia RECIBIDA)
    S-->>H: Incidencia creada
    H->>AU: registrar(COMUNICAR_INCIDENCIA)
    H-->>C: 201 JSON Incidencia

    P->>C: consultarDetalle(id)
    C->>H: GET /api/incidencias/{id} + Bearer
    H->>S: consultarDetalle(pacienteId, id)
    S->>R: buscarPorId(id)
    R-->>S: Optional<Incidencia>
    S-->>H: Incidencia propia
    H->>AU: registrar(CONSULTAR_INCIDENCIA)
    H-->>C: 200 JSON Incidencia
```

## 5. Diseño de clases e implementación

```mermaid
classDiagram
    class ClienteIncidenciasHttp {
        +comunicarIncidencia(...)
        +consultarIncidencias()
        +consultarDetalle(id)
    }
    class IncidenciasHttpHandler {
        +handle(exchange)
        +registrarEn(server, servicio, autorizador, auditoria)
    }
    class AutorizadorIncidencias {
        <<interface>>
        +autenticar(cabecera)
    }
    class ServicioIncidencias {
        +comunicarIncidencia(pacienteId, asunto, descripcion, citaId)
        +consultarIncidencias(pacienteId)
        +consultarDetalle(pacienteId, incidenciaId)
    }
    class RepositorioIncidencias {
        <<interface>>
        +guardar(incidencia)
        +buscarPorId(id)
        +buscarPorPacienteId(pacienteId)
    }
    class RepositorioIncidenciasMemoria
    class Incidencia

    ClienteIncidenciasHttp ..> IncidenciasHttpHandler : HTTP/JSON
    IncidenciasHttpHandler --> AutorizadorIncidencias
    IncidenciasHttpHandler --> ServicioIncidencias
    ServicioIncidencias --> RepositorioIncidencias
    RepositorioIncidencias <|.. RepositorioIncidenciasMemoria
    ServicioIncidencias ..> Incidencia : gestiona
```

## 6. Integración con otros casos de uso

- **CU01 (`AutenticadorSesion` y `AsociacionIdentidadesClinicas`):** obtención de identidad de paciente.
- **CU12 / CU13 (`RepositorioIncidencias` compartido):** incidencias de realización se integran en el listado del paciente.
- **CU25 (`ServicioAuditoria`):** auditoría de creación, consulta y denegaciones.

## 7. Verificación y trazabilidad

- Pruebas existentes (`ServicioIncidenciasTest`, `IncidenciasHttpHandlerTest`, `ClienteIncidenciasHttpTest`) ampliadas con `docs/pruebas/CU05-diseno-pruebas.md` y `CU05IncidenciasParametrizadaTest`.
