package com.example.wannago.ui.map

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.wannago.data.LocationRepository
import com.example.wannago.data.SavedLocation
import com.google.android.gms.maps.model.LatLng

/**
 * Holds the list of locations for one Firestore collection.
 *
 * The collection name comes from the navigation argument "collectionName"
 * (see nav_graph.xml), which the Navigation component puts into SavedStateHandle.
 * That's how the "Wanna Go" and "Been There" screens share this class but
 * read and write separate collections.
 */
class LocationsViewModel(savedStateHandle: SavedStateHandle) : ViewModel() {

    val collectionName: String =
        savedStateHandle.get<String>(ARG_COLLECTION) ?: DEFAULT_COLLECTION

    private val repository = LocationRepository(collectionName)

    private val _locations = MutableLiveData<List<SavedLocation>>(emptyList())
    val locations: LiveData<List<SavedLocation>> = _locations

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> = _errorMessage

    private val registration = repository.listenForLocations(
        onUpdate = { _locations.value = it },
        onError = { _errorMessage.value = "Couldn't load places: ${it.message}" }
    )

    fun addLocation(latLng: LatLng) {
        repository.addLocation(latLng.latitude, latLng.longitude)
            .addOnFailureListener { _errorMessage.value = "Couldn't save place: ${it.message}" }
    }

    fun deleteLocation(location: SavedLocation, onFailure: () -> Unit = {}) {
        repository.deleteLocation(location.id)
            .addOnFailureListener {
                _errorMessage.value = "Couldn't delete place: ${it.message}"
                onFailure()
            }
    }

    fun errorShown() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        registration.remove()
        super.onCleared()
    }

    companion object {
        const val ARG_COLLECTION = "collectionName"
        const val DEFAULT_COLLECTION = "wannaGo"
    }
}
