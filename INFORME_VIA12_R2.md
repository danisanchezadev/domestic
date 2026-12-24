# Informe VIA12-R2 — Consolidación del itinerario

Referencia de partida: `9ddbe6dff530cc3a9e6c91de1c4bc717c402a197`.

## Resultado

**PARCIAL**. La implementación, migración, sincronización ordinaria, pruebas unitarias, compilación del APK y compilación instrumentada están completadas. No se pudieron ejecutar pruebas instrumentadas ni inspeccionar la interfaz en dispositivo: ADB arrancó, pero no enumeró ningún dispositivo; el AVD existente `Medium_Phone_API_36.0` terminó sin registrarse. No se declara verificado visualmente lo que no se pudo observar.

## Base conservada

- Se conserva la selección diaria y navegación explícita de VIA09, la cabecera temática, el editor de pantalla completa de VIA12-R1, los tipos/iconos centralizados en `TripActivityPresentation` y la línea temporal compartida con la ficha del viaje.
- Las actividades que quedan fuera de las fechas actuales siguen almacenadas y visibles en el bloque correspondiente. El cambio de fechas no las elimina ni las reasigna. Se pueden abrir y mover manualmente a una fecha válida.
- Se mantienen versionado, operaciones ordinarias de sincronización y tombstones existentes.

## Cambios realizados

- La selección del itinerario se conserva como fecha absoluta entre recomposiciones y cambios ordinarios de datos. Una solicitud de navegación explícita abre el día solicitado; el valor inicial sigue siendo el día actual para un viaje en curso y el primero para viajes futuros o realizados. Si cambia el intervalo, se conserva la fecha si sigue dentro; si no, se ajusta al límite más próximo.
- El selector presenta abreviatura del día, número, mes e indicador de hasta tres puntos; el resumen muestra fecha española, año, posición del día en el viaje y recuento real de actividades. La acción `Nueva actividad` aparece antes de la línea temporal.
- Las actividades con hora de inicio se ordenan cronológicamente. Las que no tienen inicio se muestran bajo `Sin horario definido`, ordenadas por título e identidad. Una actividad que solo tiene hora final muestra `Fin HH:mm`; las actividades sin horario no reciben una hora ficticia.
- Pulsar el contenido abre la ficha de consulta, con tipo, fecha, horario, duración, ubicación y notas. La ubicación se puede abrir mediante URI geo en una aplicación externa; si no hay una, se informa con un aviso. El menú contiene editar/cambiar día y eliminar; eliminar requiere confirmación.
- En viajes actualmente en curso se muestra una casilla de realización junto al icono y antes del menú. El icono original, el texto, la posición y los conectores no cambian al marcarla. El estado se puede revertir.
- El editor conserva borradores con `rememberSaveable`, conserva tipos históricos incluso si ya no están en el catálogo, permite inicio/final independientes y acepta solo hora final. La duración manual se distingue de la calculada. La noche siguiente requiere marcar explícitamente `Termina al día siguiente`; no se infiere solo por el orden de las horas. Si un cambio de zona horaria hace que las horas locales no permitan obtener una duración válida, el usuario puede introducir minutos manuales.
- Al guardar se identifican solapamientos solo cuando ambos intervalos son calculables y fiables. El aviso enumera actividades conflictivas, no bloquea el guardado y permite continuar. Actividades simultáneas son válidas si el usuario así lo decide.
- Room pasa de versión 53 a 54 con migración no destructiva. Los registros existentes conservan sus datos y se infiere el flag de noche solo en casos donde la duración almacenada demuestra el cruce; duraciones históricas que no se pueden obtener de sus relojes se marcan como manuales.
- `completed`, `endsNextDay` y `durationIsManual` se incluyen en las operaciones normales de actividad. Payloads antiguos que no incluyen esos campos conservan los valores locales cuando el registro ya existe; para nuevos registros se aplican los valores iniciales compatibles.

## Vinculación de servicios

Se conserva el vínculo existente desde servicios hacia actividades: el editor de servicio mantiene `relatedActivityIds`, y el detalle del servicio sigue mostrando las actividades relacionadas. El modelo de actividad no dispone de una relación inversa ni el editor de actividad ofrecía selección de servicios; no se introdujo una relación paralela ni se amplió VIA13. La edición de actividades conserva los vínculos existentes al no modificar esos datos.

## Verificaciones ejecutadas

