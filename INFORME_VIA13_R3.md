# INFORME VIA13-R3

## Resultado

Implementación completada; validación en dispositivo pendiente. El apartado Información ahora utiliza registros de texto libre independientes de servicios, reservas y Economía.

## Cambios

- Añadido el modelo `TripInformationItem` con nombre, texto, orden, identidad estable y versión.
- Añadida persistencia Room mediante `trip_information` y migración incremental no destructiva 60→61. Los registros antiguos no se convierten; el apartado nuevo comienza vacío.
- Implementadas creación, edición, borrado lógico y ordenación manual por arrastre. Las escrituras locales y la encolación de sincronización se realizan dentro de la transacción existente.
- Añadido el payload y applier de sincronización con validación de hogar/viaje, resolución de conflictos, dependencia del viaje y tratamiento idempotente de operaciones.
- La ficha y el apartado nuevo muestran exclusivamente las entradas de texto libre. Los antiguos accesos de interfaz a servicios desde Información y los accesos rápidos de reservas/alojamiento se retiraron. Costes, pagos y servicios de Viajes permanecen disponibles en sus recorridos propios.
- Actualizadas las normas permanentes de continuidad y la documentación económica de viajes para que Información no genere ni modifique datos financieros.

## Conservación de datos

No se ejecuta migración funcional de servicios antiguos ni se crean entradas a partir de sus campos. Se conservan las tablas y datos heredados de servicios y documentos porque siguen teniendo dependencias técnicas con costes, movimientos económicos, adjuntos y sincronización. No se ofrece interfaz de recuperación del antiguo apartado Información. No se modifican movimientos, actividades, preparativos, equipaje, carátulas ni preferencias.

## Validación

- `compileDebugKotlin`: correcto.
- `testDebugUnitTest`: correcto.
- `assembleDebugAndroidTest`: correcto; las pruebas instrumentadas compilan, pero no se ejecutaron en dispositivo.
- `assembleDebug`, `verifyStringEncoding`, `verifyThemeIntegration`, `verifyIconography` y `lintDebug`: correctos.
- `git diff --check`: correcto; Git solo mostró avisos de conversión LF/CRLF.
- Se añadieron pruebas para migración, persistencia/orden/borrado, sincronización y UI. La ejecución instrumentada y la inspección visual real quedan pendientes: esta sesión no tiene `adb` disponible ni un emulador accesible. No se declara validación visual ni sincronización entre dispositivos.
- Lint completó, aunque el informe muestra un aviso preexistente de incompatibilidad API en comprobaciones personalizadas de Compose; esas comprobaciones se omiten por la herramienta, no por el cambio de VIA13-R3.

## Artefactos

- APK debug: `app/build/outputs/apk/debug/app-debug.apk`.
- APK de instrumentación compilado: `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`.

## Limitaciones

La interfaz instrumentada requiere ejecutarse en un emulador/dispositivo para validar gestos de reordenación, presentación y recorrido manual. La compatibilidad del código de sincronización está cubierta por compilación y pruebas añadidas, pero no se ha demostrado una transferencia real entre instalaciones en esta intervención.
