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
