package com.majyd.casa.ui.trips

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.majyd.casa.ui.icons.DomesticIcon
import com.majyd.casa.ui.icons.DomesticIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.Locale

private const val DEFAULT_TILE_TEMPLATE = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
private const val DEFAULT_TILE_ATTRIBUTION = "© OpenStreetMap contributors"
private const val MAP_PREFERENCES = "domestic_map_provider"
private const val NOMINATIM_ENDPOINT = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&q="
private const val DOMESTIC_USER_AGENT = "Domestic/0.1.0 (https://github.com/danisanchezadev/domestic)"
private val lastSearchAt = AtomicLong(0L)
private val nominatimGate = kotlinx.coroutines.sync.Mutex()
private val nominatimClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()

private data class PlaceResult(val name: String, val latitude: Double, val longitude: Double)

@Composable
internal fun ActivityLocationPickerScreen(
    initialLatitude: Double?,
    initialLongitude: Double?,
    initialLabel: String,
    onBack: () -> Unit,
    onConfirm: (String, Double, Double) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf(initialLabel) }
    var query by remember { mutableStateOf(initialLabel) }
    var selected by remember {
        mutableStateOf(if (initialLatitude != null && initialLongitude != null) LatLng(initialLatitude, initialLongitude) else null)
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var results by remember { mutableStateOf<List<PlaceResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showProviderSettings by remember { mutableStateOf(false) }
    var tileTemplate by remember {
        mutableStateOf(context.getSharedPreferences(MAP_PREFERENCES, 0).getString("template", DEFAULT_TILE_TEMPLATE) ?: DEFAULT_TILE_TEMPLATE)
    }
    var attribution by remember {
        mutableStateOf(context.getSharedPreferences(MAP_PREFERENCES, 0).getString("attribution", DEFAULT_TILE_ATTRIBUTION) ?: DEFAULT_TILE_ATTRIBUTION)
    }
    val latestSelectionChange by rememberUpdatedState<(LatLng) -> Unit> {
        selected = it
        label = "${"%.5f".format(Locale.ROOT, it.latitude)}, ${"%.5f".format(Locale.ROOT, it.longitude)}"
    }

    LaunchedEffect(map, tileTemplate, attribution) {
        val currentMap = map ?: return@LaunchedEffect
        currentMap.setStyle(Style.Builder().fromJson(rasterStyle(tileTemplate, attribution))) { style ->
            val point = selected
            if (point != null) {
                currentMap.cameraPosition = CameraPosition.Builder().target(point).zoom(14.0).build()
            } else {
                currentMap.cameraPosition = CameraPosition.Builder().target(LatLng(20.0, 0.0)).zoom(2.0).build()
            }
        }
    }
    LaunchedEffect(map) {
        val currentMap = map ?: return@LaunchedEffect
        currentMap.addOnMapClickListener { point ->
            latestSelectionChange(point)
            currentMap.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(point, currentMap.cameraPosition.zoom.coerceAtLeast(12.0)))
            true
        }
    }
    LaunchedEffect(selected) {
        val point = selected ?: return@LaunchedEffect
        if (label.isBlank()) label = "${"%.5f".format(point.latitude)}, ${"%.5f".format(point.longitude)}"
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { DomesticIcon(DomesticIcons.Back, "Volver") }
            Text("Seleccionar ubicación", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            IconButton(onClick = { showProviderSettings = true }) { DomesticIcon(DomesticIcons.Settings, "Configurar proveedor del mapa") }
        }
        Text("Busca un lugar o pulsa el mapa. No se usa la ubicación del dispositivo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it.take(200) }, Modifier.weight(1f), label = { Text("Buscar lugar") }, singleLine = true)
            Button(onClick = {
                if (query.isBlank() || searching) return@Button
                searching = true
                error = null
                results = emptyList()
                scope.launch {
                    try {
                        results = searchPlaces(query)
                        if (results.isEmpty()) error = "No se encontraron lugares. Puedes elegir un punto del mapa."
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        error = failure.message ?: "No se pudo buscar el lugar. Comprueba la conexión."
                    } finally { searching = false }
                }
            }, enabled = query.isNotBlank() && !searching) {
                if (searching) CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp)
                else DomesticIcon(DomesticIcons.Search, "Buscar")
            }
        }
        Text("Búsqueda: Nominatim · © OpenStreetMap contributors. No envíes datos privados.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (results.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().height(132.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                results.forEach { result ->
                    TextButton(onClick = {
                        label = result.name
                        query = result.name
                        val point = LatLng(result.latitude, result.longitude)
                        selected = point
                        map?.let { current ->
                            current.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(point, 14.0))
                        }
                        results = emptyList()
                    }, modifier = Modifier.fillMaxWidth()) { Text(result.name, maxLines = 2) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val mapView = remember(context) {
                MapLibre.getInstance(context.applicationContext)
                HttpRequestUtil.setOkHttpClient(
                    OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(20, TimeUnit.SECONDS)
                        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", DOMESTIC_USER_AGENT).build()) }
                        .build(),
                )
                MapView(context).also { it.onCreate(null) }
            }
            DisposableEffect(mapView, lifecycleOwner) {
                var destroyed = false
                var started = false
                var resumed = false
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> { if (!started) { mapView.onStart(); started = true } }
                        Lifecycle.Event.ON_RESUME -> { if (!resumed) { mapView.onResume(); resumed = true } }
                        Lifecycle.Event.ON_PAUSE -> { if (resumed) { mapView.onPause(); resumed = false } }
                        Lifecycle.Event.ON_STOP -> { if (started) { mapView.onStop(); started = false } }
                        Lifecycle.Event.ON_DESTROY -> if (!destroyed) {
                            if (resumed) mapView.onPause()
                            if (started) mapView.onStop()
                            mapView.onDestroy()
                            destroyed = true
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) { mapView.onStart(); started = true }
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { mapView.onResume(); resumed = true }
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    if (!destroyed) {
                        if (resumed) mapView.onPause()
                        if (started) mapView.onStop()
                        mapView.onDestroy()
                    }
                }
            }
            AndroidView(factory = {
                mapView.apply {
                    getMapAsync { map = it }
                }
            }, modifier = Modifier.fillMaxSize())
            DomesticIcon(
                DomesticIcons.Location,
                "Punto seleccionado en el centro del mapa",
                Modifier.align(Alignment.Center).offset(y = (-16).dp).size(42.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Surface(Modifier.align(Alignment.BottomStart).padding(8.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .92f), shape = MaterialTheme.shapes.small) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Text(attribution, style = MaterialTheme.typography.labelSmall)
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/fixthemap"))) }
                    }) { Text("Informar de un problema del mapa") }
                }
            }
        }
        selected?.let { point ->
            OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth(), label = { Text("Nombre del lugar") }, singleLine = true)
            Text("La búsqueda se envía a Nominatim (OpenStreetMap). No introduzcas información privada.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(onClick = { onConfirm(label.trim(), point.latitude, point.longitude) }, enabled = label.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Usar ubicación") }
            }
        } ?: Text("Selecciona un punto del mapa o busca un lugar.", style = MaterialTheme.typography.bodySmall)
    }

    if (showProviderSettings) {
        var template by remember(tileTemplate) { mutableStateOf(tileTemplate) }
        var sourceAttribution by remember(attribution) { mutableStateOf(attribution) }
        AlertDialog(
            onDismissRequest = { showProviderSettings = false },
            title = { Text("Proveedor de mapas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(template, { template = it }, label = { Text("Plantilla HTTPS de teselas") }, supportingText = { Text("Debe incluir {z}, {x} y {y}.") })
                    OutlinedTextField(sourceAttribution, { sourceAttribution = it }, label = { Text("Atribución visible") })
                    Text("El proveedor puede tener límites y condiciones propios. No se descargan mapas en lote.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (template.startsWith("https://") && listOf("{z}", "{x}", "{y}").all(template::contains) && sourceAttribution.isNotBlank()) {
                        tileTemplate = template.trim()
                        attribution = sourceAttribution.trim()
                        context.getSharedPreferences(MAP_PREFERENCES, 0).edit().putString("template", tileTemplate).putString("attribution", attribution).apply()
                        showProviderSettings = false
                    }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showProviderSettings = false }) { Text("Cancelar") } },
        )
    }
}

