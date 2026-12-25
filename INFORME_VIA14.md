# Informe VIA14 — Experiencia durante el viaje

## Estado

**PARCIAL.** La funcionalidad existente se conserva y las verificaciones automatizadas ejecutadas pasan. No se declara cierre visual completo: no fue posible inspeccionar manualmente las variantes de tema en una pantalla visible. Además, tres documentos normativos globales indicados en las instrucciones actuales no están disponibles en las rutas especificadas.

Referencia base: `a22a2338dc51a50f4fc321826ef7e9c244432c11`.

## Implementación preexistente conservada

- `TripInProgressPresentationSettings` forma parte de `AppPreferences` y se guarda con la infraestructura local existente. No requiere Room ni se agrega al payload ordinario de sincronización.
- `TripInProgressSettingsScreen` ofrece preferencias globales para los viajes en curso, encabezado temático, grupos desplazables y restablecimiento específico.
- `TripDetailScreen` divide la presentación por estado, deriva día/duración de intervalos inclusivos, muestra Hoy y calcula actividades actual/próxima mediante `TripActivityDashboardRules`.
- `InProgressTripContent` respeta visibilidad de tarjetas, casillas, ubicaciones, contador, itinerario y accesos rápidos; el menú de cabecera conserva una vía alternativa a Preparación, Equipaje, Itinerario e Información.
- `TripsScreen` actualiza el reloj con granularidad de un minuto mientras la Activity está reanudada, y vuelve a tomar la hora al reanudar. Las actividades y preferencias siguen fluyendo desde sus fuentes existentes.

## Corrección y cobertura

- La timeline dibujaba un chevrón adicional únicamente en la fila destacada. La especificación limita el resaltado al icono; se retiró ese marcador redundante. Se mantienen el tamaño reservado de columna y la alineación de conectores.
- Se añadieron tests deterministas de reglas temporales y configuración. Los casos existentes de `TripActivityDashboardRulesTest` y `TripInProgressPresentationSettingsTest` se conservaron y se fusionaron con los nuevos; no se redujo la cobertura anterior.
- La prueba de ajustes recorre verde, morado y ultramar en modo claro/oscuro, valida la disponibilidad de controles desplazables y verifica que el restablecimiento VIA14 no cambia `tripDashboard` ni `hideEconomyOnHome`.
- `TripsDashboardUiTest` completo pasó en `Medium_Phone_API_36.0` (35/35). También pasaron el test de horas `activityTimeFieldsCanBeReplacedAndPersistTheExactEnteredMinutes` y la prueba focalizada de preferencias.

## Validaciones ejecutadas

- `assembleDebug`: correcto en la ejecución combinada previa a la última modificación, que solo afectó a tests unitarios.
- `testDebugUnitTest`: correcto tras restaurar e integrar las pruebas preexistentes.
- `connectedDebugAndroidTest` para `TripsDashboardUiTest`: correcto, 35/35; incluye las verificaciones focalizadas descritas arriba.
- `verifyThemeIntegration`, `verifyIconography` y `verifyStringEncoding`: correctos en la ejecución combinada previa a la última modificación, que solo afectó a tests unitarios.
- `lintDebug`: correcto.
- `git diff --check`: correcto; Git solo informa de la conversión normal de finales LF/CRLF.

## Decisiones y límites

- Se conservan `CasaTheme`, roles de `MaterialTheme.colorScheme`, `DomesticIcons` y preferencias locales. No se crea un sistema visual, de datos o de sincronización paralelo.
- Los horarios de actividades se almacenan como fecha y minutos locales, sin identificador de zona horaria del destino. La selección temporal usa la zona local que entrega el reloj del dispositivo. No se puede verificar con fiabilidad una actividad internacional si el dispositivo está en otra zona; no se inventa una zona ni se cambia el modelo en esta intervención.
- No se declara revisión visual manual de seis variantes: el AVD estaba disponible para instrumentación, pero su ventana no pudo inspeccionarse visualmente de forma efectiva. Las pruebas semánticas no prueban colores de píxeles ni contraste real.
- Las instrucciones globales actuales piden consultar `C:\Users\majyd\.codex\Normas_calidad_para_AGENTS.md`, `Informe_calidad_aplicaciones_desarrolladas_con_IA.md` y `NORMAS_DISENO_INTERACCION_Y_EXPERIENCIA.md`. Ninguno existe en esa ubicación y no se encontró copia bajo `C:\Users\majyd\.codex`; por tanto, no se afirma haber aplicado el contenido de esos documentos.

## Entrega

Resultado parcial por los límites anteriores. El APK debug final y la publicación se registrarán después de la reconstrucción final.
