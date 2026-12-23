# Informe ARC02 — Almacenamiento local de adjuntos

Estado: PARCIAL. El código y APKs compilan y la suite unitaria pasa; migración/almacén instrumentados y revisión visual no pudieron ejecutarse porque los AVD disponibles no arrancan. No incluye transporte remoto.

## Cambios realizados

- Conserva `TripAttachmentStore` como almacén único en `filesDir/trip-attachments`; no se añadió un segundo almacén.
- Importa por bloques en `.part`, controla 25 MiB, cierra y sincroniza el archivo, valida antes de publicarlo y calcula SHA-256. Usa IDs UUID locales, no rutas absolutas como identidad.
- Validación de imágenes: formatos detectados por firma JPEG/PNG/WebP/GIF, MIME coherente, dimensiones limitadas a 20 000 por lado/80 MP y decodificación muestreada a un lado máximo de 2048 px. Formato no soportado o corrupción se rechazan.
- Validación PDF: firma `%PDF-`, mínimo de longitud y marcador `%%EOF` entre los últimos 2 KiB. Es una comprobación estructural superficial, no una certificación de seguridad. No se ejecuta contenido activo.
- La verificación SHA-256 ocurre al importar y abrir; se cachea por referencia, longitud y `lastModified` para evitar rehash de cada recomposición. Los listados de documentos verifican en IO, con caché.
- Room v51→v52 añade entidad reutilizable `trip_attachments`, referencia local del viaje y campos de encuadre; mantiene la tabla existente de documentos y añade asociación/estado cleanup. Migra cada documento conservando metadatos/archivo y normaliza referencia al UUID que el importador anterior utilizó como nombre físico.
- Eliminaciones locales y tombstones remotos marcan asociaciones y limpieza pendiente. Fallo de borrado físico no revierte ni reporta fallido el borrado lógico; reintentos idempotentes y barridos acotados de pendientes, temporales y adjuntos huérfanos se ejecutan al observar viajes/servicios/documentos.
- Apertura de documentos verifica hash y pasa por FileProvider. La interfaz indica que los documentos solo están disponibles en este dispositivo.

## Compatibilidad y riesgos

- No se elimina ni reescribe `TripEntity.coverImageBase64`; se conserva en guardados y actualizaciones remotas. La migración de sus datos históricos queda pendiente de inspección real.
- Las copias existentes incluyen credenciales/operaciones JSON, no los bytes privados. Al restaurar en otro dispositivo los metadatos pueden existir sin contenido; se mostrarán como no disponibles. No se modificó el sistema global de backups.
- Room y filesystem no son una transacción atómica. Se usa staging + metadatos + compensación y limpieza diferida, pero una interrupción puede dejar temporal o binario huérfano hasta el barrido acotado (mínimo 24 h para huérfanos).
- PDF header/EOF no detecta todo contenido malicioso o formato malformado; solo comprueba compatibilidad básica. No se afirma que los archivos sean seguros.
- Transferencia, recepción, reanudación, deduplicación entre dispositivos y confirmación de hashes remotos quedan para ARC03.

## Pruebas añadidas / ejecutadas

- `:app:assembleDebug`: PASÓ; APK generado.
- `:app:testDebugUnitTest`: PASÓ, 103 tests, 0 fallos, 0 errores, 0 omitidos.
- `:app:verifyIconography` y `:app:verifyStringEncoding`: PASARON después de la última modificación.
- `:app:assembleDebugAndroidTest`: PASÓ; compiló el APK instrumentado con regresiones de firma/contenido, hash alterado, migración 51→52 y preservación de carátula local ante actualización remota.
- `:app:connectedDebugAndroidTest`: intentado y no ejecutado; Gradle devolvió `No connected devices!`.
- `git diff --check`: PASÓ; Git solo informó avisos de conversión LF/CRLF del working tree.
- Las pruebas instrumentadas NO se ejecutaron: `adb devices -l` no muestra dispositivos. `Medium_Phone_API_36.0` y `Medium_Tablet` existen, pero ambos intentos fallaron con `snapshot.lock.lock (error: 5)`; no se borraron locks ni datos. La migración Room 51→52 y el recorrido visual permanecen sin validar en runtime.

## Cierre pendiente

La parte local está implementada, pero ARC02 no se declara conseguida mientras no se ejecute en dispositivo/AVD al menos el test instrumentado de migración y almacén. La funcionalidad de carátulas tampoco tiene revisión visual real. Es un bloqueo del entorno AVD, independiente de ARC03.

## Actualización ARC02-R1 + VIA07-R6 (2026-12-21)

La conclusión anterior describe el estado de una ejecución anterior y queda sustituida en cuanto a disponibilidad del AVD. `Medium_Phone_API_36.0` arrancó y quedó autorizado en ADB; `/data` informó 16 GB totales y 14 GB disponibles. No se usó wipe ni se modificaron datos de un dispositivo físico.

