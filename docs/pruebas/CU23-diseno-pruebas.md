# CU23 — Diseño de pruebas (RF23: Configurar políticas de citación y prioridades)

Diseño de pruebas de la configuración del orden de prioridades y de su efecto en la selección de la siguiente entrada de la lista de espera, según D-032.

## a. Valores de prueba

| Parámetro | Clases de equivalencia | Valores seleccionados |
| --- | --- | --- |
| `ordenPrioridades` | Válida: contiene exactamente una vez cada prioridad existente. Inválida: lista nula o vacía, prioridades ausentes, repetidas o desconocidas; elemento nulo o texto vacío. | Las seis permutaciones de `URGENTE`, `PREFERENTE` y `ORDINARIA` (CE). Lista `NULL`, `[]` y lista incompleta (CE-error). Prioridad repetida o desconocida (CE-error). Elemento `NULL`, `""` y `"   "` (CE-error). |

## b. Combinación

Se prueban **todas las combinaciones válidas**: las seis permutaciones posibles de las tres prioridades. Es un conjunto pequeño y cada orden debe producir un resultado de selección acorde con la política configurada.

Los valores inválidos se prueban **de uno en uno**, manteniendo válidos los demás datos. Tras cada actualización inválida se comprueba que la configuración anterior sigue intacta.

## c. Tabla de casos

| Caso | Entrada / precondición | Resultado esperado |
| --- | --- | --- |
| `CP-CU23-01` | Consultar la configuración inicial | `OK`: `URGENTE`, `PREFERENTE`, `ORDINARIA` |
| `CP-CU23-02` | Orden `URGENTE`, `PREFERENTE`, `ORDINARIA`; hay una entrada pendiente por prioridad | `OK`: se selecciona `URGENTE` |
| `CP-CU23-03` | Orden `URGENTE`, `ORDINARIA`, `PREFERENTE`; hay una entrada pendiente por prioridad | `OK`: se selecciona `URGENTE` |
| `CP-CU23-04` | Orden `PREFERENTE`, `URGENTE`, `ORDINARIA`; hay una entrada pendiente por prioridad | `OK`: se selecciona `PREFERENTE` |
| `CP-CU23-05` | Orden `PREFERENTE`, `ORDINARIA`, `URGENTE`; hay una entrada pendiente por prioridad | `OK`: se selecciona `PREFERENTE` |
| `CP-CU23-06` | Orden `ORDINARIA`, `URGENTE`, `PREFERENTE`; hay una entrada pendiente por prioridad | `OK`: se selecciona `ORDINARIA` |
| `CP-CU23-07` | Orden `ORDINARIA`, `PREFERENTE`, `URGENTE`; hay una entrada pendiente por prioridad | `OK`: se selecciona `ORDINARIA` |
| `CP-CU23-08` | Dos entradas con la misma prioridad y distinta antigüedad | `OK`: se selecciona primero la más antigua |
| `CP-CU23-09` | `ordenPrioridades = NULL` | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-10` | `ordenPrioridades = []` | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-11` | Falta una de las tres prioridades | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-12` | Hay una prioridad repetida | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-13` | Aparece una prioridad desconocida, por ejemplo `CRITICA` | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-14` | Uno de los elementos es `NULL` | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-15` | Uno de los elementos es `""` | `ERROR_ARGUMENTO`; no cambia la configuración |
| `CP-CU23-16` | Uno de los elementos es `"   "` | `ERROR_ARGUMENTO`; no cambia la configuración |

**Pruebas complementarias de integración y autorización**

| Caso | Entrada / precondición | Resultado esperado |
| --- | --- | --- |
| `IT-CU23-01` | Consultar la configuración con sesión de `ADMINISTRADOR` | HTTP `200`; devuelve el orden vigente |
| `IT-CU23-02` | Actualizar con un orden válido y volver a consultar | HTTP `200`; el nuevo orden queda aplicado |
| `IT-CU23-03` | Actualizar con una configuración inválida | HTTP `400`; la configuración anterior no cambia |
| `IT-CU23-04` | Consultar o actualizar sin sesión válida | HTTP `401` |
| `IT-CU23-05` | Consultar o actualizar con sesión válida de otro rol | HTTP `403` |
| `IT-CU23-06` | Actualización válida | El cambio queda registrado en la auditoría |
| `IT-CU23-07` | Cliente ejecuta consulta y actualización | Envía Bearer y propaga el código HTTP y el JSON |
| `IT-CU23-08` | Flujo cliente-servidor con login real de Administrador | Consulta y actualización funcionan con la sesión real |

## d. Caja blanca

| Condición prevista | Caso verdadero | Caso falso |
| --- | --- | --- |
| La lista de prioridades es nula | `CP-CU23-09` | `CP-CU23-02` |
| El tamaño de la lista no es tres | `CP-CU23-10`, `CP-CU23-11` | `CP-CU23-02` |
| Alguna prioridad es nula, desconocida o texto vacío | `CP-CU23-13` a `CP-CU23-16` | `CP-CU23-02` |
| Hay prioridades duplicadas | `CP-CU23-12` | `CP-CU23-02` |
| La comparación usa el orden configurado | `CP-CU23-02` a `CP-CU23-07` | — |
| Hay empate de prioridad y se desempata por antigüedad | `CP-CU23-08` | Casos `CP-CU23-02` a `CP-CU23-07` con prioridades distintas |

La implementación verifica estas condiciones mediante `ServicioPoliticasCitacion`
y aplica el orden configurado al consultar las entradas pendientes.

## e. Ejecución

- **Fecha:** 2026-12-09.
- **Rama:** `feature/CU23-politicas-citacion`.
- **Commit:** pendiente; la verificación se ejecutó sobre cambios locales sin commit.
- **Comando:** `mvn -B clean verify`
- **Resultado:** `BUILD SUCCESS`. Servidor: 476 tests; cliente: 78 tests; 0 fallos,
  0 errores y 0 omitidos. JaCoCo: se superaron las comprobaciones de cobertura
  en ambos módulos.