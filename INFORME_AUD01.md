# AUD01 - Auditoria de estabilidad y despliegue

## Resultado

**RESULTADO: BLOQUEADO**

La aplicacion compila, se instala y arranca en el emulador. La auditoria queda bloqueada para declarar cierre total porque las pruebas E2E de dos dispositivos y la validacion sobre el telefono fisico no se han ejecutado. Las pruebas instrumentadas disponibles en un unico emulador si han pasado.

## Referencia y alcance

- Commit de referencia: `8913f571f36ddd20d22bfd748309285860e58017`.
- Room final: version 46.
- Se auditaron arranque, intents externos, itinerario, migraciones Room, workers, BootReceiver, compilacion, lint y pruebas conectadas.

## Defectos confirmados y corregidos

### AUD01.02 - Esquema Room incompatible

`MigrationTestHelper` reprodujo que Room esperaba solo los indices declarados, pero las migraciones 43->44 dejaban indices parciales adicionales en `trip_preparation` y `trip_luggage`. El fallo afectaba a todas las rutas de migracion.

Correccion:

- Se elimino la creacion de los indices parciales invisibles para Room.
- Se anadieron `activeCatalogKey` y `activeSourceKey` nullable a las entidades.
- La migracion 45->46 conserva los identificadores originales, rellena las claves activas solo en filas no borradas y crea indices unicos declarados por Room.
- Las filas borradas conservan `catalogId`/`sourceKey` y dejan la clave activa a `NULL`, permitiendo borrado logico y resurreccion.
- La unicidad determinista y la sincronizacion se mantienen.

Archivos: `TripEntities.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, `RoomTripRepository.kt`, `TripSyncApplier.kt`, `CasaMigrationTest.kt` y esquema Room 46.

### AUD01.03 - Intents externos

- El intent `geo:` del itinerario ahora comprueba y captura `ActivityNotFoundException`, mostrando un mensaje al usuario.
- Las acciones telefonicas de Contactos usan un lanzador comun que comprueba la actividad y gestiona la ausencia de marcador.

### AUD01.04 - Ciclo de vida

- `SyncWorker` ya no convierte `CancellationException` en reintento.
- `BootReceiver` registra errores de reprogramacion y siempre finaliza el `goAsync()`.

### AUD01.05 - Intervalos del itinerario

- Se sustituyo la materializacion completa de fechas por `LazyRow`.
- El intervalo esta limitado a 3660 dias para evitar asignaciones masivas.

## Comprobaciones superadas

- `gradlew.bat clean`: superada.
- `compileDebugKotlin`: superada.
- `testDebugUnitTest`: superada.
- `compileDebugAndroidTestKotlin`: superada.
- `assembleDebug`: superada.
- `lintDebug`: superada con warnings existentes de versiones/deprecaciones.
- `verifyStringEncoding`: superada.
- `git diff --check`: sin errores de whitespace.
- `connectedDebugAndroidTest`: 40 pruebas terminadas, 0 fallos; 2 pruebas E2E omitidas por requerir un segundo peer.

## Ejecucion real

Dispositivo usado: `Medium_Phone_API_36.0(AVD) - 16`, serial `emulator-5554`.

- `/data`: 16 GB totales, 14 GB libres tras arrancar en frio.
- Instalacion del APK debug: correcta.
- Resolucion de launcher: `com.majyd.casa/.MainActivity`.
- Diez arranques mediante ADB: sin `FATAL EXCEPTION` ni ANR de Domestic.
- Memoria observada tras arranque: aproximadamente 139 MB PSS y 215 MB RSS.
- `gfxinfo` inicial: solo 2 frames, por lo que no se considera una medicion representativa de rendimiento sostenido.

El telefono fisico aparecio inicialmente en ADB, pero se desconecto solo su transporte ADB para evitar que Gradle instalase o ejecutase pruebas sobre el dispositivo del usuario. No se desinstalo la aplicacion ni se borraron datos.

## Comprobaciones pendientes o bloqueadas

- Pruebas E2E reales entre dos dispositivos: bloqueadas por falta de un segundo peer.
- Prueba de sincronizacion entre dos dispositivos: no ejecutada.
- Validacion sobre el telefono fisico: no ejecutada para no modificarlo durante esta auditoria.
- Prueba de 15 minutos en reposo, rotacion, denegacion de permisos y reconexion: no ejecutadas de forma completa.
- Profiling sostenido de CPU/memoria: no ejecutado; no se inventan umbrales.

## Archivos modificados

Los cambios de esta auditoria afectan principalmente a `TripsScreen.kt`, `ContactsScreen.kt`, `SyncWorker.kt`, `BootReceiver.kt`, las entidades y migraciones de viajes, el repositorio Room, el aplicador de sincronizacion, las pruebas de migracion y el esquema Room 46. No se ha hecho commit ni push.
