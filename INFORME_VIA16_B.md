# VIA16-B — Ahorro acumulado automático

## Resultado

Implementación funcional integrada. La validación unitaria e instrumentada pasó; la revisión manual se realizó en `Medium_Phone_API_36.0` con un hogar sintético y confirmó configuración del saldo inicial y apertura del desglose. La matriz visual completa de los seis temas/modos no se inspeccionó manualmente.

## Comportamiento

- El saldo acumulado se calcula como saldo inicial más balances ordinarios desde el mes de referencia, inclusive, hasta el mes anterior al actual. Los balances conservan ingresos menos gastos menos inversiones; un balance negativo resta del acumulado.
- El mes actual y los futuros quedan fuera. El cálculo se refresca al cambiar mes, al volver a primer plano y cuando cambian movimientos/settings por edición, borrado lógico o sincronización.
- La configuración no es ambigua: referencia nula significa no configurado; saldo cero con referencia es una configuración válida.
- El detalle muestra saldo inicial, referencia, meses cerrados relevantes y el resultado; no persiste el total derivado.
- No se añadieron trabajos programados, alarmas ni entradas correctivas.

## Persistencia y sincronización

- Room sube de versión 56 a 57 mediante migración no destructiva. Los hogares existentes quedan sin configurar y conservan sus datos anteriores.
- La configuración inicial se almacena en settings compartidos y viaja por la operación existente de ajustes de Economía. Payloads antiguos que no incluyen el nuevo estado lo preservan en el dispositivo receptor; payloads nuevos lo aplican.
- No se añadieron operaciones de aportación/retiro ni se modificó el protocolo general.

## Verificación

- `testDebugUnitTest`: pasó, 144 tests. Incluye meses incluidos/excluidos, año límite, balances negativos/cero, correcciones retroactivas y cambio de mes.
- Android instrumentado en `Medium_Phone_API_36.0`: 23 tests de migración, agregación Room y compatibilidad/aplicación de sync; 0 fallos.
- Revisión manual en AVD: pantalla principal de Economía, configuración de saldo inicial sintético de 10.000,00 €, y desglose con mes de referencia y ausencia de balances cerrados. No se usaron datos personales.
- `verifyThemeIntegration` y `verifyStringEncoding`: pasaron.
- `lintDebug`: pasó. Lint reporta 88 advertencias del proyecto, sin errores bloqueantes (incluye avisos de dependencias/configuración existentes).
- `assembleDebug`: pasó al final; APK en `app/build/outputs/apk/debug/app-debug.apk` (78,208,517 bytes).
- `git diff --check`: sin errores; Git solo mostró avisos de conversión de fin de línea LF/CRLF.

## Alcance no incluido

No se integró el ahorro con Viajes ni con otras funcionalidades de VIA16-A; esa integración queda fuera de VIA16-B. La comprobación visual manual de seis variantes temáticas no se realizó.
