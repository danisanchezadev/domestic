Dar asesoramiento directo y honesto. No dar la razón al usuario por sistema.

## Sistema de iconografía de Domestic

Reglas obligatorias para todos los módulos, incluido Viajes:

1. Phosphor Icons es la familia gráfica oficial.
2. Usar Duotone para módulos, secciones, categorías y tarjetas.
3. Usar Regular para navegación, acciones y controles. No usar otras variantes sin autorización.
4. Usar DomesticIcons y DomesticIcon en todo desarrollo nuevo.
5. No importar, declarar como dependencia ni usar Material Icons. No hay línea base ni excepciones temporales.
6. No introducir bibliotecas de iconos sin autorización.
7. No improvisar controles con emojis, caracteres Unicode decorativos ni otras familias de iconos.
8. Reutilizar primero los identificadores semánticos disponibles.
9. Obtener nuevos símbolos únicamente del repositorio oficial de Phosphor.
10. Convertirlos a vectores locales y registrarlos en el catálogo, nunca cargarlos por red.
11. Usar roles del tema o de la paleta semántica y comprobar verde, morado y ultramar en claro y oscuro.
12. Conservar las capas y transparencias Duotone.
13. Mantener la accesibilidad sin anuncios redundantes ni reducción de áreas táctiles.
14. Mantener tamaños y estilos coherentes con el contexto.
15. Conservar la licencia, autoría y versión; actualizar docs/ICONOGRAFIA.md.
16. No modificar iconos aprobados sin justificación vinculada a la intervención solicitada.

17. Los controles reutilizables recibirán DomesticIcons, no ImageVector ni IDs de recursos, cuando representen iconos funcionales. Solo DomesticIcons.kt asocia recursos y solo DomesticIcon.kt llama a Icon.
18. Fotografías, fondos, cabeceras ilustradas, imágenes de recetas, logotipos, contenido del usuario e indicadores nativos no son sustitutos de controles y conservan sus propios mecanismos.

Toda intervención de iconografía debe superar verifyIconography y verifyStringEncoding. No omitir los controles. Consultar docs/ICONOGRAFIA.md antes de ampliar el catálogo.

## Normas permanentes de calidad

Aplicar también `docs/Normas_calidad_para_AGENTS.md` y consultar `docs/Informe_calidad_aplicaciones_desarrolladas_con_IA.md` como referencias obligatorias. El informe contiene el catálogo detallado de 261 antipatrones, sus criterios de corrección, fuentes e IDs; puede citarse por ID en encargos y auditorías (por ejemplo, `F18`, `D11`, `S07` o `T02`). Consultar las secciones pertinentes a cada tarea, no leer mecánicamente todo el catálogo ni convertir cada cambio en una auditoría global.

Estas normas complementan, no sustituyen, la arquitectura, decisiones de producto, identidad visual y reglas específicas de Domestic. Ante una discrepancia relevante no eliminar ni reemplazar unilateralmente la decisión existente: exponer el conflicto y pedir resolución si afecta al alcance. Las observaciones del manual sobre Domestic son ejemplos, no una auditoría ni prueba de que el defecto exista actualmente.

### Aplicación progresiva

- Las funciones nuevas deben cumplir desde su concepción las normas pertinentes.
- Los cambios de funciones existentes aplican las normas relacionadas con el alcance solicitado; corregir antipatrones directamente vinculados cuando sea razonable.
- No reescribir funciones válidas solo para adaptarlas al estándar, hacer refactorizaciones globales sin autorización ni ampliar una tarea hasta convertirla en auditoría completa.
- Comunicar defectos críticos de seguridad, integridad de datos o funcionamiento según su gravedad y no ocultarlos para cerrar una entrega. Los problemas no críticos ajenos al alcance pueden registrarse para una intervención posterior.
- Preservar datos, migraciones y sincronización; no relajar permisos, tests, lint o validaciones para obtener un resultado positivo. No afirmar como implementado, probado o sincronizado lo que no se ejecutó o verificó.

### Protocolo por tarea

