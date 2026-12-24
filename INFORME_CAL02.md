# CAL02 — Continuidad de decisiones y coherencia de tema

## Resultado

**PARCIAL.** Se corrigió la causa compartida y la prueba instrumentada recorrió las seis combinaciones de tema y modo oscuro. La interfaz se ejercitó en `Medium Phone API 36.0`; no se realizó una inspección visual manual de capturas de las seis variantes, por lo que no se declara esa comprobación visual como completada.

## Causa raíz

Los selectores de fecha de actividades, viajes y servicios utilizaban `android.app.DatePickerDialog`. Estos diálogos nativos se construyen con el tema XML de la Activity (`Theme.Casa`), no con el `CasaTheme` dinámico que Compose provee a la pantalla. Como resultado, su color de acento no seguía de forma fiable las preferencias verde, morado o ultramar ni el modo claro/oscuro. El morado observado en Ultramar provenía de ese selector independiente, no de la paleta ultramar de `Theme.kt`.

Los demás campos, controles y superficies de las pantallas revisadas ya consumían roles de `MaterialTheme.colorScheme`; no se encontró evidencia de una paleta morada duplicada en esos componentes. Los selectores de fecha eran el consumidor confirmado con esta causa.

## Correcciones

- Se incorporó `TripDatePickerDialog`, basado en Material 3 Compose. Hereda `CasaTheme` y sus roles activos, conserva selección, confirmación y cancelación, y admite límites de fecha y acción para quitar la fecha.
- Se sustituyeron los selectores nativos en `ActivityEditorScreen`, `TripsScreen` y `TripDetailScreen`, preservando las reglas de fechas, selección opcional y eliminación existentes.
- Se añadió `verifyThemeIntegration` a `app/build.gradle.kts` y a `check`: detecta imports directos de `android.app.DatePickerDialog` en la UI Compose, una repetición de la causa identificada.
- Se incorporó `TripDatePickerThemeTest`, que verifica el diálogo y los colores primarios esperados en verde, morado y ultramar, cada uno en claro y oscuro; cambia el tema sin recrear el estado y confirma que la fecha seleccionada se conserva.
- `AGENTS.md` incorpora el principio de continuidad, precedencia explícita de decisiones y un protocolo proporcionado para antes, durante y después de implementar cambios.

## Sistemas y calidad

Se reutilizan `CasaTheme`, los tokens `MaterialTheme.colorScheme` y Material 3 existente. No se creó una paleta para Viajes ni se añadieron dependencias. Se aplican como referencias de calidad `V16` (roles semánticos y coherencia cromática), `V17` (tema alternativo y modo oscuro) y `T08` (no extrapolar una captura o variante al conjunto). No se modificaron iconografía, paletas aprobadas, datos, persistencia, sincronización ni reglas de negocio.

## Verificaciones ejecutadas

- `connectedDebugAndroidTest` con `TripDatePickerThemeTest` en `Medium Phone API 36.0`: **1 prueba aprobada**, cubre seis variantes tema/modo y confirmación de fecha tras cambiar el tema.
- `assembleDebug`: aprobado.
- `testDebugUnitTest`: aprobado.
- `verifyThemeIntegration`: aprobado.
- `verifyStringEncoding`: aprobado.
- `verifyIconography`: aprobado.
- `lintDebug`: aprobado.
- `git diff --check`: aprobado.

La primera iteración instrumentada tuvo dos fallos en aserciones de prueba (importación incorrecta de APIs de Compose y supuesto de que el día aparecía como nodo de texto). Se corrigieron esas aserciones; el resultado final indicado arriba corresponde a la ejecución posterior satisfactoria.

## Validación visual y límites

La prueba se ejecutó en un emulador real y comprobó los nodos visibles del diálogo en seis combinaciones. No se capturaron ni inspeccionaron manualmente píxeles o capturas de cada variante, ni se recorrió manualmente toda la pantalla de edición de actividad. Esta limitación impide declarar la revisión visual manual completa; el componente reemplazado queda cubierto por la matriz automatizada y el tema de Compose.

## Artefacto

APK debug generado en `app/build/outputs/apk/debug/app-debug.apk`.

## Publicación

CAL02 se publicó en `main` mediante el commit `e8b8a7b355dec0c9c0ef306f0044fb35230b85cd`; el hash remoto se verificó con `git ls-remote`. La ampliación y estado de esta revisión se documentan en `INFORME_CAL02_R2.md`.
