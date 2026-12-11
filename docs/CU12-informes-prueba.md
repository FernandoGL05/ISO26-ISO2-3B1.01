# CU12: Gestionar informes de pruebas

## 1. Contexto y análisis

CU12 permite al médico asignado a una cita realizada crear el informe de la prueba resultante (hallazgos y conclusión) y adjuntarle, opcionalmente, una imagen PNG o JPEG. El paciente propietario consulta sus informes y el médico autor consulta los que ha creado.

- Actores: médico (crea, adjunta imagen y consulta los propios) y paciente (consulta los suyos).
- Precondición: sesión válida de CU01 y asociación clínica. Para crear un informe, la prueba debe haberse registrado en CU13 sobre una cita `REALIZADA` asignada al médico.
- Postcondición de éxito: informe almacenado con identificador, prueba, paciente, médico autor, hallazgos, conclusión y fecha de creación; imagen opcional asociada una única vez.
- Trazabilidad: rama `feature/cu12-informes-prueba`; renumeración de CU11 a CU12 según D-034. Flujo integrado CU13 → CU12. Documentación retrospectiva sobre la base de `develop`.

### Diagrama de actividades (análisis)

```mermaid
flowchart TD
    A([Inicio]) --> B[Seleccionar operación sobre informes]
    B --> C{Sesión válida?}
    C -- No --> D[Rechazar acceso: 401]
    C -- Sí --> E{Operación}
    E -- Crear --> F{Médico asociado?}
    F -- No --> G[Rechazar: 403 y auditar]
    F -- Sí --> H[Introducir prueba, hallazgos y conclusión]
    H --> I{Datos válidos?}
    I -- No --> J[Rechazar: 400]
    I -- Sí --> K{Prueba existente?}
    K -- No --> L[Devolver 404]
    K -- Sí --> M{Cita REALIZADA, asignada al médico y coherente?}
    M -- No --> G
    M -- Sí --> N[Crear informe y auditar]
    N --> O[Devolver 201]
    E -- Listar --> P{Rol paciente o médico asociado?}
    P -- No --> G
    P -- Sí --> Q[Recuperar informes propios ordenados por fecha]
    Q --> R[Auditar y devolver 200]
    E -- Detalle o imagen --> S{Paciente propietario o médico autor?}
    S -- No --> T[Auditar rechazo y devolver 404]
    S -- Sí --> U[Auditar y devolver 200]
    E -- Adjuntar imagen --> V{Médico autor e imagen PNG/JPEG válida?}
    V -- Datos inválidos --> J
    V -- No es autor --> T
    V -- Sí --> W{Informe sin imagen previa?}
    W -- No --> X[Devolver 409]
    W -- Sí --> Y[Guardar imagen, auditar y devolver 200]
    D --> Z([Fin])
    G --> Z
    J --> Z
    L --> Z
    O --> Z
    R --> Z
    T --> Z
    U --> Z
    X --> Z
    Y --> Z
```

El flujo representa las decisiones funcionales principales de CU12; no enumera todos los errores técnicos HTTP. Un informe no se modifica después de crearse, salvo para añadir la imagen una única vez.

### Diagrama de clases de análisis

Modelo conceptual de CU12 con clases de frontera, control y entidad. Representa las responsabilidades funcionales y las relaciones del dominio, sin imponer clases Java, HTTP ni mecanismos de persistencia.

