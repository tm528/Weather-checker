package com.example.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    @Json(name = "results") val results: List<GeocodingResult>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResult(
    @Json(name = "name") val name: String,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "country") val country: String? = null,
    @Json(name = "admin1") val admin1: String? = null,
    @Json(name = "country_code") val countryCode: String? = null
)

@JsonClass(generateAdapter = true)
data class WeatherForecastResponse(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "current") val current: CurrentWeather? = null,
    @Json(name = "hourly") val hourly: HourlyWeather? = null,
    @Json(name = "daily") val daily: DailyWeather? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeather(
    @Json(name = "time") val time: String? = null,
    @Json(name = "temperature_2m") val temperature: Double,
    @Json(name = "relative_humidity_2m") val humidity: Double? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "is_day") val isDay: Int? = null,
    @Json(name = "precipitation") val precipitation: Double? = null,
    @Json(name = "rain") val rain: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int,
    @Json(name = "pressure_msl") val pressure: Double? = null,
    @Json(name = "wind_speed_10m") val windSpeed: Double? = null,
    @Json(name = "wind_direction_10m") val windDirection: Double? = null
)

@JsonClass(generateAdapter = true)
data class HourlyWeather(
    @Json(name = "time") val time: List<String>? = null,
    @Json(name = "temperature_2m") val temperatures: List<Double>? = null,
    @Json(name = "relative_humidity_2m") val humidities: List<Double>? = null,
    @Json(name = "precipitation_probability") val precipitationProbabilities: List<Int>? = null,
    @Json(name = "weather_code") val weatherCodes: List<Int>? = null,
    @Json(name = "wind_speed_10m") val windSpeeds: List<Double>? = null
)

@JsonClass(generateAdapter = true)
data class DailyWeather(
    @Json(name = "time") val time: List<String>? = null,
    @Json(name = "weather_code") val weatherCodes: List<Int>? = null,
    @Json(name = "temperature_2m_max") val temperaturesMax: List<Double>? = null,
    @Json(name = "temperature_2m_min") val temperaturesMin: List<Double>? = null,
    @Json(name = "uv_index_max") val uvIndexesMax: List<Double>? = null,
    @Json(name = "precipitation_sum") val precipitationsSum: List<Double>? = null
)
