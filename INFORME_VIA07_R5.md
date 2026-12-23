# Informe VIA07-R5 — Carátulas personalizadas de viajes

Estado: PARCIAL. La implementación local compila y pasa pruebas unitarias generales; la validación visual y los recorridos instrumentados siguen pendientes por fallo de arranque de los AVD (`snapshot.lock.lock`, error 5). No depende de ARC03 ni de transferencia de binarios.

## Funcionalidad local implementada

- Formulario de alta/edición incluye carátula opcional después del destino y antes de las fechas. Usa Photo Picker nativo, sin permiso general de galería.
- Permite ajustar el encuadre panorámico 3:1 mediante desplazamiento y pellizco, previsualizar, aceptar/cancelar, cambiar y quitar. Los cambios se aplican al guardar el viaje.
- La fuente se reescala hasta 2048 px de lado y se reencoda como JPEG, eliminando metadatos EXIF/GPS. Los parámetros de encuadre se guardan por separado para evitar recodificaciones acumulativas.
- Las carátulas viven en el almacén ARC02; el modelo de viaje mantiene un UUID local, referencia del hogar y hash/datos de ciclo de vida en Room. No se guarda Base64 nuevo ni URI de galería.
- Listado: carátula panorámica en preparación; altura reducida en viajes activos; miniatura compacta a la izquierda en realizados. Tres preferencias locales independientes controlan su visibilidad, todas activas por defecto. Sin carátula se mantiene el contenido existente.
- Ficha: usa foto y encuadre locales; ante archivo ausente/dañado recurre a la ilustración del tema.
- Guardado usa versión esperada al editar. Si el viaje cambió remotamente, rechaza la escritura obsoleta en lugar de sobrescribir datos ajenos. Los payloads ordinarios de sincronización preservan la carátula ya guardada localmente.

## Límites / no afirmar

- No se ha implementado transferencia binaria. La carátula existe solo en el dispositivo donde se eligió; otros dispositivos mantienen su estado local.
- El campo histórico `coverImageBase64` permanece intacto y se conserva al editar/sincronizar. No se ha migrado porque todavía no se ha verificado el contenido histórico real.
- Las copias existentes no incluyen el contenido de `filesDir/trip-attachments`; no hay backup de carátulas.
- `assembleDebug` pasó y `assembleDebugAndroidTest` compila. La suite unitaria del proyecto pasó (103 tests, 0 fallos).
- Las nuevas regresiones instrumentadas se compilaron pero no se ejecutaron. Se localizaron `Medium_Phone_API_36.0` y `Medium_Tablet`; ambos fallaron antes de registrar un dispositivo en ADB con `snapshot.lock.lock (error: 5)`. No se tocaron los archivos lock/datos. No se generaron capturas ni se hizo revisión visual real.
- Los recorridos de alta, cambio, cancelación, persistencia tras reinicio, eliminación de la foto original y preferencias siguen pendientes de ejecución real.
- La prueba de rotación/recreación no está verificada; el editor conserva identificador y encuadre, pero un borrador de bytes todavía no comprometido puede perderse durante recreación.

## Actualización VIA07-R6 (2026-12-21)

Se corrige el riesgo descrito arriba: el contenido pendiente ahora vive en un archivo temporal privado identificado por ID; el estado guardado conserva solo referencias y transformaciones pequeñas. La foto previamente persistida permanece hasta confirmar la nueva escritura. La validación no depende ya del AVD que antes fallaba: `Medium_Phone_API_36.0` operó en ADB con 14 GB disponibles.

