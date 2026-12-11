# CU26: Configurar integraciones hospitalarias (`RF26`)

CU26 permite al administrador configurar la integración del sistema con los sistemas hospitalarios externos de RT05: SSO corporativo, Historia Clínica Electrónica (HCE), gestión de pacientes y admisión, y RIS/PACS. Para cada integración guarda el nombre, el sistema, el protocolo (RT06: DICOM, HL7, FHIR; OIDC o SAML para el SSO), la URL del punto de conexión, el tiempo de espera y si está activa.

**Solo es la configuración administrativa.** El intercambio real de datos con los sistemas externos queda fuera de este caso de uso, como pide la página de requisitos de la wiki.

Decisión: D-038.

## Análisis

- **Actor principal:** Administrador del sistema.
- **Precondición:** sesión válida de CU01 con rol `ADMINISTRADOR`.
- **Postcondición de éxito:** la integración queda guardada con una configuración válida y con su versión, quién la cambió y cuándo. Nunca hay más de una integración activa por sistema. Todas las operaciones quedan auditadas (CU25).
- **Trazabilidad:** issues #122 (servidor) y #123 (cliente), iteración IT6, decisión D-038.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1[Rechazar: 401]
    B -- Sí --> C{Rol ADMINISTRADOR?}
    C -- No --> C1[Auditar rechazo y devolver 403]
    C -- Sí --> D{Operación}
    D -- Crear o modificar --> E[Indicar nombre, sistema, protocolo, URL y tiempo de espera]
    E --> F{Datos válidos? URL https con servidor y sin credenciales, tiempo 1-120 s}
    F -- No --> F1[Rechazar: 400]
    F -- Sí --> G{El sistema admite el protocolo?}
    G -- No --> F1
    G -- Sí --> H{Nombre libre?}
    H -- No --> H1[Rechazar: 409]
    H -- Sí --> I[Guardar: nueva inactiva en versión 1, o la misma con versión + 1]
    I --> J[Auditar y devolver 201 o 200]
    D -- Activar --> K{Existe?}
    K -- No --> K1[Rechazar: 404]
    K -- Sí --> L{Ya activa u otra activa del mismo sistema?}
    L -- Sí --> H1
    L -- No --> M[Activar, versión + 1, auditar y devolver 200]
    D -- Desactivar --> N{Existe?}
    N -- No --> K1
    N -- Sí --> O{Ya inactiva?}
    O -- Sí --> H1
    O -- No --> P[Desactivar, versión + 1, auditar y devolver 200]
    D -- Consultar --> Q[Listar, con filtro de sistema opcional, o ver una: 200 o 404]
    B1 --> Z([Fin])
    C1 --> Z
    F1 --> Z
    H1 --> Z
    J --> Z
    K1 --> Z
    M --> Z
    P --> Z
    Q --> Z
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class InterfazIntegraciones {
        <<boundary>>
        crear()
        modificar()
        activar()
        desactivar()
        consultar()
    }
    class GestorIntegraciones {
        <<control>>
        crear()
        actualizar()
        activar()
        desactivar()
        listar()
    }
    class IntegracionHospitalaria {
        <<entity>>
        nombre
        sistema
        protocolo
        urlEndpoint
        timeoutSegundos
        activa
        version
    }
    class SistemaExterno {
        <<entity>>
        SSO
        HCE
        GESTION_PACIENTES
        RIS_PACS
        protocolosAdmitidos
    }
    class SistemaHospitalarioExterno {
        <<actor externo>>
    }
    InterfazIntegraciones --> GestorIntegraciones
    GestorIntegraciones --> IntegracionHospitalaria : configura
    IntegracionHospitalaria --> SistemaExterno : se conecta a
    IntegracionHospitalaria ..> SistemaHospitalarioExterno : describe la conexión con
