# INFORME VIA16-D — Presupuesto y costes de viajes

> **Estado histórico:** el presupuesto de viajes descrito en este informe quedó invalidado por la decisión funcional del propietario y fue retirado en VIA16-D-R1. Las secciones que describen presupuesto, previsión y margen documentan la implementación publicada anterior, no el comportamiento vigente. Véase `INFORME_VIA16_D_R1.md` y `docs/ECONOMIA_VIAJES.md`.

## Resultado

**PARCIAL.** La funcionalidad, persistencia local y aplicación de operaciones de sincronización están implementadas y cubiertas por pruebas. No se demostró una sincronización real entre dos instalaciones y no se hizo inspección visual manual de la pantalla nueva con datos sintéticos.

## Corrección de VIA16-C-R1

`EconomyCalculations.canAcceptExtraordinaryRefund` ahora distingue una devolución nueva de la edición de una devolución existente. Una edición puede reducir gradualmente un exceso concurrente aunque el total siga excediendo el gasto; no puede aumentar el importe editado ni crear un exceso nuevo. `RoomEconomyRepository.saveMovement` pasa el importe vigente al validar la edición. No se eliminan movimientos ni se altera el límite determinista del ahorro.

Se añadió una prueba instrumentada sobre `RoomEconomyRepository`: con un gasto de 1.000 y devoluciones de 600 y 700, acepta editar 700→500, rechaza volver a 600 y acepta 500→400.

## Modelo, persistencia y sincronización

- Room sube de versión 58 a 59 mediante migración incremental. Se añaden al viaje `budgetAmountMinor` nullable y `budgetCurrencyCode`, y una tabla `TripAdditionalExpenseEntity` con identificador estable, campos propios, versión y borrado lógico.
- Esquema exportado en `app/schemas/com.majyd.casa.data.local.database.CasaDatabase/59.json`. La prueba de migración preserva los datos previos y no inventa presupuestos ni gastos.
- Presupuesto y gastos se guardan en la fuente de verdad existente de Viajes. Los totales derivados no se persisten.
- El presupuesto viaja en el payload de viaje con indicador explícito de presencia; un payload antiguo que no lo incluya conserva el valor local. Gastos adicionales usan la entidad `trip_additional_expense`, quedan ordenados después del viaje y tienen aplicación idempotente/versionada. Un gasto no se aplica antes de que exista su viaje y no resucita bajo un viaje eliminado.
- La cobertura instrumentada prueba persistencia, versiones/tombstone, migración y aplicación/repetición de payloads. No equivale a transferencia entre pares reales.

## Reglas económicas

Importes guardados en unidades menores `Long`; la entrada usa `BigDecimal` y rechaza precisión no admitida por la moneda.

- **Coste contratado conocido**: suma de totales conocidos de servicios; los servicios informativos generales se excluyen.
- **Pagado en servicios**: suma de importes pagados conocidos. No se vuelve a sumar al coste contratado.
- **Pendiente**: `coste - pagado` únicamente cuando ambos son conocidos; en otro caso queda desconocido/parcial.
- **Gastos adicionales**: suma de sus importes efectivos, sin crear movimientos en Economía.
- **Previsión conocida**: coste contratado conocido + importe pagado conocido de servicios con coste total desconocido + gastos adicionales. Si hay costes desconocidos se rotula como mínimo conocido, no como previsión completa.
- **Margen**: presupuesto menos previsión, solo dentro de la misma moneda. Los importes de otras monedas se mantienen separados; no se convierten.

La prueba principal reproduce 1.080 EUR contratados, 630 pagados en servicios, 450 pendientes, 100 de gastos adicionales, 730 pagados conocidos y 1.180 de previsión. Pagar más de un servicio ya incluido no aumenta la previsión. Se cubren importes desconocidos y separación de divisas.

## Interfaz y navegación

Se añadió «Costes del viaje», accesible desde el menú de cualquier ficha y desde el acceso rápido «Costes» del modo viaje activo. El menú de ficha permanece como vía alternativa aunque se oculte el panel rápido. Se conserva el retorno por navegación y se abre la ficha del servicio existente para editar sus importes.

La pantalla incluye presupuesto opcional (incluido cero), resumen por moneda, servicios agrupados por sus categorías actuales y gastos adicionales con alta/edición/eliminación. Usa cabecera/portada y colores semánticos existentes; limita el ancho de contenido en tablet y hace desplazables los formularios cuando el teclado reduce el espacio. Eliminar un servicio con pago declarado informa que ese dato sale del resumen, sin implicar devolución ni movimiento en Economía.

No se introdujeron conversiones, reservas de ahorro, pagos individuales ni movimientos ordinarios/extraordinarios. Los gastos adicionales mantienen IDs para su futura integración; VIA16-E tendrá que evitar doble contabilización al enlazarlos con movimientos reales.

## Verificación

- `assembleDebug`, `testDebugUnitTest`, `verifyThemeIntegration`, `verifyStringEncoding`, `verifyIconography` y `lintDebug`: completados correctamente en la ronda final.
- `connectedDebugAndroidTest`: 163 tests finalizados sin fallos en `Medium_Phone_API_36.0`; 7 pruebas E2E de Wi-Fi/peer quedaron omitidas por requerir configuración explícita de otro dispositivo.
- `ModuleIconTest` y pruebas de migración, repositorio y `TripSyncApplier` se ejecutaron en el AVD. Dos defectos de timing/scroll del harness visual aparecidos en suites largas se corrigieron y la última suite completa pasó.
- `git diff --check`: sin errores; Git reportó advertencias de conversión de LF a CRLF para archivos modificados.
- El emulador permitió instrumentación, pero no se configuró un segundo peer ni un perfil aislado con fixtures para inspeccionar manualmente todos los estados de la pantalla de costes. No se declara verificación visual real de las seis variantes, tablet, teclado ni estados económicos.

## Archivos principales

- `TripEntities.kt`, `TripDao.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, esquema 59.
- `TripModels.kt`, `TripRepository.kt`, `RoomTripRepository.kt`.
- `TripSyncPayload.kt`, `TripSyncApplier.kt`, `DefaultSyncEngine.kt`, `SyncDependencyOrder.kt`.
- `TripsViewModel.kt`, `TripsScreen.kt`, `TripDetailScreen.kt`, `InProgressTripContent.kt`, nuevo `TripCostsScreen.kt`.
- Pruebas unitarias de cálculo/devoluciones y pruebas instrumentadas de repositorio, migración y sincronización.

## Limitaciones y siguiente comprobación

Para elevar el resultado a CONSEGUIDO falta configurar dos instalaciones QA aisladas autorizadas, ejecutar sincronización real de presupuesto/gastos y comprobar convergencia tras reinicio. También falta inspección visual manual en teléfono y tablet, en los tres temas y ambos modos, con fixture sintético. No se probó ni alteró información personal.
