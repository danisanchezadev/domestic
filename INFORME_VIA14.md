# Informe VIA14 — Experiencia durante el viaje

## Estado

Implementación y verificaciones automatizadas completadas. La inspección visual manual de una ficha activa no se pudo realizar: el emulador ejecutó las pruebas instrumentadas, pero no expuso una ventana interactiva en el escritorio para revisar las pantallas manualmente.

## Punto de partida

- Repositorio: `C:\Users\majyd\AndroidStudioProjects\casa`.
- Rama: `main`.
- Referencia comprobada al inicio: `2ce2b01`.
- El árbol estaba limpio al iniciar VIA14.
- Revisados `AGENTS.md`, normas de calidad y los informes VIA12-R4/VIA13-R2.
- No se encontró un bloqueo funcional conocido en creación, edición o consulta de actividades.

## Reutilización

- Se conserva la clasificación compartida `TripDashboardRules.status`, incluida la regla de que el último día forma parte del viaje.
- Se reutilizan los flujos existentes de actividades/servicios, `TripsViewModel.setActivityCompleted`, `TripActivityTimeline`, la ficha de consulta de actividad y `TripInformationScreen`.
- Las preferencias se agregan a `AppPreferences`, que ya se serializa en DataStore. No se añade Room, migración ni sincronización para ajustes locales.
- La actualización temporal visible sigue usando el reloj compartido por `TripsScreen`, actualizado por minuto y al volver a primer plano.

## Cambios implementados

- Nuevo `TripInProgressPresentationSettings`, con valores predeterminados especificados, accesos individuales y normalización de claves.
- Pantalla independiente de configuración temática y desplazable, con aplicación automática y restablecimiento exclusivo de VIA14.
- Acceso de configuración en la cabecera de viajes en curso. El menú existente conserva edición/eliminación y ofrece navegación alternativa a Preparación, Equipaje, Itinerario e Información.
- En curso: fecha local en español, día del viaje opcional, barra temporal opcional y días restantes opcionales con cálculo inclusivo.
- Tarjetas de actividad actual y próxima independientes, ocultas por defecto y sin estados vacíos. La selección temporal excluye actividades realizadas, requiere horario para determinar próxima, contempla intervalos nocturnos y orden determinista.
- Resaltado solo del icono de la línea temporal, ampliado y con semántica accesible. Las filas, orden y texto no reciben tratamiento visual adicional.
- Casillas de Hoy configurables. Si se ocultan, el menú de acciones conserva «Marcar como realizada/pendiente» y actualiza la entidad normal ya sincronizada.
- Contador por día opcional, ubicaciones secundarias ocultables sin eliminar la dirección ni desactivar el acceso a mapas.
- Acceso al itinerario completo configurable; actividad concreta abre su ficha de consulta a través de la navegación existente.
- Panel adaptable con Reservas, Alojamiento relevante para hoy, Costes (solo si hay importes), Preparación y Equipaje. Los alojamientos múltiples se pueden elegir. Las rutas alternativas permanecen disponibles en el menú de cabecera.

## Pruebas añadidas o actualizadas

- Pruebas unitarias de valores por defecto, normalización, actualización de accesos y compatibilidad/round-trip de `AppPreferences`.
- Pruebas temporales de exclusión de actividades completadas, selección independiente de actual/próxima y actividades nocturnas explícitas.
- Pruebas instrumentadas de ajustes efectivos, ocultación de tarjetas/atajos, navegación alternativa y marcado desde el menú cuando las casillas están ocultas.

## Verificación y limitaciones

- `:app:compileDebugKotlin` atravesó KAPT y compiló correctamente.
- Ejecución final conjunta de `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug`, `:app:verifyStringEncoding` y `:app:verifyIconography`: BUILD SUCCESSFUL. La suite unitaria había ejecutado correctamente 135 tests en la comprobación previa; en la última ejecución Gradle los reportó `UP-TO-DATE`.
- `:app:connectedDebugAndroidTest`: BUILD SUCCESSFUL en Medium Phone API 36 (`emulator-5554`), 145 tests finalizados y 7 omitidos por requerir un peer de sincronización. No se seleccionó ni utilizó el dispositivo físico.
- Se aislaron y corrigieron expectativas/races de instrumentación: el centro de la tarjeta «Hoy» puede coincidir con una actividad interactiva, por lo que las pruebas de navegación pulsan el encabezado; las fixtures que esperan tarjetas de actividad activan explícitamente sus preferencias; `VisualAuditTest` espera hasta 10 s la disponibilidad real de la ruta después de navegar. Los recorridos focalizados de editor, selección manual, actividad única, tarjeta Hoy e ilustratedRoutes pasan.
- El primer recorrido global, antes de añadir la espera limitada, falló únicamente en `VisualAuditTest.illustratedRoutes` al buscar «Nuevo viaje» antes de que terminara la carga. Después de corregirlo, el recorrido global completo terminó en verde.
- `git diff --check` no detectó errores de whitespace. Git muestra avisos de conversión LF/CRLF de Windows, no errores de contenido.
- APK debug generado en `app/build/outputs/apk/debug/app-debug.apk` (77,449,913 bytes; compilación 24-12-2026 20:47, sin cambios posteriores en código de producción).
- La revisión automatizada de rutas y pantallas se ejecutó en emulador. No se inspeccionaron manualmente capturas de la ficha activa ni se verificó visualmente cada estado/tema en una ventana del emulador; esta comprobación queda pendiente.
- Zona horaria: el modelo guarda fecha y hora local sin zona asociada. La selección temporal usa el reloj/zona del dispositivo; no puede inferirse de forma fiable la zona local de cada actividad o vuelo. Se conserva la hora introducida y no se añade gestión de zonas horarias en VIA14.
- ARC03 y sincronización de adjuntos siguen con el estado parcial documentado previamente; fuera del alcance de esta intervención.

## Resultado de cierre

Estado: PARCIAL. La implementación, las verificaciones automatizadas y el APK están completos. La limitación restante es la inspección visual manual de la ficha activa; las siete pruebas E2E omitidas pertenecen a sincronización con peer y no bloquean la funcionalidad local de VIA14.
