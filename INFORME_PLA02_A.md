# INFORME_PLA02_A — Integración visual del listado de Planes

## Resultado

Implementación visual completada. La pantalla principal de Planes reutiliza la paleta efectiva de Home para verde, morado y ultramar en claro y oscuro. La aprobación visual real sigue pendiente: se encontró ADB en `C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools\adb.exe`, pero `adb devices -l` no respondió dentro del tiempo de espera y no se obtuvo un dispositivo para comparar capturas.

## Cambios realizados

- El listado aplica el fondo temático de Home y conserva una separación visible entre fondo y superficies.
- La cabecera conserva ilustración provisional, botón de volver, título y acción `+`; sus esquinas y el tratamiento cromático de título/volver siguen el lenguaje de Home. No se cambiaron recursos gráficos.
- Las secciones usan la jerarquía tipográfica y el color de texto de Home, mantienen el orden y solo aparecen con contenido.
- Las tarjetas usan superficie, borde temático, radio, elevación y espaciado coherentes con las superficies interactivas de Home. El nombre mantiene prioridad; fechas, participantes y detalles usan una jerarquía secundaria.
- Se expuso `HomePalette` como API `internal` para reutilizar la fuente de color ya consolidada sin alterar la presentación de Home.
- Se corrigieron bloqueos de compilación que impedían entregar un APK revisable: `TripList` vuelve a recibir `TripsViewModel` para sus funciones específicas, el renderer compartido de carátulas conserva `TripCoverImageSource`, y Planes importa `kotlinx.coroutines.launch`. Se retiró un import no usado.

## Conservación de comportamiento

No se modificaron clasificación temporal, ordenación, secciones vacías, datos de las tarjetas, navegación, formularios, ficha, preparación, itinerario, persistencia, agenda, sincronización ni gestión de fotografías.

## Verificación y límites

- `:app:assembleDebug` terminó correctamente y produjo `app/build/outputs/apk/debug/app-debug.apk`.
- `verifyThemeIntegration`, `verifyStringEncoding` y `verifyIconography` terminaron correctamente.
- El esquema Room 63 se exportó a `app/schemas/com.majyd.casa.data.local.database.CasaDatabase/63.json`. La prueba instrumentada de migración no se ejecutó.
- No se inspeccionó la pantalla renderizada ni se tomaron comparativas: el ejecutable ADB está presente, pero la consulta de dispositivos quedó bloqueada por tiempo de espera. El resultado visual de los seis temas, tamaños de texto, teléfono y tablet requiere revisión del propietario.
- Las advertencias deprecadas existentes de Gradle/Kotlin no bloquearon el APK; no se ampliaron ni corrigieron porque son ajenas al alcance.

## Recursos y dependencias reutilizados

- Se reutilizan `HomePalette` y `homePalette()` para mantener una única fuente de colores de Home.
- Se conservan las ilustraciones de cabecera provisionales de Viajes; no se generaron ni sustituyeron recursos.
- Se conserva `LocalTripCoverImage` y su interfaz compartida con Planes.

