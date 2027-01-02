# INFORME_PLA06_A_R1

## Resultado

Se corrigió el guardado parcial de capturas y se añadió una operación compartida para guardar una actividad y sus cambios de capturas dentro de una transacción Room. No se añadió interfaz ni se modificó el esquema Room 64.

## Defectos y correcciones

- **Guardado múltiple (P1):** `add()` ya no comunica un rechazo con un `return false` después de escrituras. Valida primero identidades, archivos y propietario; las validaciones sensibles a concurrencia se repiten en la transacción. Todo rechazo posterior a iniciar escrituras aborta mediante excepción, de modo que Room revierte asociaciones y metadatos. Los errores de base de datos se propagan y `CancellationException` no se absorbe.
- **Actividad y capturas no atómicas (P1):** Planes y Viajes aceptan `ActivityCaptureChanges` opcional. Con él, actividad, cola de sincronización existente, asociaciones y metadatos se escriben en la misma transacción. Sin cambios de capturas, se conserva el camino anterior.
- **Cambios de formulario:** se representan capturas conservadas, añadidas, sustituidas y eliminadas, con versiones esperadas para detectar conflictos. Las conservadas no se reescriben; sustituciones mantienen identidad y posición; nuevas capturas se anexan. Un conflicto rechaza el conjunto completo.
- **Archivos:** los borradores se verifican y bloquean frente a descarte mientras se confirman. No se elimina físicamente un archivo en la transacción. Tras confirmar, la limpieza se intenta de forma no bloqueante; si falla, queda el marcador persistido para reintento. Un fallo de Room conserva los archivos provisionales y las referencias previas.
- **Consultas:** la proyección conjunta de contadores comprueba que los metadatos de archivo pertenecen al hogar de la actividad propietaria, de forma consistente con las lecturas individuales.

## Validación

La ejecución final de `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug` finalizó correctamente. Las pruebas unitarias se ejecutaron. Las pruebas instrumentadas compilaron, pero no se ejecutaron: ADB no pudo iniciar/conectar con el servidor (`could not read ok from ADB Server`, `cannot connect to daemon`; el dispositivo ya constaba como `emulator-5554 unauthorized`). No se borraron datos ni se restableció el emulador. Por ello, el rollback SQL está cubierto por pruebas añadidas, pero no se verificó en dispositivo en esta sesión.

No se instaló ni lanzó la aplicación. La APK de esta entrega permite revisión, pero no se declara validación visual o instrumentada.

## Límites pendientes

- PLA06-C sigue siendo responsable de sincronizar el contenido binario y las asociaciones de capturas. No se publican operaciones nuevas de capturas y no se afirma sincronización efectiva.
- Sigue pendiente la eliminación lógica/limpieza de asociaciones cuando la eliminación del propietario llega desde otro dispositivo.
- La migración 63→64 no se ejecutó instrumentadamente en esta sesión.
- La limpieza física posterior a una confirmación es reintentable; su ejecución no forma parte del éxito transaccional del guardado.

## Entrega

La APK se generó desde el mismo árbol de fuentes validado por Gradle. Se consignarán aquí el SHA publicado y el SHA-256 de la APK después del commit y la verificación remota.
