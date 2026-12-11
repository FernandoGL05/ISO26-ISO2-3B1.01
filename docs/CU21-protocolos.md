# CU21: Configurar protocolos clínicos y técnicos (`RF21`)

## 1. Contexto y análisis

CU21 permite al administrador del sistema crear, consultar, listar por tipo de prueba, actualizar (con versionado incremental automático) y activar o desactivar protocolos clínicos y técnicos asociados a tipos de prueba del catálogo de CU20.

- Actor principal: administrador (`Rol.ADMINISTRADOR`).
- Precondición: sesión válida de CU01 (`AutenticadorSesion`) con rol `ADMINISTRADOR`. Para dar de alta o actualizar un protocolo, el `tipoPruebaId` debe existir en el catálogo de CU20 (`RepositorioTiposPrueba`).
- Postcondición de éxito: protocolo almacenado con identificador `PROT-*`, código único, versión inicial `1` (incrementada en `+1` en cada actualización) y estado activo/inactivo registrado en auditoría (CU25).
- Trazabilidad: issues #66 y #72; PR #60; decisión `D-037`. Iteración IT5.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar operación sobre protocolos]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Rol ADMINISTRADOR?}
    E -- No --> F[Rechazar acceso: 403 y auditar]
    E -- Sí --> G{Operación}
    G -- Crear o Actualizar --> H[Introducir datos del protocolo]
    H --> I{Datos y JSON válidos?}
    I -- No --> J[Rechazar solicitud: 400]
    I -- Sí --> K{Protocolo existente si es actualización?}
    K -- No --> L[Devolver 404]
    K -- Sí --> M{Existe tipoPruebaId en CU20?}
    M -- No --> L
    M -- Sí --> N{Código único disponible?}
    N -- No --> O[Rechazar conflicto: 409]
    N -- Sí --> P[Crear version 1 o incrementar version y guardar]
    P --> Q[Auditar operación y devolver 201 o 200]
    G -- Listar o Detalle --> R{Protocolo o filtro válido?}
    R -- Sí --> S[Auditar consulta y devolver 200]
    R -- No encontrado --> L
    G -- Cambiar estado --> T{Protocolo existente?}
    T -- No --> L
    T -- Sí --> U[Activar o desactivar, guardar, auditar y devolver 200]
    D --> V([Fin])
    F --> V
    J --> V
    L --> V
    O --> V
    Q --> V
    S --> V
    U --> V
```

El flujo refleja las decisiones funcionales principales de CU21 sobre la API HTTP/JSON; las validaciones se aplican tanto en el alta como en la actualización para impedir códigos duplicados o referencias a tipos de prueba inexistentes.

## 2. Operaciones y contrato HTTP

Todas las operaciones exigen una cabecera `Authorization: Bearer <token>` válida asociada al rol `ADMINISTRADOR`.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/protocolos` | Crea un protocolo en versión `1` con id `PROT-*`: `201 Created` |
| `GET` | `/api/protocolos` | Lista protocolos (acepta `?tipoPruebaId=...`): `200 OK` |
| `GET` | `/api/protocolos/{id}` | Recupera el detalle de un protocolo: `200 OK` / `404` |
| `PUT` | `/api/protocolos/{id}` | Actualiza los datos e incrementa `version` (`+1`): `200 OK` |
| `POST` | `/api/protocolos/{id}/estado` | Activa o desactiva con `{"activo":true\|false}`: `200 OK` |

El cuerpo JSON debe usar UTF-8 y no superar `16384` bytes (`MAX_CUERPO_BYTES`).

Errores principales: `400 SOLICITUD_INVALIDA`; `401 NO_AUTENTICADO`; `403 PROHIBIDO`; `404 NO_ENCONTRADO`; `405 METODO_NO_PERMITIDO`; `409 CONFLICTO` (código duplicado); `500 ERROR_INTERNO`.

## 3. Reglas de negocio

- Todos los campos textuales obligatorios (`codigo`, `nombre`, `tipoPruebaId`, `descripcion`, `pasosPreparacion`, `requisitosSeguridad`) se recortan (`trim()`) y no pueden ser nulos, vacíos ni contener solo espacios.
- El campo `codigo` debe ser único en todo el catálogo sin distinguir mayúsculas y minúsculas (`409` en alta o actualización si pertenece a otro protocolo).
- La versión inicial es `1` y nunca puede ser inferior a `1`; cada `PUT` genera una nueva instancia con `version + 1` conservando el estado `activo` actual.
- `ServicioProtocolos` comprueba la existencia de `tipoPruebaId` mediante `Predicate<String> existeTipoPrueba`, enlazado en `AplicacionServidor` con `RepositorioTiposPruebaMemoria` (`CU20`), devolviendo `404 Not Found` si no existe.
- Todas las mutaciones, consultas y accesos denegados (`403`) quedan registrados en `ServicioAuditoria` (`CU25`).

## 4. Diseño: secuencia de creación

