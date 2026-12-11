# CU23: Configurar políticas de citación (`RF23`)

CU23 permite consultar y cambiar el orden de prioridad usado al seleccionar la siguiente entrada de la lista de espera. El sistema conserva las tres prioridades existentes (`URGENTE`, `PREFERENTE` y `ORDINARIA`) y utiliza la antigüedad como desempate. Decisión: D-032.

## Análisis

- **Actor principal:** usuario autenticado con rol `ADMINISTRADOR`.
- **Precondición:** existe una sesión válida.
- **Postcondición de éxito:** se devuelve el orden vigente o queda almacenado el nuevo orden y se aplica a las asignaciones siguientes.
- **Trazabilidad:** issues [#91](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/issues/91) (servidor) y [#92](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/issues/92) (cliente), decisión D-032.

### Diagrama de actividades

```mermaid
flowchart TD
    inicio([Inicio]) --> auth{¿Sesión válida?}
    auth -->|No| error401[Responder 401]
    auth -->|Sí| admin{¿Rol ADMINISTRADOR?}
    admin -->|No| auditar403[Auditar rechazo]
    auditar403 --> error403[Responder 403]
    admin -->|Sí| operacion{Método HTTP}
    operacion -->|GET| consultar[Consultar orden vigente]
    consultar --> auditarGet[Auditar consulta]
    auditarGet --> respuestaGet[Responder 200 con el orden]
    operacion -->|PUT| leer[Leer y parsear JSON]
    leer --> valido{¿Incluye cada prioridad una vez?}
    valido -->|No| error400[Responder 400 sin modificar el orden]
    valido -->|Sí| guardar[Guardar nuevo orden]
    guardar --> aplicar[Aplicar el orden a la selección siguiente]
    aplicar --> auditarPut[Auditar actualización]
    auditarPut --> respuestaPut[Responder 200 con el orden]
    operacion -->|Otro método| error405[Responder 405]
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    class PrioridadPrueba {
        <<enumeration>>
        URGENTE
        PREFERENTE
        ORDINARIA
    }
    class ServicioPoliticasCitacion {
        consultarOrden()
        actualizarOrden(orden)
    }
    class RepositorioPoliticasCitacion {
        consultarOrden()
        guardarOrden(orden)
    }
    class ServicioAsignacionListaEspera {
        asignarSiguiente(...)
    }
    class RepositorioListaEspera
    ServicioPoliticasCitacion --> RepositorioPoliticasCitacion
    ServicioAsignacionListaEspera --> RepositorioListaEspera
    RepositorioListaEspera --> RepositorioPoliticasCitacion : obtiene el criterio
    RepositorioPoliticasCitacion --> PrioridadPrueba
```

## Operaciones y respuestas

Todas las peticiones incluyen `Authorization: Bearer <token>`.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `GET` | `/api/politicas-citacion` | Devuelve el orden vigente (`200`). |
| `PUT` | `/api/politicas-citacion` | Valida y almacena el orden enviado como array JSON (`200`). |

Errores principales: `400` para JSON mal formado, orden incompleto, prioridades repetidas/desconocidas o parámetros de consulta; `401` para sesión ausente o inválida; `403` para un usuario autenticado que no sea `ADMINISTRADOR`; `404` para una ruta inexistente; `405` para métodos no permitidos. El cuerpo JSON está limitado a 16 KiB.

## Reglas de negocio

- La configuración contiene exactamente una vez cada prioridad existente.
- Una actualización inválida no altera la configuración anterior.
- El orden inicial es `URGENTE`, `PREFERENTE`, `ORDINARIA`.
- La antigüedad sigue siendo el criterio de desempate entre entradas de igual prioridad.
- Los cambios de configuración no modifican prioridades ya asignadas ni citas existentes.
- La configuración se conserva en memoria y se pierde al reiniciar el servidor.
- Las consultas y actualizaciones correctas quedan registradas en auditoría; también se audita el rechazo por rol insuficiente.

## Diseño

### Secuencia: consultar o actualizar el orden

```mermaid
sequenceDiagram
    actor Administrador
    participant Cliente as ClientePoliticasCitacionHttp
    participant API as PoliticasCitacionHttpHandler
    participant Autorizador as AutorizadorPoliticasCitacion
    participant Servicio as ServicioPoliticasCitacion
    participant Repo as RepositorioPoliticasCitacion
    participant Auditoria as ServicioAuditoria

    Administrador->>Cliente: Consulta o envía un nuevo orden
    Cliente->>API: GET o PUT con Bearer
    API->>Autorizador: autenticar(cabecera)
    alt Sesión inválida
        API-->>Cliente: 401
    else Sesión válida y rol administrador
        alt GET
            API->>Servicio: consultarOrden()
            Servicio->>Repo: consultarOrden()
            Repo-->>Servicio: orden vigente
        else PUT con orden válido
            API->>Servicio: actualizarOrden(orden)
            Servicio->>Repo: guardarOrden(orden)
            API->>Auditoria: registrar actualización
        end
        API->>Auditoria: registrar consulta si es GET
        API-->>Cliente: 200 y orden vigente
    else Rol insuficiente
        API->>Auditoria: registrar rechazo
        API-->>Cliente: 403
    end
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    class ClientePoliticasCitacionHttp
    class PoliticasCitacionHttpHandler
    class AutorizadorPoliticasCitacion
    class ServicioPoliticasCitacion
    class RepositorioPoliticasCitacion
    class RepositorioPoliticasCitacionMemoria
    class ServicioAsignacionListaEspera
    class RepositorioListaEspera
    class ServicioAuditoria

    ClientePoliticasCitacionHttp ..> PoliticasCitacionHttpHandler : HTTP/JSON
    PoliticasCitacionHttpHandler --> AutorizadorPoliticasCitacion
    PoliticasCitacionHttpHandler --> ServicioPoliticasCitacion
    PoliticasCitacionHttpHandler --> ServicioAuditoria
    ServicioPoliticasCitacion --> RepositorioPoliticasCitacion
    RepositorioPoliticasCitacionMemoria ..|> RepositorioPoliticasCitacion
    ServicioAsignacionListaEspera --> RepositorioListaEspera
    RepositorioListaEspera --> RepositorioPoliticasCitacion
```

## Pruebas

- Diseño y casos parametrizados: [CU23-diseno-pruebas.md](pruebas/CU23-diseno-pruebas.md).
- Servicio: `CU23PoliticasCitacionParametrizadaTest`.
- HTTP: `PoliticasCitacionHttpHandlerTest`.
- Cliente y flujo cliente-servidor: `ClientePoliticasCitacionHttpTest` y `PoliticasCitacionIntegracionTest`.

## Limitaciones

- Solo existe una política global en memoria.
- No se pueden crear prioridades ni definir órdenes por tipo de prueba.
