# VIA16-A — Análisis de integración entre Viajes y Economía

## Resultado y alcance

**CONSEGUIDO (análisis y propuesta; implementación no iniciada).** Se revisó el código de la referencia `c2ecbfacc39cdedd6bdeb09fef7320bc972dcc38`, los informes VIA13, VIA13-R1, VIA13-R2, VIA14, CAL02 y CAL02-R2, `AGENTS.md` y las normas de calidad disponibles en `docs/`. El árbol estaba limpio al comenzar. No se modificaron código de producción, Room, datos ni reglas económicas; no se generó APK.

La falta de `C:\Users\majyd\.codex\NORMAS_DISENO_INTERACCION_Y_EXPERIENCIA.md` no bloquea esta fase: es de análisis, no se cambió interfaz ni comportamiento. Las referencias de calidad del proyecto sí estaban disponibles.

## 1. Economía: estado real

El modelo persistido tiene categorías, movimientos, ajustes generales y una tabla histórica de objetivos por mes. No hay entidades de cuentas bancarias, saldo inicial, fondos de ahorro, presupuestos, obligaciones, pagos individuales, transferencias entre fondos ni gastos recurrentes.

`EconomyMovementType` solo contempla `INCOME`, `EXPENSE` e `INVESTMENT`. Las categorías son configurables por tipo; entre los valores iniciales hay Nómina, Devoluciones, Compra, Transporte, Ahorro invertido, Fondos y Acciones. La palabra «ahorro» en nombres de categoría no crea un fondo ni un activo.

Los movimientos se guardan como `amountCents: Long` positivo, con categoría, fecha contable (`dateEpochDay`) y tipo. La entidad además guarda hogar, borrado lógico, marcas temporales, versión y dispositivo. Al editar se conserva el ID y se incrementa versión; eliminar escribe tombstone. No hay estado planificado/real ni origen/cuenta asociado al movimiento.

La pantalla de alta permite elegir mes y año contables; guarda el primer día de ese mes como `dateEpochDay`. Economía opera en euros en la interfaz (`formatCents` y campo «Importe (€)»), con importes en centavos y hasta dos decimales. `EconomySettings.currency` existe y vale EUR por defecto, pero el movimiento no tiene código de moneda ni la interfaz actual permite elegir una moneda por movimiento.

## 2. Fórmulas actuales

Para el mes contable seleccionado `m`, `EconomyCalculations.totals` suma movimientos activos filtrados por `dateEpochDay`:

```text
ingresos(m)      = Σ amountCents donde type = INCOME
gastos(m)        = Σ amountCents donde type = EXPENSE
inversiones(m)   = Σ amountCents donde type = INVESTMENT
balance(m)       = ingresos(m) - gastos(m) - inversiones(m)
margenObjetivo   = balance(m) - targetCents
```

La misma magnitud se presenta como balance/ahorro mensual en Economía y en el panel económico de Inicio. El histórico calcula el neto de cada mes con la misma regla y el neto del ejercicio como ingresos menos gastos e inversiones dentro de los 12 meses seleccionados. El mes de inicio del ejercicio cambia qué meses agrupa el histórico; las operaciones siguen agrupadas por mes contable.

Este balance es **flujo neto de movimientos registrados para el periodo**, no saldo bancario disponible: no arrastra saldos iniciales ni acumulados y no se contrasta con una cuenta. Por eso un valor de 1.200 € no demuestra por sí solo que haya 1.200 € en la cuenta.

Las inversiones restan al balance igual que los gastos; no hay valoración, cartera, rendimiento ni registro del activo recibido. «Ahorro» no es un saldo persistido: es el neto calculado.

## 3. Objetivos mensuales y datos históricos

`EconomySettingsEntity` mantiene un único `targetCents` y `minimumCents` por hogar, además de `fiscalStartMonth` y `currency`. El ViewModel combina esos mismos ajustes con el mes seleccionado. La UI y el gráfico histórico, por tanto, aplican los valores vigentes de objetivo/mínimo a todos los meses mostrados.

