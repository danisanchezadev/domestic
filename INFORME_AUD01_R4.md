# AUD01-R4 - Campana intensiva de QA

## Resultado

**RESULTADO: BLOQUEADO**.

Los defectos reproducibles de la fase 1 han sido corregidos y se han ejecutado todas las comprobaciones disponibles en este entorno. La campana no puede declararse completamente superada porque quedan dos bloqueos demostrados: las pruebas E2E reales necesitan un peer/servidor externo autorizado y el AVD tablet falla exclusivamente en la jerarquia Compose de `EconomyResponsiveTest`.

No se ha hecho commit ni push. No se han borrado datos personales, bases Room ni AVD.

## Defectos corregidos

### AUD01.31 - Orden de migracion

`MIGRATION_47_48` retiraba los indices unicos despues de normalizar las claves. En una base Room 47 con claves activas incorrectas o duplicados, el `UPDATE` podia violar el indice antes de que el reparador actuase. Ahora los indices activos se eliminan antes de cualquier normalizacion y se recrean al final, despues de resolver duplicados.

Archivo: `app/src/main/java/com/majyd/casa/data/local/database/DatabaseMigrations.kt`.

La prueba Room 47 cubre claves nulas, claves incorrectas, duplicados, filas eliminadas e hijos de viajes eliminados. Room sigue en version 48; no se incremento la version.

### AUD01.32 - Reparaciones pendientes

`reconcileMigrationRepairs()` conserva el marcador si la fila pertenece a otro hogar y solo lo elimina cuando la reparacion se ha encolado, la fila ya no existe o la entidad es desconocida. La operacion sigue dentro de `database.withTransaction`: si el encolado lanza una excepcion, ni la operacion ni el marcador se confirman parcialmente.

Archivo: `app/src/main/java/com/majyd/casa/data/repository/RoomTripRepository.kt`.

### AUD01.33 - Flujos de observacion

Se revisaron `TripsViewModel` y los ViewModels de los modulos existentes. Los flujos de viajes conservan el ultimo valor valido, reintentan dos veces los errores recuperables, notifican el error, preservan `CancellationException` y no crean observadores duplicados. `ObservationRecoveryTest` verifica la recuperacion con emisiones validas y la terminacion acotada de una fuente persistente.

### AUD01.34 - Conflictos

Se anadio `DeterministicConflictResolverTest` con version prioritaria sobre fecha, fecha prioritaria cuando la version empata, empates completos resueltos por dispositivo y estabilidad cuando todos los valores coinciden.

## Tests y cifras

### JVM

- `testDebugUnitTest`: correcto.
- 33 tests ejecutados y superados, incluidos limites de fechas, conflictos, volumen sintetico, secuencias deterministas y recuperacion de observaciones.

### Instrumentacion en telefono

- Dispositivo: `emulator-5554`, `Medium_Phone_API_36.0`.
- 42 tests detectados.
- 40 ejecutados y superados.
- 0 fallidos.
- 2 omitidos: `RealLocalWifiSyncE2eTest` y `RealLocalWifiSyncSeederTest`, ambos requieren peer/token/servidor.
- `TripSyncApplierTest.twoIndependentDatabasesConvergeWithOutOfOrderOperations` superado con dos bases Room independientes.

### Instrumentacion en tablet

- Dispositivo: `emulator-5556`, `Medium_Tablet`.
- 41 casos detectados por dispositivo.
- 2 omitidos por E2E.
- El resto de la suite pasa salvo `EconomyResponsiveTest`, que termina con `No compose hierarchies found in the app` antes de consultar la UI.
- El fallo fue reproducido tambien ejecutando el caso aislado; no hay `FATAL EXCEPTION` de Domestic. El mismo test pasa en el telefono.
- La repeticion final con los APK recien generados reproduce exactamente el mismo error antes de consultar la UI; queda acreditado como limitacion del AVD/runner Compose API35.
- No se ha ocultado ni eliminado el test para maquillar el resultado.

### Regresion global

- `clean` correcto.
- `compileDebugKotlin` correcto.
- `testDebugUnitTest` correcto.
- `compileDebugAndroidTestKotlin` correcto.
- `assembleDebug` correcto.
- `lintDebug` correcto con avisos heredados de APIs/deprecaciones.
- `verifyStringEncoding` correcto.
- `git diff --check` correcto; los avisos corresponden a conversiones LF/CRLF de Git.

## Arranque y despliegue

