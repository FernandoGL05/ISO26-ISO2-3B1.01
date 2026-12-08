# CU20: Configuración del catálogo de tipos de prueba (`RF20`)

CU20 permite al administrador del sistema configurar el catálogo de tipos de prueba diagnóstica y sus atributos sobre la API HTTP/JSON existente, reutilizando la autenticación por sesión de CU01 (`AutenticadorSesion`) y registrando los accesos y operaciones en la auditoría de CU25 (`ServicioAuditoria`). Solo una sesión válida con rol `ADMINISTRADOR` puede operar sobre estos endpoints.

## Operaciones y endpoints

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/tipos-prueba` | Da de alta un tipo de prueba y devuelve `201 Created` con su identificador (`TP-*`). |
| `GET` | `/api/tipos-prueba` | Lista todos los tipos de prueba (acepta `?soloActivos=true\|false`). |
| `GET` | `/api/tipos-prueba/{id}` | Consulta un tipo de prueba existente (`200 OK` / `404`). |
| `PUT` | `/api/tipos-prueba/{id}` | Actualiza los atributos de un tipo de prueba manteniendo su estado (`200 OK` / `404` / `409`). |
| `POST` | `/api/tipos-prueba/{id}/estado` | Activa o desactiva un tipo de prueba mediante `{"activo":true\|false}` (`200 OK` / `404`). |

## Reglas de negocio y componentes reutilizados

- **Reutilización:** `PrioridadPrueba` (`URGENTE`, `PREFERENTE`, `ORDINARIA`), `AutenticadorSesion` (`CU01`) mediante `AutorizadorTiposPrueba`, `ServicioAuditoria` (`CU25`) y fábrica `AplicacionServidor`/`ServidorHTTP`.
- **Validaciones:** campos textuales obligatorios, `duracionEstimadaMinutos` en `[1, 1440]`, unicidad de nombre (insensible a mayúsculas/minúsculas) protegida mediante sincronización frente a peticiones concurrentes y regla clínica que exige `requiereConsentimientoInformado=true` cuando `requiereContraste=true`.
- **Versionado (guía del grupo):** incremento de los módulos `servidor` y `cliente` de `1.1.0` a `1.2.0`, manteniendo `0.1.0` en `pom.xml` raíz y `<parent>`.

## Limitaciones e integraciones pendientes

- Persistencia volátil en memoria (`RepositorioTiposPruebaMemoria`).
- El enlace directo con la prescripción diagnóstica (`CU08`) o citación (`CU16`) para validar tipos desde el catálogo queda pendiente de integrarse tras fusionar las ramas.
