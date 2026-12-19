# Informe VIA10 — Preparación del viaje

## Resultado

**PARCIALMENTE CONSEGUIDO.** El alcance funcional de preparación, persistencia, sincronización y cobertura automatizada se implementó. La suite técnica final pasó. No se completa la validación visual solicitada de las pantallas de preparación/catálogo/formulario/próximo preparativo en el APK real: el emulador solo se inspeccionó hasta el asistente inicial de hogar. Tampoco se ejecutó sincronización E2E entre dos dispositivos por falta de un segundo peer; sí pasaron pruebas de integración con dos bases independientes.

Referencia base `ff05fcfba0c90e7b2430601849cf130634f73b2c`; el árbol ya contenía cambios locales de VIA09-R1 en `TripsScreen.kt`, `TripDetailScreen.kt`, `TripsDashboardUiTest.kt` e `INFORME_VIA09_R1.md`. Se conservaron y no se descartaron.

## Inspección inicial

- El catálogo actual tiene doce categorías y usa IDs derivados de nombres de categoría/comprobación. Reetiquetar las categorías cambiaría IDs si no se preservan expresamente.
- Room v48 ya almacena `description`, `dueDate`, `completed`, `catalogId`, `deleted`, `activeCatalogKey` y versión/autoría en `trip_preparation`; el modelo expuesto a UI descartaba `description` y `dueDate`.
- La eliminación lógica deja tombstone y desactiva `activeCatalogKey`; el registro conserva sus otros campos, por lo que la recuperación explícita puede reutilizar la misma identidad y emitir una versión superior.
- La sincronización existente incluye notas, vencimiento, estado, decisión, tombstone y metadatos de conflicto. No existe aún campo de responsable.
- Las acciones actuales de catálogo y tarea no son atómicas; los botones de catálogo realizan decisiones y creación en llamadas separadas.
- La ficha VIA09 todavía no muestra el próximo preparativo.

## Cambios realizados

- Catálogo reorganizado en las 12 categorías y jerarquía categoría/subcategoría/comprobación. Se mantienen los identificadores de los elementos del catálogo anterior mediante los nombres de categoría heredados; hay pruebas de unicidad y de IDs heredados.
- Inventario automatizado del diff de catálogo: 135/135 IDs anteriores conservados; 320 comprobaciones en el nuevo catálogo (incremento neto de 185). Conteo actual por categoría: Documentación personal 24; Salud y seguros 25; Transporte principal 36; Desplazamientos 26; Alojamiento 19; Actividades 19; Dinero y pagos 16; Tecnología 20; Equipaje 21; Hogar y gestión de la ausencia 56; Organización 21; Comprobaciones finales 37.
- Modelo de preparativos ampliado con responsable, vencimiento, notas y marcas de creación/actualización.
- Room avanza de v48 a v49 con una migración aditiva nullable para `assignedPersonId`; no borra ni transforma registros existentes.
- Decisiones individuales y conjuntas se ejecutan dentro de una transacción Room. Retirar/restablecer una decisión conserva la tarea como tombstone y al reactivar la recupera con versión incrementada.
- El payload de sincronización admite responsable y distingue el campo omitido por un cliente antiguo de una desasignación explícita. El dispositivo receptor valida que la persona pertenezca a los participantes del viaje.
- Preparación y catálogo incorporan cabecera temática, progreso independiente, conteos, tareas editables, responsables, fechas límite, notas, filtros, ordenación, agrupación, revisión jerárquica y operaciones conjuntas confirmables.
- La ficha de viaje ofrece el próximo vencimiento para viajes en planificación/próximos y permite navegar al formulario de edición de esa tarea concreta.
- Equipaje conserva la vinculación especial: vacío o parcialmente preparado queda pendiente; con elementos y todos preparados se completa, solo cuando la comprobación sigue marcada necesaria.
- Se ampliaron pruebas unitarias de vencimiento/orden/IDs, pruebas instrumentadas de migración v48->v49 y de compatibilidad de asignaciones en sincronización.

## Validación final

- `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:verifyIconography`, `:app:verifyStringEncoding` y `:app:lintDebug`: **BUILD SUCCESSFUL** en una ejecución conjunta. APK generado en `app/build/outputs/apk/debug/app-debug.apk`.
- Unit tests: 95 pruebas, cero fallos/errores; incluye reglas de vencimiento/orden, conservación de IDs del catálogo y unicidad.
- `:app:compileDebugAndroidTestKotlin`: correcto tras actualizar el fake de `TripRepository` a la nueva firma.
- `:app:connectedDebugAndroidTest`: suite completa correcta, cero fallos. El resultado XML registra 76 pruebas ejecutadas y 2 omitidas (78 contabilizadas). Entre las ejecutadas están la migración 48→49, compatibilidad de payload antiguo/desasignación explícita, rechazo de responsables ajenos al viaje y convergencia de dos bases independientes con operaciones fuera de orden.
- `git diff --check`: correcto. Git advierte conversión de LF a CRLF para varios archivos Kotlin; no reporta errores de whitespace.
- Catálogo: comparación automatizada contra HEAD conservó 135/135 IDs previos y comprobó 320 IDs actuales únicos.

## Emulador y evidencias

- Dispositivo: `emulator-5554` (AVD Medium Phone API 36.0); `/data`: 16 GB total, aproximadamente 14 GB disponibles durante la inspección.
- APK debug instalada y `MainActivity` lanzada sin cierre de la app. Se observó el asistente de primera configuración (Crear un hogar); no se completó el onboarding ni se crearon datos persistentes de prueba.
- Capturas reales disponibles: `qa/via10/home.png` (opciones iniciales) y `qa/via10/setup.png` (formulario inicial de hogar). No son evidencias visuales de las pantallas nuevas de VIA10.
- No se declara verificación visual de Preparación, catálogo expandido, formulario, filtros ni ficha del viaje en el APK instalado.
- Los dos escenarios de sincronización local Wi-Fi real se omitieron en la suite instrumentada por necesitar un segundo peer/dispositivo. No se simularon como superados. La convergencia está verificada únicamente mediante dos bases Room independientes en prueba instrumentada.
- Durante la inspección el emulador mostró inestabilidad del launcher/teclado de Android. La app siguió en primer plano en el asistente de configuración; no se atribuye ese comportamiento a un fallo reproducido de Domestic.

## Archivos

Implementación VIA10: `TripCatalog.kt`, `TripModels.kt`, `TripEntities.kt`, `CasaDatabase.kt`, `DatabaseMigrations.kt`, `TripRepository.kt`, `RoomTripRepository.kt`, `TripSyncPayload.kt`, `TripSyncApplier.kt`, `TripsViewModel.kt`, `TripsScreen.kt` y `TripDetailScreen.kt`.

Pruebas: `TripPreparationRulesTest.kt`, `CasaMigrationTest.kt`, `TripSyncApplierTest.kt` y `TripsDashboardUiTest.kt`. Se conserva también el trabajo previo de VIA09-R1 en `TripsScreen.kt`, `TripDetailScreen.kt`, `TripsDashboardUiTest.kt` e `INFORME_VIA09_R1.md`.

## Limitaciones y siguientes comprobaciones

- La inspección visual real de las pantallas VIA10 y el recorrido funcional manual en APK quedan pendientes; la evidencia disponible no permite afirmar aceptación visual completa.
- La prueba E2E Wi-Fi con dos dispositivos queda pendiente por ausencia de un segundo peer. No bloqueó ni sustituyó las pruebas independientes de integración Room.
- No se hizo commit ni push.