Existe `economy_monthly_targets` y un `EconomyMonthlyTargetEntity`; `EconomySyncApplier` todavía acepta operaciones `economy_target`. Sin embargo, las funciones actuales `RoomEconomyRepository.getTarget(monthKey)` y `saveTarget(monthKey, ...)` leen/escriben `economy_settings` y no la fila de ese mes; la pantalla de ajustes también guarda configuración general. La tabla mensual es compatibilidad/histórico del esquema, no un mecanismo efectivo de objetivos distintos por mes en la UI actual. No conviene reutilizarla suponiendo que ya implementa un objetivo mensual individual.

No se encontró mecanismo de cierre mensual, saldo de arrastre, aportación automática ni retirada de ahorro.

## 4. Ahorros para vacaciones y reformas

No hay un fondo común ni fondos independientes de vacaciones/reformas. Tampoco hay una relación con cuentas bancarias. No se conserva el origen de la liquidez ni un historial de aportaciones/disposiciones. No es posible consultar actualmente «ahorros acumulados disponibles para vacaciones» ni reducirlos al pagar un viaje.

La categoría «Devoluciones» es una categoría ordinaria de ingresos. No vincula la devolución a un gasto anterior, no restaura un fondo concreto y no puede distinguir de forma contable una devolución de otro ingreso. Registrar una devolución ahí aumenta el neto mensual.

Como resultado, el código actual no puede cumplir por sí solo «usar ahorros de vacaciones/reformas sin reducir indebidamente la liquidez mensual ordinaria». Ingresar el pago como `EXPENSE` disminuye el balance ordinario; registrarlo como `INVESTMENT` también lo disminuye y además lo clasifica incorrectamente; no registrarlo en Economía pierde el movimiento financiero general.

## 5. Viajes: importes reales disponibles

`TripServiceItem` y `TripServiceEntity` guardan para cada servicio:

- `currencyCode` ISO 4217 (EUR por defecto).
- `totalAmountMinor: Long?` y `paidAmountMinor: Long?`.
- Una única `paymentDueDate: Long?`.
- Los demás datos de servicio y referencias a actividades/preparativos.

`TripServiceRules.hasValidStructure` valida moneda y no permite `paidAmountMinor > totalAmountMinor` cuando ambos existen. Puede existir importe pagado sin coste total conocido. Los valores monetarios usan unidades menores según los decimales ISO de la moneda; Viajes no almacena conversión ni tipo de cambio.

El resumen de Información suma servicios por `currencyCode`, no suma monedas distintas, obtiene el coste registrado como `Σ(totalAmountMinor ?: 0)`, el pagado como la suma limitada al total cuando este existe y el pendiente como `max(total - paid, 0)`. Agrupa además el coste por grupo de tipo de servicio. No hay presupuesto previsto del viaje, gastos adicionales libres, pagos con identidad propia, fechas de pago efectivas, notas por pago ni origen de fondos.

La ficha de un servicio muestra coste, pagado y pendiente. Hay un caso incompleto que debe corregirse en una fase de implementación: si `totalAmountMinor == null` y `paidAmountMinor` tiene valor, la UI sustituye el total desconocido por 0 y muestra pendiente 0. Eso no prueba que no haya saldo pendiente; el estado correcto es desconocido hasta conocer el total.

El formulario actual permite actualizar manualmente el acumulado pagado, no añadir cuotas. Por ejemplo, pasar de 150 a 350 no conserva que hubo un pago de 150 y otro de 200 ni sus fechas.

Los servicios sí tienen sincronización de metadatos mediante `trip_service` y el mecanismo ordinario. La transferencia binaria de documentos/carátulas sigue siendo parcial según ARC03; esta limitación no altera el análisis de importes.

## 6. Relación actual entre ambos módulos

`economy_movements` no incluye `tripId`, `serviceId`, identificador de pago, fondo ni categoría de origen. `trip_services` no referencia `economy_movements`. No hay relación económica entre los módulos ni forma segura de reconocer duplicados por IDs compartidos.

Los payloads de sincronización de Viajes y Economía son operaciones independientes (`trip_service` y `economy_movement`). Ambos datos se vinculan al hogar, pero no a una transacción común. Coincidencias de título, fecha e importe no son identidad válida.

Al guardar servicio, `RoomTripRepository.saveService` persiste el servicio y encola su operación dentro de una transacción Room. Al eliminar servicio/viaje se aplican tombstones a servicios y dependencias y se limpian documentos. Hoy no existen movimientos de Economía vinculados que se puedan borrar accidentalmente; el importe agregado `paidAmountMinor`, al formar parte del servicio, sí deja de estar visible al eliminarlo. La futura solución debe mantener cualquier pago real en Economía aunque desaparezca el viaje o el servicio.