1. Leer estas instrucciones y las secciones aplicables de las dos referencias de calidad. Inspeccionar código real, consumidores, navegación, fuente de datos, convenciones y estado del repositorio antes de editar.
2. Recapitular brevemente objetivo, problema confirmado o hipotético, alcance, restricciones, comportamiento que debe conservarse y criterio observable de aceptación.
3. Identificar los IDs de antipatrones pertinentes y las decisiones que afecten a negocio, navegación, datos, seguridad o diseño. Consultar al usuario si falta una decisión material; no convertir suposiciones de riesgo en requisitos.
4. Elegir la solución mínima completa coherente con Domestic. Reutilizar componentes y reglas correctos; corregir la causa, no solo el síntoma. Evitar funciones ficticias, fixtures en producción, duplicar fuentes de verdad, dependencias inventadas, abstracciones gratuitas y código muerto.
5. Completar el recorrido aplicable: acción, validación, persistencia, estado de error/éxito, recuperación, navegación y efectos en consumidores. Considerar accesibilidad, adaptación, concurrencia, seguridad y rendimiento en proporción al riesgo.
6. Ejecutar verificaciones proporcionales al cambio y revisar diff/codificación. Verificar la interfaz real si el cambio es visual; persistencia, migraciones, sincronización y seguridad si se afectan. No modificar pruebas para esconder defectos.
7. Informar con honestidad el resultado, cambios relevantes, validaciones críticas, limitaciones, riesgos y decisiones pendientes. No enumerar éxitos rutinarios sin valor ni declarar comprobaciones no ejecutadas.

### Criterios operativos

- Distinguir carga, vacío, error, permiso ausente, offline, guardado local, sincronización pendiente/confirmada y conflicto cuando sean estados aplicables; un fallo temporal no debe borrar el último dato válido.
- Mantener una fuente de verdad para reglas, contadores y listas. Usar persistencia durable, transacciones, identidades estables, versionado/idempotencia y migraciones no destructivas donde corresponda.
- Proteger recursos y datos: autorización en la capa confiable, privilegio mínimo, validación de entradas, límites de tamaño/frecuencia, cancelación estructurada y tratamiento seguro de archivos. La red local no es una frontera de confianza.
- Respetar unidades escalables y layouts adaptables; en Android conservar objetivos táctiles de al menos 48 dp para controles, nombres/estados accesibles, contraste y comportamiento con texto ampliado, teclado e insets según aplique. No comunicar estados solo mediante color.
- No añadir pruebas, documentos, capas o automatizaciones por volumen. Priorizar integridad y seguridad (P0), regresiones funcionales/accesibilidad grave (P1), deuda y fricción relevantes (P2), y preferencias/refinamientos (P3). Ninguna puntuación compensa un P0 abierto.
- Estado final permitido: `CONSEGUIDO`, `PARCIAL`, `BLOQUEADO` o `NO VERIFICADO`, según alcance y evidencia real. Compilar no demuestra por sí solo el comportamiento.

### Proporcionalidad de seguridad y prioridades de Domestic

- Domestic es una aplicación de uso personal y familiar, con almacenamiento local y sincronización por Wi-Fi, sin servicios en la nube. Priorizar el desarrollo funcional y la experiencia de usuario, aplicando medidas de seguridad proporcionadas a este contexto.
- No iniciar mecanismos adicionales de seguridad, autenticación criptográfica individual por dispositivo ni cambios al sistema de emparejamiento sin una especificación explícita del usuario. Mantener las salvaguardas existentes y no degradar la seguridad deliberadamente.
- Documentar de forma veraz las limitaciones de seguridad y distinguir autorización del hogar de identidad individual del dispositivo. No presentar ARC03 como cerrada mientras sus criterios de aceptación sigan pendientes.
- El estado parcial de ARC03 no bloquea el desarrollo de nuevas funcionalidades autorizadas. ARC04 queda aplazada hasta una nueva especificación.
- No iniciar funcionalidades adicionales fuera de la especificación de trabajo activa.
