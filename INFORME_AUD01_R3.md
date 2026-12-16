# AUD01-R3 - Informe de estabilizacion

## Resultado

**RESULTADO: CONSEGUIDO** para todas las verificaciones ejecutables en el entorno disponible. La aplicacion compila, se instala y se lanza correctamente en `emulator-5554`. Quedan sin certificar solo las dos pruebas E2E que necesitan un peer o servidor externo y la prueba en telefono fisico.

## Cambios realizados

- `CasaDatabase.kt`: version Room 48 y nueva tabla de reparaciones pendientes.
- `DatabaseMigrations.kt`: criterio de ganador consistente entre migracion y sincronizacion; nueva `MIGRATION_47_48` que sanea claves activas, hijos de viajes borrados, duplicados e inserta reparaciones pendientes.
- `TripRepairPendingEntity.kt` y `TripRepairPendingDao.kt`: registro idempotente de filas que deben publicarse despues de una reparacion migratoria.
- `TripRepository.kt`, `RoomTripRepository.kt` y `AppBootstrapViewModel.kt`: publicacion unica de las reparaciones migratorias durante el arranque.
- `TripDateRules.kt`, `RoomTripRepository.kt` y `TripSyncApplier.kt`: validacion de fechas, intervalos, limites horarios y rango de dias.
- `TripsViewModel.kt`: captura de errores de observacion preservando el ultimo estado valido.
- `CasaMigrationTest.kt` y `TripDateRulesTest.kt`: regresiones para Room 47->48, reparaciones historicas, conflictos por version y extremos de fechas.
- `app/schemas/com.majyd.casa.data.local.database.CasaDatabase/48.json`: esquema Room generado y versionado.

## Matriz AUD01.01-AUD01.30

| ID | Estado | Evidencia |
|---|---|---|
| AUD01.01-AUD01.22 | CONSEGUIDO | Correcciones y validaciones heredadas de `INFORME_AUD01_R2.md`; no se modifico ese informe. |
| AUD01.23 | BLOQUEADO | Las pruebas E2E reales requieren un segundo peer/servidor y token; las dos pruebas aparecen omitidas, no fallidas. |
| AUD01.24 | BLOQUEADO | No se ha usado el telefono fisico; la validacion queda pendiente fuera del entorno autorizado. |
| AUD01.25 | CONSEGUIDO | Migraciones y `DeterministicConflictResolver` priorizan `version`, despues `updatedAt`, dispositivo e id; pruebas de migracion ajustadas. |
| AUD01.26 | CONSEGUIDO | `MIGRATION_47_48` sanea claves activas, hijos de viajes borrados y duplicados; prueba `migrateFromRoom47_repairsDeletedKeysAndChildrenOfDeletedTrip`. |
| AUD01.27 | CONSEGUIDO | `trip_repair_pending` es clave primaria compuesta; bootstrap publica y elimina cada marcador dentro de transaccion. |
| AUD01.28 | CONSEGUIDO | `TripsViewModel` usa `catch` en todos los flujos observados y mantiene el valor anterior mediante `stateIn`. |
| AUD01.29 | CONSEGUIDO | `TripDateRules` y validaciones equivalentes en repositorio y aplicador; cubiertos Long.MIN/MAX, intervalos invertidos y dias fuera del viaje. |
| AUD01.30 | CONSEGUIDO | Suite unitaria, migraciones Room e instrumentacion compiladas y ejecutadas. |

## Entorno y arranque

- ADB: un unico dispositivo conectado, `emulator-5554` (`sdk_gphone64_x86_64`).
- APK instalado: `app/build/outputs/apk/debug/app-debug.apk`, resultado `Success`.
- Almacenamiento real: `/data/user/0`, 16 GB totales, 1.3 GB usados y 14 GB disponibles.
- Se uso `install -r`; no se hizo Wipe Data, no se eliminaron emuladores ni se borraron datos de Domestic.
- Lanzamiento mediante `monkey -p com.majyd.casa 1`: proceso activo con PID 10687.
- `logcat -b crash -v brief`: sin entradas.

## Verificaciones ejecutadas

- `./gradlew.bat clean :app:compileDebugKotlin :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :app:lintDebug :app:verifyStringEncoding`: correcto.
- `./gradlew.bat :app:connectedDebugAndroidTest`: correcto; 43 detectados, 41 ejecutados, 0 fallidos y 2 omitidos.
- `git diff --check`: correcto; solo se muestran avisos de conversion de finales de linea de Git para archivos Kotlin.
- Los avisos de compilacion son de APIs/deprecaciones existentes y no impiden el build.

## Pendientes externos

- `RealLocalWifiSyncE2eTest` y `RealLocalWifiSyncSeederTest` se omiten cuando no se proporciona peer/token/servidor E2E. No se declaran como verificados.
- No se ha instalado el APK en un telefono fisico.
- No se ha realizado una prueba visual manual de cada pantalla; la validacion visual automatica no sustituye esa comprobacion.

No se ha hecho commit ni push.
