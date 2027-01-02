# Viajes en Domestic

## Alcance del producto

Viajes sirve para preparar, organizar y gestionar viajes. VIA15 está cancelada definitivamente: no se incorpora un diario, álbum de recuerdos ni otra funcionalidad retrospectiva equivalente.

Los viajes finalizados permanecen en **Realizados** y conservan la ficha y los apartados operativos disponibles. No se generan automáticamente cronologías, galerías, mapas de lugares visitados, estadísticas retrospectivas, resúmenes, aniversarios ni notificaciones de viajes anteriores.

## Datos operativos que se conservan

- Carátula principal del viaje y su recorte.
- Preparación y equipaje.
- Itinerario, horarios, ubicaciones, notas y fotografías operativas de actividades.
- Entradas de texto libre del apartado Información.
- Gastos efectivos vinculados a Economía.
- Documentos y estructuras históricas que continúen siendo necesarias para integridad, compatibilidad o referencias financieras.

Las imágenes y notas anteriores conservan su finalidad operativa; no se convierten en recuerdos por el hecho de que el viaje haya finalizado. No eliminar datos ni adjuntos compartidos como parte de esta decisión.

## Persistencia y sincronización

La versión Room vigente conserva las entidades de Viajes operativas. No hay una entidad, tabla, payload, ruta ni preferencia específica de Recuerdos que retirar. Las tablas y referencias de adjuntos sirven a carátulas, fotografías de actividades y documentos, y no deben eliminarse por nombre o por estado del viaje.

No existe una referencia activa a VIA15 en la hoja de ruta del repositorio. Los informes históricos se conservan sin reescribirlos; una mención histórica de recuerdos o VIA15 no constituye una funcionalidad pendiente.

## Presentación y navegación consolidadas

- Home es la referencia visual de Domestic: Viajes usa los roles temáticos activos en fondos y superficies, manteniendo su propia estructura funcional.
- Las fechas de las tarjetas de viajes usan `dd/MM/yyyy`; la creación se inicia desde el icono + de la cabecera. Las secciones sin viajes no aparecen. Si no hay viajes, se muestra la cabecera y un único estado vacío.
- La ficha no muestra ni configura accesos rápidos. La tarjeta Hoy sigue abriendo el itinerario del día actual; no se duplica con «Itinerario completo».
- Información muestra la carátula del viaje cuando está disponible, conserva el destino sin fechas superpuestas y permite ordenar manualmente las entradas. El orden se persiste al finalizar el gesto, se conserva ante emisiones antiguas y los fallos de guardado se muestran en pantalla.

La aprobación visual del propietario de VIA13-R3 y VIA16-E-R2 sigue siendo provisional y está pendiente de su comprobación personal; esta nota no declara esas revisiones como realizadas.

## Capturas de entradas y reservas

La infraestructura PLA06 es común a las actividades de Planes y Viajes y reutiliza el almacenamiento privado de adjuntos. Cada actividad puede tener varias imágenes ordenadas; los archivos originales se conservan sin recomprimir y la miniatura es independiente. La operación de guardar actividad acepta un conjunto de cambios explícito y confirma los datos, asociaciones, metadatos y operación de sincronización de la actividad en una transacción Room. La limpieza física de capturas retiradas se realiza solo después del commit. No hay controles de captura en la interfaz ni sincronización efectiva de sus asociaciones o archivos hasta PLA06-B/PLA06-C. Las fotos operativas existentes de actividades y las carátulas mantienen su almacenamiento y comportamiento actuales.

## Catálogo compartido de actividades

Viajes y Planes usan `TripActivityCatalog` como fuente única de identificador, etiqueta, categoría e icono para sus 46 tipos; selector, timeline y ficha resuelven la misma definición. Los identificadores anteriores se conservan; no se reclasifican ni reescriben actividades históricas. Los tipos usan recursos Phosphor de `DomesticIcons`; no cambian Room, payloads, reglas temporales, checks, notas ni otros campos de Viajes.
