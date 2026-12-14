package com.example.wannago.data

import com.google.android.gms.maps.model.LatLng
import com.google.firebase.Timestamp

/** One place the user wants to go, as stored in Firestore. */
data class SavedLocation(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Timestamp?
) {
    val latLng: LatLng
        get() = LatLng(latitude, longitude)
}
