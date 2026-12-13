# CU14: Consultar estadísticas de solicitudes (RF14)

## Contexto

CU14 permite al médico autenticado consultar estadísticas de sus solicitudes de pruebas diagnósticas. La operación es de solo lectura y no acepta filtros de fechas: trabaja con todo el histórico disponible.

- Actor: Médico con sesión válida y asociación clínica.
- Alcance: servidor y cliente HTTP.
- Ruta: `GET /api/estadisticas-solicitudes`.
- La identidad clínica se obtiene de la sesión; el cliente no envía `medicoId`.
- Auditoría: consulta registrada como `CONSULTAR_ESTADISTICAS_SOLICITUDES`.
- Trazabilidad de issues: los identificadores concretos de servidor y cliente están pendientes de proporcionar.

## Análisis

- **Actor principal:** Médico.
- **Precondición:** sesión válida de CU01 con rol `MEDICO` y asociación clínica con un médico.
- **Postcondición de éxito:** se devuelven las estadísticas de las solicitudes del médico autenticado y se audita la consulta; no se modifican datos.
- **Trazabilidad:** issues #133 y #134, PR #135 y #136, decisión D-039.

### Diagrama de actividades

```mermaid
flowchart TD
    A["Inicio"] --> B{"¿Ruta correcta?"}
    B -->|No| B1["Responder 404"]
    B -->|Sí| C{"¿Método GET?"}
    C -->|No| C1["Responder 405 y permitir GET"]
    C -->|Sí| D{"¿Hay parámetros de consulta?"}
    D -->|Sí| D1["Responder 400"]
    D -->|No| E{"¿Cabecera Bearer única y válida?"}
    E -->|No| E1["Responder 401"]
    E -->|Sí| F["Autorizador valida la sesión"]
    F --> G{"¿Sesión válida?"}
    G -->|No| G1["Responder 401"]
    G -->|Sí| H{"¿Rol MEDICO?"}
    H -->|No| H1["Auditar rechazo por rol y responder 403"]
    H -->|Sí| I{"¿Tiene asociación clínica?"}
    I -->|No| I1["Auditar rechazo por asociación y responder 403"]
    I -->|Sí| J["Consultar solicitudes y calcular tiempos de espera, uso de recursos y adherencia"]
    J --> K{"¿Consulta completada?"}
    K -->|No| K1["Responder 400 o 500 según la excepción"]
    K -->|Sí| L["Auditar consulta exitosa"]
    L --> M["Serializar estadísticas como JSON"]
    M --> N["Responder 200"]

    B1 --> Z["Fin"]
    C1 --> Z
    D1 --> Z
    E1 --> Z
    G1 --> Z
    H1 --> Z
    I1 --> Z
    K1 --> Z
    N --> Z
```

