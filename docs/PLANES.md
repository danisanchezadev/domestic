# Planes

Planes es un módulo familiar independiente de Viajes para organizar actividades de un único día. Los estados Hoy, Próximos y Realizados derivan de la fecha local; no se persiste un estado temporal.

## PLA01-R1 implementado

- Listado agrupado por Hoy, Próximos y Realizados; plan, preparación e itinerario tienen modelos y operaciones propios.
- Nombre, fecha, participantes, hora de salida e inclusión configurable en Agenda. La proyección es reactiva y derivada del plan; Agenda no mantiene una copia editable ni genera eventos de calendario para planes.
- Preparación como lista sencilla de tareas manuales y editables.
- Actividades con tipo, horarios, ubicación y coordenadas; se reutilizan el catálogo y selector de tipos, horarios, mapas y timeline de Viajes. Planes no expone notas ni checks/estado de realización de actividades. El campo Room/payload de notas se conserva temporalmente por compatibilidad y las ediciones mantienen su contenido histórico; PLA05 no realiza su retirada física.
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
- La resolución de conflictos simultáneos de edición y eliminación sigue usando el comparador determinista por versión, hora y dispositivo; PLA05 no introduce una política distinta.
- La validación visual/instrumentada en seis temas, teléfonos y tablet sigue pendiente de comprobación en dispositivo.
- Planes sigue excluyendo finanzas, documentos, fotos de actividades, recuerdos, recurrencia y planes de varios días.

## PLA02-C consolidado

- Las actividades de Planes no presentan controles ni acciones para marcarlas realizadas o pendientes. Preparación conserva sus checks.
- El icono de cada actividad se deriva del tipo elegido por el usuario. Las altas requieren selección explícita; las ediciones mantienen el tipo guardado.
- Planes y Viajes resuelven identificador, nombre, categoría e icono desde `TripActivityCatalog`; selector, timeline y ficha individual comparten el mismo icono.
- El foco actual/siguiente depende exclusivamente de la fecha del plan y los horarios. El campo Room/payload `completed` se conserva por compatibilidad y las ediciones de otros campos lo preservan, pero ya no participa en la interfaz ni en el foco de Planes.

## PLA02-D consolidado

- El catálogo de actividades es compartido con Viajes y ofrece 46 identificadores, conservando los 23 identificadores históricos y añadiendo los tipos aprobados que no tenían equivalente. Una sola entrada por identificador define nombre, categoría e icono Phosphor semántico; selector, timeline y ficha no mantienen resolutores visuales paralelos. El selector conserva grupos, búsqueda y compatibilidad con valores antiguos/desconocidos.
- Las notas no se muestran ni se editan en Planes. No se migran ni borran las notas existentes; guardar otros cambios conserva el valor legacy.
- La ficha presenta nombre, fecha larga en español y participantes, seguida por dos acciones de igual jerarquía (Añadir preparación y Añadir actividad), preparación solo si tiene tareas e itinerario. Las acciones de creación no se duplican en los títulos de sección.
- La salida se muestra dentro de la timeline con un icono neutral, sin convertirse en una actividad. El itinerario vacío aparece solo si no hay ni actividades ni hora de salida.
- El detalle de actividad presenta identidad centrada y una única superficie para horario y ubicación; oculta bloques sin información y ofrece volver/editar/eliminar en la parte superior.
- Planes deriva los roles Material de `HomePalette` para que botones, campos, selectores y superficies mantengan el tema seleccionado en verde, morado y ultramar, claro y oscuro.
- `PlansTheme` aplica los roles de superficie de Material 3 usados por diálogos, y el contraste de contenido/controles se verifica contra las superficies concretas en las seis variantes. Los formularios conservan los componentes compartidos de fecha, hora, ubicación, participantes y tipos; las acciones de guardar/cancelar quedan fijas en la zona inferior y el cuerpo se desplaza.
- La opción Mostrar en Agenda se proyecta de forma efectiva según la implementación documentada en PLA04.

## PLA04 implementado

- Agenda observa los planes activos mediante `PlanRepository` y proyecta solo los que tienen `showInAgenda` activado. El listado de Agenda, sus fechas y próximos elementos derivan del plan original; no se escriben filas en `calendar_events` ni operaciones paralelas de sincronización.
- Cada plan aparece como máximo una vez por su identificador estable. Las actividades del itinerario y las tareas de preparación no se proyectan por separado.
- La hora de salida se muestra como hora del plan. Si no está definida, la referencia usa la primera actividad activa con hora, identificada como «Primera actividad»; si tampoco existe, Agenda indica «Sin hora definida». No se sintetiza hora o duración ni se modifica la salida almacenada.
- El día de Agenda muestra nombre, hora de salida cuando existe y participantes. Las preferencias de filtro por personas se aplican a los planes igual que a los eventos.
- Abrir el plan desde Agenda navega directamente a su ficha por ID; volver conserva Agenda en la pila. Los elementos proyectados no ofrecen edición o eliminación de eventos ordinarios.
- El resumen de Home suma planes visibles dentro del horizonte configurado. Un plan de hoy permanece en el recuento durante el día local; el modelo no define hora de finalización y Agenda no inventa una.
- Los cambios de Planes se reflejan mediante el flujo Room observado, incluidos cambios recibidos por la sincronización existente. No se modificó el protocolo de sincronización. Esta arquitectura se verificó con pruebas locales; no equivale por sí sola a una transferencia real entre dispositivos.

