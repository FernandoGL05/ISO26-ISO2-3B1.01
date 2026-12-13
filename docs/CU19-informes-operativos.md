# CU19: Generar informes operativos (`RF19`)

CU19 permite al personal de **Admisión** generar, para un periodo de fechas, un informe operativo con tres apartados (RF19):

- **Ocupación de agendas:** huecos libres, ocupados y bloqueados de las agendas de los médicos, con el porcentaje de ocupación global y por médico.
- **Tiempos de espera:** días que pasan desde que un paciente entra en la lista de espera hasta la fecha de la cita asignada, con la media, el mínimo, el máximo y el desglose por prioridad. También muestra cuántos pacientes siguen pendientes.
- **Cancelaciones:** citas del periodo, cuántas se han cancelado y su porcentaje, en total y por tipo de prueba.

Es una operación de **solo lectura**: consulta las agendas diarias (CU17), las citas (CU02/CU16) y la lista de espera (CU18) sin modificarlas.

Decisión: D-040.

## Análisis

- **Actor principal:** Admisión.
- **Precondición:** sesión válida de CU01 con rol `ADMISION`.
- **Postcondición de éxito:** Admisión recibe el informe del periodo pedido. La consulta queda auditada (CU25) con el periodo como recurso.
- **Trazabilidad:** issues #140 (servidor) y #141 (cliente), iteración IT9, decisión D-040.

### Diagrama de actividades

```mermaid
flowchart TD
    A([Inicio]) --> B{Sesión válida?}
    B -- No --> B1[Rechazar: 401]
    B -- Sí --> C{Rol ADMISION?}
    C -- No --> C1[Auditar rechazo y devolver 403]
    C -- Sí --> D[Indicar el periodo: desde y hasta]
    D --> E{Fechas AAAA-MM-DD, desde ≤ hasta y como mucho 92 días?}
    E -- No --> E1[Rechazar: 400]
    E -- Sí --> F[Ocupación: recorrer cada día del periodo y la agenda de cada médico con horario activo]
    F --> G[Tiempos de espera: entradas citadas cuya cita cae en el periodo, y pendientes]
    G --> H[Cancelaciones: citas del periodo agrupadas por tipo de prueba]
    H --> I[Auditar y devolver el informe: 200]
    B1 --> Z([Fin])
    C1 --> Z
    E1 --> Z
    I --> Z
```

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class PantallaInformesOperativos {
        <<boundary>>
        pedirPeriodo()
        mostrarInforme()
    }
    class ApiInformesOperativos {
        <<boundary>>
        GET /api/informes-operativos
    }
    class GestorInformesOperativos {
        <<control>>
        generar(desde, hasta)
    }
    class AgendaDiaria {
        <<entity>>
        huecos libres, ocupados y bloqueados
    }
    class Cita {
        <<entity>>
        tipoPrueba
        fechaHora
        estado
    }
    class EntradaListaEspera {
        <<entity>>
        prioridad
        fechaEntrada
        estado
        citaId
    }
    class HorarioOperativo {
        <<entity>>
        tipoRecurso
        recursoId
        activo
    }
    class InformeOperativo {
        <<entity>>
        ocupacion
        tiemposEspera
        cancelaciones
    }
    PantallaInformesOperativos --> ApiInformesOperativos
    ApiInformesOperativos --> GestorInformesOperativos
    GestorInformesOperativos --> HorarioOperativo
    GestorInformesOperativos --> AgendaDiaria
    GestorInformesOperativos --> Cita
    GestorInformesOperativos --> EntradaListaEspera
    GestorInformesOperativos --> InformeOperativo