El handler comprueba ruta, método y parámetros de consulta, en ese orden, antes de autenticar. Solo audita el rechazo por rol o falta de asociación y el resultado del servicio; el registro de éxito se realiza antes de serializar la respuesta. No audita los demás errores. Las excepciones `IllegalArgumentException` se responden con 400 y las demás `RuntimeException` con 500.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class EstadisticasSolicitudesHttpHandler {
        <<boundary>>
        handle(intercambio)
    }
    class AutorizadorPrescripcionesDiagnosticas {
        <<boundary>>
        autenticar(cabeceraAutorizacion)
    }
    class ServicioEstadisticasSolicitudes {
        <<control>>
        consultar(medicoId)
    }
    class SolicitudPruebaDiagnostica {
        <<entity>>
        getId()
        getPacienteId()
        getEstado()
        getFecha()
    }
    class PruebaRealizada {
        <<entity>>
        getSolicitudId()
        getFechaHoraRealizacion()
    }
    class TipoPrueba {
        <<entity>>
        getDuracionEstimadaMinutos()
        getSalaRequerida()
        getEquipoRequerido()
    }
    class PrescripcionSeguimiento {
        <<entity>>
        getId()
    }
    class NecesidadCitaSeguimiento {
        <<entity>>
        getEstado()
    }
    class EstadisticasSolicitudes {
        <<record>>
        numeroEsperas
        minimo
        media
        maximo
        usoRecursos
        totalNecesidades
        necesidadesProgramadas
        porcentajeAdherencia
    }
    class UsoRecursos {
        <<record>>
        tipoPrueba
        numeroSolicitudes
        minutosEstimados
        salaRequerida
        equipoRequerido
    }
    EstadisticasSolicitudesHttpHandler --> AutorizadorPrescripcionesDiagnosticas : autentica
    EstadisticasSolicitudesHttpHandler --> ServicioEstadisticasSolicitudes : consulta
    ServicioEstadisticasSolicitudes ..> SolicitudPruebaDiagnostica : agrega
    ServicioEstadisticasSolicitudes ..> PruebaRealizada : calcula esperas
    ServicioEstadisticasSolicitudes ..> TipoPrueba : calcula recursos
    ServicioEstadisticasSolicitudes ..> PrescripcionSeguimiento : consulta
    ServicioEstadisticasSolicitudes ..> NecesidadCitaSeguimiento : calcula adherencia
    ServicioEstadisticasSolicitudes ..> EstadisticasSolicitudes : devuelve
    EstadisticasSolicitudes *-- UsoRecursos
