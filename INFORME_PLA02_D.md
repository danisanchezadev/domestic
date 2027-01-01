# INFORME_PLA02-D — Consolidación visual y simplificación de Planes

## Resultado

Implementación y verificaciones automatizadas completadas. La revisión visual renderizada en dispositivo queda pendiente; no se afirma haber observado las seis combinaciones de tema/modo.

## Cambios

- El catálogo compartido crece de 23 a 46 identificadores. Mantiene todos los valores previos y añade 23 tipos para cubrir las 34 opciones aprobadas, reutilizando equivalentes ya existentes como `SHOW`, `RESTAURANT`, `WALK`, `FLIGHT`, `SHOPPING` y `OTHER`. El selector compartido conserva búsqueda y ahora agrupa resultados en las seis categorías aprobadas.
- Las notas dejan de aparecer en formularios y detalles de Planes. No se modifican Room, el modelo ni el payload. Al guardar una actividad editada, se conserva su valor histórico para evitar borrado de datos o cambios de sincronización ajenos a los campos editados. La limpieza física queda pendiente de PLA05.
- La ficha de Planes muestra las dos acciones horizontales «Añadir preparación» y «Añadir actividad» después de nombre, fecha y participantes. Se retiraron las acciones duplicadas de los encabezados. Preparación aparece solo si tiene tareas. La salida se incorpora a la timeline y esta no crea una tarjeta vacía adicional.
- La fecha de la ficha y su formulario usan el formato español con «de» antes del año.
- El detalle de actividad comparte el fondo de Planes, sitúa volver/editar/eliminar arriba, centra icono/nombre/tipo y agrupa horario/ubicación en una única superficie. Oculta datos ausentes y conserva la confirmación de borrado y la apertura de mapas.
- El formulario mantiene fotografía, fecha, participantes, hora de salida, agenda y sus validaciones. Se quitó la mención de desarrollo a PLA04; la preferencia de Agenda sigue almacenada y la proyección real continúa fuera de alcance.

## Causa de la inconsistencia temática

`CasaTheme` define un color `secondary` morado también para la variante verde. Las pantallas de Planes mezclaban `HomePalette` para sus superficies con controles Material que leían roles del `MaterialTheme` global. Esa mezcla dejaba entrar el acento secundario de otra familia en selectores y controles. No era una paleta nueva de Planes ni un error del valor de `HomePalette`.

Se incorporó `PlansTheme`, que adapta localmente los roles Material a `HomePalette` para la combinación seleccionada. No se cambió `CasaTheme`, Home ni los valores aprobados. Se añadió una prueba de mapeo para verde/morado/ultramar en claro y oscuro; la revisión renderizada y de contraste efectivo aún debe completarse en dispositivo.

## Componentes y reglas reutilizados

`HomePalette`, `DomesticIcon`/`DomesticIcons`, el selector compartido de tipos, `TripTimeInput`/`TripTimeRules`, `DomesticDatePickerDialog`, selector familiar de participantes, `ActivityLocationPickerScreen`, `ActivityTimeline` y el sistema existente de carátulas. Viajes conserva los IDs de actividad previos, sus reglas y timeline; el cambio compartido se limita al catálogo, etiquetas/iconos de tipos nuevos y agrupación del selector solicitada.

## Validación y límites

La ejecución final de `:app:testDebugUnitTest`, `:app:verifyThemeIntegration`, `:app:verifyStringEncoding`, `:app:verifyIconography` y `:app:assembleDebug` terminó con `BUILD SUCCESSFUL`. Se generó `app/build/outputs/apk/debug/app-debug.apk` desde el código final. La compilación tardó 10:41 por el análisis Kotlin/KAPT del módulo; durante esa primera compilación se detectaron y corrigieron imports ausentes de `widthIn` y `heightIn`.

No se realizó revisión visual en emulador o dispositivo durante esta intervención. Por tanto, contraste renderizado, adaptación real del layout y los seis escenarios temáticos quedan pendientes de comprobación del propietario. No se realizó sincronización entre dispositivos; PLA05 conserva la auditoría integral y la incidencia PLA-R03.

No se modificaron esquemas Room, payloads, datos existentes ni la lógica de Viajes. No se comenzó PLA04 ni PLA05.
