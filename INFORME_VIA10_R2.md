# Informe VIA10-R2

Estado: en curso, no declarado cerrado.

## Implementado en el árbol actual
- Protección de edición de preparativos vinculados frente a cambios remotos de decisión del catálogo mediante `catalogDecisionVersion`.
- Normalización de categorías históricas y rechazo de formularios obsoletos tras retirada/recuperación.
- Selector de fecha límite reutilizando `DateChoice`.
- Correspondencia centralizada de las 12 categorías con `DomesticIcons`.
- Resumen global del catálogo con progreso y contadores independientes de los filtros; selección visual diferenciada.
- La ficha de viaje usa ahora una tarjeta compacta para el siguiente preparativo, con categoría, vencimiento y navegación.

## Pendiente de cierre
- Auditoría completa de filtros, etiquetas de responsables históricos, persistencia de scroll al volver de formularios y casos de reconciliación entre preparación/equipaje.
- Validación visual real en los tres temas y ambos modos.
- Ejecutar suite de regresión después de las últimas modificaciones.

## Última validación instrumentada
- `:app:connectedDebugAndroidTest` ejecutado en `Medium_Phone_API_36.0` (`emulator-5554`): reporte XML con 93 casos, 0 fallos y 2 omitidos (91 ejecutados correctamente).
- Dos pruebas de sincronización E2E quedaron omitidas por su configuración preexistente de peer/token; no se consideran superadas.

No se declara VIA10-R2 conseguida hasta completar lo anterior.
