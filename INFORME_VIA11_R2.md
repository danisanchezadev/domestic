# VIA11-R2 — Consolidación funcional y visual de Equipaje

Referencia: `91970b9a79c0416c1e4cde78c29436b8952ea836`.

## Resultado

**PARCIAL**. La consolidación funcional y compilación están verificadas; la revisión visual en dispositivo no pudo realizarse porque ADB no devolvió dispositivos y quedó sin respuesta.

## Estado previo conservado

Antes de VIA11-R2 ya existían Room y sincronización ordinaria para artículos de equipaje, borrado lógico, versión esperada en edición, plantillas General/Clima frío/Clima cálido, importación idempotente por clave, filtros, búsqueda y reconciliación con «Preparar equipaje». Se conservaron esos mecanismos y los datos existentes. No se añadieron migraciones.

## Cambios realizados

- El orden de categorías del catálogo y la pantalla queda en la secuencia solicitada: Ropa, Calzado, Higiene, Salud, Documentación, Tecnología, Accesorios, Equipamiento especial y Otros.
- Las etiquetas históricas «Higiene personal» y «Salud y medicación» se normalizan al presentarse y al editarse. Room no se reescribe, evitando migración o alteración de datos; al guardar una edición se usa la etiqueta actual.
- Plantillas y lista muestran los artículos alfabéticamente con `Collator` español. La importación reconoce tanto las claves canónicas/alias como un artículo manual con el mismo nombre, para no duplicar ni sobrescribir personalizaciones.
- La pantalla omite barra y progreso cuando no hay artículos y muestra un estado vacío junto a los accesos «Plantillas» y «Nuevo artículo».
- Con contenido, el progreso se calcula por entradas preparadas/total y muestra pendientes. Cada categoría visible incluye su contador preparado/total, sin una barra individual.
- La cantidad se muestra de forma compacta (`×N`). Los preparados se diferencian con superficie temática y texto tachado, además de la casilla de estado.
- Pendientes vuelve a ser el filtro inicial al entrar al apartado. Se mantienen búsqueda, confirmación de borrado y controles actuales de edición.

## Validación

- `testDebugUnitTest`: 121 pruebas, 0 fallos, 0 errores, 0 omitidas.
- `verifyIconography` y `verifyStringEncoding`: superadas.
- `assembleDebug`: superada.
- `compileDebugAndroidTestKotlin`: superada. No equivale a ejecutar pruebas instrumentadas.
- `git diff --check`: superada; Git advierte que normalizará LF a CRLF al tocar archivos, sin errores de whitespace.
- Se intentó consultar ADB mediante el SDK local (`C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools\adb.exe`). El comando no devolvió inventario y se interrumpió; no se repitieron intentos equivalentes. Por ello no se instalaron APKs ni se verificaron visualmente teléfono/tablet, temas o modos claro/oscuro.

## APK

- Ruta: `app/build/outputs/apk/debug/app-debug.apk`
- Tamaño: 33 247 430 bytes.
- SHA-256: `348AF9F2D04FFF2B4A4504537EE484BEE0647BB28FC84B942A1A44D3A5CA43A4`.

## Alcance no ampliado

No se modificaron el protocolo de sincronización, el esquema Room, el catálogo aprobado de preparación ni pantallas ajenas a Equipaje. Tampoco se realizaron pruebas reales entre dispositivos; VIA11-R2 no requería repetirlas.
