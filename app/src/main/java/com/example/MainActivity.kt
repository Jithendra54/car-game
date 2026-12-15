package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.authStateFlow
import com.example.data.ApexRepository
import com.example.data.model.GarageCar
import com.example.data.model.TrackCatalog
import com.example.game.GraphicsPreferencesRepository
import com.example.game.GraphicsSettingsState
import com.example.game.audio.CarSoundEngine
import com.example.game.gl.prewarmPbrTextures
import com.example.ui.screens.DriveLaunchConfig
import com.example.ui.screens.DriveScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.TournamentScreen
import com.example.ui.screens.VipPaddockScreen
import com.example.ui.theme.ApexNeonTheme
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.TelemetrySlate
import com.example.viewmodel.ApexViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await

const val ROUTE_GARAGE = "garage"
const val ROUTE_MULTIPLAYER = "multiplayer"
const val ROUTE_TOURNAMENT = "tournament"
const val ROUTE_VIP = "vip_paddock"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

private val HubTabs = listOf(
    NavTab(ROUTE_GARAGE, R.string.nav_garage, Icons.Filled.DirectionsCar, "nav_garage_tab"),
    NavTab(ROUTE_MULTIPLAYER, R.string.nav_multiplayer, Icons.Filled.Groups, "nav_multiplayer_tab"),
    NavTab(ROUTE_TOURNAMENT, R.string.nav_tournament, Icons.Filled.EmojiEvents, "nav_tournament_tab"),
    NavTab(ROUTE_VIP, R.string.nav_vip, Icons.Filled.WorkspacePremium, "nav_vip_tab")
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        setContent {
            ApexNeonTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var guestAuthError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(user) {
        if (user == null) {
            guestAuthError = null
            try {
                auth.signInAnonymously().await()
            } catch (error: Exception) {
                guestAuthError = error.localizedMessage
                    ?: "Guest mode could not start. Enable Anonymous sign-in in Firebase Authentication."
            }
        }
    }

    if (user == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianAsphalt),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            Text(
                text = guestAuthError ?: "Starting Apex Neon…",
                color = ElectricCyan
            )
        }
    } else {
        key(user.uid) {
            ApexMainShell(currentUserId = user.uid)
        }
    }
}

