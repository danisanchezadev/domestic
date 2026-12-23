# ARC03-R1 — Consolidación y cierre de sincronización de archivos

## Actualización posterior (ARC03-R2, 2026-12-23)

La evidencia de pairing y archivos ya no es la descrita como pendiente en el cierre histórico de R1: en R2 se vinculó mediante `SyncCoordinator` entre dos instalaciones QA aisladas por puente ADB y se transfirieron dos adjuntos a nivel de bytes (`received=2`, `COMPLETE`), verificados y disponibles offline tras reiniciar B. El fixture de documento era solo un encabezado PDF mínimo, no un PDF estructuralmente válido; el E2E posterior con PDF válido quedó bloqueado por timeout y pérdida de respuesta de `adb shell`. Véase [INFORME_ARC03_R2.md](INFORME_ARC03_R2.md).

R2 corrigió además el orden de operaciones de pairing y eliminó una ronda vacía. El cursor sigue siendo volátil ante reinicio y la autenticación individual por dispositivo requiere decisión explícita; no se implementó por solicitud del usuario. Estos datos no cambian el resultado global a `CONSEGUIDO`.

Referencia indicada: `7d7e6ffe8e881cf599a0aeae34eb7125420d12f9`.
Estado de esta intervención: **PARCIAL / NO ACEPTADA**. Hay correcciones de código y pruebas locales; aún no se ha demostrado una transferencia ARC03 entre dos instalaciones. No se ha hecho commit ni push.

## Recapitulación

- **Conseguido antes de R1:** almacén privado de ARC02, manifiestos/versionado de carátulas y documentos, tombstones, transporte binario ARC03, bloques AES-GCM, hashes, staging, confirmaciones, canal ordinario separado y límites nominales de 25 MiB/archivo, 50 MiB/sesión y 32 IDs. Las pruebas loopback anteriores pasaron, pero no equivalen a sincronización real entre instalaciones.
- **Defectos confirmados al iniciar R1:** el cliente aceptaba un `AUTH_OK` sin prueba del servidor; la consulta de token tenía fallback; el bootstrap podía leer/decodificar el historial completo repetidamente; los primeros 32 IDs podían monopolizar el intercambio; resultados negociados no revelaban archivos rechazados/indisponibles; los presupuestos de bytes eran independientes por dirección; el servicio se podía persistir antes de rechazar su documento anidado.
- **Riesgos pendientes:** las credenciales de ARC03 son actualmente el secreto compartido del hogar. El servidor comprueba la autorización del ID y el hogar, y el transcript incorpora ambos IDs, pero el secreto compartido no es una credencial exclusiva del dispositivo: no permite demostrar identidad individual frente a otro miembro autorizado que conozca ese secreto. La solución de identidad por dispositivo exigiría credenciales públicas/privadas registradas durante el emparejamiento; no se ha añadido una migración ni un mecanismo paralelo sin demostrar compatibilidad con dispositivos ya vinculados.
- **Bloqueo de QA observado:** ADB no entregó inventario actual en esta sesión; `adb start-server` quedó sin salida durante 10 s y se interrumpió. `netstat -ano` no mostró listeners 5037/5038 ni procesos ADB/emulador visibles. `emulator -list-avds` sí respondió con `Medium_Phone_API_36.0` y `Medium_Tablet`; el lock `emu-last-feature-flags.protobuf.lock` no estaba presente en la consulta actual. El APK/instrumentación entre dos AVDs queda pendiente hasta recuperar un `adb devices -l` funcional. No se usó teléfono físico ni se borraron datos.
- **Se conservan:** Room v53/migración aditiva, `TripAttachmentStore`, payload de viaje/servicio y su política de conflictos, endpoint ARC03 separado, compatibilidad del canal ordinario y reinicio completo de transferencias interrumpidas (sin reanudación parcial).
- **Aceptación:** seguridad y autorización suficientes, progreso sin starvation, estados reales, integridad/publicación idempotentes, compatibilidad, sincronización ordinaria sin regresión y recorrido real completo (carátula/documento/offline, ambos sentidos, cortes/conflictos y peer anterior). La última condición no se ha probado.

## Cambios de R1 en curso

