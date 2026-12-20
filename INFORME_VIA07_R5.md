# Informe VIA07-R5 — Carátulas personalizadas

Estado: pendiente de implementación; se respeta el orden requerido después de cerrar VIA13.

## Inspección inicial
- `TripEntity` ya contiene `coverImageBase64`, pero `TripItem` no lo expone, `saveTrip` solo conserva el valor y el payload de viaje no transporta esa carátula.
- `TripSyncApplier` crea/actualiza viajes con el campo de carátula nulo.
- No se encontró infraestructura de transferencia de archivos reutilizable. El transporte vigente intercambia operaciones JSON cifradas y no soporta flujo binario reanudable.
- No se iniciará una implementación que declare sincronización de imágenes no disponible o que meta imágenes grandes en JSON.

VIA07-R5 se ejecutará después del cierre VIA13, reutilizando almacenamiento privado local si se completa allí. Carátula local y sincronización se documentarán por separado.
