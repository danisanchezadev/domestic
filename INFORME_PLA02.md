# INFORME_PLA02 — Itinerario completo de Planes

## Alcance

PLA02 completa el itinerario en la ficha del plan sin convertir las actividades en registros de Viajes ni añadir una pantalla de itinerario independiente. Room permanece en la versión 62: se reutilizaron los campos ya persistidos para tipo, horarios, ubicación, coordenadas y notas.

## Implementación

- Formulario de actividad con nombre y tipo obligatorios; inicio, fin, ubicación y notas opcionales. Se reutilizan el selector de tipos, `TripTimeInput`/`TripTimeRules` y `ActivityLocationPickerScreen` de Viajes.
- Timeline común `ActivityTimeline`, con adaptador de Viajes para conservar la interfaz de su dominio y entradas independientes para Planes. Incluye icono, conectores ajustados a la altura real de cada fila, horarios, ubicación, estado y hora de salida sin registro ficticio.
- Detalle de actividad con datos existentes, edición, cambio de estado, eliminación confirmada y apertura explícita de mapas. Coordenadas se priorizan y la ausencia de aplicación externa informa al usuario.
- Orden cronológico determinista por hora, creación e identificador; actividades sin hora al final. Las reglas de foco se derivan de hora, fecha y estado, sin persistir valores temporales ni consultar Room cada minuto.
- Validación de coordenadas por pares, finitud y rango geográfico; al editar texto se invalidan coordenadas anteriores. Repositorio y applier aplican la misma coherencia.
- Los observadores de detalle se comparten por identificador, conservan el último valor ante error y permiten reintentar. Una observación que termina sin emitir también se representa como error, no como carga infinita. Se distinguen carga, ausencia, error y datos recuperados.
- Las operaciones se ejecutan desde el scope de pantalla, con exclusión mutua, cancelación propagada y formularios que permanecen abiertos al fallar. Edición y eliminación usan el snapshot/version original; una edición nunca se convierte en creación ni una confirmación obsoleta borra una modificación nueva. Se preservan referencias de participantes históricos.

## Incidencias solicitadas

- **PLA-R01:** corregida en implementación; el formulario mantiene modo e identidad del snapshot original y el repositorio rechaza versión obsoleta o entidad eliminada. Verificación automatizada/instrumentada de concurrencia pendiente.
- **PLA-R02:** corregida en implementación mediante mutex, estado de operación, controles bloqueados donde aplica y callbacks ligados al scope visible. Verificación automatizada de carreras y navegación pendiente.
- **PLA-R04:** corregida en implementación; participantes presentes se representan de forma compacta y los identificadores sin persona disponible no se descartan ni se sustituyen. Verificación visual pendiente.
- **PLA-R05:** corregida en implementación con estado recuperable independiente para planes, resúmenes, hogar, actividades y preparación. Conserva el último valor observado y ofrece reintento; pruebas dirigidas de fallo de Room pendientes.
- **PLA-R06:** corregida en implementación: refresco al reanudar y cada minuto en primer plano, usando zona/fecha locales actuales. No hay trabajo periódico en segundo plano. Verificación instrumentada de cambio de zona/hora pendiente.
- **PLA-R03:** sigue pendiente para PLA05; posible reactivación de registros eliminados mediante conflictos/operaciones antiguas. No se afirma resuelta.
- **PLA-R07:** sigue pendiente para PLA04; la opción de Agenda se conserva y el formulario indica que la proyección efectiva todavía no está disponible.

## Persistencia, sincronización y compatibilidad

No se añade migración. Los campos necesarios ya están en el esquema 62. Se mantiene la independencia de entidades y payloads de Planes frente a Viajes; se amplía la validación de la ubicación sin cambiar el protocolo. No se declara sincronización real entre instalaciones ni convergencia integral; llegada fuera de orden, eliminaciones y conflictos se validarán en PLA05.

## Validación y límites

La compilación Kotlin, la suite unitaria, `verifyThemeIntegration`, `verifyStringEncoding`, `verifyIconography` y `lintDebug` finalizaron correctamente después de los últimos cambios. Se añadieron pruebas para el foco temporal, orden estable y coherencia de coordenadas. Se generó `app/build/outputs/apk/debug/app-debug.apk`.

La consulta ADB quedó sin respuesta y se interrumpió sin modificar el daemon ni dispositivos. Por tanto, la comprobación visual en seis temas, tamaños de dispositivo, mapa real y recorridos instrumentados queda pendiente. La cabecera continúa usando ilustraciones temáticas de Viajes. No se afirma que la cartografía o búsqueda estén disponibles sin conexión.

## Pendiente

- PLA03: carátulas propias y recursos gráficos de Planes.
- PLA04: integración efectiva con Agenda.
- PLA05: auditoría de sincronización, validación entre dispositivos y PLA-R03.
- Comprobación visual personal del propietario y validación instrumentada de PLA01-R1 permanecen pendientes.
