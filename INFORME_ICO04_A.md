# ICO04-A — Informe de auditoría visual

## Continuación R1

Referencia local: commit f0935a1864cdeb2bf1598a693f160b26db13a11a. Sin commit ni push.

### Estado heredado

- Tareas: cabecera adaptable y etiqueta/contador separados. Evidencias guardadas.
- Recetario: buscador y mensajes de estado con contraste; cabecera con superficie cuando la acción salta de fila.
- Viajes: protección localizada detrás de título y navegación.
- Economía: colores financieros semánticos adaptados a claro/oscuro.
- Agenda: estados de fecha vinculados al tema, selección/hoy y ajustes reorganizados.
- Pruebas nuevas: ModuleIconTest, VisualAuditTest.
- Suite instrumentada previa: 48 casos, con 2 pruebas E2E de sincronización omitidas; los 4 métodos de iconografía fallaron con «No compose hierarchies found». El XML conserva los stacktraces.
- Verificaciones previas: 67 unitarias debug y release; lint 0 errores/85 advertencias al ejecutarse con un trabajador. Una ejecución paralela produjo errores internos FIR/lint que desaparecieron con --max-workers=1.

### R1.01 — Diagnóstico Compose

Cambiar ModuleIconTest y VisualAuditTest de MainActivity a TestComposeActivity es una hipótesis en validación. Aún no confirmado. Hay que comprobar aislamiento por clase, ambas juntas, tres ejecuciones consecutivas y suite completa.

Actualización R1: el comando correcto de filtro ejecutó 2 métodos de ModuleIconTest. themedCatalogue pasó. moduleNavigation falló porque TestComposeActivity no es una actividad Hilt y CasaNavHost obtiene ViewModels Hilt. Se anotó la actividad debug con @AndroidEntryPoint para validar si conserva aislamiento Compose y permite las rutas Hilt; pendiente recompilar y volver a ejecutar antes de aceptar la solución.

### R1.02–R1.06 — Pendiente

Pendiente verificar cabeceras del catálogo con capturas del APK definitivo, desacoplar tema/ancho/escala en la matriz illustratedRoutes, producir evidencias definitivas y comparativa, revisar regresiones, y ejecutar todas las verificaciones finales.

Capturas históricas originales ICO02: qa/ico04-a/before-*.png. Capturas actuales e intermedias: qa/ico04-a/after-*.png, intermediate-*.png, review.png, resumen.png, transversal.png y matrices. No se declaran definitivas hasta regenerarlas desde el APK final y revisarlas.
