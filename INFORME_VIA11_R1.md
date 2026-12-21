# Informe VIA11-R1 — Equipaje

Estado: PARCIALMENTE CONSEGUIDO.

## Implementado y auditado
- Se conserva la pantalla, categorías, plantillas, búsqueda, filtros, selección múltiple, cantidades, edición y baja lógica existentes.
- La importación de plantillas canonicaliza claves equivalentes de gafas de sol manteniendo el alias histórico `calor:gafas de sol`.
- Reimportar una clave ya activa no pisa nombre, cantidad, categoría ni preparado. Si la fila equivalente está retirada, la recuperación conserva los datos personalizados guardados.
- La mutación de equipaje utiliza versión esperada y evita resucitar registros por una edición antigua.

## Pendiente
- Validar convergencia y cambios concurrentes usando dos bases Room independientes y operaciones de sincronización reales.
- No se han revisado capturas de todas las categorías, plantillas, estados y temas/modos.
- No se ha completado la prueba de reconciliación concurrente del preparativo «Preparar equipaje».

## Validación
- Existe una regresión unitaria para la identidad de claves equivalentes. El estado de la suite actual se documenta en `INFORME_VIA10_R2_VIA13_GLOBAL.md`.
