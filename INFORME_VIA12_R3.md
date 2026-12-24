# Informe VIA12-R3 — Editor, ubicación y ficha de actividad

Fecha: 24-12-2026.

## Resultado

**PARCIAL**. La implementación está integrada al itinerario, compila, y sus pruebas locales y de interfaz instrumentadas cubren reglas de horas, guardado en el día seleccionado y navegación. No se verificó manualmente el selector nativo con una foto real ni la interacción visual de MapLibre en el emulador. La foto de actividad se conserva en el dispositivo donde se eligió; no se afirma que viaje a otros dispositivos porque el transporte de archivos de ARC03 continúa parcial.

## Diagnóstico de acceso

- Directorio de trabajo de la sesión: `C:\Users\majyd\OneDrive\Documents\ChatGPT\App asignación tareas`.
- Raíz Git efectiva: `C:\Users\majyd\AndroidStudioProjects\casa` (rama `main`, HEAD de partida `65c74dc`).
- La configuración declarada para esta sesión incluye como raíz escribible el directorio OneDrive del cwd, no la raíz Git AndroidStudioProjects. Esa diferencia entre cwd/root permitido y ubicación del repositorio explica el primer rechazo de escritura que se observó; no hay evidencia para atribuirla a un cambio del usuario ni de VS Code.
- Se solicitó autorización elevada para operar sobre la ruta original y fue concedida por el entorno; además `apply_patch` pudo editar el repositorio original. No se creó copia ni se trasladó el repo.
- Los cambios parciales de VIA12-R3 ya existían al reanudar: migración 54→55, coordenadas y primer cableado de fotos. Se conservaron y se completó el trabajo en el mismo árbol.

## Implementación

- Editor de pantalla completa para crear y editar actividades: nombre y tipo requeridos; selector de tipo filtrable, con búsqueda que ignora mayúsculas y acentos; fecha dentro del intervalo del viaje; campos de hora HH/MM separados, numéricos, con cero de dos cifras al perder foco, avance de foco y opción de dejarlos vacíos.
- Duración calculada desde horas cuando se puede, duración manual como alternativa y control explícito para cruce de medianoche. Se conservan validaciones de fecha y horario y se informa de solapamientos sin bloquear actividades simultáneas deliberadas.
- Foto mediante Photo Picker, ajuste panorámico reutilizando el recortador existente y almacenamiento temporal administrado como draft. Solo se importa a AttachmentStore al guardar; los drafts se descartan al cancelar, se conservan durante una edición y se limpian tras éxito/error. No se conceden permisos amplios de galería.
- Ubicación editable manualmente o elegible en un mapa interactivo con pin central y búsqueda solo tras acción del usuario. La pantalla no solicita permiso de ubicación del dispositivo. Latitud/longitud se validan y persisten junto al nombre.
- Ficha de actividad propia, desplazable, con foto/cabecera, fecha, horario, duración, ubicación, descripción y servicios ya relacionados; incluye volver, editar, eliminar y apertura de ubicación en un mapa externo.
- La tarjeta «Hoy» separa las actividades horarias de las que no tienen horario con el encabezado «Sin horario definido».
- Room pasa de 54 a 55 sin reconstrucción destructiva; los campos nuevos son foto local y coordenadas. Las coordenadas se incluyen en las operaciones normales de actividad, con compatibilidad de payload anterior cuando los campos no están presentes. Al aplicar tombstone remoto de actividad, la referencia de foto local se limpia y queda sujeta al mecanismo existente de limpieza de attachments.
- La identidad de la foto no se envía en el payload de actividad. Esta es una limitación deliberada mientras ARC03 no garantice la transferencia: una actividad sincronizada puede no mostrar su foto en el otro móvil.

## Mapa y servicios externos

Se eligió MapLibre Native Android (`org.maplibre.gl:android-sdk:11.11.0`) con teselas raster, sin clave ni cuenta. La plantilla HTTPS y la atribución se pueden cambiar desde la pantalla del mapa y se ofrece el enlace de informe de problemas. El cliente identifica la app con un User-Agent.