```mermaid
sequenceDiagram
    actor A as Administrador
    participant C as ClienteProtocolosHttp
    participant H as ProtocolosHttpHandler
    participant AU as AutorizadorProtocolos
    participant S as ServicioProtocolos
    participant RT as RepositorioTiposPrueba
    participant RP as RepositorioProtocolos
    participant U as ServicioAuditoria
    A->>C: crearProtocolo(datos)
    C->>H: POST /api/protocolos + Bearer
    H->>AU: autenticar(cabecera)
    AU-->>H: Optional IdentidadAutenticada
    alt Sesión ausente o inválida
        H-->>C: 401 NO_AUTENTICADO
    else Rol distinto de ADMINISTRADOR
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Administrador autorizado
        H->>H: Parsear JSON con JsonProtocolos
        alt JSON inválido
            H-->>C: 400 SOLICITUD_INVALIDA
        else JSON válido
            H->>S: crearProtocolo(datos)
            S->>RT: buscarPorId(tipoPruebaId)
            alt Tipo de prueba inexistente
                RT-->>S: Optional.empty
                S-->>H: NoSuchElementException
                H-->>C: 404 NO_ENCONTRADO
            else Tipo de prueba existe
                S->>RP: buscarPorCodigo(codigo)
                alt Código ya registrado
                    RP-->>S: Protocolo existente
                    S-->>H: IllegalStateException
                    H-->>C: 409 CONFLICTO
                else Código disponible
                    S->>RP: guardar(Protocolo version=1)
                    RP-->>S: Guardado
                    S-->>H: Protocolo creado
                    H->>U: registrar CREAR_PROTOCOLO
                    H-->>C: 201 JSON de protocolo
                end
            end
        end
    end
    C-->>A: ResultadoHttp
```

`JsonProtocolos` gestiona la serialización/deserialización JSON y `AutorizadorProtocolos.porSesion(AutenticadorSesion)` delega en la autenticación común de CU01.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteProtocolosHttp {
        +crearProtocolo(datos) ResultadoHttp
        +listarProtocolos(tipoPruebaId) ResultadoHttp
        +obtenerProtocolo(id) ResultadoHttp
        +actualizarProtocolo(id, datos) ResultadoHttp
        +cambiarEstado(id, activo) ResultadoHttp
    }
    class ProtocolosHttpHandler {
        +registrarEn(servidor, servicio, autorizador, auditoria)
        +handle(intercambio)
    }
    class JsonProtocolos
    class AutorizadorProtocolos {
        <<interface>>
        +autenticar(cabecera) Optional
    }
    class AutenticadorSesion
    class ServicioAuditoria
    class ServicioProtocolos {
        +crearProtocolo(datos) Protocolo
        +actualizarProtocolo(id, datos) Protocolo
        +cambiarEstado(id, activo) Protocolo
        +obtenerPorId(id) Protocolo
        +listarTodos() List
        +listarPorTipoPrueba(tipoPruebaId) List
    }
    class RepositorioTiposPrueba {
        <<interface>>
        +buscarPorId(id) Optional
    }
    class RepositorioProtocolos {
        <<interface>>
        +guardar(protocolo)
        +buscarPorId(id) Optional
        +buscarPorCodigo(codigo) Optional
        +buscarPorTipoPruebaId(tipoPruebaId) List
        +listarTodos() List
    }
    class RepositorioProtocolosMemoria
    class Protocolo {
        -String id
        -String codigo
        -String nombre
        -String tipoPruebaId
        -String descripcion
        -String pasosPreparacion
        -String requisitosSeguridad
        -boolean usoContraste
        -int version
        -boolean activo
        +conNuevaVersion(...) Protocolo
    }
    ClienteProtocolosHttp ..> ProtocolosHttpHandler : HTTP JSON
    ProtocolosHttpHandler ..> JsonProtocolos : serializa y parsea
    ProtocolosHttpHandler --> AutorizadorProtocolos
    AutorizadorProtocolos ..> AutenticadorSesion : porSesion
    ProtocolosHttpHandler --> ServicioAuditoria
    ProtocolosHttpHandler --> ServicioProtocolos
    ServicioProtocolos ..> RepositorioTiposPrueba : valida existencia via Predicate
    ServicioProtocolos --> RepositorioProtocolos
    RepositorioProtocolosMemoria ..|> RepositorioProtocolos
    RepositorioProtocolosMemoria --> Protocolo : almacena
    ServicioProtocolos ..> Protocolo : crea y versiona
```

La relación entre `ClienteProtocolosHttp` y `ProtocolosHttpHandler` representa el contrato HTTP/JSON entre módulos, sin acoplamiento Java directo.

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza `AutenticadorSesion` y el control de rol `Rol.ADMINISTRADOR`. |
| CU20 | Valida que `tipoPruebaId` exista en `RepositorioTiposPruebaMemoria` dentro de `AplicacionServidor`. |
| CU25 | Registra auditoría de operaciones administrativas y rechazos `403` mediante `ServicioAuditoria`. |

La persistencia es en memoria (`RepositorioProtocolosMemoria`). Al cerrar IT5 junto a `CU10` (`D-035`), esta PR pasa `servidor/pom.xml`, `cliente/pom.xml` y `<servidor.version>` del `pom.xml` raíz de `1.5.0-SNAPSHOT` a **`1.5.0`** (manteniendo el raíz/`<parent>` en `0.2.0-SNAPSHOT`) conforme a `D-036`.

## 7. Pruebas y trazabilidad

- Diseño formal de pruebas: [CU21-diseno-pruebas.md](pruebas/CU21-diseno-pruebas.md) (`26` casos parametrizados `CP-CU21-01`..`26` en `CU21ProtocolosParametrizadaTest`).
- Cobertura adicional: `ProtocoloTest`, `ServicioProtocolosTest` (concurrencia y versionado), `ProtocolosHttpHandlerTest`, `ClienteProtocolosHttpTest` y `ProtocolosIntegracionTest` (integrado con catálogo real de CU20, login real y `/api/auditoria`).
- Validación local del 11/12/2026 (`mvn -B clean verify` sobre `origin/develop` `e0752c4`, versiones `1.5.0` en `servidor`, `cliente` y `<servidor.version>` y raíz `0.2.0-SNAPSHOT`): `BUILD SUCCESS`; `799` pruebas del servidor (`234` clases) y `158` del cliente (`60` clases) (`957` totales), sin fallos, errores ni omitidas, cumpliendo JaCoCo obligatorio (`All coverage checks have been met.`).