## 7. Conceptos para la integración

Definiciones propuestas, que no cambian hoy el comportamiento:

- **Presupuesto previsto:** cifra de planificación manual del viaje. No es ingreso, gasto ni movimiento.
- **Coste comprometido:** total vigente de servicios contratados con importe conocido. Se mantiene en la moneda de cada servicio. Es obligación/forecast, no un gasto pagado.
- **Importe pagado:** suma de pagos individuales efectivos vinculados al servicio (más el importe legado no desglosado que se preserve al migrar). El importe del servicio no se vuelve a sumar como otro gasto.
- **Pendiente:** `max(comprometido - pagos netos vinculados, 0)` cuando el total es conocido; si el total es desconocido, mostrarlo como desconocido, nunca como cero confirmado.
- **Gasto adicional:** movimiento real de viaje que no liquida un servicio registrado. Ejemplos: restaurante, combustible o entradas no reservadas.
- **Coste total previsto:** compromisos conocidos + gastos adicionales ya registrados + estimaciones futuras explícitas si el producto decide permitirlas. No sumar «pagado» otra vez a «comprometido»: el pago es parte del compromiso liquidado.
- **Coste real pagado:** pagos efectivos de servicios + gastos adicionales efectivamente realizados, netos de devoluciones asociadas. Debe conservar la moneda y el origen financiero.

Una reserva vinculada a actividad es un solo servicio y una obligación. La actividad no genera otro gasto. Un pago parcial liquida una parte de esa obligación; no crea una segunda reserva.

## 8. Pagos parciales, correcciones y reembolsos

El esquema actual conserva solo un acumulado pagado. No puede responder quién/cuándo/cuánto se pagó en cada ocasión ni corregir una cuota de manera aislada.

La alternativa recomendada es registrar cada pago real como una transacción identificada y fechada en el libro económico común, con referencias estables opcionales a `tripId`/`serviceId`. El total pagado del servicio se deriva de pagos relacionados, más un saldo de pago histórico no desglosado que preserve el antiguo `paidAmountMinor`. No se deben inventar fechas o IDs de cuota para los datos antiguos.

Editar una transacción conserva su ID; eliminar una entrada errónea genera una retirada/tombstone conforme al patrón actual; la cancelación de servicio elimina el compromiso, no pagos reales. Una devolución es una transacción inversa explícita vinculada al pago original y, si el pago salió de un fondo, vuelve a ese mismo fondo. No se elimina el gasto original para simular una devolución.

La escritura de pago, asignación de origen y referencias asociadas tendría que ser atómica localmente, idempotente al reintentar y convergente al sincronizar. El ID de operación/pago sería la clave de deduplicación, no campos descriptivos.

## 9. Origen y contabilidad de fondos

El requisito de no reducir indebidamente el balance mensual exige distinguir la fuente del pago. Propuesta:

- Conservar la fórmula actual del balance ordinario para movimientos ordinarios.
- Mantener en el mismo subsistema de Economía una separación explícita de fondos/transferencias; los gastos financiados desde un fondo de vacaciones se muestran como salidas de ese fondo y como gastos del viaje, no como gasto ordinario del mes.
- Una salida desde presupuesto mensual ordinario sí debe continuar afectando el balance mensual ordinario.
- Las transferencias/aportaciones a un fondo no son un nuevo ingreso económico; no deben contarse una segunda vez. Un saldo de apertura es dato de saldo, no ingreso del mes.
- El saldo de cada fondo se deriva de saldo inicial explícito + aportaciones/traspasos recibidos − pagos − otros traspasos + devoluciones vinculadas. No se puede derivar del balance neto histórico actual.

Esto conserva una sola fuente de transacciones económicas y evita una segunda lista de gastos dentro de Viajes. Los informes pueden presentar por separado gasto ordinario, gasto de viaje desde fondo, presupuesto, comprometido y pagado. No se deben sumar esos renglones como si fueran categorías equivalentes sin explicar su relación.

Debe decidirse si «vacaciones y reformas» es un fondo compartido o dos fondos/envelopes independientes. Separarlos ayuda a proteger el destino de cada saldo y a responder cuánto queda para cada objetivo; compartirlo es más simple, pero no permite saber qué parte está comprometida para reformas. El código actual no contiene ninguno de los dos.

