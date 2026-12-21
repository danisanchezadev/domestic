# Informe VIA07-R5 — Carátulas personalizadas

Estado: BLOQUEADO para la implementación solicitada; no desarrollado en esta intervención porque la infraestructura ARC01 de archivos compartidos no está integrada y el transporte no mueve binarios.

## Inspección
- `TripEntity.coverImageBase64` permanece en el esquema y se conserva al guardar localmente; `TripItem`, pantalla, vistas previas y payload de sincronización no lo exponen.
- `TripSyncApplier` no sincroniza la carátula.
- ARC01 solo implementa almacenamiento local de documentos de servicios y no incorpora una referencia de carátula con identidad/estado compartidos.

## Pendiente
- Selector de fotografía, recorte 3:1 y optimización segura; crear/editar/cambiar/quitar con cancelación transaccional.
- Listado, ficha individual y preferencias locales de visibilidad.
- Migración no destructiva de datos históricos `coverImageBase64` tras comprobar su contenido real.
- Sincronización de referencia y contenido mediante transporte de archivos autenticado y verificable.

No se declara funcionalidad de carátulas conseguida ni local ni sincronizada. Para completar la parte local sin introducir una ruta de almacenamiento paralela, primero debe añadirse el modelo reutilizable de archivo y enlazarse a viajes; la transferencia requiere ARC01 completo.
