# Modelo económico de Domestic y Viajes

## Decisión funcional permanente

Domestic registra, consulta y sigue la economía familiar. No es una herramienta de presupuestos ni de disciplina financiera. La familia dispone de una única bolsa común de ahorro acumulado; no se asigna dinero por adelantado a viajes, reformas, vehículos ni otros proyectos.

No añadir presupuestos de proyecto, márgenes, porcentajes de consumo, límites, fondos independientes ni objetivos de ahorro vinculados a un proyecto. La ausencia de una prohibición en una especificación posterior no revoca esta decisión.

## Costes de Viajes

La pantalla «Costes del viaje» informa de costes contratados, cantidades pagadas, pendientes y gastos adicionales ya registrados. Presenta las cantidades por moneda, sin sumarlas ni convertirlas entre monedas distintas. Un coste desconocido no se trata como cero; los totales conocidos se identifican como parciales cuando corresponde.

Los servicios contratados y los pagos declarados no generan por sí mismos movimientos en Economía. Los gastos adicionales independientes existentes se conservan y pueden consultarse, corregirse o eliminarse; su creación independiente permanece suspendida hasta una especificación de integración.

## Criterios para la integración económica futura

- La integración debe producir un único movimiento económico real, visible desde Viajes y Economía, clasificado como gasto extraordinario y vinculado al viaje.
- Contratar sin pagar no cambia el ahorro. Registrar un gasto o pagar un servicio reduce el ahorro por el importe efectivo; una devolución lo incrementa conforme a las reglas de devoluciones extraordinarias.
- Consultar un viaje no crea movimientos. Un mismo gasto no puede representarse dos veces.
- No pedir que un gasto del viaje se asigne al balance mensual ordinario o al ahorro; los gastos de viaje integrados se tratarán como extraordinarios.
- No convertir automáticamente los importes pagados históricos en gastos nuevos ni inventar fechas, origen de fondos o transacciones.
- La integración, el vínculo, las devoluciones y el tratamiento del historial requieren una especificación aprobada antes de implementarse.

## Compatibilidad histórica

Las columnas de presupuesto incorporadas en Room v59 se mantienen únicamente como campos legacy inertes para conservar datos previos y permitir leer payloads publicados. La aplicación no las muestra, calcula, edita ni emite en nuevos payloads. No eliminar estos campos ni sus valores mediante una migración destructiva.
