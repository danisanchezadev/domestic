# ARC03 - Sincronizacion segura de archivos

## Actualización ARC03-R2 (2026-12-23)

Estado global vigente: **PARCIAL**. Se corrigieron orden de dependencias durante pairing, registro previo de dispositivos autorizados, actualización atómica del selector y una ronda vacía redundante. Se añadió el estado `PENDING` para lotes que exceden el límite por acción. La suite global de build/calidad pasó.

Se consiguió pairing real mediante `SyncCoordinator` y puente ADB entre dos instalaciones QA. Una sesión real transfirió dos adjuntos (`COMPLETE`, `received=2`); B verificó las referencias desde Room/almacén privado y pudo abrir el documento tras detener el peer y reiniciar el proceso. El documento usado en esa transferencia era un fixture de 46 bytes con cabecera PDF, no un PDF válido completo. Un intento posterior con un PDF generado por `PdfDocument` no completó la sesión por timeout de socket/ADB. Por ello, no se declara cerrado el criterio de documento real ni el recorrido principal íntegro.

La ruta de red virtual necesitó forwards temporales `45678` y `45679`; se retiraron. No se demostró descubrimiento NSD entre los AVD ni Wi-Fi doméstica real. Quedan pendientes transferencia inversa, compatibilidad anterior a ARC03, interrupciones/reintentos, conflictos, tombstones, carreras, >32/>128 y suite instrumentada completa. La identidad individual criptográfica no está implementada: el usuario solicitó primero una propuesta y se conserva la credencial compartida del hogar. La propuesta y límites detallados están en [INFORME_ARC03_R2.md](INFORME_ARC03_R2.md).

Fecha: 2026-12-22
Referencia base: `5166515fd635609e6e2890f99373cf1eced12953`
Resultado: **PARCIAL**. La persistencia, payloads, canal cifrado por bloques y suites locales estan implementados; el recorrido de pairing/transporte entre dos AVDs no se ha completado, por lo que la sincronizacion de archivos no esta aceptada como funcional.

## Alcance y arquitectura

- Se conserva el almacen privado `TripAttachmentStore` de ARC02. La referencia fisica local no se envia como ruta.
- Room v52 pasa a v53 mediante `MIGRATION_52_53`, aditiva, para versionar metadatos/tombstones de documentos de servicio. Se exporto `app/schemas/.../53.json`.
- Las caratulas llevan identidad de adjunto y manifiesto (hogar, nombre, MIME, bytes, SHA-256) junto al encuadre. Los documentos se incluyen como registro versionado en payloads de servicio compatibles con peers antiguos que ignoran campos desconocidos.
- Las bajas de documentos publican tombstones; la aplicacion remota valida version, hogar, entidad y estado eliminado. El bootstrap produce operaciones para adjuntos historicos activos que aun no tenian metadata.
- `SocketAttachmentFileTransport` abre una conexion TCP separada al puerto de sync + 1. Usa el token de dispositivos autorizados, desafio HMAC existente y AES-GCM por bloque de 64 KiB con AAD ligada a hogar/archivo/indice. No manda bytes como JSON/Base64.
- Limites actuales: 25 MiB por archivo, 50 MiB por sesion y 32 IDs por intercambio. Los datos se escriben en staging y solo se publican tras comprobar longitud, tipo y SHA-256; la confirmacion se emite despues de validar/publicar.
- Una transferencia interrumpida se reintenta completa al siguiente intercambio; no se implemento reanudacion por bloques. Es una decision proporcionada al limite de 25 MiB, pero aumenta el tiempo/red usados tras una interrupcion. No hay confirmacion persistente separada de contenido ya confirmado en peer.
- El canal secundario no bloquea la sincronizacion ordinaria; error o falta de soporte ARC03 deja funcionar el canal de operaciones. Compatibilidad con peer antiguo esta implementada por endpoint/capability separado, pero no se ha probado con un APK antiguo real.

## Cambios realizados

