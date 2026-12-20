# Informe VIA13

Estado: en curso; sincronización de adjuntos no implementada.

## Implementado en el árbol actual
- Modelo tipado `TripServiceItem`/`TripServiceType` y tablas Room `trip_services` y `trip_service_documents`.
- Migración aditiva 50→51; esquema 51 generado.
- Guardado transaccional de servicios con validación de hogar/viaje, participantes, moneda, horario/importes y versión esperada.
- Operaciones independientes `trip_service` con versión, tombstone e idempotencia a través del `TripSyncApplier` existente.
- Pantalla Información conectada a Room para alta, consulta, edición y eliminación; ficha resumida y registro general/servicios.
- Ficha de viaje muestra conteos reales por grupo, sin inventar categorías vacías.
- Se añadió prueba de persistencia/edición obsoleta, prueba de sincronización de servicio y migración 50→51.

## Límites importantes
- Los campos de formulario específicos, fechas/horarios, gestión de enlaces y relaciones navegables están incompletos.
- `trip_service_documents` es solo metadato/esquema por ahora. No hay transporte de archivos: `SyncTransport` solo intercambia operaciones JSON cifradas por líneas, sin protocolo binario, reanudación ni verificación de archivo recibido. No se afirma sincronización de adjuntos.
- Falta almacenamiento privado local con límites, hash, borrado seguro y selector de documentos.
- Falta prueba real de dos dispositivos y validación visual.

## Validación reciente
- `:app:connectedDebugAndroidTest`: XML con 93 casos, 0 fallos, 2 omitidos y 91 ejecutados correctamente; el test añadido de sincronización de servicios y la migración 50→51 están en la suite.
- Dos pruebas E2E de sincronización permanecieron omitidas por necesitar un peer/token externo. No verifican transferencia de adjuntos.

No se declara VIA13 cerrada. La limitación de transporte impide también afirmar que carátulas compartidas de VIA07-R5 se sincronizan.
