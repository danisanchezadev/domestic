# Informe VIA12-R4 — Editor de horas y editor de actividades

## Estado

**PARCIAL / NO VERIFICADO en dispositivo.** Se implementó la consolidación del control horario y se añadió cobertura instrumentada de edición y persistencia. El defecto original fue comunicado por el usuario, pero no se ha podido reproducir mediante interacción manual en un teléfono/emulador durante esta intervención.

## Diagnóstico y cambios

- El control anterior aceptaba `String` y reescribía el estado del campo durante la entrada. También avanzaba el foco al completar dos cifras, limpiaba el foco tras los minutos y normalizaba una cifra en `onFocusChanged`. Esa combinación podía mover la selección/cursor o alterar el valor mientras el usuario sustituía o corregía texto. Es una causa plausible respaldada por el código, no una reproducción observada del fallo en hardware.
- Se eliminó esa implementación de `ActivityEditorScreen.kt` y se creó un componente compartido `TripTimeInput.kt` para la edición horaria de Viajes.
- El componente conserva `TextFieldValue` (texto y selección), admite hasta dos dígitos, mantiene HH y MM separados, presenta `:` fijo y solo avanza mediante IME Siguiente. Hecho retira el foco; la escritura normal no dispara avance automático, cierre del teclado ni relleno de cero.
- Las funciones de dominio distinguen vacío de medianoche, aceptan una cifra y normalizan solo al convertir/confirmar, y rechazan hora/minuto parciales o fuera de rango. Los errores se presentan junto al control y los valores no se borran por fallo de validación.
- El editor usa el componente compartido y mantiene el selector de tipo expandible debajo del campo, fecha compacta y campos horarios en paralelo cuando hay ancho suficiente.
- La prueba instrumentada añadida escribe y reemplaza horarios en el editor, guarda y verifica la persistencia; cubre escritura de más de una cifra y sustitución completa. No equivale a probar teclado físico ni a una prueba visual manual.

## Verificaciones

- `:app:compileDebugKotlin` pasa después de añadir imports Compose faltantes y corregir `rememberSaveable` al overload `stateSaver` para mantener `MutableState<TextFieldValue>`. El primer build tardó ~42 minutos y el siguiente tras las correcciones ~10 minutos, con KAPT/Kotlin usando varios GB y alta CPU.
- `:app:testDebugUnitTest`: pasó.
- Prueba instrumentada `TripsDashboardUiTest.activityTimeFieldsCanBeReplacedAndPersistTheExactEnteredMinutes`: pasó en el AVD `Medium_Phone_API_36.0` / Android 16. Escribe 09:35 y 17:45, sustituye por 08:05 y verifica valores guardados.
- La suite instrumentada completa terminó con 2 fallos de UI (ver VIA13-R2); la prueba de horario pasó.
- Prueba de navegación de Información que fallaba por dos nodos con descripción «Volver» pasó aislada tras hacer la etiqueta del regreso específica.
- `VisualAuditTest.illustratedRoutes` falló una vez dentro de la suite completa al no encontrar «Nuevo viaje» y pasó al repetirlo aislado. No se modificó ese test ni el módulo de viajes principal para ocultar el fallo.
- Teclado físico/OEM y edición manual no se verificaron; la comprobación real fue instrumentada en un AVD Android 16.
- El APK debug se instaló en `emulator-5554`; el proceso `com.majyd.casa` arrancó y siguió vivo. Android mostró el controlador del permiso de inicio sobre la app; el estado no permite afirmar una inspección visual manual de la Activity.

## Archivos

- `app/src/main/java/com/majyd/casa/ui/trips/ActivityEditorScreen.kt`
- `app/src/main/java/com/majyd/casa/ui/trips/TripTimeInput.kt`
- `app/src/test/java/com/majyd/casa/ui/trips/ActivityEditorRulesTest.kt`
- `app/src/androidTest/java/com/majyd/casa/ui/trips/TripsDashboardUiTest.kt`

## Pendiente

Falta probar manualmente teclado físico/OEM y casos exhaustivos de selección/cursor/borrado en el dispositivo del usuario. La interacción Compose instrumentada y la persistencia sí se comprobaron en AVD.

## Calidad aplicable

Se tuvieron en cuenta `F18` (vacío/rango y valor ausente), `F20` (guardado no duplicado), `T05` (resultado observable y persistencia), y las normas de Compose/Room de `docs/Normas_calidad_para_AGENTS.md`.