- `TripEntities.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, esquema 53 y pruebas de migracion.
- `TripSyncPayload.kt`, `TripSyncApplier.kt`, `TripDao.kt`, `RoomTripRepository.kt`: metadata de cover y documentos, versionado, referencias y eliminaciones.
- `TripAttachmentStore.kt`, nuevo `TripAttachmentSyncData.kt`, `TripAttachmentFileSync.kt` y `SocketAttachmentFileTransport.kt`: verificacion, manifiestos, streaming, autorizacion, limites, cifrado, acknowledgements y bootstrap.
- `SyncCoordinator.kt`, `SyncSession.kt`, `SyncModels.kt`: lanzamiento de canal secundario tras pairing/sync; el resultado del transporte de adjuntos se representa aparte.
- `TripModels.kt`, `TripDetailScreen.kt`, `SyncViewModel.kt`, `strings.xml`: estados local/pendiente/danado y bloqueo de apertura de contenido ausente/invalidado.
- Tests en `TripAttachmentStoreTest`, `CasaMigrationTest`, `TripSyncApplierTest`, `SyncCryptoTest`, `SocketAttachmentFileTransportTest`, `SocketLocalWifiTransportTest` y `SyncModelsTest`.

## Diagnostico adicional de pairing y AVD

La prueba previa no demostro que NSD hubiera encontrado al anfitrion: el candidato observado no se habia comparado por `deviceId`. `SetupViewModel.discoverNearby()` publicaba sin filtrar el dispositivo local. Se anadio `NearbyDevice.isRemoteFrom(localDeviceId)`, se filtro la lista de union y se agrego una defensa equivalente en `SyncCoordinator.pairDevice()`. `NearbyDeviceTest` cubre dispositivo propio, peer valido y candidatos incompletos; `SocketLocalWifiTransportTest` cubre la carrera independiente del PIN vigente.

Tras instalar el APK actual en `emulator-5554` (Pixel Tablet QA/anfitrion) y `emulator-5556` (Medium Phone/unido), la busqueda desde 5556 no mostro peers remotos. Ambos informan `wlan0=10.0.2.16/24`, por lo que `AndroidWifi` es una red NAT virtual por instancia, no un segmento LAN compartido. En 5554 faltaba permiso de ubicacion, necesario en esta version de Android para leer el SSID; se concedio mediante la UI del AVD y se reinicio solo el proceso de Domestic, sin limpiar sus datos. La busqueda siguio sin hallar el peer. Correccion de registro: el AVD que se abrio en el asistente inicial fue el telefono 5556, no el anfitrion; el anfitrion era la tablet 5554 en esa asignacion. Los seriales pueden cambiar al reiniciar AVDs y no se deben tratar como identidades permanentes.

Se comprobo un puente ADB temporal hacia los puertos TCP 45678/45679: desde 5556, `toybox nc -z -w 3 10.0.2.2 45678` devolvio exit 0. Los forwards se retiraron inmediatamente despues. Posteriormente, una ejecucion instrumentada opt-in de `SocketLocalWifiTransport.exchange(..., pairing=true)` sobre el puente autentico el protocolo y recibio la respuesta del anfitrion; esto prueba el handshake/transporte de operaciones por socket entre instalaciones, pero no la incorporacion por `SyncCoordinator` ni el transporte ARC03 de archivos. El intento instrumentado de coordinador no produjo evidencia verificable de exito y no se toma como aceptacion.

En la reanudacion del 23-12-2026 se intento restablecer ADB: el puerto 5037 ya estaba ocupado por otro proceso (error WinSock 10048) y no visible desde esta sesion. El daemon alternativo en 5038 inicio, pero no encontro dispositivos. `emulator -list-avds` enumero `Medium_Phone_API_36.0` y `Medium_Tablet`; el arranque del AVD existente fallo antes del boot al no poder crear `C:\Users\majyd\.android\emu-last-feature-flags.protobuf.lock` (error de acceso 5). No se ejecuto wipe ni se modificaron los datos del AVD. Por ello no fue posible repetir pairing ni ejecutar transferencia ARC03 en esta reanudacion.

## Validacion ejecutada

- Gradle global, ejecutado despues del filtro del dispositivo local: `testDebugUnitTest`, `verifyIconography`, `verifyStringEncoding`, `lintDebug`, `assembleDebug`, `assembleDebugAndroidTest`: **BUILD SUCCESSFUL**.
- Pruebas JVM dirigidas `NearbyDeviceTest` y `SocketLocalWifiTransportTest`: **BUILD SUCCESSFUL**.
- `git diff --check`: sin errores de whitespace; Git solo advirtio conversion LF/CRLF en archivos modificados.
- Regresion dirigida `SocketLocalWifiTransportTest`: pasa, incluido cambio de PIN mientras el listener espera.
- Test TCP de archivos bilateral en loopback `SocketAttachmentFileTransportTest`: pasa. Esto prueba framing/blocks/acks localmente, no dos dispositivos.
- Suite instrumentada completa en `emulator-5554` se aborto con fallo lifecycle `ActivityScenario` en `TripCoverPanoramaTest` (estado PAUSED al solicitar DESTROYED); despues `TripCoverPanoramaTest` aislado paso 7 tests en `emulator-5556`, y el caso de picker aislado paso. Clasificado como fallo transitorio del runner no reproducido; no se oculta.
- Tras el ajuste final del PIN, se ejecutaron en `emulator-5556`: `TripAttachmentStoreTest` (8), `CasaMigrationTest` (17), `TripSyncApplierTest` (12) y `TripCoverPanoramaTest` (7), todos OK. El cambio de PIN tiene cobertura JVM dirigida.
- Ambos APKs se instalaron con `adb -s emulator-5554/5556 install -r`; no se borraron datos. No se agregaron ni alteraron viajes personales. El puente ADB temporal se retiro. El handshake de pairing directo del transporte de operaciones tuvo una ejecucion satisfactoria en dos instalaciones de AVD; el pairing de alto nivel de `SyncCoordinator` y cualquier transferencia ARC03 real siguen sin demostracion. No se abrio un archivo sincronizado offline.

## Recorridos de aceptacion pendientes

No se completaron: pairing real exitoso mediante `SyncCoordinator`; envio de una caratula a peer y consulta offline; PDF real y su hash/verificacion/apertura offline; imagen en direccion inversa; reemplazo, encuadre sin retransmision, eliminacion/tombstones, adjuntos al borrar servicio, cortes/reintentos, concurrencia/conflictos, peer antiguo y alta de nuevo dispositivo con bootstrap. No hay evidencia E2E para estos casos. El canal ADB/NAT y permisos de archivos del perfil Android bloquean el uso actual del AVD; el puente anterior verifico el socket de operaciones, pero no se intento con ese puente declarar probado el protocolo ARC03 de archivos.

No se uso un viaje personal ni se borraron datos. La aplicacion sigue usable sin red y los archivos locales existentes permanecen locales. La copia de archivos en backup sigue excluida y reservada para ARC04.

## Antipatrones y decisiones

Ids pertinentes: `D01`, `D02`, `D05`, `D24`, `D30`, `S15`, `S16`, `S20`, `S21`, `P18`, `P23`, `P24`, `T01`, `T07`. Se mantienen autenticacion de peer, confinamiento por hogar/referencia activa, limites, staging, hash y cleanup ARC02. Un estado de archivo en Room no implica que su contenido haya sido verificado localmente. El uso del transporte no debe anunciar sincronizacion exitosa hasta que la verificacion remota haya sido aceptada.

## Siguiente trabajo

1. Recuperar acceso al puerto ADB 5037 o permisos de acceso del perfil `.android`; el AVD no puede arrancar desde la sesion actual.
2. Completar pairing por `SyncCoordinator` entre dos instalaciones aisladas y luego ejecutar el recorrido ARC03 con caratulas/documentos sinteticos, incluida la consulta offline.
3. Cubrir reintento tras desconexion, borrado durante transferencia, conflicto de caratula, peer sin ARC03 y bootstrap inicial en pruebas de transporte o dos instalaciones.
4. Repetir suite instrumentada completa y revisar estados visuales pendiente/disponible/danado en dispositivo.

No hacer commit/push ni declarar ARC03 CONSEGUIDO hasta cerrar estos puntos.

## Actualización ARC03-R1

Se está trabajando en `INFORME_ARC03_R1.md`. La intervención identificó y está corrigiendo pruebas criptográficas incompletas del servidor, fallback de credencial, bootstrap global del historial, falta de rotación de lotes, contabilización de límites por sentido, resultado que ocultaba archivos no disponibles, carrera de operaciones sobre el mismo archivo y posible persistencia parcial de servicio/documento.

Las correcciones actuales añaden prueba HMAC del servidor y contexto de sesión/dirección/tipo/secuencia, límite temporal de socket, presupuesto compartido de 50 MiB, resultado parcial, selección rotatoria acotada, búsquedas de bootstrap focalizadas y locks por archivo. El secreto criptográfico continúa siendo compartido por hogar; por tanto, la identidad individual de un dispositivo no queda demostrada ante otro miembro que posea ese secreto. La corrección no se debe describir como autenticación fuerte por dispositivo.

La prueba JVM dirigida anterior a los últimos cambios pasó, pero la suite completa, `compileDebugAndroidTest`, las regresiones instrumentadas y los escenarios entre dos instalaciones deben quedar registrados con su resultado definitivo en el informe R1. ADB sigue sin responder durante el inventario en la sesión actual, con los dos AVD existentes listados y sin proceso/listener visible. No se declara completado el recorrido real de ARC03 ni se cambia el resultado global de **PARCIAL**.

### Estado actualizado de ARC03-R1 (2026-12-23)

El inventario ADB posterior sí respondió: `emulator-5554` Medium Phone API 36.0 y `emulator-5556` Medium Tablet están conectados, con 11 GiB y 2.5 GiB disponibles en `/data`, respectivamente. Esto sustituye el diagnóstico histórico de ADB no disponible, pero no demuestra que ambos AVD compartan LAN ni que haya pairing ARC03.

Se ejecutaron las regresiones ARC03 instrumentadas en ambos AVD: `TripAttachmentStoreTest` 9/9 y `TripSyncApplierTest` 13/13. La suite global de instrumentación terminó fallida: 38 fallos en Phone, mayoritariamente jerarquías Compose no disponibles y un fallo de `EconomyResponsiveTest`; 1 fallo en Tablet en una aserción de `TripsDashboardUiTest`. No se modificaron esos módulos/pruebas ajenos al alcance. Tres tests E2E opt-in de pairing/sync se omitieron por falta de configuración QA (host/peer/household/credenciales); no cuentan como éxito.

La validación de build final (`testDebugUnitTest`, `verifyIconography`, `verifyStringEncoding`, `lintDebug`, `assembleDebug` y compilación instrumentada) terminó `BUILD SUCCESSFUL`; `git diff --check` no detectó whitespace inválido. El fixture de concurrencia del store se corrigió para importar PNG como `image/png`, conservando la validación real de tipo.

Las correcciones criptográficas no acreditan identidad individual exclusiva: el protocolo sigue usando el secreto compartido del hogar; un miembro autorizado con ese secreto podría suplantar otro ID autorizado. Sigue pendiente demostrar pairing de alto nivel entre dos instalaciones aisladas y la transferencia real/offline de carátula y PDF, reintentos, borrados/conflictos y peer anterior a ARC03. Resultado vigente: **PARCIAL**, no `CONSEGUIDO`. Ver detalle y evidencias en `INFORME_ARC03_R1.md`.