## 10. Gastos adicionales y categorías

Los gastos adicionales pueden reutilizar categorías activas de `EconomyMovementType.EXPENSE` (por ejemplo Transporte, Ocio, Compra u otras que configure la familia), guardando además un enlace al viaje y, si corresponde, al fondo/origen. No se necesita un sistema de categorías paralelo.

El módulo Economía sigue siendo responsable del registro financiero efectivo y sus históricos. Viajes aporta el contexto del viaje/servicio y navegación para consultar o crear ese movimiento. Sin una relación por ID, usar la misma categoría no basta para distinguir o deduplicar un gasto de viaje.

Los gastos de viaje no se clasifican como inversiones. «Ahorro invertido» o «Fondos» son actualmente categorías del tipo inversión; no son apropiadas para restaurante, reserva ni transporte.

## 11. Moneda

Economía es efectivamente EUR: cada movimiento usa centavos sin moneda propia y la interfaz escribe/formatea euros. Viajes acepta moneda ISO por servicio y minor units conforme a la divisa. Los importes de divisas distintas se agregan en grupos separados; no hay tipo de cambio ni consulta externa.

Recomendación: conservar para una compra extranjera el importe original y su ISO y, cuando se conozca, el importe realmente cargado en euros. La deducción del fondo en EUR usa el importe real cargado, no una cotización inventada ni la suma de moneda extranjera con euros. Para efectivo convertido, permitir registrar una equivalencia EUR informada por la persona usuaria o mantener el valor original sin contaminar las agregaciones EUR hasta disponer de una equivalencia. No usar red/cotización remota sin autorización.

## 12. Alternativas de arquitectura

### A. Libro de movimientos central de Economía con vínculos a Viajes — recomendada

Extender el movimiento económico existente con origen/fondo y referencias estables opcionales al viaje/servicio; una transacción real se guarda una vez en Economía. Los servicios mantienen el compromiso, y «pagado» se deriva de transacciones vinculadas más el importe histórico preservado. Los movimientos adicionales también son movimientos de Economía, con `tripId` y sin `serviceId`.

Ventajas: una fuente de verdad de gasto pagado; reutiliza el CRUD, categorías, tombstones y sincronización de Economía; las eliminaciones del viaje no cascaden a transacciones; protege contra doble conteo.

Costes/riesgos: migración Room no destructiva, evolución de payloads y agregaciones, clasificación explícita de fondos para no alterar el neto ordinario y compatibilidad del acumulado `paidAmountMinor`. La asociación temporal de un movimiento al servicio/viaje debe tolerar sincronización fuera de orden; el movimiento debe seguir visible en Economía aunque el padre se haya eliminado.

### B. Pagos dentro de Viajes y espejo en Economía

Crear pagos propios de Viajes y fabricar otro movimiento de Economía por cada uno.

Ventajas: campos de reserva/pago podrían quedar juntos.

Inconvenientes: dos registros de importe real, atomicidad/sync entre entidades, reintentos, borrados y conflictos más difíciles; riesgo de espejo faltante o doble. Solo sería defendible con enlace único obligatorio y transacción/protocolo de recuperación comprobados. No recomendado con el requisito de no duplicar.

### C. Mantener el acumulado actual

Permite mostrar total y pendiente, pero no historial, fondos, gastos extra ni integración con Economía. No cumple VIA16.

## 13. Presentación funcional futura

### En Viajes

El acceso rápido `costs` de VIA14 ya existe pero actualmente enruta a Información/Reservas (`routeInProgressQuickAction`). En VIA16-B puede abrir una superficie económica propia para ese viaje, sin crear otro catálogo ni duplicar reservas. La pantalla podría ordenar: presupuesto previsto y diferencia frente a compromisos; totales agrupados por moneda; servicios comprometidos con pagado/pendiente; pagos individuales; gastos adicionales por categoría; fondo/origen y saldo restante. Permitir acceso al servicio para modificar la obligación, y al movimiento para corregir el pago.

La ficha de Información conserva detalles de la reserva y fecha límite; no debe repetir otro historial editable de pagos. El resumen de costes existente puede volverse un resumen con acceso al detalle.

### En Economía

