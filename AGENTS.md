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
