package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.GarageCar
import com.example.data.model.MultiplayerRace
import com.example.data.model.RaceTelemetry
import com.example.data.model.TrackCatalog
import com.example.game.ControlInputs
import com.example.game.DriveCameraMode
import com.example.game.GraphicsQualityPreset
import com.example.game.GraphicsSettingsState
import com.example.game.RaceHudSnapshot
import com.example.game.TimeOfDayPreset
import com.example.game.gl.NeonRaceRenderer
import com.example.game.gl.SafeEglConfigChooser
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TitaniumWhite
import kotlinx.coroutines.delay
import java.util.Locale

data class DriveLaunchConfig(
    val trackId: String,
    val isTournament: Boolean = false,
    val multiplayerRace: MultiplayerRace? = null
)

@Composable
fun DriveScreen(
    config: DriveLaunchConfig,
    car: GarageCar,
    initialTouchDrive: Boolean,
    graphicsSettings: GraphicsSettingsState,
    onSelectQuality: (GraphicsQualityPreset) -> Unit,
    onSelectTimeOfDay: (TimeOfDayPreset) -> Unit,
    currentUserId: String,
    remoteRacers: List<RaceTelemetry>,
    onSyncTelemetry: (MultiplayerRace, RaceHudSnapshot) -> Unit,
    onSessionComplete: (isTournament: Boolean, didWin: Boolean, finishTimeMs: Long, bonusCredits: Int, onSaved: (String) -> Unit) -> Unit,
    onExit: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    var hud by remember { mutableStateOf(RaceHudSnapshot(touchDriveEnabled = initialTouchDrive)) }
    var touchDriveEnabled by remember { mutableStateOf(initialTouchDrive) }
    var laneTarget by remember { mutableFloatStateOf(0f) }
    var cameraMode by remember { mutableStateOf(DriveCameraMode.CHASE) }
    var showQuickGraphicsDialog by remember { mutableStateOf(false) }
    var landscapeMenuExpanded by remember { mutableStateOf(false) }

    var steerLeftHeld by remember { mutableStateOf(false) }
    var steerRightHeld by remember { mutableStateOf(false) }
    var accelHeld by remember { mutableStateOf(false) }
    var driftHeld by remember { mutableStateOf(false) }
    var nitroHeld by remember { mutableStateOf(false) }

    var steerLeftKey by remember { mutableStateOf(false) }
    var steerRightKey by remember { mutableStateOf(false) }
    var accelKey by remember { mutableStateOf(false) }
    var brakeKey by remember { mutableStateOf(false) }
    var nitroKey by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    var countdownValue by remember { mutableIntStateOf(3) }
    var rewardSummary by remember { mutableStateOf<String?>(null) }
    var completionDispatched by remember { mutableStateOf(false) }
    var sessionNonce by remember { mutableIntStateOf(0) }

    val spawnSlot = remember(config.multiplayerRace, currentUserId) {
        val members = config.multiplayerRace?.memberUids.orEmpty()
        members.indexOf(currentUserId).coerceAtLeast(0)
    }

    val renderer = remember(config.trackId, car.carId, sessionNonce) {
        NeonRaceRenderer(
            trackId = config.trackId,
            playerCar = car,
            spawnSlot = spawnSlot,
            includeAiOpponents = config.multiplayerRace == null,
            initialQuality = graphicsSettings.quality,
            initialTimeOfDay = graphicsSettings.timeOfDay,
            onHudUpdate = { snapshot -> hud = snapshot },
            onMultiplayerSync = { snapshot ->
                config.multiplayerRace?.let { mpRace ->
                    onSyncTelemetry(mpRace, snapshot)
                }
            }
        )
    }

    LaunchedEffect(graphicsSettings.quality, graphicsSettings.timeOfDay, cameraMode) {
        renderer.qualityPreset = graphicsSettings.quality
        renderer.timeOfDayPreset = graphicsSettings.timeOfDay
        renderer.cameraMode = cameraMode
    }

    LaunchedEffect(remoteRacers, currentUserId) {
        renderer.updateRemoteRacers(remoteRacers.filter { it.userId != currentUserId })
    }

    LaunchedEffect(
        steerLeftHeld, steerRightHeld, accelHeld, driftHeld, nitroHeld,
        steerLeftKey, steerRightKey, accelKey, brakeKey, nitroKey,
        touchDriveEnabled, laneTarget
    ) {
        renderer.currentInputs = ControlInputs(
            steerLeft = steerLeftHeld || steerLeftKey,
            steerRight = steerRightHeld || steerRightKey,
            throttle = accelHeld || accelKey,
            brakeDrift = driftHeld || brakeKey,
            nitroPressed = nitroHeld || nitroKey,
            touchDriveEnabled = touchDriveEnabled,
            targetLaneOffset = laneTarget
        )
    }

    // Race 3-2-1-GO countdown
    LaunchedEffect(sessionNonce) {
        renderer.raceActive = false
        for (c in 3 downTo 1) {
            countdownValue = c
            delay(850L)
        }
        countdownValue = 0
        renderer.raceActive = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Auto-submit on finish
    LaunchedEffect(hud.finished) {
        if (hud.finished && !completionDispatched) {
            completionDispatched = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onSessionComplete(
                config.isTournament,
                hud.position == 1,
                hud.finishTimeMs,
                hud.bonusCreditsEarned
            ) { msg ->
                rewardSummary = msg
            }
        }
    }

    BackHandler {
        when {
            showQuickGraphicsDialog -> showQuickGraphicsDialog = false
            landscapeMenuExpanded -> landscapeMenuExpanded = false
            else -> onExit()
        }
    }

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianAsphalt)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionUp, Key.W -> {
                        accelKey = isDown
                        true
                    }
                    Key.DirectionDown, Key.S -> {
                        brakeKey = isDown
                        true
                    }
                    Key.DirectionLeft, Key.A -> {
                        if (touchDriveEnabled && isDown) {
                            laneTarget = (laneTarget - 1f).coerceIn(-1f, 1f)
                        } else {
                            steerLeftKey = isDown
                        }
                        true
                    }
                    Key.DirectionRight, Key.D -> {
                        if (touchDriveEnabled && isDown) {
                            laneTarget = (laneTarget + 1f).coerceIn(-1f, 1f)
                        } else {
                            steerRightKey = isDown
                        }
                        true
                    }
                    Key.Spacebar, Key.N, Key.ShiftLeft, Key.ShiftRight -> {
                        nitroKey = isDown
                        true
                    }
                    else -> false
                }
            }
    ) {
        // 3D OpenGL ES 3.0 PBR Viewport
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setEGLConfigChooser(SafeEglConfigChooser())
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            update = { view -> glViewRef = view },
            modifier = Modifier.fillMaxSize()
        )

        // HUD Overlay (adaptive Portrait vs Landscape)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight
            LaunchedEffect(isLandscape) {
                if (!isLandscape) landscapeMenuExpanded = false
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(
                        horizontal = if (isLandscape) 16.dp else 14.dp,
                        vertical = if (isLandscape) 8.dp else 10.dp
                    ),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Telemetry Row (compact & adaptive so Minimap and TouchDrive never clip)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left: Exit + Position + Lap/Sprint Progress (+ Compact Corner Menu Button in Landscape)
                        Column(
                            horizontalAlignment = Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = onExit,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianAsphalt.copy(alpha = 0.72f))
                                        .border(1.dp, CarbonBorder, CircleShape)
                                        .testTag("drive_exit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Exit street race",
                                        tint = TitaniumWhite
                                    )
                                }

                                Surface(
                                    color = ObsidianAsphalt.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "POS ${hud.position}/${hud.totalRacers}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (hud.position == 1) ChampionshipGold else ElectricCyan
                                            )
                                            Text(
                                                text = if (hud.isSprint) "SPRINT ${(hud.progress * 100).toInt()}%" else "LAP ${hud.lap}/${hud.totalLaps}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TitaniumWhite
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = formatRaceTime(hud.elapsedMs),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (hud.inTunnel) {
                                                Text(
                                                    text = "SUBWAY",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ElectricCyan
                                                )
                                            }
                                        }
                                    }
                                }

                                // Landscape: Shrunk single corner pill button in top-left that opens the quick menu
                                if (isLandscape) {
                                    Surface(
                                        color = if (landscapeMenuExpanded || touchDriveEnabled) {
                                            ElectricCyan.copy(alpha = 0.22f)
                                        } else {
                                            ObsidianAsphalt.copy(alpha = 0.78f)
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .border(
                                                1.5.dp,
                                                if (landscapeMenuExpanded || touchDriveEnabled) ElectricCyan else CarbonBorder,
                                                RoundedCornerShape(24.dp)
                                            )
                                            .clip(RoundedCornerShape(24.dp))
                                            .clickable {
                                                landscapeMenuExpanded = !landscapeMenuExpanded
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            .testTag("landscape_mode_menu_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Tune,
                                                contentDescription = "Quick mode menu",
                                                tint = if (touchDriveEnabled) ElectricCyan else ChampionshipGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (touchDriveEnabled) "TD" else "MAN",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (touchDriveEnabled) ElectricCyan else TitaniumWhite
                                            )
                                            Icon(
                                                imageVector = if (landscapeMenuExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                contentDescription = if (landscapeMenuExpanded) "Collapse quick menu" else "Expand quick menu",
                                                tint = TitaniumWhite,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Landscape Top-Left Expandable Quick Menu Popover
                            AnimatedVisibility(visible = isLandscape && landscapeMenuExpanded) {
                                Surface(
                                    color = ObsidianAsphalt.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .widthIn(min = 216.dp, max = 260.dp)
                                        .border(1.5.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                        .testTag("landscape_quick_menu_panel")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        // 1. TouchDrive / Manual toggle
                                        Surface(
                                            color = if (touchDriveEnabled) ElectricCyan.copy(alpha = 0.20f) else CarbonPanel.copy(alpha = 0.8f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    touchDriveEnabled = !touchDriveEnabled
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                .testTag("touchdrive_toggle_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AutoAwesome,
                                                    contentDescription = "Toggle TouchDrive",
                                                    tint = if (touchDriveEnabled) ElectricCyan else TitaniumWhite,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = if (touchDriveEnabled) "Steer: TD ON" else "Steer: MANUAL",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (touchDriveEnabled) ElectricCyan else TitaniumWhite
                                                )
                                            }
                                        }

                                        // 2. Camera cycler
                                        Surface(
                                            color = CarbonPanel.copy(alpha = 0.8f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    cameraMode = cameraMode.next()
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                .testTag("drive_camera_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Videocam,
                                                    contentDescription = "Camera: ${cameraMode.label}",
                                                    tint = ElectricCyan,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "Cam: ${cameraMode.label}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = TitaniumWhite
                                                )
                                            }
                                        }

                                        // 3. Graphics & Time of Day
                                        Surface(
                                            color = CarbonPanel.copy(alpha = 0.8f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    landscapeMenuExpanded = false
                                                    showQuickGraphicsDialog = true
                                                }
                                                .testTag("drive_graphics_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Tune,
                                                    contentDescription = "Graphics & Time of Day",
                                                    tint = ChampionshipGold,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "Visuals & Sky",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = ChampionshipGold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Right: Minimap Radar
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.74f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .size(if (isLandscape) 68.dp else 76.dp)
                                .border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
                        ) {
                            TrackMinimapCanvas(
                                world = renderer.world,
                                playerX = hud.posX,
                                playerZ = hud.posZ,
                                rivalPositions = if (config.multiplayerRace != null) {
                                    remoteRacers.filter { it.userId != currentUserId }
                                        .map { it.posX.toFloat() to it.posZ.toFloat() }
                                } else {
                                    renderer.physics.aiOpponents.map { it.x to it.z }
                                }
                            )
                        }
                    }

                    // Portrait Quick Mode Pills centered under telemetry row (hidden in landscape!)
                    if (!isLandscape) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = if (touchDriveEnabled) ElectricCyan.copy(alpha = 0.22f) else ObsidianAsphalt.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .border(
                                            1.5.dp,
                                            if (touchDriveEnabled) ElectricCyan else CarbonBorder,
                                            RoundedCornerShape(24.dp)
                                        )
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable {
                                            touchDriveEnabled = !touchDriveEnabled
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        .testTag("touchdrive_toggle_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = "Toggle TouchDrive",
                                            tint = if (touchDriveEnabled) ElectricCyan else TitaniumWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (touchDriveEnabled) "TD ON" else "MANUAL",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (touchDriveEnabled) ElectricCyan else TitaniumWhite
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        cameraMode = cameraMode.next()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianAsphalt.copy(alpha = 0.75f))
                                        .border(1.dp, CarbonBorder, CircleShape)
                                        .testTag("drive_camera_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Videocam,
                                        contentDescription = "Camera: ${cameraMode.label}",
                                        tint = ElectricCyan
                                    )
                                }

                                IconButton(
                                    onClick = { showQuickGraphicsDialog = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianAsphalt.copy(alpha = 0.75f))
                                        .border(1.dp, CarbonBorder, CircleShape)
                                        .testTag("drive_graphics_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = "Graphics & Time of Day",
                                        tint = ChampionshipGold
                                    )
                                }
                            }
                        }
                    }
                }

                // Center Dynamic Event Banner / Countdown / Drift Score
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (countdownValue > 0) {
                        Text(
                            text = countdownValue.toString(),
                            style = MaterialTheme.typography.displayLarge,
                            color = ChampionshipGold
                        )
                    }
                    AnimatedVisibility(
                        visible = hud.bannerMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = ObsidianAsphalt.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.border(1.5.dp, HyperMagenta, RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = hud.bannerMessage.orEmpty(),
                                style = MaterialTheme.typography.titleLarge,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }
                    if (hud.isDrifting) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "DRIFT ${hud.driftAngleDeg}°  •  ${hud.driftScore} PTS",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampionshipGold
                        )
                    }
                }

                // Bottom HUD Dock: Speedometer centered above Steering (Left) + Nitro & Up/Down Arrows (Right)
                val padSize = if (isLandscape) 64 else 72
                val pedalW = if (isLandscape) 72 else 76
                val pedalH = if (isLandscape) 48 else 56

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
                ) {
                    // Digital Speedometer + Gear + Nitro Gauge Bar centered above controls
                    Surface(
                        color = ObsidianAsphalt.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.5.dp,
                                if (hud.isShockwave) HyperMagenta else if (hud.isNitroActive) ElectricCyan else CarbonBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(
                                horizontal = if (isLandscape) 14.dp else 16.dp,
                                vertical = if (isLandscape) 5.dp else 8.dp
                            )
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${hud.speedKmh}",
                                    style = if (isLandscape) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                                    color = if (hud.isShockwave) HyperMagenta else TitaniumWhite
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    Text(
                                        text = "G${hud.gear}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChampionshipGold
                                    )
                                    Text(
                                        text = "KM/H",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(if (isLandscape) 2.dp else 4.dp))
                            Box(
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CarbonPanel)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((hud.nitro / 100f).coerceIn(0f, 1f))
                                        .height(6.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                if (hud.nitro >= 92f || hud.isShockwave) {
                                                    listOf(ElectricCyan, HyperMagenta)
                                                } else {
                                                    listOf(ElectricCyan, NeonEmerald)
                                                }
                                            )
                                        )
                                )
                            }
                        }
                    }

                    // Bottom Control Bar: Steering Left | Nitro + Up/Down Arrows Right (always fits portrait & landscape)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Left Steering or TouchDrive Lane Shift
                        if (touchDriveEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DriveActionButton(
                                    label = "LANE ◄",
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    accent = ElectricCyan,
                                    isActive = hud.laneIndex < 0,
                                    tag = "touchdrive_lane_left",
                                    widthDp = padSize,
                                    heightDp = padSize,
                                    onClick = {
                                        laneTarget = (laneTarget - 1f).coerceIn(-1f, 1f)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                )
                                DriveActionButton(
                                    label = "► LANE",
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    accent = ElectricCyan,
                                    isActive = hud.laneIndex > 0,
                                    tag = "touchdrive_lane_right",
                                    widthDp = padSize,
                                    heightDp = padSize,
                                    onClick = {
                                        laneTarget = (laneTarget + 1f).coerceIn(-1f, 1f)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                )
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HoldControlPad(
                                    label = "LEFT",
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    accent = ElectricCyan,
                                    isPressed = steerLeftHeld || steerLeftKey,
                                    tag = "steer_left_pad",
                                    widthDp = padSize,
                                    heightDp = padSize,
                                    onPressChanged = { steerLeftHeld = it }
                                )
                                HoldControlPad(
                                    label = "RIGHT",
                                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    accent = ElectricCyan,
                                    isPressed = steerRightHeld || steerRightKey,
                                    tag = "steer_right_pad",
                                    widthDp = padSize,
                                    heightDp = padSize,
                                    onPressChanged = { steerRightHeld = it }
                                )
                            }
                        }

                        // Right: Nitro beside Up (▲ ACCEL) and Down (▼ BRAKE/DRIFT) Arrow Pedals
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            HoldControlPad(
                                label = if (hud.nitro >= 92f) "SHOCK" else "NITRO",
                                icon = Icons.Filled.LocalFireDepartment,
                                accent = if (hud.nitro >= 92f || hud.isShockwave) HyperMagenta else ElectricCyan,
                                isPressed = nitroHeld || nitroKey || hud.isNitroActive,
                                tag = "nitro_boost_pad",
                                widthDp = padSize,
                                heightDp = padSize,
                                onPressChanged = { nitroHeld = it }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HoldControlPad(
                                    label = "ACCEL",
                                    icon = Icons.Filled.KeyboardArrowUp,
                                    accent = NeonEmerald,
                                    isPressed = accelHeld || accelKey || (touchDriveEnabled && !driftHeld && !brakeKey),
                                    tag = "accel_up_pad",
                                    widthDp = pedalW,
                                    heightDp = pedalH,
                                    onPressChanged = { accelHeld = it }
                                )
                                HoldControlPad(
                                    label = if (hud.isDrifting) "DRIFT" else "BRAKE",
                                    icon = Icons.Filled.KeyboardArrowDown,
                                    accent = if (driftHeld || brakeKey) RedlineCrimson else ChampionshipGold,
                                    isPressed = driftHeld || brakeKey,
                                    tag = "drift_brake_pad",
                                    widthDp = pedalW,
                                    heightDp = pedalH,
                                    onPressChanged = { driftHeld = it }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Finish Podium Modal Overlay
        if (hud.finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianAsphalt.copy(alpha = 0.82f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(2.dp, Brush.linearGradient(listOf(ElectricCyan, ChampionshipGold)), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Finish trophy",
                            tint = if (hud.position == 1) ChampionshipGold else ElectricCyan,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (hud.position == 1) "1ST PLACE VICTORY!" else "P${hud.position} FINISH",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ChampionshipGold
                        )
                        Text(
                            text = TrackCatalog.byId(config.trackId).name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TitaniumWhite
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill("TIME", formatRaceTime(hud.finishTimeMs))
                            StatPill("DRIFT", "${hud.driftScore} PTS")
                            StatPill("PR", "${car.performanceRating()}")
                        }
                        if (rewardSummary != null) {
                            Surface(
                                color = ElectricCyan.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = rewardSummary!!,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    completionDispatched = false
                                    rewardSummary = null
                                    sessionNonce++
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("race_again_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("RACE AGAIN")
                            }
                            Button(
                                onClick = onExit,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("finish_return_button")
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PADDOCK", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (showQuickGraphicsDialog) {
            AlertDialog(
                onDismissRequest = { showQuickGraphicsDialog = false },
                containerColor = CarbonPanel,
                title = { Text("Visuals & Time of Day", color = TitaniumWhite) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Camera: ${cameraMode.label}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(DriveCameraMode.entries) { mode ->
                                FilterChip(
                                    selected = cameraMode == mode,
                                    onClick = { cameraMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Text("Graphics Quality", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GraphicsQualityPreset.entries) { preset ->
                                FilterChip(
                                    selected = graphicsSettings.quality == preset,
                                    onClick = { onSelectQuality(preset) },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        Text("Time of Day", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TimeOfDayPreset.entries) { tod ->
                                FilterChip(
                                    selected = graphicsSettings.timeOfDay == tod,
                                    onClick = { onSelectTimeOfDay(tod) },
                                    label = { Text(tod.shortLabel) }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showQuickGraphicsDialog = false }) { Text("DONE", color = ElectricCyan) }
                }
            )
        }
    }
}

@Composable
private fun HoldControlPad(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    isPressed: Boolean,
    tag: String,
    widthDp: Int = 84,
    heightDp: Int = 74,
    onPressChanged: (Boolean) -> Unit
) {
    Surface(
        color = if (isPressed) accent.copy(alpha = 0.35f) else ObsidianAsphalt.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .border(1.5.dp, if (isPressed) accent else CarbonBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(tag) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val down = event.changes.any { it.pressed }
                        when (event.type) {
                            PointerEventType.Press, PointerEventType.Move -> onPressChanged(down)
                            PointerEventType.Release, PointerEventType.Exit -> onPressChanged(false)
                            else -> onPressChanged(down)
                        }
                    }
                }
            }
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isPressed) TitaniumWhite else accent,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TitaniumWhite
            )
        }
    }
}

@Composable
private fun DriveActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    isActive: Boolean,
    tag: String,
    widthDp: Int = 84,
    heightDp: Int = 74,
    onClick: () -> Unit
) {
    Surface(
        color = if (isActive) accent.copy(alpha = 0.32f) else ObsidianAsphalt.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .border(1.5.dp, if (isActive) accent else CarbonBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(26.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TitaniumWhite)
        }
    }
}

@Composable
private fun TrackMinimapCanvas(
    world: com.example.game.TrackWorld,
    playerX: Float,
    playerZ: Float,
    rivalPositions: List<Pair<Float, Float>>
) {
    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val pts = world.splinePoints
        if (pts.isEmpty()) return@Canvas
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        for (p in pts) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.z < minZ) minZ = p.z
            if (p.z > maxZ) maxZ = p.z
        }
        val span = maxOf(maxX - minX, maxZ - minZ, 1f)
        fun mapX(x: Float) = ((x - minX) / span) * size.width
        fun mapY(z: Float) = ((z - minZ) / span) * size.height

        val path = Path().apply {
            moveTo(mapX(pts[0].x), mapY(pts[0].z))
            for (i in 1 until pts.size) {
                lineTo(mapX(pts[i].x), mapY(pts[i].z))
            }
            if (world.isClosedLoop) close()
        }
        drawPath(path, color = Color(0xFF3E4C6E), style = Stroke(width = 4.5f, cap = StrokeCap.Round))

        if (world.isSprint) {
            drawCircle(color = NeonEmerald, radius = 4f, center = Offset(mapX(pts.first().x), mapY(pts.first().z)))
            drawCircle(color = ChampionshipGold, radius = 4.5f, center = Offset(mapX(pts.last().x), mapY(pts.last().z)))
        }

        for ((rx, rz) in rivalPositions) {
            drawCircle(
                color = HyperMagenta,
                radius = 4.2f,
                center = Offset(mapX(rx), mapY(rz))
            )
        }
        drawCircle(
            color = ElectricCyan,
            radius = 5.5f,
            center = Offset(mapX(playerX), mapY(playerZ))
        )
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = TitaniumWhite)
    }
}

fun formatRaceTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val mins = safe / 60_000L
    val secs = (safe % 60_000L) / 1000L
    val centis = (safe % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
}
