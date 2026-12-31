# Planes

Planes es un módulo familiar independiente de Viajes para organizar actividades de un único día. Los estados Hoy, Próximos y Realizados derivan de la fecha local; no se persiste un estado temporal.

## PLA01-R1 implementado

- Listado agrupado por Hoy, Próximos y Realizados, con actualización al cruzar la medianoche.
- Nombre, fecha, participantes, hora de salida e inclusión configurable en Agenda. La opción de Agenda se persiste, pero su representación efectiva está aplazada a PLA04 y se indica en el formulario.
- Preparación como lista sencilla de tareas manuales y editables, con estado pendiente/realizado.
- Itinerario básico con creación/edición, inicio y fin opcionales, notas y estado de realización. Se conservan tipo y ubicación al editar aunque la UI completa de esos campos está aplazada a PLA02.
- Persistencia local con migración Room 61→62, identificadores estables, versionado, borrado lógico y encolado de operaciones en el motor familiar existente.

## Provisional o pendiente

- La cabecera reutiliza provisionalmente los recursos temáticos de Viajes.
- Carátulas personalizadas y almacenamiento de adjuntos corresponden a PLA03.
- La proyección de lectura en Agenda y navegación desde Agenda corresponden a PLA04. Agenda no debe convertirse en una fuente editable duplicada.
- La auditoría integral de sincronización y pruebas reales entre dispositivos corresponden a PLA05; no se declara convergencia real.
- Tipos/ubicaciones/mapas y timeline avanzada: PLA02.

La base de PLA01-R1 compila y pasan las pruebas unitarias y verificaciones estáticas registradas en `INFORME_PLA01_R1.md`; todavía falta validación visual/instrumentada en dispositivo.

Quedan fuera: viajes de varios días, equipaje, información, adjuntos de actividad, gastos, Economía, presupuesto, reservas estructuradas, recordatorios, plantillas, recurrencia y diarios/recuerdos.
