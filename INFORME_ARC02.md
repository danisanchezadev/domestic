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
