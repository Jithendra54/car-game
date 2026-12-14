package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.CarCatalog
import com.example.data.model.GarageCar
import com.example.data.model.HostConfig
import com.example.data.model.MultiplayerRace
import com.example.data.model.RaceTelemetry
import com.example.data.model.RimStyle
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentTop3
import com.example.data.model.UserProfile
import com.example.data.model.VipDirectMessage
import com.example.data.model.VipLoungeMessage
import com.example.data.model.VipThread
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ApexRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isCurrentUserHost(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(HostConfig.HOST_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun currentMonthKey(): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    }

    private fun sanitizeRacerName(raw: String?): String {
        val cleaned = raw.orEmpty().trim().take(28)
        return if (cleaned.length >= 2) cleaned else "ApexRacer"
    }

    private fun <T> Flow<T>.wrapFirestoreErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Profile & Garage ---

    suspend fun ensureStarterProfileAndGarage(displayName: String?): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val safeName = sanitizeRacerName(displayName)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "racerName" to safeName,
                    "credits" to 6000L,
                    "totalWins" to 0L,
                    "totalRaces" to 0L,
                    "selectedCarId" to "apex_volt",
                    "touchDriveDefault" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()
            }

            val starterCarRef = userRef.collection("garage").document("apex_volt")
            path = starterCarRef.path
            val starterSnap = starterCarRef.get().await()
            if (!starterSnap.exists()) {
                val spec = CarCatalog.byId("apex_volt")
                val carPayload = mapOf(
                    "userId" to uid,
                    "carId" to spec.id,
                    "speedLevel" to 1L,
                    "accelLevel" to 1L,
                    "handlingLevel" to 1L,
                    "nitroLevel" to 1L,
                    "gearRatio" to 0.5,
                    "suspensionStiffness" to 0.5,
                    "driftBias" to 0.5,
                    "downforce" to 0.5,
                    "paintHex" to spec.defaultPaintHex,
                    "underglowHex" to spec.defaultUnderglowHex,
                    "rimStyle" to RimStyle.CARBON_AERO.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                starterCarRef.set(carPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .wrapFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeGarageCars(): Flow<List<GarageCar>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/garage"
        emitAll(
            db.collection("users").document(uid).collection("garage")
                .snapshots()
                .map { snap ->
                    snap.toObjects(GarageCar::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun updateRacerSettings(racerName: String, touchDriveDefault: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeName = sanitizeRacerName(racerName)
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(
                mapOf(
                    "racerName" to safeName,
                    "touchDriveDefault" to touchDriveDefault,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun selectOrUnlockCar(carId: String, currentCredits: Long, alreadyOwned: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val spec = CarCatalog.byId(carId)
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            if (alreadyOwned) {
                userRef.update(
                    mapOf(
                        "selectedCarId" to spec.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(Unit)
            }

            require(currentCredits >= spec.unlockCost) {
                "Need ${spec.unlockCost} CR to unlock ${spec.name}"
            }
            val newCredits = (currentCredits - spec.unlockCost).coerceAtLeast(0L)
            val carRef = userRef.collection("garage").document(spec.id)
            val batch = db.batch()
            batch.set(
                carRef,
                mapOf(
                    "userId" to uid,
                    "carId" to spec.id,
                    "speedLevel" to 1L,
                    "accelLevel" to 1L,
                    "handlingLevel" to 1L,
                    "nitroLevel" to 1L,
                    "gearRatio" to 0.5,
                    "suspensionStiffness" to 0.5,
                    "driftBias" to 0.5,
                    "downforce" to 0.5,
                    "paintHex" to spec.defaultPaintHex,
                    "underglowHex" to spec.defaultUnderglowHex,
                    "rimStyle" to RimStyle.CARBON_AERO.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "credits" to newCredits,
                    "selectedCarId" to spec.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeCarStat(
        car: GarageCar,
        statKey: String,
        currentCredits: Long
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val currentLevel = when (statKey) {
                "speedLevel" -> car.speedLevel
                "accelLevel" -> car.accelLevel
                "handlingLevel" -> car.handlingLevel
                "nitroLevel" -> car.nitroLevel
                else -> error("Unknown stat key $statKey")
            }
            require(currentLevel in 1L..4L) { "Component already at MAX level 5" }
            val cost = GarageCar.upgradeCostForNextLevel(currentLevel)
            require(currentCredits >= cost) { "Insufficient credits ($cost CR needed)" }

            val userRef = db.collection("users").document(uid)
            val carRef = userRef.collection("garage").document(car.carId)
            path = carRef.path

            val batch = db.batch()
            batch.update(
                carRef,
                mapOf(
                    statKey to (currentLevel + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "credits" to (currentCredits - cost).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCarTuning(
        carId: String,
        gearRatio: Double,
        suspensionStiffness: Double,
        driftBias: Double,
        downforce: Double
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val carRef = db.collection("users").document(uid).collection("garage").document(carId)
            path = carRef.path
            carRef.update(
                mapOf(
                    "gearRatio" to gearRatio.coerceIn(0.0, 1.0),
                    "suspensionStiffness" to suspensionStiffness.coerceIn(0.0, 1.0),
                    "driftBias" to driftBias.coerceIn(0.0, 1.0),
                    "downforce" to downforce.coerceIn(0.0, 1.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCarVisuals(
        carId: String,
        paintHex: String,
        underglowHex: String,
        rimStyle: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")
            require(hexRegex.matches(paintHex) && hexRegex.matches(underglowHex)) {
                "Invalid color hex"
            }
            val carRef = db.collection("users").document(uid).collection("garage").document(carId)
            path = carRef.path
            carRef.update(
                mapOf(
                    "paintHex" to paintHex,
                    "underglowHex" to underglowHex,
                    "rimStyle" to rimStyle.take(32),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun awardRaceRewards(
        earnedCredits: Long,
        didWin: Boolean,
        countAsRace: Boolean = true
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snap = userRef.get().await()
            val currentCredits = (snap.getLong("credits") ?: 0L).coerceAtLeast(0L)
            val currentWins = (snap.getLong("totalWins") ?: 0L).coerceAtLeast(0L)
            val currentRaces = (snap.getLong("totalRaces") ?: 0L).coerceAtLeast(0L)
            userRef.update(
                mapOf(
                    "credits" to (currentCredits + earnedCredits.coerceAtLeast(0L)).coerceAtMost(10_000_000L),
                    "totalWins" to (if (didWin) currentWins + 1L else currentWins).coerceAtMost(100_000L),
                    "totalRaces" to (if (countAsRace) currentRaces + 1L else currentRaces).coerceAtMost(100_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Multiplayer Races ---

    fun observeWaitingRaces(): Flow<List<MultiplayerRace>> = flow {
        val uid = requireUserId()
        val path = "races"
        emitAll(
            db.collection("races")
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MultiplayerRace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyRaces(): Flow<List<MultiplayerRace>> = flow {
        val uid = requireUserId()
        val path = "races"
        emitAll(
            db.collection("races")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MultiplayerRace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeRace(raceId: String): Flow<MultiplayerRace?> = flow {
        val uid = requireUserId()
        val path = "races/$raceId"
        emitAll(
            db.collection("races").document(raceId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MultiplayerRace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .wrapFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeRaceRacers(raceId: String): Flow<List<RaceTelemetry>> = flow {
        val uid = requireUserId()
        val path = "races/$raceId/racers"
        emitAll(
            db.collection("races").document(raceId).collection("racers")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RaceTelemetry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createMultiplayerRace(
        racerName: String,
        roomName: String,
        trackId: String,
        carId: String,
        paintHex: String,
        maxPlayers: Long = 4L
    ): Result<String> {
        var path = "races"
        return try {
            val uid = requireUserId()
            val safeHost = sanitizeRacerName(racerName)
            val safeRoom = roomName.trim().take(40).ifBlank { "$safeHost's Neon Sprint" }
            val raceRef = db.collection("races").document()
            path = raceRef.path
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to safeHost,
                "roomName" to safeRoom,
                "trackId" to trackId,
                "status" to "waiting",
                "maxPlayers" to maxPlayers.coerceIn(2L, 6L),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            raceRef.set(payload).await()

            val racerRef = raceRef.collection("racers").document(uid)
            path = racerRef.path
            racerRef.set(
                mapOf(
                    "userId" to uid,
                    "raceId" to raceRef.id,
                    "racerName" to safeHost,
                    "carId" to carId,
                    "paintHex" to paintHex,
                    "memberUids" to listOf(uid),
                    "posX" to 0.0,
                    "posZ" to 0.0,
                    "yaw" to 0.0,
                    "speedKmh" to 0.0,
                    "lap" to 1L,
                    "progress" to 0.0,
                    "finishedMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(raceRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinMultiplayerRace(
        race: MultiplayerRace,
        racerName: String,
        carId: String,
        paintHex: String
    ): Result<Unit> {
        var path = "races/${race.id}"
        return try {
            val uid = requireUserId()
            val raceRef = db.collection("races").document(race.id)
            val updatedMembers = if (uid in race.memberUids) {
                race.memberUids
            } else {
                (race.memberUids + uid).distinct()
            }
            if (uid !in race.memberUids) {
                raceRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val racerRef = raceRef.collection("racers").document(uid)
            path = racerRef.path
            val existingRacer = racerRef.get().await()
            if (!existingRacer.exists()) {
                racerRef.set(
                    mapOf(
                        "userId" to uid,
                        "raceId" to race.id,
                        "racerName" to sanitizeRacerName(racerName),
                        "carId" to carId,
                        "paintHex" to paintHex,
                        "memberUids" to updatedMembers,
                        "posX" to 0.0,
                        "posZ" to 0.0,
                        "yaw" to 0.0,
                        "speedKmh" to 0.0,
                        "lap" to 1L,
                        "progress" to 0.0,
                        "finishedMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                racerRef.update(
                    mapOf(
                        "carId" to carId,
                        "paintHex" to paintHex,
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startMultiplayerRace(raceId: String): Result<Unit> {
        val path = "races/$raceId"
        return try {
            requireUserId()
            db.collection("races").document(raceId).update(
                mapOf(
                    "status" to "racing",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveOrDeleteMultiplayerRace(race: MultiplayerRace): Result<Unit> {
        val path = "races/${race.id}"
        return try {
            val uid = requireUserId()
            val raceRef = db.collection("races").document(race.id)
            if (race.hostId == uid && race.status == "waiting") {
                raceRef.delete().await()
            } else if (race.hostId != uid && uid in race.memberUids && race.status != "finished") {
                raceRef.update(
                    mapOf(
                        "memberUids" to race.memberUids.filterNot { it == uid },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRaceTelemetry(
        raceId: String,
        carId: String,
        paintHex: String,
        memberUids: List<String>,
        posX: Double,
        posZ: Double,
        yaw: Double,
        speedKmh: Double,
        lap: Long,
        progress: Double,
        finishedMs: Long
    ): Result<Unit> {
        var path = "races/$raceId/racers"
        return try {
            val uid = requireUserId()
            val racerRef = db.collection("races").document(raceId).collection("racers").document(uid)
            path = racerRef.path
            val safeMembers = if (uid in memberUids) memberUids else (memberUids + uid).take(6)
            racerRef.update(
                mapOf(
                    "carId" to carId,
                    "paintHex" to paintHex,
                    "memberUids" to safeMembers,
                    "posX" to posX.coerceIn(-19999.0, 19999.0),
                    "posZ" to posZ.coerceIn(-19999.0, 19999.0),
                    "yaw" to yaw.coerceIn(-99.0, 99.0),
                    "speedKmh" to speedKmh.coerceIn(-199.0, 649.0),
                    "lap" to lap.coerceIn(1L, 20L),
                    "progress" to progress.coerceIn(0.0, 1.0),
                    "finishedMs" to finishedMs.coerceIn(0L, 3_600_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishMultiplayerRace(raceId: String): Result<Unit> {
        val path = "races/$raceId"
        return try {
            val uid = requireUserId()
            val raceRef = db.collection("races").document(raceId)
            val snap = raceRef.get().await()
            val status = snap.getString("status")
            val winner = snap.getString("winnerId")
            if (status == "racing" && winner.isNullOrBlank()) {
                raceRef.update(
                    mapOf(
                        "status" to "finished",
                        "winnerId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Monthly Tournament & Top-3 VIP Verification ---

    fun observeTournamentLeaderboard(monthKey: String): Flow<List<TournamentEntry>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$monthKey/entries"
        emitAll(
            db.collection("tournaments").document(monthKey).collection("entries")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TournamentEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.bestTimeMs }
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTournamentTop3(monthKey: String): Flow<TournamentTop3?> = flow {
        val uid = requireUserId()
        val path = "tournaments/$monthKey/summary/top3"
        emitAll(
            db.collection("tournaments").document(monthKey).collection("summary").document("top3")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(TournamentTop3::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .wrapFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun submitTournamentTime(
        monthKey: String,
        racerName: String,
        car: GarageCar,
        rawTimeMs: Long
    ): Result<Boolean> {
        var path = "tournaments/$monthKey/entries"
        return try {
            val uid = requireUserId()
            val timeMs = rawTimeMs.coerceIn(15_000L, 600_000L)
            val safeName = sanitizeRacerName(racerName)
            val carSpec = car.spec()
            val carPr = car.performanceRating().toLong().coerceIn(100L, 9999L)

            val entriesCol = db.collection("tournaments").document(monthKey).collection("entries")
            val myEntryRef = entriesCol.document(uid)
            val top3Ref = db.collection("tournaments").document(monthKey).collection("summary").document("top3")
            path = myEntryRef.path

            val mySnap = myEntryRef.get().await()
            val existingBest = mySnap.getLong("bestTimeMs")
            if (existingBest != null && existingBest <= timeMs) {
                return Result.success(false)
            }

            // Read current leaderboard entries to compute authoritative Top 3
            val allEntries = entriesCol
                .whereEqualTo("monthKey", monthKey)
                .get()
                .await()
                .toObjects(TournamentEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.userId != uid && it.bestTimeMs >= 15_000L }

            val myUpdatedCandidate = TournamentEntry(
                id = uid,
                userId = uid,
                monthKey = monthKey,
                racerName = safeName,
                carId = car.carId,
                carName = carSpec.name,
                carPr = carPr,
                bestTimeMs = timeMs
            )

            val top3List = (allEntries + myUpdatedCandidate)
                .sortedBy { it.bestTimeMs }
                .take(3)

            val existingTop3Snap = top3Ref.get().await()
            val batch = db.batch()
            if (!mySnap.exists()) {
                batch.set(
                    myEntryRef,
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "racerName" to safeName,
                        "carId" to car.carId,
                        "carName" to carSpec.name,
                        "carPr" to carPr,
                        "bestTimeMs" to timeMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    myEntryRef,
                    mapOf(
                        "racerName" to safeName,
                        "carId" to car.carId,
                        "carName" to carSpec.name,
                        "carPr" to carPr,
                        "bestTimeMs" to timeMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (top3List.any { it.userId == uid }) {
                val p1 = top3List.getOrNull(0)
                val p2 = top3List.getOrNull(1)
                val p3 = top3List.getOrNull(2)
                val top3Payload = mapOf(
                    "monthKey" to monthKey,
                    "top1Uid" to (p1?.userId ?: ""),
                    "top1Name" to (p1?.racerName ?: ""),
                    "top1TimeMs" to (p1?.bestTimeMs ?: 0L),
                    "top2Uid" to (p2?.userId ?: ""),
                    "top2Name" to (p2?.racerName ?: ""),
                    "top2TimeMs" to (p2?.bestTimeMs ?: 0L),
                    "top3Uid" to (p3?.userId ?: ""),
                    "top3Name" to (p3?.racerName ?: ""),
                    "top3TimeMs" to (p3?.bestTimeMs ?: 0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!existingTop3Snap.exists()) {
                    batch.set(top3Ref, top3Payload)
                } else {
                    batch.update(
                        top3Ref,
                        top3Payload.filterKeys { it != "monthKey" }
                    )
                }
            }

            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- VIP Chat: Direct Messages to Host & Top-3 VIP Lounge ---

    fun observeVipThread(playerId: String): Flow<VipThread?> = flow {
        val uid = requireUserId()
        val path = "vipThreads/$playerId"
        emitAll(
            db.collection("vipThreads").document(playerId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(VipThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .wrapFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeAllVipThreadsForHost(): Flow<List<VipThread>> = flow {
        val uid = requireUserId()
        val path = "vipThreads"
        emitAll(
            db.collection("vipThreads")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VipThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeVipDirectMessages(playerId: String): Flow<List<VipDirectMessage>> = flow {
        val uid = requireUserId()
        val path = "vipThreads/$playerId/messages"
        emitAll(
            db.collection("vipThreads").document(playerId).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VipDirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun sendVipDirectMessage(
        playerId: String,
        playerName: String,
        monthKey: String,
        rank: Int,
        senderName: String,
        body: String
    ): Result<Unit> {
        var path = "vipThreads/$playerId"
        return try {
            val uid = requireUserId()
            val trimmed = body.trim().take(500)
            require(trimmed.isNotEmpty()) { "Message cannot be empty" }
            val isHost = isCurrentUserHost()
            val senderRole = if (isHost) "host" else "vip"

            val threadRef = db.collection("vipThreads").document(playerId)
            val threadSnap = threadRef.get().await()
            val msgRef = threadRef.collection("messages").document()
            path = msgRef.path

            val batch = db.batch()
            if (!threadSnap.exists()) {
                batch.set(
                    threadRef,
                    mapOf(
                        "playerId" to playerId,
                        "playerName" to sanitizeRacerName(playerName),
                        "monthKey" to monthKey,
                        "rank" to rank.coerceIn(1, 3).toLong(),
                        "lastMessage" to trimmed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    threadRef,
                    mapOf(
                        "playerName" to sanitizeRacerName(playerName),
                        "monthKey" to monthKey,
                        "rank" to rank.coerceIn(1, 3).toLong(),
                        "lastMessage" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                msgRef,
                mapOf(
                    "playerId" to playerId,
                    "senderId" to uid,
                    "senderName" to sanitizeRacerName(senderName),
                    "senderRole" to senderRole,
                    "monthKey" to monthKey,
                    "body" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeVipLoungeMessages(monthKey: String): Flow<List<VipLoungeMessage>> = flow {
        val uid = requireUserId()
        val path = "vipLounge/$monthKey/messages"
        val query = if (isCurrentUserHost()) {
            db.collection("vipLounge").document(monthKey).collection("messages")
        } else {
            db.collection("vipLounge").document(monthKey).collection("messages")
                .whereArrayContains("vipUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(VipLoungeMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .wrapFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun sendVipLoungeMessage(
        monthKey: String,
        senderName: String,
        vipRank: Int?,
        vipUids: List<String>,
        body: String
    ): Result<Unit> {
        var path = "vipLounge/$monthKey/messages"
        return try {
            val uid = requireUserId()
            val trimmed = body.trim().take(500)
            require(trimmed.isNotEmpty()) { "Message cannot be empty" }
            val isHost = isCurrentUserHost()
            val senderRole = if (isHost) "host" else "vip"
            val effectiveRank = if (isHost) 0L else (vipRank ?: 1).coerceIn(1, 3).toLong()
            val safeVipUids = vipUids.filter { it.isNotBlank() }.distinct().take(3)

            val msgRef = db.collection("vipLounge").document(monthKey).collection("messages").document()
            path = msgRef.path
            msgRef.set(
                mapOf(
                    "monthKey" to monthKey,
                    "senderId" to uid,
                    "senderName" to sanitizeRacerName(senderName),
                    "senderRole" to senderRole,
                    "vipRank" to effectiveRank,
                    "vipUids" to safeVipUids,
                    "body" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
