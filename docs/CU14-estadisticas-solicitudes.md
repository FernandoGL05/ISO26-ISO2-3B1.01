# CU14: Consultar estadísticas de solicitudes (RF14)

## Contexto

CU14 permite al médico autenticado consultar estadísticas de sus solicitudes de pruebas diagnósticas. La operación es de solo lectura y no acepta filtros de fechas: trabaja con todo el histórico disponible.

- Actor: Médico con sesión válida y asociación clínica.
- Alcance: servidor y cliente HTTP.
- Ruta: `GET /api/estadisticas-solicitudes`.
- La identidad clínica se obtiene de la sesión; el cliente no envía `medicoId`.
- Auditoría: consulta registrada como `CONSULTAR_ESTADISTICAS_SOLICITUDES`.
- Trazabilidad de issues: los identificadores concretos de servidor y cliente están pendientes de proporcionar.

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
