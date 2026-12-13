# CU06: Responder encuestas de satisfacción (RF06)

## 1. Contexto y análisis

CU06 permite al paciente autenticado consultar encuestas disponibles, responderlas una sola vez y consultar sus respuestas. Se apoya en la autenticación de CU01, los roles y asociaciones clínicas de CU24 y la auditoría de CU25.

- Actor principal: paciente.
- Responsable: Miguel Gómez-Carreño Rodríguez-Escalona.
- Iteración: IT8.
- Issues de trabajo: servidor #137; cliente #138.
- Trazabilidad original: PR #15, integrada el 22/11/2026, versiones cliente y servidor 1.0.0-SNAPSHOT.
- Alcance: servidor y cliente HTTP.
- Persistencia: en memoria; los datos se pierden al reiniciar.

### Precondiciones

- Sesión válida de CU01.
- Rol `PACIENTE` e identidad clínica de paciente asociada.
- Para responder, encuesta existente y disponible.

### Postcondiciones

- Una respuesta válida queda asociada al paciente autenticado, con fecha obtenida del `Clock`.
- Un paciente no puede responder más de una vez a una encuesta.
- Consultas de encuestas excluyen las no disponibles; las respuestas propias solo incluyen las del paciente autenticado.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B[Resolver ruta, método y query]
    B --> C{Ruta y método válidos y query ausente?}
    C -- No --> D[Responder 400, 404 o 405]
    C -- Sí --> E{Bearer y sesión válidos?}
    E -- No --> F[Auditar NO_AUTENTICADO; responder 401]
    E -- Sí --> G{Rol PACIENTE e identidad clínica?}
    G -- No --> H[Auditar PROHIBIDO; responder 403]
    G -- Sí --> I{Operación}
    I -- Consultar disponibles --> J[Filtrar encuestas disponibles]
    J --> K[Auditar éxito; responder 200]
    I -- Mis respuestas --> V[Buscar por paciente]
    V --> W[Ordenar por fecha y luego identificador]
    W --> X[Auditar éxito; responder 200]
    I -- Responder --> L[Validar Content-Type, tamaño, UTF-8 y JSON]
    L --> M{Entrada HTTP válida?}
    M -- No --> N[Auditar SOLICITUD_INVALIDA; responder 400]
    M -- Sí --> O{Encuesta existente?}
    O -- No --> P[Auditar NO_ENCONTRADA; responder 404]
    O -- Sí --> Q{Disponible?}
    Q -- No --> R[Auditar ESTADO_INCOMPATIBLE; responder 409]
    Q -- Sí --> S[Crear respuesta; validar dominio y fecha Clock]
    S --> T{guardarSiNoExiste acepta?}
    T -- No --> U[Auditar ESTADO_INCOMPATIBLE; responder 409]
    T -- Sí --> Z[Auditar éxito; responder 201]
    D --> Y([Fin])
    F --> Y
    H --> Y
    N --> Y
    P --> Y
    R --> Y
    U --> Y
    K --> Y
    X --> Y
    Z --> Y
```

Los errores de ruta, método y query se evalúan antes de autenticar y no generan registro de auditoría de una operación CU06. La auditoría representada para 401/403 y para las respuestas se realiza en el handler.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction TB
    class InterfazEncuestas {
        <<boundary>>
        consultarDisponibles()
        responder(encuestaId, puntuacion, comentario)
        consultarMisRespuestas()
    }
    class GestionEncuestas {
        <<control>>
        validarAcceso()
        consultarDisponibles()
        responder(pacienteId, encuestaId, puntuacion, comentario)
        consultarPropias(pacienteId)
    }
    class Paciente {
        <<entity>>
        usuarioId
        pacienteId
    }
    class EncuestaSatisfaccion {
        <<entity>>
        id
        titulo
        descripcion
        disponible
    }
    class RespuestaEncuestaSatisfaccion {
        <<entity>>
        id
        encuestaId
        pacienteId
        puntuacion
        comentario
        fechaRespuesta
    }
    InterfazEncuestas --> GestionEncuestas : solicita operación
    GestionEncuestas --> Paciente : identifica
    GestionEncuestas --> EncuestaSatisfaccion : consulta y valida
    GestionEncuestas --> RespuestaEncuestaSatisfaccion : crea y consulta
    Paciente "1" --> "0..*" RespuestaEncuestaSatisfaccion : responde
    EncuestaSatisfaccion "1" --> "0..*" RespuestaEncuestaSatisfaccion : recibe
```

Las clases boundary/control son abstracciones de análisis, no tipos Java adicionales.

## 2. Operaciones y contrato HTTP

Todas las operaciones requieren `Authorization: Bearer <token>` y paciente autenticado con identidad clínica.