```mermaid
classDiagram
    direction TB
    class InterfazInformes {
        <<boundary>>
        introducirInforme()
        adjuntarImagen()
        solicitarListado()
        solicitarDetalle()
        mostrarResultado()
    }
    class GestionInformes {
        <<control>>
        crearInforme()
        adjuntarImagen()
        consultarInformesPaciente()
        consultarInformesMedico()
        consultarDetalle()
        comprobarAutorizacion()
    }
    class Medico {
        <<entity>>
        identificador
    }
    class Paciente {
        <<entity>>
        identificador
    }
    class Cita {
        <<entity>>
        identificador
        tipoPrueba
        estado
    }
    class PruebaRealizada {
        <<entity>>
        identificador
        tipoPrueba
        fechaHoraRealizacion
    }
    class InformePrueba {
        <<entity>>
        identificador
        hallazgos
        conclusion
        fechaCreacion
        tipoImagen
        imagen
    }
    InterfazInformes --> GestionInformes : solicita operaciones
    GestionInformes ..> Medico : comprueba autoría
    GestionInformes ..> Paciente : comprueba propiedad
    GestionInformes ..> Cita : verifica asignación
    GestionInformes ..> PruebaRealizada : consulta
    GestionInformes ..> InformePrueba : crea y consulta
    Cita "1" -- "0..1" PruebaRealizada : origina
    PruebaRealizada "1" -- "0..*" InformePrueba : documentada en
    Medico "1" -- "0..*" InformePrueba : redacta
    Paciente "1" -- "0..*" InformePrueba : destinatario
```

Cada informe corresponde a una única prueba realizada, a su paciente y al médico autor. La imagen es opcional y se adjunta como máximo una vez. La identidad clínica procede de CU01, la prueba de CU13 y la auditoría se apoya en CU25. Las clases de frontera y control son abstracciones de análisis, no nuevas clases que deban implementarse.

## 2. Operaciones y contrato HTTP

Todas las operaciones exigen una sesión válida mediante `Authorization: Bearer <token>`. La identidad clínica procede de la sesión, no del JSON enviado.

| Método | Ruta | Actor | Resultado |
| --- | --- | --- | --- |
| POST | `/api/informes-prueba` | Médico | Crea un informe: 201 |
| GET | `/api/informes-prueba` | Paciente | Lista los informes del paciente: 200 |
| GET | `/api/informes-prueba/medico` | Médico | Lista los informes creados por el médico: 200 |
| GET | `/api/informes-prueba/{id}` | Paciente propietario o médico autor | Detalle: 200 |
| POST | `/api/informes-prueba/{id}/imagen` | Médico autor | Adjunta una imagen: 200 |
| GET | `/api/informes-prueba/{id}/imagen` | Paciente propietario o médico autor | Descarga la imagen binaria: 200 |

La creación recibe exactamente `pruebaId`, `hallazgos` y `conclusion`. La imagen se envía como `tipoImagen` (`image/png` o `image/jpeg`) e `imagenBase64`. El cuerpo no puede superar 7 MiB y la imagen decodificada, 5 MiB. No se admiten parámetros de consulta.

Errores principales: 400 `SOLICITUD_INVALIDA`; 401 `NO_AUTENTICADO`; 403 `PROHIBIDO`; 404 `NO_ENCONTRADO`; 405 `METODO_NO_PERMITIDO`; 409 `CONFLICTO` si el informe ya tiene imagen; 500 `ERROR_INTERNO`.

## 3. Reglas de negocio

- `pruebaId`, `hallazgos` y `conclusion` son obligatorios y no pueden estar vacíos ni contener solo espacios.
- Solo puede crear el informe el médico asignado a la cita de la prueba; la cita debe estar `REALIZADA` y coincidir en paciente y tipo de prueba. En otro caso se devuelve 403.
- El identificador y la fecha de creación se generan en el servidor.
- Los listados se ordenan por fecha de creación descendente.
- El detalle y la imagen inexistentes o ajenos producen 404 para no revelar información de otros pacientes o médicos.
- Solo el médico autor adjunta la imagen; debe ser PNG o JPEG válida por su firma binaria, de 1 byte a 5 MiB, y solo puede adjuntarse una vez.
- Las operaciones exitosas y los rechazos de autorización quedan registrados en CU25, sin incluir el contenido clínico ni el token.

## 4. Diseño: secuencias de las operaciones principales

