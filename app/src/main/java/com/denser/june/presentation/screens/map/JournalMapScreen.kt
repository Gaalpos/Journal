package com.denser.june.presentation.screens.map

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.domain.model.enums.MapStyleProvider
import com.denser.june.core.domain.model.enums.MapTheme
import com.denser.june.core.domain.preferences.JournalPreferences
import com.denser.june.presentation.components.*
import com.denser.june.presentation.components.journal.JournalCard
import com.denser.june.presentation.navigation.AppNavigator
import com.denser.june.presentation.navigation.Route
import com.denser.june.presentation.plus.LocalIsPlus
import com.denser.june.presentation.theme.LocalInternetAllowed
import com.denser.june.presentation.utils.MapAccentColorizer
import com.denser.june.presentation.utils.MapProviderUtils
import com.denser.june.presentation.utils.TimelineMapUtils
import com.denser.june.presentation.utils.safeHorizontalInsetsPadding
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val PLACES_SOURCE = "journal-map-places"
private const val DOTS_LAYER = "journal-map-dots"
private const val LABELS_LAYER = "journal-map-labels"
private const val CLUSTERS_SOURCE = "journal-map-clusters"

/**
 * Every entry with a location on one map. Each place gets a dot, plus a name label when
 * there is room for it (places with more entries win). Tapping a place lists its entries.
 */
