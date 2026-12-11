# CU25: Auditar actividades y accesos (`RF25`)

CU25 registra actividades relevantes y accesos a datos clínicos para que puedan investigarse. Un usuario con el permiso `CONSULTAR_AUDITORIA` puede consultar los registros mediante la API. Decisión: D-025.

## Análisis

- **Actor principal:** usuario autenticado con permiso `CONSULTAR_AUDITORIA`; inicialmente, `ADMINISTRADOR`.
- **Precondición:** sesión válida para consultar los registros.
- **Postcondición de registro:** se almacena un evento con fecha y hora, usuario, operación, recurso, resultado y motivo.
- **Postcondición de consulta:** se devuelve la lista de registros disponible en memoria.
- **Trazabilidad:** decisión D-025; la auditoría se reutiliza por autenticación, gestión de roles y operaciones instrumentadas del sistema.

### Diagrama de actividades

```mermaid
flowchart TD
    inicio([Inicio]) --> evento{¿Qué acción ocurre?}
    evento -->|Operación instrumentada| registrar[Construir registro de auditoría]
    registrar --> almacenar[Guardar registro en memoria]
    almacenar --> finRegistro([Fin del registro])
    evento -->|Consultar auditoría| sesion{¿Sesión válida?}
    sesion -->|No| registrar401[Registrar rechazo 401]
    registrar401 --> error401[Responder 401]
    sesion -->|Sí| permiso{¿Tiene CONSULTAR_AUDITORIA?}
    permiso -->|No| registrar403[Registrar rechazo 403]
    registrar403 --> error403[Responder 403]
    permiso -->|Sí| leer[Leer registros almacenados]
    leer --> registrarConsulta[Registrar consulta autorizada]
    registrarConsulta --> respuesta[Responder 200 con JSON y no-store]
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    class RegistroAuditoriaAcceso {
        fechaHora
        usuarioId
        username
        exito
        motivo
        origen
        operacion
        tipoRecurso
        recursoId
    }
    class ServicioAuditoria {
        registrar()
        consultarTodos()
    }
    class RepositorioAuditoriaAcceso {
        registrar(registro)
        obtenerTodos()
    }
    class HandlerInstrumentado
    ServicioAuditoria --> RepositorioAuditoriaAcceso
    ServicioAuditoria --> RegistroAuditoriaAcceso
    HandlerInstrumentado ..> ServicioAuditoria : registra acciones
```

## Operaciones y contrato

| Método | Ruta | Resultado |
| --- | --- | --- |
| `GET` | `/api/auditoria` | Devuelve los registros disponibles en JSON (`200`). |

La consulta requiere `Authorization: Bearer <token>` y el permiso `CONSULTAR_AUDITORIA`. Errores principales: `401` para sesión ausente o inválida; `403` por falta de permiso; `404` para una ruta inexistente; `405` para otro método; `400` si se envían parámetros de consulta.

## Reglas de negocio y privacidad

- Cada registro guarda fecha/hora UTC, usuario cuando se conoce, resultado, motivo, origen, operación y tipo/identificador de recurso.
- Se registran accesos y rechazos relevantes; las rutas instrumentadas usan el mismo `ServicioAuditoria`.
- No se deben incluir cuerpos de petición, contenido clínico, contraseñas ni tokens en los registros.
- La consulta está protegida por permiso, no solo por el nombre del rol.
- La persistencia actual es en memoria; los registros se pierden al reiniciar el servidor.
- La API no ofrece filtros ni paginación en esta iteración.

## Diseño

### Secuencia: registrar un evento

```mermaid
sequenceDiagram
    participant Operacion as Handler o servicio instrumentado
    participant Auditoria as ServicioAuditoria
    participant Reloj as Clock
    participant Repo as RepositorioAuditoriaAcceso

    Operacion->>Auditoria: registrar(usuario, resultado, operación, recurso)
    Auditoria->>Reloj: instant()
    Reloj-->>Auditoria: fecha y hora
    Auditoria->>Repo: registrar(RegistroAuditoriaAcceso)
    Repo-->>Auditoria: almacenado
    Auditoria-->>Operacion: retorno
```

### Secuencia: consultar registros

```mermaid
sequenceDiagram
    actor Administrador
    participant API as AuditoriaHttpHandler
    participant Sesion as AutenticadorSesion
    participant Permisos as ServicioAutorizacionPermisos
    participant Auditoria as ServicioAuditoria
    participant Repo as RepositorioAuditoriaAcceso

    Administrador->>API: GET /api/auditoria con Bearer
    API->>Sesion: autenticar(token)
    alt Sin sesión válida
        API->>Auditoria: registrar rechazo NO_AUTENTICADO
        API-->>Administrador: 401
    else Sesión válida
        API->>Permisos: tienePermiso(usuarioId, CONSULTAR_AUDITORIA)
        alt Sin permiso
            API->>Auditoria: registrar rechazo PROHIBIDO
            API-->>Administrador: 403
        else Autorizado
            API->>Auditoria: consultarTodos()
            Auditoria->>Repo: obtenerTodos()
            Repo-->>Auditoria: registros
            Auditoria-->>API: copia inmutable
            API-->>Administrador: 200 y JSON
        end
    end
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    class AuditoriaHttpHandler
    class ServicioAuditoria {
        registrar()
        consultarTodos()
    }
    class RepositorioAuditoriaAcceso
    class RepositorioAuditoriaAccesoMemoria
    class RegistroAuditoriaAcceso
    class AutenticadorSesion
    class ServicioAutorizacionPermisos
    class Clock

    AuditoriaHttpHandler --> ServicioAuditoria
    AuditoriaHttpHandler --> AutenticadorSesion
    AuditoriaHttpHandler --> ServicioAutorizacionPermisos
    ServicioAuditoria --> RepositorioAuditoriaAcceso
    ServicioAuditoria --> Clock
    ServicioAuditoria ..> RegistroAuditoriaAcceso : crea
    RepositorioAuditoriaAccesoMemoria ..|> RepositorioAuditoriaAcceso
```

## Pruebas

- Diseño y casos parametrizados: [CU25-diseno-pruebas.md](pruebas/CU25-diseno-pruebas.md).
- Servicio y almacenamiento: `ServicioAuditoriaTest`.
- API, autenticación, autorización y serialización: `AuditoriaHttpHandlerIntegracionTest`.

## Limitaciones

- Almacenamiento en memoria, sin filtros, paginación ni exportación.
- La API expone el registro completo al usuario autorizado; no debe añadirse información sensible a los campos auditados.
