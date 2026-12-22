# ARC02-R1 + VIA07-R6 — Informe de cierre

Fecha: 2026-12-21  
Referencia solicitada: `69f5b75db00b3cdcf2e021a22c3354427e9c63b4`  
Resultado: **PARCIAL**

## Objetivo y alcance

Cerrar la conservación del borrador de carátula, el encuadre 3:1 compartido por formulario/listado/ficha, el coste de decodificación y caché, los estados de imagen, accesibilidad del editor, la compensación de adjuntos no confirmados, la apertura autorizada de documentos y el rechazo de ediciones obsoletas. Se mantuvo el almacén ARC02 existente y no se añadió transferencia binaria, ARC03, migraciones destructivas ni cambios en módulos ajenos. No se hizo commit ni push.

Defectos confirmados en el código inspeccionado: bytes/Bitmap del borrador residían en estado composable no durable mientras ID/encuadre se guardaban por separado; la presentación derivaba cada tamaño directamente de la fuente; las importaciones recién hechas podían quedar huérfanas en retornos rechazados; el fallo de abrir una aplicación compatible se manejaba fuera del punto real de `startActivity`; y una edición de viaje existente podía pasar sin versión esperada.

Antipatrones pertinentes consultados por IDs reales: F02, F07, F09; A03, A08, A10; D02, D24; P01, P18, P24; S15, S16, S20, S21; T01, T07, T08. Se aplicaron por relación con acciones/errores, borradores, objetivos táctiles, compensación Room/filesystem, bitmaps/caché, validación de archivos y evidencia funcional/visual.

## Correcciones

- **CAR01:** borrador de foto en archivo privado temporal dentro de `filesDir/trip-attachments`, referenciado por ID; la imagen no se serializa en Bundle/SavedState/`rememberSaveable`. Se conservan aparte las transformaciones y el ID. Al editar, el adjunto anterior se mantiene hasta que el nuevo se confirme; cancelar o quitar no altera anticipadamente el viaje persistido. La limpieza de temporales evita borrar un borrador activo en el proceso.
- **CAR02:** se genera una representación derivada del recorte aprobado a proporción 3:1 y la usan formulario, tarjetas y ficha. El ajuste conserva fuente y parámetros, evitando recodificar repetidamente una versión recortada.
- **CAR03:** carga muestreada a la resolución solicitada, render derivado y LRU de 24 MiB con clave por identidad, encuadre y ancho. La composición no recicla bitmaps compartidos por caché; el bitmap propio del diálogo se libera al salir.
- **CAR04:** la imagen local distingue carga, disponible, ausente, dañada y error; no presenta ausencia durante la carga. Los fallos conservan alternativas y las imágenes no disponibles no se anuncian como válidas.
- **CAR05:** se mantienen gestos y se agregan acciones DomesticIcons con descripciones para acercar, alejar, desplazar y restablecer. «Quitar» es texto visible. La aserción instrumentada mide `touchBoundsInRoot`, no solo el dibujo del icono, y exige al menos 48 dp.
- **ARC02.07:** `saveTrip` compensa la importación final si el guardado devuelve rechazo/null, falla o se cancela; conserva el archivo solo después de confirmar persistencia. El borrador se elimina tras el éxito y en cancelación explícita. Los borrados son idempotentes y los callbacks de conflicto conservan el borrador.
- **ARC02.08:** el repositorio resuelve el documento por ID y valida hogar, viaje/servicio activo, relación, metadata, existencia y SHA-256 antes de entregar URI local. La interfaz maneja las excepciones de `startActivity` en el lugar real de apertura con errores recuperables.
- **Ediciones obsoletas:** Room rechaza editar viaje existente con `expectedVersion == null`; alta sigue permitida y edición con versión coincidente continúa funcionando. El conflicto no descarta el borrador visual.

## Evidencia ejecutada

