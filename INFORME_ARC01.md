# Informe ARC01 — Archivos

Estado: PARCIAL. La infraestructura de transferencia de binarios entre dispositivos sigue sin estar implementada. El almacenamiento privado local se consolidó en ARC02; esa carencia no bloquea la funcionalidad local de VIA07-R5.

## Estado técnico conservado

- `TripAttachmentStore` conserva importación privada por bloques, límite de 25 MiB, SHA-256, staging `.part`, sincronización del descriptor y publicación posterior.
- Documentos de servicios siguen vinculados al hogar, servicio y viaje, con apertura mediante FileProvider y disponibilidad local. ARC02 migró su referencia absoluta histórica a una identidad UUID local estable conservando el archivo generado y sus metadatos.
- La carga remota de un viaje conserva la carátula local del dispositivo receptor en vez de eliminarla por omisión en el payload JSON. No se envían referencias privadas ni bytes.

## Sincronización pendiente

El transporte actual intercambia operaciones JSON cifradas por líneas, sin framing/stream binario, capacidades, reanudación ni confirmación de hash remoto. No se ha modificado para evitar degradar compatibilidad o seguridad. Documentos y carátulas continúan siendo locales.

## Copias de seguridad

Las copias de credenciales/operaciones existentes no incluyen el contenido de `filesDir/trip-attachments`. Restaurar metadatos sin esos archivos puede dejar adjuntos no disponibles; no se ha cambiado el sistema global de backups.

## Validación de ARC02 (2026-12-21)

- `assembleDebug`, `assembleDebugAndroidTest`, `verifyIconography`, `verifyStringEncoding` y `git diff --check`: pasaron.
- `testDebugUnitTest`: 103 tests, 0 fallos, 0 errores y 0 omitidos.
- `connectedDebugAndroidTest`: intentado; Gradle devolvió `No connected devices!` porque ADB no tiene dispositivos activos.
- Los tests de migración Room 51→52 y almacén fueron compilados, pero no ejecutados: no hay device ADB y ambos AVD existentes fallaron con `snapshot.lock.lock (error: 5)`. No se modificaron locks ni datos del AVD.
- ARC03 (2026-12-22): implementacion parcial de transferencia de adjuntos. El protocolo real entre AVDs no se ha validado; consultar `INFORME_ARC03.md`.