```

## Respuesta HTTP

Una consulta autorizada responde `200 OK` con `Content-Type: application/json; charset=utf-8`, `Cache-Control: no-store` y `X-Content-Type-Options: nosniff`.

```json
{
  "tiemposEspera": {
    "numeroEsperas": 0,
    "minimo": null,
    "media": null,
    "maximo": null
  },
  "usoRecursos": [],
  "adherenciaSeguimiento": {
    "totalNecesidades": 0,
    "necesidadesProgramadas": 0,
    "porcentaje": null
  }
}
```

Cuando hay datos, cada elemento de `usoRecursos` tiene `tipoPrueba`, `numeroSolicitudes`, `minutosEstimados`, `salaRequerida` y `equipoRequerido`. Los minutos estimados son la duración estimada del tipo de prueba multiplicada por el número de solicitudes agrupadas en ese tipo.

Si un tipo no se encuentra por nombre exacto ni por id, la solicitud sigue contando y `minutosEstimados`, `salaRequerida` y `equipoRequerido` son `null`. Los tiempos se expresan en minutos enteros para mínimo y máximo; la media se devuelve con dos decimales. El porcentaje de adherencia se devuelve entre 0 y 100 con dos decimales. Ambos redondeos usan `HALF_UP`.

Errores comunes:

| HTTP | Código | Condición |
| --- | --- | --- |
| 400 | `SOLICITUD_INVALIDA` | Parámetros de consulta no admitidos |
| 401 | `NO_AUTENTICADO` | Falta una sesión válida |
| 403 | `PROHIBIDO` | El usuario no tiene rol médico o carece de asociación clínica |
| 404 | `NO_ENCONTRADO` | Ruta no encontrada |
| 405 | `METODO_NO_PERMITIDO` | Método distinto de GET |
| 500 | `ERROR_INTERNO` | Error inesperado del servidor |

## Reglas de negocio

### Tiempos de espera

- Se consideran las solicitudes propias cuyo estado es `REALIZADA`.
- Para cada una se busca, entre las realizaciones del paciente, la realización enlazada por `solicitudId` más temprana.
- La espera se obtiene de `fechaHoraRealizacion - fechaSolicitud`. El mínimo y el máximo usan minutos enteros mediante `Duration.toMinutes()`; la media conserva la precisión de segundos y nanosegundos antes de redondearse a dos decimales.
- Las esperas negativas se descartan.
- `numeroEsperas` es el número de esperas incluidas. Si no queda ninguna, `minimo`, `media` y `maximo` son `null`.

### Uso de recursos

- Se consideran todas las solicitudes históricas del médico, incluidos los estados `CANCELADA` y `REALIZADA`.
- Se agrupan por el texto exacto de `tipoPrueba`.
- Para recuperar datos de catálogo se busca primero por nombre exacto y luego por id.
- Si no hay tipo en el catálogo, se mantiene el grupo y su recuento, con los tres campos de recursos en `null`.

### Adherencia al seguimiento

- Se reúnen las necesidades de las prescripciones propias del médico usando las consultas existentes de CU09.
- `necesidadesProgramadas` cuenta las necesidades cuyo estado es `PROGRAMADA`.
- El porcentaje es `necesidadesProgramadas / totalNecesidades * 100`, con dos decimales.
- Si `totalNecesidades` es cero, el porcentaje es `null`.
- CU14 no genera necesidades ni modifica su estado.

## Componentes

- `ServicioEstadisticasSolicitudes`: combina consultas de CU08/CU10, historial de pruebas, catálogo CU20 y consultas de prescripciones/necesidades CU09.
- `EstadisticasSolicitudesHttpHandler`: GET, autorización de médico, auditoría y respuestas HTTP.
- `JsonEstadisticasSolicitudes`: serializa los agregados.
- `ClienteEstadisticasSolicitudesHttp`: cliente HTTP de solo lectura con Bearer token.
- `AplicacionServidor` y `ServidorHTTP`: composición y registro de la nueva ruta.

No se amplía `RepositorioHistorialPruebas`: el servicio consulta `buscarPorPacienteId` y filtra por `getSolicitudId()`. Para CU09 se invocan únicamente `consultarPrescripciones(medicoId)` y `consultarNecesidadesCita(medicoId, prescripcionId)`.

## Diseño

### Secuencia: consultar las estadísticas

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteEstadisticasSolicitudesHttp
    participant H as EstadisticasSolicitudesHttpHandler
    participant A as AutorizadorPrescripcionesPorSesion
    participant AS as AutenticadorSesion
    participant AC as AsociacionIdentidadesClinicas
    participant S as ServicioEstadisticasSolicitudes
    participant S8 as ServicioPrescripcionesDiagnosticas
    participant R8 as RepositorioPrescripcionesDiagnosticas
    participant RH as RepositorioHistorialPruebas
    participant S9 as ServicioPrescripcionesSeguimiento
    participant R9P as RepositorioPrescripcionesSeguimiento
    participant R9N as RepositorioNecesidadesCitaSeguimiento
    participant R20 as RepositorioTiposPrueba
    participant U as ServicioAuditoria
    participant J as JsonEstadisticasSolicitudes
    M->>C: consultar()
    C->>H: GET ruta con Accept y Bearer
    H->>H: Comprobar ruta, método y parámetros de consulta
    alt Ruta distinta
        H-->>C: 404
    else Método distinto de GET
        H-->>C: 405 con Allow GET
    else Hay parámetros de consulta
        H-->>C: 400
    else Cabecera Bearer inválida
        H-->>C: 401
    else Cabecera válida
        H->>A: autenticar(cabeceraAutorizacion)
        A->>AS: autenticar(cabeceraAutorizacion)
        AS-->>A: IdentidadAutenticada o vacío
        opt Rol MEDICO
            A->>AC: medicoIdDe(usuarioId)
            AC-->>A: medicoId o vacío
        end
        A-->>H: IdentidadMedico o vacío
        alt Sesión inválida
            H-->>C: 401
        else Rol distinto de MEDICO o sin asociación
            H->>U: registrar(rechazo por rol o asociación)
            H-->>C: 403
        else Médico asociado
            H->>S: consultar(medicoId)
            S->>S8: consultarSolicitudes(medicoId)
            S8->>R8: buscarPorMedicoId(medicoId)
            R8-->>S8: solicitudes del médico
            S8-->>S: solicitudes ordenadas
            loop Solicitudes REALIZADA
                S->>RH: buscarPorPacienteId(pacienteId)
                RH-->>S: historial del paciente
                S->>S: Filtrar por solicitudId y calcular espera
            end
            loop Tipo de prueba agrupado
                S->>R20: buscarPorNombre(tipoTexto)
                opt Nombre exacto no encontrado
                    S->>R20: buscarPorId(tipoTexto)
                end
                R20-->>S: TipoPrueba o vacío
            end
            S->>S9: consultarPrescripciones(medicoId)
            S9->>R9P: buscarPorMedicoId(medicoId)
            R9P-->>S9: prescripciones del médico
            S9-->>S: prescripciones ordenadas
            loop Cada prescripción
                S->>S9: consultarNecesidadesCita(medicoId, prescripcionId)
                S9->>R9P: buscarPorId(prescripcionId)
                R9P-->>S9: prescripción propia
                S9->>R9N: buscarPorPrescripcionId(prescripcionId)
                R9N-->>S9: necesidades de la prescripción
                S9-->>S: necesidades
            end
            S-->>H: EstadisticasSolicitudes
            H->>U: registrar(éxito CONSULTAR_ESTADISTICAS_SOLICITUDES)
            H->>J: serializar(estadisticas)
            J-->>H: JSON
            H-->>C: 200 JSON
            C-->>M: ResultadoHttp
        end
    end
```

