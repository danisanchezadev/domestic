# Informe VIA12-R1 — Itinerario

Estado: PARCIALMENTE CONSEGUIDO.

## Cambios mantenidos
- El editor de actividad se sustituyó por una pantalla de edición a pantalla completa con borrador guardable, campos para nombre, tipo, fecha, inicio, fin, duración, ubicación y notas.
- La fecha seleccionada se precarga; la edición puede mover la actividad a otro día dentro del viaje.
- Las operaciones de guardar y eliminar usan `version`/`expectedVersion`; la escritura valida viaje activo, fecha y coherencia de horas/duración. Las actividades remotas antiguas sin fecha derivan la fecha desde inicio del viaje más `dayIndex`.
- Los tipos y etiquetas/iconos se centralizan en `TripActivityPresentation` usando los iconos Domestic existentes.
- La ficha y los resúmenes incorporan `endDate` en los cálculos de días; actividades fuera de intervalo no se borran ni reasignan.

## Pendiente
- No está demostrado todavía el cumplimiento completo de las reglas sobre actividades sin hora, solo final, medianoche, zona horaria, duración manual, solapamientos y actividades fuera de intervalo mediante pruebas dedicadas.
- No se añadió una navegación/advertencia específica de solapamiento ni una zona horaria al modelo. El requisito sigue pendiente.
- Falta prueba de interacción visual y preservación de selección manual durante cambios remotos.

## Validación
- La compilación de producción pasó en la primera campaña. La compilación instrumentada encontró inicialmente errores de configuración del test de servicios; se corrigieron y la reejecución queda registrada en el informe global.
