# Informe PLA01-R1

## Alcance y estado

PARCIAL. Se consolidaron los recorridos básicos de PLA01 sin iniciar PLA02–PLA05. La pasada final de `assembleDebug`, `testDebugUnitTest`, `verifyIconography` y `verifyStringEncoding` terminó correctamente después del último ajuste. `lintDebug` también terminó correctamente. No se pudo hacer validación visual o instrumentada en dispositivo por el fallo de arranque del daemon ADB descrito abajo.

## Cambios realizados

- Corregida la referencia `p.householdId` de `toggleActivity()` para usar el plan cargado.
- Separada la navegación de listado, ficha y formulario; Back y cancelar regresan al nivel anterior y el alta/edición solo cierra tras confirmar el guardado.
- Sustituida la entrada libre de hora por `TripTimeInput` y `TripTimeRules` de Viajes. Se valida rango, completitud y fin posterior al inicio sin reinterpretar entradas inválidas.
- Actividades y preparación admiten edición, estado realizado/pendiente y eliminación confirmada. La ficha y formularios son desplazables.
- Consultas conjuntas por plan para conteo y primera hora de actividades, en lugar de un observador individual por tarjeta.
- Reglas de rango de fecha y horario centralizadas en `PlanRules`; añadidas pruebas unitarias.
- El tombstone del plan es la autoridad para ocultar sus elementos. Se evita incrementar versiones hijas de forma distinta en cada dispositivo; las consultas filtran elementos cuyo plan está eliminado.
- Validación de hogar para participantes y aplicación de payloads.
- En sincronización, IDs de participantes históricos ausentes se conservan; IDs que resuelven a otra familia se rechazan.
- Carga/error de listado diferenciados de la ausencia real de planes.
- Cambiar la fecha del plan actualiza su clasificación sin recrear actividades ni tareas. Los estados de lista se recalculan al cruzar la medianoche.

## Pendiente / limitaciones

- La opción «Mostrar en Agenda» queda persistida, pero PLA04 implementará la proyección efectiva.
- Tipos/ubicaciones/mapas y timeline avanzada: PLA02.
- Carátulas: PLA03.
- Auditoría de sincronización, recuperación de dependencias fuera de orden y validación entre dispositivos: PLA05. No se afirma convergencia real.
- No se ha realizado revisión visual en emulador ni prueba instrumentada. El `adb.exe` del SDK está presente (Platform Tools 36.0.0), pero su daemon no inicia en `tcp:5037` y devuelve `could not read ok from ADB Server`; no se modificaron procesos ni datos para recuperarlo.
- `git diff --check` finalizó sin errores; Git solo informó de normalización LF/CRLF.
- `lintDebug` finalizó correctamente. Los warnings de deprecación y opciones KAPT no reconocidas no fueron errores.
- Las pruebas unitarias finales reportaron 170 casos en 37 suites, sin fallos ni errores. El APK final es `app/build/outputs/apk/debug/app-debug.apk` (SHA-256 `0A8C3260B83D20765B7BD99E08E9E2F7A90FB4890BF7FC0C665D0AD7791C81E6`).
- Permanecen advertencias generales de deprecación y una advertencia de opciones KAPT no reconocidas; no impidieron compilar ni ejecutar pruebas.
