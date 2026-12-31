# INFORME VIA16-E-R2 — Simplificación de Gastos del viaje

## Resultado

Implementación y verificaciones automatizadas de compilación/unitarias completadas. La verificación en dispositivo queda limitada por el daemon ADB. No se ha comenzado VIA16-F. VIA13-R3 continúa pendiente de comprobación visual por parte del propietario.

## Cambios

- La pantalla activa muestra únicamente carátula con volver, título «Gastos del viaje», «Añadir gasto», una fila Total y los movimientos efectivos asociados al viaje.
- Alta y edición contienen solo Concepto, Importe y Fecha. Se usa entrada decimal, euros, fecha actual inicial y se rechazan fechas futuras.
- Las filas muestran concepto, importe y lápiz. El borrado se inicia desde edición, con confirmación y borrado lógico mediante el repositorio de Economía.
- Los movimientos se ordenan por fecha efectiva descendente, creación descendente e identificador descendente. La consulta reactiva y el total permanecen ligados a la única fuente de verdad financiera, Economía.
- Los gastos nuevos reciben automáticamente la categoría «Gasto de viaje», reutilizada o creada una sola vez por hogar y sincronizada mediante la cola normal de categorías. No se modifican categorías de movimientos históricos masivamente.
- La edición conserva identidad, asociación con el viaje, devoluciones enlazadas y moneda/importe fuente de registros históricos extranjeros. El importe mostrado y contabilizado es el importe efectivo EUR almacenado; no se inventan conversiones.
- Se conserva la lógica central de topes de devoluciones para el total histórico del viaje, independiente del periodo de ahorro. No se añade interfaz de devoluciones.
- El acceso desde la ficha se conserva. El texto secundario se actualiza para describir gastos efectivos, sin rediseñar otras secciones.

## Integridad y persistencia

No se añade tabla financiera, total persistido ni migración Room. Creación, edición, borrado lógico, versionado y encolado de sincronización usan los repositorios existentes. Los datos legacy de servicios, documentos, pagos declarados y gastos adicionales se conservan fuera de la interfaz activa y no se convierten automáticamente. Información permanece independiente.

## Verificaciones y limitaciones

Ejecutados correctamente `testDebugUnitTest`, `assembleDebugAndroidTest`, `assembleDebug`, `verifyStringEncoding`, `verifyThemeIntegration`, `verifyIconography` y `lintDebug`. `git diff --check` no detectó errores de whitespace. La suite unitaria incluye la regresión del total efectivo con devoluciones históricas y original eliminado. El test instrumentado de navegación/formulario compila, pero no se ejecutó: el ADB explícito del SDK local no pudo iniciar el daemon en TCP 5037 (`could not read ok from ADB Server`). `emulator -list-avds` sí enumeró Medium Phone API 36.0 y Medium Tablet; no se inició ninguno. No se afirma validación visual real, test instrumentado ejecutado ni sincronización entre dispositivos.

`lintDebug` terminó sin errores de lint que bloqueen el build; su reporte mantiene advertencias preexistentes del proyecto, entre ellas target SDK y checks AndroidX obsoletos. El APK debug final se generó en `app/build/outputs/apk/debug/app-debug.apk` (78 814 094 bytes al cierre de build).

La categoría «Gasto de viaje» es una categoría ordinaria de gasto compartida dentro del hogar. Si ya existe con ese nombre y tipo se reutiliza; si estaba borrada se restaura con una actualización versionada y sincronizable. La visualización de devoluciones históricas conserva su efecto neto según Economía, sin introducir una gestión específica de viajes.

## Documentación

`AGENTS.md` recoge las reglas permanentes de esta pantalla. `docs/ECONOMIA_VIAJES.md` sustituye la descripción previa de compromisos y regularizaciones activas por el modelo definitivo de gastos efectivos.