No modificar el balance de Inicio sin decisión específica. En Movimientos/Histórico, cada movimiento relacionado se consulta por su categoría y contexto «Viaje: …»; se puede filtrar por viaje. Los pagos desde fondo se muestran aparte del neto ordinario y el fondo muestra saldo/actividad propia. El histórico no debe tratar reservas pendientes como gastos reales. Las estadísticas mensuales existentes mantienen su definición para movimientos ordinarios.

## 14. Ejemplo solicitado (solo análisis)

Suposiciones del escenario: todo está en EUR, existe un fondo de vacaciones inicial de 3.000 €, la liquidez/balance ordinario del mes es 1.200 €, el presupuesto es 1.000 €, los importes de servicio son compromisos y los adicionales ya ocurrieron. No se insertan estos datos en la app.

| Concepto | Comprometido | Pagado ahora | Pendiente ahora |
|---|---:|---:|---:|
| Vuelos | 300 € | 300 € | 0 € |
| Alojamiento | 400 € | 100 € | 300 € |
| Actividad contratada | 80 € | 0 € | 80 € |
| **Servicios** | **780 €** | **400 €** | **380 €** |

Adicionales realizados: restaurante 45 € + transporte 25 € + recuerdos 30 € = **100 €**.

- Coste conocido previsto = compromisos 780 € + adicionales reales 100 € = **880 €**. No sumar los 400 € pagados otra vez: están incluidos en 780 €.
- Diferencia frente al presupuesto = 1.000 € − 880 € = **120 € disponibles**. Es proyección de lo conocido, no garantía de coste final si faltan importes.
- Salida real de fondos registrada ahora = 400 € de servicios pagados + 100 € de adicionales = **500 €**. Fondo restante = 3.000 € − 500 € = **2.500 €**.
- Si más adelante se pagan los 300 € restantes del alojamiento: los servicios quedan pagados 700 €, pendiente 80 € por la actividad. El fondo actual baja a **2.200 €**; tras pagar los 80 € que quedan, sería **2.120 €**. El balance ordinario de 1.200 € sigue en 1.200 € porque el supuesto estipula que todo sale del fondo de vacaciones.
- Si se cancela el alojamiento antes de pagar los 300 € pendientes y se devuelve íntegramente lo pagado (100 €): no se borra el pago original; se registra una devolución de 100 € enlazada y dirigida al fondo original. El compromiso baja a 380 € (vuelos 300 + actividad 80); adicionales realizados siguen siendo 100 €; proyección conocida **480 €**; quedan **520 €** del presupuesto. Fondo: 2.500 € + 100 € = **2.600 €**. Si luego se paga la actividad de 80 €, quedan 2.520 €. El balance ordinario se mantiene en 1.200 €. Cualquier penalización de cancelación sería un gasto real separado.

El modelo actual solo puede representar 780 € comprometidos, 400 € como acumulado pagado y 380 € pendientes a nivel de reservas. No puede representar los tres pagos individualmente, los 100 € adicionales asociados al viaje, fondo restante, devolución enlazada ni separación del balance ordinario.

## 15. Persistencia y sincronización futura

VIA16-B debería preservar los IDs estables, `householdId`, versiones, soft-delete y operaciones ordinarias. Pago y enlace a servicio/fondo se guardan en una única transacción local y se encolan de manera idempotente. El enlace se resuelve por ID, nunca por texto/importe/fecha. Si llega movimiento antes que viaje/servicio, el movimiento económico no se descarta ni se marca como fallido definitivo; se conserva visible y el contexto se resuelve cuando llegue la entidad. Si el viaje se elimina, el movimiento sigue en Economía.

La asignación a fondo y el efecto sobre agregados se deben calcular una sola vez. No crear a la vez un `EconomyMovement` manual y otro auto-generado desde Trip. Las transacciones de fundación/traspaso no son ingresos, inversiones ni gastos ordinarios; su política de informes se debe implementar y probar explícitamente.

El esquema vigente Room es versión 56. Cualquier cambio futuro requiere migración incremental, fixtures de migración que preserven servicios existentes y una estrategia explícita para los `paidAmountMinor` antiguos (conservarlos como paid histórico no desglosado; nunca crear pagos con fechas inventadas). Deben evolucionar los payloads y tests de `EconomySyncApplier`, `TripSyncApplier`/operación correspondiente y orden de llegada. ARC03 queda parcial; el informe no presenta como demostrada la transferencia real entre dispositivos.