```

El sistema hospitalario externo aparece solo como destino de la configuración. CU26 no se comunica con él.

## Diseño

### Operaciones y contrato HTTP

| Operación | Método y ruta | Éxito | Errores |
| --- | --- | --- | --- |
| Listar | `GET /api/integraciones[?sistema=RIS_PACS]` | 200 | 400 (sistema no válido u otro parámetro) |
| Crear | `POST /api/integraciones` | 201 | 400, 409 (nombre repetido) |
| Consultar una | `GET /api/integraciones/{id}` | 200 | 404 |
| Modificar | `PUT /api/integraciones/{id}` | 200 | 400 (incluye intentar cambiar el sistema), 404, 409 |
| Activar | `POST /api/integraciones/{id}/activacion` | 200 | 404, 409 (ya activa u otra activa del sistema) |
| Desactivar | `POST /api/integraciones/{id}/desactivacion` | 200 | 404, 409 (ya inactiva) |

Respuestas comunes a todas las rutas:
- 401 sin sesión, y 403 sin rol `ADMINISTRADOR`, que se audita como `ACCESO_INTEGRACIONES`;
- 405 con un método no permitido (con la cabecera `Allow`), y 400 si llega un cuerpo de más de 16 KB o un parámetro de consulta donde no se admite;
- se auditan `CREAR_INTEGRACION`, `ACTUALIZAR_INTEGRACION`, `ACTIVAR_INTEGRACION`, `DESACTIVAR_INTEGRACION`, `CONSULTAR_INTEGRACION` y `CONSULTAR_INTEGRACIONES`, con el tipo de recurso `INTEGRACION_HOSPITALARIA`.

Cuerpo JSON de crear y modificar:
```json
{"nombre":"PACS Hospital General","sistema":"RIS_PACS","protocolo":"DICOM",
 "urlEndpoint":"https://pacs.sescam.es/dicomweb","timeoutSegundos":30}
```

### Secuencia: crear una integración

```mermaid
sequenceDiagram
    autonumber
    actor A as Administrador
    participant C as ClienteIntegracionesHttp
    participant H as IntegracionesHttpHandler
    participant Z as AutorizadorIntegraciones
    participant S as ServicioIntegraciones
    participant I as IntegracionHospitalaria
    participant R as RepositorioIntegraciones
    participant AU as ServicioAuditoria
    A->>C: crear(nombre, sistema, protocolo, url, timeout)
    C->>H: POST /api/integraciones (Bearer token)
    H->>Z: autorizar(cabecera)
    alt sin sesión o sin rol ADMINISTRADOR
        Z-->>H: noAutenticado / denegada
        H-->>C: 401 / 403 (403 auditado)
    else administrador
        Z-->>H: permitida(usuarioId)
        H->>H: JsonIntegraciones.parseCreacion (sistema, protocolo, timeout)
        H->>S: crear(...)
        S->>I: new IntegracionHospitalaria(..., activa=false, version=1)
        alt datos no válidos o protocolo no admitido
            I-->>S: IllegalArgumentException
            S-->>H: IllegalArgumentException
            H->>AU: registrar(..., fallo)
            H-->>C: 400
        else configuración válida
            S->>R: buscarTodas()
            alt nombre repetido
                S-->>H: IllegalStateException
                H-->>C: 409
            else nombre libre
                S->>R: guardar(integración)
                S-->>H: IntegracionHospitalaria
                H->>AU: registrar(CREAR_INTEGRACION, OK)
                H-->>C: 201 + integración
            end
        end
    end
    C-->>A: IntegracionCliente
```

### Secuencia: activar una integración

```mermaid
sequenceDiagram
    autonumber
    actor A as Administrador
    participant C as ClienteIntegracionesHttp
    participant H as IntegracionesHttpHandler
    participant S as ServicioIntegraciones
    participant I as IntegracionHospitalaria
    participant R as RepositorioIntegraciones
    participant AU as ServicioAuditoria
    A->>C: activar(id)
    C->>H: POST /api/integraciones/{id}/activacion
    Note over H: autorización igual que al crear
    H->>S: activar(id, usuarioId)
    S->>R: buscarPorId(id)
    alt no existe
        S-->>H: NoSuchElementException
        H-->>C: 404
    else existe
        S->>I: activar(usuario, ahora)
        alt ya estaba activa
            I-->>S: IllegalStateException
            S-->>H: IllegalStateException
            H-->>C: 409
        else
            S->>R: buscarTodas()
            alt otra activa del mismo sistema
                S-->>H: IllegalStateException
                H-->>C: 409
            else
                S->>R: guardar(integración activa, versión + 1)
                S-->>H: IntegracionHospitalaria
                H->>AU: registrar(ACTIVAR_INTEGRACION, OK)
                H-->>C: 200 + integración
            end
        end
    end
    C-->>A: IntegracionCliente
