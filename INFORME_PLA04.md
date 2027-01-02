# INFORME_PLA04 — Integración funcional de Planes con Agenda

## Resultado

Integración funcional implementada mediante una proyección reactiva, sin tabla ni evento duplicado. La compilación debug, las pruebas unitarias y los verificadores configurados terminaron correctamente. El emulador está abierto, pero ADB lo identifica como `unauthorized`; no se instaló ni se lanzó la aplicación.

## Auditoría inicial

- `PlanEntity` y `PlanItem` ya persistían `showInAgenda`, `departureMinutes`, fecha, participantes, ID estable, versión y borrado lógico. `RoomPlanRepository` guarda estos campos y su payload sincronizado; `PlanRepository.observePlans()` observa solo planes activos del hogar.
- La Agenda anterior consumía solo `CalendarRepository.observeEvents()`/excepciones. El calendario mensual, los próximos elementos y Home no consultaban planes. No existía ruta desde Agenda a una ficha de Plan.
- El DAO `PlanDao` tiene dos adiciones locales preexistentes (`getPlansWithLegacyDeparture` y `getActivitiesIncludingDeleted`), sin consumidores y sin relación con Agenda. No se modificaron ni se incluyeron en esta intervención.
- No se encontró documentación específica de Agenda en `docs/`; se actualizó `docs/PLANES.md` y se documentó allí el contrato de proyección.

## Solución

- Agenda observa `PlanRepository` y deriva sus planes visibles en memoria filtrando `showInAgenda` y el filtro existente de participantes. No se crean filas `calendar_events`, copias editables, registros de sincronización, tablas ni migraciones.
- La vista mensual marca cada fecha con el número combinado de eventos y planes. Al abrir el día se muestra un plan una sola vez por ID, con nombre, salida si existe, participantes disponibles y acceso a la ficha.
- El resumen de próximos elementos ordena eventos y planes por fecha y hora disponible, usando el ID como desempate estable. Para un plan sin salida muestra «Sin hora definida», sin fabricar una hora. Un plan de hoy se mantiene en el recuento por fecha local durante el día; no se inventa hora de fin.
- Home observa el mismo flujo de planes y suma únicamente planes visibles en Agenda dentro del horizonte configurado. No se contabilizan actividades ni preparación por separado.
- Un toque navega a `plans/{planId}`. La ficha consulta el ID persistido; el retorno hace `popBackStack` hacia Agenda. Un ID ausente presenta estado de plan no disponible/reintento. Los elementos proyectados no exponen acciones ordinarias de edición o borrado de eventos.
- Los cambios de nombre, fecha, salida, participantes, activación/desactivación y borrado se reflejan desde Room. Preparación, actividades y carátula no afectan a la identidad del elemento proyectado.

## Sincronización y consistencia

La proyección usa el flujo local que `RoomPlanRepository` actualiza al recibir cambios por el protocolo existente; no se añadió sincronización paralela. La integración es reactiva en cada instalación, pero una prueba local no demuestra convergencia real entre dos dispositivos. Se conserva pendiente la auditoría general PLA05 de conflictos/resurrección de tombstones.

## Validación

- `:app:testDebugUnitTest`, `:app:verifyThemeIntegration`, `:app:verifyStringEncoding`, `:app:verifyIconography` y `:app:assembleDebug`: BUILD SUCCESSFUL.
- Se añadieron pruebas de proyección única/ID estable, activación/visibilidad, cambio de fecha y ausencia de hora sintética, además de los horizontes del contador de Home.
- AVD `Medium_Phone_API_36.0` iniciado y mantenido abierto. ADB informa `emulator-5554 unauthorized`; instalación y lanzamiento pendientes. No se modificaron datos ni se reinició el dispositivo.
- Sincronización real entre dos instalaciones no ejecutada. La actualización tras sincronización se infiere del flujo Room que alimenta la proyección; no se presenta como verificación de transferencia real.
- No se realizó inspección visual real.

## Limitaciones

- Los planes no definen hora de finalización. El resumen de Home los considera activos hasta que cambia su fecha local, y Agenda no intenta inferir una finalización.
- Las pruebas unitarias no sustituyen la comprobación en dispositivo ni la sincronización real entre dispositivos. La revisión visual y el lanzamiento en AVD quedan pendientes por `unauthorized`.
