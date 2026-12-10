# CU21: Configuración de protocolos clínicos y técnicos (`RF21`)

CU21 permite al administrador del sistema crear, consultar, versionar al editar y activar/desactivar protocolos clínicos y técnicos asociados a un tipo de prueba sobre la API HTTP/JSON existente, reutilizando la autenticación por sesión de CU01 (`AutenticadorSesion`) y la auditoría de CU25 (`ServicioAuditoria`). Solo una sesión válida con rol `ADMINISTRADOR` puede acceder a estos endpoints.

## Operaciones y endpoints

| Método | Ruta | Resultado |
| --- | --- | --- |
| `POST` | `/api/protocolos` | Da de alta un protocolo en versión `1` y devuelve `201 Created` (`PROT-*`). |
| `GET` | `/api/protocolos` | Lista todos los protocolos (acepta `?tipoPruebaId=...` para filtrar). |
| `GET` | `/api/protocolos/{id}` | Consulta un protocolo existente (`200 OK` / `404`). |
| `PUT` | `/api/protocolos/{id}` | Actualiza el protocolo incrementando su número de `version` (`200 OK` / `404` / `409`). |
| `POST` | `/api/protocolos/{id}/estado` | Activa o desactiva un protocolo mediante `{"activo":true\|false}` (`200 OK` / `404`). |

## Reglas de negocio y componentes reutilizados

- **Reutilización:** `AutenticadorSesion` (`CU01`) mediante `AutorizadorProtocolos`, catálogo real de `CU20` (`RepositorioTiposPruebaMemoria`), `ServicioAuditoria` (`CU25`) y fábrica `AplicacionServidor`/`ServidorHTTP`.
- **Validaciones:** campos textuales obligatorios, unicidad de `codigo` (insensible a mayúsculas/minúsculas) protegida con sincronización ante peticiones concurrentes, versionado `>= 1` y verificación de `tipoPruebaId` mediante `id -> repositorioTiposPrueba.buscarPorId(id).isPresent()`.
- **Versionado (D-027):** sin cambio en este PR (`servidor` y `cliente` se mantienen en `1.4.0` de `develop`, y `<parent>`/`pom.xml` en `0.2.0-SNAPSHOT`); el incremento a `1.5.0` corresponde al PR que cierre IT5 una vez integrados `CU10` y `CU21`.

## Limitaciones e integraciones pendientes

- Persistencia volátil en memoria (`RepositorioProtocolosMemoria`).
- `ServicioProtocolos` ya queda integrado en `AplicacionServidor` con `RepositorioTiposPruebaMemoria` (CU20); si el protocolo exige un tipo de prueba inexistente se devuelve `404 Not Found`.