CU14 consulta directamente `RepositorioHistorialPruebas`; no invoca `ServicioHistorialPruebas` de CU13.

### Secuencia: calcular los tiempos de espera

```mermaid
sequenceDiagram
    participant S as ServicioEstadisticasSolicitudes
    participant S8 as ServicioPrescripcionesDiagnosticas
    participant R8 as RepositorioPrescripcionesDiagnosticas
    participant RH as RepositorioHistorialPruebas
    participant E as SolicitudPruebaDiagnostica
    participant P as PruebaRealizada
    S->>S8: consultarSolicitudes(medicoId)
    S8->>R8: buscarPorMedicoId(medicoId)
    R8-->>S8: solicitudes del médico
    S8-->>S: solicitudes ordenadas
    loop Cada solicitud
        S->>E: getEstado()
        alt Estado distinto de REALIZADA
            S->>S: Omitir solicitud para tiempos de espera
        else Estado REALIZADA
            S->>E: getPacienteId()
            S->>RH: buscarPorPacienteId(pacienteId)
            RH-->>S: realizaciones del paciente
            loop Cada realización del paciente
                S->>P: getSolicitudId()
                S->>E: getId()
                S->>S: Conservar solo solicitudId igual al id de la solicitud
            end
            S->>P: Seleccionar la realización enlazada más temprana
            alt No existe realización enlazada
                S->>S: Omitir solicitud
            else Existe realización enlazada
                S->>E: getFecha()
                S->>P: getFechaHoraRealizacion()
                S->>S: Calcular duración entre solicitud y realización
                alt Espera negativa
                    S->>S: Descartar espera
                else Espera no negativa
                    S->>S: Incluir espera en número, mínimo, media y máximo
                end
            end
        end
    end
    S->>S: Devolver agregado o cero y valores null si no hay esperas
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteEstadisticasSolicitudesHttp {
        +consultar() ResultadoHttp
        +close()
    }
    class ResultadoHttp {
        <<record>>
        +codigoHttp int
        +cuerpoJson String
        +esExito() boolean
    }
    class EstadisticasSolicitudesHttpHandler {
        +registrarEn(servidor, servicio, autorizador, auditoria)$
        +handle(intercambio)
    }
    class AutorizadorPrescripcionesDiagnosticas {
        <<interface>>
        +autenticar(cabeceraAutorizacion) Optional~IdentidadMedico~
    }
    class AutorizadorPrescripcionesPorSesion {
        +autenticar(cabeceraAutorizacion) Optional~IdentidadMedico~
    }
    class IdentidadMedico {
        <<record>>
        +tieneRolMedico boolean
        +medicoId String
        +usuarioId String
    }
    class AutenticadorSesion {
        +autenticar(cabeceraAutorizacion) Optional~IdentidadAutenticada~
    }
    class IdentidadAutenticada {
        <<record>>
        +usuarioId String
        +rol Rol
    }
    class AsociacionIdentidadesClinicas {
        +medicoIdDe(usuarioId) Optional~String~
    }
    class ServicioAuditoria {
        +registrar(usuarioId, username, exito, motivo, origen, operacion, tipoRecurso, recursoId)
    }
    class RepositorioAuditoriaAcceso {
        <<interface>>
        +registrar(registro)
    }
    class ServicioEstadisticasSolicitudes {
        +consultar(medicoId) EstadisticasSolicitudes
        -calcularEsperas(solicitudes)
        -calcularUsoRecursos(solicitudes)
        -calcularAdherencia(medicoId)
    }
    class EstadisticasEspera {
        <<private record>>
        +numeroEsperas long
        +minimo Long
        +media BigDecimal
        +maximo Long
    }
    class EstadisticasSeguimiento {
        <<private record>>
        +totalNecesidades long
        +necesidadesProgramadas long
        +porcentaje BigDecimal
    }
    class EstadisticasSolicitudes {
        <<record>>
        +numeroEsperas long
        +minimo Long
        +media BigDecimal
        +maximo Long
        +usoRecursos List~UsoRecursos~
        +totalNecesidades long
        +necesidadesProgramadas long
        +porcentajeAdherencia BigDecimal
    }
    class UsoRecursos {
        <<record>>
        +tipoPrueba String
        +numeroSolicitudes long
        +minutosEstimados Long
        +salaRequerida String
        +equipoRequerido String
    }
    class JsonEstadisticasSolicitudes {
        ~serializar(estadisticas)$ String
    }
    class ServicioPrescripcionesDiagnosticas {
        +consultarSolicitudes(medicoId) List~SolicitudPruebaDiagnostica~
    }
    class RepositorioPrescripcionesDiagnosticas {
        <<interface>>
        +buscarPorMedicoId(medicoId) List~SolicitudPruebaDiagnostica~
    }
    class RepositorioHistorialPruebas {
        <<interface>>
        +buscarPorPacienteId(pacienteId) List~PruebaRealizada~
    }
    class ServicioPrescripcionesSeguimiento {
        +consultarPrescripciones(medicoId) List~PrescripcionSeguimiento~
        +consultarNecesidadesCita(medicoId, prescripcionId) List~NecesidadCitaSeguimiento~
    }
    class RepositorioPrescripcionesSeguimiento {
        <<interface>>
        +buscarPorMedicoId(medicoId) List~PrescripcionSeguimiento~
        +buscarPorId(id) Optional~PrescripcionSeguimiento~
    }
    class RepositorioNecesidadesCitaSeguimiento {
        <<interface>>
        +buscarPorPrescripcionId(prescripcionId) List~NecesidadCitaSeguimiento~
    }
    class RepositorioTiposPrueba {
        <<interface>>
        +buscarPorNombre(nombre) Optional~TipoPrueba~
        +buscarPorId(id) Optional~TipoPrueba~
    }
    class SolicitudPruebaDiagnostica
    class PruebaRealizada
    class PrescripcionSeguimiento
    class NecesidadCitaSeguimiento
    class TipoPrueba
    ClienteEstadisticasSolicitudesHttp ..> EstadisticasSolicitudesHttpHandler : HTTP y JSON
    ClienteEstadisticasSolicitudesHttp ..> ResultadoHttp : devuelve
    EstadisticasSolicitudesHttpHandler --> AutorizadorPrescripcionesDiagnosticas : autentica
    EstadisticasSolicitudesHttpHandler --> ServicioEstadisticasSolicitudes
    EstadisticasSolicitudesHttpHandler --> ServicioAuditoria : registra éxitos y rechazos por rol o asociación
    EstadisticasSolicitudesHttpHandler ..> JsonEstadisticasSolicitudes
    AutorizadorPrescripcionesPorSesion ..|> AutorizadorPrescripcionesDiagnosticas
    AutorizadorPrescripcionesPorSesion --> AutenticadorSesion
    AutorizadorPrescripcionesPorSesion --> AsociacionIdentidadesClinicas
    AutorizadorPrescripcionesDiagnosticas ..> IdentidadMedico : devuelve
    AutenticadorSesion ..> IdentidadAutenticada : devuelve
    ServicioAuditoria --> RepositorioAuditoriaAcceso
    ServicioEstadisticasSolicitudes --> ServicioPrescripcionesDiagnosticas
    ServicioEstadisticasSolicitudes --> RepositorioHistorialPruebas
    ServicioEstadisticasSolicitudes --> ServicioPrescripcionesSeguimiento
    ServicioEstadisticasSolicitudes --> RepositorioTiposPrueba
    ServicioEstadisticasSolicitudes ..> EstadisticasSolicitudes : devuelve
    ServicioEstadisticasSolicitudes ..> EstadisticasEspera : calcula
    ServicioEstadisticasSolicitudes ..> EstadisticasSeguimiento : calcula
    EstadisticasSolicitudes *-- UsoRecursos
    ServicioPrescripcionesDiagnosticas --> RepositorioPrescripcionesDiagnosticas
    ServicioPrescripcionesSeguimiento --> RepositorioPrescripcionesSeguimiento
    ServicioPrescripcionesSeguimiento --> RepositorioNecesidadesCitaSeguimiento
    RepositorioPrescripcionesDiagnosticas ..> SolicitudPruebaDiagnostica
    RepositorioHistorialPruebas ..> PruebaRealizada
    RepositorioPrescripcionesSeguimiento ..> PrescripcionSeguimiento
    RepositorioNecesidadesCitaSeguimiento ..> NecesidadCitaSeguimiento
    RepositorioTiposPrueba ..> TipoPrueba
```

