# Modelo económico de Domestic y Viajes

## Decisión funcional permanente

Domestic registra y consulta la economía familiar. No planifica presupuestos ni impone disciplina financiera. Existe una única bolsa común de ahorro acumulado; no se asigna dinero por adelantado a viajes, reformas, vehículos ni otros proyectos.

No añadir presupuestos de proyecto, márgenes, porcentajes de consumo, límites, fondos independientes ni objetivos de ahorro vinculados a un proyecto. Los objetivos y mínimos de liquidez mensual aprobados en Economía son independientes y se conservan.

## Viajes y gastos efectivos

«Gastos del viaje» es un apartado principal de la ficha de cada viaje (en preparación, en curso y realizado). Su única función es registrar gastos ya producidos y consultar el total efectivo del viaje. No gestiona reservas, compromisos, pagos pendientes, presupuestos, devoluciones propias, monedas múltiples ni categorías elegibles. Los textos del apartado Información son independientes y nunca generan operaciones económicas.

El formulario contiene únicamente concepto, importe y fecha efectiva. Los nuevos gastos se registran en euros, en céntimos enteros, con fecha no posterior a hoy. La categoría se asigna automáticamente como «Gasto de viaje» usando una identidad estable por hogar. El listado se ordena por fecha efectiva descendente, luego por creación descendente y, como último desempate, por identificador descendente. Cada fila presenta concepto, importe en euros y edición; la eliminación solo se inicia desde edición y exige confirmación. El total se presenta en una sola fila.

Economía es la fuente de verdad de cada movimiento. Un gasto de viaje equivale a un único movimiento extraordinario vinculado al viaje; no se mantiene una tabla financiera duplicada ni se altera el balance mensual ordinario. El total del viaje se deriva de los movimientos extraordinarios efectivos y de las reglas centrales de Economía para aplicar devoluciones históricas, pero no se limita por la fecha de referencia del ahorro. Por ello, el total de un viaje puede incluir gastos antiguos que ya no reducen de nuevo el ahorro acumulado.

No se crean movimientos al consultar, editar Información o sincronizar servicios antiguos. No convertir importes pagados declarados ni gastos adicionales históricos automáticamente. Se conservan estructuras y registros legacy cuando son necesarios para integridad o compatibilidad, fuera de la interfaz activa. Las devoluciones generales e históricas de Economía se preservan; Gastos del viaje no añade una acción específica de devolución.

## Moneda

Los gastos nuevos se registran en euros. Los datos históricos en otra moneda conservan su moneda de origen; no se convierten ni se reinterpretan como euros. Cuando un movimiento histórico ya contiene un importe contable efectivo en céntimos EUR, Viajes muestra ese importe efectivo sin alterar sus campos originales. Una edición puede corregir el importe contable EUR, pero preserva el importe y moneda fuente históricos; no inventa equivalencias. Los campos físicos de moneda y payload permanecen por compatibilidad con datos y versiones publicados.

## Resumen

- El total solo se calcula a partir de movimientos efectivos extraordinarios asociados al viaje; compromisos y datos declarados de servicios no lo incrementan.
- Los movimientos de devolución históricos se conservan y se aplican mediante las mismas reglas centrales y topes de Economía. No se presentan como gastos positivos ni se vuelven a registrar desde Viajes.
- No persistir sumas derivadas, crear subtotales redundantes ni comparar el coste con presupuestos.

## Persistencia y compatibilidad

Room v60 conserva las migraciones publicadas y los campos legacy de presupuesto de v59 como datos inertes. No se muestran, calculan, editan ni emiten en nuevos payloads. No eliminar datos ni migrar destructivamente.

Los movimientos económicos sobreviven al borrado lógico del viaje o servicio y conservan snapshots. La sincronización de Viajes y Economía conserva identidad, hogar, versionado, tombstones e idempotencia. Para la experiencia completa ambos dispositivos deben usar una versión compatible.

La protección de Economía mediante clave de acceso queda pendiente de una intervención posterior; no implementar autenticación, PIN, biometría ni bloqueo de sesión sin esa especificación. Una configuración general de moneda es solo una posibilidad futura.

VIA16-E-R2 no requiere migración Room. Se mantienen los campos de categorías y movimientos existentes. La categoría automática se crea o reutiliza por hogar dentro de la transacción que registra el primer gasto, y su operación de sincronización usa el mecanismo normal de categorías de Economía. Las versiones anteriores pueden no presentar «Gasto de viaje» de la misma forma; la sincronización de movimientos conserva los identificadores y datos existentes.

## Información libre de los viajes

El apartado «Información» es independiente: contiene solo entradas ordenables de nombre y texto libre. No interpreta importes, no tiene vínculos con servicios o gastos y no debe crear ni modificar movimientos económicos. No convertir datos antiguos de servicios a este formato. Las entidades legacy se mantienen únicamente mientras sus dependencias técnicas sigan siendo necesarias; no recuperar el antiguo gestor de información como interfaz alternativa.
