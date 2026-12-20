# Informe VIA12

Estado: implementación parcial amplia, cierre todavía pendiente.

## Implementado
- Selector horizontal por día, estado inicial según navegación VIA09 y fecha actual del viaje activo.
- Actividades fuera del intervalo permanecen consultables y no se reasignan silenciosamente.
- Línea temporal compartida con actividades de Hoy, con conexión vertical que se adapta a alturas intrínsecas y mantiene icono antes de hora.
- Editor existente admite fecha, tipo, ubicación, notas, inicio/fin/duración y cruces de medianoche.
- Validación de fechas e intervalo de viaje en repositorio.
- Se recalcula días con actividades cuando cambia también la fecha de regreso.

## Pendiente
- Completar/contrastar tipos de actividad con VIA12 y diferenciación iconográfica.
- El formulario de actividad aún usa diálogo, no pantalla independiente, y faltan criterios del prompt de formularios.
- Pruebas adicionales de solapamientos, actividades sin hora, cambios de fecha remotos y navegación manual durante consulta.
- Validación visual y suite instrumentada final.

## Validación reciente
- La suite instrumentada completa finalizó; XML: 93 casos, 0 fallos, 2 omitidos y 91 ejecutados correctamente. No equivale a validación manual visual ni cubre todos los casos funcionales enumerados en el prompt.

No se declara VIA12 cerrada todavía.
