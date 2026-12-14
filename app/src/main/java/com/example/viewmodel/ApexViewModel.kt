package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApexRepository
import com.example.data.model.CarCatalog
import com.example.data.model.GarageCar
import com.example.data.model.MultiplayerRace
import com.example.data.model.RaceTelemetry
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentTop3
import com.example.data.model.UserProfile
import com.example.data.model.VipDirectMessage
import com.example.data.model.VipLoungeMessage
import com.example.data.model.VipThread
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class ApexViewModel(
    private val repository: ApexRepository,
    val currentUserId: String
) : ViewModel() {

    val currentMonthKey: String = repository.currentMonthKey()
    val isHostUser: Boolean = repository.isCurrentUserHost()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeRaceId = MutableStateFlow<String?>(null)
    val activeRaceId: StateFlow<String?> = _activeRaceId.asStateFlow()

    private val _selectedVipThreadPlayerId = MutableStateFlow<String?>(null)
    val selectedVipThreadPlayerId: StateFlow<String?> = _selectedVipThreadPlayerId.asStateFlow()

    init {
        viewModelScope.launch {
            val displayName = Firebase.auth.currentUser?.displayName
            val result = repository.ensureStarterProfileAndGarage(displayName)
            result.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to initialize garage"
            }
        }
    }

    private fun <T> Flow<T>.toUiState(
        tag: String,
        fallbackError: String
    ): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(tag, fallbackError, rootError)
            emit(UiState.Error(rootError.message ?: fallbackError))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile()
            .toUiState("ApexVM", "Failed to load racer profile")

    val garageCarsState: StateFlow<UiState<List<GarageCar>>> =
        repository.observeGarageCars()
            .toUiState("ApexVM", "Failed to load garage cars")

    val waitingRacesState: StateFlow<UiState<List<MultiplayerRace>>> =
        repository.observeWaitingRaces()
            .toUiState("ApexVM", "Failed to load multiplayer lobbies")

    val myRacesState: StateFlow<UiState<List<MultiplayerRace>>> =
        repository.observeMyRaces()
            .toUiState("ApexVM", "Failed to load joined races")

    val activeRaceState: StateFlow<MultiplayerRace?> = _activeRaceId
        .flatMapLatest { raceId ->
            if (raceId.isNullOrBlank()) flowOf(null)
            else repository.observeRace(raceId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("ApexVM", "Failed observing race $raceId", error)
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeRaceRacersState: StateFlow<List<RaceTelemetry>> = _activeRaceId
        .flatMapLatest { raceId ->
            if (raceId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeRaceRacers(raceId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("ApexVM", "Failed observing racers for $raceId", error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val leaderboardState: StateFlow<UiState<List<TournamentEntry>>> =
        repository.observeTournamentLeaderboard(currentMonthKey)
            .toUiState("ApexVM", "Failed to load monthly tournament leaderboard")

    val top3State: StateFlow<UiState<TournamentTop3?>> =
        repository.observeTournamentTop3(currentMonthKey)
            .toUiState("ApexVM", "Failed to load Top-3 VIP roster")

    val hostVipThreadsState: StateFlow<UiState<List<VipThread>>> =
        if (isHostUser) {
            repository.observeAllVipThreadsForHost()
                .toUiState("ApexVM", "Failed to load VIP inbox threads")
        } else {
            MutableStateFlow<UiState<List<VipThread>>>(UiState.Success(emptyList())).asStateFlow()
        }

    val activeVipThreadPlayerId: StateFlow<String> = _selectedVipThreadPlayerId
        .map { selected ->
            if (isHostUser && !selected.isNullOrBlank()) selected else currentUserId
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), currentUserId)

    val vipDirectMessagesState: StateFlow<UiState<List<VipDirectMessage>>> =
        activeVipThreadPlayerId
            .flatMapLatest { targetPlayerId ->
                if (targetPlayerId.isBlank()) flowOf(emptyList())
                else repository.observeVipDirectMessages(targetPlayerId)
            }
            .toUiState("ApexVM", "Failed to load VIP direct messages")

    val vipLoungeMessagesState: StateFlow<UiState<List<VipLoungeMessage>>> =
        repository.observeVipLoungeMessages(currentMonthKey)
            .toUiState("ApexVM", "Failed to load VIP Lounge messages")

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun selectActiveRace(raceId: String?) {
        _activeRaceId.value = raceId
    }

    fun selectVipThread(playerId: String) {
        _selectedVipThreadPlayerId.value = playerId
    }

    // --- Garage Actions ---

    fun selectOrUnlockCar(carId: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        val owned = (garageCarsState.value as? UiState.Success)?.data?.any { it.carId == carId } ?: false
        viewModelScope.launch {
            val res = repository.selectOrUnlockCar(carId, profile.credits, owned)
            res.onSuccess {
                val spec = CarCatalog.byId(carId)
                _statusBanner.value = if (owned) "${spec.name} equipped" else "Unlocked & equipped ${spec.name}!"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Car action failed"
            }
        }
    }

    fun upgradeCarStat(car: GarageCar, statKey: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = repository.upgradeCarStat(car, statKey, profile.credits)
            res.onSuccess {
                _statusBanner.value = "Component upgraded!"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Upgrade failed"
            }
        }
    }

    fun saveCarTuning(
        carId: String,
        gearRatio: Double,
        suspensionStiffness: Double,
        driftBias: Double,
        downforce: Double
    ) {
        viewModelScope.launch {
            val res = repository.saveCarTuning(carId, gearRatio, suspensionStiffness, driftBias, downforce)
            res.onSuccess { _statusBanner.value = "Tuning setup saved to cloud garage" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save tuning" }
        }
    }

    fun saveCarVisuals(carId: String, paintHex: String, underglowHex: String, rimStyle: String) {
        viewModelScope.launch {
            val res = repository.saveCarVisuals(carId, paintHex, underglowHex, rimStyle)
            res.onSuccess { _statusBanner.value = "Visual customization saved" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save visuals" }
        }
    }

    fun updateRacerSettings(racerName: String, touchDriveDefault: Boolean) {
        viewModelScope.launch {
            val res = repository.updateRacerSettings(racerName, touchDriveDefault)
            res.onSuccess { _statusBanner.value = "Racer profile updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update settings" }
        }
    }

    // --- Multiplayer Actions ---

    fun createMultiplayerRace(
        roomName: String,
        trackId: String,
        maxPlayers: Long,
        onCreated: (String) -> Unit
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        val cars = (garageCarsState.value as? UiState.Success)?.data.orEmpty()
        val activeCar = cars.firstOrNull { it.carId == profile.selectedCarId } ?: cars.firstOrNull()
        val carId = activeCar?.carId ?: "apex_volt"
        val paintHex = activeCar?.paintHex ?: "#00F0FF"

        viewModelScope.launch {
            val res = repository.createMultiplayerRace(
                racerName = profile.racerName,
                roomName = roomName,
                trackId = trackId,
                carId = carId,
                paintHex = paintHex,
                maxPlayers = maxPlayers
            )
            res.onSuccess { raceId ->
                _activeRaceId.value = raceId
                onCreated(raceId)
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Could not create race lobby"
            }
        }
    }

    fun joinMultiplayerRace(race: MultiplayerRace, onJoined: () -> Unit = {}) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        val cars = (garageCarsState.value as? UiState.Success)?.data.orEmpty()
        val activeCar = cars.firstOrNull { it.carId == profile.selectedCarId } ?: cars.firstOrNull()
        val carId = activeCar?.carId ?: "apex_volt"
        val paintHex = activeCar?.paintHex ?: "#00F0FF"

        viewModelScope.launch {
            val res = repository.joinMultiplayerRace(race, profile.racerName, carId, paintHex)
            res.onSuccess {
                _activeRaceId.value = race.id
                onJoined()
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to join lobby"
            }
        }
    }

    fun startMultiplayerRace(raceId: String) {
        viewModelScope.launch {
            repository.startMultiplayerRace(raceId).onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to start race"
            }
        }
    }

    fun leaveMultiplayerRace(race: MultiplayerRace) {
        viewModelScope.launch {
            repository.leaveOrDeleteMultiplayerRace(race).onSuccess {
                if (_activeRaceId.value == race.id) _activeRaceId.value = null
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to leave lobby"
            }
        }
    }

    fun syncMultiplayerTelemetry(
        race: MultiplayerRace,
        car: GarageCar,
        posX: Double,
        posZ: Double,
        yaw: Double,
        speedKmh: Double,
        lap: Long,
        progress: Double,
        finishedMs: Long
    ) {
        viewModelScope.launch {
            repository.updateRaceTelemetry(
                raceId = race.id,
                carId = car.carId,
                paintHex = car.paintHex,
                memberUids = race.memberUids,
                posX = posX,
                posZ = posZ,
                yaw = yaw,
                speedKmh = speedKmh,
                lap = lap,
                progress = progress,
                finishedMs = finishedMs
            )
            if (finishedMs > 0L) {
                repository.finishMultiplayerRace(race.id)
            }
        }
    }

    // --- Race Completion & Tournament ---

    fun completeDriveSession(
        isTournament: Boolean,
        didWin: Boolean,
        finishTimeMs: Long,
        bonusCredits: Int,
        car: GarageCar,
        onResult: (String) -> Unit
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val baseReward = if (didWin) 1400L else 650L
            val totalReward = baseReward + bonusCredits.toLong().coerceAtLeast(0L)
            repository.awardRaceRewards(
                earnedCredits = totalReward,
                didWin = didWin,
                countAsRace = true
            )

            if (isTournament && finishTimeMs >= 15_000L) {
                val tRes = repository.submitTournamentTime(
                    monthKey = currentMonthKey,
                    racerName = profile.racerName,
                    car = car,
                    rawTimeMs = finishTimeMs
                )
                tRes.onSuccess { improved ->
                    if (improved) {
                        onResult("New Personal Best! +$totalReward CR earned")
                    } else {
                        onResult("Run complete! +$totalReward CR earned")
                    }
                }.onFailure { err ->
                    onResult("+$totalReward CR earned (Leaderboard sync error: ${err.localizedMessage})")
                }
            } else {
                onResult("+$totalReward CR earned!")
            }
        }
    }

    // --- VIP Chat ---

    fun sendVipDirectMessage(
        targetPlayerId: String,
        targetPlayerName: String,
        vipRank: Int,
        body: String,
        onSent: () -> Unit
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val senderName = if (isHostUser) "Tournament Host" else (profile?.racerName ?: "VIP Racer")
        viewModelScope.launch {
            val res = repository.sendVipDirectMessage(
                playerId = targetPlayerId,
                playerName = targetPlayerName,
                monthKey = currentMonthKey,
                rank = vipRank,
                senderName = senderName,
                body = body
            )
            res.onSuccess { onSent() }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendVipLoungeMessage(body: String, onSent: () -> Unit) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val top3 = (top3State.value as? UiState.Success)?.data
        val rank = top3?.rankOf(currentUserId)
        val vipUids = top3?.vipUids().orEmpty()
        val senderName = if (isHostUser) "Tournament Host" else (profile?.racerName ?: "VIP Racer")
        viewModelScope.launch {
            val res = repository.sendVipLoungeMessage(
                monthKey = currentMonthKey,
                senderName = senderName,
                vipRank = rank,
                vipUids = vipUids,
                body = body
            )
            res.onSuccess { onSent() }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send lounge message" }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