| Método | Ruta | Éxito |
| --- | --- | --- |
| GET | `/api/encuestas` | 200 con encuestas disponibles |
| POST | `/api/encuestas/{id}/respuestas` | 201 con respuesta creada |
| GET | `/api/encuestas/mis-respuestas` | 200 con respuestas propias |

El POST admite únicamente el objeto JSON con `puntuacion` entera obligatoria y `comentario` opcional (nulo permitido). El comentario tiene máximo 2000 caracteres. Content-Type debe ser `application/json`, el cuerpo UTF-8 válido y no exceder 16 KiB. No se admiten query params, campos desconocidos o duplicados. El ID de paciente se toma de la sesión, nunca del cuerpo. La respuesta JSON no serializa `pacienteId`.

| HTTP | Significado |
| --- | --- |
| 200 | Consulta correcta |
| 201 | Respuesta creada |
| 400 | `SOLICITUD_INVALIDA` |
| 401 | `NO_AUTENTICADO` |
| 403 | `PROHIBIDO` |
| 404 | `NO_ENCONTRADO` |
| 405 | `METODO_NO_PERMITIDO` |
| 409 | `CONFLICTO` por encuesta no disponible o respuesta duplicada |

## 3. Reglas de negocio

- Identificadores obligatorios (incluidos encuesta, paciente y atributos obligatorios de las entidades) no pueden ser nulos ni estar en blanco.
- Puntuación admitida: entero entre 1 y 5, inclusive.
- Comentario: puede ser nulo o vacío; cuando exista, máximo 2000 caracteres.
- Fecha de respuesta obligatoria, asignada por el servicio mediante `Clock`.
- Encuesta inexistente: 404; encuesta no disponible: 409.
- Un paciente solo responde una vez a cada encuesta; pacientes distintos pueden responder a la misma y un paciente puede responder distintas encuestas.
- `guardarSiNoExiste` es la protección atómica ante carreras. Si devuelve `false`, el servicio genera conflicto.
- Las respuestas se consultan por paciente y se ordenan por fecha ascendente y luego identificador ascendente.
- Rechazos dentro de `responderEncuesta` se auditan: errores de entrada como `SOLICITUD_INVALIDA`, encuesta inexistente como `NO_ENCONTRADA` y conflictos como `ESTADO_INCOMPATIBLE`. También se auditan fallos de autenticación/autorización y consultas/respuestas exitosas. Los errores de ruta/método/query anteriores a autenticación no se auditan desde este handler.
- No se registra el cuerpo clínico ni el token.

## 4. Secuencia: consultar encuestas disponibles

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteEncuestasHttp
    participant H as EncuestasSatisfaccionHttpHandler
    participant A as AutorizadorEncuestasPorSesion
    participant S as ServicioEncuestasSatisfaccion
    participant E as RepositorioEncuestasSatisfaccion
    participant AU as ServicioAuditoria
    P->>C: consultarEncuestas()
    C->>H: GET /api/encuestas + Bearer
    H->>A: autenticar(cabecera)
    alt Token ausente o sesión no válida
        A-->>H: Optional vacío
        H->>AU: registrar NO_AUTENTICADO
        H-->>C: 401
    else Rol incorrecto o falta identidad clínica
        A-->>H: Identidad no autorizada
        H->>AU: registrar PROHIBIDO
        H-->>C: 403
    else Paciente autorizado
        A-->>H: IdentidadPaciente
        H->>S: consultarEncuestasDisponibles()
        S->>E: buscarDisponibles()
        E-->>S: lista filtrada y ordenada por id
        S-->>H: encuestas disponibles
        H->>AU: registrar consulta OK
        H-->>C: 200 JSON
    end
    C-->>P: ResultadoHttp
