# CU15: Gestión de pacientes

CU15 permite al personal de admisión dar de alta un paciente, consultar pacientes, modificar sus datos y darles de baja. Se implementa sobre la API HTTP/JSON existente y comparte la autenticación de CU01. Solo una sesión válida con rol `ADMISION` puede utilizar las operaciones.

## Análisis

- **Actor principal:** Admisión.
- **Precondición:** sesión válida de CU01 con rol `ADMISION`.
- **Postcondición de éxito:** el paciente queda creado, consultado, modificado o marcado como inactivo; las operaciones realizadas correctamente quedan auditadas.
- **Trazabilidad:** issues #58 y #83, PR #48, decisiones D-005 y D-006.

### Diagrama de actividades

```mermaid
flowchart TD
    A(["Inicio"]) --> B{"¿Hay parámetros de consulta?"}
    B -->|Sí| B1["Rechazar 400"]
    B -->|No| C{"¿Sesión válida?"}
    C -->|No| C1["Rechazar 401"]
    C -->|Sí| D{"¿Rol ADMISION?"}
    D -->|No| D1["Auditar rechazo por rol y devolver 403"]
    D -->|Sí| E{"¿Método permitido en la ruta?"}
    E -->|No| E1["Rechazar 405"]
    E -->|Sí| F{"Operación"}

    F -->|Alta| G["Leer cuerpo JSON y comprobar tamaño y campos"]
    G --> G1{"¿Cuerpo aceptado?"}
    G1 -->|No| G2["Rechazar 400, 413 o 415"]
    G1 -->|Sí| G3["Validar DNI, nombre, apellidos, nacimiento, teléfono, correo y dirección"]
    G3 --> G4{"¿Datos válidos?"}
    G4 -->|No| G5["Rechazar 400"]
    G4 -->|Sí| G6["Crear paciente activo y comprobar DNI único"]
    G6 --> G7{"¿DNI duplicado?"}
    G7 -->|Sí| G8["Rechazar 409"]
    G7 -->|No| G9["Auditar éxito y devolver 201"]

    F -->|Listar| H["Comprobar que no hay cuerpo"]
    H --> H1{"¿Cuerpo vacío?"}
    H1 -->|No| H2["Rechazar 400"]
    H1 -->|Sí| H3["Listar todos, también los inactivos"]
    H3 --> H4["Auditar éxito y devolver 200"]

    F -->|Consultar| I["Validar formato del identificador y ausencia de cuerpo"]
    I --> I1{"¿Identificador válido y cuerpo vacío?"}
    I1 -->|No| I2["Rechazar 404 o 400"]
    I1 -->|Sí| I3{"¿Paciente existente?"}
    I3 -->|No| I4["Rechazar 404"]
    I3 -->|Sí| I5["Devolver paciente, incluso si está inactivo"]
    I5 --> I6["Auditar éxito y devolver 200"]

    F -->|Modificar| J["Validar formato del identificador y leer cuerpo JSON"]
    J --> J1{"¿Identificador y cuerpo aceptados?"}
    J1 -->|No| J2["Rechazar 404, 400, 413 o 415"]
    J1 -->|Sí| J3["Validar id, DNI, nombre, apellidos, nacimiento, teléfono, correo y dirección"]
    J3 --> J4{"¿Datos válidos?"}
    J4 -->|No| J5["Rechazar 400"]
    J4 -->|Sí| J6{"¿Paciente existente?"}
    J6 -->|No| J7["Rechazar 404"]
    J6 -->|Sí| J8{"¿Paciente activo?"}
    J8 -->|No| J9["Rechazar 409"]
    J8 -->|Sí| J10{"¿DNI pertenece a otro paciente?"}
    J10 -->|Sí| J11["Rechazar 409"]
    J10 -->|No| J12["Actualizar paciente y auditar éxito"]
    J12 --> J13["Devolver 200"]

    F -->|Baja lógica| K["Validar formato del identificador y ausencia de cuerpo"]
    K --> K1{"¿Identificador válido y cuerpo vacío?"}
    K1 -->|No| K2["Rechazar 404 o 400"]
    K1 -->|Sí| K3{"¿Paciente existente?"}
    K3 -->|No| K4["Rechazar 404"]
    K3 -->|Sí| K5{"¿Paciente activo?"}
    K5 -->|No| K6["Rechazar 409"]
    K5 -->|Sí| K7["Marcar inactivo, auditar éxito y devolver 200"]

    B1 --> Z(["Fin"])
    C1 --> Z
    D1 --> Z
    E1 --> Z
    G2 --> Z
    G5 --> Z
    G8 --> Z
    G9 --> Z
    H2 --> Z
    H4 --> Z
    I2 --> Z
    I4 --> Z
    I6 --> Z
    J2 --> Z
    J5 --> Z
    J7 --> Z
    J9 --> Z
    J11 --> Z
    J13 --> Z
    K2 --> Z
    K4 --> Z
    K6 --> Z
    K7 --> Z
```