@Composable
fun ApexMainShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsPrefsRepo = remember(context) { GraphicsPreferencesRepository(context) }
    val graphicsSettings by graphicsPrefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = GraphicsSettingsState())
    val soundEngine = remember(context) { CarSoundEngine(context) }
    LaunchedEffect(graphicsSettings.soundEnabled) {
        soundEngine.enabled = graphicsSettings.soundEnabled
    }
    DisposableEffect(soundEngine) {
        onDispose { soundEngine.release() }
    }

    val viewModel: ApexViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ApexViewModel(ApexRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val garageState by viewModel.garageCarsState.collectAsStateWithLifecycle()
    val waitingRacesState by viewModel.waitingRacesState.collectAsStateWithLifecycle()
    val myRacesState by viewModel.myRacesState.collectAsStateWithLifecycle()
    val activeRace by viewModel.activeRaceState.collectAsStateWithLifecycle()
    val activeRacers by viewModel.activeRaceRacersState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val top3State by viewModel.top3State.collectAsStateWithLifecycle()
    val hostThreadsState by viewModel.hostVipThreadsState.collectAsStateWithLifecycle()
    val activeVipPlayerId by viewModel.activeVipThreadPlayerId.collectAsStateWithLifecycle()
    val directMessagesState by viewModel.vipDirectMessagesState.collectAsStateWithLifecycle()
    val loungeMessagesState by viewModel.vipLoungeMessagesState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            prewarmPbrTextures()
        }
    }

    var activeDriveConfig by remember { mutableStateOf<DriveLaunchConfig?>(null) }
    val isRacing = activeDriveConfig != null
    val view = LocalView.current
    var barsHiddenForRace by remember { mutableStateOf(false) }

    LaunchedEffect(isRacing, view) {
        val window = context.findActivity()?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isRacing && !barsHiddenForRace) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            barsHiddenForRace = true
        } else if (!isRacing && barsHiddenForRace) {
            controller.show(WindowInsetsCompat.Type.systemBars())
            barsHiddenForRace = false
        }
    }

    DisposableEffect(view) {
        onDispose {
            if (barsHiddenForRace) {
                context.findActivity()?.window?.let { window ->
                    WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val ownedCars = (garageState as? UiState.Success)?.data.orEmpty()
    val equippedCar = ownedCars.firstOrNull { it.carId == profile?.selectedCarId }
        ?: ownedCars.firstOrNull()
        ?: GarageCar(userId = currentUserId, carId = "apex_volt")

    val currentDriveConfig = activeDriveConfig
    if (currentDriveConfig != null) {
        DriveScreen(
            config = currentDriveConfig,
            car = equippedCar,
            initialTouchDrive = profile?.touchDriveDefault ?: false,
            graphicsSettings = graphicsSettings,
            soundEngine = soundEngine,
            onSelectQuality = { q -> scope.launch { graphicsPrefsRepo.setQuality(q) } },
            onSelectTimeOfDay = { t -> scope.launch { graphicsPrefsRepo.setTimeOfDay(t) } },
            onToggleSound = { enabled -> scope.launch { graphicsPrefsRepo.setSoundEnabled(enabled) } },
            currentUserId = currentUserId,
            remoteRacers = activeRacers,
            onSyncTelemetry = { race, snap ->
                viewModel.syncMultiplayerTelemetry(
                    race = race,
                    car = equippedCar,
                    posX = snap.posX.toDouble(),
                    posZ = snap.posZ.toDouble(),
                    yaw = snap.yaw.toDouble(),
                    speedKmh = snap.speedKmh.toDouble(),
                    lap = snap.lap.toLong().coerceAtLeast(1L),
                    progress = snap.progress.toDouble(),
                    finishedMs = snap.finishTimeMs
                )
            },
            onSessionComplete = { isTournament, didWin, finishTimeMs, bonusCredits, onSaved ->
                viewModel.completeDriveSession(
                    isTournament = isTournament,
                    didWin = didWin,
                    finishTimeMs = finishTimeMs,
                    bonusCredits = bonusCredits,
                    car = equippedCar,
                    onResult = onSaved
                )
            },
            onExit = {
                activeDriveConfig = null
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_GARAGE

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianAsphalt)
    ) {
        val useRail = maxWidth > maxHeight || maxWidth >= 560.dp

        Scaffold(
            containerColor = ObsidianAsphalt,
            contentWindowInsets = if (useRail) WindowInsets.safeDrawing else WindowInsets.navigationBars,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = CarbonPanel,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        HubTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_GARAGE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = if (tab.route == ROUTE_VIP) ChampionshipGold else ElectricCyan,
                                    selectedTextColor = if (tab.route == ROUTE_VIP) ChampionshipGold else ElectricCyan,
                                    indicatorColor = CarbonElevated,
                                    unselectedIconColor = TelemetrySlate,
                                    unselectedTextColor = TelemetrySlate
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CarbonPanel,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        HubTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_GARAGE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = if (tab.route == ROUTE_VIP) ChampionshipGold else ElectricCyan,
                                    selectedTextColor = if (tab.route == ROUTE_VIP) ChampionshipGold else ElectricCyan,
                                    indicatorColor = CarbonElevated,
                                    unselectedIconColor = TelemetrySlate,
                                    unselectedTextColor = TelemetrySlate
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_GARAGE
                    ) {
                        composable(ROUTE_GARAGE) {
                            GarageScreen(
                                profileState = profileState,
                                garageState = garageState,
                                isHostUser = viewModel.isHostUser,
                                graphicsSettings = graphicsSettings,
                                soundEngine = soundEngine,
                                onSelectQuality = { q -> scope.launch { graphicsPrefsRepo.setQuality(q) } },
                                onSelectTimeOfDay = { t -> scope.launch { graphicsPrefsRepo.setTimeOfDay(t) } },
                                onToggleSound = { enabled -> scope.launch { graphicsPrefsRepo.setSoundEnabled(enabled) } },
                                onSelectOrUnlockCar = viewModel::selectOrUnlockCar,
                                onUpgradeStat = viewModel::upgradeCarStat,
                                onSaveTuning = viewModel::saveCarTuning,
                                onSaveVisuals = viewModel::saveCarVisuals,
                                onUpdateSettings = viewModel::updateRacerSettings,
                                onLaunchStreetRace = { trackId ->
                                    soundEngine.stopShowroomRev()
                                    activeDriveConfig = DriveLaunchConfig(
                                        trackId = trackId,
                                        isTournament = false
                                    )
                                },
                                onSignOut = {
                                    Firebase.auth.signOut()
                                }
                            )
                        }

                        composable(ROUTE_MULTIPLAYER) {
                            MultiplayerScreen(
                                currentUserId = currentUserId,
                                waitingRacesState = waitingRacesState,
                                myRacesState = myRacesState,
                                activeRace = activeRace,
                                activeRacers = activeRacers,
                                onCreateRace = { name, trackId, maxPlayers ->
                                    viewModel.createMultiplayerRace(name, trackId, maxPlayers) {}
                                },
                                onJoinRace = { race -> viewModel.joinMultiplayerRace(race) },
                                onSelectActiveRace = viewModel::selectActiveRace,
                                onStartRace = viewModel::startMultiplayerRace,
                                onLeaveRace = viewModel::leaveMultiplayerRace,
                                onEnterLiveRace = { race ->
                                     soundEngine.stopShowroomRev()
                                     activeDriveConfig = DriveLaunchConfig(
                                         trackId = race.trackId,
                                         isTournament = false,
                                         multiplayerRace = race
                                     )
                                 }
                            )
                        }

                        composable(ROUTE_TOURNAMENT) {
                            TournamentScreen(
                                monthKey = viewModel.currentMonthKey,
                                currentUserId = currentUserId,
                                leaderboardState = leaderboardState,
                                top3State = top3State,
                                onLaunchTournamentRace = {
                                    soundEngine.stopShowroomRev()
                                    activeDriveConfig = DriveLaunchConfig(
                                        trackId = TrackCatalog.defaultCircuitTrack.id,
                                        isTournament = true
                                    )
                                },
                                onOpenVipPaddock = {
                                    navController.navigate(ROUTE_VIP) {
                                        popUpTo(ROUTE_GARAGE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }

                        composable(ROUTE_VIP) {
                            VipPaddockScreen(
                                monthKey = viewModel.currentMonthKey,
                                currentUserId = currentUserId,
                                isHostUser = viewModel.isHostUser,
                                profile = profile,
                                top3State = top3State,
                                leaderboardState = leaderboardState,
                                hostThreadsState = hostThreadsState,
                                activeThreadPlayerId = activeVipPlayerId,
                                directMessagesState = directMessagesState,
                                loungeMessagesState = loungeMessagesState,
                                onSelectVipThread = viewModel::selectVipThread,
                                onSendDirectMessage = viewModel::sendVipDirectMessage,
                                onSendLoungeMessage = viewModel::sendVipLoungeMessage,
                                onGoToTournament = {
                                    navController.navigate(ROUTE_TOURNAMENT) {
                                        popUpTo(ROUTE_GARAGE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