```

## 5. Secuencia: responder una encuesta

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteEncuestasHttp
    participant H as EncuestasSatisfaccionHttpHandler
    participant A as AutorizadorEncuestasPorSesion
    participant S as ServicioEncuestasSatisfaccion
    participant E as RepositorioEncuestasSatisfaccion
    participant R as RepositorioRespuestasEncuestas
    participant AU as ServicioAuditoria
    P->>C: responderEncuesta(id, puntuacion, comentario)
    C->>H: POST /api/encuestas/{id}/respuestas + Bearer
    H->>A: autenticar(cabecera)
    alt Token ausente/inválido o sesión inexistente
        A-->>H: Optional vacío
        H->>AU: registrar NO_AUTENTICADO
        H-->>C: 401
    else Sin rol PACIENTE o identidad clínica
        A-->>H: Identidad no autorizada
        H->>AU: registrar PROHIBIDO
        H-->>C: 403
    else Paciente autorizado
        A-->>H: IdentidadPaciente
        H->>H: validar Content-Type, límite, UTF-8 y JSON
        alt Error HTTP/JSON
            H->>AU: registrar SOLICITUD_INVALIDA
            H-->>C: 400
        else JSON válido
            H->>S: responderEncuesta(pacienteId, encuestaId, puntuacion, comentario)
            S->>E: buscarPorId(encuestaId)
            alt Encuesta inexistente
                E-->>S: Optional vacío
                S-->>H: NoSuchElementException
                H->>AU: registrar NO_ENCONTRADA
                H-->>C: 404
            else Encuesta no disponible
                E-->>S: encuesta no disponible
                S-->>H: IllegalStateException
                H->>AU: registrar ESTADO_INCOMPATIBLE
                H-->>C: 409
            else Encuesta disponible
                S->>R: buscarPorEncuestaYPaciente(encuestaId, pacienteId)
                alt Respuesta anterior encontrada
                    R-->>S: Optional presente
                    S-->>H: IllegalStateException
                    H->>AU: registrar ESTADO_INCOMPATIBLE
                    H-->>C: 409
                else Sin respuesta anterior
                    S->>S: construir entidad; validar puntuación, comentario y fecha Clock
                    alt Validación del dominio falla
                        S-->>H: IllegalArgumentException
                        H->>AU: registrar SOLICITUD_INVALIDA
                        H-->>C: 400
                    else Entidad válida
                        S->>R: guardarSiNoExiste(respuesta)
                        alt Inserción rechazada por carrera/colisión
                            R-->>S: false
                            S-->>H: IllegalStateException
                            H->>AU: registrar ESTADO_INCOMPATIBLE
                            H-->>C: 409
                        else Inserción aceptada
                            R-->>S: true
                            S-->>H: respuesta creada
                            H->>AU: registrar éxito
                            H-->>C: 201 JSON sin pacienteId
                        end
                    end
                end
            end
        end
    end
    C-->>P: ResultadoHttp
```

Las rutas/métodos incorrectos y query params se rechazan antes del autorizador. En la ruta de responder, errores de parseo HTTP y excepciones de dominio/servicio se registran dentro de `responderEncuesta`; los fallos inesperados de ejecución no se presentan como rechazos funcionales auditados.

## 6. Secuencia: consultar respuestas propias

```mermaid
sequenceDiagram
    actor P as Paciente
    participant C as ClienteEncuestasHttp
    participant H as EncuestasSatisfaccionHttpHandler
    participant A as AutorizadorEncuestasPorSesion
    participant S as ServicioEncuestasSatisfaccion
    participant R as RepositorioRespuestasEncuestas
    participant AU as ServicioAuditoria
    P->>C: consultarMisRespuestas()
    C->>H: GET /api/encuestas/mis-respuestas + Bearer
    H->>A: autenticar(cabecera)
    alt No autenticado
        A-->>H: Optional vacío
        H->>AU: registrar NO_AUTENTICADO
        H-->>C: 401
    else No autorizado
        A-->>H: identidad no autorizada
        H->>AU: registrar PROHIBIDO
        H-->>C: 403
    else Paciente autorizado
        A-->>H: IdentidadPaciente
        H->>S: consultarMisRespuestas(pacienteId)
        S->>R: buscarPorPaciente(pacienteId)
        R-->>S: respuestas propias ordenadas
        S-->>H: lista
        H->>AU: registrar consulta OK
        H-->>C: 200 JSON sin pacienteId
    end
    C-->>P: ResultadoHttp
```

