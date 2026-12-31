# INFORME VIA17 — Eliminación definitiva de Recuerdos

## Resultado del inventario

La funcionalidad independiente de Recuerdos nunca llegó a existir en el código de la referencia `fcf235b3927b388ac5646be91aa6610d71114674`. Las búsquedas de nombres de dominio (Recuerdos/Memories/TripMemories/álbum/diario) en fuentes Android, pruebas y documentación no encontraron pantallas, rutas, callbacks, estados, modelos, tablas, preferencias, recursos, iconos, cadenas ni operaciones de sincronización dedicadas.

La única clase llamada `MemoryOperationRepository` es una implementación en memoria para pruebas de sincronización; no representa recuerdos de viajes. Las demás coincidencias son usos de “memory” en el sentido técnico, ejemplos históricos de gastos (“recuerdos”) o menciones documentales de funciones posteriores. No se eliminaron.

## Clasificación

- **Exclusivos de Recuerdos:** ninguno encontrado; no hubo código funcional que retirar.
- **Compartidos con funciones activas:** `trip_attachments` y sus consultas de referencias. Se conservan para carátulas, fotos de actividades y documentos de servicios; también permanecen activos `trip_activities`, `trip_information`, preparación, equipaje y gastos.
- **Históricos necesarios:** servicios y documentos históricos se mantienen sin reabrir sus interfaces, pues conservan referencias operativas/financieras y compatibilidad. La eliminación de VIA15 no autoriza limpiar estos datos.
- **Referencias documentales:** los informes anteriores se mantienen como historial. No se encontró una hoja de ruta activa que presentase VIA15 como pendiente.

## Cambios realizados

- Se incorporó en `AGENTS.md` la cancelación permanente de VIA15 y la prohibición de diarios, álbumes y funciones retrospectivas sin autorización expresa.
- Se corrigió una frase anterior de `AGENTS.md` que todavía describía compromisos y pagos pendientes visibles en Viajes, incompatible con VIA16-E-R2.
- Se creó `docs/VIAJES.md` con alcance funcional, datos operativos preservados y reglas de persistencia.
- Se creó este informe. No se modificaron pantallas, rutas, preferencias, sincronización, entidades, consultas, migraciones, datos ni archivos del usuario.

## Persistencia, sincronización y preferencias

La versión Room real es 61. No existe tabla o columna exclusiva de Recuerdos; no se necesita migración. El motor de sincronización no contiene una clase de operación para Recuerdos. Las opciones de presentación de VIA14 incluyen estado del día/itinerario y accesos rápidos de Preparación/Equipaje, sin opción de recuerdos. Los adjuntos compartidos no se modificaron.

## Limitaciones

`adb devices -l` volvió a fallar al iniciar el daemon local en TCP 5037 (`could not read ok from ADB Server`). `emulator -list-avds` enumeró Medium Phone API 36.0 y Medium Tablet; no se inició ningún AVD. Por ello no se ejecutó revisión visual ni suite instrumentada.

`testDebugUnitTest`, `assembleDebug`, `verifyStringEncoding`, `verifyThemeIntegration`, `verifyIconography` y `lintDebug` terminaron correctamente; Gradle marcó compilación, tests y APK como `UP-TO-DATE` porque esta intervención solo modifica documentación. `git diff --check` no detectó errores de whitespace. No se eliminaron componentes porque no se encontró código exclusivo de Recuerdos; no se afirma haber retirado código de producción inexistente. Los informes históricos permanecen deliberadamente intactos. VIA13-R3 y VIA16-E-R2 continúan aprobadas provisionalmente y pendientes de comprobación visual del propietario.
