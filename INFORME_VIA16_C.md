# VIA16-C — Gastos extraordinarios

## Resultado

Implementación funcional integrada en el libro económico existente. Los tests unitarios e instrumentados, migración, sincronización de payloads, responsive y verificaciones estáticas pasaron. Estado global: **PARCIAL**, porque no se hizo inspección visual manual de las pantallas completas ni una transferencia de esta versión entre dos instalaciones.

## Modelo y cálculo

- Se conserva `EconomyMovement` como única fuente de verdad. `origin` separa los movimientos ordinarios de los extraordinarios; las devoluciones son movimientos de gasto extraordinario vinculados por `refundOfMovementId`, no ingresos.
- Los movimientos ordinarios siguen formando el balance y el histórico mensual. Los gastos extraordinarios no intervienen en ingresos, gastos, inversiones, objetivos ni mínimo de liquidez ordinarios.
- El ahorro recalculado es saldo inicial + balances ordinarios cerrados desde el mes de referencia − gastos extraordinarios efectivos desde la referencia hasta la fecha actual + devoluciones efectivas en ese intervalo. No se persiste un saldo derivado.
- Las devoluciones se aplican por fecha efectiva e ID estable y su contribución nunca excede el gasto original. El guardado local rechaza sobredevoluciones, fechas anteriores al gasto y padres ausentes. Un padre con devoluciones activas no se puede borrar, reducir por debajo de lo devuelto, convertir a ordinario o mover después de una devolución.
- Una devolución recibida antes de su compra se conserva y no afecta al ahorro hasta que llegue el padre. Un gasto/devolución sin ahorro configurado sigue consultable, sin presentar un saldo ficticio.

## Persistencia y compatibilidad

- Room pasa de 57 a 58 mediante migración aditiva. Añade origen con valor predeterminado `ORDINARY`, vínculo opcional de devolución, fecha efectiva opcional y concepto vacío por defecto. Conserva IDs, movimientos, categorías y configuración VIA16-B; no inventa fechas ni devoluciones históricas.
- El concepto se guarda en el mismo movimiento, se puede editar y se muestra en movimientos/desglose. En devoluciones se hereda el concepto del gasto original.
- El payload de Economía transporta origen, vínculo, marca de clasificación, fecha efectiva y concepto. Un payload antiguo sin estos campos preserva la clasificación/fecha/concepto local de un movimiento existente. Operaciones de devolución anticipadas permanecen pendientes de su padre.
- Una versión antigua de Domestic puede seguir interpretando un gasto extraordinario como gasto ordinario: no se afirma compatibilidad semántica plena de clientes antiguos. Para ver cálculos iguales en ambos dispositivos, ambos deben usar una versión con VIA16-C.

## Presentación y edición

- Economía conserva sus tres magnitudes y añade el total extraordinario del periodo seleccionado. La entrada ofrece gasto extraordinario y el listado conserva filtros por origen, tipo y categoría.
- Gastos extraordinarios usan las categorías de gasto existentes y fecha efectiva, separada del mes contable guardado. Para una compra nueva del mes actual se propone hoy; al convertir un movimiento histórico sin día real se exige escoger fecha, evitando inventarla.
- Alta/edición conserva el mismo ID al cambiar el origen. Concepto, categoría, importe y fecha se editan en el formulario. La devolución parcial/total se registra y edita como movimiento vinculado.
- Se mantienen saldos negativos reales y se puede registrar un gasto aunque supere el saldo mostrado.

## Verificaciones ejecutadas

- `testDebugUnitTest`: pasó con el cambio final. Incluye escenario controlado julio-octubre de 2027, retroactividad, rollover, gastos anteriores/futuros, devoluciones, topes, conservación del balance ordinario y selección explícita de fecha al reclasificar un movimiento histórico.
- El escenario controlado comprueba 11.250 € antes del extraordinario, 9.850 € tras el gasto de 1.400 €, 9.600 € tras el gasto ordinario retroactivo de 250 €, 9.800 € tras devolver 200 € y 10.200 € el 1 de noviembre; octubre conserva su balance ordinario de +400 €.
- `connectedDebugAndroidTest`: 28/28 tests pasaron en `Medium_Phone_API_36.0` después de los cambios finales. Incluye DAO, migración 57→58, payload antiguo preservando clasificación/concepto, llegada de devolución antes del gasto y test responsive.
- `verifyThemeIntegration`, `verifyStringEncoding`, `verifyIconography`, `lintDebug` y `assembleDebug`: pasaron con los cambios finales.
- `git diff --check`: sin errores de whitespace; Git mostró avisos CRLF/LF de Windows en archivos modificados, no errores del diff.
- Migración 57→58 comprueba valores ordinarios por defecto, ausencia de fechas/conceptos históricos inventados, preservación de ahorro configurado e índices.
- La matriz responsive instrumentada ejercita los botones a 320/360/393/411 dp, escalas 1.0/1.3/1.5 y verde/morado/ultramar en claro/oscuro; los cuatro botones se mantienen visibles y dentro de límites. Esto no equivale a inspección visual manual de formularios, histórico y desglose.

## Limitaciones

- No se hizo inspección visual manual de las pantallas completas del módulo; la cobertura de temas final se limita al test de composición/responsive de los botones y al uso de tokens Material del resto de pantallas.
- No se ha demostrado una transferencia real entre dispositivos para los nuevos campos en esta intervención; el comportamiento se valida en el applier y usa el sincronizador existente.
- Las devoluciones simultáneas creadas offline en varios dispositivos pueden concurrir; el cálculo determinista limita lo aplicado al total original, pero las filas remotas concurrentes pueden requerir corrección explícita del usuario si, juntas, exceden el original.
- No se implementan asociaciones con Viajes, presupuestos ni otros alcances VIA16-D/E.
