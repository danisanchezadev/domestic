# INFORME VIA16-D-R1 — Costes de viaje sin presupuestos

## Resultado

**PARCIAL.** La retirada funcional de presupuestos y la consulta de costes están implementadas y las comprobaciones locales de build/calidad han pasado. No se pudo ejecutar instrumentación ni inspección visual: el ADB del entorno no pudo arrancar su daemon en el puerto 5037. El APK debug está generado. La publicación se documentará al completar commit y push.

## Decisión funcional

Domestic mantiene una única bolsa común de ahorro acumulado. Los viajes informan de costes y pagos registrados; no reservan dinero ni comparan el gasto con objetivos. Esta decisión se añadió a `AGENTS.md` y se documentó en `docs/ECONOMIA_VIAJES.md`. `INFORME_VIA16_D.md` se marcó como histórico porque describe el modelo anterior.

## Cambios realizados

- Eliminados `TripBudgetSaveResult`, `TripRepository.saveTripBudget`, `RoomTripRepository.saveTripBudget`, `TripsViewModel.saveTripBudget`, los campos presupuestarios de `TripItem`, la tarjeta/editor de presupuesto, el margen, los estados de cumplimiento y el indicador porcentual.
- Las nuevas operaciones de viaje ya no emiten campos de presupuesto en sus payloads. Se retiraron también «Establecer presupuesto» y «Presupuesto del viaje» del catálogo integrado de preparativos.
- La pantalla conserva cabecera, acceso desde la ficha y acceso rápido, consulta agrupada por moneda, servicios contratados y gastos adicionales existentes. La cifra principal es el coste total registrado por moneda; se identifica como parcial cuando hay servicios sin coste total conocido.
- Se suspendió el alta de nuevos gastos adicionales independientes tanto en UI como en `RoomTripRepository`. Los registros existentes conservan identificadores, pueden consultarse, editarse y eliminarse, y siguen sincronizándose con las reglas vigentes. No se convierten en movimientos de Economía ni afectan aún al ahorro.
- Las reglas centrales de cálculo siguen usando importes enteros en unidades menores: coste total registrado = coste conocido de servicios + pagos conocidos de servicios con coste total desconocido + gastos adicionales; total pagado = pagos conocidos de servicios + gastos adicionales; pendiente = coste menos pagado únicamente cuando ambos datos se conocen. Los importes se mantienen separados por moneda.

## Persistencia y compatibilidad

Room continúa en versión 59. No se modifica la migración publicada 58→59 ni se reconstruyen tablas. Sus columnas de presupuesto se renombran en el modelo Room como campos legacy inertes, conservando el nombre físico con `@ColumnInfo`; las ediciones normales de viaje preservan sus valores y no se exponen en `TripItem`. No se añade una migración de retirada: eliminar físicamente las columnas ahora exigiría reconstrucción de tabla sin beneficio funcional y elevaría el riesgo para datos existentes.

Los nombres de campos históricos siguen reconocidos al decodificar payloads v59 (`@SerialName`); los valores legacy de operaciones antiguas pueden conservarse localmente. Los payloads nuevos no los emiten. Esto evita pérdida local o incompatibilidad de lectura, pero la propagación de esos datos presupuestarios legacy entre versiones ya no forma parte del comportamiento funcional.

La tabla de gastos adicionales permanece intacta. VIA16-E deberá integrar registros existentes por identidad estable y evitar duplicar gastos; no se ha creado una tabla sustituta ni se han convertido registros automáticamente.

## Cálculos de aceptación

El caso de Dublín usa 1.422 EUR contratados, 1.932 EUR de coste total registrado, 1.932 EUR pagados, 0 EUR pendientes y 510 EUR en gastos adicionales. No se calcula presupuesto, margen, porcentaje ni valoración. Hay una regresión unitaria para este caso y para importes desconocidos y monedas distintas.

## Sincronización y limitaciones

Se mantienen las operaciones versionadas/idempotentes existentes para viajes, servicios y gastos adicionales. La compatibilidad se verifica mediante pruebas de applier/payload; no equivale a transferencia real entre dos instalaciones. La creación independiente de gastos queda detenida hasta VIA16-E, por lo que un registro legado todavía editable no debe confundirse con un movimiento económico real: no modifica el ahorro.

Los pagos de servicios continúan siendo importes declarados en el servicio, sin transacciones ni fechas de pago inventadas. Cancelaciones, gastos no reembolsables y devoluciones reales quedan para la integración posterior.

## Validación

- Ejecutados satisfactoriamente `testDebugUnitTest`, `assembleDebug`, `verifyThemeIntegration`, `verifyIconography`, `verifyStringEncoding` y `lintDebug`; las 156 pruebas unitarias finalizaron correctamente. Se corrigió una expectativa obsoleta en la prueba del catálogo de preparativos, manteniendo el comportamiento y actualizando el conteo a 175.
- `git diff --check` finalizó sin errores.
- Instrumentación Android no ejecutada: `adb` no está en PATH; al invocar el ejecutable del SDK directamente, el daemon en `tcp:5037` no inició y devolvió `could not read ok from ADB Server` / `failed to start daemon`. No se repitieron intentos equivalentes ni se modificaron procesos, emuladores o datos.
- Revisión visual manual pendiente por indisponibilidad de ADB. No se declara verificada la presentación real en teléfono/tablet o en los seis temas.
- Sincronización real entre instalaciones no ejecutada ni afirmada. Las pruebas de payload/applier son comprobaciones de compatibilidad lógica, no evidencia de transferencia entre dispositivos.
- APK debug generado en `app/build/outputs/apk/debug/app-debug.apk` (79,212,872 bytes; compilación local del 25-12-2026). No se consultaron ni modificaron datos personales. No se hizo ninguna migración ni se cambiaron reglas de Economía. La corrección progresiva de devoluciones de VIA16-C-R1 permanece intacta.
- No se consultaron ni modificaron datos personales. No se hizo ninguna migración ni se cambiaron reglas de Economía. La corrección progresiva de devoluciones de VIA16-C-R1 permanece intacta.

## Preparación para VIA16-E

VIA16-E deberá determinar cómo asociar el gasto adicional existente a un único movimiento extraordinario y cómo tratar importes pagados históricos. No generar automáticamente movimientos, escoger origen económico ni convertir importes históricos. La consulta del viaje no crea operaciones financieras; contratar sin pagar no cambia el ahorro; pagar o registrar un gasto real lo reduce, y las devoluciones lo incrementan conforme a las reglas ya existentes. No pedir que un gasto del viaje se cargue al balance mensual ordinario.

## Publicación

Commit funcional publicado: `b2b99d0` (`Remove trip budget functionality`). El informe quedó actualizado en `8a6a260` (`Record VIA16-D-R1 publication status`); ambos commits están publicados en `origin/main`, cuyo SHA verificado es `8a6a26017ffd11d1bd499af4022189403c4fb764`.
