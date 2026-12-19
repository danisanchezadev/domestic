# ICO04-A - Informe de cierre simplificado

Fecha de validación: 2026-12-19
Commit de referencia: `4e9fec873c9e671485f8c85b2c556a1f029c01fc`
Sin commit ni push.

## Alcance ejecutado

Se aplicó la reducción de alcance acordada. Se conservaron las mejoras anteriores y solo se corrigió un defecto reproducible de contraste en las acciones «Nueva receta» y «Nuevo plato» en tema oscuro.

En `DishesScreen.kt`, el `TextButton` que presenta ambas acciones ahora usa `MaterialTheme.colorScheme.onSurface` como color de contenido. En el tema oscuro verde, esto evita que el texto y el icono Add queden en verde claro de bajo contraste sobre la imagen de fondo. No se modificaron navegación ni lógica de platos.

En `VisualAuditTest.kt`, se añadió una opción de instrumentación para capturar exclusivamente las dos pantallas afectadas sin activar la matriz ampliada. Las capturas se escriben en el almacenamiento externo privado de la app de depuración para poder extraerlas del AVD. No altera el comportamiento de producción.

## Comprobaciones visuales

- `VisualAuditTest` aislada: 2 pruebas, 0 fallos.
- `VisualAuditTest` con captura limitada a Recetario y Catálogo de platos en verde oscuro: 2 pruebas, 0 fallos.
- Se revisaron visualmente `qa/ico04-a/ico04-recipe_book-GREEN-true.png` y `qa/ico04-a/ico04-dishes-GREEN-true.png` después del cambio. Las acciones son legibles y distinguibles sobre la superficie superior oscura.
- No se verificaron visualmente otros temas oscuros; no formaban parte de esta intervención simplificada.

## Suite instrumentada completa

Comando: `gradlew.bat connectedDebugAndroidTest --max-workers=1 --console=plain`
Resultado: BUILD SUCCESSFUL. El XML de resultados registra 48 pruebas, 0 fallos y 2 omitidas (46 aprobadas). Las omitidas son `RealLocalWifiSyncE2eTest.realAppClientReceivesOperationsFromRealPeer` y `RealLocalWifiSyncSeederTest.seedOperationForPeer`.

## Verificaciones finales

Ejecutadas conjuntamente con `gradlew.bat assembleDebug testDebugUnitTest verifyIconography verifyStringEncoding lintDebug --max-workers=1 --console=plain`:

- `assembleDebug`: correcto.
- `testDebugUnitTest`: 67 pruebas, 0 fallos, 0 omitidas.
- `verifyIconography`: correcto.
- `verifyStringEncoding`: correcto.
- `lintDebug`: correcto, sin errores fatales.
- `git diff --check`: correcto; solo reportó avisos de conversión LF/CRLF de Git para los dos archivos Kotlin editados, sin errores de whitespace.

## Reducción deliberada del alcance

No se ejecutaron ni se consideran superados: la matriz visual exhaustiva de temas/ancho/escala, tres ejecuciones consecutivas, regeneración masiva de capturas, auditoría transversal adicional ni homogeneización general de tamaños y alineaciones. No se inició ICO04-B.

## Archivos cambiados en este cierre

- `app/src/main/java/com/majyd/casa/ui/dishes/DishesScreen.kt`
- `app/src/androidTest/java/com/majyd/casa/ui/icons/VisualAuditTest.kt`
- `qa/ico04-a/ico04-recipe_book-GREEN-true.png`
- `qa/ico04-a/ico04-dishes-GREEN-true.png`
- `INFORME_ICO04_A.md`
