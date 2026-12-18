# ICO02 | Migración a Phosphor

Base: d06475e82cf33e7a4182918b337ab506c81f2eca. [Catálogo y licencia](docs/ICONOGRAFIA.md).
Recuento de sitios de selección del símbolo, no del número de veces que se repite una fila. No se cuentan comentarios ni el renderizador de cada componente reutilizable.

| Archivo | Sitios | Material anterior |
|---|---:|---|
| [CalendarScreen.kt](app/src/main/java/com/majyd/casa/ui/calendar/CalendarScreen.kt) | 11 | ArrowBack, Settings, Add, Delete, Place, Restore |
| [CalendarSettingsScreen.kt](app/src/main/java/com/majyd/casa/ui/calendar/CalendarSettingsScreen.kt) | 5 | ArrowBack, CalendarMonth, Remove, Add, Info |
| [RecipeCard.kt](app/src/main/java/com/majyd/casa/ui/components/RecipeCard.kt) | 5 | Restaurant, Timer, People, Edit, Delete |
| [ContactsScreen.kt](app/src/main/java/com/majyd/casa/ui/contacts/ContactsScreen.kt) | 5 | ArrowBack, Edit, Add, Phone |
| [DishesScreen.kt](app/src/main/java/com/majyd/casa/ui/dishes/DishesScreen.kt) | 19 | ArrowBack, Add, Search, Delete, Restaurant, CameraAlt, Edit, Remove |
| [EconomyHistoryScreen.kt](app/src/main/java/com/majyd/casa/ui/economy/EconomyHistoryScreen.kt) | 5 | ArrowBack, ChevronLeft, ChevronRight |
| [EconomyMovementScreens.kt](app/src/main/java/com/majyd/casa/ui/economy/EconomyMovementScreens.kt) | 4 | ArrowBack, FilterList |
| [EconomyScreen.kt](app/src/main/java/com/majyd/casa/ui/economy/EconomyScreen.kt) | 6 | ArrowBack, Settings, ChevronLeft, ChevronRight, HelpOutline, MoreVert |
| [EconomySettingsScreens.kt](app/src/main/java/com/majyd/casa/ui/economy/EconomySettingsScreens.kt) | 6 | ArrowBack, Add, Edit, Delete |
| [SettingsScreen.kt](app/src/main/java/com/majyd/casa/ui/settings/SettingsScreen.kt) | 13 | Group, Home, Wifi, Palette, Tune, Edit, Link, Delete, ContentCopy, ArrowUpward, ArrowDownward |
| [ShoppingScreen.kt](app/src/main/java/com/majyd/casa/ui/shopping/ShoppingScreen.kt) | 4 | ArrowBack, AddAPhoto, Edit, Delete |
| [SyncScreen.kt](app/src/main/java/com/majyd/casa/ui/sync/SyncScreen.kt) | 4 | ArrowBack, Sync, Link |
| [TasksScreen.kt](app/src/main/java/com/majyd/casa/ui/tasks/TasksScreen.kt) | 6 | ArrowBack, Restore, Delete, Edit |
| [TripsScreen.kt](app/src/main/java/com/majyd/casa/ui/trips/TripsScreen.kt) | 21 | ArrowBack, Add, Map, Edit, Delete, TaskAlt, Luggage, Place, Check, CalendarMonth, People |
| [WeeklyMenuScreen.kt](app/src/main/java/com/majyd/casa/ui/weeklymenu/WeeklyMenuScreen.kt) | 4 | ArrowBack, Restaurant |

Total: 118 (109 selecciones Material y nueve controles de texto). Línea base: 192 entradas en 15 archivos a cero. Sin cambios en la tarea de control, dependencias, esquema, preferencias, protocolo ni rutas. Viajes no incorpora funcionalidades.

## Equivalencias

