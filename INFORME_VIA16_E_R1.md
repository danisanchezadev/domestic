# VIA16-E-R1 — Consolidación económica y simplificación de Viajes

## Resultado

**PARCIAL.** La implementación, las verificaciones locales y la generación del APK finalizaron. La suite instrumentada se compiló, pero no pudo ejecutarse porque no hay AVD configurados ni dispositivo ADB accesible. No se afirma inspección visual real ni sincronización entre instalaciones. El commit y push de esta intervención se registran en la sección de publicación.

## Cambios consolidados

- Todas las operaciones nuevas de Viajes usan EUR y céntimos enteros. No hay moneda ni equivalencia pendiente en los formularios de alta. Los movimientos vinculados en monedas distintas de EUR no se editan de modo que sus importes históricos puedan reinterpretarse como euros.
- Los servicios legacy en otra moneda se conservan sin conversión. Su cambio explícito a EUR se bloquea cuando existen pagos declarados o movimientos asociados, evitando presentar un pago histórico como un importe EUR. En un servicio histórico sin pagos se permite corregir el coste de forma explícita.
- Room valida que `amountCents` y el importe EUR de Viajes coincidan exactamente y rechaza asociar un pago nuevo en EUR a un servicio histórico no EUR. La misma validación se conserva al editar movimientos vinculados y al vincular movimientos existentes.
- «Gastos del viaje» es una tarjeta principal de la ficha para los tres estados del viaje. Se retiró su duplicación del menú secundario y del panel de accesos rápidos; los valores `costs` que pudieran persistir en preferencias antiguas ya no se muestran.
- Se mantienen pagos, gastos adicionales y devoluciones como movimientos extraordinarios de Economía, con una sola identidad financiera y asociación al viaje. Las regularizaciones históricas derivan su parte reconciliada de movimientos activos, no del contador legacy del servicio.
- Se corrige el doble conteo de pagos de servicios cancelados: el pendiente contractual es cero y sus pagos netos aparecen una sola vez como coste efectivo.
- El cálculo de Viajes reutiliza las contribuciones centrales de Economía para topes y fechas de devolución. Si una devolución llega antes que su original se marca como pendiente, no como conflicto; excesos, originales inválidos y fechas incoherentes se distinguen como inconsistencias y dejan los totales marcados parciales.
- La vinculación de un movimiento ordinario exige confirmación explícita de reclasificación, preserva el identificador y la fecha efectiva original; no permite cambiar esa fecha para eludir reglas de devoluciones.
- Se conserva el acceso a la consulta/corrección de registros históricos. No se crean movimientos automáticamente al consultar, editar o sincronizar datos antiguos. El efectivo de viaje se registra como un gasto EUR ordinario asociado al viaje; las compras pagadas con ese efectivo no deben registrarse de nuevo.
- Los reembolsos de movimientos históricos en otra moneda conservan su importe/moneda fuente y requieren el importe EUR efectivo antes de guardar en Economía. Los importes de Viajes se suman en su moneda fuente, no se confunden con el equivalente contable EUR.

## Reglas y datos preservados

- Los servicios representan compromisos, no pagos. El pago efectivo es un movimiento económico aparte.
- Pagado conocido = pagos netos efectivos + importe histórico declarado todavía no regularizado. La regularización no cambia el total pagado ni vuelve a descontar ahorro.
- Pendiente conocido = coste del servicio menos pagos efectivos netos y parte histórica no regularizada; se limita a cero. Cancelar un servicio deja el compromiso pendiente en cero, pero no borra pagos reales ni inventa devoluciones.
- Coste adicional = movimientos de viaje no asociados a un servicio, netos de devoluciones. Un servicio cancelado aporta sus movimientos efectivos a esta magnitud una sola vez.
- Todas las cifras de monedas legacy siguen separadas. Un movimiento nuevo no EUR se rechaza; no se hacen conversiones ni se interpreta un importe extranjero como EUR.
- No se añadió migración Room. Se conservan las columnas y campos legacy de presupuesto/regularización por compatibilidad y por protección de datos, pero el presupuesto no tiene formularios, cálculos, observadores ni escrituras funcionales.
- El valor `legacyPaidReconciledMinor` permanece inerte por compatibilidad; la fuente derivada de regularización son los movimientos activos con `legacyServicePaidMinor`.