## 7. Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteEncuestasHttp {
        +consultarEncuestas() ResultadoHttp
        +responderEncuesta(encuestaId, puntuacion, comentario) ResultadoHttp
        +consultarMisRespuestas() ResultadoHttp
    }
    class ResultadoHttp {
        +codigoHttp() int
        +cuerpoJson() String
        +esExito() boolean
    }
    class EncuestasSatisfaccionHttpHandler {
        +registrarEn(servidor, servicio, autorizador, auditoria)
        +handle(intercambio)
    }
    class JsonEncuestasSatisfaccion {
        +parsearRespuesta(json) DatosRespuesta
        +serializarEncuestas(encuestas)
        +serializarRespuestas(respuestas)
        +serializarRespuesta(respuesta)
    }
    class DatosRespuesta {
        +puntuacion() int
        +comentario() String
    }
    class AutorizadorEncuestas {
        <<interface>>
        +autenticar(cabecera) Optional
    }
    class AutorizadorEncuestasPorSesion {
        +autenticar(cabecera) Optional
    }
    class AutenticadorSesion
    class AsociacionIdentidadesClinicas
    class IdentidadPaciente {
        +tieneRolPaciente() boolean
        +pacienteId() String
        +usuarioId() String
    }
    class ServicioEncuestasSatisfaccion {
        +consultarEncuestasDisponibles() List
        +responderEncuesta(pacienteId, encuestaId, puntuacion, comentario) RespuestaEncuestaSatisfaccion
        +consultarMisRespuestas(pacienteId) List
    }
    class RepositorioEncuestasSatisfaccion {
        <<interface>>
        +guardar(encuesta)
        +buscarPorId(id) Optional
        +buscarDisponibles() List
    }
    class RepositorioEncuestasSatisfaccionMemoria
    class RepositorioRespuestasEncuestas {
        <<interface>>
        +guardarSiNoExiste(respuesta) boolean
        +buscarPorEncuestaYPaciente(encuestaId, pacienteId) Optional
        +buscarPorPaciente(pacienteId) List
    }
    class RepositorioRespuestasEncuestasMemoria
    class EncuestaSatisfaccion
    class RespuestaEncuestaSatisfaccion
    class ServicioAuditoria
    class AplicacionServidor
    class ServidorHTTP

    ClienteEncuestasHttp ..> EncuestasSatisfaccionHttpHandler : HTTP JSON
    ClienteEncuestasHttp ..> ResultadoHttp : devuelve
    EncuestasSatisfaccionHttpHandler --> JsonEncuestasSatisfaccion
    JsonEncuestasSatisfaccion ..> DatosRespuesta : parsea
    EncuestasSatisfaccionHttpHandler --> AutorizadorEncuestas
    AutorizadorEncuestas ..> IdentidadPaciente : retorna Optional
    AutorizadorEncuestasPorSesion ..|> AutorizadorEncuestas
    AutorizadorEncuestasPorSesion --> AutenticadorSesion
    AutorizadorEncuestasPorSesion --> AsociacionIdentidadesClinicas
    EncuestasSatisfaccionHttpHandler --> ServicioEncuestasSatisfaccion
    EncuestasSatisfaccionHttpHandler --> ServicioAuditoria
    ServicioEncuestasSatisfaccion --> RepositorioEncuestasSatisfaccion
    ServicioEncuestasSatisfaccion --> RepositorioRespuestasEncuestas
    RepositorioEncuestasSatisfaccionMemoria ..|> RepositorioEncuestasSatisfaccion
    RepositorioRespuestasEncuestasMemoria ..|> RepositorioRespuestasEncuestas
    RepositorioEncuestasSatisfaccionMemoria --> EncuestaSatisfaccion
    RepositorioRespuestasEncuestasMemoria --> RespuestaEncuestaSatisfaccion
    ServicioEncuestasSatisfaccion ..> EncuestaSatisfaccion
    ServicioEncuestasSatisfaccion ..> RespuestaEncuestaSatisfaccion
    note for IdentidadPaciente "Record anidado en AutorizadorEncuestas"
    note for ResultadoHttp "Record anidado en ClienteEncuestasHttp"
    note for DatosRespuesta "Record anidado en JsonEncuestasSatisfaccion"
    AplicacionServidor --> ServicioEncuestasSatisfaccion
    AplicacionServidor --> AutorizadorEncuestasPorSesion
    ServidorHTTP --> EncuestasSatisfaccionHttpHandler
```

## 8. Dependencias y limitaciones

| Componente | Integración |
| --- | --- |
| CU01 | Sesión compartida mediante `AutenticadorSesion`. |
| CU24 | `AutorizadorEncuestasPorSesion` valida rol `PACIENTE` y `AsociacionIdentidadesClinicas`. |
| CU25 | `ServicioAuditoria` registra accesos y operaciones descritos en el handler. |
| Persistencia | Repositorios concurrentes en memoria, sin almacenamiento duradero. |
| Cliente | `ClienteEncuestasHttp` implementa rutas, Bearer, codificación URI y JSON UTF-8. |

No hay administración HTTP de encuestas ni interfaz gráfica dedicada.

## 9. Pruebas y trazabilidad

El diseño caso a caso, estado de automatización y pendientes están en [CU06-diseno-pruebas.md](pruebas/CU06-diseno-pruebas.md). La PR de origen es #15; las issues originales de implementación son #137 (servidor) y #138 (cliente).

## 10. Verificación

Verificación final ejecutada desde la raíz con `mvn -B clean verify`: `BUILD SUCCESS`.

| Módulo | Pruebas ejecutadas | Fallos / errores / omitidas | Cobertura de líneas JaCoCo |
| --- | ---: | ---: | ---: |
| Servidor | 1194 | 0 / 0 / 0 | 7624/8933 (85,35 %) |
| Cliente | 191 | 0 / 0 / 0 | 1974/2416 (81,71 %) |

Ambos módulos superan el umbral del 75 %. Las pruebas nuevas de CU06 suman 46 ejecuciones de servidor y 28 de cliente; el diseño formal contiene 90 casos consecutivos, de los que 74 son automatizados nuevos, 8 están cubiertos por pruebas previas y 8 permanecen pendientes explícitos. No se modificaron los `pom.xml` ni las versiones del proyecto.
