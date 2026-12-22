# Informe ARC02-R2 + VIA07-R7

Fecha: 22-12-2026  
Referencia base: `12ce0594fc4c6e6104266957d85cf32deb36ffab`  
Estado: **CONSEGUIDO**

## Alcance

Cierre local de carátulas de viajes: límites de recorte (CAR06), ciclo de vida de borradores (CAR07), resolución/caché (CAR08) e integridad ante edición concurrente (CAR09). Se preservaron CAR10 y VIA07.01/VIA07.02. No se modificaron el catálogo de preparación, ARC03, módulos ajenos ni el viaje Berlín. No se cambió esquema Room ni se añadió transferencia binaria.

## Cambios

- `TripCoverPicker.kt`: calcula límites de movimiento con dimensiones reales, proporción de salida 3:1 y zoom. El gesto y los controles usan el mismo límite, acotado también al render. La resolución de decodificación se deriva del recorte de salida y del zoom, con máximo por lado; el render no amplía una fuente por encima de sus píxeles disponibles.
- `TripModels.kt` y `RoomTripRepository.kt`: centralizan límites compatibles para encuadres persistidos y validan valores recuperados.
- `TripAttachmentStore.kt`: se retiró la protección solo en memoria de borradores. Leer/conservar renueva una lease finita; la limpieza puede retirar huérfanos expirados tras una muerte del proceso sin borrar leases renovadas.
- `TripsScreen.kt` y `TripEditorConflict.kt`: edición basada en versión esperada y reconciliación por campo. Valores no tocados adoptan la versión remota; cambios explícitos del usuario, incluidos añadir/sustituir/quitar/reencuadrar carátula y borrador pendiente, se conservan para reintentar contra la versión actual. La operación obsoleta no reemplaza silenciosamente cambios remotos.
- Regresiones añadidas en `TripEditorConflictTest.kt`, `TripCoverPanoramaTest.kt`, `TripAttachmentStoreTest.kt` y `TripsDashboardUiTest.kt`.

## Evidencias y validación

- Recorte vertical: test de regresión confirma que se alcanzan ambos extremos y que no aparecen píxeles vacíos. También comprueba que una fuente pequeña no se sobredimensiona en el bitmap renderizado.
- Borradores: pruebas instrumentadas cubren renovación/lectura de lease, recuperación por un nuevo store, expiración y rechazo/limpieza del borrador expirado.
- Conflicto: tests unitarios comprueban cambios en campos no relacionados y las intenciones de carátula no modificada, añadida/reemplazada, eliminada y reencuadrada. `staleTripEditKeepsLocalChangesAndReloadsUntouchedRemoteFields` comprueba en UI que un dato local editado sobrevive al conflicto y los campos no tocados adoptan el último estado remoto.
- AVD explícito `emulator-5554` (Pixel Tablet API 36; no se enviaron comandos al dispositivo físico): se escogió una captura PNG mediante Photo Picker nativo, abrió el recortador, se guardó y se mostró como carátula. Se comprobó quitar y guardar, seleccionar de nuevo y guardar, y cierre forzado/reinicio en frío con recuperación de hogar, viaje, fechas y carátula. Se editaron las fechas del viaje QA a 23, 21 y 22 de diciembre de 2026 y se confirmó en pantalla la carátula en `En preparación`, `Realizados` y `En curso`, respectivamente. Capturas en `qa/arc02-r2/`.
- Capturas de `TripCoverCropDialog` para verde, morado y ultramar, en claro y oscuro, inspeccionadas visualmente: texto/controles legibles, contraste coherente, encuadre 3:1 y sin recortes visibles. El contenido usado para estas capturas es una imagen de prueba de color uniforme; no se presentan como evidencia de la calidad visual de seis fotografías distintas.
- La ficha persistida con carátula fue inspeccionada en `En curso`; la tarjeta con carátula también se inspeccionó en `En preparación` y `Realizados`.
- Tras la última modificación de código, Gradle local ejecutó `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, `:app:testDebugUnitTest`, `:app:verifyIconography`, `:app:verifyStringEncoding` y `:app:lintDebug`: **BUILD SUCCESSFUL**. La suite instrumentada directa por ADB en el AVD había terminado con 118 tests, 0 fallos antes de este chequeo final; no cambió código después de esa ejecución.
- `git diff --check`: pasa; solo aparecen avisos de conversión LF/CRLF de Git.

## Limitaciones

- Al matar el proceso con el recortador abierto, al relanzar se abrió la pantalla principal; el borrador no comprometido no se restauró en la interfaz. Se descarta de forma segura: la lease finita permite limpiar huérfanos expirados y las pruebas instrumentadas verifican la limpieza tras expirar. No se esperó 24 horas para observar el borrado del archivo de ese recorrido. La carátula previamente guardada permaneció intacta. La edición pendiente se puede volver a iniciar desde el selector, pero el encuadre que no se había confirmado se pierde.
- La preferencia `Mostrar carátula` de En curso se desactivó manualmente y la imagen desapareció de la tarjeta; al reactivarla, la imagen volvió. Se dejó la preferencia activa al terminar. No se repitió esta alternancia en los otros grupos.
- Un `connectedDebugAndroidTest` ejecutado sin selector de dispositivo detectó también el teléfono físico K10C y se interrumpió al inicio. No se usó ese teléfono para interactuar con Domestic ni se modificaron sus datos. Las pruebas válidas posteriores se dirigieron expresamente a `emulator-5554` mediante ADB.
- La carátula se mantiene local y no se sincroniza en bytes; los backups existentes no incluyen el almacén privado de carátulas. Esto no es un defecto introducido en esta fase y la sincronización binaria sigue fuera de alcance.

## Resultado

**CONSEGUIDO** para ARC02-R2 + VIA07-R7: se corrigieron los defectos CAR06–CAR09, se comprobaron los recorridos de carátula en AVD y se inspeccionó el editor en seis combinaciones visuales. La pérdida de un recorte aún no confirmado tras muerte de proceso es un descarte temporal acotado y probado por lease; los datos de carátula ya guardados se conservan. Se mantienen las limitaciones preexistentes de sincronización binaria y backup local.

## Calidad

Antipatrones pertinentes consultados: F09 (conservar borrador ante fallo), D01/D02/D05/D24 (persistencia, compensación, concurrencia y sustitución segura), P18/P24 (decodificación y caché acotada), T01/T07/T08 (recorrido real, causa raíz e inspección visual). No se añadieron dependencias ni iconos.

