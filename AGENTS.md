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

### Continuidad de decisiones consolidadas

Toda nueva funcionalidad debe respetar, reutilizar y conservar las decisiones visuales, arquitectónicas y funcionales previamente consolidadas en Domestic. La falta de una indicación en un prompt nuevo no autoriza a sustituir, ignorar ni reinterpretar una decisión existente. Las instrucciones actuales complementan las reglas consolidadas; solo las sustituyen si lo indican expresamente. Si hay una contradicción relevante, detener la decisión que alteraría lo aprobado y comunicarla antes de cambiarlo.

Precedencia de trabajo:

1. Requisitos expresos de la intervención actual.
2. Decisiones funcionales y visuales previamente aprobadas por el usuario.
3. Sistemas y componentes consolidados de Domestic.
4. Normas permanentes de AGENTS.md y documentos asociados.
5. Decisiones técnicas nuevas necesarias para implementar lo anterior.

El tema activo y las preferencias de presentación son restricciones permanentes de cada pantalla y componente nuevo; consumir roles semánticos existentes en vez de fijar la familia cromática del módulo. Revisar componentes compartidos adecuados antes de crear alternativas. Una regresión confirmada no se acepta porque una función aislada compile o parezca funcionar; corregirla o documentarla como limitación pendiente antes de declarar el trabajo completo.

Antes de implementar, identificar sistemas y componentes aplicables, comportamientos que deben conservarse y consumidores de cualquier pieza compartida. Durante la implementación, reutilizar esos sistemas, mantener tema, iconografía, componentes, navegación, datos y reglas, y evitar soluciones paralelas o cambios ajenos al alcance. Antes de entregar, verificar la función nueva, los comportamientos anteriores afectados, las variantes de tema pertinentes y la interfaz real cuando haya dispositivo disponible. Aplicar este protocolo proporcionalmente; no convertir un cambio menor en una auditoría general.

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

### Modelo económico permanente

- Domestic registra y consulta la economía familiar; no planifica presupuestos ni impone disciplina financiera.
- Existe una única bolsa común de ahorro acumulado. No crear presupuestos, fondos, límites de gasto ni objetivos de ahorro asociados a viajes, reformas, vehículos u otros proyectos, aunque el campo parezca opcional o reciba otro nombre.
- «Gastos del viaje» registra únicamente gastos efectivos conforme a la sección «Viajes y gastos efectivos»; no presenta compromisos, pagos pendientes ni presupuestos.
- Contratar un servicio no afecta por sí solo al ahorro. Los movimientos financieros reales y su vínculo con Viajes se implementarán únicamente con una especificación aprobada; nunca convertir automáticamente pagos históricos en movimientos ni duplicar un gasto.
- No interpretar el silencio de una especificación como autorización para añadir presupuestos o asignaciones previas.

### Viajes y gastos efectivos

- «Gastos del viaje» registra y consulta exclusivamente gastos efectivos. No gestiona reservas, compromisos, pagos pendientes, presupuestos ni objetivos asociados al viaje.
- El formulario de gasto tiene únicamente Concepto, Importe y Fecha. Los nuevos gastos se registran en euros, en céntimos enteros, con fecha efectiva no posterior a hoy y categoría automática «Gasto de viaje» con identidad estable por hogar.
- El listado se ordena por fecha efectiva descendente, muestra concepto, importe y acción de lápiz. El total aparece en una única fila y se deriva de movimientos efectivos mediante las reglas centrales de devoluciones de Economía, sin depender del periodo de acumulación del ahorro.
- El borrado se inicia desde edición, exige confirmación y mantiene el tombstone/versionado y las validaciones económicas. No existe una interfaz específica de devoluciones en Gastos del viaje; conservar intacto el mecanismo general de Economía y el efecto de devoluciones históricas.
- Economía es la única fuente de verdad financiera. Un gasto del viaje tiene un solo movimiento económico extraordinario asociado; no crear una tabla financiera duplicada ni operaciones compensatorias. El balance mensual ordinario no cambia.
- Los importes históricos extranjeros conservan su moneda de origen. Solo se muestra/suma como euros el importe efectivo EUR persistido; no reinterpretar el valor fuente ni inventar conversiones.
- Los compromisos, servicios y gastos adicionales legacy pueden conservarse por integridad y compatibilidad, pero no se exponen como gestor activo de Gastos del viaje ni se convierten automáticamente en movimientos.
- Información es texto libre independiente de Economía y Gastos del viaje; no vincular ni derivar gastos a partir de sus entradas.
- La navegación principal debe ser jerárquica y predecible. No añadir accesos cruzados redundantes.
- La protección de Economía mediante clave de acceso queda pendiente de una especificación futura. No implementar PIN, contraseña, biometría ni bloqueo de sesión anticipadamente.
- Una configuración general de moneda en Economía es una posibilidad futura, no un requisito aprobado.

