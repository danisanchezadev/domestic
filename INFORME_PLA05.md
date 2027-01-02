# INFORME_PLA05 — Integridad funcional y consolidación de Agenda

## Resultado

Cambios implementados y compilados. Las pruebas unitarias y verificadores pasan; la prueba Room instrumentada compila, pero no se pudo ejecutar porque ADB continúa sin autorizar el emulador. No se comprobó convergencia real entre dispositivos.

## Estado inicial

- Referencia del repositorio: `4839a2758e0e2315f6ea61b00967f8ebf7a5a904`.
- Agenda usaba solo la hora de salida, omitía la hora inicial del itinerario y mostraba los planes agrupados antes de los eventos del día.
- `SyncDependencyOrder` no colocaba `plan` antes de `plan_activity` ni `plan_preparation`, aunque el applier requiere que el padre exista.
- `PlansViewModel` mantenía mapas de StateFlows/cachés de detalle por cada ID abierto, sin retirar esas referencias al salir de la ficha.
- Dos métodos locales no publicados de `PlanDao` no tenían consumidores ni eran necesarios. Se guardó un parche recuperable en `%TEMP%\PLA05-PlanDao-local.patch` y se excluyeron selectivamente.

## Cambios

- Agenda usa una proyección Room reactiva agregada: plan activo más `MIN(startMinutes)` de actividades activas mediante `LEFT JOIN`. La salida tiene prioridad; si falta, se presenta «Primera actividad HH:mm»; si ambas faltan, se conserva «Sin hora definida». No se cambia `departureMinutes`, no se inventa una hora y no hay nueva tabla ni migración.
- Los elementos diarios se ordenan juntos por horario e ID estable. Los eventos de día completo mantienen precedencia y los planes sin hora quedan al final. Próximos excluye un plan de hoy cuya referencia ya pasó; los planes sin hora permanecen disponibles durante el día. Home conserva el conteo por fecha/horizonte, sin inferir fin.
- La cola de sincronización ordena los planes padre antes de actividades y preparación. El applier mantiene su comparación determinista por versión, `updatedAt` e ID de dispositivo; las tombstones no se eliminan. Un payload activo de actividad/tarea recibido con el padre borrado se considera atendido, pero no se persiste ni se vuelve visible.
- Las lecturas de actividades y preparación comprueban también el hogar activo. La ficha libera sus entradas de caché al salir; los upstream dejan de observar conforme al `WhileSubscribed` existente.
- Identidad e idempotencia siguen basadas en claves primarias por ID y `operationId`; se permiten planes distintos con nombre, fecha y hora iguales. `distinctBy` en la proyección solo es defensivo, no una garantía de persistencia.

## PLA-R03

El tratamiento de actualizaciones antiguas queda protegido por la comparación de versiones/metadatos contra las tombstones retenidas. Las consultas de dependientes requieren un padre activo; el orden de entrega prioriza el padre. Se añadieron pruebas unitarias del orden y precedencia, más una prueba instrumentada de applier que cubre tombstone de padre, recepción repetida y actualización antigua de hijos.

La prueba instrumentada solo se compiló, no se ejecutó. No se alteró la política de conflictos concurrentes: una actualización que realmente venza según el comparador existente puede prevalecer sobre una eliminación concurrente. Domestic no dispone de causalidad distribuida para distinguir esos cambios simultáneos; esa política queda expresamente conservada.

## PLA-R08

La proyección de Agenda usa un único flujo de Room y evita observar resúmenes separados. Al abandonar una ficha se retiran los mapas de flujos y valores de actividades/preparación del ViewModel; `WhileSubscribed(5 s)` permite la cancelación normal del upstream. No se añadieron caches ni consultas por plan.

## Persistencia y sincronización

- Sin cambio de versión Room/esquema: se modificaron consultas/proyecciones, no tablas.
- No se modificó el protocolo de sincronización, emparejamiento, transporte ni adjuntos.
- La prueba de applier usa Room en memoria y quedó compilada; no equivale a transferencia real entre dispositivos. No se pudo comprobar convergencia ni reinicio en dos instalaciones.
- Las referencias de carátulas y su limpieza no se modificaron. No se afirma transferencia efectiva de archivos.

## Validación y límites

- `:app:testDebugUnitTest`, verificadores de tema/texto/iconografía y `:app:assembleDebug`: BUILD SUCCESSFUL.
- `:app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL. La prueba instrumentada no se ejecutó.
- ADB no autorizó el dispositivo (`emulator-5554 unauthorized` en PLA04; el intento previo de arranque también mostró acceso denegado al lock de configuración del emulador). No se instaló ni lanzó la app. Sin revisión visual.
- GitHub no resolvió DNS durante la comprobación inicial de remoto (`Could not resolve host: github.com`); se intentará push al finalizar. Commit y SHA remoto dependerán de que el host sea accesible.
- Los cambios locales de DAO retirados se conservan en el parche temporal indicado arriba; no se incluyen en el código PLA05.