private fun rasterStyle(template: String, attribution: String): String = JSONObject()
    .put("version", 8)
    .put("sources", JSONObject().put("domestic-raster", JSONObject().put("type", "raster").put("tiles", JSONArray().put(template)).put("tileSize", 256).put("attribution", attribution)))
    .put("layers", JSONArray().put(JSONObject().put("id", "domestic-raster-layer").put("type", "raster").put("source", "domestic-raster")))
    .toString()

private suspend fun searchPlaces(query: String): List<PlaceResult> = withContext(Dispatchers.IO) {
    nominatimGate.lock()
    try {
        val waitMillis = 1_000L - (System.currentTimeMillis() - lastSearchAt.get())
        if (waitMillis > 0) delay(waitMillis)
        lastSearchAt.set(System.currentTimeMillis())
        val encoded = URLEncoder.encode(query.trim(), Charsets.UTF_8.name())
        val request = Request.Builder().url(NOMINATIM_ENDPOINT + encoded).header("User-Agent", DOMESTIC_USER_AGENT).build()
        nominatimClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "El servicio de búsqueda no está disponible (${response.code})." }
            val body = response.body?.string().orEmpty()
            JSONArray(body).let { values ->
                (0 until values.length()).mapNotNull { index ->
                    val item = values.optJSONObject(index) ?: return@mapNotNull null
                    val lat = item.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
                    val lon = item.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
                    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
                    PlaceResult(item.optString("display_name"), lat, lon).takeIf { it.name.isNotBlank() }
                }
            }
        }
    } finally { nominatimGate.unlock() }
}