El servicio valida los datos en el orden mostrado: normaliza y valida el DNI, nombre, apellidos, fecha de nacimiento, teléfono, correo y dirección. Al modificar, comprueba primero el identificador. El handler audita las operaciones exitosas y los rechazos por rol; no audita los demás errores.

### Diagrama de clases de análisis

```mermaid
classDiagram
    direction LR
    class PacientesHttpHandler {
        <<boundary>>
        handle(exchange)
    }
    class ServicioGestionPacientes {
        <<control>>
        darDeAlta(datos)
        listar()
        consultar(id)
        modificar(id, datos)
        darDeBaja(id)
    }
    class DatosPaciente {
        <<record>>
        dni
        nombre
        apellidos
        fechaNacimiento
        telefono
        correo
        direccion
    }
    class Paciente {
        <<entity>>
        id
        dni
        nombre
        apellidos
        fechaNacimiento
        telefono
        correo
        direccion
        activo
        conActivo(nuevoEstado)
    }
    class RepositorioPacientes {
        <<interface>>
        buscarPorId(id)
        listar()
        crear(paciente)
        actualizar(paciente)
        darDeBaja(id)
    }
    class AutenticadorSesion {
        <<boundary>>
        autenticar(cabeceraAutorizacion)
    }
    class ServicioAuditoria {
        <<service>>
        registrar(...)
    }
    PacientesHttpHandler --> AutenticadorSesion : autentica
    PacientesHttpHandler --> ServicioGestionPacientes
    PacientesHttpHandler --> ServicioAuditoria : audita éxitos y rechazos por rol
    ServicioGestionPacientes ..> DatosPaciente : valida
    ServicioGestionPacientes --> RepositorioPacientes
    ServicioGestionPacientes ..> Paciente : crea o modifica
    RepositorioPacientes ..> Paciente
```

