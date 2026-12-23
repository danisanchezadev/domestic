# VIA10-R4 — Simplificación del catálogo y preparación

Referencia: commit `9b6da81c7dd83af8e625a2ca9fe3835a4bda9fc1`.
Estado: **PARCIAL**. La implementación, las pruebas unitarias y compilación están verificadas; no se pudo inspeccionar ni ejecutar la interfaz en emulador porque ADB no respondió.

## Cambios realizados

- Se redujo el catálogo de 320 comprobaciones declaradas en la implementación anterior a 176 entradas en 12 categorías. El total se obtiene de las entradas declaradas; la prueba lo verifica y no hay un límite artificial de producción.
- Las categorías aparecen contraídas inicialmente; las subcategorías también se pueden desplegar y contraer. Los grupos sin nombre de subcategoría muestran sus comprobaciones directamente.
- Se quitaron filtros y controles de revisión, acciones masivas y todos los porcentajes/contadores de comprobaciones revisadas. Las filas ahora se seleccionan con checkbox y pulsación en toda la fila; el contador de cada categoría indica solo seleccionadas.
- Seleccionar usa el mecanismo de persistencia existente y recupera/crea el preparativo enlazado; deseleccionar lo retira mediante el estado/tombstone existente. Al retirar una tarea completada o con responsable, fecha o notas se pide confirmación. Cancelar no ejecuta el cambio.
- La pantalla de preparación conserva filtros Pendientes/Completados/Todos, filtros y orden actuales, acceso al catálogo, Equipaje y creación de preparativos personalizados. El acceso al catálogo dice «Consultar y seleccionar preparativos».
- El progreso mostrado ahora representa únicamente preparativos activos: completados/total. Si el total es cero se muestra «Sin preparativos seleccionados» sin barra. Se eliminaron también los campos de progreso de revisión del modelo de UI.
- Los preparativos activos cuyos IDs no estén en el catálogo nuevo se conservan en el listado y el cálculo. Se añaden aliases para equivalencias directas, sin fusionar registros. Se conserva `TripCatalog.PACKING_PREPARATION_ID`.

## Compatibilidad y alcance

No se modificó Room ni se eliminó información persistida. Los estados de decisión históricos permanecen compatibles en Room/sincronización, pero ya no se presentan como revisión. Un registro antiguo cuyo ID no tenga correspondencia permanece activo, editable y computable; una entrada no seleccionada del catálogo nuevo no crea tarea. No se modificaron ARC03/ARC04, emparejamiento, Itinerario, Información, Modo viaje, Histórico ni las plantillas internas de Equipaje.

## Verificación

- Pruebas añadidas/actualizadas: 12 categorías y 176 entradas sin IDs duplicados; ID de «Preparar equipaje»; cálculo que incluye selecciones, preparativos personalizados e históricos activos, y excluye entradas no seleccionadas y retiradas.
- `testDebugUnitTest`: **BUILD SUCCESSFUL**, 119 tests.
- `compileDebugAndroidTestKotlin`: **BUILD SUCCESSFUL**. La prueba UI de catálogo se actualizó, pero no se ejecutó en dispositivo.
- `verifyIconography`, `verifyStringEncoding` y `assembleDebug`: **BUILD SUCCESSFUL**.
- `git diff --check`: sin errores; solo avisos de conversión de LF/CRLF de Git.
- Se intentó `adb devices -l` para habilitar únicamente validación UI local. ADB no devolvió salida tras 15 segundos y se interrumpió. No se ejecutó prueba de comunicación entre emuladores.
- APK debug generado en `app/build/outputs/apk/debug/app-debug.apk`.

## Pendiente

- Validación visual real del catálogo, confirmación de retirada, persistencia y presentación en teléfono/tablet; bloqueada por ADB sin respuesta.
- La interacción selecciona/retira en código y hay cobertura unitaria/modelo; falta ejecutar el nuevo test instrumentado en emulador para verificar jerarquía Compose y gestos.

