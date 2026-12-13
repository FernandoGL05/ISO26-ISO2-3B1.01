# CU03: Recibir notificaciones y recordatorios (RF03)

## 1. Contexto y análisis

CU03 permite al paciente autenticado consultar sus notificaciones y recordatorios (citas próximas, preparación previa de pruebas y disponibilidad de informes) y marcarlos como leídos.

- **Actor principal:** Paciente (`Rol.PACIENTE`).
- **Precondición:** sesión válida autenticada mediante `CU01` con asociación clínica de paciente.
- **Postcondición de éxito:** consulta de la lista ordenada de notificaciones propias o marcado persistente de una notificación propia como leída (`leida = true`), con registro en `ServicioAuditoria` (`CU25`).
- **Trazabilidad:** `RF03`, iteración `IT7` (documentación y pruebas retrospectivas en `IT10`), rama `docs/cu01-cu03-cu04-cu05-documentacion-y-pruebas`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar consultar notificaciones o marcar como leída]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol PACIENTE con pacienteId?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Consultar --> H[Recuperar notificaciones de pacienteId]
    H --> I[Auditar CONSULTAR_NOTIFICACIONES y devolver 200]
    G -- Marcar leída --> J{Notificación existe y pertenece al paciente?}
    J -- No --> K[Auditar rechazo y devolver 404]
    J -- Sí --> L[Marcar leida=true, auditar y devolver 200]
    D --> M([Fin])
    F --> M
    I --> M
    K --> M
    L --> M
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction TB
    class InterfazNotificaciones {
        <<boundary>>
        listarNotificaciones()
        marcarComoLeida(id)
    }
    class GestorNotificaciones {
        <<control>>
        generarRecordatorios()
        registrarPreparacion()
        registrarInformeDisponible()
        consultarNotificaciones(pacienteId)
        marcarComoLeida(pacienteId, id)
    }
    class Paciente {
        <<entity>>
        pacienteId
    }
    class Notificacion {
        <<entity>>
        id
        tipo
        mensaje
        referenciaId
        fechaHoraCreacion
        momentoAviso
        leida
    }
    InterfazNotificaciones --> GestorNotificaciones
    GestorNotificaciones ..> Paciente : filtra por propietario
    GestorNotificaciones ..> Notificacion : crea, consulta y actualiza
    Paciente "1" -- "0..*" Notificacion : recibe
```

## 2. Operaciones y contrato HTTP

| Método | Ruta | Operación | Respuesta éxito |
| --- | --- | --- | --- |
| `GET` | `/api/notificaciones` | Lista las notificaciones del paciente autenticado | `200 OK` |
| `POST` | `/api/notificaciones/{id}/leida` | Marca una notificación propia como leída | `200 OK` |

Errores principales: `400` (parámetros inválidos), `401` (sin sesión válida), `403` (sin rol paciente o sin asociación clínica), `404` (notificación inexistente o perteneciente a otro paciente), `405` (método HTTP no permitido con cabecera `Allow`).

## 3. Reglas de negocio

- `Notificacion` valida `id`, `pacienteId`, `referenciaId` y `mensaje` obligatorios (no nulos ni en blanco) y `tipo` / `fechaHoraCreacion` no nulos.
- Si `tipo == RECORDATORIO_CITA`, `momentoAviso` es obligatorio; para `PREPARACION_PRUEBA` e `INFORME_DISPONIBLE` debe ser `null`.
- `generarRecordatoriosCitasProximas` calcula un identificador determinista para evitar duplicados dentro de la ventana de anticipación configurada (`Duration` > 0).
- `marcarComoLeida` exige coincidencia exacta entre el `pacienteId` autenticado y el propietario de la notificación; en caso contrario lanza `NoSuchElementException` (`404`) para no revelar notificaciones ajenas.

## 4. Diseño: secuencias de las operaciones principales

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteNotificacionesHttp
    participant H as NotificacionesHttpHandler
    participant A as AutorizadorNotificaciones
    participant S as ServicioNotificaciones
    participant R as RepositorioNotificaciones
    participant AU as ServicioAuditoria

    P->>C: consultarNotificaciones()
    C->>H: GET /api/notificaciones + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: IdentidadPaciente(pacienteId, usuarioId)
    H->>S: consultarNotificaciones(pacienteId)
    S->>R: buscarPorPacienteId(pacienteId)
    R-->>S: List<Notificacion>
    S-->>H: notificaciones
    H->>AU: registrar(CONSULTAR_NOTIFICACIONES)
    H-->>C: 200 JSON lista de notificaciones

    P->>C: marcarComoLeida(id)
    C->>H: POST /api/notificaciones/{id}/leida + Bearer
    H->>S: marcarComoLeida(pacienteId, id)
    S->>R: buscarPorId(id) y marcarComoLeida(id)
    S-->>H: Notificacion
    H->>AU: registrar(MARCAR_NOTIFICACION_LEIDA)
    H-->>C: 200 JSON Notificacion
```

## 5. Diseño de clases e implementación

```mermaid
classDiagram
    class ClienteNotificacionesHttp {
        +consultarNotificaciones()
        +marcarComoLeida(id)
    }
    class NotificacionesHttpHandler {
        +handle(exchange)
        +registrarEn(server, servicio, autorizador, auditoria)
    }
    class AutorizadorNotificaciones {
        <<interface>>
        +autenticar(cabecera)
    }
    class ServicioNotificaciones {
        +generarRecordatoriosCitasProximas(citas)
        +registrarPreparacionPrueba(...)
        +registrarInformeDisponible(...)
        +consultarNotificaciones(pacienteId)
        +marcarComoLeida(pacienteId, id)
    }
    class RepositorioNotificaciones {
        <<interface>>
        +guardar(notificacion)
        +guardarSiNoExiste(notificacion)
        +buscarPorId(id)
        +buscarPorPacienteId(pacienteId)
        +marcarComoLeida(id)
    }
    class RepositorioNotificacionesMemoria
    class Notificacion

    ClienteNotificacionesHttp ..> NotificacionesHttpHandler : HTTP/JSON
    NotificacionesHttpHandler --> AutorizadorNotificaciones
    NotificacionesHttpHandler --> ServicioNotificaciones
    ServicioNotificaciones --> RepositorioNotificaciones
    RepositorioNotificaciones <|.. RepositorioNotificacionesMemoria
    ServicioNotificaciones ..> Notificacion : gestiona
```

## 6. Integración con otros casos de uso

- **CU01 (`AutenticadorSesion` y `AsociacionIdentidadesClinicas`):** obtención segura de `pacienteId`.
- **CU25 (`ServicioAuditoria`):** auditoría de consultas, marcado como leído y rechazos por permisos o propiedad.

## 7. Verificación y trazabilidad

- Pruebas unitarias, HTTP y cliente existentes (`ServicioNotificacionesTest`, `NotificacionesHttpHandlerTest`, `ClienteNotificacionesHttpTest`) ampliadas con `docs/pruebas/CU03-diseno-pruebas.md` y `CU03NotificacionesParametrizadaTest`.
