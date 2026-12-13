# CU27: Generar estadísticas globales y reportes de uso (RF27)

## 1. Contexto y análisis

CU27 permite al administrador autenticado consultar en tiempo real las estadísticas globales de uso y estado de los distintos módulos del sistema, así como generar, listar y consultar reportes de uso agregados a partir de los registros de auditoría (`CU25`) filtrados por rango de fechas, tipo de recurso, operación y resultado.

- **Actor principal:** Administrador del sistema (`Rol.ADMINISTRADOR`).
- **Precondición:** sesión válida autenticada mediante `CU01` con rol `ADMINISTRADOR`.
- **Postcondición de éxito:** se devuelve una instantánea actualizada de `EstadisticasGlobales` o se genera y almacena un `ReporteUso` inmutable con identificador único `REP-xxxx`, registrándose la operación en `ServicioAuditoria` (`CU25`).
- **Trazabilidad:** `RF27`, iteración `IT9` (último caso de uso de IT9; cierra la iteración en `1.7.0` conforme a `D-036`), `D-041`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar operación de estadísticas o reporte]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol ADMINISTRADOR?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Estadísticas globales --> H[Agregar métricas de usuarios, pacientes, citas, tipos, protocolos, horarios, lista de espera, integraciones y auditoría]
    H --> I[Auditar consulta y devolver 200]
    G -- Generar reporte --> J[Introducir título, fechas y filtros]
    J --> K{Parámetros válidos?}
    K -- No --> L[Rechazar solicitud: 400 y auditar]
    K -- Sí --> M[Filtrar auditoría y calcular métricas de uso]
    M --> N[Persistir ReporteUso, auditar y devolver 201]
    G -- Listar reportes --> O[Recuperar todos los reportes]
    O --> P[Auditar listado y devolver 200]
    G -- Detalle reporte --> Q{Reporte existente?}
    Q -- Sí --> R[Auditar consulta y devolver 200]
    Q -- No --> S[Auditar fallo y devolver 404]
    D --> T([Fin])
    F --> T
    I --> T
    L --> T
    N --> T
    P --> T
    R --> T
    S --> T
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction TB
    class InterfazEstadisticasGlobales {
        <<boundary>>
        solicitarEstadisticasGlobales()
        solicitarGeneracionReporte()
        solicitarListadoReportes()
        mostrarResultados()
    }
    class GestorEstadisticasGlobales {
        <<control>>
        generarEstadisticasGlobales()
        generarReporteUso()
        listarReportesUso()
        obtenerReporteUso()
    }
    class Administrador {
        <<entity>>
        usuarioId
        rol
    }
    class EstadisticasGlobales {
        <<entity>>
        generadoEn
        totalesYActivosPorModulo
        resumenAuditoria
    }
    class ReporteUso {
        <<entity>>
        id
        titulo
        fechaDesde
        fechaHasta
        filtros
        metricasAgregadas
    }
    InterfazEstadisticasGlobales --> GestorEstadisticasGlobales : invoca
    GestorEstadisticasGlobales ..> Administrador : verifica rol
    GestorEstadisticasGlobales ..> EstadisticasGlobales : calcula en vivo
    GestorEstadisticasGlobales ..> ReporteUso : genera y consulta
    Administrador "1" --> "0..*" ReporteUso : genera
