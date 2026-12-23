# Informe global — VIA10-R3, VIA11-R1, VIA12-R1, VIA13-R1, ARC01 y VIA07-R5

Actualizado: 2026-12-20. Referencia base del prompt: `487d5e3fc22a6f6475e3f2aae7b202116f785e34`. No se hizo commit ni push. Se preservaron cambios locales preexistentes.

## Estado por fase

| Fase | Implementación | Validación | Sincronización/limitación |
|---|---|---|---|
| VIA10-R3 Preparación | Parcialmente conseguida: edición versionada, histórico de responsable, próximo pendiente y navegación están en el código | Falta recorrido visual y prueba independiente de convergencia | Las asignaciones históricas requieren validación con dos repositorios |
| VIA11-R1 Equipaje | Parcialmente conseguida: identidad canónica/idempotencia y protección de ediciones | Hay test de catálogo; faltan secuencias concurrentes y recorrido visual | Falta demostrar convergencia de categorías y reconciliación con Preparación entre dos bases |
| VIA12-R1 Itinerario | Parcialmente conseguida: editor a pantalla completa, versión CAS, fecha/tipo/notas/ubicación y horarios | Compilación instrumentada y suite por completar; faltan casos específicos y visuales | Actividades y operaciones usan el sincronizador existente; faltan escenarios de recepción fuera de orden |
| VIA13-R1 Servicios | Parcialmente conseguida: CRUD y validación compartida; ruta `trip_service` añadida al motor | Regresiones instrumentadas/unitarias añadidas; resultado actual pendiente de la segunda ejecución Gradle | Operaciones de servicio son JSON; documentos no se sincronizan |
| ARC01/ARC02 Archivos | Parcial: almacén privado reutilizable, validación de contenido, hash y limpieza pendiente. Base Room v52 aditiva | 103 tests unitarios pasan y APK instrumentado compila; tests de migración/almacén no se ejecutan sin AVD operativo | No existe protocolo de binarios; backups existentes no incluyen los bytes |
| VIA07-R5 Carátulas | Implementación local de alta/edición/ajuste/listado/ficha y preferencias | Compilación y tests unitarios pasan; revisión visual real y flujos instrumentados no realizados | Carátulas locales, no se sincronizan; ARC03 sigue fuera de alcance |

## Cambios consolidados de esta continuación
- El motor de sincronización ahora enruta `trip_service` a `TripSyncApplier`; antes la operación se encolaba, pero quedaba sin consumidor en el switch principal.
- Las reglas estructurales comunes de servicio se centralizaron para guardado y recepción remota (moneda ISO, fechas/horas, importes, enlaces HTTP(S)).
- Las bajas de servicio/viaje retiran también metadatos de documentos locales y limpian los archivos; al borrar viaje se generan tombstones de servicios.
- El test de repositorio se adaptó al almacén de adjuntos y a la proyección DAO con conteo documental; se añadieron pruebas de moneda inválida y tombstone en cascada.
- Se crearon informes individuales por fase. Se mantiene la limitación explícita de que adjuntos y carátulas no se transfieren.

## Verificaciones ejecutadas en esta campaña
- `assembleDebug`, `assembleDebugAndroidTest`, `verifyIconography`, `verifyStringEncoding` y `git diff --check` pasaron.
- `testDebugUnitTest`: 103 tests, 0 fallos, 0 errores y 0 omitidos. La compilación instrumentada pasó, pero `connectedDebugAndroidTest` devolvió `No connected devices!`.
- AVDs registrados: `Medium_Phone_API_36.0` y `Medium_Tablet`. Ambos intentos fallaron con `snapshot.lock.lock (error: 5)`; `adb devices -l` quedó vacío. No se modificaron locks ni datos. No se instaló el APK ni se revisó visualmente.