## 16. Decisiones de producto pendientes

Estas decisiones afectan saldos y comportamiento observable; no se deben elegir en código sin confirmación:

1. **Fondo(s):** una bolsa conjunta «Vacaciones y reformas» o fondos separados «Vacaciones» y «Reformas». Recomendación técnica: fondos separados/envelopes porque preservan cuánto queda reservado para cada destino; es una decisión del usuario.
2. **Saldo de partida:** cómo introducir el ahorro que ya existe si hoy no está registrado: saldo inicial explícito por fondo (recomendado) y opcionalmente aportaciones futuras; no derivarlo de movimientos históricos ni inventarlo.
3. **Origen de cada pago:** ¿por defecto fondo de vacaciones, elección por pago entre fondo y liquidez ordinaria, o regla fija por viaje? Recomendación: proponer fondo de vacaciones como preselección y conservar selección explícita por movimiento. Pagos ordinarios afectan al balance ordinario; los del fondo se presentan separados.
4. **Cuándo disponer del fondo:** recomendación: únicamente al registrar un pago efectivo, no al crear presupuesto/reserva; reserva incrementa compromiso/pending, no reduce el fondo.
5. **Pagos parciales:** recomendación: cuotas individuales con importe/moneda/fecha e identidad; los valores ya guardados quedan como histórico agregado no desglosado.
6. **Cancelaciones y devoluciones:** recomendación: cancelación elimina el compromiso; devolución es movimiento enlazado que restaura la fuente original; conservar tasas de cancelación como gasto real.
7. **Moneda extranjera:** confirmar el tratamiento de efectivo si no hay cargo EUR conocido. Recomendación: guardar original + EUR real cuando existe; permitir equivalencia manual sin proveedor de cotizaciones y no sumar divisas directamente.
8. **Presupuesto vs real:** confirmar el resumen sugerido: compararlo con coste comprometido más adicionales reales, mostrar por separado pagado/pendiente y no tratar el presupuesto como movimiento.

## 17. Archivos que previsiblemente tocaría VIA16-B

La lista final dependerá de las decisiones anteriores, pero la opción A probablemente requiere:

- Dominio y persistencia de Economía: `data/model/EconomyModels.kt`, `data/local/entities/EconomyEntities.kt`, `data/local/dao/EconomyDao.kt`, `data/repository/EconomyRepository.kt`, `data/repository/RoomEconomyRepository.kt`.
- Viajes: `data/model/TripModels.kt`, `data/local/entities/TripEntities.kt`, `data/local/dao/TripDao.kt`, `data/repository/TripRepository.kt`, `data/repository/RoomTripRepository.kt`.
- DB y compatibilidad: `data/local/database/CasaDatabase.kt`, `data/local/database/DatabaseMigrations.kt`, esquema Room versionado y `CasaMigrationTest.kt`.
- Sincronización existente: `sync/EconomySyncPayload.kt`, `sync/EconomySyncApplier.kt`, `sync/TripSyncPayload.kt`, `sync/TripSyncApplier.kt`, `sync/DefaultSyncEngine.kt` si se añade una operación/entidad separada.
- Estado y presentación: `ui/economy/EconomyViewModel.kt`, `EconomyScreen.kt`, `EconomyMovementScreens.kt`, `EconomyHistoryScreen.kt`, y `ui/trips/TripDetailScreen.kt`, `InProgressTripContent.kt`.
- Pruebas de modelo, repositorio/Room, migración, sincronización idempotente y orden adverso, borrado, pago parcial, devolución y cálculos por origen. Informe adicional y actualización del resumen VIA16.

No hay motivo para añadir dependencias externas ni un segundo sistema de categorías.

## 18. Cierre

El código disponible no permite integrar viajes en los fondos o en los gastos mensuales sin cambiar el modelo: el coste/pagado de reservas no es una transacción económica, y Economía no registra cuenta, fondo ni viaje. La recomendación es una fuente de verdad compartida en Economía con enlaces estables desde viajes y separación explícita de fondos, preservando los movimientos ordinarios actuales. Antes de VIA16-B deben resolverse las ocho decisiones de la sección 16. VIA16-B no se inicia en esta intervención.