- AVD: `Medium_Phone_API_36.0` (API 36), serial ADB `emulator-5554`; estado `device`. `/data`: 16 GB total, 14 GB disponibles. No se usó `wipe`, no se modificaron locks/snapshots y no se conectó ni alteró teléfono físico.
- Regresión aislada `TripCoverPanoramaTest`: terminó 2/2. Comprueba fuente vertical, horizontal y cuadrada con salida 600×200, accesibilidad y acciones de zoom/pan/reset, además de área táctil ≥48 dp.
- La primera ejecución del nuevo test falló al medir bounds visuales; se cambió la medición a bounds táctiles efectivos. La siguiente detectó un valor esperado incorrecto tras restablecer el zoom a 1.0; se corrigió el test conforme al límite funcional. La tercera ejecución y la suite final pasaron. No se cambió producción para ocultar el fallo del test.
- Test de editor de viaje: pasa comprobando textos y botón visibles para verde/morado/ultramar y claro/oscuro. No es inspección manual de capturas.
- Tests instrumentados añadidos: borrador privado sobrevive al barrido mientras se retiene y puede cancelarse; apertura de documento exige asociación de servicio activa; edición sin versión se rechaza; encuadre panorámico y controles accesibles.
- Suite final: `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest`, `verifyIconography`, `verifyStringEncoding`, `lintDebug` y `connectedDebugAndroidTest` finalizaron con BUILD SUCCESSFUL. El runner anunció 110 tests, 2 omitidos (tests E2E que requieren peer real) y 0 fallos.
- APK `app/build/outputs/apk/debug/app-debug.apk` (33 889 052 bytes, 2026-12-21 19:40) instalada con éxito en `emulator-5554`, iniciada con `monkey`; proceso observado y sin `FATAL EXCEPTION`/ANR en los logs consultados.
- `git diff --check`: pendiente de repetición tras esta documentación; las advertencias LF→CRLF previas no indicaban whitespace inválido.

## Pendiente y límites

No se ejecutó manualmente el recorrido completo en la UI real de seleccionar foto, recrear pantalla/proceso, guardar, cambiar y cancelar, quitar, reiniciar y confirmar persistencia en los tres grupos de viajes. Las seis combinaciones de tema/brillo pasaron aserciones de UI, pero sus capturas no se inspeccionaron visualmente. Tampoco se verificaron manualmente un archivo de carátula ausente/dañado en cada superficie ni la migración con datos personales; no se alteraron datos para probarlo. Los dos E2E de sincronización con peer real permanecen omitidos y ARC03/transferencia binaria está fuera de alcance.

Por estos límites no se declara cierre visual/end-to-end **CONSEGUIDO**. No existe bloqueo del AVD: el pendiente principal es recorrido e inspección manual de la interfaz y una prueba E2E con peer disponible.

## Cierre de continuación (2026-12-21)

**RESULTADO: CONSEGUIDO para ARC02-R1/VIA07-R6 en su alcance local.** No incluye la transferencia binaria entre dispositivos (ARC03), expresamente fuera de alcance. Las dos pruebas E2E de sincronización que requieren un peer real siguen omitidas; no se consideran superadas ni bloquean el comportamiento local de carátulas.

