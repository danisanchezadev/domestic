# ARC03-R2 — Validación real y consolidación

## Cierre provisional autorizado

El usuario determina que Domestic es de uso personal/familiar, local y sincronizada por Wi-Fi, sin nube, y que deben priorizarse funcionalidad y experiencia con seguridad proporcionada. No se desarrollarán mecanismos nuevos de autenticación individual ni se modificarán el emparejamiento o la seguridad de ARC03 sin una especificación posterior. La propuesta de identidad por dispositivo de este informe queda como análisis, no como trabajo autorizado.

ARC03 permanece **PARCIAL** y no bloquea nuevas funcionalidades cuando exista una nueva especificación. ARC04 queda aplazada. Esta intervención no repite pruebas de comunicación entre emuladores. Se conserva el APK debug generado tras las correcciones; se regenera en esta intervención para reflejar el cierre documental/permanente.

No se declara satisfecho el recorrido E2E completo: el PDF estructuralmente válido no llegó a transferirse por el bloqueo ADB descrito abajo, y quedan otras comprobaciones ARC03 pendientes. No se implementan cambios adicionales de seguridad; se incorpora únicamente el criterio permanente y se conserva la implementación ya realizada.

Referencia base: `35d72e923c6fd7cc7bfd7a5ce1e5e2ec81683fe6`  
Fecha de trabajo: 2026-12-23  
Resultado: **PARCIAL**. Se corrigieron dependencias de pairing y el avance de lotes, y se demostró una transferencia real de dos adjuntos entre dos instalaciones QA aisladas. No se completó el E2E con un PDF estructuralmente válido ni los escenarios de cierre restantes. No se hizo commit ni push.

## Recapitulación

- **Conservado:** Room v53 y su migración, `TripAttachmentStore`, endpoint ARC03 separado del canal de operaciones, manifiestos con longitud/hash, publicación verificada, leases/locks locales, límites existentes y reinicio completo de transferencias interrumpidas. No se sustituyó la arquitectura.
- **Hallazgos confirmados:** al vincular por primera vez, operaciones `device_person` podían aplicarse antes de registrar los dispositivos autorizados; las dependencias de hogar/viaje/servicio podían llegar en orden no útil; el selector de lotes avanzaba el cursor con dos operaciones no atómicas; y la sesión añadía siempre una ronda vacía que podía competir con el listener que reabre el socket.
- **Límite de seguridad:** ARC03 sigue usando un secreto compartido del hogar. Eso prueba posesión del secreto y autorización por hogar/registro, pero no identidad criptográfica exclusiva por dispositivo. El usuario pidió presentar una propuesta detallada y no implementarla; se respeta esa decisión.
- **Bloqueo de validación vigente:** los AVD se enumeran, pero durante la última prueba el canal TCP no entregó el challenge; después ADB dejó de responder a comandos `shell`. Los forwards temporales se retiraron. No se usó perfil propietario, no se borraron datos y no se hizo wipe.

## Cambios realizados

1. `SyncDependencyOrder` ordena personas, grupos, asociaciones dispositivo-persona, viajes y servicios, conservando el orden relativo entre operaciones del mismo tipo. `SyncSession` aplica la política al envío/recepción y el coordinador de pairing la aplica al historial de bootstrap.
2. `SyncCoordinator.pairDevice` guarda primero las asociaciones autorizadas local y remota y después aplica las operaciones recibidas. Corrige el fallo reproducido donde una operación `device_person` llegaba antes de que su propietario estuviera registrado.
3. `AttachmentBatchSelector.nextStart` actualiza el cursor por hogar mediante `ConcurrentHashMap.compute`, evitando la carrera entre lectura y escritura.
4. `AttachmentBatchPlan` limita el número de rondas a las ventanas necesarias, con un máximo de cuatro. Se eliminó una ronda de confirmación vacía que generaba un intercambio redundante. Para intercambios multi-lote se espera la reapertura del listener entre rondas. Hasta 128 IDs caben en una acción; por encima el estado es `PENDING` y se conserva la rotación en memoria.
5. Se añade `AttachmentSyncState.PENDING`, el número de lotes y un mensaje que no promete reintento automático: el siguiente intento ocurre cuando se vuelve a sincronizar.
6. La prueba instrumentada de listado de viajes desplaza la lista perezosa hasta la acción antes de comprobarla. Es una corrección de la prueba de visibilidad, no un cambio de reglas del listado; no se pudo volver a ejecutar tras el bloqueo ADB final.
7. Se incorporaron tests opt-in para identidad QA, fixture sintético de carátula/documento y transferencia por dos instalaciones. El seeder crea datos solo en el perfil QA 10. Los logs de prueba no incluyen tokens.

