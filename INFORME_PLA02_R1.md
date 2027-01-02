# INFORME_PLA02_R1 — Recuperación visual de Planes

## Resultado

Se completaron las correcciones visuales autorizadas sin cambios en entidades, repositorios, reglas de dominio, sincronización ni migraciones. La validación visual real queda pendiente: el `adb.exe` configurado en `C:\Users\majyd\AppData\Local\Android\Sdk\platform-tools` no respondió durante el intento acotado y no se realizaron acciones para recuperar o alterar el dispositivo.

## Requisitos y comprobación

| Requisito | Estado anterior observado | Corrección | Pantalla | Estado/evidencia |
|---|---|---|---|---|
| Acciones de preparación/actividad sin icono y compactas | Seguían mostrando icono y altura mínima de 112 dp | Se retiraron los parámetros y la representación de icono; altura mínima 52 dp, texto centrado, mismo peso de ancho y separación | Ficha del plan | Implementado; compilación pendiente de resultado final |
| Iconos de Planes uniformes sin perder destacado | El elemento enfocado crecía a 54 dp y alteraba el eje | El destacado de Planes usa 36 dp y mantiene su color semántico; la API conserva el valor predeterminado de 54 dp para Viajes | Itinerario de Planes | Implementado; Viajes conserva sus valores predeterminados; validación visual pendiente |
| Nueva/Editar actividad con lenguaje visual Domestic | Estructura genérica `Scaffold`, campos y acciones Material predeterminados, horarios apilados | Cabecera y acciones temáticas compartidas; superficies agrupadas, campos redondeados, controles de mapa integrados y horarios en dos columnas compactas | Nueva/Editar actividad | Implementado; mismo formulario para alta y edición; validación visual pendiente |
| Validación y comportamiento de actividad | Reglas funcionales existentes | Se mantuvieron nombre/tipo obligatorios, reglas de horas, ubicación y coordenadas; no se reintrodujeron notas retiradas | Nueva/Editar actividad | Código de validación preservado; depende de compilación y pruebas finales |
| Formulario del plan | Cabecera/acciones genéricas y espaciado amplio | Cabecera y acciones compartidas, agrupación compacta para salida/participantes/Agenda y campos con esquinas del sistema visual | Nuevo/Editar plan | Implementado; conserva selector de fecha, participantes ausentes, salida, agenda y fotografía |
| Preparación | Diálogo genérico con acciones textuales poco jerarquizadas | Superficie/forma y campo coherentes con Planes; guardado y eliminación confirmada preservados | Añadir/Editar preparación | Implementado; validación visual pendiente |
| Detalle de actividad | Corrección R2 ya aprobada | No se cambió: no se restaura etiqueta de tipo ni se altera la disposición aprobada | Detalle de actividad | Preservado por alcance; inspección visual real no disponible |
| Viajes y horarios compartidos | `TripTimeInput` tenía anchura mínima fija de 70 dp | Parámetro opcional `compactFields`; el valor predeterminado no cambia y Planes lo habilita explícitamente | Formularios de Planes y consumidores de Viajes | API predeterminada preservada; compilación y tests determinan estado final |
| Entradas/reservas | Fuera de alcance | No se añadió captura ni estructura asociada | — | No iniciado |

## Archivos

- `app/src/main/java/com/majyd/casa/ui/plans/PlansFormComponents.kt`: cabecera/acciones temáticas compartidas por formularios de Planes.
- `app/src/main/java/com/majyd/casa/ui/plans/PlanActivityEditorScreen.kt`: integración visual de nueva/edición de actividad.
- `app/src/main/java/com/majyd/casa/ui/plans/PlansScreen.kt`: botones compactos, formulario de plan, diálogo de preparación y tamaño de timeline de Planes.
- `app/src/main/java/com/majyd/casa/ui/components/ActivityTimeline.kt`: tamaño destacado configurable; valor predeterminado de consumidores existentes intacto.
- `app/src/main/java/com/majyd/casa/ui/trips/TripTimeInput.kt`: ancho compacto optativo; reglas y dimensiones por defecto intactas.

El cambio preexistente local en `app/src/main/java/com/majyd/casa/data/local/dao/PlanDao.kt` no pertenece a esta intervención y se conserva fuera del commit.

## Validación

- `verifyThemeIntegration`, `verifyStringEncoding`, `verifyIconography`, `testDebugUnitTest` y `assembleDebug` finalizaron correctamente en la ejecución consolidada.
- La primera compilación señaló un import incorrecto de `Modifier.weight` en el componente común. Se retiró y la ejecución final posterior compiló Kotlin y generó el APK correctamente.
- `git diff --check` no detectó errores de whitespace.
- ADB no respondió. No se afirma revisión visual en teléfono/tablet, contraste real de los seis escenarios ni interacción con teclado verificada en dispositivo.

## Artefacto

- APK debug: `app/build/outputs/apk/debug/app-debug.apk`.
- SHA-256: `B8BD3ECF3F5C8CCC5D53B1D3EB1D88A423F3D0C8137F4A1DA06F0B94B46E09C8`.
- La aprobación visual de los formularios y los seis escenarios temáticos queda pendiente del propietario.