### 4.1. Secuencia de creación de informe

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteInformesPruebaHttp
    participant H as InformesPruebaHttpHandler
    participant A as AutorizadorInformesPruebaPorSesion
    participant S as ServicioInformesPrueba
    participant RP as RepositorioHistorialPruebas
    participant RC as RepositorioCitas
    participant RI as RepositorioInformesPrueba
    participant U as ServicioAuditoria
    M->>C: crearInforme(pruebaId, hallazgos, conclusion)
    C->>H: POST /api/informes-prueba + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Sin rol médico o sin asociación
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>H: Validar y deserializar JSON
        alt Datos HTTP inválidos
            H-->>C: 400 SOLICITUD_INVALIDA
        else JSON válido
            H->>S: crear(medicoId, pruebaId, hallazgos, conclusion)
            S->>RP: buscarPorId(pruebaId)
            alt Prueba inexistente
                S-->>H: NoSuchElementException
                H-->>C: 404 NO_ENCONTRADO
            else Prueba encontrada
                S->>RC: buscarPorId(citaId)
                RC-->>S: Cita opcional
                alt Cita ausente, no REALIZADA, de otro médico o incoherente
                    S-->>H: InformePruebaNoPermitidoException
                    H-->>C: 403 PROHIBIDO
                else Médico asignado
                    S->>S: Crear InformePrueba con id y fecha
                    S->>RI: guardar(informe)
                    S-->>H: Informe creado
                    H->>U: registrar creación exitosa
                    H-->>C: 201 JSON del informe
                end
            end
        end
    end
    C-->>M: ResultadoHttp
```

`JsonInformesPrueba` realiza la conversión JSON. El autorizador reutiliza la autenticación de CU01 y la asociación de identidades clínicas para obtener el rol paciente o médico de la sesión.

### 4.2. Secuencia de consulta de listados

```mermaid
sequenceDiagram
    actor X as Paciente o Médico
    participant C as ClienteInformesPruebaHttp
    participant H as InformesPruebaHttpHandler
    participant A as AutorizadorInformesPruebaPorSesion
    participant S as ServicioInformesPrueba
    participant RI as RepositorioInformesPrueba
    participant U as ServicioAuditoria
    X->>C: consultarInformesPaciente() / consultarInformesMedico()
    C->>H: GET /api/informes-prueba[/medico] + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Rol no adecuado a la ruta
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Paciente en /api/informes-prueba
        H->>S: consultarPorPaciente(pacienteId)
        S->>RI: buscarPorPacienteId(pacienteId)
        RI-->>S: Informes del paciente
        S->>S: Ordenar por fecha descendente
        S-->>H: Lista ordenada
        H->>U: registrar consulta
        H-->>C: 200 JSON de informes
    else Médico en /api/informes-prueba/medico
        H->>S: consultarPorMedico(medicoId)
        S->>RI: buscarPorMedicoId(medicoId)
        RI-->>S: Informes del médico
        S->>S: Ordenar por fecha descendente
        S-->>H: Lista ordenada
        H->>U: registrar consulta
        H-->>C: 200 JSON de informes
    end
    C-->>X: ResultadoHttp
```

Si no existen informes, el resultado correcto es una lista vacía con código 200.

### 4.3. Secuencia de consulta de detalle

```mermaid
sequenceDiagram
    actor X as Paciente o Médico
    participant C as ClienteInformesPruebaHttp
    participant H as InformesPruebaHttpHandler
    participant A as AutorizadorInformesPruebaPorSesion
    participant S as ServicioInformesPrueba
    participant RI as RepositorioInformesPrueba
    participant U as ServicioAuditoria
    X->>C: consultarInforme(id)
    C->>H: GET /api/informes-prueba/{id} + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Sin rol paciente ni médico asociado
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Identidad clínica válida
        H->>S: consultar(id, pacienteId, medicoId)
        S->>RI: buscarPorId(id)
        RI-->>S: Informe opcional
        S->>S: Comprobar paciente propietario o médico autor
        alt Informe inexistente o ajeno
            S-->>H: NoSuchElementException
            H->>U: registrar rechazo
            H-->>C: 404 NO_ENCONTRADO
        else Informe accesible
            S-->>H: Informe
            H->>U: registrar consulta exitosa
            H-->>C: 200 JSON del informe
        end
    end
    C-->>X: ResultadoHttp
