# CU24: Gestionar roles y permisos (`RF24`)

CU24 permite gestionar roles, asignarles permisos del catálogo del sistema y asignar un único rol a cada usuario. Las operaciones se autorizan mediante permisos: inicialmente el rol `ADMINISTRADOR` tiene los permisos de gestión y asignación, pero el sistema comprueba los permisos asignados, no un nombre de rol fijo. Decisión: D-024.

## Análisis

- **Actor principal:** usuario autenticado con el permiso requerido (`GESTIONAR_ROLES` o `ASIGNAR_ROL_A_USUARIO`); inicialmente, `ADMINISTRADOR`.
- **Precondición:** sesión válida de CU01 y permiso suficiente para la operación.
- **Postcondición de éxito:** se consultan o modifican los roles, o se asigna un rol a un usuario. Los cambios de permisos o asignación invalidan las sesiones afectadas; las operaciones se registran en la auditoría.
- **Trazabilidad:** issues [#84](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/issues/84) (servidor) y [#85](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/issues/85) (cliente), PR [#47](https://github.com/FernandoGL05/ISO26-ISO2-3B1.01/pull/47), release v0.1.0 y decisión D-024.

### Diagrama de actividades

```mermaid
flowchart TD
    inicio([Inicio]) --> elegir[Seleccionar operación]
    elegir --> operacion{Operación}
    operacion -->|Consultar, crear, modificar o eliminar| permisoGestion[Requerir GESTIONAR_ROLES]
    operacion -->|Asignar rol a usuario| permisoAsignar[Requerir ASIGNAR_ROL_A_USUARIO]
    permisoGestion --> sesion{¿Sesión válida?}
    permisoAsignar --> sesion
    sesion -->|No| auditarRechazo[Registrar rechazo de autenticación]
    auditarRechazo --> error401[Rechazar: 401]
    sesion -->|Sí| autorizado{¿Tiene el permiso requerido?}
    autorizado -->|No| auditarProhibido[Registrar rechazo por falta de permiso]
    auditarProhibido --> error403[Devolver 403]
    autorizado -->|Sí| ejecutar{Operación}

    ejecutar -->|Consultar roles| listar[Listar roles]
    listar --> auditarConsulta[Auditar y devolver la lista: 200]

    ejecutar -->|Crear rol| crearValidar{¿Datos válidos y nombre disponible?}
    crearValidar -->|No| error400crear[Rechazar: 400]
    crearValidar -->|Sí| crear[Guardar rol]
    crear --> auditarCrear[Auditar y devolver el rol: 201]

    ejecutar -->|Modificar rol| modificarValidar{¿Datos válidos?}
    modificarValidar -->|No| error400modificar[Rechazar: 400]
    modificarValidar -->|Sí| existeModificar{¿Existe el rol?}
    existeModificar -->|No| error404modificar[Rechazar: 404]
    existeModificar -->|Sí| modificarReglas{¿Nombre disponible y se conserva un gestor activo?}
    modificarReglas -->|No, nombre duplicado| error400nombre[Rechazar: 400]
    modificarReglas -->|No, último gestor| error409gestor[Rechazar: 409]
    modificarReglas -->|Sí| guardarCambios[Guardar cambios]
    guardarCambios --> cambioPermisos{¿Cambian los permisos?}
    cambioPermisos -->|Sí| invalidarRol[Invalidar sesiones de usuarios con ese rol]
    cambioPermisos -->|No| auditarModificar
    invalidarRol --> auditarModificar[Auditar y devolver el rol: 200]

    ejecutar -->|Eliminar rol| existeEliminar{¿Existe el rol?}
    existeEliminar -->|No| error404eliminar[Rechazar: 404]
    existeEliminar -->|Sí| asignado{¿Tiene usuarios asignados?}
    asignado -->|Sí| error409asignado[Rechazar: 409]
    asignado -->|No| eliminar[Eliminar rol]
    eliminar --> auditarEliminar[Auditar y responder: 204]

    ejecutar -->|Asignar rol a usuario| asignacionValida{¿Usuario y rol existen y la asignación es válida?}
    asignacionValida -->|No, datos inválidos| error400asignar[Rechazar: 400]
    asignacionValida -->|No, usuario o rol inexistente| error404asignar[Rechazar: 404]
    asignacionValida -->|No, último gestor activo| error409asignar[Rechazar: 409]
    asignacionValida -->|Sí| guardarAsignacion[Asignar rol al usuario]
    guardarAsignacion --> cambioRol{¿Cambió el rol?}
    cambioRol -->|Sí| invalidarUsuario[Invalidar sesión del usuario]
    cambioRol -->|No| auditarAsignar
    invalidarUsuario --> auditarAsignar[Auditar y responder: 200]
```

El diagrama resume las reglas principales del caso de uso. Los errores de contrato HTTP, como método no permitido o cuerpo demasiado grande, se especifican en la tabla de operaciones y errores.

### Diagrama de clases de análisis

```mermaid
classDiagram
    class Usuario {
        id
        activo
        rolConfiguradoId
    }
    class RolConfigurado {
        id
        nombre
        permisos
    }
    class Permiso {
        <<enumeration>>
        CONSULTAR_CITAS
        CONSULTAR_HISTORIAL
        PRESCRIBIR_PRUEBAS
        GESTIONAR_LISTA_ESPERA
        GESTIONAR_ROLES
        ASIGNAR_ROL_A_USUARIO
        CONSULTAR_AUDITORIA
    }
    Usuario "0..*" --> "1" RolConfigurado : tiene asignado
    RolConfigurado "0..*" --> "0..*" Permiso : concede
```

## Operaciones y endpoints

Todas las peticiones incluyen `Authorization: Bearer <token>`. Las operaciones de gestión requieren `GESTIONAR_ROLES`; asignar un rol requiere `ASIGNAR_ROL_A_USUARIO`.

| Método | Ruta | Resultado |
| --- | --- | --- |
| `GET` | `/api/roles` | Lista los roles (`200`). |
| `POST` | `/api/roles` | Crea un rol a partir de `nombre` y `permisos` (`201`). |
| `PUT` | `/api/roles/{id}` | Actualiza el nombre y los permisos del rol (`200`). |
| `DELETE` | `/api/roles/{id}` | Elimina el rol si no tiene usuarios asignados (`204`). |
| `POST` | `/api/usuarios/{usuarioId}/rol` | Asigna el `rolId` enviado en el cuerpo JSON (`200`). |

Errores principales: `400` para datos inválidos o nombre duplicado, `401` para sesión ausente o inválida, `403` por falta de permiso, `404` para rutas o recursos inexistentes, `409` para conflictos con las reglas de negocio, `413` para cuerpos superiores a 16 KiB y `405` para métodos no permitidos.

## Reglas de negocio

- Solo se pueden asignar permisos incluidos en el catálogo definido por el sistema.
- Cada usuario tiene un único rol.
- No se puede eliminar un rol mientras haya usuarios asignados a él.
- No se puede dejar el sistema sin ningún usuario activo con `GESTIONAR_ROLES`.
- Si cambian los permisos de un rol, se invalidan las sesiones de los usuarios que lo tienen asignado.
- Si cambia el rol de un usuario, se invalida su sesión anterior.
- Se registran en la auditoría las operaciones y los rechazos relevantes; no se guardan cuerpos de petición, contenido clínico, contraseñas ni tokens.

## Componentes

- **Servidor:** `RolesHttpHandler`, `ServicioGestionRoles`, `RepositorioRoles` y `RepositorioRolesMemoria`, junto con `ServicioAutorizacionPermisos`, `AutenticadorSesion` y los repositorios de usuarios y sesiones.
- **Cliente:** `MenuGestionRoles` y `ClienteRolesHttp`, integrados en `AplicacionCliente`.
- **Reutiliza:** autenticación y sesiones de CU01, autorización dinámica por permisos y auditoría de CU25 mediante `ServicioAuditoria`.

## Diseño

### Secuencia: consultar y gestionar roles

```mermaid
sequenceDiagram
    actor Usuario
    participant Menu as MenuGestionRoles
    participant Cliente as ClienteRolesHttp
    participant API as RolesHttpHandler
    participant Sesion as AutenticadorSesion
    participant Permisos as ServicioAutorizacionPermisos
    participant Servicio as ServicioGestionRoles
    participant Roles as RepositorioRoles
    participant Usuarios as RepositorioUsuarios
    participant Sesiones as RepositorioSesiones
    participant Auditoria as ServicioAuditoria

    Usuario->>Menu: Selecciona consulta o gestión
    Menu->>Cliente: listar / crear / actualizar / eliminar
    Cliente->>API: Petición HTTP con Bearer
    API->>Sesion: autenticar(token)
    alt Sesión inválida
        API->>Auditoria: registrar rechazo 401
        API-->>Cliente: 401
    else Sesión válida
        API->>Permisos: tienePermiso(usuarioId, GESTIONAR_ROLES)
        alt Sin permiso
            API->>Auditoria: registrar rechazo 403
            API-->>Cliente: 403
        else Permiso concedido
            API->>Servicio: ejecutar operación solicitada
            Servicio->>Roles: consultar / guardar / eliminar
            Roles-->>Servicio: resultado
            opt Cambian los permisos de un rol
                Servicio->>Usuarios: buscar usuarios con ese rol
                Servicio->>Sesiones: invalidar sesiones afectadas
            end
            Servicio-->>API: resultado
            API->>Auditoria: registrar operación
            API-->>Cliente: 200 / 201 / 204
        end
    end
    Cliente-->>Menu: código HTTP y respuesta
```

### Secuencia: asignar rol a usuario

```mermaid
sequenceDiagram
    actor Usuario
    participant Menu as MenuGestionRoles
    participant Cliente as ClienteRolesHttp
    participant API as RolesHttpHandler
    participant Sesion as AutenticadorSesion
    participant Permisos as ServicioAutorizacionPermisos
    participant Servicio as ServicioGestionRoles
    participant ReposUsuarios as RepositorioUsuarios
    participant ReposRoles as RepositorioRoles
    participant Sesiones as RepositorioSesiones
    participant Auditoria as ServicioAuditoria

    Usuario->>Menu: Indica usuarioId y rolId
    Menu->>Cliente: asignarRol(usuarioId, rolId)
    Cliente->>API: POST /api/usuarios/{usuarioId}/rol con Bearer
    API->>Sesion: autenticar(token)
    alt Sesión inválida
        API->>Auditoria: registrar rechazo 401
        API-->>Cliente: 401
    else Sesión válida
        API->>Permisos: tienePermiso(usuarioId, ASIGNAR_ROL_A_USUARIO)
        alt Sin permiso
            API->>Auditoria: registrar rechazo 403
            API-->>Cliente: 403
        else Permiso concedido
            API->>Servicio: asignarRolAUsuario(usuarioId, rolId)
            Servicio->>ReposUsuarios: buscar usuario
            Servicio->>ReposRoles: buscar rol
            Servicio->>ReposUsuarios: guardar usuario con el nuevo rol
            opt Cambió el rol
                Servicio->>Sesiones: invalidar sesiones del usuario
            end
            Servicio-->>API: resultado
            API->>Auditoria: registrar asignación
            API-->>Cliente: 200
        end
    end
    Cliente-->>Menu: código HTTP y respuesta
```

### Diagrama de clases de diseño

```mermaid
classDiagram
    class MenuGestionRoles
    class ClienteRolesHttp {
        listarRoles()
        crearRol(nombre, permisos)
        actualizarRol(id, nombre, permisos)
        eliminarRol(id)
        asignarRol(usuarioId, rolId)
    }
    class RolesHttpHandler
    class ServicioGestionRoles {
        crear(nombre, permisos)
        listar()
        actualizar(id, nombre, permisos)
        eliminar(id)
        asignarRolAUsuario(usuarioId, rolId)
    }
    class ServicioAutorizacionPermisos {
        tienePermiso(usuarioId, permiso)
    }
    class ServicioAuditoria {
        registrar()
    }
    class RepositorioRoles
    class RepositorioUsuarios
    class RepositorioSesiones
    class AutenticadorSesion

    MenuGestionRoles --> ClienteRolesHttp
    ClienteRolesHttp ..> RolesHttpHandler : HTTP/JSON
    RolesHttpHandler --> ServicioGestionRoles
    RolesHttpHandler --> ServicioAutorizacionPermisos
    RolesHttpHandler --> ServicioAuditoria
    RolesHttpHandler --> AutenticadorSesion
    ServicioGestionRoles --> RepositorioRoles
    ServicioGestionRoles --> RepositorioUsuarios
    ServicioGestionRoles --> RepositorioSesiones
    ServicioAutorizacionPermisos --> RepositorioRoles
    ServicioAutorizacionPermisos --> RepositorioUsuarios
```
## Pruebas

- Diseño y casos parametrizados: [CU24-diseno-pruebas.md](pruebas/CU24-diseno-pruebas.md).
- Servicio: `ServicioGestionRolesTest`.
- Pruebas parametrizadas de servicio: `ServicioGestionRolesParametrizadaTest`.
- API e integración: `RolesHttpHandlerIntegracionTest`.
- Cliente: `ClienteRolesHttpTest`.
- Extremo a extremo: `AplicacionServidorE2EIntegracionTest`.

## Limitaciones

- Los roles y sus asignaciones se conservan en memoria y se pierden al reiniciar el servidor.
- El catálogo de permisos está definido por el sistema; no se pueden crear permisos arbitrarios ni asignar varios roles a un usuario.