- CAR01: el borrador se guarda como archivo privado temporal en el almacén ARC02 y se restaura por ID/URI; el bitmap y los bytes no se colocan en estado guardado. Se conserva el adjunto anterior hasta confirmar el guardado y se elimina el borrador ante cancelación/cambio. Tests instrumentados verifican lectura, retención frente a barrido y borrado tras cancelar. No se ejecutó manualmente rotación/muerte de proceso durante el selector.
- CAR02/CAR03: formulario, listado y ficha consumen render panorámico derivado con clave por adjunto/encuadre/ancho, caché LRU limitada a 24 MiB e invalidación por cambios. La regresión instrumentada renderiza fuentes vertical, horizontal y cuadrada a 600×200. No se recodifica la fuente con cada encuadre.
- CAR04/CAR05: estados de carga/disponible/ausente/dañado tratados en la imagen local; controles de ampliar, reducir, mover y restablecer usan `DomesticIcon`. La prueba en AVD verifica descripciones, acciones y el área táctil efectiva de 48 dp; «Quitar» conserva etiqueta textual.
- ARC02.07: la importación final no asociada se compensa en rechazo, error y cancelación; solo se conserva tras confirmar Room. La limpieza de borradores y adjuntos se mantiene idempotente y evita retirar una asociación vigente.
- ARC02.08/edición obsoleta: abrir un documento vuelve a validar asociación activa, hogar/servicio y archivo/hash en repositorio antes de entregar URI. La interfaz captura los fallos de `startActivity`; una prueba verifica apertura validada y rechazo al retirar el servicio. Las ediciones existentes sin versión esperada se rechazan; hay regresión para create/edit versionado y rechazo sin versión.
- Verificación final: `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest`, `verifyIconography`, `verifyStringEncoding`, `lintDebug` y `connectedDebugAndroidTest` finalizaron correctamente. La ejecución conectada terminó 110 pruebas, 2 omitidas (E2E con peer real), 0 fallos. APK debug instalada y lanzada en el AVD; PID observado y sin fatal/ANR en la ventana revisada.
- Alcance no verificado manualmente: no se recorrió en UI real toda la secuencia selector → recreación → guardar/cancelar/cambiar/quitar → reinicio; las seis combinaciones de tema/brillo se comprobaron con aserciones de UI, pero no se revisaron capturas visualmente. La migración instrumentada sí quedó incluida en la suite global. Por ello, cierre global: PARCIAL, no «conseguido» visual/end-to-end.

Antipatrones relevantes revisados: F02/F07/F09 (acciones y estados/error/borrador), A03 (área táctil), D02/D24 (compensación y publicación segura), P01/P18/P24 (IO, bitmaps y caché), S15/S16/S20/S21 (acceso y archivos), T01/T07/T08 (prueba de comportamiento, causa y evidencia visual).

## Continuación ARC02-R1/VIA07-R6 (2026-12-21)

El falso error de lectura de la imagen se reprodujo en el AVD y se corrigió en el sondeo de dimensiones: el `null` devuelto por `BitmapFactory` con `inJustDecodeBounds` es esperado y ya no se interpreta como stream ilegible. La prueba instrumentada de regresión pasa. El flujo manual real Photo Picker → recorte → formulario → guardado → ficha → cierre forzado/reapertura conservó la carátula local. La suite final pasó: 103 unit tests y 111 instrumented tests, con 2 E2E omitidos por necesitar peer real y 0 fallos; además pasaron compilación, lint, iconografía y codificación. Transferencia binaria y E2E entre peers siguen fuera/no verificadas respectivamente; no se amplía aquí ARC03.

## Actualización CAR10/VIA07 (2026-12-21)

La lectura manual de una captura PNG elegida con Photo Picker nativo y URI de proveedor MediaStore se completó en el AVD: recorte y preview abrieron correctamente. Se añadieron tests de ContentResolver con MediaStore PNG/JPEG. También se corrigió la pérdida de fechas al guardar: el formulario pasaba epoch-day como decimal y el ViewModel esperaba ISO, ocultando el parseo fallido como `null`; ahora se pasan epoch-day `Long?` directamente. Un viaje QA independiente quedó guardado y su tarjeta muestra `22 – 24 de diciembre de 2026`. Suite final: 113 instrumented, 2 omitidos (peer E2E), 0 fallos; unit tests, assemble, lint, iconography, string encoding y diff-check pasaron. Véase `INFORME_ARC02_R1_VIA07_R6.md` para detalle. No se modificó el viaje Berlín del usuario.

## Actualización ARC02-R2 (2026-12-22)

ARC02-R2 queda **CONSEGUIDO** para el alcance local: CAR06–CAR09 tienen correcciones y regresiones automatizadas; Photo Picker PNG, retirar/guardar, volver a seleccionar/guardar, persistencia tras reinicio y carátula en los tres grupos se recorrieron en el AVD. Las capturas del editor se inspeccionaron en los tres temas y dos brillos. Al matar el proceso durante el recorte, la app reabrió en inicio y descartó el borrador no comprometido mediante lease finita; la carátula confirmada quedó intacta. `Mostrar carátula` se alternó en En curso y se restauró a activo. Se mantienen fuera de alcance la transferencia binaria y la inclusión de carátulas en backups; detalle en `INFORME_ARC02_R2_VIA07_R7.md`.
- ARC03 (2026-12-22): se anade canal binario separado, sin alterar la conclusion local de ARC02. La transferencia entre pares sigue sin verificar por pairing fallido; consultar `INFORME_ARC03.md`.
