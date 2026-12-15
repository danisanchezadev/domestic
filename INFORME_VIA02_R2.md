# VIA02-R2 - Estado de consolidacion

## Implementado

- La identidad estable de preparativos y equipaje de catalogo usa identificadores deterministas.
- Las operaciones de viaje, preparativos, equipaje, actividades y decisiones del catalogo conservan version, dispositivo y fecha para resolver conflictos deterministamente.
- La aplicacion de sincronizacion valida `householdId`, relacion con el viaje padre y tipo de entidad antes de persistir.
- Un viaje local de otro hogar no se sobrescribe y la operacion no se marca como aplicada.
- El borrado de viaje propaga borrado logico a sus entidades dependientes.
- Se incorpora migracion Room 44 a 45 y tabla `trip_catalog_decisions`.

## Verificacion

`compileDebugKotlin`, `testDebugUnitTest`, `compileDebugAndroidTestKotlin`, `assembleDebug`, `verifyStringEncoding` y `git diff --check` se ejecutan como comprobaciones del repositorio. La prueba conectada queda bloqueada si ADB no ofrece un dispositivo.

## Pendiente

- Ejecutar la secuencia completa en emulador y probar concurrencia real entre dos dispositivos.
- Validar en dispositivo la migracion sobre una base de datos real y la entrega de operaciones fuera de orden.
