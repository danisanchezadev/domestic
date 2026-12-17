# INFORME VIA07-UI-R4

## Resultado

**CONSEGUIDO CON LIMITACIÓN DE E2E DE SINCRONIZACIÓN**.

El formulario de viajes cumple los requisitos acumulados de VIA07-UI, R1, R2 y R3. La auditoría detectó y corrigió únicamente la concordancia de singular/plural en la duración de viajes de un día. No se realizó commit ni push.

## Matriz acumulada

| Requisito | Estado | Comprobación | Resultado |
|---|---|---|---|
| Formulario reducido | Implementado y verificado visualmente | AVD, formulario nuevo | Solo cabecera, destino, fechas, participantes y botonera |
| Cabecera integrada y desplazable | Implementado y verificado visualmente | Capturas en AVD | Ilustración temática, redondeado y contenido sin solapamientos |
| Nombre visible | Implementado y verificado funcionalmente | Listado, ficha y edición | Se usa destino; viajes antiguos usan fallback a `name` |
| Destino obligatorio | Implementado y verificado funcionalmente | Guardado vacío y con destino | Botón deshabilitado vacío; destino válido permite guardar |
| Nombre interno compatible | Implementado y compilado | Auditoría de repositorio | `name` se conserva; en viajes nuevos recibe el destino |
| Notas históricas | Implementado y compilado | Código de edición y repositorio | El formulario no las muestra ni las sobrescribe; Room conserva la columna |
| Identidad del viaje | Implementado | Auditoría de usos visibles | Listado, cabecera, tarjeta, ficha y borrado usan destino/fallback |
| Destinos duplicados | Implementado | Auditoría de persistencia | No existe unicidad por destino |
| Tarjetas de fecha | Implementado y verificado visualmente | Fechas vacías y seleccionadas | Ida/Vuelta muestran etiqueta, día, número, mes y año; sin X |
| Selector de fecha | Implementado y verificado funcionalmente | AVD | Aceptar, Cancelar y Quitar fecha funcionan según estado |
| Cancelación de fecha | Verificado funcionalmente | Modificación y cancelación en AVD | La fecha anterior permanece |
| Fechas incompatibles | Implementado y compilado | Validación de formulario y repositorio | Se bloquea una vuelta anterior a la ida |
| Duración | Implementado y verificado visualmente | Fechas iguales en AVD | Se muestra `1 día` o `N días` y el cálculo es correcto |
| Fechas opcionales | Verificado visualmente | Formulario inicial | Se puede crear sin fechas definitivas |
| Participantes | Verificado visualmente | Hogar de prueba con un miembro | La tarjeta se muestra y es seleccionable; no se añadieron ficticios al código |
| Navegación Volver | Implementado y verificado en código | BackHandler, flecha y botón | Sale sin confirmar descarte |
| Guardado | Implementado y verificado técnicamente | ViewModel con Mutex | Evita guardados duplicados y vuelve mediante callback |
| Temas | Verificado visualmente | Capturas AVD | Verde, morado y ultramar muestran cabecera y superficies coherentes |
| Compatibilidad Room/sync | Implementado y compilado | Auditoría de entidad/repositorio | Sin cambios de esquema, identificadores ni protocolo |

## Evidencias visuales

- Verde: `qa/via07-r3-editor.png`, `qa/via07-r4-dates.png`.
- Morado: `qa/via07-r4-purple-home.png`, `qa/via07-r4-purple-form2.png`.
- Ultramar: `qa/via07-r4-ultramar-home.png`, `qa/via07-r4-ultramar-form.png`.
- Selector con fecha y acción de retirada: `qa/via07-r4-selected-picker.png`.
- Estado posterior a retirar fecha: `qa/via07-r4-after-remove.png`.

Las capturas se obtuvieron en `emulator-5554` con el APK instalado. El estado del AVD usado para la comprobación fue de prueba; no se modificaron teléfonos físicos ni datos reales.

## Validación técnica

- `:app:compileDebugKotlin`: correcto.
- `:app:testDebugUnitTest`: correcto.
- `:app:assembleDebug`: correcto.
- `:app:compileDebugAndroidTestKotlin`: correcto.
- `:app:connectedDebugAndroidTest`: correcto, 44 tests finalizados; 2 tests E2E de sincronización omitidos por precondición de peer/token.
- `:app:verifyStringEncoding`: correcto.
- `git diff --check`: correcto.
- Instalación del APK actualizado: correcta.
- Arranque en frío y navegación hasta el formulario: correctos, sin `FATAL EXCEPTION`.

## Limitaciones

- No se pudo validar la sincronización E2E real porque los tests `RealLocalWifiSyncE2eTest` y `RealLocalWifiSyncSeederTest` se saltan cuando no existe el peer/token autorizado. Esto no bloqueó las pruebas independientes del formulario.
- La secuencia completa de 26 pasos no se automatizó íntegramente mediante UI; sí se ejecutaron en el AVD los estados iniciales, selección, modificación/cancelación, retirada de fecha, validación de destino y comprobación visual por tema.
- Se corrigió durante R4 la concordancia de duración para mostrar `1 día` en viajes de un solo día.
