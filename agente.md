# Plantilla de prompt para implementar un caso de uso

Completa los campos entre corchetes y envía este documento a la IA junto con el requisito y el código actual relacionado.

Esta plantilla generaliza el prompt de IA recogido en D-013 de DECISIONS.md. No convierte las reglas específicas de la lista de espera en requisitos de otros casos de uso.

## Datos del caso de uso

- Caso de uso: [CU y nombre].
- Requisito funcional: [RF y descripción completa].
- Actor o actores autorizados: [actores y permisos].
- Objetivo: [resultado que debe obtener el usuario].
- Alcance: [cliente, servidor o ambos].
- Operaciones requeridas: [operaciones del caso de uso].
- Reglas de negocio: [reglas, restricciones y estados permitidos].
- Dependencias: [casos de uso y componentes con los que debe integrarse].
- Criterios de aceptación: [resultados observables necesarios para considerar correcto el incremento].
- Código y contratos disponibles: [archivos actuales, interfaces y rutas relacionadas].

## Instrucciones para la IA

Implementa el caso de uso indicado en Java 21, siguiendo la arquitectura cliente-servidor existente. Entrega un incremento funcional integrado con el proyecto y respaldado por pruebas.

### 1. Revisar el contexto

Lee el requisito, las reglas y el código relacionado antes de proponer cambios. Identifica qué componentes pueden reutilizarse y qué conexiones necesita el nuevo caso de uso.

No inventes requisitos, clases existentes ni contratos. Si falta información imprescindible, solicita el dato concreto. Distingue los requisitos proporcionados de las suposiciones que propongas.

### 2. Respetar la arquitectura

Conserva la organización y las convenciones del proyecto. Sitúa cada responsabilidad en la capa y el módulo correspondientes.

Si el caso afecta a cliente y servidor, implementa sus partes y define un contrato de comunicación coherente: operaciones, rutas, métodos HTTP, campos, tipos, respuestas y errores.

Reutiliza los servicios, entidades y repositorios existentes cuando corresponda. Evita crear componentes aislados que dupliquen datos o funcionalidades ya disponibles.

### 3. Reutilizar la autenticación común

Conecta las operaciones protegidas con el sistema de sesiones existente. Comprueba los roles y, cuando proceda, la relación del usuario con los datos solicitados.

No consideres resuelta la integración por utilizar únicamente tokens simulados en las pruebas.

### 4. Aplicar las reglas del caso de uso

Implementa las operaciones y validaciones indicadas en esta plantilla. Comprueba los datos obligatorios, formatos, límites y transiciones de estado aplicables.

No reutilices automáticamente reglas específicas de otro caso. Por ejemplo, las prioridades, la antigüedad y los solapamientos solo deben incluirse cuando el requisito del nuevo caso lo necesite.

Cuando varias peticiones puedan modificar los mismos datos, protege las operaciones que deban realizarse conjuntamente. Comprueba los conflictos y el comportamiento ante fallos, evitando dejar cambios parciales.

### 5. Integrar el incremento

Conecta las nuevas operaciones con la aplicación y los componentes compartidos. Si existe cliente HTTP, comprueba que pueda utilizar las rutas realmente registradas en el servidor.

Mantén la compatibilidad con los casos de uso existentes. Identifica cualquier integración que todavía no pueda completarse y explica su efecto sobre el alcance entregado.

### 6. Probar el comportamiento

Añade pruebas pertinentes para:

- Los flujos correctos y las reglas de negocio.
- Las entradas inválidas, límites y recursos inexistentes.
- La autenticación y los permisos.
- Los conflictos y peticiones simultáneas, cuando sean aplicables.
- Los fallos durante operaciones que modifican varios datos.
- El contrato HTTP del cliente y del servidor, cuando exista.
- La integración del nuevo caso con la aplicación y los casos relacionados.

Verifica resultados y efectos sobre los datos; no compruebes únicamente códigos de respuesta. Usa datos de prueba controlados y evita que los resultados dependan de la fecha real o del orden de ejecución.

### 7. Verificar con Maven

Ejecuta las pruebas apropiadas durante el desarrollo y termina con este comando desde la raíz del proyecto:

```text
mvn -B clean verify
```

Resuelve los fallos relacionados con el cambio y respeta las comprobaciones de cobertura configuradas. No elimines pruebas ni rebajes sus exigencias para conseguir un resultado correcto.

Si no puedes ejecutar los comandos, indícalo y proporciona los pasos para verificarlos. No afirmes que han pasado pruebas que no se hayan ejecutado.

## Resultado esperado

Entrega el código necesario y una explicación breve de su integración. Indica:

1. Las operaciones implementadas y los archivos creados o modificados.
2. Los componentes existentes reutilizados y las conexiones realizadas.
3. Los comandos ejecutados y sus resultados reales.
4. Los criterios de aceptación satisfechos.
5. Las limitaciones, suposiciones e integraciones pendientes.

No des por terminado el caso únicamente porque compile. Contrasta el resultado con el requisito y sus criterios de aceptación, y diferencia lo implementado de lo que falta por integrar.