- `SocketAttachmentFileTransport`: el servidor ahora demuestra conocimiento del token con HMAC contextual; el cliente valida identidad declarada, hogar, rol, capability y prueba del servidor antes de solicitar/enviar archivos. Control y manifiestos usan AES-GCM con AAD ligada a sesión, dirección, tipo y secuencia; bloques incluyen sesión/dirección/ID/índice. Hay una duración máxima de socket de 120 s, además de timeout de lectura.
- `authorizedAuthToken(deviceId)` ya no cae a un token recibido como fallback en el listener ARC03; el callback solo proporciona el token al ID autorizado en el hogar vigente.
- El máximo de 50 MiB se comparte entre las dos direcciones dentro de cada extremo/sesión, y los rechazos/ausencias se informan como resultado parcial. Se separan peer ARC03 no anunciado, conexión no disponible, interrupción, autenticación e integridad, sin inferir incompatibilidad solo por timeout.
- `TripAttachmentSyncData` usa búsquedas por entidad y operación de servicio que contiene el ID del documento, en lugar de `observeAll(...).first()` más decodificación completa. La selección de adjuntos usa ventanas rotatorias acotadas (32), verificando solo candidatos de cada ventana.
- `TripAttachmentStore` serializa recepción, apertura y eliminación por identidad de archivo; la apertura conserva el lease hasta cerrar el stream, y la limpieza antigua respeta el mismo lock. Room y filesystem siguen sin considerarse una transacción atómica.
- `TripSyncApplier` prevalida el documento anidado y conflictos de metadata antes de escribir el servicio. Se añadió una prueba instrumentada de ausencia de persistencia parcial.

## Verificación acumulada

- Compilación Kotlin tras el primer bloque: detectó una llamada suspend dentro de `Sequence.filterNot`; se sustituyó por un bucle suspendible. El siguiente intento detectó cuatro retornos no locales dentro del wrapper del deadline; se corrigieron con salida etiquetada. Por tanto, aquellos intentos fallidos no son validación final.
- La ejecución previa del conjunto JVM dirigido (`SocketAttachmentFileTransportTest`, `TripAttachmentStoreTest`, `SyncModelsTest`) terminó **BUILD SUCCESSFUL** antes de añadir la regresión del selector y el límite temporal. Debe repetirse al final sobre el diff definitivo.
- Tests nuevos/modificados: prueba de rechazo de servidor sin proof; transferencia bidireccional; resultado parcial cuando el origen no conserva el archivo; separación HMAC de roles/contexto y AAD de dirección; rotación de ventanas >32; prueba instrumentada de documento anidado inválido sin servicio parcialmente escrito.
- No se ha ejecutado todavía la suite instrumentada con estos cambios ni el recorrido E2E real.

## Defectos y limitaciones no cerrados

1. **Identidad por dispositivo:** el proof mutuo demuestra conocimiento del secreto de hogar; el ID se comprueba contra el registro de autorización en el servidor, pero no existe credencial individual criptográfica en `AuthorizedDeviceEntity`. Un miembro autorizado que conozca el secreto del hogar puede suplantar otro ID. No se declarará resuelta la autenticación individual.
2. **Dependencias fuera de orden:** `applyServiceDocument` requiere que viaje y servicio existan. Las operaciones no aplicadas no deben marcarse aplicadas; falta demostrar con pruebas/integración que el protocolo ordinario las reintenta después de llegar su dependencia y que tombstones previenen resurrección tras compactación.
3. **Conflictos y filesystem:** locks serializan operaciones locales por ID y recepción se revalida contra asociaciones activas antes de confirmar. No hay transacción atómica Room-filesystem; la recuperación/limpieza debe validarse con carrera y reinicio reales.
4. **Pruebas reales:** pendientes dos instalaciones vinculadas, hashes y tamaños comprobados, consulta offline tras reinicio, PDF en ambos sentidos, cancelación/reintento, eliminación concurrente, nuevos dispositivos e instalación anterior a ARC03.

## Antipatrones aplicables

IDs del catálogo consultado: `D11` (tombstones/resurrección), `D18` (dependencias/orden), `D21` (fallo parcial), `P08` (concurrencia/atomicidad), `P22` (trabajo repetido), `S07` (autorización confiable), `S20` (límites/recursos) y `T02` (estado de prueba veraz).

## Próximas acciones

1. Repetir pruebas JVM después de los últimos cambios; corregir cualquier fallo.
2. Ejecutar validaciones globales y pruebas instrumentadas que el entorno permita.
3. Recuperar ADB sin arrancar daemons alternativos repetidamente; si continúa bloqueado, documentar el error y la acción administrativa exacta.
4. Completar —si hay infraestructura operativa— el recorrido entre instalaciones y los escenarios de ARC03 restantes.
5. Actualizar `INFORME_ARC03.md` al cierre de esta intervención. No declarar `CONSEGUIDO` sin E2E real.

## Actualización de validación y entorno (2026-12-23)

### ADB/AVD comprobado en esta ejecución