- El render 3:1 se comparte entre formulario, tarjetas y ficha; las miniaturas derivan del encuadre aceptado con tamaño solicitado y caché LRU limitada. Regresión instrumentada para fuente vertical, horizontal y cuadrada; salida constante 3:1.
- Se añadieron controles accesibles para zoom, desplazamiento y restablecimiento. La prueba instrumentada verifica nombres, acciones y límites táctiles de 48 dp; también verifica que las acciones respetan el mínimo de zoom.
- La suite final `connectedDebugAndroidTest` acabó con 110 pruebas, 2 omitidas por necesitar peer real y 0 fallos. Las aserciones de editor se ejecutaron en verde/morado/ultramar, claro/oscuro; no se inspeccionaron manualmente las capturas.
- Queda sin recorrido manual en el dispositivo la recreación de la pantalla durante la selección, el flujo completo de cambiar/cancelar/quitar, la persistencia tras reiniciar y la inspección visual real de las seis variantes. Por esta razón VIA07-R6 queda PARCIAL aunque el AVD, compilación y suite instrumentada funcionen.

## Continuación VIA07-R6 (2026-12-21)

Se resolvió el error real del selector: el decode de cabeceras devuelve `null` por diseño y la antigua comprobación lo confundía con un fallo de lectura. Tras separar apertura de stream y lectura de dimensiones, una selección real en `Medium_Phone_API_36.0` abrió el recortador; al aceptar, la imagen se previsualizó, se guardó un viaje QA y permaneció en la ficha después de cerrar/reabrir la aplicación. La suite global repetida quedó en 111 tests instrumentados, 2 E2E omitidos y 0 fallos; 103 unit tests pasan. Los matchers de dos pruebas de iconografía/auditoría se corrigieron para consultar el árbol semántico no fusionado. Las seis combinaciones de tema/brillo mantienen verificación automatizada, pero no se declaran inspeccionadas visualmente mediante capturas.

## Corrección adicional de fechas y CAR10 (2026-12-21)

La tarjeta «Fechas pendientes» se debía a una conversión de tipo en el guardado: UI tenía epoch-day `Long`, convertía a texto decimal y el ViewModel lo parseaba como fecha ISO, devolviendo `null` tras capturar el error. El contrato ahora pasa `Long?` directamente. Se verificó manualmente el guardado de un viaje de QA con fechas 22–24 diciembre 2026; la tarjeta recuperada muestra el rango correcto. «Dublín, Irlanda» se sustituyó por el hint «Ciudad o país», manteniendo el destino inicialmente vacío.

CAR10 se reprodujo y corrigió separando apertura del stream del resultado nulo normal de `BitmapFactory` en modo de solo dimensiones. Photo Picker nativo seleccionó una captura PNG real del AVD y mostró la vista previa; además se añadieron tests de URI MediaStore PNG/JPEG. La suite final reportó 113 pruebas instrumentadas, 2 E2E omitidas por peer real, 0 fallos; compilación, unit tests, lint, iconografía, codificación y diff-check pasaron. No se modificó el viaje Berlín existente ni el catálogo de preparación. El detalle está en `INFORME_ARC02_R1_VIA07_R6.md`.

## Actualización VIA07-R7 (2026-12-22)

VIA07-R7 queda **CONSEGUIDO** para el alcance local. Se conserva el hint vacío `Ciudad o país` y el contrato de fechas corregido en VIA07-R6. El recorte usa límites reales y comunes al gesto/render; borradores con lease finita; conflictos con reconciliación por versión/campo. En AVD se guardó una carátula desde Photo Picker, se quitó y volvió a guardar otra, persistió tras reiniciar y se vio en `En preparación`, `Realizados` y `En curso`. Se inspeccionaron seis capturas del editor. Al matar el proceso durante el recorte, se descartó el borrador no confirmado bajo lease y sobrevivió la carátula guardada. Se alternó `Mostrar carátula` en En curso y se restauró a activo. Detalle en `INFORME_ARC02_R2_VIA07_R7.md`.
- ARC03 (2026-12-22): caratulas siguen verificadas localmente, pero su sincronizacion entre dispositivos no se ha demostrado. El pairing AVD-a-AVD sigue fallando; consultar `INFORME_ARC03.md`.