```

## Diseño

### Contrato HTTP

| Operación | Método y ruta | Respuestas |
| --- | --- | --- |
| Generar el informe | `GET /api/informes-operativos?desde=AAAA-MM-DD&hasta=AAAA-MM-DD` | 200 con el informe en JSON · 400 si faltan las fechas, no son válidas, `desde` es posterior a `hasta`, el periodo pasa de 92 días o hay parámetros desconocidos o repetidos · 401 sin sesión · 403 si el rol no es `ADMISION` · 405 con un método distinto de `GET` (cabecera `Allow: GET`) |

Ejemplo de respuesta (abreviada):

```json
{"desde":"2026-12-14","hasta":"2026-12-14",
 "ocupacionAgendas":{"huecosLibres":3,"huecosOcupados":1,"huecosBloqueados":1,"porcentajeOcupacion":25.00,
   "medicos":[{"medicoId":"med-A","huecosLibres":2,"huecosOcupados":1,"huecosBloqueados":1,"porcentajeOcupacion":33.33}]},
 "tiemposEspera":{"numeroEsperas":1,"mediaDias":4.00,"minimoDias":4.00,"maximoDias":4.00,"pendientes":1,"descartadas":0,
   "porPrioridad":[{"prioridad":"URGENTE","numeroEsperas":1,"mediaDias":4.00}]},
 "cancelaciones":{"totalCitas":3,"canceladas":2,"porcentajeCancelacion":66.67,
   "porTipoPrueba":[{"tipoPrueba":"TAC","totalCitas":2,"canceladas":1,"porcentajeCancelacion":50.00}]}}
```

### Secuencia: generar el informe

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteInformesOperativosHttp
    participant H as InformesOperativosHttpHandler
    participant Z as AutorizadorInformesOperativos
    participant S as ServicioInformesOperativos
    participant AG as ServicioAgendasDiarias
    participant RH as RepositorioHorarios
    participant RC as RepositorioCitas
    participant RL as RepositorioListaEspera
    participant AU as ServicioAuditoria
    A->>C: generar(desde, hasta)
    C->>H: GET /api/informes-operativos?desde&hasta (Bearer)
    H->>Z: autorizar(cabecera)
    alt sin sesión
        Z-->>H: noAutenticado
        H-->>C: 401
    else rol distinto de ADMISION
        Z-->>H: denegada
        H->>AU: registrar(..., false, ROL_ADMISION_REQUERIDO)
        H-->>C: 403
    else ADMISION
        Z-->>H: permitida(usuarioId)
        H->>H: leerParametros y leerFecha
        H->>S: generar(desde, hasta)
        S->>S: validarPeriodo (≤ 92 días)
        S->>RH: listarTodos()
        loop cada médico con horario activo y cada día
            S->>AG: consultarAgendaDiaria(medicoId, dia)
        end
        S->>RL: listarTodas()
        S->>RC: buscarPorId(citaId)
        S->>RC: listarTodas()
        S-->>H: InformeOperativo
        H->>AU: registrar(..., true, OK, "desde/hasta")
        H-->>C: 200 JSON
    end
    C-->>A: ResultadoHttp
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction LR
    class InformesOperativosHttpHandler {
        +RUTA = "/api/informes-operativos"
        +registrarEn(servidor, servicio, autorizador, auditoria)
        +handle(intercambio)
        ~leerParametros(consulta) Map
    }
    class AutorizadorInformesOperativos {
        <<interface>>
        +autorizar(cabecera) Autorizacion
        +porSesion(autenticador)$ AutorizadorInformesOperativos
    }
    class JsonInformesOperativos {
        ~serializar(informe) String
    }
    class ServicioInformesOperativos {
        +MAXIMO_DIAS_PERIODO = 92
        +generar(desde, hasta) InformeOperativo
        ~porcentaje(numerador, denominador)$ BigDecimal
    }
    class ServicioAgendasDiarias {
        +consultarAgendaDiaria(medicoId, fecha) AgendaDiaria
    }
    class RepositorioHorarios {
        <<interface>>
        +listarTodos() List
    }
    class RepositorioCitas {
        <<interface>>
        +buscarPorId(id) Optional
        +listarTodas() List
    }
    class RepositorioListaEspera {
        <<interface>>
        +listarTodas() List
    }
    class InformeOperativo {
        <<record>>
        desde
        hasta
    }
    class OcupacionAgendas {
        <<record>>
        huecosLibres
        huecosOcupados
        huecosBloqueados
        porcentajeOcupacion
    }
    class TiemposEspera {
        <<record>>
        numeroEsperas
        mediaDias
        minimoDias
        maximoDias
        pendientes
        descartadas
    }
    class Cancelaciones {
        <<record>>
        totalCitas
        canceladas
        porcentajeCancelacion
    }
    class ClienteInformesOperativosHttp {
        +generar(desde, hasta) ResultadoHttp
    }
    InformesOperativosHttpHandler --> AutorizadorInformesOperativos
    InformesOperativosHttpHandler --> ServicioInformesOperativos
    InformesOperativosHttpHandler ..> JsonInformesOperativos
    ServicioInformesOperativos --> ServicioAgendasDiarias
    ServicioInformesOperativos --> RepositorioHorarios
    ServicioInformesOperativos --> RepositorioCitas
    ServicioInformesOperativos --> RepositorioListaEspera
    ServicioInformesOperativos ..> InformeOperativo
    InformeOperativo *-- OcupacionAgendas
    InformeOperativo *-- TiemposEspera
    InformeOperativo *-- Cancelaciones
    ClienteInformesOperativosHttp ..> InformesOperativosHttpHandler : HTTP
```