La búsqueda usa Nominatim únicamente al pulsar Buscar, serializa solicitudes a un máximo de una por segundo y limita la consulta a cinco resultados; no implementa autocomplete ni envía la ubicación actual. La búsqueda transmite el texto que el usuario introduzca a Nominatim, por lo que la interfaz advierte que no se escriban datos privados. La política pública de Nominatim exige como máximo una petición por segundo, User-Agent identificable y atribución; el uso del usuario debe seguir siendo moderado ([política de Nominatim](https://operations.osmfoundation.org/policies/nominatim/)). El servidor público de teselas OSM es best-effort, no ofrece SLA y requiere atribución visible, User-Agent propio, respeto de caché y no hacer prefetch ([política de teselas](https://operations.osmfoundation.org/policies/tiles/)).

## Pruebas y estado

- En la fuente final, la ejecución conjunta `:app:testDebugUnitTest :app:lintDebug :app:verifyStringEncoding :app:verifyIconography :app:assembleDebug` terminó correctamente.
- El APK final de depuración se instaló con éxito en `emulator-5554`. El proceso `com.majyd.casa` quedó activo tras lanzar la aplicación. La Activity no se pudo confirmar como reanudada mediante `dumpsys` y no se hizo inspección visual; la validación del lanzamiento es por instalación/proceso, no por pantalla.
- `git diff --check`: superado tras las últimas modificaciones.
- `compileDebugAndroidTestKotlin`: superado en una ejecución previa de la misma intervención; la suite instrumentada se ejecutó en el AVD descrito abajo.
- `TripsDashboardUiTest.activityEditorIsAFullScreenAndSavesOnceIntoTheSelectedDay`: pasó en ejecución aislada/clase; valida el flujo del formulario y un único guardado en la fecha seleccionada.
- `TripsDashboardUiTest.activeTripDetailUsesSharedClockAndShowsChronologicalTodayTimeline`: pasó en una ejecución aislada después de mostrar la sección sin horario y ajustar el scroll de prueba.
- La suite instrumentada global ejecutó los tests locales y omitió 7 pruebas E2E de peer/Wi-Fi. En una ejecución falló el cierre de `ActivityScenario` de `tappingHighlightedActivityCardOpensItsItineraryDay` con estado `PAUSED`, sin crash de Domestic; repetido aisladamente pasó. Esto se registra como fallo intermitente del harness/AVD aún no explicado por completo, no como prueba global limpia.
- El AVD seleccionado fue `emulator-5554` / Medium Phone API 36, Android 16; 9,4 GB libres de 16 GB. El AVD fue controlado por ADB; no había una ventana visible de emulador disponible en la sesión de escritorio para inspección manual.
- No se verificó con una imagen elegida manualmente desde un proveedor real ni se verificó visualmente el mapa conectado. No se declara superada esa parte.

## Antipatrones relevantes

- `F18`: fecha/hora parcial y ausencia se modelan aparte de medianoche; validación de rangos de fecha/coordenadas antes de persistir.
- `F20`: se conserva el mutex de guardado y se limpia el attachment importado si el guardado no confirma.
- `D04` / `D11`: migración Room no destructiva, versiones de actividad y payload con campos opcionales compatibles.
- `T02`: el flujo real del selector, red de mapa y evidencia visual manual no se presentan como verificados por pruebas unitarias.

## Pendientes

1. Resolver o aislar la intermitencia de cierre de `ActivityScenario` en la suite instrumentada completa; la repetición aislada del único test fallido pasó, pero no se presenta la ejecución global como totalmente verde.
2. Inspeccionar visualmente en un emulador visible el editor, la ficha, mapa, búsqueda, estados de error, tamaños y navegación.
3. Seleccionar una foto real con Photo Picker, aceptar recorte y comprobar persistencia y eliminación tras guardar/quitar/cancelar.
4. Probar metadatos/ubicación entre dispositivos. La foto compartida depende del cierre futuro de ARC03; no se afirma que la transferencia binaria esté resuelta.