```

El servicio está sincronizado, así que dos activaciones simultáneas no pueden dejar dos integraciones activas del mismo sistema.

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteIntegracionesHttp {
        +conToken(token) ClienteIntegracionesHttp
        +listar(sistema) List~IntegracionCliente~
        +crear(nombre, sistema, protocolo, url, timeout) IntegracionCliente
        +consultar(id) IntegracionCliente
        +modificar(id, nombre, protocolo, url, timeout) IntegracionCliente
        +activar(id) IntegracionCliente
        +desactivar(id) IntegracionCliente
    }
    class IntegracionCliente {
        <<record>>
        id, nombre, sistema, protocolo
        urlEndpoint, timeoutSegundos, activa, version
    }
    class IntegracionesHttpHandler {
        -RUTA_BASE = "/api/integraciones"
        +handle(intercambio)
        +registrarEn(servidor, ...)$
    }
    class AutorizadorIntegraciones {
        <<interface>>
        +autorizar(cabecera) Autorizacion
        +porSesion(AutenticadorSesion)$
    }
    class JsonIntegraciones
    class ServicioIntegraciones {
        +crear(...) IntegracionHospitalaria
        +actualizar(id, ...) IntegracionHospitalaria
        +activar(id, usuarioId) IntegracionHospitalaria
        +desactivar(id, usuarioId) IntegracionHospitalaria
        +consultar(id) IntegracionHospitalaria
        +listar(sistema) List
    }
    class RepositorioIntegraciones {
        <<interface>>
        +guardar(integracion)
        +buscarPorId(id) Optional
        +buscarTodas() List
    }
    class RepositorioIntegracionesMemoria
    class IntegracionHospitalaria {
        -String id
        -String nombre
        -SistemaExterno sistema
        -ProtocoloIntegracion protocolo
        -String urlEndpoint
        -int timeoutSegundos
        -boolean activa
        -int version
        -String actualizadaPor
        -LocalDateTime fechaActualizacion
        +actualizar(...) IntegracionHospitalaria
        +activar(usuario, fecha) IntegracionHospitalaria
        +desactivar(usuario, fecha) IntegracionHospitalaria
    }
    class SistemaExterno {
        <<enumeration>>
        SSO
        HCE
        GESTION_PACIENTES
        RIS_PACS
        +admite(protocolo) boolean
    }
    class ProtocoloIntegracion {
        <<enumeration>>
        OIDC
        SAML
        HL7
        FHIR
        DICOM
    }
    class ServicioAuditoria
    class AutenticadorSesion
    ClienteIntegracionesHttp ..> IntegracionesHttpHandler : HTTP JSON
    ClienteIntegracionesHttp ..> IntegracionCliente
    IntegracionesHttpHandler --> AutorizadorIntegraciones
    IntegracionesHttpHandler --> ServicioIntegraciones
    IntegracionesHttpHandler --> ServicioAuditoria
    IntegracionesHttpHandler ..> JsonIntegraciones : serializa y parsea
    AutorizadorIntegraciones ..> AutenticadorSesion
    ServicioIntegraciones --> RepositorioIntegraciones
    RepositorioIntegracionesMemoria ..|> RepositorioIntegraciones
    RepositorioIntegraciones ..> IntegracionHospitalaria : almacena
    IntegracionHospitalaria --> SistemaExterno
    IntegracionHospitalaria --> ProtocoloIntegracion
    SistemaExterno ..> ProtocoloIntegracion : admite
```

### Reglas de negocio (D-038)

1. **Protocolos por sistema:**
   - SSO: OIDC o SAML;
   - HCE y gestión de pacientes: HL7 o FHIR;
   - RIS/PACS: DICOM o HL7.
2. **URL segura:** debe usar `https`, indicar un servidor y tener como mucho 500 caracteres. No puede incluir usuario ni contraseña, porque CU26 no guarda credenciales.
3. **Tiempo de espera:** entre 1 y 120 segundos.
4. **Nombre:** obligatorio, de como mucho 100 caracteres, se recorta y es único sin distinguir mayúsculas.
5. **Estado:** se crea inactiva y solo puede haber una activa por sistema. Para cambiar de integración activa, primero se desactiva la que estaba.
6. **Sistema fijo y versiones:** el sistema no se puede cambiar, y cada cambio incrementa la versión y guarda quién lo hizo y cuándo.

## Dependencias y limitaciones

- Depende de CU01 (sesión y rol) y de CU25 (auditoría).
- No intercambia datos con los sistemas externos ni comprueba que la URL responda. Ningún caso de uso usa todavía las integraciones activas.
- No guarda credenciales. Para usarlas, habría que gestionarlas en un almacén de secretos.
- Los datos se guardan en memoria y se pierden al reiniciar el servidor.

## Pruebas y trazabilidad

- El diseño de pruebas está en `docs/pruebas/CU26-diseno-pruebas.md` (casos CP-CU26-01 a 69) y se ejecuta con `CU26IntegracionesParametrizadaTest`.
- Otras pruebas: `IntegracionHospitalariaTest`, `IntegracionesHttpHandlerTest` y `IntegracionesIntegracionTest` (cliente con el servidor real).
- Versión: servidor y cliente **1.6.0**. Este caso de uso cierra la IT6 (D-036).