## Cierre
La consolidación global NO está conseguida. Permanecen fases parciales y la transferencia binaria no está implementada. VIA07-R5 ha comenzado a implementarse como función local independiente en la intervención ARC02 + VIA07-R5; no debe considerarse bloqueada por ARC03.

## Actualización ARC02 + VIA07-R5 (2026-12-21)

- Se inició la migración aditiva Room 51→52 para identidad local reutilizable, asociaciones de documentos y carátulas. `coverImageBase64` permanece conservado.
- Se añadió selección/ajuste/guardado local de carátulas, campos de encuadre, preferencias de visibilidad y preservación de la foto en actualizaciones remotas ordinarias. No se envían bytes ni rutas.
- Se reforzó importación/validación/hash y limpieza recuperable. Ver `INFORME_ARC02.md` y `INFORME_VIA07_R5.md` para límites y estado de pruebas.
- `assembleDebug`, `assembleDebugAndroidTest`, `verifyIconography`, `verifyStringEncoding` y `git diff --check` pasaron; 103 tests unitarios pasaron sin fallo.
- AVDs `Medium_Phone_API_36.0` y `Medium_Tablet` no arrancan por `snapshot.lock.lock (error: 5)`; ADB no lista dispositivos. No se alteraron locks ni datos. Tests instrumentados y revisión visual siguen pendientes por este bloqueo de entorno.
- La carátula no se transmite y los backups existentes no copian adjuntos privados. No se considera ARC02/VIA07-R5 cerrada por falta de prueba de runtime/visual, pero la falta de ARC03 no bloquea la implementación local.

## Corrección de estado de validación (2026-12-21)

El bloqueo de AVD anterior dejó de ser vigente: `Medium_Phone_API_36.0` se inició y conectó mediante ADB (API 36, `/data` 16 GB total/14 GB libre). La suite global posterior terminó 110 pruebas instrumentadas, 2 omitidas al requerir un peer E2E real y 0 fallos; además pasaron `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest`, `verifyIconography`, `verifyStringEncoding` y `lintDebug`. La APK se instaló y arrancó, sin fatal/ANR observado.

Esta evidencia actualiza únicamente ARC02/VIA07-R6; no cambia el estado independiente de las fases VIA10/VIA13 ni elimina la limitación existente de transferencia binaria. Los recorridos manuales de ciclo de vida de carátula y la inspección visual real de las capturas siguen pendientes; consultar `INFORME_ARC02_R1_VIA07_R6.md` para el desglose. La consolidación global continúa parcial.

## Actualización de cierre ARC02-R1/VIA07-R6 (2026-12-21)

El selector de fotografías quedó corregido y validado en AVD: tras elegir y recortar una imagen, se guardó en un viaje QA y persistió en la ficha tras relanzar la app. La suite final se repitió completa: 103 unit tests sin fallos y 111 instrumented tests, 2 E2E omitidos por requerir peer real y 0 fallos. Este resultado solo actualiza ARC02-R1/VIA07-R6; no cambia las fases globales VIA10/VIA13 ni habilita sincronización binaria de carátulas, que permanece fuera de alcance. Detalle en `INFORME_ARC02_R1_VIA07_R6.md`.

## ARC02-R2 + VIA07-R7 (2026-12-22)

ARC02-R2 + VIA07-R7: **CONSEGUIDO** en el alcance local. CAR06–CAR09 corregidos con regresiones; Photo Picker, quitar/guardar, nueva selección, reinicio, los tres grupos y visibilidad de carátula verificados en AVD. Editor inspeccionado en seis combinaciones. Un borrador no confirmado se descarta tras interrupción y tiene lease finita; la imagen persistida sobrevive. No cambia la limitación de sincronización binaria ni el estado de los demás módulos. Detalle: `INFORME_ARC02_R2_VIA07_R7.md`.
- ARC03 (2026-12-22): estado parcial; pairing real entre AVDs sigue fallando y faltan recorridos de aceptacion. Detalle en `INFORME_ARC03.md`.