```

La descarga de la imagen (`GET /api/informes-prueba/{id}/imagen`) sigue la misma secuencia y devuelve el contenido binario con su `Content-Type`; un informe sin imagen produce 404.

### 4.4. Secuencia de adjuntar imagen

```mermaid
sequenceDiagram
    actor M as Médico
    participant C as ClienteInformesPruebaHttp
    participant H as InformesPruebaHttpHandler
    participant A as AutorizadorInformesPruebaPorSesion
    participant S as ServicioInformesPrueba
    participant RI as RepositorioInformesPrueba
    participant U as ServicioAuditoria
    M->>C: adjuntarImagen(id, tipoImagen, bytes)
    C->>H: POST /api/informes-prueba/{id}/imagen + Bearer
    H->>A: autenticar(cabecera)
    A-->>H: Identidad de sesión
    alt Sesión inválida o ausente
        H-->>C: 401 NO_AUTENTICADO
    else Sin rol médico o sin asociación
        H->>U: registrar rechazo
        H-->>C: 403 PROHIBIDO
    else Médico autorizado
        H->>S: adjuntarImagen(medicoId, id, tipoImagen, base64)
        S->>S: Decodificar Base64 y validar tamaño y firma PNG/JPEG
        alt Imagen inválida
            S-->>H: IllegalArgumentException
            H-->>C: 400 SOLICITUD_INVALIDA
        else Imagen válida
            S->>RI: buscarPorId(id)
            alt Informe inexistente o de otro médico
                S-->>H: NoSuchElementException
                H->>U: registrar rechazo
                H-->>C: 404 NO_ENCONTRADO
            else Médico autor
                S->>RI: adjuntarImagen(id, tipoImagen, bytes)
                alt Ya tenía imagen
                    RI-->>S: IllegalStateException
                    S-->>H: excepción
                    H-->>C: 409 CONFLICTO
                else Imagen guardada
                    S-->>H: Correcto
                    H->>U: registrar adjunto exitoso
                    H-->>C: 200 JSON del informe
                end
            end
        end
    end
    C-->>M: ResultadoHttp
