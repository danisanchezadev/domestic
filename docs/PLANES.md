# Planes

Planes es un módulo familiar para organizar una actividad o jornada de un único día. Es un dominio independiente de Viajes, con sus propias entidades de plan, actividad y preparación. Su clasificación Hoy, Próximos y Realizados deriva de la fecha local; no se persiste un estado temporal.

El alcance aprobado contempla nombre, fecha, participantes, hora de salida, carátula opcional, inclusión opcional en Agenda, una lista sencilla de preparación y un itinerario integrado en la ficha. Las actividades pertenecen a la fecha del plan. Agenda debe representar el plan como una proyección de lectura de su fuente original, nunca como un evento editable duplicado.

La persistencia debe ser local, pertenecer al hogar activo, conservar identificadores y admitir sincronización familiar con borrado lógico e idempotencia. La versión Room 62 añade las tablas `plans`, `plan_activities` y `plan_preparation` mediante migración incremental desde 61.

Quedan fuera: viajes de varios días, alojamiento, equipaje, información, adjuntos de actividad, gastos, Economía, presupuesto, reservas estructuradas, recordatorios, plantillas, recurrencia y diarios/recuerdos.

La cabecera provisional reutiliza los recursos temáticos ya existentes de Viajes; no se duplican imágenes. El recurso gráfico definitivo de Planes sigue pendiente.
