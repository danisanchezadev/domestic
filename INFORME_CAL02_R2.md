# CAL02-R2 — Consolidación de la integración visual

## Resultado

**PARCIAL.** Se consolidó el selector compartido, se verificaron sus operaciones y se recorrió el editor en seis combinaciones mediante pruebas instrumentadas. No se pudo hacer una inspección visual manual de las seis variantes ni verificar por píxeles el color interior del día seleccionado: el emulador no ofrece una ventana visible al escritorio, `UiAutomation.takeScreenshot()` devolvió `null` y una prueba de captura con PixelCopy falló. No se atribuye ese bloqueo al código de producción.

## Revisión y decisión de componente

La búsqueda de `DatePickerDialog`, `DatePicker` y `rememberDatePickerState` en `app/src/main/java/com/majyd/casa/ui` no encontró otro selector Compose compartido ni implementaciones en otros módulos. Los tres consumidores relacionados pertenecían a Viajes: elección de fecha de actividad, fechas del viaje y fecha opcional de servicio.

El componente pasa a `ui/components/DomesticDatePickerDialog.kt`, con nombre independiente de Viajes. Se reutiliza desde los tres puntos existentes; no se sustituyeron otros formularios porque no había selectores duplicados que lo requirieran. Material 3 Compose consume el `CasaTheme` activo; no se añadió otra paleta ni dependencia.

## Cambios

- Conserva fecha inicial, confirmación, cancelación, límites inclusivos, selección opcional y acción de quitar fecha. Los consumidores mantienen el formato/persistencia que ya tenían.
- Configura `yearRange = 1..9999`. La selección de 2150 se confirma en prueba instrumentada, de modo que no se aplica el intervalo predeterminado 1900–2100 de Material 3. No se cambian las validaciones de negocio de viajes.
- `verifyThemeIntegration` ahora detecta importación directa, alias y referencia completamente cualificada a `android.app.DatePickerDialog`. El propio task prueba esos tres patrones. No se añadió un veto general a colores hexadecimales: Viajes tiene recursos temáticos de cabecera y otros colores gráficos/semánticos legítimos, por lo que ese detector produciría falsos positivos.
- `AGENTS.md` completa el principio de continuidad: tema activo y preferencias permanentes, roles semánticos, revisión previa de componentes compartidos y rechazo de regresiones confirmadas como “aceptables” solo porque compilen aisladamente.

## Verificaciones realizadas

- `TripDatePickerThemeTest`: 2 pruebas pasaron en `Medium Phone API 36.0`. La matriz recorre verde, morado y ultramar en claro/oscuro, valida diálogo, calendario, botones, cambio de tema y confirmación de una fecha de 2150; además prueba quitar una fecha opcional.
- `TripsDashboardUiTest.activityEditorAndDatePickerFollowAllThemeVariants`: pasó en el emulador; recorre editor y selector en las seis combinaciones, y comprueba título, selector de tipo, horas HH/MM, ubicación, acceso a mapa, notas, guardado, menú de tipos y abrir/cancelar fecha.
- `TripsDashboardUiTest.activityTimeFieldsCanBeReplacedAndPersistTheExactEnteredMinutes`: pasó; sigue guardando los minutos esperados tras reemplazar entradas.
- `verifyThemeIntegration` reconoce los tres mecanismos de bypass indicados.
- La revisión de fuentes encontró que cabeceras, campos, estados, controles, botones, dropdowns y errores del editor consultan `MaterialTheme.colorScheme`; los recursos de cabecera cambian según la preferencia del tema. No se confirmó otro color morado fijo en los consumidores revisados.

## Verificación visual y limitaciones

Las pruebas instrumentadas demuestran renderizado/visibilidad Compose y comportamiento de estado; **no demuestran el color de los píxeles interiores** del calendario o de cada control. Se intentó capturar el nodo calendario para comprobar el acento del día seleccionado, pero PixelCopy falló con `Failed waiting for PixelCopy!`; la captura de UI Automation de la prueba del editor también devolvió `null`. El inventario de ventanas de escritorio mostró Android Studio, pero ninguna ventana del emulador para inspección manual. Por ello no se afirma que se revisaran visualmente cabecera, foco, cursor, menú, mapa, diálogos y todos los estados del editor.

La prueba funcional de horas sí pasó. No se reprodujo ningún defecto horario durante esta intervención. No se verificaron manualmente contraste de estados deshabilitados/error ni los píxeles del contenido de reservas/mapa.

## Artefacto y publicación

El APK debug actualizado se genera en `app/build/outputs/apk/debug/app-debug.apk`. El commit y el push de R2 forman parte de esta entrega; el resumen de cierre verifica la referencia remota publicada.