```

Las secuencias muestran el flujo principal y los rechazos de acceso, no todos los errores técnicos o las validaciones locales del cliente.

## 5. Diseño: clases y dependencias

```mermaid
classDiagram
    direction TB
    class ClienteInformesPruebaHttp {
        +crearInforme(pruebaId, hallazgos, conclusion) ResultadoHttp
        +consultarInformesPaciente() ResultadoHttp
        +consultarInformesMedico() ResultadoHttp
        +consultarInforme(id) ResultadoHttp
        +adjuntarImagen(id, tipoImagen, imagen) ResultadoHttp
        +consultarImagen(id) ImagenHttp
    }
    class InformesPruebaHttpHandler {
        +handle(intercambio)
    }
    class JsonInformesPrueba
    class AutorizadorInformesPrueba {
        <<interface>>
        +autenticar(cabecera) Optional~Identidad~
    }
    class AutorizadorInformesPruebaPorSesion
    class AutenticadorSesion
    class AsociacionIdentidadesClinicas
    class ServicioAuditoria
    class ServicioInformesPrueba {
        +crear(medicoId, pruebaId, hallazgos, conclusion) InformePrueba
        +consultarPorPaciente(pacienteId) List
        +consultarPorMedico(medicoId) List
        +consultar(informeId, pacienteId, medicoId) InformePrueba
        +adjuntarImagen(medicoId, informeId, tipoImagen, imagenBase64)
    }
    class InformePruebaNoPermitidoException
    class RepositorioInformesPrueba {
        <<interface>>
        +guardar(informe)
        +buscarPorId(id) Optional
        +buscarPorPacienteId(pacienteId) List
        +buscarPorMedicoId(medicoId) List
        +adjuntarImagen(informeId, tipoImagen, imagen)
    }
    class RepositorioInformesPruebaMemoria
    class RepositorioHistorialPruebas {
        <<interface>>
        +buscarPorId(id) Optional
    }
    class RepositorioCitas {
        <<interface>>
        +buscarPorId(id) Optional
    }
    class InformePrueba {
        -String id
        -String pruebaId
        -String pacienteId
        -String medicoId
        -String hallazgos
        -String conclusion
        -LocalDateTime fechaCreacion
        -String tipoImagen
        -byte[] imagen
        +conImagen(tipo, bytes) InformePrueba
    }
    class PruebaRealizada {
        -String id
        -String pacienteId
        -String tipoPrueba
        -LocalDateTime fechaHoraRealizacion
        -String citaId
    }
    class Cita
    ClienteInformesPruebaHttp ..> InformesPruebaHttpHandler : HTTP JSON
    InformesPruebaHttpHandler ..> JsonInformesPrueba : serializa y parsea
    InformesPruebaHttpHandler --> AutorizadorInformesPrueba
    AutorizadorInformesPruebaPorSesion ..|> AutorizadorInformesPrueba
    AutorizadorInformesPruebaPorSesion --> AutenticadorSesion
    AutorizadorInformesPruebaPorSesion --> AsociacionIdentidadesClinicas
    InformesPruebaHttpHandler --> ServicioAuditoria
    InformesPruebaHttpHandler --> ServicioInformesPrueba
    ServicioInformesPrueba --> RepositorioInformesPrueba
    ServicioInformesPrueba --> RepositorioHistorialPruebas
    ServicioInformesPrueba --> RepositorioCitas
    ServicioInformesPrueba ..> InformePruebaNoPermitidoException : lanza
    RepositorioInformesPruebaMemoria ..|> RepositorioInformesPrueba
    RepositorioInformesPruebaMemoria --> InformePrueba : almacena
    ServicioInformesPrueba ..> InformePrueba : crea y consulta
    ServicioInformesPrueba ..> PruebaRealizada : consulta
    ServicioInformesPrueba ..> Cita : verifica
    InformePrueba --> PruebaRealizada : pruebaId
```

Vista simplificada de clases: se omiten métodos auxiliares, constructores, el reloj inyectable y clases internas. La relación cliente-servidor es una dependencia de comunicación HTTP, no una dependencia Java directa entre clases.

## 6. Dependencias y limitaciones

| Caso de uso | Relación |
| --- | --- |
| CU01 | Reutiliza autenticación y sesión. |
| CU13 | Proporciona la prueba realizada y deja la cita en `REALIZADA`. |
| CU04 | Comparte el historial de pruebas. |
| CU25 | Auditoría de operaciones y rechazos de autorización. |

La persistencia es en memoria, incluidas las imágenes. No se permite editar ni eliminar informes. No se impide crear varios informes para la misma prueba.

## 7. Pruebas y trazabilidad

- Pruebas existentes: `ServicioInformesPruebaTest`, `InformesPruebaHttpHandlerTest` y `AutenticacionInformesRealizacionIntegracionTest` en el servidor; pruebas de `ClienteInformesPruebaHttp` en el cliente.
- Diseño de pruebas: [CU12-diseno-pruebas.md](pruebas/CU12-diseno-pruebas.md).

Los diagramas son documentación retrospectiva del código existente. Deben revisarse junto con la ficha de requisitos de la Wiki antes de considerar cerradas las disciplinas de análisis y diseño.