## Pruebas añadidas o reforzadas

- Pruebas unitarias de pago histórico más pago nuevo y regularización idempotente, servicios cancelados con devolución, resolución de pagos antes desconocidos, reembolso recibido antes de su original y exceso de devolución limitado/advertido.
- Pruebas instrumentadas de repositorio para EUR obligatorio, regularización idempotente, no aumento de excesos, corrección progresiva, rechazo de edición del original tras una devolución, confirmación de reclasificación y preservación de pagos legacy al intentar cambiar un servicio de GBP a EUR.
- Se conservan las pruebas existentes de payload, migración y sincronización; estas verifican aplicación local/lógica, no una transferencia real entre dispositivos.
- Prueba DAO instrumentada añadida para conservar en la consulta del viaje el tombstone del gasto original cuando aún tiene una devolución activa; prueba de integración añadida para rechazar la reclasificación a EUR de un servicio con pagos históricos.

## Validación y limitaciones

- `testDebugUnitTest`: completado correctamente tras corregir tres expectativas/cálculos detectados en la primera pasada. La pasada exitosa incluyó el código final de producción y terminó en 14 min 7 s.
- `verifyStringEncoding`, `verifyThemeIntegration` y `verifyIconography`: completados correctamente.
- `assembleDebug`: completado correctamente con el código final de producción. `assembleDebugAndroidTest` y `lintDebug`: completados correctamente después de corregir el tipo usado en una prueba instrumentada.
- Una pasada consolidada posterior a los últimos cambios de validación completó `testDebugUnitTest`, los tres verificadores, `assembleDebug`, `assembleDebugAndroidTest` y `lintDebug`: BUILD SUCCESSFUL, 19 min 30 s.
- En la revisión final, una pasada detectó un fallo en `canceledServicePaymentsAndRefundsCountOnceAsNetTripCost`: el fixture no marcaba el movimiento como regularización del pago histórico que representaba. Se corrigió el fixture añadiendo `legacyServicePaidMinor` al movimiento; no se cambió la regla de producción ni se debilitó la aserción. `testDebugUnitTest` pasó (167 tests) y la ejecución consolidada posterior de `testDebugUnitTest verifyStringEncoding verifyThemeIntegration verifyIconography assembleDebug assembleDebugAndroidTest lintDebug` terminó en BUILD SUCCESSFUL.
- El ejecutable SDK ADB se encontró en `C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools\adb.exe`; el daemon inició, pero `adb devices -l` no terminó tras mostrar el encabezado. `emulator.exe -list-avds` terminó correctamente y no devolvió AVD configurados. No se usó dispositivo físico ni se borraron o modificaron datos.
- Por lo anterior, no se ejecutó `connectedDebugAndroidTest`, no se realizó revisión visual manual en teléfono/tablet y no se probó sincronización real entre dos instalaciones. La compilación de instrumentación no sustituye esas pruebas.
- La primera pasada tardó casi 12 horas de tiempo de proceso registrado por Gradle (con actividad CPU) y terminó con tres fallos; una segunda pasada completa corrigió y superó esos tests. `jcmd` no pudo adjuntarse por acceso denegado, por lo que no se usó para diagnosticar el compilador.
- APK debug generado en `app/build/outputs/apk/debug/app-debug.apk` (78,452,880 bytes; 31-12-2026 12:39 local; SHA-256 `1A39129F41A68E0EAAB914C2A0F7A5B0BE53D25FD524DA7B3A88DAADEFC92FDE`). Corresponde a la ejecución consolidada final.
- La protección de Economía mediante clave, la moneda general y VIA16-F quedan fuera del alcance.

## Publicación

`git diff --check` terminó correctamente. La implementación se publicó en `cffb7d9740e1e5ce6ef82b484e1d90b8a2e67dba`; la referencia fue verificada en `origin/main`. Esta anotación documental se publica en un commit posterior.
