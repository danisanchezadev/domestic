# INFORME_PLA02_B — Integración visual de la ficha de Planes

## Resultado

Implementación visual aplicada en la ficha individual de Planes y APK debug generado desde el código final. No se realizó revisión visual renderizada: ADB está instalado, pero la consulta de dispositivos no respondió dentro de 10 segundos.

## Diferencias identificadas

- La ficha usaba fondo y controles de color Material genéricos, mientras que el listado ya consumía `HomePalette`; por ello la continuidad visual no estaba garantizada para las seis combinaciones de tema.
- Preparación se representaba como filas sin una superficie agrupadora y la timeline obtenía fondo, conectores, iconos y texto directamente de `MaterialTheme`.
- Los nombres de participantes se presentaban en chips separados, añadiendo densidad visual para información secundaria.

## Cambios realizados

- La ficha consume `homePalette()` para el fondo, texto, superficies, bordes y acciones temáticas.
- La cabecera conserva la foto o ilustración existente, con esquinas y márgenes redondeados. Las acciones usan superficies opacas y borde temático para mantener legibilidad sobre fotografías claras u oscuras; la eliminación conserva su color semántico de error.
- Nombre, fecha y participantes usan una jerarquía compacta; los nombres se muestran como texto corrido y los campos ausentes siguen ocultos.
- Preparación conserva una única superficie para la lista, separadores discretos, controles accesibles y las operaciones existentes. Su estado vacío continúa siendo una acción discreta.
- La timeline recibe colores de Planes para superficie, borde, conectores, iconos, texto y control de realización. Se mantienen sus dimensiones, conectores adaptables, actividad resaltada y acciones.
- `ActivityTimeline` admite una variante visual opcional. Si no se proporciona, conserva los colores Material anteriores; Viajes no necesita cambios en sus consumidores y mantiene su presentación actual por defecto.

## Comportamiento conservado

No se modificaron modelos, formularios, entidades, migraciones, ordenación, reglas de foco temporal, estados, navegación, fotografías, agenda ni sincronización. Preparación e itinerario continúan usando sus observadores y operaciones actuales.

## Validación y límites

- `:app:assembleDebug` finalizó correctamente y generó `app/build/outputs/apk/debug/app-debug.apk`.
- `verifyThemeIntegration`, `verifyStringEncoding` y `verifyIconography` se ejecutaron sobre el código final.
- El ejecutable ADB está en `C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools\adb.exe`; `adb devices -l` volvió a quedar sin respuesta tras 10 segundos. No se inspeccionó la pantalla renderizada.
- La comparación de seis variantes, teléfono/tablet, escalado de texto, fotos claras/oscuras y contenido extenso queda pendiente de revisión del propietario en un dispositivo disponible.
- No se afirma que la coherencia visual esté aprobada visualmente hasta que el propietario pueda revisar la pantalla.

## Cambios deliberadamente fuera del alcance

No se alteraron formularios ni el aspecto de Viajes, Home, la pantalla principal de Planes u otros módulos. PLA02-C y PLA02-D no se iniciaron.

## Corrección de continuidad y acabado de ficha

- Se identificó que dos campos aprobados, `departureMinutes` y `showInAgenda`, habían sido retirados localmente de `PlanItem` y de la firma de `PlanRepository.savePlan`, aunque `RoomPlanRepository`, `PlansViewModel` y la interfaz aún los utilizaban.
- Se repusieron selectivamente ambos campos y parámetros. La hora de salida opcional y la preferencia opcional de Agenda permanecen intactas; no se modificaron entidades, migraciones ni payloads.
- Se conservaron las dos consultas auxiliares añadidas en `PlanDao`; no alteran las reglas de planes y no se restauró el archivo completo.
- En el detalle individual de actividad se quitó la etiqueta textual del tipo, conservando el nombre y el icono que sigue derivándose del tipo. Se redujo el espacio superior de la tarjeta de información.
- La fila de volver/editar/eliminar ahora respeta el inset de la barra de estado. Los controles circulares de 48 dp, su separación de 8 dp y la confirmación de eliminación se mantienen.
- La corrección se revisó en código. La revisión visual en los tres temas y ambos modos queda pendiente si ADB no está disponible.

## Validación de esta corrección

- Se comprobó estáticamente que `PlanItem`, `PlanRepository.savePlan`, `RoomPlanRepository` y `PlansViewModel` vuelven a compartir los parámetros de salida y Agenda.
- `git diff --check` no detectó errores de whitespace.
- `verifyThemeIntegration`, `verifyStringEncoding` y `verifyIconography` finalizaron correctamente.
- `:app:assembleDebug` finalizó correctamente y generó `app/build/outputs/apk/debug/app-debug.apk`.
- `adb devices -l` no respondió dentro de 10 segundos; no se realizó comprobación visual en los seis temas ni se alteró el emulador.
- El diff completo anterior a la corrección quedó respaldado en `C:\Users\majyd\OneDrive\Documents\ChatGPT\App asignación tareas\PLA02-B-local-backup-20270101-235946.patch`. Se conservaron localmente los dos métodos auxiliares que ya estaban en `PlanDao`; no se requieren para la corrección de contrato y no se incluyeron en este commit.
