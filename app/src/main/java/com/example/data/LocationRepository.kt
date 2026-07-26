package com.example.data

import kotlinx.coroutines.flow.Flow

class LocationRepository(private val locationDao: LocationDao) {
    val allLocations: Flow<List<LocationEntity>> = locationDao.getAllLocations()
    val favoriteLocations: Flow<List<LocationEntity>> = locationDao.getFavoriteLocations()

    suspend fun insertLocation(location: LocationEntity): Long {
        val existing = locationDao.findLocationByName(location.cityName, location.countryName)
        return if (existing != null) {
            // Update timestamp to bring it to top
            val updated = existing.copy(timestamp = System.currentTimeMillis())
            locationDao.updateLocation(updated)
            updated.id.toLong()
        } else {
            locationDao.insertLocation(location)
        }
    }

    suspend fun updateLocation(location: LocationEntity) {
        locationDao.updateLocation(location)
    }

    suspend fun deleteLocation(location: LocationEntity) {
        locationDao.deleteLocation(location)
    }

    suspend fun deleteById(id: Int) {
        locationDao.deleteById(id)
    }
}
