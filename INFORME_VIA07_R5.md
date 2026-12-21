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
