package com.example.job_3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
import com.google.maps.android.compose.*

class GoogleMapActivity : ComponentActivity() {
    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        val intentLat = intent.getDoubleExtra("LATITUDE", Double.NaN)
        val intentLng = intent.getDoubleExtra("LONGITUDE", Double.NaN)
        val targetUserId = intent.getStringExtra("USER_ID")
        
        val targetLatLng = if (!intentLat.isNaN() && !intentLng.isNaN()) {
            LatLng(intentLat, intentLng)
        } else {
            null
        }

        setContent {
            GoogleMapScreen(db, auth, targetLatLng, targetUserId)
        }
    }
}

@Composable
fun GoogleMapScreen(db: FirebaseFirestore, auth: FirebaseAuth, targetLatLng: LatLng?, targetUserId: String?) {
    var users by remember { mutableStateOf(listOf<AppUser>()) }
    var hasCentered by remember { mutableStateOf(false) }
    val currentUid = auth.currentUser?.uid
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(targetLatLng ?: LatLng(23.8103, 90.4125), if (targetLatLng != null) 15f else 10f)
    }

    LaunchedEffect(Unit) {
        db.collection("AppUsers").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                users = snapshot.documents.mapNotNull { it.toObject<AppUser>() }
            }
        }
    }

    // Auto-centering logic
    LaunchedEffect(users, targetLatLng) {
        if (!hasCentered) {
            if (targetLatLng != null) {
                // If a specific target is provided via Intent, focus on it
                cameraPositionState.position = CameraPosition.fromLatLngZoom(targetLatLng, 15f)
                hasCentered = true
            } else if (currentUid != null) {
                // Fallback to focusing on self if no target is provided
                val currentUser = users.find { it.userId == currentUid }
                if (currentUser != null && currentUser.latitude != 0.0 && currentUser.longitude != 0.0) {
                    cameraPositionState.position = CameraPosition.fromLatLngZoom(
                        LatLng(currentUser.latitude, currentUser.longitude),
                        15f
                    )
                    hasCentered = true
                }
            }
        }
    }

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(title = { Text(if (targetUserId != null) "User Location" else "Map View") })
        }
    ) { padding ->
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            contentPadding = padding
        ) {
            users.filter { targetUserId == null || it.userId == targetUserId }.forEach { user ->
                val isMe = user.userId == currentUid
                val position = LatLng(user.latitude, user.longitude)
                Marker(
                    state = rememberMarkerState(position = position),
                    title = if (isMe) "${user.displayName ?: user.userEmail} (You)" else (user.displayName ?: user.userEmail),
                    snippet = "Lat: ${user.latitude}, Lng: ${user.longitude}",
                    icon = BitmapDescriptorFactory.defaultMarker(
                        if (isMe) BitmapDescriptorFactory.HUE_GREEN else BitmapDescriptorFactory.HUE_RED
                    )
                )
            }
        }
    }
}

