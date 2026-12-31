# Modelo económico de Domestic y Viajes

## Decisión funcional permanente

Domestic registra y consulta la economía familiar. No planifica presupuestos ni impone disciplina financiera. Existe una única bolsa común de ahorro acumulado; no se asigna dinero por adelantado a viajes, reformas, vehículos ni otros proyectos.

No añadir presupuestos de proyecto, márgenes, porcentajes de consumo, límites, fondos independientes ni objetivos de ahorro vinculados a un proyecto. Los objetivos y mínimos de liquidez mensual aprobados en Economía son independientes y se conservan.

## Viajes y gastos efectivos

«Gastos del viaje» es un apartado principal de la ficha de cada viaje, disponible en preparación, en curso y realizado. La navegación debe ser jerárquica y predecible; no duplicar el acceso en menús secundarios ni preferencias de accesos rápidos. Las acciones contextuales sobre un servicio o gasto pueden permanecer.

Economía es la fuente de verdad de cada movimiento efectivo. Viajes consulta los movimientos vinculados mediante identificadores estables y conserva snapshots para que su procedencia siga siendo identificable si se elimina lógicamente el viaje o servicio. Contratar un servicio no crea movimiento. Pagos, gastos adicionales y devoluciones reales son gastos extraordinarios; no alteran el balance mensual ordinario.

Cada operación efectiva se representa una sola vez. No crear movimientos al consultar o sincronizar servicios antiguos. No convertir importes pagados declarados ni gastos adicionales históricos en movimientos automáticamente. Su regularización requiere una acción explícita e idempotente. El contador `legacyPaidReconciledMinor` es legado: la parte regularizada se deriva de movimientos activos que declaran `legacyServicePaidMinor`.

Una cancelación elimina el compromiso pendiente pero no borra pagos reales ni registra una devolución. Una devolución solo existe al registrar el reembolso recibido y permanece enlazada al movimiento original. El coste neto aplica las reglas centrales de validación y tope de devoluciones de Economía, sin excluir movimientos por la fecha de referencia del ahorro.

## Moneda

Todos los nuevos gastos, pagos, devoluciones y compromisos económicos de Viajes se registran en EUR, en céntimos enteros. El importe de Viajes coincide exactamente con los céntimos contabilizados por Economía. No se piden moneda original, equivalencia, tipo de cambio ni importe extranjero; no se consulta conversión externa.

Los datos históricos no EUR se conservan sin conversión y se presentan separados, nunca como si fueran euros. Una corrección debe ser explícita y no inventar una equivalencia. No convertir un servicio que tenga pagos históricos declarados o movimientos asociados. Los campos físicos de moneda y payload permanecen por compatibilidad con datos y versiones publicados.

## Resumen

- Servicios activos: coste contratado conocido; pagos netos efectivos más pago histórico declarado no regularizado; pendiente calculado sin duplicar esa historia.
- Servicios cancelados: pendiente cero; los pagos efectivos y devoluciones se cuentan una sola vez como coste del viaje.
- Gastos adicionales: movimientos económicos vinculados netos de devoluciones. Los registros legacy no vinculados se muestran como pendientes de regularización y no como movimientos efectivos.
- Importes desconocidos, historiales no regularizados y devoluciones inválidas o temporalmente incompletas deben indicarse como parciales, no como cero ni como sincronizados.
- No persistir sumas derivadas ni comparar el coste con presupuestos.

## Persistencia y compatibilidad

Room v60 conserva las migraciones publicadas y los campos legacy de presupuesto de v59 como datos inertes. No se muestran, calculan, editan ni emiten en nuevos payloads. No eliminar datos ni migrar destructivamente.

Los movimientos económicos sobreviven al borrado lógico del viaje o servicio y conservan snapshots. La sincronización de Viajes y Economía conserva identidad, hogar, versionado, tombstones e idempotencia. Para la experiencia completa ambos dispositivos deben usar una versión compatible.

La protección de Economía mediante clave de acceso queda pendiente de una intervención posterior; no implementar autenticación, PIN, biometría ni bloqueo de sesión sin esa especificación. Una configuración general de moneda es solo una posibilidad futura.

## Información libre de los viajes

El apartado «Información» es independiente: contiene solo entradas ordenables de nombre y texto libre. No interpreta importes, no tiene vínculos con servicios o gastos y no debe crear ni modificar movimientos económicos. No convertir datos antiguos de servicios a este formato. Las entidades legacy se mantienen únicamente mientras sus dependencias técnicas sigan siendo necesarias; no recuperar el antiguo gestor de información como interfaz alternativa.
