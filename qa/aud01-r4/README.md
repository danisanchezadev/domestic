# Evidencias QA AUD01-R4

Este directorio contiene evidencias ligeras y reproducibles de la campaña AUD01-R4.

- `run-regression.ps1`: ejecuta la regresión Gradle y guarda un resumen ADB sin tocar datos del dispositivo.
- `evidence/`: capturas y salidas generadas durante una ejecución, sin credenciales ni datos personales.

La campaña usa `emulator-5554` explícitamente. El script no hace `wipe`, no desinstala la aplicación y no elimina bases de datos.
