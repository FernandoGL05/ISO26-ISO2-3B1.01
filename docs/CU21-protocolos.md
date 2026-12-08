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

- **Reutilización:** `AutenticadorSesion` (`CU01`) mediante `AutorizadorProtocolos`, `ServicioAuditoria` (`CU25`) y fábrica `AplicacionServidor`/`ServidorHTTP`.
- **Validaciones:** campos textuales obligatorios, unicidad de `codigo` (insensible a mayúsculas/minúsculas) protegida con sincronización ante peticiones concurrentes, versionado `>= 1` y verificación de `tipoPruebaId` mediante predicado inyectable `existeTipoPrueba`.
- **Versionado (guía del grupo):** incremento de los módulos `servidor` y `cliente` de `1.2.0` a `1.3.0`, manteniendo `0.1.0` en `pom.xml` raíz y `<parent>`.

## Limitaciones e integraciones pendientes

- Persistencia volátil en memoria (`RepositorioProtocolosMemoria`).
- En `AplicacionServidor`, el predicado por defecto valida que `tipoPruebaId` no esté vacío; al fusionar `CU20` en `develop`, basta inyectar `id -> repositorioTiposPrueba.buscarPorId(id).isPresent()` para enlazar ambos repositorios.