- Causa del fallo de selección: `BitmapFactory.decodeStream` devuelve `null` normalmente al ejecutarse con `inJustDecodeBounds = true`. El código trataba ese resultado esperado como error antes de leer las dimensiones. Ahora se valida por separado que el stream se abra y luego se inspeccionan `outWidth/outHeight`. Se añadió `pickerImageBoundsProbeDoesNotTreatExpectedNullDecodeAsUnreadable`.
- Reproducción real en `Medium_Phone_API_36.0` (`emulator-5554`): Photo Picker → imagen → diálogo «Ajustar carátula» → «Usar foto» → previsualización en el formulario. Se guardó un viaje de QA y la carátula apareció en su ficha; tras `force-stop` y nuevo arranque, el viaje y la carátula continuaron visibles.
- En la primera repetición global fallaron `ModuleIconTest.moduleNavigation` y `VisualAuditTest.illustratedRoutes`: el nodo «Nuevo viaje» estaba en el árbol semántico no fusionado y los matchers lo buscaban en el fusionado. Se corrigieron los matchers, sin cambiar la UI de producción. La suite completa repetida pasó.
- Verificación final: `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (103/103), `verifyIconography`, `verifyStringEncoding`, `lintDebug` y `connectedDebugAndroidTest` (111 tests, 2 omitidos por requerir peer E2E real, 0 fallos). `git diff --check` no detectó whitespace inválido; Git solo mostró avisos habituales LF/CRLF.
- APK final instalada e iniciada en el AVD; `MainActivity` quedó reanudada y el proceso activo, sin `FATAL EXCEPTION` ni ANR en la ventana revisada. AVD con 16 GB en `/data`, sin wipe ni cambios en dispositivos físicos.
- La matriz de temas/brillo continúa validada mediante aserciones instrumentadas; no se afirma inspección manual de capturas para las seis combinaciones. No se repitió E2E de sincronización por falta de un segundo peer autorizado. La conservación después del reinicio se comprobó para una carátula ya guardada; no se simuló muerte del proceso en mitad de la interacción del Photo Picker.

## Continuación CAR10 + VIA07 (2026-12-21)

**RESULTADO: CONSEGUIDO para CAR10, VIA07.01 y VIA07.02.** No se modificó el catálogo de preparación. El viaje Berlín del usuario no se abrió, editó ni eliminó; la prueba manual de fechas se hizo en el viaje separado `VIA07_date_QA`.

- **CAR10, causa:** con `inJustDecodeBounds = true`, `BitmapFactory.decodeStream` puede devolver `null` aunque haya leído correctamente las cabeceras. El código anterior confundía ese comportamiento normal con un stream ilegible. Ahora se valida la apertura de `ContentResolver.openInputStream(uri)` por separado del sondeo de dimensiones. Se mantienen los límites de dimensión/tamaño y las validaciones de seguridad.
- **CAR10, prueba real:** en `Medium_Phone_API_36.0` (`emulator-5554`) se generó una captura PNG en almacenamiento compartido y se eligió desde la pestaña Fotos del Photo Picker nativo. La URI del proveedor de contenido abrió el recortador y «Usar foto» mostró la previsualización del formulario. No se observó el error. Pruebas instrumentadas adicionales decodifican URI de MediaStore PNG y JPEG mediante ContentResolver. El test automatizado no sustituye la selección manual.
- **VIA07.01:** hint cambiado a «Ciudad o país»; el alta nueva conserva el destino vacío.
- **VIA07.02, causa:** la UI mantenía fechas como epoch-day `Long`, pero las convertía a decimal antes de llamar a `TripsViewModel.saveTrip`. El ViewModel intentaba parsear ese decimal como ISO `LocalDate`; el `runCatching` ocultaba el error y convertía la fecha a `null`. El callback y ViewModel ahora pasan `Long?` directamente. Room y los consumidores mantienen epoch-day.
- **VIA07.02, recorrido:** en un alta QA se eligieron martes 22 y jueves 24 de diciembre de 2026; el formulario mostró ambos días y «Duración: 3 días». Después de guardar, la tarjeta mostró `22 – 24 de diciembre de 2026`, no «Fechas pendientes». El viaje QA se guardó separado y no alteró el viaje Berlín existente.
- Regresión Room añadida para verificar entrada, entidad persistida, flujo observado, estado UPCOMING, duración inclusiva y etiqueta. Añadidas regresiones del sondeo de cabeceras y de URI MediaStore PNG/JPEG.
- Suite final: `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest`, `verifyIconography`, `verifyStringEncoding`, `lintDebug` y `connectedDebugAndroidTest`: `BUILD SUCCESSFUL`. El XML final del AVD registra 113 tests, 2 omitidos, 0 fallos y 0 errores. Las dos omitidas requieren un peer real para sincronización y no se cuentan como superadas. `git diff --check` pasó; Git solo advirtió conversión LF/CRLF.
- APK debug reinstalada tras las pruebas y arrancada mediante `MainActivity`; se observó PID activo. El logcat revisado no contiene `FATAL EXCEPTION` ni ANR.

Alcance de CAR10: se cubrieron PNG/JPEG y un proveedor real del AVD. La importación reencoda la foto y elimina metadatos EXIF; no se añadió permiso persistente ni acceso general a galería. No se afirma haber probado manualmente todos los proveedores o formatos posibles.
