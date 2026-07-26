package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.LocationEntity
import com.example.data.LocationRepository
import com.example.data.api.GeocodingResult
import com.example.data.api.GeminiRetrofitClient
import com.example.data.api.WeatherForecastResponse
import com.example.data.api.WeatherRetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = LocationRepository(database.locationDao())

    // UI state for saved locations
    val savedLocations: StateFlow<List<LocationEntity>> = repository.allLocations
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val favoriteLocations: StateFlow<List<LocationEntity>> = repository.favoriteLocations
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Current selected/focused location
    private val _selectedLocation = MutableStateFlow<LocationEntity?>(null)
    val selectedLocation: StateFlow<LocationEntity?> = _selectedLocation.asStateFlow()

    // Forecast data
    private val _forecastState = MutableStateFlow<ForecastUiState>(ForecastUiState.Empty)
    val forecastState: StateFlow<ForecastUiState> = _forecastState.asStateFlow()

    // Geocoding search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<GeocodingResult>>(emptyList())
    val searchResults: StateFlow<List<GeocodingResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    // AI Insight
    private val _aiInsightState = MutableStateFlow<AiInsightUiState>(AiInsightUiState.Empty)
    val aiInsightState: StateFlow<AiInsightUiState> = _aiInsightState.asStateFlow()

    private var searchJob: Job? = null
    private var weatherJob: Job? = null
    private var aiInsightJob: Job? = null

    init {
        // Load default initial location (e.g., Paris or London, or first saved location if exists)
        viewModelScope.launch {
            savedLocations.collectLatest { list ->
                if (_selectedLocation.value == null) {
                    val initial = list.firstOrNull { it.isFavorite } 
                        ?: list.firstOrNull() 
                        ?: LocationEntity(
                            cityName = "New York",
                            countryName = "United States",
                            latitude = 40.7128,
                            longitude = -74.0060,
                            isFavorite = true
                        )
                    selectLocation(initial, saveToHistory = list.isEmpty())
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        if (query.length < 2) {
            _searchResults.value = emptyList()
            _searchError.value = null
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            _searchError.value = null
            try {
                val response = withContext(Dispatchers.IO) {
                    WeatherRetrofitClient.geocodingService.searchLocations(query)
                }
                _searchResults.value = response.results ?: emptyList()
                if (response.results.isNullOrEmpty()) {
                    _searchError.value = "No locations found."
                }
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Geocoding failed", e)
                _searchError.value = "Search error: ${e.localizedMessage}"
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun selectLocation(location: LocationEntity, saveToHistory: Boolean = true) {
        _selectedLocation.value = location
        _searchQuery.value = ""
        _searchResults.value = emptyList()

        if (saveToHistory) {
            viewModelScope.launch {
                repository.insertLocation(location)
            }
        }

        fetchWeatherForLocation(location.latitude, location.longitude, location.cityName, location.countryName)
    }

    fun toggleFavorite(location: LocationEntity) {
        viewModelScope.launch {
            val updated = location.copy(isFavorite = !location.isFavorite)
            repository.updateLocation(updated)
            if (_selectedLocation.value?.cityName == location.cityName && _selectedLocation.value?.countryName == location.countryName) {
                _selectedLocation.value = updated
            }
        }
    }

    fun deleteLocation(location: LocationEntity) {
        viewModelScope.launch {
            repository.deleteLocation(location)
            // If deleting current selected, fall back to another one
            if (_selectedLocation.value?.id == location.id) {
                val remaining = savedLocations.value.filter { it.id != location.id }
                if (remaining.isNotEmpty()) {
                    selectLocation(remaining.first(), saveToHistory = false)
                } else {
                    _selectedLocation.value = null
                    _forecastState.value = ForecastUiState.Empty
                }
            }
        }
    }

    private fun fetchWeatherForLocation(lat: Double, lon: Double, cityName: String, countryName: String) {
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            _forecastState.value = ForecastUiState.Loading
            _aiInsightState.value = AiInsightUiState.Empty
            try {
                val forecast = withContext(Dispatchers.IO) {
                    WeatherRetrofitClient.weatherService.getForecast(lat, lon)
                }
                _forecastState.value = ForecastUiState.Success(forecast)

                // Trigger AI Climate Insights automatically for the location
                val currentTemp = forecast.current?.temperature ?: 0.0
                val weatherCode = forecast.current?.weatherCode ?: 0
                val weatherDesc = getWeatherDescription(weatherCode)
                generateAiInsight(cityName, countryName, weatherDesc, currentTemp)

            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Weather fetch failed", e)
                _forecastState.value = ForecastUiState.Error("Failed to fetch weather: ${e.localizedMessage}")
            }
        }
    }

    private fun generateAiInsight(cityName: String, countryName: String, weatherDesc: String, temp: Double) {
        aiInsightJob?.cancel()
        aiInsightJob = viewModelScope.launch {
            _aiInsightState.value = AiInsightUiState.Loading
            try {
                val insight = withContext(Dispatchers.IO) {
                    GeminiRetrofitClient.getClimateSummary(cityName, countryName, weatherDesc, temp)
                }
                _aiInsightState.value = AiInsightUiState.Success(insight)
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Gemini insight failed", e)
                _aiInsightState.value = AiInsightUiState.Error("AI Insight failed: ${e.localizedMessage}")
            }
        }
    }

    fun refreshCurrentLocation() {
        _selectedLocation.value?.let {
            selectLocation(it, saveToHistory = false)
        }
    }

    fun getWeatherDescription(code: Int): String {
        return when (code) {
            0 -> "Clear sky"
            1 -> "Mainly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            45 -> "Fog"
            48 -> "Depositing rime fog"
            51 -> "Light drizzle"
            53 -> "Moderate drizzle"
            55 -> "Dense drizzle"
            56 -> "Light freezing drizzle"
            57 -> "Dense freezing drizzle"
            61 -> "Slight rain"
            63 -> "Moderate rain"
            65 -> "Heavy rain"
            66 -> "Light freezing rain"
            67 -> "Heavy freezing rain"
            71 -> "Slight snow fall"
            73 -> "Moderate snow fall"
            75 -> "Heavy snow fall"
            77 -> "Snow grains"
            80 -> "Slight rain showers"
            81 -> "Moderate rain showers"
            82 -> "Violent rain showers"
            85 -> "Slight snow showers"
            86 -> "Heavy snow showers"
            95 -> "Thunderstorm"
            96 -> "Thunderstorm with slight hail"
            99 -> "Thunderstorm with heavy hail"
            else -> "Atmospheric variation"
        }
    }
}

sealed interface ForecastUiState {
    object Empty : ForecastUiState
    object Loading : ForecastUiState
    data class Success(val forecast: WeatherForecastResponse) : ForecastUiState
    data class Error(val message: String) : ForecastUiState
}

sealed interface AiInsightUiState {
    object Empty : AiInsightUiState
    object Loading : AiInsightUiState
    data class Success(val insight: String) : AiInsightUiState
    data class Error(val message: String) : AiInsightUiState
}
