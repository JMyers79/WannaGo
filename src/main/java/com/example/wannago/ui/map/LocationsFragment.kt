package com.example.wannago.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.wannago.R
import com.example.wannago.data.SavedLocation
import com.example.wannago.databinding.FragmentLocationsBinding
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.tasks.CancellationTokenSource

/**
 * Google Map on top, RecyclerView of saved places underneath.
 *
 * - Tap the map: writes lat/lng to Firestore. The snapshot listener then updates
 *   the list and the markers, and the camera re-fits to show every point.
 * - Tap a row: centers the map on that place.
 * - Swipe a row: deletes it from Firestore (list and marker update automatically).
 * - On load: shows the user's location dot and zooms to it.
 *
 * The same Fragment is used for "Wanna Go" and "Been There". Each one gets a
 * different collectionName argument from nav_graph.xml.
 */
class LocationsFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentLocationsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LocationsViewModel by viewModels()
    private lateinit var adapter: LocationAdapter

    private var googleMap: GoogleMap? = null
    private val markers = mutableMapOf<String, Marker>()

    /** Set when the user taps the map; the next list update re-fits the camera. */
    private var fitToAllPointsOnNextUpdate = false

    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(requireActivity())
    }

    private val locationPermissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results.values.any { it }) {
                enableMyLocation()
            } else {
                Toast.makeText(requireContext(), R.string.location_permission_denied, Toast.LENGTH_LONG).show()
                fitCameraToPoints(viewModel.locations.value.orEmpty())
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLocationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // RecyclerView
        adapter = LocationAdapter { location -> centerMapOn(location) }
        binding.recyclerLocations.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerLocations.adapter = adapter
        binding.recyclerLocations.addItemDecoration(
            DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL)
        )
        attachSwipeToDelete()

        // Google Map (SupportMapFragment nested inside this Fragment)
        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // Observe Firestore data through the ViewModel
        viewModel.locations.observe(viewLifecycleOwner) { locations ->
            adapter.submitList(locations)
            binding.txtEmpty.isVisible = locations.isEmpty()
            drawMarkers(locations)

            if (fitToAllPointsOnNextUpdate) {
                fitToAllPointsOnNextUpdate = false
                fitCameraToPoints(locations)
            }
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.errorShown()
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        map.uiSettings.isZoomControlsEnabled = true

        // Tap the map: save the point to Firestore
        map.setOnMapClickListener { latLng ->
            fitToAllPointsOnNextUpdate = true
            viewModel.addLocation(latLng)
        }

        drawMarkers(viewModel.locations.value.orEmpty())
        checkLocationPermission()
    }

    // ---------- Markers & camera ----------

    private fun drawMarkers(locations: List<SavedLocation>) {
        val map = googleMap ?: return
        map.clear() // removes old markers (the blue "my location" dot is not affected)
        markers.clear()
        locations.forEach { location ->
            val marker = map.addMarker(
                MarkerOptions()
                    .position(location.latLng)
                    .title(getString(R.string.lat_lng_format, location.latitude, location.longitude))
            )
            if (marker != null) markers[location.id] = marker
        }
    }

    /** Moves the camera so every stored point is visible, centered between them. */
    private fun fitCameraToPoints(locations: List<SavedLocation>) {
        val map = googleMap ?: return
        when (locations.size) {
            0 -> return
            1 -> map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(locations.first().latLng, SINGLE_POINT_ZOOM)
            )
            else -> {
                val builder = LatLngBounds.Builder()
                locations.forEach { builder.include(it.latLng) }
                val padding = resources.getDimensionPixelSize(R.dimen.map_bounds_padding)
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), padding))
            }
        }
    }

    private fun centerMapOn(location: SavedLocation) {
        val map = googleMap ?: return
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(location.latLng, SINGLE_POINT_ZOOM))
        markers[location.id]?.showInfoWindow()
    }

    // ---------- Current location ----------

    private fun checkLocationPermission() {
        val context = requireContext()
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            enableMyLocation()
        } else {
            locationPermissionRequest.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    /** Shows the blue location dot and zooms the map to the user. */
    @SuppressLint("MissingPermission") // only called after permission is granted
    private fun enableMyLocation() {
        val map = googleMap ?: return
        map.isMyLocationEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = true

        fusedLocationClient
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { location ->
                if (location != null && _binding != null) {
                    googleMap?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(location.latitude, location.longitude),
                            USER_LOCATION_ZOOM
                        )
                    )
                }
            }
    }

    // ---------- Swipe to delete ----------

    private fun attachSwipeToDelete() {
        val deleteColor = ColorDrawable(ContextCompat.getColor(requireContext(), R.color.delete_red))

        val callback = object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val location = adapter.currentList[position]
                // Deleting from Firestore triggers the snapshot listener, which
                // removes the row from the list and the marker from the map.
                viewModel.deleteLocation(location) {
                    adapter.notifyItemChanged(position) // put the row back if it failed
                }
            }

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                // Red background behind the row while it's being swiped
                val itemView = viewHolder.itemView
                when {
                    dX > 0 -> deleteColor.setBounds(
                        itemView.left, itemView.top, itemView.left + dX.toInt(), itemView.bottom
                    )
                    dX < 0 -> deleteColor.setBounds(
                        itemView.right + dX.toInt(), itemView.top, itemView.right, itemView.bottom
                    )
                    else -> deleteColor.setBounds(0, 0, 0, 0)
                }
                deleteColor.draw(c)
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }
        }

        ItemTouchHelper(callback).attachToRecyclerView(binding.recyclerLocations)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        googleMap = null
        markers.clear()
        _binding = null
    }

    companion object {
        private const val SINGLE_POINT_ZOOM = 15f
        private const val USER_LOCATION_ZOOM = 13f
    }
}
