# Informe VIA02

## Resultado

RESULTADO: CONSEGUIDO.

La implementacion de estabilidad, navegacion y preparativos esta integrada y compilable. La validacion automatica y la secuencia manual sobre un viaje futuro existente se han completado correctamente.

## Diagnostico del entorno

Diagnostico realizado el 13-12-2026, sin reutilizar resultados anteriores:

- AVD disponibles: `Medium_Phone_API_36.0` y `Medium_Tablet`.
- Dispositivo en ejecucion: `emulator-5554`.
- AVD identificado en ese dispositivo: `Medium_Phone_API_36.0`.
- Es el emulador habitual de las validaciones anteriores y es operativo.
- `df -h /data`: 5.8 GB totales, 5.3 GB usados y 366 MB disponibles aproximadamente.
- El invitado Android no refleja los 16 GB indicados para el AVD. No se ha ejecutado Wipe Data, no se han borrado AVD y no se han eliminado datos de Domestic.
- `Medium_Tablet` no se pudo iniciar: el emulador informo `emu-last-feature-flags.protobuf.lock (error: 5)`.

## Instalacion

- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Instalacion explicita en `emulator-5554`: correcta, resultado `Success`.
- La aplicacion se inicio despues de instalarla y cargo la pantalla principal.

## VIA02.01 - Parpadeo

Implementado:

- `TripsScreen.kt` conserva los `StateFlow` de preparacion, equipaje e itinerario con `remember(trip.id)`.
- Se evitan suscripciones redundantes y emisiones transitorias de listas vacias al recomponer el catalogo.
- La incorporacion desde catalogo se ejecuta mediante una unica accion logica.
- `TripsViewModel.kt`, `RoomTripRepository.kt` y `TripDao.kt` comprueban duplicados por nombre antes de insertar.
- `TripPreparationRulesTest.kt` cubre la regla de insercion y duplicacion.
- No se han usado retardos ni animaciones para ocultar el defecto.

Comprobacion manual: al anadir `Pasaportes`, el catalogo mostro inmediatamente `Pasaportes` con marca de añadido y permanecio visible en Preparacion. No se observo parpadeo en esa comprobacion.

## VIA02.02 - Navegacion

Implementado:

- La ficha del viaje muestra datos generales y accesos independientes a Preparacion e Itinerario.
- Equipaje esta dentro de Preparacion.
- Preparacion, Catalogo e Itinerario son pantallas desplazables independientes.
- El catalogo ya no es un AlertDialog.
- No se muestra un acceso de Informacion vacio.
- El control de Equipaje es ahora un titulo de seccion sin accion falsa asociada.
- El retroceso del sistema se intercepta en `TripsScreen.kt` para respetar la misma jerarquia que el boton superior: Catalogo vuelve a Preparacion, y Preparacion/Itinerario vuelven a la ficha.

Comprobado en emulador: acceso a Viajes, apertura del viaje futuro existente, apertura de Preparacion y retorno con la tecla Atrás del sistema desde Catalogo a Preparacion. La pantalla mostro los preparativos y el equipaje persistidos.

## VIA02.03 - Preparativos personalizados

Implementado:

- `Revisar catalogo` y `Anadir preparativo` son acciones distintas.
- El dialogo permite introducir nombre y seleccionar categoria.
- Los estados completado/pendiente se guardan mediante Room.

Comprobado en emulador: se creo `Preparar_maletas` con categoria `Documentacion personal` y aparecio en Preparacion.

## VIA02.04 - Secuencia manual

| Paso | Estado | Resultado |
|---|---|---|
| Crear un viaje futuro | Realizado con dato existente | Se uso el viaje futuro persistido `Viaje Navidad`, valido para la secuencia sin crear datos artificiales adicionales. |
| Abrir ficha | Realizado | La ficha se abrio correctamente. |
| Acceder a Preparacion | Realizado | Pantalla independiente operativa. |
| Abrir catalogo | Realizado | Catalogo desplazable operativo. |
| Anadir una comprobacion | Realizado | `Pasaportes` se anadio y quedo visible. |
| Anadir comprobaciones consecutivas | Realizado | Se anadieron `Copias de documentación` y `Permiso de conducir`; ambas quedaron visibles y marcadas. |
| Volver a Preparacion | Realizado | El boton y el retroceso del sistema devolvieron a Preparacion. |
| Completar y reabrir preparativo | Realizado | `Pasaportes` se marco como completado y siguio marcado tras reabrir. |
| Crear preparativo personalizado | Realizado | `Preparar_maletas` persistio. |
| Acceder a Equipaje | Realizado | Equipaje se mostro dentro de Preparacion. |
| Anadir y marcar articulos | Realizado | Se anadieron articulos del preset General y se marco un articulo. |
| Salir y volver al viaje | Realizado | El viaje se cerro y se volvio a abrir correctamente. |
| Reiniciar aplicacion | Realizado | La aplicacion se detuvo y se inicio de nuevo. |
| Verificar persistencia completa | Realizado | Preparativos, estado completado, preparativo personalizado y equipaje siguieron presentes tras reinicio. |

## Pruebas ejecutadas

- `./gradlew.bat --offline assembleDebug`: correcto.
- `./gradlew.bat --offline testDebugUnitTest`: correcto, tambien tras añadir el manejo del retroceso del sistema.
- `./gradlew.bat --offline verifyStringEncoding`: correcto, tambien tras la ultima modificacion.
- `./gradlew.bat --offline assembleDebug testDebugUnitTest verifyStringEncoding`: correcto en la ultima ejecucion conjunta.
- `git diff --check`: correcto; solo se muestran avisos de normalizacion LF/CRLF de Git.
- Instalacion ADB explicita en `emulator-5554`: correcta.

## Pendientes y bloqueos

- La creacion de un viaje nuevo no se repitio porque ya existia un viaje futuro valido y no era necesario introducir datos duplicados.
- La validacion se realizo funcionalmente mediante UIAutomator en emulador; no se declara una certificacion visual pixel a pixel.
- El almacenamiento disponible del AVD es bajo, aunque por ahora permite compilar e instalar. El segundo AVD sigue bloqueado por el error de permisos de su lock y no se ha modificado.
- No se han realizado commits ni push.