## PLA05 consolidación interna

- Agenda observa una proyección Room conjunta de planes activos y la hora mínima de inicio de sus actividades activas. La consulta agrupada actualiza la proyección cuando cambian plan o itinerario, sin N+1, tabla de agenda ni migración.
- En el día seleccionado, eventos de día completo mantienen precedencia; los elementos con horario (eventos y planes) se ordenan juntos por hora e ID estable; los planes sin hora quedan al final. Próximos excluye planes de hoy cuya referencia horaria ya pasó, pero mantiene los que no tienen hora durante la jornada. Home cuenta planes por fecha y horizonte, sin inferir una hora de fin.
- La cola de sincronización ordena planes antes de actividades y preparación. El applier conserva tombstones y no aplica una actualización de menor precedencia sobre un registro borrado; los hijos de un plan borrado permanecen fuera de las consultas activas.
- Las consultas de actividad y preparación ahora requieren que el plan pertenezca al hogar activo. La ficha libera sus referencias de caché al salir; los flujos dejan de observar tras el timeout existente de `WhileSubscribed`.
- No se añade unicidad por nombre/fecha/hora: identidad estable y `@Upsert` por ID evitan duplicar la misma entidad, mientras planes legítimos coincidentes siguen permitidos.
- Los dos métodos locales preexistentes de `PlanDao` no tenían consumidores ni eran necesarios para PLA05. Se excluyeron selectivamente tras guardar una copia recuperable en `%TEMP%\PLA05-PlanDao-local.patch`.
- La prueba de integración de Room para tombstones se añadió a `androidTest`, pero no se pudo ejecutar: ADB reportó `emulator-5554 unauthorized`. No se verificó convergencia real entre dispositivos.

## PLA06 — Capturas de entradas y reservas (infraestructura PLA06-A)

- El contrato futuro es común a actividades de Planes y Viajes: varias capturas por actividad, orden estable, acceso a imagen completa y miniatura separada. No se crean datos financieros, reservas estructuradas ni un módulo Wallet.
- Room 64 añade tablas de asociación distintas para actividades de Planes y de Viajes. Cada una tiene FK al tipo de actividad y a los archivos; el repositorio valida además que propietario, archivo y hogar activo coincidan. Las asociaciones contienen identidad, posición, fechas, versión y borrado lógico.
- Los archivos usan `TripAttachmentStore`, en almacenamiento privado. La importación conserva los bytes originales, tamaño, MIME y SHA-256; no recorta ni recomprime la captura. La miniatura PNG, orientada según EXIF y limitada a 512 px, se almacena como adjunto distinto y nunca reemplaza el original.
- `ActivityCaptureRepository` expone importación provisional, cancelación, observación reactiva, conteos agrupados, alta idempotente, sustitución con versión esperada, borrado lógico y apertura verificada de original/miniatura. El alta se confirma al asociar los borradores a una actividad existente; los fallos dejan el borrador disponible para reintentar o descartar. Los archivos de operaciones interrumpidas quedan sujetos a la limpieza de huérfanos existente.
- La eliminación local de una actividad, plan o viaje tombstonea sus asociaciones en la misma transacción del propietario. El almacén físico solo elimina archivos cuando ninguna referencia activa los utiliza. No se altera `photoAttachmentId` de Viajes ni las carátulas.
- En PLA06-A las capturas no se incluyen en el lote ARC de adjuntos y no se encolan operaciones nuevas: enviar solo el binario o solo metadatos produciría un estado no interpretable en versiones que aún no conocen PLA06. La sincronización efectiva y sus pruebas entre dispositivos quedan para PLA06-C.
- No se añadió selector, recorte, icono, visor ni cambios visuales. PLA06-B deberá conectar los formularios a los borradores y consumir estos contratos.

## PLA06-A-R1 — Guardado atómico

- `PlanRepository.saveActivity` acepta opcionalmente un conjunto completo de cambios de capturas; el repositorio guarda actividad, adjuntos, asociaciones y operación de sincronización dentro de una transacción Room. Los usos existentes sin capturas conservan su comportamiento.
- El conjunto declara explícitamente referencias conservadas con versión, nuevas, sustituidas y eliminadas. Las referencias no editadas no se reescriben; sustituciones conservan ID/posición y las nuevas se añaden al final.
- Si la validación de actividad/capturas o cualquier escritura falla, se revierte la actividad, sus asociaciones, metadatos y operación de sincronización. Los borradores de archivo permanecen disponibles para reintento; la limpieza de archivos antiguos ocurre después del commit y mantiene su marcador si falla.
- Las asociaciones remotas eliminadas y la convergencia de capturas siguen pendientes de PLA06-C.