```

## 2. Operaciones y contrato HTTP

Todas las operaciones requieren `Authorization: Bearer <token>` perteneciente a un usuario con `Rol.ADMINISTRADOR`. No se admiten parámetros de consulta en estas rutas y el tamaño máximo del cuerpo JSON es `16384` bytes (`UTF-8`).

| Método | Ruta | Descripción | Respuesta éxito |
| --- | --- | --- | --- |
| `GET` | `/api/estadisticas/globales` | Calcula en tiempo real las estadísticas globales de todos los módulos integrados | `200 OK` |
| `POST` | `/api/estadisticas/reportes` | Genera y almacena un reporte de uso filtrado sobre auditoría | `201 Created` |
| `GET` | `/api/estadisticas/reportes` | Lista todos los reportes de uso almacenados | `200 OK` |
| `GET` | `/api/estadisticas/reportes/{id}` | Obtiene el detalle de un reporte de uso por su identificador | `200 OK` |

Errores principales: `400 Bad Request` (JSON inválido, campos obligatorios ausentes, rango de fechas inválido o parámetros de consulta no permitidos), `401 Unauthorized` (sin sesión válida), `403 Forbidden` (actor sin rol `ADMINISTRADOR`), `404 Not Found` (reporte o ruta inexistente), `405 Method Not Allowed` (con cabecera `Allow`), `500 Internal Server Error`.

## 3. Reglas de negocio

- `EstadisticasGlobales` agrega en tiempo real los repositorios reales de usuarios (`CU01`), pacientes (`CU15`), citas (`CU02`/`CU16`/`CU19` mediante `RepositorioCitas.listarTodas()`), tipos de prueba (`CU20`), protocolos (`CU21`), horarios (`CU22`), lista de espera (`CU18`), integraciones hospitalarias (`CU26`) y registros de auditoría (`CU25`), distinguiendo totales, estados de cita y elementos activos o pendientes.
- En `ReporteUso`:
  - `titulo` es obligatorio, no en blanco y con máximo `120` caracteres (se recorta con `trim()`).
  - `fechaDesde` y `fechaHasta` son obligatorias (`AAAA-MM-DD`), `fechaHasta >= fechaDesde` y el intervalo máximo es de `366` días.
  - `tipoRecursoFiltro` y `operacionFiltro` son opcionales (nulo o en blanco equivale a sin filtro; en caso contrario máximo `60` caracteres y comparación insensible a mayúsculas).
  - `resultadoFiltro` admite `TODOS` (por defecto en JSON si se omite o llega vacío), `EXITO` o `DENEGADO`.
  - Cada reporte recibe un identificador secuencial thread-safe `REP-0001`, `REP-0002`, ..., almacena `generadoPor` desde la sesión autenticada y calcula `totalEventos`, `eventosExitosos`, `eventosDenegados`, `usuariosUnicos`, `eventosPorOperacion` y `eventosPorTipoRecurso`.
- Todas las consultas, generaciones de reportes, errores de validación y denegaciones `403` quedan auditadas en `ServicioAuditoria` (`CU25`).

## 4. Diseño: secuencias de las operaciones principales

```mermaid
sequenceDiagram
    actor A as Administrador
    participant C as ClienteEstadisticasGlobalesHttp
    participant H as EstadisticasGlobalesHttpHandler
    participant Z as AutorizadorEstadisticasGlobales
    participant S as ServicioEstadisticasGlobales
    participant R as Repositorios del Sistema
    participant U as RepositorioReportesUsoMemoria
    participant AU as ServicioAuditoria

    A->>C: obtenerEstadisticasGlobales(token)
    C->>H: GET /api/estadisticas/globales + Bearer
    H->>Z: autorizar(cabecera)
    Z-->>H: Autorizacion(permitida=true, USR-004)
    H->>S: generarEstadisticasGlobales()
    S->>R: consultar usuarios, pacientes, citas, tipos, protocolos, horarios, listaEspera, integraciones y auditoría
    R-->>S: listas actualizadas
    S-->>H: EstadisticasGlobales
    H->>AU: registrar(CONSULTAR_ESTADISTICAS_GLOBALES)
    H-->>C: 200 JSON EstadisticasGlobales

    A->>C: generarReporteUso(token, solicitud)
    C->>H: POST /api/estadisticas/reportes + JSON + Bearer
    H->>Z: autorizar(cabecera)
    Z-->>H: Autorizacion(permitida=true, USR-004)
    H->>S: generarReporteUso(titulo, desde, hasta, filtros, usuarioId)
    S->>R: obtenerTodos() auditoría
    S->>U: siguienteId() / guardar(ReporteUso)
    U-->>S: ReporteUso guardado
    S-->>H: ReporteUso
    H->>AU: registrar(GENERAR_REPORTE_USO)
    H-->>C: 201 JSON ReporteUso
