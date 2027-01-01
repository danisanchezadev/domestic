# INFORME_PLA03 — Carátulas e identidad visual de Planes

## Resultado de implementación

Implementación preparada sobre la referencia `ace41b7c49f7cb2de9730f4b08e7e0f33bfa4a01`. Se conserva el dominio de Planes y se reutiliza el sistema privado de adjuntos y componentes de carátula de Viajes. La validación queda **PARCIAL** hasta completar build y pruebas y comprobar la experiencia visual y transferencia en dispositivos.

## Cambios realizados

- Formulario: selector nativo de una sola imagen, recorte 3:1, vista previa y acciones Ajustar/Cambiar/Quitar. La imagen se mantiene como borrador hasta guardar. Cancelar selección o formulario conserva el plan/carátula previamente guardados; fallos de guardado limpian el import provisional y mantienen el borrador para reintentar.
- Recorte y renderizado reutilizan `decodeTripCover`, `TripCoverCropDialog`, `TripCoverBitmapCache` y `LocalTripCoverImage`; el original optimizado privado se mantiene para volver a ajustar el encuadre. EXIF se normaliza al leer y la imagen se codifica fuera del hilo principal.
- Listado: planes de Hoy/Próximos con foto usan panorámica; Realizados usa miniatura cuadrada compacta. Planes sin foto no reservan espacio. Ficha: foto como cabecera, con controles sobre superficie temática opaca y alternativa temática si el archivo aún no está disponible.
- Almacenamiento usa `TripAttachmentStore`; referencias y archivos siguen las reglas compartidas de hogar, integridad, limpieza y conteo de referencias. Las consultas de referencias, lotes y huérfanos incluyen `plans.coverAttachmentId`, evitando eliminar adjuntos todavía usados por un plan.
- El payload de Planes incorpora referencia, metadatos y recorte con campo `coverAttachmentSpecified` para que payloads antiguos sigan preservando datos locales. El applier valida hogar, identificador, tipo, tamaño, SHA-256, nombre y transformaciones. El intercambio binario reutiliza `TripAttachmentFileSync`; no se creó otro protocolo.
- Room pasa de 62 a 63 por tres columnas no destructivas de transformación del encuadre. Se conserva `coverAttachmentId` y todos los datos anteriores; se añadió una prueba instrumentada de migración.
- PLA-R09: `saving` y `operationError` ya se exponen como `StateFlow` de solo lectura mediante `asStateFlow()`.

## Dependencias y decisiones

- Almacén: `TripAttachmentStore`, no un repositorio de viajes ficticio ni almacenamiento Base64 en Room.
- UI: componentes de Viajes para selector/crop/cache/representación. Un `TripCoverImageSource` pequeño permite que el mismo renderer sirva a ambos ViewModels sin compartir modelos de dominio.
- Recursos temáticos: el resolvedor de Planes permanece centralizado y usa provisionalmente las ilustraciones existentes de Viajes, sin duplicarlas. Los recursos esperados para sustitución son `app/src/main/res/drawable-nodpi/plan_header_green.webp`, `plan_header_purple.webp` y `plan_header_ultramar.webp`, proporción aproximada 3:1. No se generaron ni descargaron imágenes.
- Imágenes: payload sincroniza metadatos y referencia; los bytes usan el canal ARC binario existente. No se afirma que la transferencia esté comprobada entre instalaciones.

## Verificación

- Se incorporaron pruebas de compatibilidad de `PlanSyncPayload` (nuevos metadatos y decodificación de payload legado) y migración 62→63 con preservación de la fila del plan.
- Aún no se ha confirmado un build final ni ejecutado las pruebas de este cambio. Las ejecuciones de `compileDebugKotlin` quedaron detenidas en `kaptGenerateStubsDebugKotlin` sin salida ni proceso Java visible; se interrumpieron sin modificar datos. Hay que volver a ejecutar build una vez para obtener evidencia fiable.
- KAPT no exportó `app/schemas/com.majyd.casa.data.local.database.CasaDatabase/63.json`; por tanto, la migración está escrita en código pero el esquema exportado de Room y su validación de correspondencia siguen pendientes.
- No se generó un APK nuevo verificable; cualquier APK previo en `app/build/outputs/apk/debug` no se considera resultado de PLA03.
- La consulta `adb devices -l` no devolvió respuesta y se interrumpió sin modificar el daemon. Por ello no se ejecutaron pruebas instrumentadas, migración en dispositivo ni validación visual.
- No se ha realizado comprobación visual real en seis temas ni revisión en teléfono/tablet. No se afirma visualización comprobada.
- No se ha realizado sincronización real entre dos instalaciones. El soporte de payload y canal binario está implementado, pero ARC/ADB y convergencia real requieren validación aparte.

## Limitaciones e incidencias

- Recursos gráficos propios de Planes pendientes del propietario.
- PLA-R03 (reactivación de registros borrados) y PLA-R08 (acumulación de observadores/cachés) siguen pendientes para PLA05; PLA-R07 y Agenda efectiva siguen en PLA04.
- Las carátulas sincronizadas pueden conservar metadatos antes de que llegue el archivo; se representa la alternativa temática en ese intervalo.
- Antipatrones relevantes revisados: F09 (estado de carga/error), D01/D02/D05/D24 (datos y almacenamiento de medios), P18/P24 (procesamiento y referencias de archivos), T07/T08 (límites y estados de interacción). La mitigación de integridad se implementó en referencias compartidas; la verificación visual y de ciclo de vida en dispositivo queda pendiente.
