# CU20: Configurar el catálogo de tipos de prueba (`RF20`)

## 1. Contexto y análisis

CU20 permite al administrador del sistema dar de alta, consultar, listar, actualizar y activar o desactivar tipos de prueba diagnóstica y sus atributos clínicos y operativos, reutilizando la autenticación común de CU01 (`AutenticadorSesion`) y registrando las operaciones y rechazos en la auditoría de CU25 (`ServicioAuditoria`).

- Actor principal: administrador (`Rol.ADMINISTRADOR`).
- Precondición: sesión válida de CU01 (`AutenticadorSesion`) con rol `ADMINISTRADOR`.
- Postcondición de éxito: tipo de prueba almacenado con identificador `TP-*`, nombre único, atributos validados (duración, contraste, consentimiento informado, prioridad, seguridad y seguimiento periódico) y estado inicial activo (`true`), auditado en CU25.
- Trazabilidad: PR `#59` (cierre de IT2 en versión `1.2.0`); decisión `D-029`. Documentación retrospectiva de diagramas añadida sobre la base `ffad8fb`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar operación sobre tipos de prueba]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol ADMINISTRADOR?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Crear o Actualizar --> H[Introducir atributos del tipo de prueba]
    H --> I{JSON, campos, duración 1..1440 y contraste/consentimiento válidos?}
    I -- No --> J[Rechazar solicitud: 400]
    I -- Sí --> K{Tipo de prueba existente en PUT?}
    K -- No --> L[Devolver 404]
    K -- Sí --> M{Nombre único disponible?}
    M -- No --> N[Rechazar conflicto: 409]
    M -- Sí --> O[Guardar TipoPrueba en RepositorioTiposPrueba]
    O --> P[Auditar éxito y devolver 201 o 200]
    G -- Listar o Detalle --> Q{Encontrado en GET por id?}
    Q -- Sí --> R[Auditar consulta y devolver 200]
    Q -- No --> L
    G -- Cambiar estado --> S{Tipo de prueba existente?}
    S -- No --> L
    S -- Sí --> T[Activar o desactivar, guardar, auditar y devolver 200]
    D --> U([Fin])
    F --> U
    J --> U
    L --> U
    N --> U
    P --> U
    R --> U
    T --> U
```

El flujo representa las decisiones funcionales principales de CU20; el servicio sincroniza las operaciones de escritura para garantizar la unicidad del nombre incluso ante peticiones concurrentes.

## 2. Operaciones y contrato HTTP

Todas las operaciones exigen `Authorization: Bearer <token>` válida asociada al rol `ADMINISTRADOR`.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/tipos-prueba` | Da de alta un tipo de prueba (`TP-*`): `201 Created` |
| `GET` | `/api/tipos-prueba` | Lista los tipos de prueba (acepta `?soloActivos=true\|false`): `200 OK` |
| `GET` | `/api/tipos-prueba/{id}` | Consulta un tipo de prueba por identificador: `200 OK` / `404` |
| `PUT` | `/api/tipos-prueba/{id}` | Actualiza los atributos manteniendo el estado actual: `200 OK` |
| `POST` | `/api/tipos-prueba/{id}/estado` | Activa o desactiva mediante `{"activo":true\|false}`: `200 OK` |

El cuerpo JSON debe estar codificado en UTF-8 y no superar `16384` bytes (`MAX_CUERPO_BYTES`).

Errores principales: `400 SOLICITUD_INVALIDA`; `401 NO_AUTENTICADO`; `403 PROHIBIDO`; `404 NO_ENCONTRADO`; `405 METODO_NO_PERMITIDO`; `409 CONFLICTO` (nombre duplicado); `500 ERROR_INTERNO`.

## 3. Reglas de negocio

- Los campos textuales obligatorios (`nombre`, `modalidad`, `equipoRequerido`, `salaRequerida`, `preparacionPrevia`, `requisitosSeguridad`) se normalizan con `trim()` y no pueden ser nulos, vacíos ni solo espacios.
- `duracionEstimadaMinutos` debe estar comprendido entre `1` y `1440` minutos.
- Regla clínica de consentimiento: si `requiereContraste` es `true`, `requiereConsentimientoInformado` debe ser obligatoriamente `true`.
- `prioridad` debe ser un valor válido de `PrioridadPrueba` (`ORDINARIA`, `PREFERENTE`, `URGENTE`).
- El `nombre` es único en todo el catálogo sin distinguir mayúsculas y minúsculas (`409` en alta o actualización si colisiona con otro identificador).
- Las operaciones administrativas exitosas y los rechazos por rol (`403`) quedan registrados en `ServicioAuditoria` (`CU25`).

## 4. Diseño: secuencia de creación