## Pruebas

- Servicio: primer resultado enlazado, esperas negativas, solicitudes sin resultado enlazado, aislamiento por médico, agregación por estado, búsqueda por nombre/id y tipo inexistente.
- Servicio: ausencia de solicitudes/necesidades y necesidades no programadas.
- Handler: 401, 403 y 200, además de auditoría.
- Cliente: ruta GET, cabecera Bearer y propagación de respuestas de error.
- Integración cliente-servidor: inicio de sesión médico real, consulta y sesión invalidada.

No se puede construir una `NecesidadCitaSeguimiento` en estado `PROGRAMADA` sin cambiar CU09 o el dominio, cambios que quedan fuera de alcance. Por ello, el caso con porcentaje mayor que 0 queda sin cubrir; las pruebas cubren 0 % y denominador cero (`null`).

## Limitaciones y suposiciones

- CU13 crea actualmente `PruebaRealizada` con `solicitudId=null`; esas realizaciones no contribuyen a tiempos de espera. CU14 solo calcula enlaces que ya existan.
- CU09 crea necesidades `PENDIENTE_PROGRAMACION` y no existe actualmente una transición a `PROGRAMADA`; el porcentaje observado solo puede ser 0 % o `null`.
- Incluir las solicitudes `CANCELADA` puede sobreestimar el uso efectivo de recursos. Se mantiene porque el agregado solicitado cuenta todas las solicitudes.
- La aplicación no incorpora datos demo de CU14. En demo, las estadísticas reflejan los repositorios vacíos.
- El requisito fija dos decimales, pero no el modo de redondeo. La implementación usa `HALF_UP`.
- No se definen aquí diagramas; se incorporarán después en la rama de documentación prevista.
