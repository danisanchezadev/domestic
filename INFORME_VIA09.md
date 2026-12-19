# INFORME VIA09 — Ficha individual del viaje

## Resultado

**PARCIALMENTE CONSEGUIDO.** La ficha, sus rutas funcionales y los estados de preparación, viaje en curso y viaje realizado están implementados. La clase instrumentada de Viajes y la suite global pasan. La revisión visual real se hizo en el AVD disponible. No se pudo comprobar en una tableta porque no había un AVD de tableta disponible; tampoco se ejecutaron los dos tests E2E preexistentes que necesitan un segundo peer de sincronización.

No se han modificado Room, migraciones, el protocolo de sincronización ni datos de producción.

## Implementación

### Cabecera común

- Usa las ilustraciones de viaje existentes para verde, morado y ultramar.
- Forma parte del desplazamiento de la ficha y muestra destino, fechas disponibles, duración calculable y cantidad de participantes.
- Incluye regreso al listado y menú contextual para editar o eliminar con la confirmación existente.
- En viajes realizados muestra «Viaje realizado» y omite cuenta atrás y progreso temporal.
- En viajes en curso muestra día actual, duración, fecha localizada y progreso temporal.

### Viaje en preparación

El orden es cabecera, cuenta atrás cuando hay fecha válida, Preparación, Itinerario e Información. Preparación presenta por separado el progreso de revisión del catálogo y la ejecución de tareas; no muestra progreso artificial de tareas cuando no hay ninguna. Itinerario cuenta actividades y días, y ofrece navegación horizontal por los días con actividad. Información conduce a una pantalla real con destino, fechas, participantes y notas disponibles.

No se presenta el próximo preparativo con fecha límite porque `TripPreparationItem` no contiene vencimiento. No se inventan fechas ni se amplía el esquema de base de datos. Tampoco se presenta presupuesto porque el módulo económico de viajes no existe.

### Viaje en curso

El orden es cabecera, actividad actual o próxima, itinerario de hoy, itinerario completo, Información y Preparación. La actividad destacada reutiliza `TripActivityDashboardRules`; la tarjeta completa abre el día correspondiente y la ubicación abre una aplicación externa mediante `geo:`. Si no hay aplicación compatible, se informa mediante un mensaje.

«Hoy» presenta actividades existentes ordenadas cronológicamente y permite abrir el itinerario completo pulsando su superficie. Las actividades transcurridas solo pierden énfasis visual, no se marcan como completadas. Se omiten accesos rápidos sin una función disponible, como alojamiento, reservas, gastos, fotos o notas.

### Línea temporal

`TripActivityTimeline` es un componente visual independiente que recibe la lista y las acciones; no consulta repositorios por fila. Alinea iconos, columna horaria y descripción, permite textos largos, muestra «Sin hora» cuando corresponde y dibuja conectores de altura dinámica detrás de los iconos. Una única actividad no muestra conectores. Cada fila es pulsable y la acción de ubicación es independiente. Los colores, incluidos conectores y pista de progreso, se derivan del tema activo.

### Actualización y navegación

La ficha comparte el reloj de `TripsScreen` y las reglas de clasificación de VIA08. Reacciona a emisiones de repositorio para cambios locales o remotos, y sale a la lista si el viaje desaparece tras una eliminación. Los resúmenes de día abren directamente el día correspondiente cuando se conoce el índice. La Información disponible tiene pantalla propia y no simula reservas u otros módulos futuros.

## Archivos

- `app/src/main/java/com/majyd/casa/ui/trips/TripDetailScreen.kt` — ficha y pantalla de información.
- `app/src/main/java/com/majyd/casa/ui/trips/TripActivityTimeline.kt` — línea temporal reutilizable.
- `app/src/main/java/com/majyd/casa/ui/trips/TripsScreen.kt` — rutas, regreso, navegación al día elegido y recuperación de viajes eliminados.
- `app/src/androidTest/java/com/majyd/casa/ui/trips/TripsDashboardUiTest.kt` — cobertura de estados, navegación, reloj, actividades y matriz visual.
- `qa/via09/captures/files/` — 25 capturas PNG reales del AVD.
- `INFORME_VIA09.md` — este informe.

No se añadieron iconos ni dependencias. Se reutilizó `DomesticIcons` / `DomesticIcon`; por ello no hubo que actualizar el catálogo o la documentación de iconografía.

## Verificación

### Pruebas automatizadas

Se ejecutó sobre `Medium_Phone_API_36.0` (Android 16, emulador), con datos aislados:

- Clase `TripsDashboardUiTest`: **21 pruebas instrumentadas aprobadas** en la última ejecución. Incluye estados y transiciones, navegación a los apartados, navegación desde actividad destacada y desde «Hoy», actividad sin hora, descripciones largas, un único elemento, viaje sin fechas/datos, matriz de los tres temas en claro y oscuro.
- Suite global `connectedDebugAndroidTest`: Gradle terminó correctamente; el XML final registra 69 pruebas, 0 fallos, 0 errores y 2 omitidas. La salida de Gradle informó 71 eventos completados, incluidos los dos omitidos.
- `testDebugUnitTest`: **93 pruebas, 0 fallos, 0 errores**.
- `compileDebugKotlin`, `assembleDebug`, `compileDebugAndroidTestKotlin`, `assembleDebugAndroidTest` y `lintDebug`: correctos.
- `verifyIconography` y `verifyStringEncoding`: correctos.
- `git diff --check`: correcto. Git solo emitió avisos de conversión de LF a CRLF en archivos Kotlin.

Los dos casos omitidos son `RealLocalWifiSyncE2eTest.realAppClientReceivesOperationsFromRealPeer` y `RealLocalWifiSyncSeederTest.seedOperationForPeer`, que requieren un segundo peer. No hubo cambios en sincronización; la actualización reactiva se comprobó mediante emisiones del repositorio en pruebas aisladas. La prueba E2E de dos dispositivos queda pendiente.

### Capturas y lanzamiento

Se instalaron `app-debug.apk` y `app-debug-androidTest.apk` en el AVD. Se ejecutaron los tests de captura y se extrajeron **25 PNG**: ficha de los tres estados para tres temas y dos modos claro/oscuro (18), seis capturas de línea temporal larga y una de actividad única. Se revisaron visualmente capturas verdes, moradas y ultramar, en variantes claras y oscuras; los conectores, pistas de progreso e iconos de ubicación respetan el tema activo.

La app normal se lanzó en frío después de conceder el permiso de notificaciones exclusivamente en el AVD. `com.majyd.casa/.MainActivity` quedó como actividad reanudada, el proceso permaneció activo y la consulta de Logcat no mostró `FATAL EXCEPTION` ni ANR de Domestic.

## Limitaciones

- No se encontró un AVD de tableta disponible. La clase existente comprueba también un destino largo en ventana estrecha con escala de fuente aumentada, pero no sustituye la validación en tableta.
- La sincronización real entre dos dispositivos no se volvió a probar: los dos tests E2E requieren un peer que no estaba disponible. Las rutas de observación y las actualizaciones de estado sí se probaron localmente.
- El próximo preparativo con fecha límite está omitido porque el modelo no proporciona fechas de vencimiento.
- No se desarrollaron presupuesto, reservas, servicios, documentación, recuerdos, fotos, notas de viaje ni nuevos accesos sin destino; corresponden a intervenciones posteriores.

No se hizo commit ni push.
