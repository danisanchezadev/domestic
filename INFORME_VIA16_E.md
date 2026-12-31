# VIA16-E — Integración de Viajes con Economía

> **Estado histórico, sustituido por VIA16-E-R1.** La especificación vigente exige euros para nuevas operaciones y retira la entrada de divisa/equivalencia descrita en este informe. Las comprobaciones y limitaciones aquí registradas corresponden a la intervención original; el resultado actual se documenta en `INFORME_VIA16_E_R1.md`.

## Alcance y estado

Integración de los pagos y gastos efectivos de Viajes con movimientos extraordinarios de Economía. No incluye presupuestos, fondos por proyecto, conversiones automáticas ni VIA16-F.

**Estado: PARCIAL.** El código y APK debug compilan y los tests unitarios/verificadores/lint pasan; no fue posible ejecutar Android instrumentado ni validar visualmente o sincronizar entre instalaciones porque ADB no pudo iniciar su daemon local.

## Modelo implementado

- `EconomyMovementEntity` es la fuente de verdad de cada gasto, pago y devolución efectiva. Viajes observa movimientos extraordinarios vinculados por `tripId` y opcionalmente `tripServiceId`.
- El movimiento conserva `amountCents` como importe efectivo EUR para Economía y `tripOriginalAmountMinor`/`tripOriginalCurrencyCode` para Viajes. Para moneda distinta de EUR el formulario exige equivalente EUR positivo antes de guardar. No hay conversión automática.
- Gastos y pagos nuevos se guardan transaccionalmente como extraordinarios; no alteran el balance mensual ordinario. La operación y su encolado de sincronización comparten transacción.
- El coste contratado continúa en el servicio y no crea movimientos. Los pagos nuevos no editan el coste contratado.
- Pagos declarados de servicios y `TripAdditionalExpenseEntity` históricos se preservan sin generar movimientos al consultar o sincronizar. La pantalla los identifica como históricos pendientes de regularización. Se pueden registrar expresamente como movimiento nuevo o vincular a un movimiento ya existente.
- La regularización de un gasto adicional conserva el ID original en `legacyTripExpenseId`, con índice único por hogar. La regularización de un pago histórico del servicio conserva en cada movimiento la porción asociada; el ID de la operación creada es estable por servicio y acumulado regularizado. El borrado del movimiento revierte la porción del contador histórico.
- El servicio tiene estado de cancelación. Cancelar no borra movimientos ni devuelve dinero; elimina su compromiso pendiente del resumen. Los pagos ya registrados permanecen como costes efectivos.
- Los movimientos llevan snapshots de viaje/servicio para conservar contexto en Economía tras su eliminación lógica. Devoluciones siguen siendo movimientos extraordinarios vinculados al gasto original.

## Cálculos

- Coste contratado: contratos activos conocidos, agrupados por moneda.
- Pagos efectivos de servicios: pagos netos de devoluciones, por moneda original. Los pagos de servicios cancelados se mantienen como coste efectivo.
- Gastos adicionales: movimientos de viaje no asociados a un servicio, netos de devoluciones. Los registros históricos no vinculados no se incluyen en totales efectivos y se señalan como información incompleta.
- Coste conocido registrado: contratos activos más pagos adicionales/cancelados, sin sumar de nuevo pagos de servicios dentro del compromiso. Si los pagos de un servicio exceden su coste, prevalece el pago efectivo para no ocultar el exceso.
- Pendiente: coste contratado menos el mayor entre el pago histórico declarado y los pagos netos vinculados (sin sumarlos), limitado a cero. Así el dato legacy reduce el compromiso pendiente sin convertirse en un movimiento efectivo ni alterar Economía. Cuando faltan datos de coste/pago, se marca como desconocido.
- Las monedas permanecen separadas. Un pago en otra moneda que la del contrato se muestra por separado y no se suma al contrato.

## Persistencia y compatibilidad

Room pasa de v59 a v60 mediante `MIGRATION_59_60` aditiva. Añade vínculos, snapshots, moneda/importe original, idempotencia de gastos históricos, marca de regularización de pagos y cancelación de servicio; no reconstruye tablas ni cambia migraciones publicadas. Presupuestos v59 permanecen inertes como campos legacy.

Payloads de Economía y Viajes incluyen campos optativos con valores por defecto; los payloads anteriores conservan la metadata local existente. Se mantienen los identificadores, el versionado, el borrado lógico y el hogar. Para mostrar la integración completa, ambos móviles deben usar una versión que entienda los vínculos; una versión anterior no presenta los costes integrados en Viajes.

## Interfaz

`Costes del viaje` incluye el total conocido, desglose por moneda, servicios, pagos reales, pendientes, gastos adicionales y registros históricos pendientes. Hay acciones para registrar gastos, pagos, regularizar/vincular históricos y editar/eliminar movimientos mediante las reglas de Economía. El detalle del servicio ofrece registro de pago. La edición de servicio ya no edita un pago efectivo: preserva el dato histórico declarado.

## Validación

- Se incorporaron pruebas unitarias de cálculo sin doble conteo, monedas separadas, importes desconocidos y registros legacy excluidos hasta regularización.
- Se incorporó prueba de payload para vínculos/moneda y de campos de cancelación/regularización.
- `testDebugUnitTest`: completado correctamente.
- `assembleDebug` y `assembleDebugAndroidTest`: completados correctamente; el APK instrumentado compila, pero no se ejecutó en un dispositivo.
- `verifyThemeIntegration`, `verifyIconography`, `verifyStringEncoding` y `lintDebug`: completados correctamente.
- `git diff --check`: sin errores de whitespace; Git solo informó normalizaciones LF/CRLF.
- Se incorporó prueba instrumentada de migración 59→60 que preserva servicio y movimiento, y prueba de repositorio para equivalente EUR obligatorio, regularización idempotente y reversión al borrar el movimiento histórico. **No ejecutada**: la única comprobación ADB realizada devolvió `could not read ok from ADB Server` al intentar iniciar el daemon en el puerto 5037.
- La revisión final corrigió el pendiente de servicios con pagos históricos declarados para no presentar como pendiente el importe ya declarado pagado; se añadió una prueba unitaria para separar pendiente declarado de pago efectivo. La pasada final se volvió a iniciar, pero quedó sin salida en `compileDebugKotlin` por más de 11 minutos y fue interrumpida; por ello el cambio final de cálculo no está verificado por compilación/tests.
- El APK existente se generó en la pasada exitosa anterior a ese último ajuste del cálculo de pendientes; no representa exactamente el código final. No se afirma que sea APK definitivo de VIA16-E.
- Revisión visual real, migración instrumentada y sincronización real entre dos instalaciones: pendientes. No se declaran verificadas.

## Limitaciones

- No se automatizan tipos de cambio. El usuario declara el importe EUR efectivamente cargado/recibido y el importe original.
- Las reconciliaciones históricas concurrentes entre dispositivos conservan movimientos e IDs estables; conflictos de usuario/datos divergentes siguen las reglas LWW ya existentes y se deben verificar con sincronización real.
- No se transforma automáticamente historial de versiones anteriores ni se afirma sincronización real hasta completar una prueba entre instalaciones.
