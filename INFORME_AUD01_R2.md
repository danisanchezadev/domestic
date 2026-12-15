# AUD01-R2 - Informe de correccion y cierre operativo

## Resultado

**RESULTADO: BLOQUEADO**

Los defectos reproducibles y las comprobaciones ejecutables en el entorno disponible estan corregidos y superados. Solo quedan bloqueadas la sincronizacion E2E con un segundo peer real y la validacion final en el telefono fisico, porque no existe un segundo peer configurado y no se ha instalado ni modificado el dispositivo personal.

## Version y entorno

- Commit de referencia indicado por el prompt: `6a1ef90956ce43bb0481663b63c3694c6b77bf99`.
- Rama local: `main`.
- Room final: `47`.
- AVD disponibles: `Medium_Phone_API_36.0`, `Medium_Tablet`.
- AVD utilizado: `Medium_Phone_API_36.0`, serial explicito `emulator-5554`.
- `/data`: 16 GB totales, 1.3 GB usados y 14 GB disponibles.
- Dispositivos ADB durante las pruebas: solo el AVD; el telefono fisico no se uso.

## Matriz AUD01.01-AUD01.24

| ID | Estado inicial y causa | Archivos / correccion | Regresion y resultado final |
|---|---|---|---|
| AUD01.01 | Auditoria inicial de despliegue pendiente. | Verificacion global de Gradle, APK, ADB y logcat. | `assembleDebug`, instalacion y arranque superados. |
| AUD01.02 | Esquema Room incompatible por indices de migraciones no declarados. | `TripEntities.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, `TripSyncApplier.kt`, `CasaMigrationTest.kt`. Se alineo el esquema y se declaro Room 47. | Migraciones instrumentadas superadas. |
| AUD01.03 | Intents externos podian cerrar la pantalla si no habia aplicacion receptora. | `TripsScreen.kt` captura `ActivityNotFoundException` para `geo:`. `ContactsScreen.kt` usa lanzamiento protegido. | Compilacion y lint superados; ausencia de crash en AVD. |
| AUD01.04 | Cancelacion de worker y finalizacion de `goAsync` no estaban suficientemente protegidas. | `SyncWorker.kt` conserva `CancellationException`; `BootReceiver.kt` registra el error y siempre finaliza el resultado. | Compilacion y pruebas conectadas superadas. |
| AUD01.05 | Itinerario materializaba demasiados dias. | `TripsScreen.kt` usa `LazyRow`. | Pruebas conectadas superadas. |
| AUD01.06 | Riesgo de arranque y ciclo de vida. | Se mantuvieron las correcciones anteriores de ciclo de vida y se valido arranque repetido. | Diez arranques previos sin fatal/ANR y arranque final superado. |
| AUD01.07 | Persistencia y sincronizacion de viajes requerian regresion. | Entidades, repositorio y aplicador sincronizado revisados. | `TripSyncApplierTest` y pruebas conectadas superados. |
| AUD01.08 | Cobertura de Room y operaciones pendientes incompleta. | Se ampliaron rutas de migracion y se conservaron operaciones de sincronizacion. | Suite instrumentada superada. |
| AUD01.09 | APK no validado operativamente despues de compilar. | Instalacion explicita del APK debug y lanzamiento mediante ADB. | `Success`, launcher resuelto y proceso arrancado. |
| AUD01.10 | Encoding y whitespace debian comprobarse de forma reproducible. | No se cambiaron cadenas de forma innecesaria. | `verifyStringEncoding` y `git diff --check` superados. |
| AUD01.11 | Lint tenia advertencias heredadas. | No se ocultaron ni se modificaron reglas para silenciarlas. | `lintDebug` superado con advertencias de APIs/deprecaciones conocidas. |
| AUD01.12 | 45->46 podia fallar al crear indices unicos con duplicados historicos. | `DatabaseMigrations.kt`: resolucion determinista por `updatedAt`, `version`, `updatedByDevice` e `id`; ganador activo, perdedores con borrado logico y clave activa nula. `46->47` repara instalaciones ya version 46. | `CasaMigrationTest`: duplicados desde 45 y 46 superados. |
| AUD01.13 | `deleteTrip()` no limpiaba claves activas en cascada. | `RoomTripRepository.kt`: `activeCatalogKey` y `activeSourceKey` se limpian en cada borrado en cascada, conservando las claves historicas y aumentando version. | Migracion, compilacion y pruebas conectadas superadas. |
| AUD01.14 | Operaciones de `TripsViewModel` podian perder excepciones de persistencia. | `TripsViewModel.kt`: operaciones protegidas, cancelacion preservada y error observable; `TripsScreen.kt` muestra aviso controlado. | Compilacion y suite conectada superadas. No se convirtieron errores en listas vacias. |
| AUD01.15 | Migraciones solo comprobaban indices de forma limitada. | `CasaMigrationTest.kt`: rutas 2, 8, 23, 39, 41, 43, 45 y 46 hasta Room 47, datos de viajes y duplicados. | 40 pruebas instrumentadas superadas. |
| AUD01.16 | Restaurar identidad determinista podia reiniciar version a 1. | `TripDao.kt` busca tambien registros borrados; `RoomTripRepository.kt` restaura el registro existente con `version + 1`; id, datos y metadatos se conservan. | Aplicador de sincronizacion, idempotencia y migraciones superados. E2E real queda bloqueado por falta de peer. |
| AUD01.17 | `resolveActivity()` podia dar falsos negativos por visibilidad de paquetes. | `ContactsScreen.kt`: lanzamiento directo de `ACTION_CALL` o `ACTION_DIAL` con captura de `ActivityNotFoundException`; permisos siguen el flujo existente. | Compilacion y lint superados; escenarios de marcador sin receptor requieren prueba manual especifica. |
| AUD01.18 | `coerceAtMost(3660)` truncaba intervalos validos sin informar. | `TripsScreen.kt`: valida nulos, fechas invertidas y desbordamiento; conserva todos los dias representables y muestra mensaje explicito si supera el limite tecnico de `Int`; corrige indice seleccionado tras reducir fechas. | Compilacion y pruebas conectadas superadas. |
| AUD01.19 | Entorno no documentado de forma reproducible. | ADB y emulator ejecutados con serial y `ANDROID_AVD_HOME` explicitos. | AVD, almacenamiento, SDK, Gradle y herramientas disponibles. Segundo AVD identificado. |
| AUD01.20 | Faltaban pruebas operativas sostenidas. | Instalacion, arranque, permisos, Wi-Fi, rotacion, background/foreground, recreacion y monitorizacion ejecutados sobre el AVD. | 906 segundos reales; proceso vivo en 15 muestras; sin crash buffer ni ANR observado. |
| AUD01.21 | Logcat contenia mucho ruido de Android y del runner. | Captura diferenciada por proceso y buffer crash; no se redujo logging artificialmente. | No hubo `FATAL EXCEPTION`, ANR, bucle de sincronizacion ni reintento repetitivo de Domestic durante la ventana sostenida. |
| AUD01.22 | No habia medicion sostenida comparable. | `dumpsys meminfo`, `dumpsys cpuinfo` y `dumpsys gfxinfo` repetidos. | PSS final 143844 kB, RSS 223840 kB, CPU 0-0.1% en reposo. GFX mostro 2 frames iniciales y 100% jank, muestra no representativa y no usada como umbral. |
| AUD01.23 | E2E real de dos dispositivos pendiente. | Se revisaron `RealLocalWifiSyncE2eTest` y `RealLocalWifiSyncSeederTest`; requieren peer/token/servidor real. | 2 pruebas omitidas por `Assume`; integracion local de aplicador superada. Bloqueo externo real. |
| AUD01.24 | Telefono fisico presente previamente, pero no autorizado para instalar. | No se desinstalo, no se borraron datos y no se instalo APK. | Validacion fisica pendiente por restriccion de seguridad. |

## Pruebas y comandos ejecutados

- `.\gradlew.bat clean :app:compileDebugKotlin :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:lintDebug :app:verifyStringEncoding`
- `.\gradlew.bat :app:connectedDebugAndroidTest` despues de Room 47 y despues del ajuste final de itinerario.
- `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :app:testDebugUnitTest :app:assembleDebug :app:verifyStringEncoding`
- `git diff --check`
- `adb devices -l`
- `emulator -list-avds` con `ANDROID_AVD_HOME=C:\Users\majyd\.android\avd`
- `adb -s emulator-5554 shell df -h /data`
- `adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk`
- `adb -s emulator-5554 shell dumpsys meminfo com.majyd.casa`
- `adb -s emulator-5554 shell dumpsys cpuinfo`
- `adb -s emulator-5554 shell dumpsys gfxinfo com.majyd.casa`
- `adb -s emulator-5554 shell logcat -d -b crash -v brief`

## Recuento exacto

- Pruebas conectadas detectadas: 42.
- Superadas: 40.
- Fallidas: 0.
- Omitidas: 2, ambas E2E real de dos peers.
- Tests unitarios: tarea `testDebugUnitTest` superada.
- Lint: tarea superada con advertencias heredadas de APIs/deprecaciones.
- Strings: `verifyStringEncoding` superada.
- APK debug: generado e instalado correctamente.

## Archivos afectados en R2

- `app/src/main/java/com/majyd/casa/data/local/database/CasaDatabase.kt`
- `app/src/main/java/com/majyd/casa/data/local/database/DatabaseMigrations.kt`
- `app/src/main/java/com/majyd/casa/data/local/entities/TripEntities.kt` (cambio heredado de AUD01)
- `app/src/main/java/com/majyd/casa/data/local/dao/TripDao.kt`
- `app/src/main/java/com/majyd/casa/data/repository/RoomTripRepository.kt`
- `app/src/main/java/com/majyd/casa/sync/TripSyncApplier.kt` (cambio heredado de AUD01)
- `app/src/main/java/com/majyd/casa/ui/contacts/ContactsScreen.kt`
- `app/src/main/java/com/majyd/casa/ui/trips/TripsScreen.kt`
- `app/src/main/java/com/majyd/casa/ui/trips/TripsViewModel.kt`
- `app/src/androidTest/java/com/majyd/casa/data/local/database/CasaMigrationTest.kt`
- `app/schemas/com.majyd.casa.data.local.database.CasaDatabase/47.json`

Los archivos que ya formaban parte de AUD01 se indican como heredados; los cambios sin commit actuales se pueden consultar con `git status`. No se ha hecho commit ni push. `INFORME_AUD01.md` se conserva sin alterar.

## Accion minima para desbloquear

1. Disponer de un segundo peer de prueba autorizado en la misma red o de un servidor E2E controlado y su token.
2. Ejecutar las dos pruebas E2E con `casa_e2e=true` y los parametros del peer.
3. Si se requiere certificacion sobre el telefono fisico, instalar manualmente el APK generado y comprobar el arranque sin borrar datos.