| Anterior | DomesticIcons |
|---|---|
| ArrowBack | Back |
| Settings | Settings |
| Add | Add o Save (guardar categoría) |
| Delete | Delete |
| Place | Location |
| Restore | Restore |
| CalendarMonth | Calendar |
| Remove | Remove |
| Info | Information |
| Restaurant | Lunch |
| Timer | Timer |
| People | People |
| Edit | Edit |
| Phone | Phone |
| Search | Search |
| CameraAlt | AttachImage |
| ChevronLeft | ChevronLeft |
| ChevronRight | ChevronRight |
| FilterList | Filter |
| HelpOutline | Help |
| MoreVert | More |
| Group | Groups |
| Home | Home (nombre), Household (gestión) |
| Wifi | Wifi |
| Palette | Appearance |
| Tune | Dashboard |
| Link | Link |
| ContentCopy | Copy |
| ArrowUpward | MoveUp |
| ArrowDownward | MoveDown |
| AddAPhoto | AttachImage |
| Sync | Sync |
| Map | Map |
| TaskAlt | Tasks |
| Luggage | Trips |
| Check | Confirm |
| Flechas de mes / volver | ChevronLeft, ChevronRight / Back |
| Triángulos de Tareas | Collapse, Expand |
| Signos de Viajes | Add, Remove, Restore (sin revisar) |

Se han añadido 19 XML y actualizado arrow-left y caret-right para RTL. La tabla de [ICONOGRAFIA.md](docs/ICONOGRAFIA.md) detalla cada símbolo, XML y variante. Se han contrastado los SVG con los hashes de Git de Phosphor y las rutas de los vectores con los trazados originales. El catálogo DomesticIcons.kt contiene 49 identificadores y 48 recursos, 20 Duotone. El tono Ink se usa para la lupa y la flecha sobre fondos que siguen claros en modo oscuro.

## Evidencia

[Comparativa](qa/ico02-preview.png). [Prueba instrumentada](app/src/androidTest/java/com/majyd/casa/ui/icons/ModuleIconTest.kt). Los PNG se generan con el argumento de instrumentación ico02=true. Android 16, Medium Phone API 36 de solo lectura, ventanas Compose de 400 y 320 dp, fuentes 100 % y 120 %. Las capturas del catálogo usan el primario de cada tema en una sola sesión; las pantallas usan sus roles reales, no seis réplicas de cada formulario.

[shopping](qa/ico02-shopping.png) · [create](qa/ico02-create.png) · [tasks](qa/ico02-tasks.png) · [calendar](qa/ico02-calendar.png) · [calendar-settings](qa/ico02-calendar-settings.png) · [contacts](qa/ico02-contacts.png) · [recipe_book](qa/ico02-recipe_book.png) · [menu](qa/ico02-menu.png) · [economy](qa/ico02-economy.png) · [trips](qa/ico02-trips.png) · [settings](qa/ico02-settings.png) · [sync](qa/ico02-sync.png) · [help](qa/ico02-help.png) · [contact-form](qa/ico02-contact-form.png) · [trip-form](qa/ico02-trip-form.png) · [GREEN-false](qa/ico02-GREEN-false.png) · [PURPLE-false](qa/ico02-PURPLE-false.png) · [ULTRAMAR-false](qa/ico02-ULTRAMAR-false.png) · [GREEN-true](qa/ico02-GREEN-true.png) · [PURPLE-true](qa/ico02-PURPLE-true.png) · [ULTRAMAR-true](qa/ico02-ULTRAMAR-true.png)

Se probaron la entrada por ruta y el retorno, creación de lista sin guardar, acceso a ajustes de Agenda y al catálogo desde Menú, cambios de mes en Agenda y Economía, ayuda de liquidez, apertura y cancelación del contacto, categorías de contactos y formulario de Viajes. HomeIconTest comprueba por separado los destinos solicitados desde Inicio. Los callbacks se compararon en el diff. No se probaron extremo a extremo todas las operaciones con datos, la captura y selección de fotos, llamadas, sincronización entre dos terminales, TalkBack ni una sesión RTL. En 320 dp y fuente ampliada se parte el título de Tareas; también se observa bajo contraste de textos sobre ilustraciones claras en oscuro. No se han rediseñado esos textos.
