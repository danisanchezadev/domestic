# VIA04 - Catalogo de comprobaciones

## Implementado

- Catalogo fijo con identificadores deterministas y categorias.
- Estados `UNREVIEWED`, `REQUIRED` y `NOT_REQUIRED`.
- Filtros, contador de revisadas/necesarias, categorias expandibles y pantalla desplazable.
- Las comprobaciones necesarias crean preparativos reales vinculados al `catalogId`.
- Las decisiones se persisten y se incluyen en sincronizacion.

## Pendiente

- Confirmar visualmente la estabilidad tras varias altas consecutivas en emulador.
- La operacion de decision y la creacion inicial del preparativo son dos operaciones persistentes; debe probarse su orden bajo sincronizacion interrumpida.
