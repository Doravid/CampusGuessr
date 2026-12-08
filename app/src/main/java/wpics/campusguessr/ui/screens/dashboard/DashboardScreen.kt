// David Peterson + Thanh Ho
package wpics.campusguessr.ui.screens.dashboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.StreetViewPanoramaOptions
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.google.maps.android.compose.streetview.StreetView
import com.google.maps.android.compose.streetview.rememberStreetViewCameraPositionState
import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.local.SubmissionType
import android.os.Build
import wpics.campusguessr.sensor.MotionState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import com.google.maps.android.ktx.MapsExperimentalFeature

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel
) {
    val motionState by viewModel.motionState.collectAsState()
    val locationState by viewModel.locationState.collectAsState()
    val gameState by viewModel.gameState.collectAsState()
    val prefs by viewModel.userPreferences.collectAsState()

    val context = LocalContext.current
    val activity = context as? Activity
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var repromptCount by rememberSaveable { mutableIntStateOf(0) }
    var notificationsDenied by rememberSaveable { mutableStateOf(false) }
    var showNotifWarningDialog by rememberSaveable { mutableStateOf(false) }
    var showLocationSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showFullScreenImage by rememberSaveable { mutableStateOf(false) }
    var selectedMode by rememberSaveable { mutableStateOf(GameMode.CAMPUS) }
    var nearbyRadiusMeters by rememberSaveable { mutableIntStateOf(300) }
    var isMapTouched by remember { mutableStateOf(false) }

    LaunchedEffect(gameState.phase) {
        isMapTouched = false
    }

    val hasNotificationPermission: () -> Boolean = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    val requiredPermissions: () -> Array<String> = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    val launchSelectedGame: () -> Unit = {
        if (selectedMode == GameMode.CAMPUS) {
            viewModel.startNewGame()
        } else {
            viewModel.startNearbyGame(
                maxRadiusMeters = nearbyRadiusMeters.toDouble()
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                viewModel.hasFineLocationPermission()
        val notifGranted = (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) ||
                permissions[Manifest.permission.POST_NOTIFICATIONS] == true ||
                hasNotificationPermission()

        if (fineGranted) {
            if (!notifGranted) {
                notificationsDenied = true
                showNotifWarningDialog = true
            } else {
                notificationsDenied = false
            }
            launchSelectedGame()
        } else if (
            activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        ) {
            repromptCount++
        } else {
            showLocationSettingsDialog = true
        }
    }

    LaunchedEffect(repromptCount) {
        if (repromptCount > 0) {
            permissionLauncher.launch(requiredPermissions())
        }
    }

    if (showNotifWarningDialog) {
        AlertDialog(
            onDismissRequest = { showNotifWarningDialog = false },
            title = { Text("Background Tracking Disabled") },
            text = {
                Text(
                    "Notifications were denied. CampusGuessr cannot run background location or stillness tracking while your screen is locked, and should not be used in this state."
                )
            },
            confirmButton = {
                TextButton(onClick = { showNotifWarningDialog = false }) {
                    Text("I Understand")
                }
            }
        )
    }

    if (showLocationSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showLocationSettingsDialog = false },
            title = { Text("Precise Location Required") },
            text = {
                Text(
                    "CampusGuessr requires precise location access to measure distance to campus landmarks. Open App Settings, tap Permissions, select Location, choose Allow while using the app, and turn on Use precise location."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationSettingsDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationSettingsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val activeSpot = gameState.currentSpot
    val activeImageResId = activeSpot?.imageResId
    if (showFullScreenImage && activeImageResId != null) {
        FullScreenImageDialog(
            imageResId = activeImageResId,
            onDismiss = { showFullScreenImage = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (notificationsDenied) {
            NotificationWarningBanner(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (gameState.phase == GamePhase.PLAYING && activeSpot != null && isLandscape) {
            var panX by rememberSaveable(activeSpot.id) { mutableFloatStateOf(0f) }
            var panY by rememberSaveable(activeSpot.id) { mutableFloatStateOf(0f) }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val panoId = activeSpot.panoId
                val imageResId = activeSpot.imageResId
                if (panoId != null) {
                    key(activeSpot.id) {
                        StreetViewSpotViewer(
                            panoId = panoId,
                            modifier = Modifier
                                .weight(1.25f)
                                .fillMaxHeight()
                                .clip(MaterialTheme.shapes.small)
                        )
                    }
                } else if (imageResId != null) {
                    PannableSpotImage(
                        imageResId = imageResId,
                        panX = panX,
                        panY = panY,
                        onDrag = { dx, dy, width, height ->
                            if (width > 0f && height > 0f) {
                                panX = (panX + (dx / width) * 2f).coerceIn(-1f, 1f)
                                panY = (panY + (dy / height) * 2f).coerceIn(-1f, 1f)
                            }
                        },
                        onFullScreenClick = { showFullScreenImage = true },
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Round ${gameState.currentRoundIndex + 1} / ${gameState.spots.size}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Score: ${gameState.totalScore}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (activeSpot.panoId == null) {
                        OutlinedButton(
                            onClick = {
                                panX = 0f
                                panY = 0f
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Center Photo")
                        }
                    }

                    if (prefs.isSmartSubmitEnabled) {
                        SmartAutoSubmitCard(
                            motionState = motionState,
                            thresholdSeconds = prefs.stillnessThresholdSeconds
                        )
                    }

                    LocationAccuracyCard(locationState = locationState, motionState = motionState)

                    val hasFix = locationState.latitude != null && locationState.longitude != null
                    CompassHintSection(
                        hasFix = hasFix,
                        hintUsedInRound = gameState.hintUsedInRound,
                        hintRemainingSeconds = gameState.hintRemainingSeconds,
                        relativeDirection = motionState.relativeDirection,
                        onActivateHint = { viewModel.activateCompassHint() }
                    )

                    Button(
                        onClick = { viewModel.submitGuess(SubmissionType.MANUAL) },
                        enabled = hasFix,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (hasFix) "Submit Guess" else "Waiting for GPS Fix...")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState(), enabled = !isMapTouched)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (gameState.phase) {
                    GamePhase.IDLE -> {
                        IdleStartCard(
                            selectedMode = selectedMode,
                            onModeChange = { selectedMode = it },
                            radiusMeters = nearbyRadiusMeters,
                            onRadiusChange = { nearbyRadiusMeters = it },
                            isGenerating = gameState.isGeneratingSpots,
                            errorMessage = gameState.generationError,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onStartClick = {
                                val fineOk = viewModel.hasFineLocationPermission()
                                val notifOk = hasNotificationPermission()
                                if (fineOk && (notifOk || notificationsDenied)) {
                                    if (!notifOk) {
                                        showNotifWarningDialog = true
                                    } else {
                                        notificationsDenied = false
                                    }
                                    launchSelectedGame()
                                } else {
                                    permissionLauncher.launch(requiredPermissions())
                                }
                            }
                        )
                    }

                    GamePhase.PLAYING -> {
                        if (activeSpot != null) {
                            var panX by rememberSaveable(activeSpot.id) { mutableFloatStateOf(0f) }
                            var panY by rememberSaveable(activeSpot.id) { mutableFloatStateOf(0f) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Round ${gameState.currentRoundIndex + 1} / ${gameState.spots.size}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Score: ${gameState.totalScore}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            val panoId = activeSpot.panoId
                            val imageResId = activeSpot.imageResId
                            if (panoId != null) {
                                key(activeSpot.id) {
                                    StreetViewSpotViewer(
                                        panoId = panoId,
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .fillMaxWidth()
                                            .height(300.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .lockScrollOnTouch { isMapTouched = it }
                                    )
                                }
                            } else if (imageResId != null) {
                                PannableSpotImage(
                                    imageResId = imageResId,
                                    panX = panX,
                                    panY = panY,
                                    onDrag = { dx, dy, width, height ->
                                        if (width > 0f && height > 0f) {
                                            panX = (panX + (dx / width) * 2f).coerceIn(-1f, 1f)
                                            panY = (panY + (dy / height) * 2f).coerceIn(-1f, 1f)
                                        }
                                    },
                                    onFullScreenClick = { showFullScreenImage = true },
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .fillMaxWidth()
                                        .height(300.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (activeSpot.panoId == null) {
                                    OutlinedButton(
                                        onClick = {
                                            panX = 0f
                                            panY = 0f
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Center Photo")
                                    }
                                }

                                if (prefs.isSmartSubmitEnabled) {
                                    SmartAutoSubmitCard(
                                        motionState = motionState,
                                        thresholdSeconds = prefs.stillnessThresholdSeconds
                                    )
                                }

                                LocationAccuracyCard(locationState = locationState, motionState = motionState)

                                val hasFix = locationState.latitude != null && locationState.longitude != null
                                CompassHintSection(
                                    hasFix = hasFix,
                                    hintUsedInRound = gameState.hintUsedInRound,
                                    hintRemainingSeconds = gameState.hintRemainingSeconds,
                                    relativeDirection = motionState.relativeDirection,
                                    onActivateHint = { viewModel.activateCompassHint() }
                                )

                                Button(
                                    onClick = { viewModel.submitGuess(SubmissionType.MANUAL) },
                                    enabled = hasFix,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (hasFix) "Submit Guess" else "Waiting for GPS Fix...")
                                }
                            }
                        }
                    }

                    GamePhase.ROUND_RESULT -> {
                        val lastRound = gameState.completedRounds.lastOrNull()
                        if (lastRound != null) {
                            val isFinalRound = gameState.currentRoundIndex + 1 >= gameState.spots.size
                            RoundResultCard(
                                summary = lastRound,
                                isFinalRound = isFinalRound,
                                isLandscape = isLandscape,
                                onMapTouchChanged = { isMapTouched = it },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onNextClick = {
                                    viewModel.advanceRound()
                                }
                            )
                        }
                    }

                    GamePhase.GAME_SUMMARY -> {
                        GameSummaryCard(
                            gameState = gameState,
                            isLandscape = isLandscape,
                            onMapTouchChanged = { isMapTouched = it },
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onPlayAgainClick = {
                                launchSelectedGame()
                            },
                            onChangeModeClick = {
                                viewModel.returnToMenu()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationWarningBanner(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Notifications disabled",
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = "Notifications disabled: background tracking will not work and the app should not be used in this state.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun IdleStartCard(
    selectedMode: GameMode,
    onModeChange: (GameMode) -> Unit,
    radiusMeters: Int,
    onRadiusChange: (Int) -> Unit,
    isGenerating: Boolean,
    errorMessage: String?,
    onStartClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "CampusGuessr",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedMode == GameMode.CAMPUS,
                    onClick = { onModeChange(GameMode.CAMPUS) },
                    enabled = !isGenerating,
                    label = { Text("WPI Campus") }
                )
                FilterChip(
                    selected = selectedMode == GameMode.NEARBY_STREET_VIEW,
                    onClick = { onModeChange(GameMode.NEARBY_STREET_VIEW) },
                    enabled = !isGenerating,
                    label = { Text("Nearby Street View") }
                )
            }

            Text(
                text = if (selectedMode == GameMode.CAMPUS) {
                    "Find ${GameConfig.ROUNDS_PER_GAME} WPI campus locations on foot. Drag the photo to inspect the scene, walk to the spot, and submit your guess."
                } else {
                    "Find ${GameConfig.ROUNDS_PER_GAME} random outdoor Street View locations within ${radiusMeters}m of your current position. Pan around the 360° view, walk there, and submit your guess."
                },
                style = MaterialTheme.typography.bodyMedium
            )

            if (selectedMode == GameMode.NEARBY_STREET_VIEW) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Search Radius",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${radiusMeters}m",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Slider(
                        value = radiusMeters.toFloat().coerceIn(150f, 600f),
                        onValueChange = { onRadiusChange((it / 50f).roundToInt() * 50) },
                        valueRange = 150f..600f,
                        steps = 8,
                        enabled = !isGenerating
                    )
                }
            }

            Text(
                text = "Full ${GameConfig.MAX_SCORE} pts within ${GameConfig.FULL_SCORE_RADIUS_M.toInt()}m. Walking speed only.",
                style = MaterialTheme.typography.bodySmall
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = onStartClick,
                enabled = !isGenerating,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Finding Nearby Spots...")
                } else {
                    Text(
                        if (selectedMode == GameMode.CAMPUS) {
                            "Start ${GameConfig.ROUNDS_PER_GAME}-Round WPI Game"
                        } else {
                            "Start Nearby Game (${radiusMeters}m)"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PannableSpotImage(
    imageResId: Int,
    panX: Float,
    panY: Float,
    onDrag: (Float, Float, Float, Float) -> Unit,
    onFullScreenClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var boxWidth by remember { mutableFloatStateOf(1f) }
    var boxHeight by remember { mutableFloatStateOf(1f) }
    val scaleFactor = 1.6f

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .onSizeChanged {
                boxWidth = it.width.toFloat().coerceAtLeast(1f)
                boxHeight = it.height.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y, boxWidth, boxHeight)
                }
            }
    ) {
        val maxShiftX = (boxWidth * (scaleFactor - 1f)) / 2f
        val maxShiftY = (boxHeight * (scaleFactor - 1f)) / 2f
        Image(
            painter = painterResource(id = imageResId),
            contentDescription = "Campus target photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleFactor
                    scaleY = scaleFactor
                    translationX = panX * maxShiftX
                    translationY = panY * maxShiftY
                }
        )

        FilledTonalButton(
            onClick = onFullScreenClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text("Full Screen")
        }
    }
}

@OptIn(MapsExperimentalFeature::class)
@Composable
private fun StreetViewSpotViewer(
    panoId: String,
    modifier: Modifier = Modifier
) {
    val cameraPositionState = rememberStreetViewCameraPositionState()
    StreetView(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        streetViewPanoramaOptionsFactory = {
            StreetViewPanoramaOptions().panoramaId(panoId)
        },
        isPanningGesturesEnabled = true,
        isUserNavigationEnabled = false,
        isZoomGesturesEnabled = true,
        isStreetNamesEnabled = false
    )
}

@Composable
private fun FullScreenImageDialog(
    imageResId: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val isPortrait = maxHeight > maxWidth
            val imageModifier = if (isPortrait) {
                Modifier
                    .align(Alignment.Center)
                    .requiredSize(width = maxHeight, height = maxWidth)
                    .rotate(90f)
            } else {
                Modifier.fillMaxSize()
            }

            Image(
                painter = painterResource(id = imageResId),
                contentDescription = "Full screen campus photo",
                contentScale = ContentScale.Fit,
                modifier = imageModifier
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close full screen",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
private fun SmartAutoSubmitCard(
    motionState: MotionState,
    thresholdSeconds: Int
) {
    val safeThreshold = thresholdSeconds.coerceAtLeast(1)
    val progress = (motionState.stillDurationSeconds / safeThreshold.toFloat()).coerceIn(0f, 1f)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Smart Auto-Submit",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${motionState.stillDurationSeconds.toInt().coerceAtMost(safeThreshold)} / ${safeThreshold}s",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (motionState.isStationary) "Hold still to submit automatically" else "Walk to target and stop for ${safeThreshold}s",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun LocationAccuracyCard(
    locationState: LocationUiState,
    motionState: MotionState
) {
    val accuracy = locationState.accuracyMeters
    val (label, color) = when {
        accuracy == null -> "Acquiring..." to MaterialTheme.colorScheme.onSurfaceVariant
        accuracy < 10f -> "Good" to Color(0xFF2E7D32)
        accuracy <= 20f -> "Okay" to Color(0xFFED6C02)
        else -> "Poor" to MaterialTheme.colorScheme.error
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Location Accuracy",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (accuracy != null) {
                        String.format(Locale.US, "%s (%.1f m)", label, accuracy)
                    } else {
                        label
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = color
                )
            }

            Text(
                text = String.format(
                    Locale.US,
                    "Speed: %.2f m/s | Accel: %.2f m/s² | Heading: %.0f°",
                    locationState.speedMps,
                    motionState.accelerationMagnitude,
                    motionState.azimuth
                ),
                style = MaterialTheme.typography.bodySmall
            )

            if (locationState.vehicleDetectedFlag) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.error
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Vehicle flagged",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "VEHICLE SPEED DETECTED (>7.5 m/s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundResultCard(
    summary: RoundSummary,
    isFinalRound: Boolean,
    isLandscape: Boolean,
    onNextClick: () -> Unit,
    onMapTouchChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val guessLatLng = remember(summary.guessLat, summary.guessLng) {
        LatLng(summary.guessLat, summary.guessLng)
    }
    val targetLatLng = remember(summary.spot.targetLat, summary.spot.targetLng) {
        LatLng(summary.spot.targetLat, summary.spot.targetLng)
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(targetLatLng, 16f)
    }
    var mapLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(mapLoaded, guessLatLng, targetLatLng) {
        if (!mapLoaded) return@LaunchedEffect
        val update = if (summary.distanceMeters < 10.0) {
            CameraUpdateFactory.newLatLngZoom(targetLatLng, 18f)
        } else {
            val bounds = LatLngBounds.Builder()
                .include(guessLatLng)
                .include(targetLatLng)
                .build()
            CameraUpdateFactory.newLatLngBounds(bounds, 100)
        }
        cameraPositionState.animate(update)
    }

    val mapContent: @Composable (Modifier) -> Unit = { mapModifier ->
        GoogleMap(
            modifier = mapModifier
                .clip(MaterialTheme.shapes.medium)
                .lockScrollOnTouch(onMapTouchChanged),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = true),
            onMapLoaded = { mapLoaded = true }
        ) {
            Marker(
                state = rememberUpdatedMarkerState(position = guessLatLng),
                title = "Your Guess",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
            )
            Marker(
                state = rememberUpdatedMarkerState(position = targetLatLng),
                title = summary.spot.name,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
            )
            Polyline(
                points = listOf(guessLatLng, targetLatLng),
                color = MaterialTheme.colorScheme.primary,
                width = 8f
            )
        }
    }

    val detailsContent: @Composable (Modifier) -> Unit = { detailsModifier ->
        Column(
            modifier = detailsModifier,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Round ${summary.roundNumber} Complete",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = summary.spot.name,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${summary.score} / ${GameConfig.MAX_SCORE} pts",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(Locale.US, "Distance: %.1f meters away", summary.distanceMeters),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Submission: ${summary.submissionType.name}",
                style = MaterialTheme.typography.bodySmall
            )
            if (summary.hintUsed) {
                Text(
                    text = "Compass Hint Used: 0.9x score multiplier applied.",
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (summary.vehicleFlagged) {
                Text(
                    text = "Flagged: Vehicle speed exceeded 7.5 m/s during this round.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onNextClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isFinalRound) "View Final Summary" else "Next Round")
            }
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        if (isLandscape) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                mapContent(Modifier.weight(1.2f).height(240.dp))
                detailsContent(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                mapContent(Modifier.fillMaxWidth().height(240.dp))
                detailsContent(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun GameSummaryCard(
    gameState: GameUiState,
    isLandscape: Boolean,
    onPlayAgainClick: () -> Unit,
    onChangeModeClick: () -> Unit,
    onMapTouchChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val rounds = gameState.completedRounds
    val defaultLatLng = remember(rounds) {
        rounds.firstOrNull()?.let { LatLng(it.spot.targetLat, it.spot.targetLng) }
            ?: LatLng(42.2746, -71.8063)
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLatLng, 15f)
    }
    var mapLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(mapLoaded, rounds) {
        if (!mapLoaded || rounds.isEmpty()) return@LaunchedEffect
        val allPoints = rounds.flatMap { round ->
            listOf(
                LatLng(round.guessLat, round.guessLng),
                LatLng(round.spot.targetLat, round.spot.targetLng)
            )
        }
        val update = if (allPoints.distinct().size > 1) {
            val boundsBuilder = LatLngBounds.Builder()
            allPoints.forEach { boundsBuilder.include(it) }
            CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 100)
        } else {
            CameraUpdateFactory.newLatLngZoom(allPoints.first(), 17f)
        }
        cameraPositionState.animate(update)
    }

    val mapContent: @Composable (Modifier) -> Unit = { mapModifier ->
        GoogleMap(
            modifier = mapModifier
                .clip(MaterialTheme.shapes.medium)
                .lockScrollOnTouch(onMapTouchChanged),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = true),
            onMapLoaded = { mapLoaded = true }
        ) {
            rounds.forEach { round ->
                val guessLatLng = LatLng(round.guessLat, round.guessLng)
                val targetLatLng = LatLng(round.spot.targetLat, round.spot.targetLng)

                Marker(
                    state = rememberUpdatedMarkerState(position = guessLatLng),
                    title = "Round ${round.roundNumber} Guess",
                    snippet = String.format(Locale.US, "%d pts (%.0fm)", round.score, round.distanceMeters),
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                )
                Marker(
                    state = rememberUpdatedMarkerState(position = targetLatLng),
                    title = "Round ${round.roundNumber}: ${round.spot.name}",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                )
                Polyline(
                    points = listOf(guessLatLng, targetLatLng),
                    color = MaterialTheme.colorScheme.primary,
                    width = 8f
                )
            }
        }
    }

    val detailsContent: @Composable (Modifier) -> Unit = { detailsModifier ->
        Column(
            modifier = detailsModifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Game Complete",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${gameState.totalScore} / ${gameState.maxPossibleScore} pts",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )

            rounds.forEach { round ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${round.roundNumber}. ${round.spot.name}${if (round.hintUsed) " (Hint 0.9x)" else ""}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = String.format(Locale.US, "%d pts (%.0fm)", round.score, round.distanceMeters),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Button(
                onClick = onPlayAgainClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Play Again")
            }
            OutlinedButton(
                onClick = onChangeModeClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Change Mode")
            }
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        if (isLandscape && rounds.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                mapContent(Modifier.weight(1.2f).height(260.dp))
                detailsContent(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (rounds.isNotEmpty()) {
                    mapContent(Modifier.fillMaxWidth().height(260.dp))
                }
                detailsContent(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CompassHintSection(
    hasFix: Boolean,
    hintUsedInRound: Boolean,
    hintRemainingSeconds: Int,
    relativeDirection: Float?,
    onActivateHint: () -> Unit
) {
    when {
        !hintUsedInRound -> {
            OutlinedButton(
                onClick = onActivateHint,
                enabled = hasFix,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (hasFix) {
                        "Compass Hint (10s • 0.9x Score)"
                    } else {
                        "Compass Hint (Waiting for GPS...)"
                    }
                )
            }
        }

        hintRemainingSeconds > 0 -> {
            val guidanceText = if (relativeDirection == null) {
                "Calibrating compass..."
            } else {
                val absAngle = abs(relativeDirection)
                when {
                    absAngle <= 15f -> "Straight ahead!"
                    absAngle >= 165f -> "Behind you (${absAngle.roundToInt()}°)"
                    relativeDirection > 0f -> "Turn right ${relativeDirection.roundToInt()}°"
                    else -> "Turn left ${absAngle.roundToInt()}°"
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Compass Hint (0.9x Score)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "${hintRemainingSeconds}s left",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompassNeedleDial(
                            relativeDirection = relativeDirection ?: 0f,
                            isAligned = relativeDirection != null && abs(relativeDirection) <= 15f,
                            modifier = Modifier.size(56.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = guidanceText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Rotate until the arrow points straight up toward the top of your phone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        else -> {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HINT USED",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "0.9x Score Multiplier Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun CompassNeedleDial(
    relativeDirection: Float,
    isAligned: Boolean,
    modifier: Modifier = Modifier
) {
    val ringColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.35f)
    val arrowColor = if (isAligned) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        drawCircle(
            color = ringColor,
            radius = radius - 2.dp.toPx(),
            style = Stroke(width = 2.dp.toPx())
        )
        // Top reference notch (phone forward direction)
        drawLine(
            color = ringColor,
            start = Offset(center.x, 2.dp.toPx()),
            end = Offset(center.x, 8.dp.toPx()),
            strokeWidth = 2.dp.toPx()
        )

        rotate(degrees = relativeDirection, pivot = center) {
            val tipY = center.y - radius * 0.68f
            val tailY = center.y + radius * 0.52f
            val wingHalfWidth = radius * 0.28f
            val wingY = center.y - radius * 0.22f

            drawLine(
                color = arrowColor,
                start = Offset(center.x, tailY),
                end = Offset(center.x, tipY + 4.dp.toPx()),
                strokeWidth = 3.5.dp.toPx()
            )

            val headPath = Path().apply {
                moveTo(center.x, tipY)
                lineTo(center.x - wingHalfWidth, wingY)
                lineTo(center.x + wingHalfWidth, wingY)
                close()
            }
            drawPath(path = headPath, color = arrowColor)
        }
    }
}

private fun Modifier.lockScrollOnTouch(onTouchChanged: (Boolean) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onTouchChanged(true)
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                onTouchChanged(false)
            }
        }
    }