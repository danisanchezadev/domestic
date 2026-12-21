# Informe ARC01 — Archivos

Estado: PARCIALMENTE CONSEGUIDO (almacenamiento local); transferencia remota BLOQUEADA por ausencia de protocolo de archivo.

## Implementación local
- `TripAttachmentStore` importa contenido desde URI a `filesDir/trip-attachments`, valida PDF/imagen, limita a 25 MiB, copia por bloques de 64 KiB, calcula SHA-256 durante la copia, escribe a `.part`, sincroniza el descriptor y publica mediante rename.
- El borrado valida que la ruta canónica permanezca directamente bajo el directorio privado de adjuntos.
- Los documentos de servicio se asocian a metadatos Room; la interfaz permite seleccionar con `OpenDocument`, consultar disponibilidad, abrir con FileProvider y borrar.
- Al borrar un servicio o viaje se retiran los metadatos locales asociados y se limpian los archivos correspondientes.
- `file_paths.xml` expone únicamente el subdirectorio autorizado mediante FileProvider.

## Límites y riesgos pendientes
- El transporte actual intercambia operaciones JSON cifradas por líneas, sin framing/stream binario, capacidades, reanudación ni confirmación de hash remoto. No se alteró para evitar degradar compatibilidad/seguridad.
- `trip_service_documents` guarda rutas locales por dispositivo; esos metadatos no son referencias compartidas. No existe aún tabla/operación de archivo compartido con disponibilidad remota.
- No se han validado interrupción, reintento, corrupción, deduplicación, concurrencia ni límites en dos extremos independientes.
- Las copias de seguridad existentes no se han demostrado incluyendo `filesDir/trip-attachments`; no afirmar que protegen esos binarios.
- La infraestructura todavía está especializada en adjuntos de servicios y no integrada con carátulas.

## Conclusión
El almacenamiento local está implementado, pero ARC01 no se puede declarar cerrado. El trabajo restante es una extensión autenticada y compatible del transporte y su validación integral; no se simula la transferencia.
