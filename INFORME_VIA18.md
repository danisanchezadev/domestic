# INFORME VIA18

## Resultado

**PARCIAL.** Cambios implementados y compilados; no se pudo ejecutar ADB, la prueba instrumentada de arrastre ni la inspección visual real de las seis variantes temáticas.

## Cambios

- Las fechas de tarjetas del listado usan `dd/MM/yyyy`; se conserva el formato desarrollado de otras pantallas.
- El acceso único a Nuevo viaje es un botón Phosphor + accesible, integrado abajo a la izquierda de la cabecera. Se retiró la tarjeta independiente.
- En curso, En preparación y Realizados solo se agregan cuando contienen viajes. Cuando no existe ninguno se conserva cabecera, alta y un único mensaje general. Carga y fallo de consulta siguen en estados distintos.
- Se retiraron el acceso redundante Itinerario completo, el panel de accesos rápidos, sus callbacks y sus opciones de configuración. Se conservó la navegación principal de la ficha y el acceso Hoy.
- Información usa `LocalTripCoverImage` y el recorte existente cuando el viaje tiene carátula; la ilustración temática sigue siendo el fallback. Se quitó únicamente la fecha superpuesta.
- Información y Gastos del viaje usan un fondo tenue derivado del rol primario activo, con superficies Material existentes para separar bloques. Gastos conserva su orden, filas compactas y lógica económica.
- El control de arrastre de Información usa un icono de seis puntos Phosphor y área táctil de 48 dp. La posición del puntero se convierte desde el control a coordenadas de la lista.
- El orden mostrado se conserva mientras Room confirma la reordenación; solo se acepta como guardado cuando el flujo emite el orden persistido. Ante rechazo/error se recupera el último orden observado y el error aparece en Información. No se escribe durante el movimiento del dedo.
- Se añadió prueba instrumentada para mover cinco entradas, volver a mover una entrada intermedia y verificar el orden al salir y volver. Se actualizaron pruebas de secciones, fechas y decodificación de preferencias antiguas.

## Causa del fallo de ordenación

La revisión del código identificó dos defectos concretos en la interfaz: se sumaba la posición del dedo local al desplazamiento de la fila sin incluir la posición real del control de arrastre dentro de ella, desplazando el objetivo calculado; y al terminar el gesto se liberaba el estado de arrastre antes de confirmar Room, por lo que una emisión con orden anterior podía sobrescribir el orden optimista. El repositorio ya aplicaba cambios de posición dentro de transacción y validaba versiones. La corrección conserva esa validación y ajusta coordenadas y confirmación de estado. La prueba instrumentada compila, pero el gesto no pudo ejecutarse en esta sesión; por eso la causa está confirmada por inspección del recorrido, no por una reproducción manual en dispositivo.

## Preferencias anteriores

Se retiraron del modelo serializado los campos de acceso rápido y el toggle de Itinerario completo. Las claves ya guardadas quedan inertes: `PreferencesRepository` usa `ignoreUnknownKeys = true`, de modo que se descartan al leer y el resto de preferencias se preserva al actualizar. No se requiere migración ni se reinician preferencias válidas.

## Validación

- `assembleDebug`: correcto.
- `testDebugUnitTest`: correcto.
- `verifyIconography`, `verifyStringEncoding` y `verifyThemeIntegration`: correctos.
- `assembleDebugAndroidTest`: correcto; el código del test instrumentado compila.
- `lintDebug`: correcto.
- `git diff --check`: correcto (Git solo informa de la normalización CRLF configurada en el checkout).
- `adb devices -l`: el servidor no inició en el puerto 5037 (`could not read ok from ADB Server`). `emulator -list-avds` sí enumeró `Medium_Phone_API_36.0` y `Medium_Tablet`. No se repitieron arranques ni se alteraron datos/dispositivos.
- No se ejecutó el test instrumentado del gesto, ni se inspeccionó Información/Gastos en teléfono/tablet o verde, morado y ultramar claro/oscuro. No se declara verificación visual.

## Pendientes y límites

- Reproducir el arrastre en un dispositivo/emulador operativo y validar orden, persistencia, segundo movimiento, teclado/adaptación y los seis temas. La prueba incluida es una regresión ejecutable, no evidencia de ejecución.
- Comprobación personal del propietario de la presentación final de Información y Gastos del viaje.
- La aprobación visual de VIA13-R3 y VIA16-E-R2 continúa provisional, pendiente de revisión personal del propietario.
- No se modificaron Home, Economía, cálculos, estado de viajes, preparación, equipaje, lógica del itinerario ni protocolo de sincronización.