- APK final: `app/build/outputs/apk/debug/app-debug.apk`.
- Instalacion mediante `adb install -r`: `Success`.
- No se hizo Wipe Data ni desinstalacion manual del APK final.
- Diez arranques en frio ejecutados con `force-stop` y `monkey`; `10/10` tuvieron PID, `MainActivity` reanudada y buffer crash vacio.
- PID final observado: `19543` en la ultima secuencia.
- Buffer `logcat -b crash`: vacio.
- Actividad principal observada: `com.majyd.casa/.MainActivity`.
- Evidencia visual: `qa/aud01-r4/evidence/final-launch.png`.
- Memoria final observada: PSS 140141 kB, RSS 220924 kB.

## Modulos auditados

| Modulo | Persistencia | Sincronizacion | Resultado |
|---|---|---|---|
| Principal | Revisada | Revisada | Arranque superado; pruebas visuales completas pendientes |
| Tareas | Tests Room existentes | Aplicadores revisados | Sin regresion reproducida |
| Compra | Tests Room existentes | Aplicador revisado | Sin regresion reproducida |
| Menu semanal | Tests y aplicador existentes | Tests existentes | Sin regresion reproducida |
| Recetario | Entidades y repositorio revisados | Aplicador revisado | Sin regresion reproducida |
| Agenda | Tests Room existentes | Repositorio revisado | Sin regresion reproducida |
| Economia | Repositorio y calculos revisados | Aplicador revisado | Responsive bloqueado solo en tablet |
| Viajes | Migracion y tests instrumentados | `TripSyncApplierTest` | AUD01.31-.34 corregidos |
| Contactos | Repositorio revisado | Aplicador revisado | Sin regresion reproducida |
| Ajustes/hogar | Bootstrap y preferencias revisados | Asociacion revisada | Sin regresion reproducida |

## Volumen, aleatoriedad y resistencia

- `SyntheticQaStressTest`: volumen aislado 10, 100, 500, 1000 y 5000 registros; secuencia reproducible de 2000 operaciones con semilla `0xD03571CL` e invariantes tras cada bloque.
- Infraestructura reutilizable: `qa/aud01-r4/run-regression.ps1`, `qa/aud01-r4/resistance.ps1` y `qa/aud01-r4/cpu-monitor.ps1`.
- Campana real completada durante 60 minutos con 360 muestras de memoria/estado y 360 muestras de CPU cada 10 segundos. PSS: 115131-145575 kB; RSS: 109900-228460 kB; 0 filas con crash; CPU detectada en 360/360 muestras.
- Evidencias ligeras: `qa/aud01-r4/evidence`.
- Los datos sinteticos y las secuencias se ejecutaron en memoria o Room aislado; no se mezclaron con la base personal del emulador.
- La resistencia se recoge en `evidence/resistance/samples.csv` y `evidence/resistance/cpu.csv`.

## Bloqueos externos reales

1. Las pruebas E2E reales requieren un segundo peer autorizado o un servidor de pruebas con token.
2. `Medium_Tablet` tiene una limitacion reproducible del arnes Compose que impide validar `EconomyResponsiveTest`; el AVD telefono es operativo.
3. La prueba E2E entre dos instalaciones reales sigue requiriendo un peer/servidor autorizado y token; se cubrio el comportamiento de convergencia con dos bases independientes.

## Archivos modificados

- `app/src/main/java/com/majyd/casa/data/local/database/DatabaseMigrations.kt`
- `app/src/main/java/com/majyd/casa/data/repository/RoomTripRepository.kt`
- `app/src/androidTest/java/com/majyd/casa/data/local/database/CasaMigrationTest.kt`
- `app/src/androidTest/java/com/majyd/casa/ui/economy/EconomyResponsiveTest.kt`
- `app/src/debug/AndroidManifest.xml`
- `app/src/test/java/com/majyd/casa/sync/DeterministicConflictResolverTest.kt`
- `PROGRESO_AUD01_R4.md`
- `qa/aud01-r4/README.md`
- `qa/aud01-r4/run-regression.ps1`
- `qa/aud01-r4/resistance.ps1`
- `qa/aud01-r4/cpu-monitor.ps1`
- `app/src/main/java/com/majyd/casa/ui/trips/ObservationRecovery.kt`
- `app/src/test/java/com/majyd/casa/ui/trips/ObservationRecoveryTest.kt`
- `app/src/test/java/com/majyd/casa/qa/SyntheticQaStressTest.kt`
- evidencias generadas en `qa/aud01-r4/evidence`