### Información libre de los viajes

- El apartado Información de cada viaje es una lista ordenable de entradas de texto libre con únicamente Nombre e Información. No categorizar ni interpretar su contenido, aunque el usuario escriba importes, fechas, contactos o reservas.
- Información no consulta ni modifica Economía, Gastos del viaje, ahorro, balance mensual o servicios contratados.
- No añadir plantillas ni convertir registros históricos de servicios en entradas. Los datos técnicos legacy que sigan sosteniendo pagos, documentos, itinerarios o sincronización se conservan sin exponerlos como el antiguo apartado Información; su retirada requiere una revisión de dependencias propia.
- Los accesos rápidos de reservas y alojamiento están retirados. No reintroducirlos como rutas alternativas a información de servicios.

### Continuidad visual y navegación de Viajes

- Home es la referencia visual consolidada de Domestic. Las pantallas nuevas o modificadas de Viajes deben conservar su lenguaje de color temático, fondos, superficies, espaciado y jerarquía, sin copiar su distribución funcional ni modificar Home.
- Las tarjetas del listado de Viajes presentan fechas como `dd/MM/yyyy`. La acción Nuevo viaje vive en el icono + de la cabecera; no duplicarla con otra tarjeta o botón independiente.
- Ocultar por completo las secciones de Viajes sin elementos. El estado general sin viajes conserva la cabecera y una única indicación vacía. No confundir carga o error con ausencia de datos.
- La ficha de viaje no tiene panel ni preferencias de accesos rápidos. Hoy abre el día actual del itinerario y no necesita un segundo botón «Itinerario completo».
- Información usa la carátula personalizada cuando está disponible y permite reordenar manualmente las entradas; el orden persiste y se sincroniza. No sobrescribir una edición optimista con una emisión obsoleta ni informar éxito antes de confirmar la persistencia.

### Alcance definitivo de Viajes

- VIA15 está cancelada definitivamente. Domestic no incorpora un diario de viajes, álbum de recuerdos ni funciones retrospectivas adicionales. No reintroducirlos con otro nombre sin autorización expresa.
- Los viajes finalizados se conservan en Realizados con su ficha y apartados operativos existentes. No generar álbumes, cronologías, mapas de lugares visitados, estadísticas retrospectivas, aniversarios ni notificaciones de viajes anteriores.
- Conservar carátulas, fotografías operativas de actividades, notas del itinerario, Información, preparación, equipaje, gastos y documentos cuando tengan una finalidad operativa o sean necesarios para integridad y compatibilidad.

### Planes

- Planes es un dominio independiente de Viajes y representa actividades familiares de un solo día. No almacenar un plan como un viaje ni reutilizar sus entidades para aparentar equivalencia.
- Los estados Hoy, Próximos y Realizados derivan de la fecha local; no requieren estado persistido ni trabajos periódicos.
- La ficha integra una lista opcional de preparación manual y un itinerario de actividades. No añadir equipaje, reservas estructuradas, costes, presupuestos, recordatorios, diarios ni funciones retrospectivas.
- Agenda, cuando se active para un plan, debe presentar una proyección del plan original, nunca una copia editable que se convierta en segunda fuente de verdad.
- Las carátulas deben reutilizar el almacenamiento seguro existente y mantener referencias independientes de las carátulas de Viajes. No declarar sincronización de archivos que no esté implementada y verificada.

### Protocolo permanente de finalización de código móvil

- Toda intervención que modifique código Android termina con validación de compilación, APK debug construido desde el código final, commit y push a GitHub, y verificación del SHA remoto cuando el repositorio tenga remoto configurado.
- Comprobar el emulador habitual y los dispositivos ADB autorizados. Reutilizar el emulador si ya está activo; si está detenido, intentar iniciarlo y lanzar la app durante o después de la compilación, manteniéndolo abierto cuando sea viable.
- No borrar datos, hacer wipe, restablecer dispositivos ni terminar procesos del emulador/ADB de forma indiscriminada para recuperar el entorno. Usar pasos no destructivos y acotados.
- Si ADB, la instalación o el lanzamiento siguen bloqueados, completar las verificaciones ejecutables, documentar el error observado y distinguir expresamente APK generado, app instalada y app lanzada. No afirmar lanzamiento sin evidencia.
- El APK entregado debe corresponder al commit publicado, sin diferencias funcionales locales no incluidas. Revisar `git status` y excluir modificaciones locales ajenas sin descartarlas.
