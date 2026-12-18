# ICO03 | Consolidación de iconografía

**Resultado: CONSEGUIDO.** Se ha validado la protección técnica, no un rediseño ni la campaña de sincronización.

## Estado y alcance

Inicio: árbol limpio, un módulo (:app), ICO02 con 49 identificadores, 48 vectores y cero excepciones. El verificador temporal solo analizaba src/main y eliminaba comentarios con expresiones regulares. La prueba de carga suponía una única reutilización.

- ICO03.01: retirados implementation(libs.compose.material.icons) en app/build.gradle.kts y compose-material-icons en gradle/libs.versions.toml. Sin cambios de versión, exclusiones ni retirada de Material 3. :app:dependencies no lista material-icons-* en ninguna configuración. :app:dependencyInsight --configuration debugRuntimeClasspath --dependency material-icons confirma que no quedan transitivas. El informe general marca FAILED en debugImplementationDependenciesMetadata para ui-tooling y ui-tooling-preview, no en los classpaths de compilación o ejecución. dependencyInsight confirma 1.10.0 para ambos en debugRuntimeClasspath mediante el BOM 2025.12.00. Sin cambios ajenos.
- ICO03.02: eliminado app/iconography-baseline.txt y el mecanismo de excepciones.
- ICO03.03: app/iconography.gradle.kts ejecuta verifyIconography desde preBuild y check (una vez en la ejecución conjunta). Revisa Kotlin y Java bajo app/src, incluidas variantes y pruebas, recursos XML, manifiestos y dependencias declaradas en las configuraciones de app. Los diagnósticos de código incluyen ruta, línea, infracción y alternativa. Distingue comentarios anidados, caracteres, cadenas escapadas y multilínea, URL y expresiones interpoladas. Solo se autoriza el renderizador para Icon y el enum para recursos.
- ICO03.04: validación de nombres, asociaciones, recursos base, huérfanos, XML, viewport, trazados, opacidades, reflejo RTL y licencia MIT. app/src/androidTest/java/com/majyd/casa/ui/home/HomeIconTest.kt verifica carga Android, tamaño, RTL y destinos sin limitar cuántos identificadores pueden compartir un recurso. Sin cambios en los 49 identificadores ni los 48 recursos (20 Duotone); Lunch y WeeklyMenu comparten fork-knife.
- ICO03.05: AGENTS.md y docs/ICONOGRAFIA.md establecen uso obligatorio, reutilización, componentes semánticos, temas, accesibilidad, ejemplos y exclusiones legítimas para imágenes y contenido. Aplicable también a Viajes.
- ICO03.06: testIconographyPolicy integrado en verifyIconography. Casos en memoria; no se escriben infracciones en producción.

## Resultados de muestras

Cada fila de rechazo indica que se detectó la infracción esperada.

| Caso | Resultado |
|---|---|
| DomesticIcon(DomesticIcons.Back, null) | Admitido |
| Comentario de línea y bloque anidado | Admitido |
| Cadena URL con referencia aparente | Admitida |
| Literal multilínea con Icon y recurso | Admitido |
| URL seguida de Icon real | Rechazado |
| Cadena con apertura de comentario seguida de Icons.Default | Rechazado |
| Icons.Filled en interpolación | Rechazado |
| Importación con comodín | Rechazada |
| Importación individual | Rechazada |
| Importación IconButton | Admitida |
| AutoMirrored.Filled.ArrowBack | Rechazado |
| Alias de Material Icons | Rechazado |
| Material completamente cualificado | Rechazado |
| Alias de Compose Icon | Rechazado |
| Compose Icon cualificado | Rechazado |
| R.drawable.ic_ph_house_duotone directo | Rechazado |
| Icon directo | Rechazado |
| Default, Filled, Outlined, Rounded, Sharp, TwoTone, AutoMirrored con espacios | Siete rechazos |
| Icon en DomesticIcon.kt | Admitido |
| Recursos en DomesticIcons.kt | Admitidos |
| Dos entradas comparten recurso | Admitidas |
| Recurso inexistente | Rechazado |
| Recurso huérfano | Rechazado |
| material-icons-extended | Rechazado |
| material3 | Admitido |

Prueba adicional: un init script temporal añadió material-icons-core:1.7.8 en la configuración aislada ico03Probe. verifyIconography falló con código 1 identificando configuración y dependencia. Script retirado y verificación normal repetida con éxito.

## Verificación final

- verifyIconography y verifyStringEncoding: correctos, repetidos tras la prueba negativa.
- assembleDebug: correcto. APK en app/build/outputs/apk/debug/app-debug.apk.
- testDebugUnitTest: 67/67. check: correcto, incluidas 67/67 de release.
- lintDebug: 0 errores, 85 advertencias. Gradle también advierte sobre funcionalidades obsoletas de cara a Gradle 10.
- connectedDebugAndroidTest: Medium Phone API 36, emulator-5570 de solo lectura. XML: 46 casos, 44 superados, 0 errores o fallos y 2 omitidos (realAppClientReceivesOperationsFromRealPeer y seedOperationForPeer, sin segundo terminal). Pasaron themedHome, vectorsLoad, themedCatalogue y moduleNavigation. El AVD temporal se cerró.
- git diff --check: sin errores, avisos de normalización LF/CRLF.

## Límites

El análisis léxico no resuelve tipos, reflexión ni código generado fuera de app/src. La estructura vectorial se complementa con la compilación Android y la carga real en el AVD, no con un comparador visual. No se ha simulado un idioma RTL: se comprueba la propiedad autoMirrored. La semántica y las sustituciones decorativas requieren revisión humana. No se han cambiado pantallas, colores, lógica, Viajes, datos, navegación ni sincronización. Los ajustes visuales de ICO04 quedan fuera del alcance. Sin commit ni push.

Este informe, INFORME_ICO03.md, completa los archivos indicados en los apartados anteriores.
