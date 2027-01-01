# Planes

Planes es un módulo familiar independiente de Viajes para organizar actividades de un único día. Los estados Hoy, Próximos y Realizados derivan de la fecha local; no se persiste un estado temporal.

## PLA01-R1 implementado

- Listado agrupado por Hoy, Próximos y Realizados; plan, preparación e itinerario tienen modelos y operaciones propios.
- Nombre, fecha, participantes, hora de salida e inclusión configurable en Agenda. La opción de Agenda se persiste, pero su proyección efectiva está aplazada a PLA04.
- Preparación como lista sencilla de tareas manuales y editables.
- Actividades con tipo, horarios, ubicación, coordenadas y notas; se reutilizan el catálogo y el selector de tipos, horarios, mapas y timeline de Viajes. Planes no expone checks ni estado de realización de actividades.
- Persistencia Room con identificadores estables, versionado, borrado lógico y operaciones del motor familiar.

## PLA03 implementado

- Las carátulas usan el selector nativo de fotos, el recorte panorámico 3:1, el almacén privado `TripAttachmentStore`, la caché y el componente de representación reutilizados de Viajes.
- El formulario conserva la carátula anterior hasta que el guardado del plan concluye. Selección, ajuste, cambio y retirada son cambios provisionales hasta guardar; cancelar no cambia la entidad.
- `PlanEntity.coverAttachmentId` identifica el adjunto. Room 63 añade escala y desplazamientos del encuadre mediante migración aditiva 62→63.
- El payload de Planes transmite la referencia, metadatos y recorte; las consultas compartidas de adjuntos ahora incluyen referencias activas de planes. El canal binario ARC existente se reutiliza para el archivo, sin Base64 en el payload.
- Si una referencia remota todavía no tiene archivo local, se usa la alternativa temática sin borrar la referencia.
- Cabecera temática centralizada. Mientras no existan los recursos definitivos se reutilizan, sin copiar, los de Viajes.

## Recursos gráficos

Quedan pendientes de entrega del propietario, con proporción panorámica aproximada 3:1:

- `app/src/main/res/drawable-nodpi/plan_header_green.webp`
- `app/src/main/res/drawable-nodpi/plan_header_purple.webp`
- `app/src/main/res/drawable-nodpi/plan_header_ultramar.webp`

La sustitución posterior debe limitarse al resolvedor central de recursos de Planes; las pantallas no deben referenciar directamente los recursos de Viajes.

## Pendiente y límites

- La imagen y sus metadatos se integran en los mecanismos existentes de sincronización, pero PLA03 no cuenta con una comprobación real entre dos instalaciones. No se afirma convergencia efectiva de fotos.
- Room 63 tiene esquema exportado en `app/schemas/com.majyd.casa.data.local.database.CasaDatabase/63.json`; `assembleDebug` valida la generación del código, pero la prueba instrumentada de migración todavía no se ha ejecutado en dispositivo.
- La identidad gráfica propia y las tres ilustraciones definitivas siguen pendientes.
- PLA-R03 (posible reactivación de registros eliminados) y PLA-R08 (observadores/cachés de detalle) siguen aplazadas a PLA05. PLA-R07 y la proyección efectiva de Agenda siguen aplazadas a PLA04.
- La validación visual/instrumentada en seis temas, teléfonos y tablet sigue pendiente de comprobación en dispositivo.
- Planes sigue excluyendo finanzas, documentos, fotos de actividades, recuerdos, recurrencia y planes de varios días.

## PLA02-C consolidado

- Las actividades de Planes no presentan controles ni acciones para marcarlas realizadas o pendientes. Preparación conserva sus checks.
- El icono de cada actividad se deriva del tipo elegido por el usuario. Las altas requieren selección explícita; las ediciones mantienen el tipo guardado.
- El catálogo de tipos sigue siendo el compartido con Viajes. Planes adapta solo la resolución visual a iconos `DomesticIcons` existentes; Viajes conserva su mapeo.
- El foco actual/siguiente depende exclusivamente de la fecha del plan y los horarios. El campo Room/payload `completed` se conserva por compatibilidad y las ediciones de otros campos lo preservan, pero ya no participa en la interfaz ni en el foco de Planes.
