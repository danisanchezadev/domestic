# Progreso AUD01-R4

## Inicio

- Prompt AUD01-R4 leido.
- Room actual: 48.
- Informes R1, R2 y R3 conservados sin modificar.
- No se ha hecho commit ni push.

## Estado actual

Fases 1, 2, 6, 8, 11 y 13 ejecutadas en el entorno disponible. Room permanece en version 48.

## Hallazgos corregidos

- AUD01.31: `MIGRATION_47_48` retiraba indices unicos despues de normalizar claves. Se cambiaron las operaciones para retirar indices antes de cualquier `UPDATE` que pueda crear duplicados.
- AUD01.32: la reconciliacion eliminaba marcadores cuando la fila pertenecia a otro hogar. Ahora los marcadores solo se eliminan si la reparacion se ha encolado, la fila ya no existe o la entidad es desconocida; una excepcion hace rollback de la transaccion.
- AUD01.33: se revisaron los flujos de viajes; mantienen el ultimo estado valido y notifican el error. No se reprodujo un defecto adicional en otros ViewModels.
- AUD01.33 ampliado: los flujos de viajes reintentan fallos recuperables de forma acotada y las pruebas verifican recuperacion y terminacion sin bloqueo.
- AUD01.34: se anadieron pruebas del resolvedor con version, fecha, dispositivo, empates y orden estable.

## Pruebas anadidas/ampliadas

- Migracion Room 47 con claves activas incorrectas, duplicados, claves nulas, filas borradas e hijos de viajes borrados.
- `testDebugUnitTest`: 33 tests superados.
- `connectedDebugAndroidTest` en telefono: 42 detectados, 42 superados y 2 pruebas E2E omitidas por peer/token.
- Segundo AVD iniciado sin borrar datos: la suite general pasa salvo `EconomyResponsiveTest`, que falla solo en el tablet con `No compose hierarchies found`; el telefono pasa ese test.
- Suite final en telefono: 42 detectados, 40 ejecutados y superados, 2 E2E omitidos y 0 fallidos; incluye dos Room independientes para convergencia de sincronizacion.
- Volumen sintetico aislado: 10/100/500/1000/5000 registros y 2000 operaciones reproducibles con semilla `0xD03571CL`.
- Resistencia completada: 60 minutos, 360 muestras de memoria y 360 de CPU, sin crashes.
- Regresion limpia, APK final, instalacion y diez arranques en frio del telefono: superados.
- `git diff --check`: superado; solo avisos de finales de linea de Git.

## Bloqueos

- E2E de sincronizacion real requiere un peer/servidor y token no disponibles.
- El AVD `Medium_Tablet` no mantiene la jerarquia Compose del test de responsive; no se ha ocultado ni desactivado el test.