## Propuesta de identidad por dispositivo (no implementada)

Se recomienda una fase separada y coordinada antes de anunciar autenticación individual:

1. Cada instalación genera una clave ECDSA P-256 en Android Keystore. La privada no es exportable ni entra en Room, outbox, payloads, logs o backups. Usar hardware-backed/StrongBox cuando exista y aceptar el Keystore de software de Android cuando no exista.
2. En un pairing explícito, el PIN de un solo uso y con caducidad autoriza registrar la clave pública/fingerprint del nuevo dispositivo. La app anfitriona muestra la identidad que va a autorizar; no se confía en un ID arbitrario enviado por la red.
3. Añadir, mediante migración Room aditiva, clave pública/fingerprint, versión de protocolo, fecha de alta y estado de revocación a cada registro autorizado. La identidad persistente se vincula al `deviceId` y al hogar.
4. Migrar ambos sockets al estándar TLS 1.3 con autenticación mutua y validación de certificados/pins contra el registro del hogar. No mantener un esquema propio de firmas/derivación criptográfica. La identidad del peer se valida antes de procesar operaciones o adjuntos.
5. Revocar un dispositivo invalida inmediatamente su pin. Una reinstalación genera una clave nueva y exige volver a vincular; no se intenta recuperar ni sincronizar la clave privada.
6. No aceptar una vuelta silenciosa a ARC03 v1: permitir peers antiguos mantiene la suplantación posible. La migración requiere que ambas instalaciones soporten v2 y una acción explícita de re-vinculación. La migración conserva datos Room, pero los peers existentes deberán reautorizarse.

**Consecuencia que requiere decisión del usuario:** confirmar una ventana coordinada en la que todos los dispositivos se actualicen y vuelvan a vincular. Hasta esa decisión, se conserva v1 y se documenta como identidad compartida del hogar, no individual.

## Entorno y evidencia entre instalaciones

- ADB autorizado: `C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools\adb.exe`; los seriales consultados fueron `emulator-5554` (Medium Phone API 36.0) y `emulator-5556` (Medium Tablet), ambos en el perfil QA multiusuario `10`. El perfil propietario 0 no se usó.
- Últimos valores de almacenamiento registrados: Phone `/data` ~16 GiB total, ~9.2 GiB libre; Tablet ~10 GiB total, ~2.3 GiB libre. No se repitió `df` después del último cuelgue de ADB.
- Los dos AVD usan NAT independiente; se conectaron temporalmente mediante `adb forward` para los puertos 45678 (operaciones) y 45679 (ARC03). Esto demuestra transporte TCP entre dos instalaciones, no descubrimiento NSD ni Wi-Fi doméstica real.
- Al iniciar los perfiles QA apareció la solicitud nativa `POST_NOTIFICATIONS` delante de Domestic. Tras permitirla, la app era visible; la pantalla negra anterior no era una excepción de renderizado de Domestic.
- Pairing por `SyncCoordinator` sobre el puente real llegó a aplicar operaciones de hogar. El último pairing de QA informó 11 operaciones recibidas/aplicadas; su resultado ARC03 fue `FAILED` antes de la corrección de rondas.
- Con la corrección de lotes, un intercambio real posterior informó `COMPLETE`, `received=2`, `sent=0`, `unavailable=0`, `rejected=0`, `batches=1`. B verificó localmente una carátula sintética y un documento de 46 bytes, con hash de manifiesto, y abrió el stream local comprobando el prefijo `%PDF-1.4`. **Ese documento era solo un fixture mínimo, no un PDF estructuralmente válido.**
- El anfitrión se detuvo, se retiraron los forwards y se reinició el proceso de B. El test local verificó que ambas referencias seguían disponibles y que el documento podía abrirse desde el almacén local. La prueba se hizo offline, pero con el fixture mínimo anterior.
- Después se generó un PDF válido con `PdfDocument` (11 246 bytes; SHA-256 `a36ca864b769441e4f1d9d80da9209456f68274bf517aa1495c0abf2f10b50a2`). La transferencia final no llegó a completarse: primero faltaban los forwards por haberse retirado en el cierre anterior; al recrearlos, el socket expiró esperando el challenge. A continuación los comandos `adb shell` quedaron colgados aunque `adb devices -l` aún listaba ambos AVD. Por tanto **no se afirma transferencia ni apertura offline del PDF válido**.
- Los forwards `tcp:45678` y `tcp:45679` fueron retirados al final. No hubo wipe, desinstalación ni modificación del perfil propietario.