@Composable
fun JournalMapScreen(viewModel: JournalMapVM = koinViewModel()) {
    val navigator = koinInject<AppNavigator>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val places = uiState.places

    val isInternetAllowed = LocalInternetAllowed.current
    val context = LocalContext.current
    val journalPreferences = koinInject<JournalPreferences>()
    val savedMapTheme by journalPreferences.mapTheme()
        .collectAsStateWithLifecycle(initialValue = MapTheme.APP)
    val mapStyleProvider by journalPreferences.mapStyleProvider()
        .collectAsStateWithLifecycle(initialValue = MapStyleProvider.MAPTILER)
    val isMapThemeAccentEnabled by journalPreferences.isMapThemeAccentEnabled()
        .collectAsStateWithLifecycle(initialValue = true)
    val isPlus = LocalIsPlus.current
    val colorScheme = MaterialTheme.colorScheme

    MapLibreInitializer(isInternetAllowed)

    var isDarkMap by rememberMapDarkMode(savedMapTheme)
    val styleUrl by produceState(initialValue = "", mapStyleProvider, isDarkMap) {
        value = MapProviderUtils.getStyleUrl(mapStyleProvider, isDarkMap)
    }

    val primaryColor = colorScheme.primary.toArgb()
    val onPrimaryColor = colorScheme.onPrimary.toArgb()
    val markerCache = remember(primaryColor, onPrimaryColor) { mutableMapOf<String, Bitmap>() }

    // Nearby places blend into one marker; regrouped whenever the map stops moving.
    var clusters by remember { mutableStateOf(PlaceClusters.singles(places)) }
    val placesWithPhotos = remember(places) {
        places.filter { PlacePhotoMarker.photosOf(it, limit = 1).isNotEmpty() }.map { it.key }.toSet()
    }
    var lastMap by remember { mutableStateOf<MapLibreMap?>(null) }
    fun recluster(map: MapLibreMap) {
        val density = context.resources.displayMetrics.density
        val next = PlaceClusters.cluster(
            places = places,
            toScreen = { map.projection.toScreenLocation(LatLng(it.location.latitude, it.location.longitude)).let { p -> ScreenPoint(p.x, p.y) } },
            halfWidthPx = 60 * density,
            heightPx = 92 * density,
            hasPhotos = { it.key in placesWithPhotos }
        )
        if (next.map { it.key } != clusters.map { it.key }) clusters = next
    }
    LaunchedEffect(places) { lastMap?.let(::recluster) ?: run { clusters = PlaceClusters.singles(places) } }
    // Listeners are created once; this always reaches the latest places.
    val currentRecluster by rememberUpdatedState<(MapLibreMap) -> Unit>({ recluster(it) })

    // Photo collages for markers whose entries have photos, built off the main thread.
    val imageLoader = koinInject<coil.ImageLoader>()
    val photoCache = remember(primaryColor, onPrimaryColor) { mutableMapOf<String, Bitmap>() }
    val photoMarkers by produceState(emptyMap<String, Bitmap>(), clusters, primaryColor, onPrimaryColor) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            clusters.mapNotNull { cluster ->
                val label = clusterLabel(context, cluster)
                val cacheKey = cluster.key + "#" + label
                photoCache[cacheKey]?.let { return@mapNotNull cluster.key to it }
                val photos = PlacePhotoMarker.photosOf(cluster.journals)
                if (photos.isEmpty()) return@mapNotNull null
                val bitmap = runCatching {
                    PlacePhotoMarker.create(context, imageLoader, photos, label, primaryColor, onPrimaryColor)
                }.getOrNull() ?: return@mapNotNull null
                photoCache[cacheKey] = bitmap
                cluster.key to bitmap
            }.toMap()
        }
    }

    var selectedKey by remember { mutableStateOf<String?>(null) }
    val selectedPlace = places.firstOrNull { it.key == selectedKey }
    var hasFramedPlaces by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedPlace != null) { selectedKey = null }

    val mapView = remember(isInternetAllowed) {
        if (isInternetAllowed) {
            MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
        } else null
    }

    fun renderPlaces(style: Style) {
        if (isPlus && isMapThemeAccentEnabled) {
            MapAccentColorizer.applyThemeAccents(
                style = style,
                colorScheme = colorScheme,
                provider = mapStyleProvider,
                isDark = isDarkMap
            )
        }
        // Every place keeps its dot; markers are per group of nearby places.
        val dots = places.map { place ->
            Feature.fromGeometry(Point.fromLngLat(place.location.longitude, place.location.latitude)).apply {
                addStringProperty("key", place.key)
            }
        }
        val dotCollection = FeatureCollection.fromFeatures(dots)
        (style.getSource(PLACES_SOURCE) as? GeoJsonSource)?.setGeoJson(dotCollection)
            ?: style.addSource(GeoJsonSource(PLACES_SOURCE, dotCollection))

        val features = clusters.map { cluster ->
            val place = cluster.lead
            val label = clusterLabel(context, cluster)
            val photoMarker = photoMarkers[cluster.key]
            val imageId = if (photoMarker != null) {
                "journal-map-photo-${cluster.key.hashCode()}-${label.hashCode()}".also { style.addImage(it, photoMarker) }
            } else {
                "journal-map-$label".also {
                    style.addImage(it, markerCache.getOrPut(label) {
                        TimelineMapUtils.createMarkerBitmap(context, label, primaryColor, onPrimaryColor)
                    })
                }
            }
            Feature.fromGeometry(Point.fromLngLat(place.location.longitude, place.location.latitude)).apply {
                addStringProperty("key", place.key)
                addStringProperty("cluster", cluster.key)
                addStringProperty("icon", imageId)
                // Lower keys are placed first: markers with photos, then busier ones, stay visible.
                addNumberProperty("sort", -cluster.journals.size - if (photoMarker != null) 100_000 else 0)
            }
        }
        val collection = FeatureCollection.fromFeatures(features)
        (style.getSource(CLUSTERS_SOURCE) as? GeoJsonSource)?.setGeoJson(collection)
            ?: style.addSource(GeoJsonSource(CLUSTERS_SOURCE, collection))

        if (style.getLayer(DOTS_LAYER) == null) {
            style.addLayer(
                CircleLayer(DOTS_LAYER, PLACES_SOURCE).withProperties(
                    PropertyFactory.circleRadius(6f),
                    PropertyFactory.circleColor(primaryColor),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor(onPrimaryColor)
                )
            )
        }
        if (style.getLayer(LABELS_LAYER) == null) {
            style.addLayer(
                SymbolLayer(LABELS_LAYER, CLUSTERS_SOURCE).withProperties(
                    PropertyFactory.iconImage(Expression.get("icon")),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconOffset(arrayOf(0f, -6f)),
                    PropertyFactory.symbolSortKey(Expression.get("sort")),
                    PropertyFactory.iconAllowOverlap(false),
                    PropertyFactory.iconIgnorePlacement(false)
                )
            )
        }
    }

    fun frameAllPlaces(map: MapLibreMap) {
        val points = places.map { LatLng(it.location.latitude, it.location.longitude) }
        when {
            points.isEmpty() -> Unit
            points.size == 1 -> map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder().target(points.first()).zoom(13.0).build()
                )
            )
            else -> runCatching {
                val padding = (72 * context.resources.displayMetrics.density).toInt()
                map.moveCamera(
                    CameraUpdateFactory.newLatLngBounds(
                        LatLngBounds.Builder().includes(points).build(), padding
                    )
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mapView != null) {
            MapViewLifecycleEffect(mapView)

            LaunchedEffect(styleUrl, places, clusters, photoMarkers, uiState.isLoading, isMapThemeAccentEnabled, colorScheme) {
                if (styleUrl.isBlank() || uiState.isLoading) return@LaunchedEffect
                mapView.getMapAsync { map ->
                    map.uiSettings.isAttributionEnabled = false
                    map.uiSettings.isLogoEnabled = false
                    map.uiSettings.isCompassEnabled = false
                    val currentStyle = map.style
                    if (currentStyle != null && currentStyle.isFullyLoaded && currentStyle.uri == styleUrl) {
                        renderPlaces(currentStyle)
                    } else {
                        map.setStyle(styleUrl) { style ->
                            renderPlaces(style)
                            if (!hasFramedPlaces) {
                                frameAllPlaces(map)
                                hasFramedPlaces = true
                            }
                            recluster(map)
                        }
                    }
                }
            }

            DisposableEffect(mapView) {
                var map: MapLibreMap? = null
                val listener = MapLibreMap.OnMapClickListener { latLng ->
                    val m = map ?: return@OnMapClickListener false
                    val point = m.projection.toScreenLocation(latLng)
                    val density = context.resources.displayMetrics.density
                    val slop = 16 * density
                    val area = android.graphics.RectF(point.x - slop, point.y - slop, point.x + slop, point.y + slop)
                    val hit = m.queryRenderedFeatures(area, LABELS_LAYER, DOTS_LAYER).firstOrNull()
                    val group = hit?.getStringProperty("cluster")
                        ?.let { key -> clusters.firstOrNull { it.key == key } }
                        ?.takeIf { it.isGroup && m.cameraPosition.zoom < m.maxZoomLevel - 1 }
                    if (group != null) {
                        // A blended marker: zoom in until its places come apart.
                        selectedKey = null
                        val padding = (96 * density).toInt()
                        runCatching {
                            m.animateCamera(
                                CameraUpdateFactory.newLatLngBounds(
                                    LatLngBounds.Builder()
                                        .includes(group.places.map { LatLng(it.location.latitude, it.location.longitude) })
                                        .build(),
                                    padding
                                ),
                                600
                            )
                        }
                        return@OnMapClickListener true
                    }
                    selectedKey = hit?.getStringProperty("key")
                    hit?.let {
                        val target = (it.geometry() as? Point) ?: return@let
                        m.animateCamera(
                            CameraUpdateFactory.newLatLng(LatLng(target.latitude(), target.longitude())),
                            500
                        )
                    }
                    true
                }
                val idleListener = MapLibreMap.OnCameraIdleListener { map?.let { currentRecluster(it) } }
                mapView.getMapAsync { m ->
                    map = m
                    lastMap = m
                    m.addOnMapClickListener(listener)
                    m.addOnCameraIdleListener(idleListener)
                }
                onDispose {
                    map?.removeOnMapClickListener(listener)
                    map?.removeOnCameraIdleListener(idleListener)
                }
            }

            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

            MapAttributions(
                provider = mapStyleProvider,
                isDarkMode = isDarkMap,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, bottom = 12.dp)
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                InternetRestrictedIndicator(modifier = Modifier.padding(horizontal = 24.dp))
            }
        }

        MapHeader(
            entryCount = uiState.entryCount,
            placeCount = places.size,
            onBack = { navigator.navigateBack() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .safeHorizontalInsetsPadding()
                .padding(16.dp)
        )

        if (mapView != null) {
            MapControlColumn(
                isDarkMode = isDarkMap,
                onToggleDarkMode = { isDarkMap = !isDarkMap },
                onZoomIn = { mapView.getMapAsync { it.animateCamera(CameraUpdateFactory.zoomIn(), 300) } },
                onZoomOut = { mapView.getMapAsync { it.animateCamera(CameraUpdateFactory.zoomOut(), 300) } },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .safeHorizontalInsetsPadding()
                    .padding(16.dp)
            )
        }

        if (!uiState.isLoading && places.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            ) {
                Text(
                    text = stringResource(R.string.journal_map_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(20.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = selectedPlace != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            // Keep showing the last place while the panel slides away.
            var shownPlace by remember { mutableStateOf(selectedPlace) }
            if (selectedPlace != null) shownPlace = selectedPlace
            shownPlace?.let { place ->
                PlaceEntriesPanel(
                    place = place,
                    onClose = { selectedKey = null },
                    onOpenJournal = { id -> navigator.navigateTo(Route.Editor(journalId = id), isSingleTop = true) }
                )
            }
        }
    }
}

@Composable
private fun MapHeader(
    entryCount: Int,
    placeCount: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back_24px),
                    contentDescription = stringResource(R.string.action_back)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.journal_map),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = pluralStringResource(R.plurals.journal_map_summary, entryCount, entryCount, placeCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PlaceEntriesPanel(
    place: MapPlace,
    onClose: () -> Unit,
    onOpenJournal: (String) -> Unit,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 20.dp, end = 8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.location_on_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = place.location.name ?: stringResource(R.string.pinned_location),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    place.location.address?.takeIf { it.isNotBlank() }?.let { address ->
                        Text(
                            text = address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val photos = remember(place) { PlacePhotoMarker.photosOf(place) }
                if (photos.isNotEmpty()) {
                    com.denser.june.presentation.components.journal.JournalMosaicCard(
                        mediaList = photos,
                        enablePlayback = false,
                        operations = com.denser.june.presentation.components.journal.DefaultCardMediaOperations,
                        roundedCornerShape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.7f)
                            .padding(bottom = 4.dp)
                    )
                }
                place.journals.forEach { journal ->
                    JournalCard(
                        journal = journal,
                        showDate = true,
                        onJournalClick = { onOpenJournal(journal.id) }
                    )
                }
            }
        }
    }
}

private fun placeLabel(context: android.content.Context, place: MapPlace): String {
    val name = place.location.name?.takeIf { it.isNotBlank() }
        ?: place.location.locality?.takeIf { it.isNotBlank() }
        ?: context.getString(R.string.pinned_location)
    return if (place.journals.size > 1) "$name · ${place.journals.size}" else name
}

/** One place: its name (and entry count); several: the busiest one's name and how many more. */
private fun clusterLabel(context: android.content.Context, cluster: PlaceCluster): String {
    if (!cluster.isGroup) return placeLabel(context, cluster.lead)
    val lead = cluster.lead.location
    val name = lead.name?.takeIf { it.isNotBlank() }
        ?: lead.locality?.takeIf { it.isNotBlank() }
        ?: context.getString(R.string.pinned_location)
    return "$name +${cluster.places.size - 1}"
}
