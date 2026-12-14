package com.example.wannago.data

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * All Firestore access for one collection of locations.
 *
 * Each document looks like:
 *   { latitude: 39.76, longitude: -86.15, createdAt: <Timestamp> }
 */
class LocationRepository(collectionName: String) {

    private val collection = FirebaseFirestore.getInstance().collection(collectionName)

    fun addLocation(latitude: Double, longitude: Double): Task<DocumentReference> {
        val record = hashMapOf(
            "latitude" to latitude,
            "longitude" to longitude,
            "createdAt" to Timestamp.now()
        )
        return collection.add(record)
    }

    fun deleteLocation(id: String): Task<Void> = collection.document(id).delete()

    /**
     * Listens to the collection in real time. Firestore calls [onUpdate] once with
     * the current records and again every time a record is added or deleted.
     */
    fun listenForLocations(
        onUpdate: (List<SavedLocation>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return collection
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                val locations = snapshot?.documents?.mapNotNull { doc ->
                    val lat = doc.getDouble("latitude")
                    val lng = doc.getDouble("longitude")
                    if (lat == null || lng == null) {
                        null
                    } else {
                        SavedLocation(doc.id, lat, lng, doc.getTimestamp("createdAt"))
                    }
                } ?: emptyList()
                onUpdate(locations)
            }
    }
}