- Ejecutable consultado: `C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools\adb.exe`; `adb devices -l` respondió (en el sandbox sin elevación se quedó bloqueado, con ejecución autorizada respondió).
- AVD activos: `emulator-5554` (Medium Phone API 36.0) y `emulator-5556` (Medium Tablet). No se hizo wipe ni se borraron bases.
- `df -h /data`: Phone 16 GiB, 11 GiB disponibles; Tablet 10 GiB, 2.5 GiB disponibles.
- Se crearon perfiles QA separados durante la preparación previa; los datos personales del usuario propietario no se utilizaron. ADB puede controlar ambos seriales.
- En el Phone, al finalizar las pruebas, `am get-current-user` devolvió el perfil QA `10`; una captura ADB mostró toda la pantalla negra. No apareció excepción `AndroidRuntime` en el Logcat consultado. Esto es evidencia de que el AVD/perfil de instrumentación no ofrece una superficie visual utilizable en ese estado, aunque las pruebas no visuales sí se ejecutaron.
- Esto resuelve el bloqueo de disponibilidad de ADB que constaba arriba, pero no aporta conectividad entre los NAT de ambos AVD ni una vinculación ARC03.

### Comprobaciones ejecutadas

- `testDebugUnitTest verifyIconography verifyStringEncoding lintDebug assembleDebug compileDebugAndroidTestKotlin compileDebugAndroidTestJavaWithJavac`: **BUILD SUCCESSFUL** tras la última corrección.
- `connectedDebugAndroidTest` global: finalizó **FAILED** en los dos AVD. Phone: 127 ejecuciones reportadas, 38 fallos; una falla de `EconomyResponsiveTest` y la mayoría de pruebas Compose no encontraron jerarquía (`No compose hierarchies found`). Tablet: 127 ejecuciones, 1 fallo de `TripsDashboardUiTest` (`allActiveTripsStayVisibleAndCompletedZeroRetainsRealCountAndViewAll`, no encontró el texto esperado). Estas incidencias no se han modificado por ser ajenas al alcance de ARC03; no se consideran pruebas superadas.
- En esa suite global, `TripAttachmentStoreTest` pasó 9/9 y `TripSyncApplierTest` 13/13 en cada AVD. La suite contiene además tres tests E2E opt-in omitidos por falta de argumentos/credenciales (`RealLocalWifiPairingE2eTest`, `RealLocalWifiSyncE2eTest`, `RealLocalWifiSyncSeederTest`). “Skipped” no equivale a transferencia comprobada.
- Ejecución aislada de `TripAttachmentStoreTest` encontró inicialmente que el test nuevo intentaba guardar bytes PNG mediante `importImageBytes`, cuyo contrato valida JPEG. Se corrigió únicamente el fixture para usar `importUri(..., image/png)`; repetido después, pasó 9/9 en ambos AVD.
- `git diff --check`: sin errores de whitespace; Git solo informó de conversión de fin de línea LF/CRLF.

### Estado final y limitaciones

- Los cambios de ARC03 conservan la arquitectura y el endpoint secundario. El canal ahora prueba el conocimiento del secreto de hogar por ambos lados y autentica framing/dirección/tipo/secuencia; el bootstrap dirigido, rotación por ventanas, estado parcial y lease de archivos tienen regresiones locales/instrumentadas.
- **Identidad individual no demostrada:** el token usado sigue siendo compartido por el hogar. La lista de dispositivos autorizados limita el ID/hogar del peer, pero cualquier instalación autorizada que posea el token compartido puede afirmar otro ID autorizado. No se debe presentar esto como autenticación criptográfica exclusiva por dispositivo.
- **E2E real pendiente:** no se consiguió vincular mediante `SyncCoordinator` dos instalaciones QA ni transferir y consultar sin conexión una carátula/PDF entre ellas. Tampoco se validaron recepción inversa, recuperación tras corte, conflictos/tombstones en dos peers, peer anterior a ARC03 ni los recorridos completos de compatibilidad. Los tests opt-in no recibieron `casa_e2e`, host, IDs, hogar y credenciales de un entorno de prueba autorizado.
- El ADB ya responde; por tanto, el impedimento no es “no hay emuladores”. La pantalla del perfil QA Phone quedó negra y no se pudieron preparar/verificar de forma interactiva dos instalaciones. Además, falta una instalación QA con hogar/dispositivos/credenciales de pairing y una ruta TCP entre ambos endpoints. No se extrajeron credenciales ni datos del perfil personal. El puente ADB previo solo demostró conectividad de un socket/protocolo de operaciones, no ARC03.
- **Resultado: PARCIAL.** No se cumplen los criterios para `CONSEGUIDO`. No se hizo commit ni push.
