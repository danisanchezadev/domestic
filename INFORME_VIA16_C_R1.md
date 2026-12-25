# VIA16-C-R1 — Consolidación de gastos extraordinarios

## Resultado

**PARCIAL.** Las inconsistencias económicas cubiertas por esta intervención se detectan y se pueden corregir, y la matriz automatizada de la advertencia se ejecutó en un AVD. No se demostró sincronización real entre dos instalaciones. La inspección visual real se limitó al componente de aviso (seis capturas de tema/modo); no cubre las pantallas y formularios completos solicitados.

## Correcciones

### Devoluciones concurrentes

- Causa: la escritura local impedía exceder el original en un dispositivo, pero dispositivos desconectados podían guardar devoluciones individualmente válidas que, al converger, sumaban más que el gasto. El cálculo limitaba lo aplicado al original, sin informar que la suma registrada era superior.
- `EconomyCalculations.refundDiagnostics()` deriva el diagnóstico del grafo de movimientos, sin persistir un estado duplicado. Diferencia padre aún no recibido de gasto eliminado/reclasificado/no válido, sobredevolución y devolución anterior al gasto. El exceso prevalece sobre otras alertas del mismo vínculo para que siga siendo corregible.
- En gasto original y desglose se muestra importe original, total registrado, importe efectivamente aplicado al ahorro y exceso; el acceso «Revisar devoluciones» abre los movimientos relacionados en la pantalla existente para editarlos o eliminarlos. El aviso desaparece al corregir la incoherencia.
- El cálculo determinista continúa limitando la contribución al importe original y mantiene el desempate estable por fecha efectiva e ID. No se borran ni alteran devoluciones silenciosamente. Se impide borrar el gasto original con devoluciones activas.

### Fecha efectiva y periodo contable

- La creación/edición extraordinaria deriva `dateEpochDay` del mes de la fecha efectiva. El applier preserva la fecha extraordinaria ya conocida al recibir un payload antiguo sin clasificación y deriva de ella el periodo, en vez de aceptar un mes entrante contradictorio.
- `ensureDefaults()` realiza una reparación idempotente y transaccional únicamente sobre movimientos extraordinarios activos con fecha efectiva conocida cuyo periodo no coincide; actualiza versión y encola la operación de sincronización. No toca movimientos ordinarios ni inventa fechas.
- Los payloads antiguos no proporcionan suficiente información para inventar una fecha efectiva. Las versiones anteriores a VIA16-C continúan sin interpretar correctamente la semántica extraordinaria; para resultados equivalentes, ambos dispositivos deben actualizarse.

### Observación y cálculos

- Se comparte un único `observeExtraordinaryMovementGraph()` en `EconomyViewModel`, que incluye originales activos y originales referenciados por devoluciones activas, incluso si el original fue eliminado/reclasificado, para poder diagnosticar sin confundirlo con una llegada pendiente.
- El ahorro acumulado y el desglose reutilizan la contribución calculada desde `EconomyCalculations`; la pantalla principal y el desglose parten de los mismos movimientos y resultado derivado. No se persiste el ahorro ni se añade una caché financiera.
- Se retiró una consulta DAO añadida que no tenía consumidores.

## Pruebas y revisión visual

- Se añadieron pruebas unitarias de sobredevolución 600 € + 700 € sobre 1.000 €, corrección parcial (permanece el exceso) y corrección final (desaparece), así como padre pendiente frente a original no válido y bloqueo de borrado.
- Pruebas instrumentadas cubren la llegada en órdenes distintos, conservación de filas, tope de ahorro y diagnóstico/corrección por original; el DAO conserva en el grafo el original que haya sido eliminado o reclasificado.
- La nueva prueba Compose de la advertencia recorre verde, morado y ultramar en claro y oscuro. Se generaron y revisaron capturas reales del componente en un AVD de teléfono. La alerta conserva color semántico de error/advertencia y el botón hereda el acento del tema activo.
- Las pruebas generales reportadas durante la intervención: `testDebugUnitTest`, instrumentadas de Economía, `verifyThemeIntegration`, `verifyStringEncoding`, `verifyIconography`, `lintDebug` y `assembleDebug` pasaron. Tras retirar la consulta DAO sin consumidores, la ejecución final aislada de `EconomyResponsiveTest` pasó **2/2** en Medium Phone API 36; el comando reconstruyó el APK debug y el APK instrumentado.
- No se ha inspeccionado visualmente el flujo completo de las cuatro pantallas económicas, formularios con teclado, estados de histórico/desglose ni el diseño en tablet. La captura del componente no acredita esas verificaciones.

## Límites

- No hubo dos instalaciones disponibles para sincronización real; los tests del applier prueban orden y convergencia de lógica local, no una transferencia entre dispositivos.
- No se hizo revisión visual completa en teléfono y tablet ni se recorrieron todos los escenarios de formularios solicitados.
- La reparación de incoherencias preexistentes se limita a registros extraordinarios con fecha efectiva conocida. No hay migración de Room ni cambios masivos de datos.
- No se inició VIA16-D.

## Archivos

- Modelo y reglas: `EconomyModels.kt`.
- DAO/repositorio y reparación de periodo: `EconomyDao.kt`, `EconomyRepository.kt`, `RoomEconomyRepository.kt`.
- Compatibilidad de payload: `EconomySyncApplier.kt`.
- Estado/cálculo compartido: `EconomyViewModel.kt`.
- Presentación y acceso a correcciones: `EconomyScreen.kt`, `EconomyMovementScreens.kt`, `EconomySavingsScreens.kt`.
- Regresiones: `EconomyViewModelTest.kt`, `EconomyMonthlyBalanceDaoTest.kt`, `EconomySyncApplierSavingsTest.kt`, `EconomyResponsiveTest.kt`.
