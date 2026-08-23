package com.example.job_3

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject

import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class FriendListActivity : ComponentActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            updateLocation()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        checkPermissions()

        setContent {
                FriendListScreen(
                    onLogout = {
                        auth.signOut()
                        startActivity(Intent(this, AuthActivity::class.java))
                        finish()
                    },
                    onProfile = { startActivity(Intent(this, MyProfileActivity::class.java)) },
                    onMap = { lat, lng, userId ->
                        val intent = Intent(this, GoogleMapActivity::class.java)
                        if (lat != null && lng != null) {
                            intent.putExtra("LATITUDE", lat)
                            intent.putExtra("LONGITUDE", lng)
                            intent.putExtra("USER_ID", userId)
                        }
                        startActivity(intent)
                    },
                    db = db,
                    auth = auth
                )
        }
    }

    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            updateLocation()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun updateLocation() {
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    val uid = auth.currentUser?.uid ?: return@addOnSuccessListener
                    db.collection("AppUsers").document(uid).update(
                        mapOf("latitude" to location.latitude, "longitude" to location.longitude)
                    )
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendListScreen(
    onLogout: () -> Unit,
    onProfile: () -> Unit,
    onMap: (Double?, Double?, String?) -> Unit,
    db: FirebaseFirestore,
    auth: FirebaseAuth
) {
    var users by remember { mutableStateOf(listOf<AppUser>()) }
    var showMenu by remember { mutableStateOf(false) }
    val currentUid = auth.currentUser?.uid

    LaunchedEffect(Unit) {
        db.collection("AppUsers").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                users = snapshot.documents.mapNotNull { it.toObject<AppUser>() }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Friends") },
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("My Profile") }, onClick = { showMenu = false; onProfile() })
                        DropdownMenuItem(text = { Text("Show users on Map") }, onClick = { showMenu = false; onMap(null, null, null) })
                        DropdownMenuItem(text = { Text("Logout") }, onClick = { showMenu = false; onLogout() })
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            items(users) { user ->
                val isMe = user.userId == currentUid
                ListItem(
                    modifier = Modifier.clickable { onMap(user.latitude, user.longitude, user.userId) },
                    headlineContent = {
                        Text(
                            text = (user.displayName ?: "No Name") + if (isMe) " (You)" else "",
                            color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    supportingContent = {
                        Column {
                            Text(user.userEmail)
                            Text(
                                text = "Lat: ${user.latitude}, Lng: ${user.longitude}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    },
                    trailingContent = {
                        if (isMe) {
                            Badge { Text("Me") }
                        }
                    }
                )
                HorizontalDivider()
            }
        }
    }
}