### Reglas de cálculo (D-040)

1. **Periodo:** `desde` y `hasta` son obligatorios, ambos incluidos, con `desde ≤ hasta` y como mucho **92 días** (un trimestre).
2. **Ocupación:** se recorren los médicos con algún horario `MEDICO` activo (CU22) y cada día del periodo, con la agenda diaria de CU17. Los huecos bloqueados no cuentan como disponibles: el porcentaje es `ocupados / (libres + ocupados) · 100`.
3. **Tiempos de espera:** solo las entradas `CITADA` de la lista de espera cuya cita existe y cae dentro del periodo. La espera va desde `fechaEntrada` hasta la fecha y hora de la cita, en días con dos decimales. Si la cita es anterior a la entrada, la espera se descarta y se cuenta en `descartadas`. `pendientes` son las entradas que siguen `PENDIENTE` y entraron como muy tarde el último día del periodo.
4. **Cancelaciones:** todas las citas cuya fecha cae en el periodo, en cualquier estado. El porcentaje es `canceladas / total · 100`, en total y por tipo de prueba (ordenado alfabéticamente).
5. **Redondeo:** porcentajes y días con dos decimales y `HALF_UP`, como en CU14 (D-039). Si el denominador es 0, el valor es `null`.

## Dependencias y limitaciones

- Depende de CU01 (sesión y rol), CU17 y CU22 (agendas y horarios), CU02/CU16 (citas), CU18 (lista de espera) y CU25 (auditoría).
- Se añade a `RepositorioCitas` y `RepositorioListaEspera` el método `listarTodas()`, con una implementación por defecto que lanza `UnsupportedOperationException`. Así no se rompe ninguna implementación existente.
- Las citas sin médico o de médicos sin horario no cuentan en la ocupación, aunque sí en las cancelaciones.
- Los datos están en memoria. En un periodo largo con muchos médicos, el cálculo de la ocupación recorre cada día de cada agenda; con el límite de 92 días el coste está acotado.

## Pruebas y trazabilidad

- El diseño de pruebas está en `docs/pruebas/CU19-diseno-pruebas.md` (casos CP-CU19-01 a 65).
- Clases: `CU19InformesOperativosParametrizadaTest` (servicio), `InformesOperativosHttpHandlerTest` (API), `ClienteInformesOperativosHttpTest` (cliente) e `InformesOperativosIntegracionTest` (cliente con el servidor real).
- Versión: el caso de uso pertenece a la IT9. No cambia las versiones de los módulos: lo hará el PR que cierre la IT9 (D-036).
