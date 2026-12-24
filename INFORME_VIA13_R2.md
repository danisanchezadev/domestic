# Informe VIA13-R2 — Información y reservas de Viajes

## Estado

**PARCIAL.** Se amplió el modelo de servicio con detalles estructurados y se implementaron pantalla de información, formularios adaptados por tipo, fichas, resumen de importes y vínculo de actividad con servicios. No se declara completa la sincronización binaria de adjuntos entre instalaciones (ARC03 sigue parcial), ni están demostrados todos los recorridos de adjuntos, compatibilidad/visualización manual y estados económicos descritos debajo.

## Implementado

- La pantalla Información presenta cabecera de Viajes, destino/fechas, categorías no vacías, alta, edición, eliminación confirmada y ficha por servicio.
- Los tipos persistidos existentes se conservan; su clasificación visual se agrupa en Transporte, Alojamiento, Restauración, Actividades y entradas y Otra información.
- El formulario de pantalla completa condiciona los campos al tipo, incorpora ubicación y selector cartográfico existente, participantes, enlaces y datos económicos. Los campos específicos se conservan en `TripServiceItem.details` en vez de dispersarse en campos genéricos.
- La ficha prioriza horario, fecha, referencia, ubicación, contacto y adjuntos disponibles; copiar localizador y abrir marcador/correo/mapas/enlaces requieren una acción del usuario.
- Costes se almacenan en unidades menores enteras, se agrupan por moneda y categoría, diferencian falta de coste registrado y no aplican conversión de divisas.
- `detailsJson` se incorporó a `TripServiceEntity`, su proyección DAO, repositorio y payload de sincronización ordinaria. Payloads antiguos obtienen `{}` por defecto. Se añadió migración no destructiva Room 55→56 y prueba de migración.
- Los adjuntos continúan usando almacenamiento local existente; la interfaz distingue archivo local, pendiente y dañado. ARC03 sigue parcial: no se afirma que el contenido binario sincronice correctamente.
- Los componentes de hora se comparten con VIA12-R4.
- Desde la ficha del servicio se puede crear una actividad precargada para el itinerario. Vuelos/transporte/actividades llevan tipo, fecha, horarios, ubicación y notas del servicio cuando existen; los alojamientos ofrecen acciones diferenciadas de check-in y check-out. Si ya hay check-in/check-out vinculado, la acción abre la actividad existente en lugar de crear otro igual.
- La actividad abre el día correspondiente y su guardado enlaza el ID al servicio en la misma transacción Room. La actualización incrementa versión del servicio y se encola por el mecanismo ordinario existente. Al eliminar una actividad, se retiran sus referencias de los servicios activos y se encolan sus actualizaciones. No se añadió columna ni migración para la relación.
- Las actividades relacionadas se pueden abrir desde la ficha del servicio directamente en el itinerario.

## Persistencia y compatibilidad

- Versión Room: 56; migración 55→56 añade `detailsJson` con valor por defecto `{}`.
- La prueba `CasaMigrationTest` verifica conservar campos de servicio y valor por defecto. Hay pruebas de round-trip del nuevo campo en repositorio/sync applier.
- No se modificaron identificadores de tipos ni se reiniciaron tablas.

## Límites y defectos pendientes

1. El enlace se persiste del lado del servicio (`relatedActivityIds`), coherente con el modelo/sync existentes; no hay una propiedad inversa dedicada en la actividad. El guardado del nuevo vínculo y sus operaciones son transaccionales localmente. La convergencia entre instalaciones sigue dependiendo del motor ordinario; no se volvió a probar red ni sincronización en esta continuación.
2. No se verifica extremo a extremo adjuntar varios archivos distintos, persistirlos tras cierre/arranque y abrirlos; los archivos permanecen sujetos a ARC03 parcial.
3. La migración 55→56 fue incluida en la suite instrumentada anterior del informe, pero no se repitió en esta continuación.
4. No se hizo inspección visual manual en este turno; el emulador se usó para las pruebas instrumentadas, no para certificar visualmente cada estado.
5. El catálogo de campos específicos no acredita cobertura exhaustiva de cada subtipo enumerado; no asumir que cada dato de aeropuertos, terminales, vehículos, pólizas o alojamientos está completo.
6. El resumen económico separa monedas; siguen pendientes comprobaciones explícitas de pagos parciales, importe total desconocido con pago conocido y desglose de estados incompletos.

## Verificaciones pendientes/en curso

- `:app:compileDebugKotlin`: pasó tras corregir imports UI/Compose y usar `rememberSaveable(stateSaver=...)`. La primera compilación tardó ~42 minutos y la posterior ~10 minutos por KAPT/Kotlin bajo presión de memoria.
- `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:verifyIconography`, `:app:verifyStringEncoding`, `:app:compileDebugAndroidTestKotlin` y `:app:assembleDebug`: pasaron.
- Prueba instrumentada de edición/persistencia de horas pasó en `Medium_Phone_API_36.0` / Android 16.
- La suite instrumentada completa ejecutó 142 tests: 7 E2E de red omitidos por las condiciones de QA; 2 fallos UI. `VisualAuditTest.illustratedRoutes` no encontró «Nuevo viaje» en la ejecución combinada y pasó aislada. `planningTripDetailShowsRealProgressAndNavigatesToExistingSections` encontró dos nodos «Volver»; se diferenció la descripción del regreso desde Información y la repetición aislada pasó.
- En consecuencia, tests instrumentados de migración Room, repositorio y sync applier incluidos en la suite pasaron; la suite global no se considera verde por la incidencia intermitente de VisualAudit.
- Continuación de integración: `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin` pasó. La prueba `RoomTripPreparationIntegrityTest` aislada ejecutó 14 tests en Medium Phone API 36 / Android 16, incluido `savingAndDeletingAServiceActivityUpdatesTheSyncedRelationshipAtomically`, todos pasaron. Esta comprobación cubre persistencia local/operaciones en Room; no prueba transferencia real entre dispositivos.
- El APK debug se instaló en `emulator-5554` y arrancó el proceso `com.majyd.casa`. Android dejó el controlador de permisos sobre la app durante el chequeo; no se declara inspección visual manual.
- Persistencia/consulta offline de adjunto y sincronización binaria entre dos instalaciones: no demostradas.

## Archivos principales

- Modelo/Room/sync: `TripModels.kt`, `TripEntities.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, `TripDao.kt`, `RoomTripRepository.kt`, `TripSyncPayload.kt`, `TripSyncApplier.kt`.
- UI: `TripDetailScreen.kt`, `TripsScreen.kt`, `ActivityEditorScreen.kt`, `TripTimeInput.kt`.
- Pruebas: `CasaMigrationTest.kt`, `RoomTripPreparationIntegrityTest.kt`, `TripSyncApplierTest.kt`, `TripsDashboardUiTest.kt`, `ActivityEditorRulesTest.kt`.

## Calidad aplicable

Relevantes: `F03` (acción/persistencia observable), `F18` (validación), `F20` (guardado duplicado), `A20` (dinero/fecha), `D04`/`D11` (migración y tombstones), `D16` (estado de sincronización real), `T05` (resultado y persistencia observable). Aplican además las normas permanentes de `AGENTS.md`.
