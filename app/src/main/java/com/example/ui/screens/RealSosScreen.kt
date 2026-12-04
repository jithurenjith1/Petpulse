package com.petpulse.app.ui.screens

import android.util.Log
import com.petpulse.app.ui.components.LocationPermissionBanner
import com.petpulse.app.ui.components.rememberLocationPermissionState
import androidx.compose.ui.res.stringResource
import com.petpulse.app.R

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.filled.Notifications
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private val CoralPrimary = Color(0xFF6A4C93)
private val CreamBg = Color(0xFFFBF6F0)
private val SosRed = Color(0xFFD62828)
private val DarkText = Color(0xFF241F2B)

@Composable
fun RealSosScreen(
    petName: String = "My Pet",
    species: String = "",
    breed: String = "",
    ownerPhone: String = "",
    alternatePhone: String = "",
    isPriorityMember: Boolean = false,
    onLocation: (Double, Double) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Report the live location upward (used to save the user's coordinates for
    // the 5 km lost-pet SOS). rememberUpdatedState keeps the callback current
    // inside the remembered LocationCallback without re-registering it.
    val currentOnLocation by rememberUpdatedState(onLocation)

    var currentLat by remember { mutableDoubleStateOf(0.0) }
    var currentLon by remember { mutableDoubleStateOf(0.0) }
    var hasLocation by remember { mutableStateOf(false) }
    var isTracking by remember { mutableStateOf(false) }
    var locationHistory by remember { mutableStateOf<List<GeoPoint>>(emptyList()) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var alertSending by remember { mutableStateOf(false) }
    var alertSent by remember { mutableStateOf(false) }
    var altPhone by remember { mutableStateOf(alternatePhone) }

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    currentLat = loc.latitude
                    currentLon = loc.longitude
                    hasLocation = true
                    currentOnLocation(loc.latitude, loc.longitude)
                    val point = GeoPoint(loc.latitude, loc.longitude)
                    locationHistory = locationHistory + point

                    // Update map
                    mapView?.let { mv ->
                        mv.controller.setCenter(point)
                        mv.overlays.clear()

                        // Current location marker
                        val marker = Marker(mv).apply {
                            position = point
                            title = "$petName - Live Location"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        }
                        mv.overlays.add(marker)

                        // Trail polyline
                        if (locationHistory.size > 1) {
                            val polyline = Polyline(mv).apply {
                                setPoints(locationHistory)
                                outlinePaint.color = android.graphics.Color.parseColor("#E63946")
                                outlinePaint.strokeWidth = 8f
                            }
                            mv.overlays.add(polyline)
                        }

                        mv.invalidate()
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.any { it }
        if (granted) {
            startTracking(fusedLocationClient, locationCallback)
            isTracking = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isTracking) {
                fusedLocationClient.removeLocationUpdates(locationCallback)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Location permission: asks on tap, and offers Settings once Android
        // stops showing the dialog. Renders nothing when already granted.
        LocationPermissionBanner(rememberLocationPermissionState())
        // SOS Header
        Card(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SosRed)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SOS - $petName", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (isTracking) "🔴 LIVE TRACKING ACTIVE" else "Tap Start to begin live tracking",
                    color = Color.White.copy(0.9f),
                    fontSize = 13.sp
                )
            }
        }

        // Map
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            if (hasLocation) {
                AndroidView(
                    factory = { ctx ->
                        Configuration.getInstance().userAgentValue = ctx.packageName
                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            controller.setZoom(18.0)
                            controller.setCenter(GeoPoint(currentLat, currentLon))
                            mapView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Text(stringResource(R.string.sos_waiting_for_location), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }

        // Location info
        if (hasLocation) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.sos_current_location), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Lat: ${String.format("%.6f", currentLat)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Lon: ${String.format("%.6f", currentLon)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Track points: ${locationHistory.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Google Maps: https://maps.google.com/?q=$currentLat,$currentLon",
                        fontSize = 11.sp, color = TealAccent
                    )
                }
            }
        }

        // Community SOS alert — posts to Firestore lost_pet_alerts and pushes to
        // nearby pet parents (within 5 km with saved coordinates), not all users.
        if (hasLocation && !alertSent) {
            OutlinedTextField(
                value = altPhone,
                onValueChange = { altPhone = it },
                label = { Text("Alternate contact number", fontSize = 12.sp) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (!alertSending) {
                        alertSending = true
                        scope.launch {
                            alertSent = postSosAlert(
                                petName = petName,
                                species = species,
                                breed = breed,
                                contactPhone = ownerPhone,
                                locationLink = "https://maps.google.com/?q=$currentLat,$currentLon",
                                alternatePhone = altPhone,
                                lat = currentLat,
                                lng = currentLon,
                                priority = isPriorityMember
                            )
                            if (alertSent) {
                                // Analytics: the lost-pet SOS alert was posted successfully.
                                com.google.firebase.analytics.FirebaseAnalytics
                                    .getInstance(context)
                                    .logEvent("sos_sent", null)
                            }
                            alertSending = false
                        }
                    }
                },
                enabled = !alertSending,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SosRed)
            ) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (alertSending) stringResource(R.string.sos_sending_alert)
                    else stringResource(R.string.sos_send_alert_nearby),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
        if (alertSent) {
            Text(
                stringResource(R.string.sos_alert_sent_nearby),
                color = TealAccent,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Buttons
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasPermission) {
                        if (!isTracking) {
                            startTracking(fusedLocationClient, locationCallback)
                            isTracking = true
                        } else {
                            fusedLocationClient.removeLocationUpdates(locationCallback)
                            isTracking = false
                        }
                    } else {
                        permissionLauncher.launch(arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ))
                    }
                },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (isTracking) SosRed else MaterialTheme.colorScheme.primary)
            ) {
                Text(if (isTracking) "STOP TRACKING" else "START LIVE TRACKING", fontWeight = FontWeight.Bold)
            }

            // Share location button
            if (hasLocation) {
                Button(
                    onClick = {
                        val mapsUrl = "https://maps.google.com/?q=$currentLat,$currentLon"
                        val shareText = "🚨 SOS! $petName is lost!\n\nLive location: $mapsUrl\n\nPlease help find $petName!"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share SOS Location"))
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealAccent)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sos_share_sos), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private val TealAccent = Color(0xFF1D7A6E)

private fun startTracking(
    client: FusedLocationProviderClient,
    callback: LocationCallback
) {
    try {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(2000L)
            .build()
        client.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())
    } catch (e: SecurityException) {
        Log.e("Wagmiya/RealSosScreen", "swallowed exception", e) /* no permission */ }
}

