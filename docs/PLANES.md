# Planes

Planes es un módulo familiar independiente de Viajes para organizar actividades de un único día. Los estados Hoy, Próximos y Realizados derivan de la fecha local; no se persiste un estado temporal.

## PLA01-R1 implementado

- Listado agrupado por Hoy, Próximos y Realizados, con actualización al volver a primer plano y mientras la pantalla está activa.
- Nombre, fecha, participantes, hora de salida e inclusión configurable en Agenda. La opción de Agenda se persiste, pero su representación efectiva está aplazada a PLA04 y se indica en el formulario.
- Preparación como lista sencilla de tareas manuales y editables, con estado pendiente/realizado.
- Itinerario inicial con creación/edición, inicio y fin opcionales, notas y estado de realización.
- Persistencia local con migración Room 61→62, identificadores estables, versionado, borrado lógico y encolado de operaciones en el motor familiar existente.

## Provisional o pendiente

- La cabecera reutiliza provisionalmente los recursos temáticos de Viajes.
- Carátulas personalizadas y almacenamiento de adjuntos corresponden a PLA03.
- La proyección de lectura en Agenda y navegación desde Agenda corresponden a PLA04. Agenda no debe convertirse en una fuente editable duplicada.
- La auditoría integral de sincronización y pruebas reales entre dispositivos corresponden a PLA05; no se declara convergencia real.
- Carátulas personalizadas e ilustraciones propias: PLA03.
- Proyección efectiva en Agenda: PLA04.
- Auditoría completa de sincronización, validación real entre dispositivos y PLA-R03 (posible reactivación de registros eliminados): PLA05.

## PLA02 implementado (pendiente de validación visual)

- Formulario de actividad con nombre, tipo del catálogo compartido con Viajes, horas, ubicación, coordenadas y notas. La fecha sigue derivándose del plan.
- Timeline compartida con Viajes, con conectores dinámicos, hora de salida efímera (no almacenada como actividad), controles de realización y acceso a detalles.
- Ubicación editable mediante texto o el selector cartográfico existente; se conservan coordenadas válidas y se limpian al sustituir o borrar el texto. La apertura externa prefiere coordenadas y maneja la ausencia de una app de mapas.
- En planes de hoy se destaca una actividad en curso con intervalo válido o, en su defecto, la siguiente actividad pendiente con hora. El estado se deriva del reloj y no consulta Room al avanzar el minuto.
- Se conserva la independencia entre modelos de Planes y Viajes. PLA-R01/R02/R04/R05/R06 se corrigen en código; la verificación automatizada y visual se documenta por separado en `INFORME_PLA02.md`.

La validación visual/instrumentada en dispositivo sigue pendiente por el bloqueo de ADB. La integración con Agenda no se considera funcional hasta PLA04 y la sincronización entre instalaciones no se considera validada hasta PLA05.

Quedan fuera: viajes de varios días, equipaje, información, adjuntos de actividad, gastos, Economía, presupuesto, reservas estructuradas, recordatorios, plantillas, recurrencia y diarios/recuerdos.
