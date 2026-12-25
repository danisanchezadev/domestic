# Modelo económico de Domestic y Viajes

## Decisión funcional permanente

Domestic registra, consulta y sigue la economía familiar. No es una herramienta de presupuestos ni de disciplina financiera. La familia dispone de una única bolsa común de ahorro acumulado; no se asigna dinero por adelantado a viajes, reformas, vehículos ni otros proyectos.

No añadir presupuestos de proyecto, márgenes, porcentajes de consumo, límites, fondos independientes ni objetivos de ahorro vinculados a un proyecto. La ausencia de una prohibición en una especificación posterior no revoca esta decisión.

## Costes de Viajes y movimientos efectivos

La pantalla «Costes del viaje» consulta servicios contratados y movimientos extraordinarios de Economía vinculados. Economía conserva la única fuente de verdad de cada pago o gasto efectivo; la contratación de un servicio no crea movimiento. Pagos y gastos adicionales se registran como gastos extraordinarios, con categoría de Economía, viaje/servicio y fecha efectiva.

Para cada movimiento de viaje se conserva el importe/currency original y el importe exacto en EUR que afecta a Economía. Si la moneda original no es EUR, el equivalente EUR es obligatorio antes de guardar. No hay conversión automática ni se suman monedas diferentes.

Los servicios pagados declarados históricamente permanecen como información histórica, diferenciada de los movimientos reales. Se pueden regularizar explícitamente enlazando un movimiento de Economía existente o registrando el pago real; no se generan operaciones por lectura o sincronización. Los gastos adicionales históricos permanecen en su tabla legacy y se pueden consultar, corregir, eliminar o regularizar explícitamente. Una asociación estable impide regularizar dos veces el mismo registro.

Los movimientos conservan snapshots del viaje/servicio para su consulta desde Economía tras la eliminación lógica de esas entidades. La cancelación de un servicio elimina el compromiso pendiente de su resumen, pero no elimina pagos ni crea devoluciones. Las devoluciones son movimientos extraordinarios enlazados al gasto original.

El coste de servicios se muestra por moneda; para servicios activos es el máximo entre compromiso contratado y pagos netos registrados, evitando doble conteo. Pagos efectivos, pendientes y gastos adicionales se derivan de movimientos; los importes históricos declarados no se cuentan como pagos efectivos. Totales con datos desconocidos se identifican como incompletos.

## Compatibilidad histórica

Las columnas de presupuesto incorporadas en Room v59 se mantienen únicamente como campos legacy inertes para conservar datos previos y permitir leer payloads publicados. La aplicación no las muestra, calcula, edita ni emite en nuevos payloads. No eliminar estos campos ni sus valores mediante una migración destructiva.

## VIA16-E y continuación

La vinculación de movimientos, pagos de servicios, gastos adicionales y moneda de origen se incorpora de forma aditiva en Room v60 y en payloads opcionales. Un movimiento ya existente puede asociarse explícitamente; si era ordinario, la confirmación informa que pasará a extraordinario y deja de afectar el balance mensual. Los dos dispositivos deben usar una versión compatible para que la experiencia completa y los metadatos de vínculo se conserven.

Una devolución de un gasto de viaje conserva su importe efectivo EUR y también requiere el importe/currency original recibido cuando el gasto tiene moneda original. Los detalles de cambio no se convierten automáticamente.
