# Informe VIA13-R2 — Información y reservas de Viajes

## Estado

**PARCIAL.** Se amplió el modelo de servicio con detalles estructurados y se implementaron una pantalla de información, formularios adaptados por tipo, fichas y un resumen de importes. No se cubren todos los criterios integrales de la especificación: la acción de crear actividad vinculada (incluidos check-in/check-out), navegación a actividades vinculadas y pruebas completas de adjuntos/sincronización entre instalaciones siguen pendientes. No se declara la funcionalidad completa ni la sincronización de archivos como conseguida.

## Implementado

- La pantalla Información presenta cabecera de Viajes, destino/fechas, categorías no vacías, alta, edición, eliminación confirmada y ficha por servicio.
- Los tipos persistidos existentes se conservan; su clasificación visual se agrupa en Transporte, Alojamiento, Restauración, Actividades y entradas y Otra información.
- El formulario de pantalla completa condiciona los campos al tipo, incorpora ubicación y selector cartográfico existente, participantes, enlaces y datos económicos. Los campos específicos se conservan en `TripServiceItem.details` en vez de dispersarse en campos genéricos.
- La ficha prioriza horario, fecha, referencia, ubicación, contacto y adjuntos disponibles; copiar localizador y abrir marcador/correo/mapas/enlaces requieren una acción del usuario.
- Costes se almacenan en unidades menores enteras, se agrupan por moneda y categoría, diferencian falta de coste registrado y no aplican conversión de divisas.
- `detailsJson` se incorporó a `TripServiceEntity`, su proyección DAO, repositorio y payload de sincronización ordinaria. Payloads antiguos obtienen `{}` por defecto. Se añadió migración no destructiva Room 55→56 y prueba de migración.
- Los adjuntos continúan usando almacenamiento local existente; la interfaz distingue archivo local, pendiente y dañado. ARC03 sigue parcial: no se afirma que el contenido binario sincronice correctamente.
- Los componentes de hora se comparten con VIA12-R4.

## Persistencia y compatibilidad

- Versión Room: 56; migración 55→56 añade `detailsJson` con valor por defecto `{}`.
- La prueba `CasaMigrationTest` verifica conservar campos de servicio y valor por defecto. Hay pruebas de round-trip del nuevo campo en repositorio/sync applier.
- No se modificaron identificadores de tipos ni se reiniciaron tablas.

## Límites y defectos pendientes

1. No existe aún vínculo persistido desde una actividad a un servicio. Las relaciones actuales son `relatedActivityIds` en el servicio y pueden asignarse desde su editor, pero no se implementó «Añadir al itinerario» con datos precargados, acciones independientes de check-in/check-out, deduplicación equivalente ni navegación a la actividad.
2. No se verifica extremo a extremo adjuntar varios archivos distintos, persistirlos tras cierre/arranque y abrirlos; los archivos permanecen sujetos a la infraestructura ARC03 parcial.
3. La migración 55→56 aún requiere ejecución en la suite instrumentada para confirmar la base real.
4. No se ha realizado inspección visual manual de los formularios y fichas.
5. El catálogo de campos específicos aún no acredita cobertura exhaustiva de cada subtipo enumerado en la especificación; no asumir que cada dato de aeropuertos, terminales, vehículos, pólizas o alojamientos está completo.
6. El resumen económico implementado separa monedas, pero deben comprobarse explícitamente pagos parciales, importe total desconocido con pago conocido y el desglose de estados incompletos.

## Verificaciones pendientes/en curso

- `:app:compileDebugKotlin`: pasó tras corregir imports UI/Compose y usar `rememberSaveable(stateSaver=...)`. La primera compilación tardó ~42 minutos y la posterior ~10 minutos por KAPT/Kotlin bajo presión de memoria.
- `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:verifyIconography`, `:app:verifyStringEncoding`, `:app:compileDebugAndroidTestKotlin` y `:app:assembleDebug`: pasaron.
- Prueba instrumentada de edición/persistencia de horas pasó en `Medium_Phone_API_36.0` / Android 16.
- La suite instrumentada completa ejecutó 142 tests: 7 E2E de red omitidos por las condiciones de QA; 2 fallos UI. `VisualAuditTest.illustratedRoutes` no encontró «Nuevo viaje» en la ejecución combinada y pasó aislada. `planningTripDetailShowsRealProgressAndNavigatesToExistingSections` encontró dos nodos «Volver»; se diferenció la descripción del regreso desde Información y la repetición aislada pasó.
- En consecuencia, tests instrumentados de migración Room, repositorio y sync applier incluidos en la suite pasaron; la suite global no se considera verde por la incidencia intermitente de VisualAudit.
- El APK debug se instaló en `emulator-5554` y arrancó el proceso `com.majyd.casa`. Android dejó el controlador de permisos sobre la app durante el chequeo; no se declara inspección visual manual.
- Persistencia/consulta offline de adjunto y sincronización binaria entre dos instalaciones: no demostradas.

## Archivos principales

- Modelo/Room/sync: `TripModels.kt`, `TripEntities.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, `TripDao.kt`, `RoomTripRepository.kt`, `TripSyncPayload.kt`, `TripSyncApplier.kt`.
- UI: `TripDetailScreen.kt`, `TripsScreen.kt`, `ActivityEditorScreen.kt`, `TripTimeInput.kt`.
- Pruebas: `CasaMigrationTest.kt`, `RoomTripPreparationIntegrityTest.kt`, `TripSyncApplierTest.kt`, `TripsDashboardUiTest.kt`, `ActivityEditorRulesTest.kt`.

## Calidad aplicable

Relevantes: `F03` (acción/persistencia observable), `F18` (validación), `F20` (guardado duplicado), `A20` (dinero/fecha), `D04`/`D11` (migración y tombstones), `D16` (estado de sincronización real), `T05` (resultado y persistencia observable). Aplican además las normas permanentes de `AGENTS.md`.
