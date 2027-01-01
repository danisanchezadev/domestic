# INFORME PLA02-D-R1

## Resultado

Consolidación correctiva de iconografía y formularios de Planes. No se modificaron entidades, versión de Room, payloads, reglas temporales ni sincronización. El alcance se limita a la presentación compartida de tipos y a la interfaz de Planes.

## Catálogo único e iconos

`TripActivityCatalog` es la única definición de identificador, denominación, categoría e icono. El selector compartido, timeline de Viajes, timeline de Planes y ficha de actividad consultan esa definición. Se retiró `PlanActivityPresentation` y la lista duplicada de IDs del modelo. Los identificadores y categorías anteriores permanecen; los valores no reconocidos recibidos por sincronización mantienen una presentación genérica. No se cambió la clasificación ni la información persistida de actividades.

Recursos Phosphor Duotone importados de la revisión fijada en `docs/ICONOGRAFIA.md`:

| ID | Phosphor | ID | Phosphor |
|---|---|---|---|
| FLIGHT | airplane | TRAIN | train-simple |
| BUS | bus | BOAT | boat |
| CAR | car | TAXI_TRANSFER | taxi |
| OTHER_TRANSPORT | bus | WALK | person-simple-walk |
| TRANSPORT | bus | ACCOMMODATION | bed |
| LODGING | bed | CHECK_IN | door-open |
| CHECK_OUT | door | RESTAURANT | fork-knife |
| CULTURAL_VISIT | bank | TOURIST_VISIT | map-pin |
| GUIDED_TOUR | signpost | EXCURSION | mountains |
| SHOW | microphone-stage | SHOPPING | shopping-cart |
| REST | bed | FREE_TIME | clock-countdown |
| OTHER | puzzle-piece | THEATER | mask-happy |
| CINEMA | film-slate | MUSEUM | bank |
| CONCERT | music-notes | EXHIBITION | buildings |
| CAFETERIA | coffee | BAR | wine |
| FAST_FOOD | hamburger | PARK | tree-evergreen |
| HIKING | person-simple-hike | ZOO | paw-print |
| AQUARIUM | fish | THEME_PARK | ticket |
| BEACH | umbrella | GAMES | game-controller |
| SPORT | soccer-ball | CYCLING | bicycle |
| POOL | swimming-pool | SPA | flower-lotus |
| METRO | tram | MARKET | basket |
| MEETING | users | CELEBRATION | balloon |

Se eligieron metáforas concretas, por ejemplo máscara para teatro, claqueta para cine, edificio para museo, música para concierto, árbol para parque, huella para zoo, pez para acuario y transporte ferroviario para metro. Reunión y algunos tipos amplios conservan iconos cercanos del catálogo existente cuando no hay una metáfora más específica en la revisión fijada. No se añadió biblioteca ni recurso rasterizado.

La prueba del catálogo comprueba los 46 IDs, unicidad, mapeo explícito de cada ID, etiquetas/categorías representativas y fallback desconocido. `docs/ICONOGRAFIA.md` documenta los recursos incorporados. La inspección semántica se hizo contra nombres y recursos oficiales Phosphor; queda pendiente la revisión visual humana de la cuadrícula de iconos.

## Interfaz

- Formulario del plan: conserva nombre, carátula, fecha, hora de salida, participantes y preferencia de Agenda. Guardar/Cancelar pasan a una barra inferior estable; el formulario se desplaza y queda limitado a una anchura máxima razonable en tablet.
- Formulario de actividad: mantiene nombre, tipo, horas, ubicación y validaciones; se limita el cuerpo a anchura de tablet y se tematiza explícitamente la cabecera.
- Se conserva el selector agrupado con búsqueda y los componentes existentes de DomesticDatePickerDialog, horas, participantes, ubicación, recorte y fotografía.
- La ficha mantiene la distribución aprobada; el icono del bloque Horario cambia de calendario a reloj.
- Las filas de preparación permanecen como elementos lazy y contiguos, sin el espaciado global anterior que interrumpía la superficie común.
- `PlansTheme` aplica colores de superficie Material 3 adicionales usados por diálogos y seleccionados. Los tests miden contraste de contenido y outline sobre las superficies para las seis combinaciones de tema/modo. No se modificó `CasaTheme` global.

## Incidencias y límites

- PLA-R14, composición diferida: preservada mediante filas lazy; el espaciado entre elementos de la lista se eliminó para mantener la superficie agrupada.
- PLA-R15, contraste/tema: corrección implementada y cubierta por pruebas de ratios en fondos concretos; inspección visual real realizada en el emulador para el tema morado claro. No se verificaron visualmente las otras cinco variantes.
- PLA-R17, iconografía/resolutores: fuente única implementada y cobertura automatizada explícita para los 46 mapeos; revisión visual de semántica pendiente.
- PLA-R18, formularios: estructura y acciones revisadas visualmente en el emulador para Nuevo plan, Nueva actividad y ficha del plan, en morado claro. Se detectaron barras superior/inferior claras separadas del fondo de formulario; se cambiaron sus contenedores a la superficie temática de fondo y se volvió a compilar e instalar el APK. La inspección de la pantalla posterior al arreglo confirmó la continuidad cromática.
- `CasaTheme` aún tiene un rol secundario morado en tema verde fuera de `PlansTheme`. Se aisló la corrección a Planes; la consolidación global queda fuera de alcance.
- PLA-R03, PLA-R08, PLA-R11, limpieza física de `completed`/`notes` y auditoría integral de carátulas siguen pendientes en sus fases ya asignadas.
- La inspección se realizó en `Medium_Phone_API_36.0` (emulator-5554), usando el SDK en `C:\Users\majyd\AppData\Local\Android\Sdk`. El APK actualizado se instaló sin borrar datos. Se revisaron visualmente el listado, la ficha, Nuevo plan y Nueva actividad en morado claro. No se inspeccionó el selector de tipos ni se cubrieron visualmente las otras cinco combinaciones temáticas, tablet, escalado de fuente o teclado abierto; esas comprobaciones siguen pendientes. No se modificaron ni guardaron datos del plan mostrado.
- Las verificaciones `verifyIconography`, `verifyThemeIntegration`, `verifyStringEncoding` y `testDebugUnitTest` finalizaron correctamente. El daemon requiere más memoria que 1,5 GB durante KAPT; con 3 GB de heap y 1 GB de metaspace la compilación y las pruebas terminaron correctamente. `assembleDebug` también terminó correctamente.
- APK generado después de la corrección visual: `app/build/outputs/apk/debug/app-debug.apk` (SHA-256 `8A519712FB438B50031295A68BAE2B5B0A0461F114770908C3DAC6F3A1D15B56`).
- No se afirma sincronización real entre dispositivos.

## Cambios principales

- `TripActivityPresentation.kt`, `DomesticIcons.kt`, recursos vectoriales Phosphor, `PlansTheme.kt`, formularios y resoluciones de icono en Planes/Viajes.
- Pruebas del catálogo y contraste.
- `docs/ICONOGRAFIA.md`, `docs/PLANES.md`, `docs/VIAJES.md`.