```mermaid
sequenceDiagram
    actor A as Administrador
    participant C as ClienteTiposPruebaHttp
    participant H as TiposPruebaHttpHandler
    participant AU as AutorizadorTiposPrueba
    participant S as ServicioTiposPrueba
    participant R as RepositorioTiposPrueba
    participant U as ServicioAuditoria
    A->>C: crearTipoPrueba(datos)
    C->>H: POST /api/tipos-prueba + Bearer
    H->>AU: autenticar(cabecera)
    AU-->>H: Optional IdentidadAutenticada
    alt Sesión ausente o inválida
        H-->>C: 401 NO_AUTENTICADO
    else Rol distinto de ADMINISTRADOR
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Administrador autorizado
        H->>H: Parsear JSON con JsonTiposPrueba
        alt JSON o campos inválidos
            H-->>C: 400 SOLICITUD_INVALIDA
        else JSON válido
            H->>S: crearTipoPrueba(datos)
            S->>R: buscarPorNombre(nombre)
            alt Nombre ya registrado
                R-->>S: TipoPrueba existente
                S-->>H: IllegalStateException
                H-->>C: 409 CONFLICTO
            else Nombre disponible
                S->>S: Validar y construir TipoPrueba (TP-n)
                alt Duración o regla contraste/consentimiento inválida
                    S-->>H: IllegalArgumentException
                    H-->>C: 400 SOLICITUD_INVALIDA
                else Entidad válida
                    S->>R: guardar(tipoPrueba)
                    R-->>S: Guardado
                    S-->>H: TipoPrueba creado
                    H->>U: registrar CREAR_TIPO_PRUEBA
                    H-->>C: 201 JSON de tipo de prueba
                end
            end
        end
    end
    C-->>A: ResultadoHttp
```

`JsonTiposPrueba` realiza la serialización y el parseo JSON, y `AutorizadorTiposPrueba.porSesion(AutenticadorSesion)` reutiliza la autenticación común de CU01.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteTiposPruebaHttp {
        +crearTipoPrueba(...) ResultadoHttp
        +listarTiposPrueba(soloActivos) ResultadoHttp
        +obtenerTipoPrueba(id) ResultadoHttp
        +actualizarTipoPrueba(...) ResultadoHttp
        +cambiarEstado(id, activo) ResultadoHttp
    }
    class TiposPruebaHttpHandler {
        +registrarEn(servidor, servicio, autorizador, auditoria)
        +handle(intercambio)
    }
    class JsonTiposPrueba
    class AutorizadorTiposPrueba {
        <<interface>>
        +autenticar(cabecera) Optional
    }
    class AutenticadorSesion
    class ServicioAuditoria
    class ServicioTiposPrueba {
        +crearTipoPrueba(...) TipoPrueba
        +actualizarTipoPrueba(...) TipoPrueba
        +cambiarEstado(id, activo) TipoPrueba
        +obtenerPorId(id) TipoPrueba
        +listarTodos() List
        +listarActivos() List
    }
    class RepositorioTiposPrueba {
        <<interface>>
        +guardar(tipoPrueba)
        +buscarPorId(id) Optional
        +buscarPorNombre(nombre) Optional
        +listarTodos() List
        +listarActivos() List
    }
    class RepositorioTiposPruebaMemoria
    class TipoPrueba {
        -String id
        -String nombre
        -String modalidad
        -String equipoRequerido
        -String salaRequerida
        -int duracionEstimadaMinutos
        -String preparacionPrevia
        -boolean requiereContraste
        -boolean requiereConsentimientoInformado
        -String requisitosSeguridad
        -PrioridadPrueba prioridad
        -boolean admiteSeguimientoPeriodico
        -boolean activo
        +conActualizacion(...) TipoPrueba
    }
    class PrioridadPrueba {
        <<enumeration>>
        ORDINARIA
        PREFERENTE
        URGENTE
    }
    ClienteTiposPruebaHttp ..> TiposPruebaHttpHandler : HTTP JSON
    TiposPruebaHttpHandler ..> JsonTiposPrueba : serializa y parsea
    TiposPruebaHttpHandler --> AutorizadorTiposPrueba
    AutorizadorTiposPrueba ..> AutenticadorSesion : porSesion
    TiposPruebaHttpHandler --> ServicioAuditoria
    TiposPruebaHttpHandler --> ServicioTiposPrueba
    ServicioTiposPrueba --> RepositorioTiposPrueba
    RepositorioTiposPruebaMemoria ..|> RepositorioTiposPrueba
    RepositorioTiposPruebaMemoria --> TipoPrueba : almacena
    ServicioTiposPrueba ..> TipoPrueba : crea y actualiza
    TipoPrueba --> PrioridadPrueba
```

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza `AutenticadorSesion` y la comprobación de rol `Rol.ADMINISTRADOR`. |
| CU25 | Registra auditoría de operaciones y rechazos `403` mediante `ServicioAuditoria`. |
| CU21 | Los protocolos referencian un `tipoPruebaId` existente en este catálogo. |
| CU08 / CU16 | Integración de consulta directa desde prescripción o citación sujeta a decisión del equipo. |

La persistencia es volátil en memoria (`RepositorioTiposPruebaMemoria`).

## 7. Pruebas y trazabilidad

- Diseño de pruebas: [CU20-diseno-pruebas.md](pruebas/CU20-diseno-pruebas.md) (`26` casos parametrizados `CP-CU20-01`..`26` en `CU20TiposPruebaParametrizadaTest`).
- Cobertura adicional: `TipoPruebaTest`, `ServicioTiposPruebaTest` (incluye concurrencia), `TiposPruebaHttpHandlerTest`, `ClienteTiposPruebaHttpTest` y `TiposPruebaIntegracionTest`.
- Validación registrada en `CU20-diseno-pruebas.md` (08/12/2026 sobre `c70878b`, cierre IT2 en `1.2.0`): `mvn -B clean verify`, `BUILD SUCCESS` (`382` pruebas de servidor y `73` de cliente, cobertura JaCoCo cumplida). Esta documentación retrospectiva de diagramas no modifica código ni versiones según `D-027`.
