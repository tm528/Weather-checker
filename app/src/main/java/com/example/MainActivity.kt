package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.LocationEntity
import com.example.ui.*
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppScreen()
            }
        }
    }
}

enum class MainTab {
    DASHBOARD,
    ATMOSPHERE_MAP
}

@Composable
fun MainAppScreen(
    viewModel: WeatherViewModel = viewModel()
) {
    var activeTab by remember { mutableStateOf(MainTab.DASHBOARD) }

    // Selected location, forecast, searching
    val selectedLocation by viewModel.selectedLocation.collectAsState()
    val forecastState by viewModel.forecastState.collectAsState()
    val aiInsightState by viewModel.aiInsightState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val searchError by viewModel.searchError.collectAsState()

    // Saved/Favorite list
    val savedLocations by viewModel.savedLocations.collectAsState()
    val favoriteLocations by viewModel.favoriteLocations.collectAsState()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("main_screen"),
        containerColor = AtmosphereBackground,
        bottomBar = {
            AtmosphereNavigationBar(
                activeTab = activeTab,
                onTabSelected = { activeTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                MainTab.DASHBOARD -> {
                    DashboardTabContent(
                        viewModel = viewModel,
                        selectedLocation = selectedLocation,
                        forecastState = forecastState,
                        aiInsightState = aiInsightState,
                        searchQuery = searchQuery,
                        searchResults = searchResults,
                        isSearching = isSearching,
                        searchError = searchError,
                        savedLocations = savedLocations,
                        favoriteLocations = favoriteLocations
                    )
                }
                MainTab.ATMOSPHERE_MAP -> {
                    AtmosphereMapTabContent(
                        selectedLocation = selectedLocation,
                        forecastState = forecastState,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
fun AtmosphereNavigationBar(
    activeTab: MainTab,
    onTabSelected: (MainTab) -> Unit
) {
    NavigationBar(
        containerColor = AtmosphereSurface,
        tonalElevation = 8.dp,
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        NavigationBarItem(
            selected = activeTab == MainTab.DASHBOARD,
            onClick = { onTabSelected(MainTab.DASHBOARD) },
            icon = {
                Icon(
                    imageVector = if (activeTab == MainTab.DASHBOARD) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                    contentDescription = "Dashboard"
                )
            },
            label = { Text("Dashboard", fontWeight = FontWeight.Medium) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AtmospherePrimary,
                selectedTextColor = AtmospherePrimary,
                unselectedIconColor = AtmosphereOnSurfaceVariant,
                unselectedTextColor = AtmosphereOnSurfaceVariant,
                indicatorColor = AtmosphereSurfaceVariant
            )
        )

        NavigationBarItem(
            selected = activeTab == MainTab.ATMOSPHERE_MAP,
            onClick = { onTabSelected(MainTab.ATMOSPHERE_MAP) },
            icon = {
                Icon(
                    imageVector = if (activeTab == MainTab.ATMOSPHERE_MAP) Icons.Filled.Language else Icons.Outlined.Language,
                    contentDescription = "Radar Map"
                )
            },
            label = { Text("Live Radar", fontWeight = FontWeight.Medium) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = AtmosphereSecondary,
                selectedTextColor = AtmosphereSecondary,
                unselectedIconColor = AtmosphereOnSurfaceVariant,
                unselectedTextColor = AtmosphereOnSurfaceVariant,
                indicatorColor = AtmosphereSurfaceVariant
            )
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardTabContent(
    viewModel: WeatherViewModel,
    selectedLocation: LocationEntity?,
    forecastState: ForecastUiState,
    aiInsightState: AiInsightUiState,
    searchQuery: String,
    searchResults: List<com.example.data.api.GeocodingResult>,
    isSearching: Boolean,
    searchError: String?,
    savedLocations: List<LocationEntity>,
    favoriteLocations: List<LocationEntity>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // 1. Search Bar Header
        item {
            WeatherSearchBarHeader(
                query = searchQuery,
                onQueryChange = { viewModel.onSearchQueryChanged(it) },
                searchResults = searchResults,
                isSearching = isSearching,
                searchError = searchError,
                onLocationSelected = { result ->
                    viewModel.selectLocation(
                        LocationEntity(
                            cityName = result.name,
                            countryName = result.country ?: "Unknown",
                            latitude = result.latitude,
                            longitude = result.longitude
                        )
                    )
                }
            )
        }

        // Show favorites & search history only when search bar is not active
        if (searchQuery.isEmpty()) {
            // 2. Bookmarked Favorites Quick Row
            if (favoriteLocations.isNotEmpty()) {
                item {
                    Text(
                        text = "Bookmarked Stations",
                        color = AtmosphereOnSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(favoriteLocations) { fav ->
                            StationFavoriteChip(
                                location = fav,
                                onClick = { viewModel.selectLocation(fav, saveToHistory = false) },
                                onRemoveBookmark = { viewModel.toggleFavorite(fav) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // 3. Main Location Weather Card (Hero block)
            item {
                selectedLocation?.let { loc ->
                    WeatherOverviewCard(
                        location = loc,
                        forecastState = forecastState,
                        onToggleFavorite = { viewModel.toggleFavorite(loc) },
                        onRefresh = { viewModel.refreshCurrentLocation() }
                    )
                }
            }

            // 4. Custom Hourly Forecast Spline Chart (Premium HD Graphics)
            item {
                when (forecastState) {
                    is ForecastUiState.Success -> {
                        val hours = forecastState.forecast.hourly?.time?.take(12)?.map { t ->
                            t.substringAfter("T") // Format "2026-07-11T17:00" to "17:00"
                        } ?: emptyList()
                        val temps = forecastState.forecast.hourly?.temperatures?.take(12) ?: emptyList()

                        if (hours.isNotEmpty() && temps.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = AtmosphereSurface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, AtmosphereSurfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Timeline,
                                                contentDescription = "Thermal Curve",
                                                tint = AtmospherePrimary,
                                                modifier = Modifier.size(20.dp)
                                             )
                                            Text(
                                                text = "24-Hour Barometer & Thermal Curve",
                                                color = AtmosphereOnSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                        Text(
                                            text = "HD Dynamics",
                                            color = AtmosphereSecondary,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    HourlyForecastChart(
                                        hours = hours,
                                        temperatures = temps,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }

            // 5. AstroAI Scientific Climate Analysis (Gemini integration!)
            item {
                AstroAiInsightSection(aiState = aiInsightState)
            }

            // 6. 7-Day Atmospheric Trends (Forecast rows)
            item {
                when (forecastState) {
                    is ForecastUiState.Success -> {
                        WeeklyTrendsSection(forecast = forecastState.forecast)
                    }
                    else -> {}
                }
            }

            // 7. Recent Search Stations History list
            val recents = savedLocations.filter { !it.isFavorite }
            if (recents.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Terminals",
                        color = AtmosphereOnSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }

                items(recents, key = { it.id }) { loc ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .animateItemPlacement(),
                        colors = CardDefaults.cardColors(containerColor = AtmosphereSurface.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { viewModel.selectLocation(loc, saveToHistory = false) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = "History",
                                    tint = AtmosphereOnSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = loc.cityName,
                                        color = AtmosphereOnSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = loc.countryName,
                                        color = AtmosphereOnSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.toggleFavorite(loc) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.StarOutline,
                                        contentDescription = "Bookmark",
                                        tint = AtmosphereSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteLocation(loc) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AtmosphereMapTabContent(
    selectedLocation: LocationEntity?,
    forecastState: ForecastUiState,
    viewModel: WeatherViewModel
) {
    var activeLayer by remember { mutableStateOf(AtmosphericLayer.WIND_STREAMS) }
    var simulationSpeed by remember { mutableStateOf(1.0f) } // 1x, 2x, 4x

    if (selectedLocation == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Select a location to inspect interactive radar", color = AtmosphereOnSurfaceVariant)
        }
    } else {
        // Extract atmospheric values from state
        var windSpeed = 15.0
        var windDirection = 180.0
        var precipitation = 0.0
        var pressure = 1013.0

        if (forecastState is ForecastUiState.Success) {
            val curr = forecastState.forecast.current
            windSpeed = curr?.windSpeed ?: 15.0
            windDirection = curr?.windDirection ?: 180.0
            precipitation = curr?.precipitation ?: 0.0
            pressure = curr?.pressure ?: 1013.0
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AtmosphericMap(
                latitude = selectedLocation.latitude,
                longitude = selectedLocation.longitude,
                windSpeed = windSpeed,
                windDirection = windDirection,
                precipitation = precipitation,
                pressure = pressure,
                activeLayer = activeLayer,
                simulationSpeed = simulationSpeed,
                modifier = Modifier.fillMaxSize()
            )

            // Overlaid Panel controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Location HUD Label
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = AtmosphereSurface.copy(alpha = 0.85f)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, AtmosphereSurfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(AtmosphereSecondary, shape = androidx.compose.foundation.shape.CircleShape)
                                )
                                Text(
                                    text = "ATMOSPHERIC SIMULATION STATION",
                                    color = AtmosphereSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = selectedLocation.cityName,
                                color = AtmosphereOnSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format("%.2f°N, %.2f°E", selectedLocation.latitude, selectedLocation.longitude),
                                color = AtmosphereOnSurfaceVariant,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "SYSTEM NORMAL",
                                color = AtmosphereSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Layer Selection Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(AtmosphericLayer.WIND_STREAMS, Icons.Default.Air, "WIND"),
                        Triple(AtmosphericLayer.RAIN_RADAR, Icons.Default.Thunderstorm, "RADAR"),
                        Triple(AtmosphericLayer.BAROMETRIC_PRESSURE, Icons.Default.Grain, "ISOBARS")
                    ).forEach { (layer, icon, label) ->
                        val isSelected = activeLayer == layer
                        Button(
                            onClick = { activeLayer = layer },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) {
                                    if (layer == AtmosphericLayer.RAIN_RADAR) Color(0xFFF72585) else AtmospherePrimary
                                } else AtmosphereSurface.copy(alpha = 0.85f),
                                contentColor = if (isSelected) Color.Black else AtmosphereOnSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 10.dp),
                            border = if (!isSelected) BorderStroke(1.dp, AtmosphereSurfaceVariant) else null
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
                                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Simulation velocity HUD overlay (Bottom Center)
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 80.dp)
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = AtmosphereSurface.copy(alpha = 0.9f)),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AtmosphereSurfaceVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SIM SPEED:",
                        color = AtmosphereOnSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    listOf(1.0f, 2.0f, 4.0f).forEach { speed ->
                        val isSpeedSel = simulationSpeed == speed
                        Text(
                            text = "${speed.toInt()}x",
                            color = if (isSpeedSel) AtmosphereSecondary else AtmosphereOnSurfaceVariant,
                            fontWeight = if (isSpeedSel) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .clickable { simulationSpeed = speed }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WeatherSearchBarHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    searchResults: List<com.example.data.api.GeocodingResult>,
    isSearching: Boolean,
    searchError: String?,
    onLocationSelected: (com.example.data.api.GeocodingResult) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_bar"),
            placeholder = { Text("Search city, state or country...", color = AtmosphereOnSurfaceVariant) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = AtmospherePrimary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = AtmosphereOnSurfaceVariant)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AtmosphereSurface,
                unfocusedContainerColor = AtmosphereSurface,
                focusedBorderColor = AtmospherePrimary,
                unfocusedBorderColor = AtmosphereSurfaceVariant,
                focusedTextColor = AtmosphereOnSurface,
                unfocusedTextColor = AtmosphereOnSurface
            ),
            shape = RoundedCornerShape(16.dp),
            singleLine = true
        )

        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .heightIn(max = 280.dp),
                colors = CardDefaults.cardColors(containerColor = AtmosphereSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AtmosphereSurfaceVariant)
            ) {
                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AtmospherePrimary, modifier = Modifier.size(32.dp))
                    }
                } else if (searchError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(searchError, color = Color(0xFFEF4444), fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(searchResults) { result ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLocationSelected(result) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = result.name,
                                    color = AtmosphereOnSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = listOfNotNull(result.admin1, result.country).joinToString(", "),
                                    color = AtmosphereOnSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                            HorizontalDivider(color = AtmosphereSurfaceVariant, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StationFavoriteChip(
    location: LocationEntity,
    onClick: () -> Unit,
    onRemoveBookmark: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(150.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = AtmosphereSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AtmospherePrimary.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Pinned",
                    tint = AtmosphereTertiary,
                    modifier = Modifier.size(14.dp)
                )
                Column {
                    Text(
                        text = location.cityName,
                        color = AtmosphereOnSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = location.countryName,
                        color = AtmosphereOnSurfaceVariant,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onRemoveBookmark,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove Bookmark",
                    tint = AtmosphereOnSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
fun WeatherOverviewCard(
    location: LocationEntity,
    forecastState: ForecastUiState,
    onToggleFavorite: () -> Unit,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, AtmosphereSurfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            // Hero background image with custom cinematic overlay
            Image(
                painter = painterResource(id = R.drawable.img_weather_hero_1783816073614),
                contentDescription = "Atmospheric backdrop",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // High contrast gradient overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.3f),
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            // Content Container
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Location name and Favorite star
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Coords",
                                tint = AtmosphereSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "MONITORING BEACON ACTIVE",
                                color = AtmosphereSecondary,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = location.cityName,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = location.countryName,
                            color = Color.LightGray,
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(12.dp))
                                .size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(12.dp))
                                .size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (location.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Toggle Bookmark",
                                tint = if (location.isFavorite) AtmosphereTertiary else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Middle/Bottom segment: Main telemetry values
                when (forecastState) {
                    is ForecastUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AtmospherePrimary, modifier = Modifier.size(28.dp))
                        }
                    }
                    is ForecastUiState.Error -> {
                        Text(
                            text = forecastState.message,
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    is ForecastUiState.Success -> {
                        val curr = forecastState.forecast.current
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            // Temperature readout
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = "${curr?.temperature?.toInt() ?: 0}",
                                    color = Color.White,
                                    fontSize = 56.sp,
                                    fontWeight = FontWeight.Light
                                )
                                Text(
                                    text = "°C",
                                    color = AtmospherePrimary,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }

                            // Horizontal parameters grid
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = getWeatherStateDescription(curr?.weatherCode ?: 0),
                                    color = AtmosphereSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Wind Speed
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Air, contentDescription = "Wind", tint = Color.LightGray, modifier = Modifier.size(13.dp))
                                        Text("${curr?.windSpeed?.toInt() ?: 0} km/h", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }

                                    // Humidity
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.WaterDrop, contentDescription = "Humidity", tint = Color.LightGray, modifier = Modifier.size(11.dp))
                                        Text("${curr?.humidity?.toInt() ?: 0}% RH", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }

                                    // Pressure
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Grain, contentDescription = "Barometer", tint = Color.LightGray, modifier = Modifier.size(13.dp))
                                        Text("${curr?.pressure?.toInt() ?: 0} hPa", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun HourlyForecastChart(
    hours: List<String>,
    temperatures: List<Double>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        if (temperatures.isEmpty()) return@Canvas

        val maxTemp = temperatures.maxOrNull() ?: 35.0
        val minTemp = temperatures.minOrNull() ?: 10.0
        val range = (maxTemp - minTemp).coerceAtLeast(1.0)

        // Calculate points
        val stepX = width / (temperatures.size - 1)
        val points = temperatures.mapIndexed { index, temp ->
            val x = index * stepX
            // Inverse coordinate (0 is at top)
            val y = (height - 45f) - ((temp - minTemp) / range * (height - 80f)).toFloat()
            Offset(x, y)
        }

        // Draw background gradient filled path below the curve
        val fillPath = Path().apply {
            moveTo(0f, height - 30f)
            points.forEachIndexed { index, point ->
                if (index == 0) {
                    lineTo(point.x, point.y)
                } else {
                    // Smooth quadratic bezier curves
                    val prevPoint = points[index - 1]
                    val controlX = (prevPoint.x + point.x) / 2f
                    cubicTo(controlX, prevPoint.y, controlX, point.y, point.x, point.y)
                }
            }
            lineTo(width, height - 30f)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(AtmospherePrimary.copy(alpha = 0.25f), Color.Transparent),
                startY = 0f,
                endY = height
            )
        )

        // Draw curve lines
        val linePath = Path().apply {
            points.forEachIndexed { index, point ->
                if (index == 0) {
                    moveTo(point.x, point.y)
                } else {
                    val prevPoint = points[index - 1]
                    val controlX = (prevPoint.x + point.x) / 2f
                    cubicTo(controlX, prevPoint.y, controlX, point.y, point.x, point.y)
                }
            }
        }

        drawPath(
            path = linePath,
            color = AtmospherePrimary,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )

        // Draw points with text labels on top
        points.forEachIndexed { index, point ->
            // Temperature labels
            drawContext.canvas.nativeCanvas.drawText(
                "${temperatures[index].toInt()}°",
                point.x,
                point.y - 12f,
                android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 28f
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
            )

            // Draw dot
            drawCircle(
                color = AtmosphereSecondary,
                radius = 5f,
                center = point
            )
            drawCircle(
                color = AtmosphereSurface,
                radius = 2.5f,
                center = point
            )

            // Time labels at bottom
            if (index < hours.size) {
                drawContext.canvas.nativeCanvas.drawText(
                    hours[index],
                    point.x,
                    height - 5f,
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.GRAY
                        textSize = 24f
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                )
            }
        }
    }
}

@Composable
fun AstroAiInsightSection(
    aiState: AiInsightUiState
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = AtmosphereSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AtmospherePrimary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.sweepGradient(listOf(AtmospherePrimary, AtmosphereSecondary)),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "AstroAI",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = "Atmospheric Climate Report",
                        color = AtmosphereOnSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                if (aiState is AiInsightUiState.Success) {
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(aiState.insight))
                            Toast.makeText(context, "Insights copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = AtmosphereOnSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (aiState) {
                is AiInsightUiState.Empty -> {
                    Text(
                        text = "Enter a location to load deep AI climate forecasts and regional safety briefings.",
                        color = AtmosphereOnSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                is AiInsightUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        CircularProgressIndicator(color = AtmosphereSecondary, modifier = Modifier.size(24.dp))
                        Text(
                            text = "Analyzing wind vectors, heat waves, and localized tropospheric cells...",
                            color = AtmosphereOnSurfaceVariant,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                is AiInsightUiState.Error -> {
                    // Check if error is related to API key
                    if (aiState.message.contains("key", ignoreCase = true) || aiState.message.contains("BuildConfig", ignoreCase = true)) {
                        ApiKeyInstructionBlock()
                    } else {
                        Text(
                            text = aiState.message,
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp
                        )
                    }
                }
                is AiInsightUiState.Success -> {
                    Text(
                        text = aiState.insight,
                        color = AtmosphereOnSurface,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun ApiKeyInstructionBlock() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AtmosphereSurfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Key, contentDescription = "Key Missing", tint = AtmosphereTertiary, modifier = Modifier.size(18.dp))
            Text(
                text = "Gemini API Configuration Required",
                color = AtmosphereTertiary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }

        Text(
            text = "To unlock elite real-time weather analytics and atmospheric summaries, please provide a Gemini API Key:",
            color = AtmosphereOnSurface,
            fontSize = 12.sp
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 6.dp)
        ) {
            val steps = listOf(
                "1. Go to Google AI Studio Secrets Panel in the bottom sidebar.",
                "2. Create a secret named GEMINI_API_KEY.",
                "3. Recompile the app from settings to apply variables safely!"
            )
            steps.forEach { step ->
                Text(
                    text = step,
                    color = AtmosphereOnSurfaceVariant,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun WeeklyTrendsSection(
    forecast: com.example.data.api.WeatherForecastResponse
) {
    val daily = forecast.daily ?: return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = "7-Day", tint = AtmosphereSecondary, modifier = Modifier.size(18.dp))
                Text(
                    text = "7-Day Atmospheric Forecast",
                    color = AtmosphereOnSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            Text(
                text = "Dynamic Index",
                color = AtmosphereOnSurfaceVariant,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AtmosphereSurface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, AtmosphereSurfaceVariant)
        ) {
            Column {
                val dates = daily.time ?: emptyList()
                val codes = daily.weatherCodes ?: emptyList()
                val highs = daily.temperaturesMax ?: emptyList()
                val lows = daily.temperaturesMin ?: emptyList()
                val rains = daily.precipitationsSum ?: emptyList()

                dates.forEachIndexed { idx, date ->
                    if (idx < codes.size && idx < highs.size && idx < lows.size) {
                        WeeklyForecastRow(
                            date = formatDateLabel(date),
                            weatherCode = codes[idx],
                            highTemp = highs[idx],
                            lowTemp = lows[idx],
                            rainMm = if (idx < rains.size) rains[idx] else 0.0
                        )
                        if (idx < dates.size - 1) {
                            HorizontalDivider(color = AtmosphereSurfaceVariant, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeeklyForecastRow(
    date: String,
    weatherCode: Int,
    highTemp: Double,
    lowTemp: Double,
    rainMm: Double
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Day label
        Text(
            text = date,
            color = AtmosphereOnSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.width(90.dp)
        )

        // 2. Weather Code Icon & Rain label
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(100.dp)
        ) {
            Icon(
                imageVector = getWeatherIcon(weatherCode),
                contentDescription = "Weather Icon",
                tint = if (weatherCode == 0) AtmosphereTertiary else AtmospherePrimary,
                modifier = Modifier.size(20.dp)
            )

            if (rainMm > 0.1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = "Rain", tint = AtmospherePrimary, modifier = Modifier.size(10.dp))
                    Text(
                        text = "${rainMm.toInt()}mm",
                        color = AtmospherePrimary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                Text(
                    text = "Clear",
                    color = AtmosphereOnSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }

        // 3. High / Low Temperature bar
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${highTemp.toInt()}°",
                color = AtmosphereOnSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace
            )
            // Lighter bar representing spectrum
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AtmosphereSurfaceVariant)
            )
            Text(
                text = "${lowTemp.toInt()}°",
                color = AtmosphereOnSurfaceVariant,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

fun formatDateLabel(dateStr: String): String {
    return try {
        // Date standard format "2026-07-11"
        val parts = dateStr.split("-")
        if (parts.size == 3) {
            val day = parts[2]
            val month = when (parts[1]) {
                "01" -> "Jan"
                "02" -> "Feb"
                "03" -> "Mar"
                "04" -> "Apr"
                "05" -> "May"
                "06" -> "Jun"
                "07" -> "Jul"
                "08" -> "Aug"
                "09" -> "Sep"
                "10" -> "Oct"
                "11" -> "Nov"
                "12" -> "Dec"
                else -> parts[1]
            }
            "$day $month"
        } else dateStr
    } catch (e: Exception) {
        dateStr
    }
}

fun getWeatherIcon(code: Int): androidx.compose.ui.graphics.vector.ImageVector {
    return when (code) {
        0 -> Icons.Default.WbSunny
        1, 2 -> Icons.Default.WbCloudy
        3 -> Icons.Default.Cloud
        45, 48 -> Icons.Default.FilterDrama
        51, 53, 55, 56, 57 -> Icons.Default.Grain
        61, 63, 65, 66, 67 -> Icons.Default.WaterDrop
        71, 73, 75, 77 -> Icons.Default.AcUnit
        80, 81, 82 -> Icons.Default.Thunderstorm
        85, 86 -> Icons.Default.AcUnit
        95, 96, 99 -> Icons.Default.Thunderstorm
        else -> Icons.Default.Thermostat
    }
}

fun getWeatherStateDescription(code: Int): String {
    return when (code) {
        0 -> "Clear Sky"
        1 -> "Mainly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast Conditions"
        45, 48 -> "Dense Fog"
        51, 53, 55 -> "Ambient Drizzle"
        61, 63, 65 -> "Precipitating Rain"
        71, 73, 75 -> "Light Snowfall"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Severe Thunderstorms"
        else -> "Stable Atmosphere"
    }
}
