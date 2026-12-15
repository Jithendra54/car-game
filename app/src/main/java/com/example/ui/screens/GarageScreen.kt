package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.CarCatalog
import com.example.data.model.CarSpec
import com.example.data.model.GarageCar
import com.example.data.model.RimStyle
import com.example.data.model.TrackCatalog
import com.example.data.model.TrackSpec
import com.example.data.model.UserProfile
import com.example.game.GraphicsQualityPreset
import com.example.game.GraphicsSettingsState
import com.example.game.ShowroomCameraPreset
import com.example.game.TimeOfDayPreset
import com.example.game.TrackWorld
import com.example.game.audio.CarSoundEngine
import com.example.game.gl.Egl3TextureView
import com.example.game.gl.ShowroomRenderer
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val PaintSwatches = listOf(
    "#0F6B4E", "#CBD5E1", "#FF6A00", "#FF3B5C", "#FFB800", "#00F0FF", "#F4F7FF", "#1E293B"
)

private val UnderglowSwatches = listOf(
    "#00F0FF", "#FF2A85", "#FFB800", "#00E676", "#9D4EDD", "#FF3B5C"
)

@Composable
fun GarageScreen(
    profileState: UiState<UserProfile?>,
    garageState: UiState<List<GarageCar>>,
    isHostUser: Boolean,
    graphicsSettings: GraphicsSettingsState,
    soundEngine: CarSoundEngine,
    onSelectQuality: (GraphicsQualityPreset) -> Unit,
    onSelectTimeOfDay: (TimeOfDayPreset) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onSelectOrUnlockCar: (String) -> Unit,
    onUpgradeStat: (GarageCar, String) -> Unit,
    onSaveTuning: (String, Double, Double, Double, Double) -> Unit,
    onSaveVisuals: (String, String, String, String) -> Unit,
    onUpdateSettings: (String, Boolean) -> Unit,
    onLaunchStreetRace: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val ownedCars = (garageState as? UiState.Success)?.data.orEmpty()

    if (profileState is UiState.Loading || garageState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        return
    }

    if (profileState is UiState.Error) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(text = profileState.message, color = MaterialTheme.colorScheme.error)
        }
        return
    }

    val activeCarId = profile?.selectedCarId ?: "apex_volt"
    var inspectedCarId by remember(activeCarId) { mutableStateOf(activeCarId) }
    val inspectedSpec = CarCatalog.byId(inspectedCarId)
    val ownedInspected = ownedCars.firstOrNull { it.carId == inspectedCarId }
    val displayCar = ownedInspected ?: GarageCar(
        carId = inspectedSpec.id,
        paintHex = inspectedSpec.defaultPaintHex,
        underglowHex = inspectedSpec.defaultUnderglowHex
    )

    var previewPaintHex by remember(inspectedCarId, displayCar.paintHex) { mutableStateOf(displayCar.paintHex) }
    var previewGlowHex by remember(inspectedCarId, displayCar.underglowHex) { mutableStateOf(displayCar.underglowHex) }
    var previewRimStyle by remember(inspectedCarId, displayCar.rimStyle) { mutableStateOf(displayCar.rimStyle) }
    var cameraPreset by remember { mutableStateOf(ShowroomCameraPreset.HERO_3_4) }
    var selectedTrackId by remember { mutableStateOf(TrackCatalog.defaultCircuitTrack.id) }

    var garageTab by remember { mutableIntStateOf(0) } // 0=Upgrades, 1=Tuning, 2=Visuals
    var showSettingsDialog by remember { mutableStateOf(false) }

    val selectedTrack = TrackCatalog.byId(selectedTrackId)

    @Composable
    fun HeaderBar(compact: Boolean) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile?.racerName ?: "ApexRacer",
                        style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        color = TitaniumWhite,
                        maxLines = 1
                    )
                    if (isHostUser) {
                        Surface(color = ChampionshipGold.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "HOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampionshipGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${profile?.credits ?: 0} CR  •  ${profile?.totalWins ?: 0} WINS",
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    color = ChampionshipGold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = { onToggleSound(!graphicsSettings.soundEnabled) },
                    modifier = Modifier.size(48.dp).testTag("garage_sound_toggle_button")
                ) {
                    Icon(
                        imageVector = if (graphicsSettings.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = if (graphicsSettings.soundEnabled) "Mute car audio" else "Unmute car audio",
                        tint = if (graphicsSettings.soundEnabled) NeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.size(48.dp).testTag("racer_settings_button")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = "Racer settings", tint = ElectricCyan)
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.size(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    @Composable
    fun TrackLaunchSection(compact: Boolean) {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
            TrackMapPreviewCard(track = selectedTrack, compact = compact)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TrackCatalog.tracks) { track ->
                    val isSelected = selectedTrackId == track.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTrackId = track.id },
                        label = {
                            Text(
                                text = "${track.name} • ${if (track.isSprint) "SPRINT" else "${track.laps} LAPS"}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("track_chip_${track.id}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onLaunchStreetRace(selectedTrackId) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 48.dp else 54.dp)
                        .testTag("launch_street_race_button")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("STREET RACE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = { onLaunchStreetRace(TrackCatalog.defaultSprintTrack.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = HyperMagenta, contentColor = TitaniumWhite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 48.dp else 54.dp)
                        .testTag("launch_subway_sprint_button")
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SUBWAY SPRINT", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }

    @Composable
    fun CarShowcaseCard(modifier: Modifier = Modifier, compact: Boolean) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
            shape = RoundedCornerShape(18.dp),
            modifier = modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(parseComposeColor(displayCar.paintHex), parseComposeColor(displayCar.underglowHex))
                    ),
                    RoundedCornerShape(18.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (compact) it.fillMaxHeight() else it }
                    .padding(if (compact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "${inspectedSpec.manufacturer} • ${inspectedSpec.tier.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1
                        )
                        Text(
                            text = inspectedSpec.name,
                            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                            color = TitaniumWhite,
                            maxLines = 1
                        )
                    }
                    Surface(
                        color = CarbonElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, ChampionshipGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("PR", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                            Text("${displayCar.performanceRating()}", style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, color = TitaniumWhite)
                        }
                    }
                }

                // Live Interactive 3D PBR Orbit Showroom
                ShowroomGLView(
                    spec = inspectedSpec,
                    paintHex = previewPaintHex,
                    underglowHex = previewGlowHex,
                    rimStyle = RimStyle.entries.firstOrNull { it.name == previewRimStyle } ?: RimStyle.CARBON_AERO,
                    quality = graphicsSettings.quality,
                    cameraPreset = cameraPreset,
                    soundEnabled = graphicsSettings.soundEnabled,
                    onSelectPreset = { cameraPreset = it },
                    onRevEngine = { soundEngine.playShowroomRev(inspectedSpec.id) },
                    onPauseAudio = { soundEngine.stopShowroomRev() },
                    modifier = if (compact) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth(),
                    viewportModifier = if (compact) Modifier.weight(1f).fillMaxWidth().heightIn(min = 128.dp) else Modifier.fillMaxWidth().height(232.dp)
                )

                // Core Telemetry Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniSpec("TOP SPEED", "${displayCar.effectiveTopSpeedKmh().roundToInt()} KM/H")
                    MiniSpec("ACCEL", "${(displayCar.effectiveAccel() * 100).roundToInt()}")
                    MiniSpec("HANDLING", "${(displayCar.effectiveHandling() * 100).roundToInt()}")
                    MiniSpec("NITRO", "${(displayCar.effectiveNitro() * 100).roundToInt()}")
                }

                // Equip / Unlock Button
                val isEquipped = profile?.selectedCarId == inspectedSpec.id
                if (ownedInspected != null) {
                    Button(
                        onClick = { onSelectOrUnlockCar(inspectedSpec.id) },
                        enabled = !isEquipped,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isEquipped) NeonEmerald.copy(alpha = 0.25f) else ElectricCyan,
                            contentColor = if (isEquipped) NeonEmerald else ObsidianAsphalt
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("equip_car_button")
                    ) {
                        Icon(
                            imageVector = if (isEquipped) Icons.Filled.Check else Icons.Filled.DirectionsCar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEquipped) "EQUIPPED FOR RACE" else "EQUIP VEHICLE", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    val canAfford = (profile?.credits ?: 0L) >= inspectedSpec.unlockCost
                    Button(
                        onClick = { onSelectOrUnlockCar(inspectedSpec.id) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampionshipGold,
                            contentColor = ObsidianAsphalt
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unlock_car_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (canAfford) "UNLOCK FOR ${inspectedSpec.unlockCost} CR" else "NEED ${inspectedSpec.unlockCost} CR",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun FleetLineupSection(compact: Boolean) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 86.dp else 106.dp)
                    .border(1.dp, CarbonBorder, RoundedCornerShape(16.dp))
                    .testTag("car_lineup_photo_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_car_lineup_1797265172042),
                        contentDescription = "Apex Neon garage hypercar lineup photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        ObsidianAsphalt.copy(alpha = 0.88f),
                                        ObsidianAsphalt.copy(alpha = 0.35f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "6 HYPERCAR CHASSIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Midnight Fleet Lineup",
                            style = MaterialTheme.typography.titleMedium,
                            color = TitaniumWhite,
                            fontWeight = FontWeight.Bold
                        )
                        if (!compact) {
                            Text(
                                text = "Tap any chassis below to inspect 3D PBR body",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(CarCatalog.cars) { spec ->
                    val owned = ownedCars.any { it.carId == spec.id }
                    val selected = inspectedCarId == spec.id
                    Surface(
                        color = if (selected) CarbonElevated else CarbonPanel,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(156.dp)
                            .border(
                                1.5.dp,
                                if (selected) ElectricCyan else CarbonBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                inspectedCarId = spec.id
                                soundEngine.playShowroomRev(spec.id)
                            }
                            .testTag("car_card_${spec.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(spec.tier.label, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(spec.name, style = MaterialTheme.typography.titleMedium, color = TitaniumWhite, maxLines = 1)
                            Text(
                                text = if (owned) "OWNED" else "${spec.unlockCost} CR",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (owned) NeonEmerald else ChampionshipGold
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun CustomizationTabBar() {
        TabRow(
            selectedTabIndex = garageTab,
            containerColor = CarbonPanel,
            contentColor = ElectricCyan,
            modifier = Modifier.clip(RoundedCornerShape(14.dp))
        ) {
            Tab(
                selected = garageTab == 0,
                onClick = { garageTab = 0 },
                text = { Text("UPGRADES") },
                icon = { Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = garageTab == 1,
                onClick = { garageTab = 1 },
                text = { Text("TUNING") },
                icon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = garageTab == 2,
                onClick = { garageTab = 2 },
                text = { Text("VISUALS") },
                icon = { Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > maxHeight || maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left Pane: Racer Header + Live 3D PBR Showroom
                Column(
                    modifier = Modifier
                        .weight(0.47f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeaderBar(compact = true)
                    CarShowcaseCard(
                        modifier = Modifier.weight(1f),
                        compact = true
                    )
                }

                // Right Pane: Scrollable Street Tracks, Car Fleet, Upgrades/Tuning/Visuals
                LazyColumn(
                    modifier = Modifier
                        .weight(0.53f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { TrackLaunchSection(compact = true) }
                    item { FleetLineupSection(compact = true) }
                    if (ownedInspected != null) {
                        item { CustomizationTabBar() }
                        when (garageTab) {
                            0 -> item {
                                UpgradePanel(
                                    car = ownedInspected,
                                    credits = profile?.credits ?: 0L,
                                    onUpgrade = { statKey -> onUpgradeStat(ownedInspected, statKey) }
                                )
                            }
                            1 -> item {
                                TuningPanel(
                                    car = ownedInspected,
                                    onSaveTuning = { gear, susp, drift, aero ->
                                        onSaveTuning(ownedInspected.carId, gear, susp, drift, aero)
                                    }
                                )
                            }
                            2 -> item {
                                VisualsPanel(
                                    paintHex = previewPaintHex,
                                    glowHex = previewGlowHex,
                                    rim = previewRimStyle,
                                    onPaintChanged = { previewPaintHex = it },
                                    onGlowChanged = { previewGlowHex = it },
                                    onRimChanged = { previewRimStyle = it },
                                    onSaveVisuals = {
                                        onSaveVisuals(ownedInspected.carId, previewPaintHex, previewGlowHex, previewRimStyle)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { HeaderBar(compact = false) }
                item { TrackLaunchSection(compact = false) }
                item { CarShowcaseCard(compact = false) }
                item { FleetLineupSection(compact = false) }
                if (ownedInspected != null) {
                    item { CustomizationTabBar() }
                    when (garageTab) {
                        0 -> item {
                            UpgradePanel(
                                car = ownedInspected,
                                credits = profile?.credits ?: 0L,
                                onUpgrade = { statKey -> onUpgradeStat(ownedInspected, statKey) }
                            )
                        }
                        1 -> item {
                            TuningPanel(
                                car = ownedInspected,
                                onSaveTuning = { gear, susp, drift, aero ->
                                    onSaveTuning(ownedInspected.carId, gear, susp, drift, aero)
                                }
                            )
                        }
                        2 -> item {
                            VisualsPanel(
                                paintHex = previewPaintHex,
                                glowHex = previewGlowHex,
                                rim = previewRimStyle,
                                onPaintChanged = { previewPaintHex = it },
                                onGlowChanged = { previewGlowHex = it },
                                onRimChanged = { previewRimStyle = it },
                                onSaveVisuals = {
                                    onSaveVisuals(ownedInspected.carId, previewPaintHex, previewGlowHex, previewRimStyle)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsDialog && profile != null) {
        var nameInput by remember { mutableStateOf(profile.racerName) }
        var touchDriveDefault by remember { mutableStateOf(profile.touchDriveDefault) }
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = CarbonPanel,
            modifier = Modifier.widthIn(max = 560.dp),
            title = { Text("Racer & Graphics Settings", color = TitaniumWhite) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 28) nameInput = it },
                        label = { Text("Racer Callsign") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("racer_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default TouchDrive Assist", color = TitaniumWhite, style = MaterialTheme.typography.titleMedium)
                            Text("Auto-steer along neon lines (toggleable mid-race)", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = touchDriveDefault,
                            onCheckedChange = { touchDriveDefault = it }
                        )
                    }

                    Text("Graphics Quality", color = ElectricCyan, style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GraphicsQualityPreset.entries) { preset ->
                            FilterChip(
                                selected = graphicsSettings.quality == preset,
                                onClick = { onSelectQuality(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag("quality_chip_${preset.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = graphicsSettings.quality.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text("Time of Day & Weather", color = ChampionshipGold, style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TimeOfDayPreset.entries) { tod ->
                            FilterChip(
                                selected = graphicsSettings.timeOfDay == tod,
                                onClick = { onSelectTimeOfDay(tod) },
                                label = { Text(tod.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChampionshipGold.copy(alpha = 0.22f),
                                    selectedLabelColor = ChampionshipGold
                                ),
                                modifier = Modifier.testTag("tod_chip_${tod.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Car Engine & Race SFX", color = TitaniumWhite, style = MaterialTheme.typography.titleMedium)
                            Text("Formula 1 engine rev, drift screech, nitro boost & impacts", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = graphicsSettings.soundEnabled,
                            onCheckedChange = { onToggleSound(it) },
                            modifier = Modifier.testTag("settings_sound_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSettings(nameInput, touchDriveDefault)
                        showSettingsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt)
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("CANCEL") }
            }
        )
    }
}

@Composable
private fun UpgradePanel(
    car: GarageCar,
    credits: Long,
    onUpgrade: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        UpgradeRow("Top Speed", "speedLevel", car.speedLevel, credits, onUpgrade)
        UpgradeRow("Acceleration", "accelLevel", car.accelLevel, credits, onUpgrade)
        UpgradeRow("Handling & Grip", "handlingLevel", car.handlingLevel, credits, onUpgrade)
        UpgradeRow("Nitro Shockwave", "nitroLevel", car.nitroLevel, credits, onUpgrade)
    }
}

@Composable
private fun UpgradeRow(
    title: String,
    statKey: String,
    level: Long,
    credits: Long,
    onUpgrade: (String) -> Unit
) {
    val cost = GarageCar.upgradeCostForNextLevel(level)
    val isMax = level >= 5L
    val progress by animateFloatAsState(
        targetValue = (level / 5f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "upgrade_bar"
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonPanel),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$title  •  LVL $level/5", style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(CarbonElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(8.dp)
                            .background(Brush.horizontalGradient(listOf(ElectricCyan, HyperMagenta)))
                    )
                }
            }
            Button(
                onClick = { onUpgrade(statKey) },
                enabled = !isMax && credits >= cost,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                modifier = Modifier.height(48.dp).testTag("upgrade_${statKey}_button")
            ) {
                if (isMax) {
                    Text("MAX", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$cost CR", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun TuningPanel(
    car: GarageCar,
    onSaveTuning: (Double, Double, Double, Double) -> Unit
) {
    var gear by remember(car.carId, car.gearRatio) { mutableFloatStateOf(car.gearRatio.toFloat()) }
    var susp by remember(car.carId, car.suspensionStiffness) { mutableFloatStateOf(car.suspensionStiffness.toFloat()) }
    var drift by remember(car.carId, car.driftBias) { mutableFloatStateOf(car.driftBias.toFloat()) }
    var aero by remember(car.carId, car.downforce) { mutableFloatStateOf(car.downforce.toFloat()) }

    val previewCar = car.copy(
        gearRatio = gear.toDouble(),
        suspensionStiffness = susp.toDouble(),
        driftBias = drift.toDouble(),
        downforce = aero.toDouble()
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonPanel),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "PREVIEW: ${previewCar.effectiveTopSpeedKmh().roundToInt()} KM/H  •  PR ${previewCar.performanceRating()}",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan
            )
            TuningSlider("Final Gear Ratio", "Accel", "Top Speed", gear) { gear = it }
            TuningSlider("Suspension Stiffness", "Soft", "Track Stiff", susp) { susp = it }
            TuningSlider("Drift Bias", "Tight Grip", "Deep Slide", drift) { drift = it }
            TuningSlider("Aero Downforce", "Low Drag", "High Grip", aero) { aero = it }

            Button(
                onClick = { onSaveTuning(gear.toDouble(), susp.toDouble(), drift.toDouble(), aero.toDouble()) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_tuning_button")
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("APPLY PHYSICS TUNING", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TuningSlider(
    title: String,
    leftLabel: String,
    rightLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
            Text("${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = CarbonElevated
            )
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(leftLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rightLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VisualsPanel(
    paintHex: String,
    glowHex: String,
    rim: String,
    onPaintChanged: (String) -> Unit,
    onGlowChanged: (String) -> Unit,
    onRimChanged: (String) -> Unit,
    onSaveVisuals: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonPanel),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Body Metallic Paint", style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(PaintSwatches) { hex ->
                    val col = parseComposeColor(hex)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                if (paintHex == hex) 3.dp else 1.dp,
                                if (paintHex == hex) TitaniumWhite else CarbonBorder,
                                CircleShape
                            )
                            .clickable { onPaintChanged(hex) }
                    )
                }
            }

            Text("Neon Underglow", style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(UnderglowSwatches) { hex ->
                    val col = parseComposeColor(hex)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                if (glowHex == hex) 3.dp else 1.dp,
                                if (glowHex == hex) TitaniumWhite else CarbonBorder,
                                CircleShape
                            )
                            .clickable { onGlowChanged(hex) }
                    )
                }
            }

            Text("Forged Rims", style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RimStyle.entries) { style ->
                    FilterChip(
                        selected = rim == style.name,
                        onClick = { onRimChanged(style.name) },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }

            Button(
                onClick = onSaveVisuals,
                colors = ButtonDefaults.buttonColors(containerColor = HyperMagenta, contentColor = TitaniumWhite),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_visuals_button")
            ) {
                Text("SAVE CUSTOM LIVERY", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ShowroomGLView(
    spec: CarSpec,
    paintHex: String,
    underglowHex: String,
    rimStyle: RimStyle,
    quality: GraphicsQualityPreset,
    cameraPreset: ShowroomCameraPreset,
    soundEnabled: Boolean,
    onSelectPreset: (ShowroomCameraPreset) -> Unit,
    onRevEngine: () -> Unit,
    onPauseAudio: () -> Unit,
    modifier: Modifier = Modifier,
    viewportModifier: Modifier = Modifier
        .fillMaxWidth()
        .height(232.dp)
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember {
        ShowroomRenderer(
            initialSpec = spec,
            initialPaintHex = paintHex,
            initialUnderglowHex = underglowHex,
            initialRimStyle = rimStyle,
            initialQuality = quality
        )
    }

    LaunchedEffect(spec.id, paintHex, underglowHex, rimStyle) {
        renderer.updateCarAppearance(spec, paintHex, underglowHex, rimStyle)
    }
    LaunchedEffect(quality) {
        renderer.qualityPreset = quality
    }
    LaunchedEffect(cameraPreset) {
        renderer.applyCameraPreset(cameraPreset)
    }

    var glViewRef by remember { mutableStateOf<Egl3TextureView?>(null) }
    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    glViewRef?.onPause()
                    onPauseAudio()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef?.onPause()
            onPauseAudio()
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = viewportModifier
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianAsphalt)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        renderer.onOrbitDrag(dragAmount.x, dragAmount.y)
                    }
                }
                .testTag("garage_3d_showroom")
        ) {
            AndroidView(
                factory = { ctx ->
                    Egl3TextureView(ctx, renderer).also { view ->
                        glViewRef = view
                    }
                },
                update = { view -> glViewRef = view },
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = ObsidianAsphalt.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Drag to rotate 3D car",
                        tint = ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "360° PBR",
                        style = MaterialTheme.typography.labelSmall,
                        color = TitaniumWhite
                    )
                }
            }
            Surface(
                color = ObsidianAsphalt.copy(alpha = 0.78f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .border(
                        1.dp,
                        if (soundEnabled) ElectricCyan.copy(alpha = 0.75f) else CarbonBorder,
                        RoundedCornerShape(14.dp)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = soundEnabled) { onRevEngine() }
                    .testTag("showroom_rev_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = "Rev car engine",
                        tint = if (soundEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (soundEnabled) "REV ENGINE" else "MUTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (soundEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ShowroomCameraPreset.entries) { preset ->
                FilterChip(
                    selected = cameraPreset == preset,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("showroom_cam_${preset.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun TrackMapPreviewCard(track: TrackSpec, compact: Boolean = false) {
    val world by produceState<TrackWorld?>(
        initialValue = TrackWorld.peekCached(track.id),
        key1 = track.id
    ) {
        if (value == null) {
            value = withContext(Dispatchers.Default) { TrackWorld.cached(track.id) }
        }
    }
    var cachedRouteKey by remember(track.id) { mutableStateOf("") }
    val cachedRoutePath = remember(track.id) { Path() }
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonPanel),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 124.dp else 148.dp)
            .border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .testTag("track_map_preview_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_track_map_1797265171619),
                contentDescription = "${track.name} street race map photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                ObsidianAsphalt.copy(alpha = 0.90f),
                                ObsidianAsphalt.copy(alpha = 0.58f),
                                ObsidianAsphalt.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = if (track.isSprint) HyperMagenta.copy(alpha = 0.25f) else ElectricCyan.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (track.isSprint) "POINT-TO-POINT SPRINT" else "STREET CIRCUIT • ${track.laps} LAPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (track.isSprint) HyperMagenta else ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TitaniumWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = track.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TitaniumWhite.copy(alpha = 0.82f),
                        maxLines = 2
                    )
                    Text(
                        text = track.lengthLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ChampionshipGold
                    )
                }

                // Live Route Minimap Blueprint Overlay
                Box(
                    modifier = Modifier
                        .size(108.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianAsphalt.copy(alpha = 0.78f))
                        .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    val loadedWorld = world
                    if (loadedWorld != null) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pts = loadedWorld.splinePoints
                            if (pts.size >= 2) {
                                val minX = loadedWorld.minX
                                val minZ = loadedWorld.minZ
                                val spanX = loadedWorld.spanX
                                val spanZ = loadedWorld.spanZ
                                val scale = minOf(size.width / spanX, size.height / spanZ) * 0.88f
                                val offX = (size.width - spanX * scale) * 0.5f - minX * scale
                                val offY = (size.height - spanZ * scale) * 0.5f - minZ * scale

                                val routeKey = "${loadedWorld.trackId}:${size.width.toInt()}x${size.height.toInt()}"
                                if (cachedRouteKey != routeKey) {
                                    cachedRoutePath.reset()
                                    pts.forEachIndexed { idx, p ->
                                        val px = p.x * scale + offX
                                        val py = p.z * scale + offY
                                        if (idx == 0) cachedRoutePath.moveTo(px, py) else cachedRoutePath.lineTo(px, py)
                                    }
                                    if (loadedWorld.isClosedLoop) cachedRoutePath.close()
                                    cachedRouteKey = routeKey
                                }
                                drawPath(
                                    path = cachedRoutePath,
                                    color = ElectricCyan.copy(alpha = 0.35f),
                                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                                )
                                drawPath(
                                    path = cachedRoutePath,
                                    color = ElectricCyan,
                                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                                )

                                // Highlight subway underpass tunnel segments in magenta
                                for (i in 0 until pts.size - 1) {
                                    if (loadedWorld.tunnelMask[i]) {
                                        val a = pts[i]
                                        val b = pts[i + 1]
                                        drawLine(
                                            color = HyperMagenta,
                                            start = Offset(a.x * scale + offX, a.z * scale + offY),
                                            end = Offset(b.x * scale + offX, b.z * scale + offY),
                                            strokeWidth = 4.5f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }

                                // Start / Finish Marker
                                val start = pts.first()
                                drawCircle(
                                    color = ChampionshipGold,
                                    radius = 5.5f,
                                    center = Offset(start.x * scale + offX, start.z * scale + offY)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSpec(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
    }
}

fun parseComposeColor(hex: String): Color {
    return try {
        val clean = hex.removePrefix("#")
        Color(("FF$clean").toLong(16))
    } catch (_: Exception) {
        ElectricCyan
    }
}
