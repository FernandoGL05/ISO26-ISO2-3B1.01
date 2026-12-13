# CU04: Consultar historial de pruebas realizadas (RF04)

## 1. Contexto y análisis

CU04 permite al paciente autenticado consultar su historial de pruebas diagnósticas realizadas, ordenado cronológicamente desde la más reciente, registrando el acceso en auditoría (`CU25`).

- **Actor principal:** Paciente (`Rol.PACIENTE`).
- **Precondición:** sesión válida autenticada mediante `CU01` con asociación clínica de paciente.
- **Postcondición de éxito:** devolución de la lista ordenada de `PruebaRealizada` del paciente autenticado y registro del evento `CONSULTAR_HISTORIAL` en `ServicioAuditoria`.
- **Trazabilidad:** `RF04`, iteración `IT7` (regularización retrospectiva en `IT10`), rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Solicitar historial de pruebas]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol PACIENTE con pacienteId?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G[Consultar pruebas realizadas de pacienteId]
    G --> H[Ordenar por fecha descendente e id ascendente]
    H --> I[Auditar CONSULTAR_HISTORIAL y devolver 200]
    D --> J([Fin])
    F --> J
    I --> J
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction TB
    class InterfazHistorialPruebas {
        <<boundary>>
        solicitarHistorial()
        mostrarPruebas()
    }
    class GestorHistorialPruebas {
        <<control>>
        registrarPruebaRealizada()
        consultarHistorial(pacienteId, usuarioId)
    }
    class Paciente {
        <<entity>>
        pacienteId
    }
    class PruebaRealizada {
        <<entity>>
        id
        tipoPrueba
        fechaHoraRealizacion
        solicitudId
        citaId
    }
    InterfazHistorialPruebas --> GestorHistorialPruebas
    GestorHistorialPruebas ..> Paciente : filtra propietario
    GestorHistorialPruebas ..> PruebaRealizada : registra y ordena
    Paciente "1" -- "0..*" PruebaRealizada : historial
```

## 2. Operaciones y contrato HTTP

| Método | Ruta | Operación | Respuesta éxito |
| --- | --- | --- | --- |
| `GET` | `/api/historial-pruebas` | Obtiene el historial ordenado del paciente autenticado | `200 OK` |

Errores principales: `400` (parámetros de consulta no admitidos o datos inválidos), `401` (sin sesión válida), `403` (sin rol `PACIENTE` o sin asociación clínica), `404` (ruta no encontrada), `405` (método HTTP distinto de `GET`).

## 3. Reglas de negocio

- `PruebaRealizada` exige `id`, `pacienteId`, `tipoPrueba` no nulos ni en blanco y `fechaHoraRealizacion` no nula; `solicitudId` y `citaId` son opcionales (`null` o texto no en blanco).
- El historial devuelto solo contiene pruebas del `pacienteId` obtenido de la sesión autenticada (`CU01`), nunca de parámetros externos.
- El orden es determinista: fecha y hora de realización descendente y, en caso de empate, `id` ascendente.
- La consulta con auditoría (`consultarHistorial(pacienteId, usuarioId)`) valida `usuarioId` obligatorio y registra `CONSULTAR_HISTORIAL` sobre `HISTORIAL_CLINICO`.

## 4. Diseño: secuencias de las operaciones principales

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteHistorialPruebasHttp
    participant H as HistorialPruebasHttpHandler
    participant A as AutorizadorHistorialPruebas
    participant S as ServicioHistorialPruebas
    participant R as RepositorioHistorialPruebas
    participant AU as ServicioAuditoria

    P->>C: consultarHistorial()
    C->>H: GET /api/historial-pruebas + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: IdentidadPaciente(pacienteId, usuarioId)
    H->>S: consultarHistorial(pacienteId, usuarioId)
    S->>R: buscarPorPacienteId(pacienteId)
    R-->>S: List<PruebaRealizada>
    S->>S: ordenar por fechaHoraRealizacion desc, id asc
    S->>AU: registrar(CONSULTAR_HISTORIAL, HISTORIAL_CLINICO, pacienteId)
    S-->>H: List<PruebaRealizada> ordenada
    H-->>C: 200 JSON historial
```

## 5. Diseño de clases e implementación

```mermaid
classDiagram
    class ClienteHistorialPruebasHttp {
        +consultarHistorial()
    }
    class HistorialPruebasHttpHandler {
        +handle(exchange)
        +registrarEn(server, servicio, autorizador, auditoria)
    }
    class AutorizadorHistorialPruebas {
        <<interface>>
        +autenticar(cabecera)
    }
    class ServicioHistorialPruebas {
        +registrarPruebaRealizada(...)
        +consultarHistorial(pacienteId)
        +consultarHistorial(pacienteId, usuarioId)
    }
    class RepositorioHistorialPruebas {
        <<interface>>
        +registrar(prueba)
        +buscarPorPacienteId(pacienteId)
    }
    class RepositorioHistorialPruebasMemoria
    class PruebaRealizada

    ClienteHistorialPruebasHttp ..> HistorialPruebasHttpHandler : HTTP/JSON
    HistorialPruebasHttpHandler --> AutorizadorHistorialPruebas
    HistorialPruebasHttpHandler --> ServicioHistorialPruebas
    ServicioHistorialPruebas --> RepositorioHistorialPruebas
    RepositorioHistorialPruebas <|.. RepositorioHistorialPruebasMemoria
    ServicioHistorialPruebas ..> PruebaRealizada : gestiona
```

## 6. Integración con otros casos de uso

- **CU01 (`AutenticadorSesion` y `AsociacionIdentidadesClinicas`):** vinculación de sesión con `pacienteId`.
- **CU12 / CU13 / CU14 (`RepositorioHistorialPruebas` compartido):** las pruebas registradas en `CU13` se reflejan en `CU04`, permiten generar informes (`CU12`) y calcular tiempos de espera (`CU14`).
- **CU25 (`ServicioAuditoria`):** registro de consultas y denegaciones de acceso al historial clínico.

## 7. Verificación y trazabilidad

- Pruebas existentes (`ServicioHistorialPruebasTest`, `HistorialPruebasHttpHandlerTest`, `ClienteHistorialPruebasHttpTest`) completadas con `docs/pruebas/CU04-diseno-pruebas.md` y `CU04HistorialPruebasParametrizadaTest`.
