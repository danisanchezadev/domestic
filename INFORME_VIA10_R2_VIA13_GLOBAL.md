# Informe global — VIA10-R3, VIA11-R1, VIA12-R1, VIA13-R1, ARC01 y VIA07-R5

Actualizado: 2026-12-20. Referencia base del prompt: `487d5e3fc22a6f6475e3f2aae7b202116f785e34`. No se hizo commit ni push. Se preservaron cambios locales preexistentes.

## Estado por fase

| Fase | Implementación | Validación | Sincronización/limitación |
|---|---|---|---|
| VIA10-R3 Preparación | Parcialmente conseguida: edición versionada, histórico de responsable, próximo pendiente y navegación están en el código | Falta recorrido visual y prueba independiente de convergencia | Las asignaciones históricas requieren validación con dos repositorios |
| VIA11-R1 Equipaje | Parcialmente conseguida: identidad canónica/idempotencia y protección de ediciones | Hay test de catálogo; faltan secuencias concurrentes y recorrido visual | Falta demostrar convergencia de categorías y reconciliación con Preparación entre dos bases |
| VIA12-R1 Itinerario | Parcialmente conseguida: editor a pantalla completa, versión CAS, fecha/tipo/notas/ubicación y horarios | Compilación instrumentada y suite por completar; faltan casos específicos y visuales | Actividades y operaciones usan el sincronizador existente; faltan escenarios de recepción fuera de orden |
| VIA13-R1 Servicios | Parcialmente conseguida: CRUD y validación compartida; ruta `trip_service` añadida al motor | Regresiones instrumentadas/unitarias añadidas; resultado actual pendiente de la segunda ejecución Gradle | Operaciones de servicio son JSON; documentos no se sincronizan |
| ARC01 Archivos | Parcial: importación/almacenamiento privado local PDF e imagen, hash, límite y FileProvider | Falta test de almacenamiento y pruebas reales de interrupción/corrupción | No existe protocolo de binarios/negociación/reanudación; transferencia de archivos no conseguida |
| VIA07-R5 Carátulas | No implementada | No validada | Columna histórica `coverImageBase64` se conserva, pero no se expone ni se sincroniza |

## Cambios consolidados de esta continuación
- El motor de sincronización ahora enruta `trip_service` a `TripSyncApplier`; antes la operación se encolaba, pero quedaba sin consumidor en el switch principal.
- Las reglas estructurales comunes de servicio se centralizaron para guardado y recepción remota (moneda ISO, fechas/horas, importes, enlaces HTTP(S)).
- Las bajas de servicio/viaje retiran también metadatos de documentos locales y limpian los archivos; al borrar viaje se generan tombstones de servicios.
- El test de repositorio se adaptó al almacén de adjuntos y a la proyección DAO con conteo documental; se añadieron pruebas de moneda inválida y tombstone en cascada.
- Se crearon informes individuales por fase. Se mantiene la limitación explícita de que adjuntos y carátulas no se transfieren.

## Verificaciones ejecutadas en esta campaña
- Primera ejecución: `:app:compileDebugKotlin` pasó; `verifyIconography` y `verifyStringEncoding` pasaron. `:app:compileDebugAndroidTestKotlin` falló por test desactualizado (constructor de repositorio y tipo de proyección), corregido después.
- Segunda ejecución: lanzada para recompilar test instrumentado, correr `testDebugUnitTest` y repetir verificaciones; resultado aún pendiente de recoger.
- Un emulador Android aparece conectado como `emulator-5554`; el listado de AVD configurados está vacío. Aún no se instaló APK ni se revisó visualmente en esta continuación.

## Cierre
La consolidación global NO está conseguida. Permanecen fases parciales y el trabajo de VIA07-R5 sin implementar. La causa para no afirmar sincronización de archivos es técnica y comprobable: el transporte actual procesa operaciones JSON cifradas y no tiene canal binario. El desarrollo local independiente debe continuar antes de cerrar las seis fases.