## Endpoints

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/pacientes` | Da de alta y devuelve `201 Created` con el registro y su identificador. |
| `GET` | `/api/pacientes` | Devuelve todos los registros, incluidos los dados de baja. |
| `GET` | `/api/pacientes/{id}` | Consulta un registro existente. |
| `PUT` | `/api/pacientes/{id}` | Sustituye sus datos editables. |
| `DELETE` | `/api/pacientes/{id}` | Da de baja lógicamente el registro; devuelve `activo: false`. |

Todas las peticiones incluyen `Authorization: Bearer <token>`. Las altas y modificaciones reciben JSON con `dni`, `nombre`, `apellidos` y `fechaNacimiento` obligatorios; `telefono`, `correo` y `direccion` son opcionales. La fecha usa el formato ISO `YYYY-MM-DD`.

Los DNIs y NIEs se normalizan a mayúsculas y se valida su letra de control. También se validan fecha de nacimiento no futura, longitudes, formato de correo y teléfono y unicidad de DNI. La baja conserva el registro y el DNI para mantener su trazabilidad; no elimina una cuenta de autenticación ni permite modificar o dar de baja dos veces un registro ya inactivo.

Respuestas de error principales: `400` para datos inválidos, `401` para sesión ausente o inválida, `403` para un rol distinto de admisión, `404` para un paciente inexistente, `409` para DNI duplicado o conflicto de estado, `413` para cuerpos superiores a 16 KiB y `415` para un tipo de contenido distinto de JSON.

## Concurrencia y persistencia

El repositorio en memoria sincroniza las operaciones de alta, modificación y baja junto con el índice de DNI, evitando duplicados bajo peticiones concurrentes. Los datos se conservan solo durante la vida del servidor. Las pruebas cubren la carrera por el mismo DNI, validaciones y el recorrido cliente-servidor con sesión real de admisión.

## Diseño

### Secuencia: dar de alta un paciente

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteGestionPacientesHttp
    participant H as PacientesHttpHandler
    participant Z as AutenticadorSesion
    participant S as ServicioGestionPacientes
    participant R as RepositorioPacientesMemoria
    participant U as ServicioAuditoria
    A->>C: darDeAlta(datos)
    C->>H: POST /api/pacientes con Bearer y JSON
    H->>H: Comprobar parámetros de consulta
    alt Hay parámetros de consulta
        H-->>C: 400
    else Sin parámetros de consulta
        H->>Z: autenticar(cabeceraAutorizacion)
        Z-->>H: IdentidadAutenticada o vacío
        alt Sesión ausente o inválida
            H-->>C: 401
        else Rol distinto de ADMISION
            H->>U: registrar(rechazo por rol)
            H-->>C: 403
        else Rol ADMISION
            H->>H: Comprobar método, Content-Type y tamaño
            alt Cuerpo o petición no válida
                H-->>C: 400, 413 o 415
            else Petición válida
                H->>H: Parsear campos y fechaNacimiento
                alt Campos no admitidos, obligatorios ausentes o fecha inválida
                    H-->>C: 400
                else Datos parseados
                    H->>S: darDeAlta(datos)
                    S->>S: Validar DNI, nombre, apellidos, nacimiento, teléfono, correo y dirección
                    alt Datos inválidos
                        S-->>H: IllegalArgumentException
                        H-->>C: 400
                    else Datos válidos
                        S->>S: Crear id PAC y paciente activo
                        S->>R: crear(paciente)
                        alt DNI duplicado
                            R-->>S: IllegalStateException
                            S-->>H: IllegalStateException
                            H-->>C: 409
                        else DNI disponible
                            R-->>S: Paciente creado
                            S-->>H: Paciente
                            H->>U: registrar éxito DAR_DE_ALTA_PACIENTE
                            H-->>C: 201 JSON y Location
                        end
                    end
                end
            end
        end
    end
    C-->>A: ResultadoHttp
```

### Secuencia: modificar un paciente