## Verificaciones ejecutadas

- `testDebugUnitTest verifyIconography verifyStringEncoding lintDebug assembleDebugAndroidTest assembleDebug`: **BUILD SUCCESSFUL** tras la última modificación de producción y la generación del fixture PDF válido.
- Tests unitarios dirigidos de `SyncModelsTest` y `AttachmentBatchSelectorTest`: **BUILD SUCCESSFUL**; la regresión confirma la frontera de 32, 33, 96, 97 y 129 archivos y la rotación del selector.
- Instrumentados opt-in: el seeder de la carátula/documento se ejecutó; el E2E real de dos instalaciones pasó para el fixture mínimo, con conteo de `received=2`; la verificación local desconectada tras reinicio también pasó para ese fixture.
- La transferencia del fixture PDF válido quedó **NO VERIFICADA** por los timeouts de red/ADB descritos arriba.
- No se ejecutó la suite instrumentada completa ni la matriz visual en esta continuación. No se cuentan como superadas.
- El artefacto debug se generó en `app/build/outputs/apk/debug/app-debug.apk`.

## Estado de ARC03.08–ARC03.13

- **08 Identidad individual:** pendiente de decisión; propuesta arriba, no implementada.
- **09 Estados/fin real:** `PENDING` diferencia límite/pendiente; `COMPLETE` solo tras los lotes calculados. El límite es cuatro lotes por acción. La confirmación del contenido y la disponibilidad local se verificaron para el fixture mínimo.
- **10 Lotes:** cursor atómico e in-memory. La rotación avanza en el proceso vivo; al reiniciar vuelve al inicio. Con >128 pendientes, reinicios repetidos pueden retrasar ventanas posteriores. Se conserva como riesgo pendiente, no se afirma fairness persistente.
- **11 Bootstrap:** sigue usando búsquedas específicas y mutex idempotente descritos en R1. No se añadieron recorridos del historial completo. Coste y reaparición tras compactación aún no se han probado con volumen.
- **12 Dependencias:** orden topológico práctico para entidades conocidas y registro previo de dispositivos durante pairing. No están demostradas con dos instalaciones operaciones fuera de orden, tombstones/compactación y reintentos de dependencia.
- **13 Publicación/concurrencia:** se conservan leases/locks y verificación antes/después de publicar. No se ejecutaron carreras de borrado/reemplazo/cancelación ni reinicio en publicación durante esta fase.

## Pendiente antes de CONSEGUIDO

- Transferir el PDF válido y verificar hash, bytes y apertura offline tras reiniciar B.
- Recibir una imagen desde B hacia A; consultar una foto real del selector no aplica aquí, pero sí el recorrido bidireccional del adjunto.
- Verificar carátula reemplazada/eliminada, documentos y servicios eliminados, interrupción y recuperación, confirmación perdida, conflictos concurrentes y tombstones.
- Probar >32 y >128 adjuntos, reinicio/cambio de hogar del cursor, disponibilidad desigual por peer y ventana con archivos ya locales.
- Probar peer anterior a ARC03 y alta de un tercer dispositivo en entorno QA independiente.
- Ejecutar prueba instrumentada de dependencias fuera de orden, suite instrumentada completa y estados de interfaz de pendientes/disponibles/dañados.
- Obtener una ejecución ADB estable para completar E2E y comprobar NSD real en una LAN compartida. El puente ADB no equivale a NSD.
- Aprobar o descartar explícitamente la propuesta de identidad por dispositivo antes de declarar autenticación individual adecuada.

## Antipatrones pertinentes

`D11` (tombstones/resurrección), `D18` (dependencias/orden), `D21` (fallos parciales), `P08` (concurrencia/atomicidad), `P22` (trabajo repetido), `S07` (autorización confiable), `S20` (límites/recursos) y `T02` (evidencia y estado veraces).
