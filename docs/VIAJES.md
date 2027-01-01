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

## Catálogo compartido de actividades

Viajes y Planes usan el mismo catálogo de identificadores de actividad (46 tipos), etiquetas y selector agrupado por categoría con búsqueda. PLA02-D amplía el conjunto conservando los identificadores anteriores; no reclasifica ni reescribe actividades históricas. Los tipos añadidos son válidos en persistencia y payloads actuales porque el tipo ya se almacena como identificador de texto. Viajes conserva su mapeo visual previo para tipos existentes; los tipos añadidos usan DomesticIcons disponibles sin cambiar su timeline ni reglas funcionales.
