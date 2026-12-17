package com.majyd.casa.ui.navigation

import com.majyd.casa.data.model.DashboardCard
import com.majyd.casa.ui.icons.DomesticIcons

sealed class AppDestination(
    val route: String,
    val title: String,
    val icon: DomesticIcons,
    val summary: String,
) {
    data object Home : AppDestination("home", "Inicio", DomesticIcons.Home, "Resumen doméstico")
    data object Shopping : AppDestination("shopping", "Compra", DomesticIcons.Shopping, "Listas y productos")
    data object Tasks : AppDestination("tasks", "Tareas", DomesticIcons.Tasks, "Tareas domésticas")
    data object Calendar : AppDestination("calendar", "Agenda", DomesticIcons.Calendar, "Citas y eventos")
    data object Dishes : AppDestination("dishes", "Mis platos", DomesticIcons.RecipeBook, "Catalogo de platos")
    data object RecipeBook : AppDestination("recipe_book", "Recetario", DomesticIcons.RecipeBook, "Catalogo de recetas")
    data object WeeklyMenu : AppDestination("menu", "Menú", DomesticIcons.WeeklyMenu, "Plan semanal")
    data object Plans : AppDestination("plans", "Planes", DomesticIcons.Plans, "Películas y experiencias")
    data object Trips : AppDestination("trips", "Viajes", DomesticIcons.Trips, "Preparación de viajes")
    data object Appliances : AppDestination("appliances", "Hogar", DomesticIcons.Household, "Electrodomésticos y mantenimiento")
    data object Contacts : AppDestination("contacts", "Contactos", DomesticIcons.Contacts, "Contactos importantes")
    data object Economy : AppDestination("economy", "Economia", DomesticIcons.Economy, "Ingresos, gastos y ahorro")
    data object Trash : AppDestination("trash", "Papelera", DomesticIcons.Delete, "Elementos eliminados")
    data object Sync : AppDestination("sync", "Sincronización", DomesticIcons.Sync, "Estado local y pareado")
    data object Settings : AppDestination("settings", "Ajustes", DomesticIcons.Settings, "Preferencias y personas")
    data object Search : AppDestination("search", "Búsqueda", DomesticIcons.Search, "Búsqueda global")
}

val moduleDestinations = listOf(
    AppDestination.Shopping,
    AppDestination.Tasks,
    AppDestination.Calendar,
    AppDestination.WeeklyMenu,
    AppDestination.RecipeBook,
    AppDestination.Plans,
    AppDestination.Trips,
    AppDestination.Appliances,
    AppDestination.Contacts,
    AppDestination.Economy,
    AppDestination.Settings,
)

fun DashboardCard.toDestination(): AppDestination = when (this) {
    DashboardCard.SHOPPING -> AppDestination.Shopping
    DashboardCard.TASKS -> AppDestination.Tasks
    DashboardCard.CALENDAR -> AppDestination.Calendar
    DashboardCard.WEEKLY_MENU -> AppDestination.WeeklyMenu
    DashboardCard.RECIPE_BOOK -> AppDestination.RecipeBook
    DashboardCard.PLANS -> AppDestination.Plans
    DashboardCard.TRIPS -> AppDestination.Trips
    DashboardCard.HOME -> AppDestination.Appliances
    DashboardCard.CONTACTS -> AppDestination.Contacts
    DashboardCard.ECONOMY -> AppDestination.Economy
    DashboardCard.TRASH -> AppDestination.Trash
    DashboardCard.SYNC -> AppDestination.Sync
    DashboardCard.SETTINGS -> AppDestination.Settings
}
