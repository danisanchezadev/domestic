# Informe VIA13-R1 — Información y servicios

Estado: PARCIALMENTE CONSEGUIDO. Los adjuntos son solo locales.

## Cambios
- `trip_service` ahora está incluido en la ruta real de `DefaultSyncEngine` hacia `TripSyncApplier`; antes se encolaba pero el motor no lo aplicaba.
- Guardado y aplicación remota comparten `TripServiceRules` para título, moneda ISO, fechas, horas, pagos y enlaces HTTP(S). Los tombstones no dependen de que sus participantes actuales sigan presentes.
- El contador de documentos procede de una consulta real a documentos activos asociados.
- Los formularios y fichas existentes permiten consultar/editar/eliminar servicios y gestionar enlaces, participantes, relaciones e importes en la medida que expone el modelo vigente.
- Se endureció la baja local: al eliminar servicio/viaje se marcan documentos asociados como retirados y se limpian sus archivos privados. La baja de viaje también genera tombstones de servicios.

## Limitaciones
- El modelo de servicio no cubre toda la especificidad del prompt: números de vuelo/servicio, terminales, asientos, pasajeros estructurados, zonas horarias, pagos parciales con identidad/fecha y campos adaptados completos siguen pendientes.
- La validación remota de relaciones/participantes que aún no han llegado depende del mecanismo de reintento del sincronizador; falta una prueba que demuestre aplazamiento y convergencia sin descarte.
- Documentos y carátulas no se transfieren entre dispositivos. No se afirma sincronización de contenido ni metadatos de documentos.
- No hay comprobación visual integral de los formularios por tipo ni de ficha de servicio en emulador.

## Estado
- Implementación: parcial; local CRUD de servicio/documento disponible en el código.
- Sincronización de servicios: encaminamiento de operaciones corregido, pendiente de verificar E2E.
- Sincronización de documentos/binarios: no implementada.

## Actualización ARC02 (2026-12-21)

- La asociación de documentos de servicio se conserva y ahora apunta a una identidad de `trip_attachments`; la migración 51→52 mantiene metadatos y archivos locales existentes.
- Importación ahora valida contenido real, límite y SHA-256; apertura vuelve a verificar integridad y sigue siendo local mediante FileProvider.
- Eliminación lógica de documento/servicio/viaje y tombstones remotos mantienen limpieza física pendiente/reintentable. El contador de documentos sigue basado en asociaciones activas.
- No se modificó el protocolo de transferencia. La UI declara disponibilidad solo en este dispositivo; la restauración de backups no protege los bytes privados.
- La migración y el flujo de documentos requieren ejecución de pruebas instrumentadas pendiente antes de cierre.

## Validación posterior ARC02 + VIA07-R5 (2026-12-21)

- `assembleDebug` y `assembleDebugAndroidTest` pasaron; se compilaron las regresiones de migración v51→v52, adjuntos y preservación de carátula ante updates remotos.
- `testDebugUnitTest`: 103 tests, 0 fallos, 0 errores y 0 omitidos. `verifyIconography`, `verifyStringEncoding` y `git diff --check` pasaron.
- No se pudieron ejecutar pruebas instrumentadas ni inspección visual: `Medium_Phone_API_36.0` y `Medium_Tablet` no arrancan por `snapshot.lock.lock (error: 5)` y ADB no lista devices. No se tocaron datos ni locks.
- Las limitaciones de contenido binario local y backup de adjuntos siguen vigentes; ARC03 continúa fuera de alcance.
- ARC03 (2026-12-22): documentos tienen metadata/tombstones y transporte implementado, pero falta pairing y transferencia real entre AVDs. No se afirma apertura offline remota; consultar `INFORME_ARC03.md`.
