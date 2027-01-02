# INFORME PLA06-A — Infraestructura compartida de capturas

## Resultado

Infraestructura local implementada para capturas de actividades de Planes y Viajes. No se añadió interfaz ni sincronización de capturas. La compilación debug y las pruebas unitarias terminaron correctamente; el código AndroidTest compiló, pero esas pruebas no se ejecutaron porque ADB no pudo iniciar.

## Arquitectura

- Se reutiliza `TripAttachmentStore` y la entidad de metadatos `trip_attachments`; no se crea un segundo almacén. La importación valida imagen, tamaño/contenido y dimensiones, copia en almacenamiento privado, sincroniza la escritura y conserva el archivo original sin conversión.
- Una miniatura PNG independiente de hasta 512 px se genera fuera del hilo principal y respeta EXIF. El archivo completo sigue siendo el objeto de lectura/validación; nunca se usa la miniatura como reemplazo.
- `ActivityCaptureRepository` es la API común. Los borradores de archivos se escriben antes de persistir asociaciones; la llamada `add` los vincula a una actividad activa dentro de una transacción Room. Repetir el mismo alta con la misma identidad y referencias es idempotente. `replace` conserva ID y posición, exige la versión vigente y no cambia la captura anterior si el guardado falla. `delete` crea tombstone y actualiza la observación/contador.
- Dos tablas de relación separadas (`plan_activity_captures`, `trip_activity_captures`) conservan integridad de tipo mediante claves foráneas hacia sus respectivos propietarios. Ambas referencian original y miniatura en el almacén compartido. El repositorio comprueba que la actividad y los dos archivos pertenecen al hogar activo. Identificadores de archivo únicos en cada tabla evitan asociar involuntariamente un mismo archivo a dos capturas de ese dominio; el UUID distinto permite guardar contenido visual idéntico como operaciones intencionales.
- Room pasa de 63 a 64 mediante migración aditiva; no se modificaron migraciones publicadas ni se migraron datos existentes. Se exporta el nuevo esquema.

## Archivos, fallos y ciclo de vida

- El selector aún no se implementa. La API recibe una URI elegida por el futuro consumidor y copia sus bytes; la URI de galería no se conserva como dependencia.
- Un borrador cancelado se descarta solo si no existe ninguna asociación que lo referencie. Una interrupción abrupta puede dejar un UUID sin metadatos Room; el mecanismo de limpieza existente reconoce archivos UUID huérfanos tras su periodo de gracia. No se borran archivos por nombre, tamaño o hash coincidentes.
- La sustitución crea y verifica los dos archivos nuevos antes de la transacción; solo después de cambiar la relación se marca el par anterior para limpieza si no quedan referencias activas. La limpieza respeta la misma referencia compartida usada por carátulas/documentos/fotos operativas.
- Borrar actividades desde los repositorios locales tombstonea sus capturas en la transacción del propietario. Borrar plan/viaje tombstonea sus capturas dependientes. Las consultas y conteos excluyen propietario eliminado. Los metadatos siguen siendo recuperables como tombstones para una futura sincronización.
- Los resultados al abrir distinguen ausencia, archivo faltante, daño, referencia inválida y error de lectura. El verificador SHA-256 existente protege la lectura.

## Sincronización

Las asociaciones y archivos de capturas no se publican en la cola ni en los lotes de transferencia ARC. El canal actual de archivos no es suficiente por sí solo: también se necesitan payload/versionado/tombstones de estas relaciones y orden de dependencias en el otro dispositivo. Incluir ahora solo los bytes o metadatos produciría archivos huérfanos o estados no interpretables. PLA06-C debe integrar ambas partes e idempotencia; no se afirma disponibilidad entre dispositivos.

## Pruebas y limitaciones

- `:app:testDebugUnitTest` pasó. `:app:compileDebugAndroidTestKotlin` compiló las pruebas instrumentadas, incluidas las de bytes PNG, miniatura separada, orden/contadores, aislamiento Planes-Viajes, alta/edición/borrado y migración 63→64; no se ejecutaron.
- `:app:assembleDebug` pasó. No se afirma verificación en dispositivo.
- El último intento de ADB devolvió `could not read ok from ADB Server` y `cannot connect to daemon`; no llegó a reportar el estado del transporte. No se borraron datos ni se reinició/restableció ningún dispositivo. La aplicación no pudo instalarse ni lanzarse.
- Quedan para PLA06-B: picker, formularios, selección múltiple y recorte opcional. Para PLA06-C: payloads y transferencia real de asociaciones/archivos, conflictos y convergencia entre dispositivos.