- `:app:compileDebugKotlin`: superado.
- `:app:compileDebugAndroidTestKotlin`: superado.
- `testDebugUnitTest`: superado, incluidos casos de duración nocturna explícita, detección fiable de solapamientos y etiquetas de horario final/sin hora.
- `verifyIconography`: superado.
- `verifyStringEncoding`: superado.
- `lintDebug`: superado. El compilador sigue mostrando avisos ya existentes de APIs/deprecaciones en varios módulos; no se modificaron como parte de VIA12-R2.
- `assembleDebug`: superado. APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Migración Room 53→54 y aplicación de payloads de actividad se compilaron en las pruebas instrumentadas. La ejecución de estos tests en Android no se realizó.
- ADB respondió, pero `adb devices -l` mostró la lista vacía. `emulator -list-avds` mostró `Medium_Phone_API_36.0` y `Medium_Tablet`. Se intentó una vez el AVD de teléfono sin borrar datos: el proceso terminó y nunca apareció en ADB. No se repitió el arranque ni se ejecutaron `connectedDebugAndroidTest` o inspección visual.
- `git diff --check`: superado tras la última edición de código y documentación (solo avisos de conversión LF/CRLF de Git en archivos editados).

## Cobertura añadida y límites

- Pruebas unitarias de las reglas de duración y solapamiento y de la representación de horarios sin inicio/con fin de día.
- Prueba instrumentada de migración de 53 a 54, incluyendo datos históricos, duración nocturna y duración manual.
- Pruebas instrumentadas de sincronización para estado realizado y campos opcionales históricos, y de actividad con fecha final únicamente/fuera del intervalo. Compilan, pero no se ejecutaron al no haber dispositivo.
- La apertura visual de ficha, el menú y su confirmación, el control de realización, los tres temas, tablet, ciclo de vida durante rotación y la navegación real quedan pendientes de emulador/dispositivo. Tampoco se verificó en pantalla el comportamiento real de apertura del mapa.
- No se añadió vínculo nuevo actividad-servicio por no existir en el modelo/camino de edición de actividad; el vínculo actual de servicio a actividad se conserva.

## Calidad y antipatrones pertinentes

- `F18`: validación de fecha, intervalos y campos opcionales sin confundir ausencia con cero.
- `F20`: se conserva el mutex de guardado de actividad en ViewModel y el botón se desactiva durante guardado.
- `D04` / `D11`: la operación de actualización de actividad conserva identidad/versionado y tombstone; se añadieron campos de sincronización sin retirar los anteriores.
- `P08`: estado de realización y encolado de la operación ordinaria se realizan en la transacción Room del repositorio.
- `T02`: pruebas instrumentadas y visuales se declaran no ejecutadas, no superadas, por falta de dispositivo ADB.

## Bloqueos y seguimiento

El bloqueo pendiente es de entorno de ejecución: el AVD no quedó disponible como dispositivo ADB. Se requiere que Android Studio o el emulador permita arrancar uno de los AVD existentes y que `adb devices -l` lo muestre como `device`. Después deben ejecutarse `connectedDebugAndroidTest` y una inspección visual del itinerario/editor, incluidos modo oscuro, tamaños de texto y navegación. Hasta entonces VIA12-R2 permanece **PARCIAL**.

## Continuación de validación (24-12-2026)

El entorno se recuperó en esta sesión. El AVD `Medium_Phone_API_36.0` apareció como `emulator-5554`, Android 16, arranque completo y 9,4 GB disponibles en `/data` (16 GB totales). No se borraron datos ni se ejecutó wipe.

- `connectedDebugAndroidTest` ejecutó la suite local. De los 133 tests contabilizados por el reporte, 7 E2E de Wi-Fi/peer quedaron omitidos explícitamente por sus condiciones de QA; se registró un fallo en el cierre de `ActivityScenario` de `tappingHighlightedActivityCardOpensItsItineraryDay`, con estado final `PAUSED` y sin `FATAL EXCEPTION` de Domestic. La repetición aislada del mismo test pasó.
- Los tests de migración, sincronización de coordenadas, navegación/editado del editor y demás tests locales sí se ejecutaron. El fake de repositorio instrumentado se amplió para implementar el contrato actual de `saveActivity`.
- La suite no demuestra interoperabilidad de archivos ni sincronización en vivo entre dos peers. La inspección manual de pantalla, selección de una foto real y verificación real de mapa siguen pendientes.

VIA12-R2 queda **PARCIAL**: la infraestructura local ADB dejó de ser un bloqueo, pero los escenarios de peer real y la inspección manual no se consideran superados por los tests locales.
