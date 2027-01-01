# INFORME_PLA02_C — Simplificación del itinerario e iconografía

## Resultado

Cambios funcionales implementados. Los checks de actividades se retiraron de Planes y el tipo ahora requiere una selección explícita al crear. La compilación debug, pruebas unitarias y verificaciones estáticas finalizaron correctamente y se generó el APK actualizado. La revisión visual en dispositivo sigue pendiente porque ADB no respondió.

## Causa confirmada de la iconografía

- La ruta de tipo conserva el valor: `PlanActivityEditorScreen` pasa `type` al ViewModel, `RoomPlanRepository` lo escribe en `PlanActivityEntity.type`, las lecturas lo recuperan y `PlanSyncApplier` conserva `activityType`.
- En altas, el editor inicializaba silenciosamente el tipo como `OTHER`; por tanto, crear sin abrir el selector almacenaba el icono genérico.
- Además, el mapeo visual compartido de Viajes agrupaba deliberadamente varios tipos bajo un icono común y usaba Calendar como fallback. Aunque se seleccionaran tipos distintos, parte de ellos seguía viéndose igual.

## Correcciones

- Las actividades nuevas comienzan sin tipo seleccionado y muestran «Seleccionar tipo». La validación existente impide guardarlas hasta que el usuario elige un tipo.
- El selector compartido admite una resolución de iconos opcional. Planes utiliza una correspondencia visual propia con `DomesticIcons` ya existentes; el catálogo, sus valores y el comportamiento predeterminado de Viajes no cambian.
- Actividades editadas conservan su tipo; valores desconocidos no producen excepción, mantienen el dato y se representan con el icono genérico hasta que el usuario seleccione otro.
- Se retiraron checks, etiquetas de estado y acciones de cambiar realización de la timeline y los detalles de actividades de Planes. También se retiró la operación local de toggle del repositorio y ViewModel.
- La selección de actividad actual/siguiente ya no consulta `completed`: solo usa fecha, hora actual, inicio y fin; solapamientos se resuelven por orden estable de inicio, creación e identificador.

## Compatibilidad y consumidores

- Preparación mantiene sus checks y operaciones sin cambios.
- El campo `completed`, sus valores y el payload de sincronización permanecen. No hay migración ni reinicialización masiva; guardar otros campos de una actividad conserva el valor local existente.
- Viajes continúa usando sus checks, acciones, estado, reglas e iconos. El selector mantiene el resolvedor de Viajes por defecto; solo Planes pasa el suyo.
- Se añadieron pruebas unitarias para el foco temporal independiente del estado y la diferenciación/fallback de iconos de Planes.

## Validación y límites

- `git diff --check` no detectó errores de whitespace. La ejecución final de Gradle completó `testDebugUnitTest`, `verifyThemeIntegration`, `verifyStringEncoding`, `verifyIconography` y `assembleDebug` correctamente.
- Durante la validación se detectó una compilación concurrente de Android Studio reteniendo `R.jar`; no se cerró el proceso del IDE. Al quedar libre el artefacto, la ejecución final terminó correctamente.
- Se generó un APK nuevo en `app/build/outputs/apk/debug/app-debug.apk`.
- En una comprobación posterior, ADB respondió y se arrancó el AVD `Medium_Phone_API_36.0`. El APK se instaló mediante `adb install -r` y Domestic abrió correctamente.
- La inspección visual solo alcanzó la configuración inicial del hogar. No se guardaron datos de prueba, no se llegó a la pantalla de Planes y no se verificaron los seis temas; esa revisión visual sigue pendiente.
- El teléfono físico conectado no se utilizó. La política de sesión bloqueó la consulta de su instalación; todas las operaciones visuales se limitaron al AVD.
- La conservación efectiva de tipos en Room y sincronización se corroboró siguiendo el código; no se declara una transferencia real entre dispositivos.
- No se añadieron tipos de actividad ni recursos gráficos; `SHOW`, `CULTURAL_VISIT` y demás opciones usan las categorías y símbolos ya disponibles.
- El APK final validado permanece en `app/build/outputs/apk/debug/app-debug.apk`; la revisión visual funcional de Planes requiere completar primero la configuración inicial del AVD con datos sintéticos.