```mermaid
sequenceDiagram
    actor A as Admisión
    participant C as ClienteGestionPacientesHttp
    participant H as PacientesHttpHandler
    participant Z as AutenticadorSesion
    participant S as ServicioGestionPacientes
    participant R as RepositorioPacientesMemoria
    participant U as ServicioAuditoria
    A->>C: modificar(id, datos)
    C->>H: PUT /api/pacientes/{id} con Bearer y JSON
    H->>H: Comprobar parámetros de consulta
    alt Hay parámetros de consulta
        H-->>C: 400
    else Sin parámetros de consulta
        H->>Z: autenticar(cabeceraAutorizacion)
        Z-->>H: IdentidadAutenticada o vacío
        alt Sesión ausente o inválida
            H-->>C: 401
        else Rol distinto de ADMISION
            H->>U: registrar(rechazo por rol)
            H-->>C: 403
        else Rol ADMISION
            H->>H: Comprobar método e identificador
            alt Identificador mal formado
                H-->>C: 404
            else Identificador válido
                H->>H: Comprobar Content-Type, tamaño, campos y fecha
                alt Cuerpo o datos no válidos
                    H-->>C: 400, 413 o 415
                else Datos parseados
                    H->>S: modificar(id, datos)
                    S->>S: Comprobar id antes de validar los datos
                    S->>S: Validar DNI, nombre, apellidos, nacimiento, teléfono, correo y dirección
                    alt id o datos inválidos
                        S-->>H: IllegalArgumentException
                        H-->>C: 400
                    else Datos válidos
                        S->>R: actualizar(paciente)
                        R->>R: Buscar paciente por id
                        alt Paciente inexistente
                            R-->>S: NoSuchElementException
                            S-->>H: NoSuchElementException
                            H-->>C: 404
                        else Paciente inactivo
                            R-->>S: IllegalStateException
                            S-->>H: IllegalStateException
                            H-->>C: 409
                        else DNI duplicado
                            R-->>S: IllegalStateException
                            S-->>H: IllegalStateException
                            H-->>C: 409
                        else Paciente activo y DNI disponible
                            R->>R: Actualizar índice si cambia DNI y guardar activo
                            R-->>S: Paciente actualizado
                            S-->>H: Paciente
                            H->>U: registrar éxito MODIFICAR_PACIENTE
                            H-->>C: 200 JSON del paciente
                        end
                    end
                end
            end
        end
    end
    C-->>A: ResultadoHttp
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    direction TB
    class ClienteGestionPacientesHttp {
        +darDeAlta(datos) ResultadoHttp
        +consultarTodos() ResultadoHttp
        +consultar(id) ResultadoHttp
        +modificar(id, datos) ResultadoHttp
        +darDeBaja(id) ResultadoHttp
        +close()
    }
    class ResultadoHttp {
        <<record>>
        +codigoHttp int
        +cuerpoJson String
        +esExito() boolean
    }
    class PacientesHttpHandler {
        +registrarEn(servidor, servicio, autenticadorSesion, auditoria)$
        +handle(exchange)
    }
    class AutenticadorSesion {
        +autenticar(cabeceraAutorizacion) Optional~IdentidadAutenticada~
    }
    class IdentidadAutenticada {
        <<record>>
        +usuarioId String
        +rol Rol
    }
    class ServicioAuditoria {
        +registrar(usuarioId, username, exito, motivo, origen, operacion, tipoRecurso, recursoId)
    }
    class ServicioGestionPacientes {
        -reloj Clock
        +darDeAlta(datos) Paciente
        +listar() List~Paciente~
        +consultar(id) Paciente
        +modificar(id, datos) Paciente
        +darDeBaja(id) Paciente
    }
    class DatosPaciente {
        <<record>>
        +dni String
        +nombre String
        +apellidos String
        +fechaNacimiento LocalDate
        +telefono String
        +correo String
        +direccion String
    }
    class RepositorioPacientes {
        <<interface>>
        +buscarPorId(id) Optional~Paciente~
        +listar() List~Paciente~
        +crear(paciente) Paciente
        +actualizar(paciente) Paciente
        +darDeBaja(id) Paciente
    }
    class RepositorioPacientesMemoria {
        -pacientesPorId Map
        -idPorDni Map
    }
    class Paciente {
        <<record>>
        +id String
        +dni String
        +nombre String
        +apellidos String
        +fechaNacimiento LocalDate
        +telefono String
        +correo String
        +direccion String
        +activo boolean
        +conActivo(nuevoEstado) Paciente
    }
    class Rol {
        <<enumeration>>
        PACIENTE
        MEDICO
        ADMISION
        ADMINISTRADOR
    }
    ClienteGestionPacientesHttp ..> PacientesHttpHandler : HTTP y JSON
    ClienteGestionPacientesHttp ..> ResultadoHttp : devuelve
    PacientesHttpHandler --> AutenticadorSesion : autentica
    PacientesHttpHandler --> ServicioGestionPacientes
    PacientesHttpHandler --> ServicioAuditoria : registra éxitos y rechazos por rol
    AutenticadorSesion ..> IdentidadAutenticada : devuelve
    IdentidadAutenticada --> Rol
    ServicioGestionPacientes ..> DatosPaciente : valida
    ServicioGestionPacientes --> RepositorioPacientes
    ServicioGestionPacientes ..> Paciente : crea o modifica
    RepositorioPacientesMemoria ..|> RepositorioPacientes
    RepositorioPacientes ..> Paciente
```