```

## 5. Diseño de clases e implementación

```mermaid
classDiagram
    class ClienteEstadisticasGlobalesHttp {
        +obtenerEstadisticasGlobales(token)
        +generarReporteUso(token, solicitud)
        +listarReportesUso(token)
        +obtenerReporteUso(token, id)
    }
    class EstadisticasGlobalesHttpHandler {
        +handle(exchange)
        +registrarEn(server, servicio, autorizador, auditoria)
    }
    class AutorizadorEstadisticasGlobales {
        <<interface>>
        +autorizar(cabecera)
        +porSesion(autenticadorSesion)$
    }
    class EstadisticasGlobalesJsonMapper {
        +parseSolicitudReporte(json)$
        +estadisticas(estadisticas)$
        +reporte(reporte)$
        +listaReportes(reportes)$
    }
    class ServicioEstadisticasGlobales {
        +generarEstadisticasGlobales()
        +generarReporteUso(...)
        +listarReportesUso()
        +obtenerReporteUso(id)
    }
    class RepositorioReportesUso {
        <<interface>>
        +guardar(reporte)
        +buscarPorId(id)
        +listarTodos()
        +siguienteId()
    }
    class RepositorioReportesUsoMemoria
    class EstadisticasGlobales
    class ReporteUso

    ClienteEstadisticasGlobalesHttp ..> EstadisticasGlobalesHttpHandler : HTTP/JSON
    EstadisticasGlobalesHttpHandler --> AutorizadorEstadisticasGlobales
    EstadisticasGlobalesHttpHandler --> ServicioEstadisticasGlobales
    EstadisticasGlobalesHttpHandler ..> EstadisticasGlobalesJsonMapper
    ServicioEstadisticasGlobales --> RepositorioReportesUso
    RepositorioReportesUso <|.. RepositorioReportesUsoMemoria
    ServicioEstadisticasGlobales ..> EstadisticasGlobales : crea
    ServicioEstadisticasGlobales ..> ReporteUso : crea y recupera
```

## 6. Integración con otros casos de uso

- **CU01 (`AutenticadorSesion`):** validación de sesión Bearer y exigencia de `Rol.ADMINISTRADOR`.
- **CU25 (`ServicioAuditoria` y `RepositorioAuditoriaAcceso`):** fuente de eventos para generar `ReporteUso` y métricas de actividad, además de registrar cada operación o acceso denegado de CU27.
- **CU15, CU16, CU18, CU19, CU20, CU21, CU22, CU26 (`AplicacionServidor`):** `ServicioEstadisticasGlobales` recibe las mismas instancias en memoria de `RepositorioUsuariosMemoria`, `RepositorioPacientesMemoria`, `RepositorioCitasMemoria`, `RepositorioTiposPruebaMemoria`, `RepositorioProtocolosMemoria`, `RepositorioHorariosMemoria`, `RepositorioListaEsperaMemoria`, `RepositorioIntegracionesMemoria` y `RepositorioAuditoriaAccesoMemoria`.
- **Cierre de IT9:** al integrarse tras `CU14` (`D-039`) y `CU19` (`D-040`), CU27 cierra la iteración IT9 estableciendo las versiones de `servidor` y `cliente` en `1.7.0`.

## 7. Verificación y trazabilidad

- **Validación completa (`mvn -B clean verify` el `13/12/2026`):** `BUILD SUCCESS`.
  - `servidor` (`1.7.0`): `Tests run: 1304, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`86,17 %` de cobertura de líneas).
  - `cliente` (`1.7.0`): `Tests run: 206, Failures: 0, Errors: 0, Skipped: 0` · JaCoCo `All coverage checks have been met.` (`82,57 %` de cobertura de líneas).
- **Decisión asociada:** `D-041` en `DECISIONS.md`.
- **Diseño formal y pruebas parametrizadas:** `docs/pruebas/CU27-diseno-pruebas.md` (`CP-CU27-01` a `CP-CU27-28`) y `CU27EstadisticasGlobalesParametrizadaTest`.
