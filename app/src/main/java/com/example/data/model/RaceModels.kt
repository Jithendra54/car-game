package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToInt

enum class CarTier(val label: String) {
    STREET("STREET"),
    GT("GT CLASS"),
    PROTOTYPE("PROTOTYPE"),
    HYPER("HYPERCAR")
}

enum class RimStyle(val label: String) {
    CARBON_AERO("Carbon Aero"),
    NEON_FORGED("Neon Forged"),
    GOLD_MESH("Gold Mesh"),
    TITAN_SPLIT("Titan Split-5")
}

data class CarSpec(
    val id: String,
    val name: String,
    val manufacturer: String,
    val tier: CarTier,
    val unlockCost: Long,
    val baseSpeedKmh: Float,
    val baseAccel: Float,
    val baseHandling: Float,
    val baseNitro: Float,
    val defaultPaintHex: String,
    val defaultUnderglowHex: String,
    val bodyLength: Float = 4.5f,
    val bodyWidth: Float = 2.0f,
    val noseSlant: Float = 0.65f,
    val wingHeight: Float = 0.42f
)

object CarCatalog {
    val cars: List<CarSpec> = listOf(
        CarSpec(
            id = "apex_volt",
            name = "Apex Volt RS",
            manufacturer = "Apex Motors",
            tier = CarTier.STREET,
            unlockCost = 0L,
            baseSpeedKmh = 278f,
            baseAccel = 0.72f,
            baseHandling = 0.78f,
            baseNitro = 0.74f,
            defaultPaintHex = "#00F0FF",
            defaultUnderglowHex = "#00F0FF",
            bodyLength = 4.35f,
            bodyWidth = 1.95f,
            noseSlant = 0.58f,
            wingHeight = 0.30f
        ),
        CarSpec(
            id = "valkyrie_gt",
            name = "Valkyrie GT-R",
            manufacturer = "Nordik Corsa",
            tier = CarTier.GT,
            unlockCost = 3500L,
            baseSpeedKmh = 315f,
            baseAccel = 0.80f,
            baseHandling = 0.82f,
            baseNitro = 0.79f,
            defaultPaintHex = "#FF2A85",
            defaultUnderglowHex = "#FF2A85",
            bodyLength = 4.55f,
            bodyWidth = 2.02f,
            noseSlant = 0.64f,
            wingHeight = 0.40f
        ),
        CarSpec(
            id = "spectre_neon",
            name = "Spectre Neon X",
            manufacturer = "Kurogane Works",
            tier = CarTier.GT,
            unlockCost = 7500L,
            baseSpeedKmh = 338f,
            baseAccel = 0.85f,
            baseHandling = 0.86f,
            baseNitro = 0.84f,
            defaultPaintHex = "#7C4DFF",
            defaultUnderglowHex = "#00F0FF",
            bodyLength = 4.62f,
            bodyWidth = 2.05f,
            noseSlant = 0.70f,
            wingHeight = 0.46f
        ),
        CarSpec(
            id = "phantom_m9",
            name = "Phantom M9 Evo",
            manufacturer = "Veloce Tech",
            tier = CarTier.PROTOTYPE,
            unlockCost = 14000L,
            baseSpeedKmh = 368f,
            baseAccel = 0.90f,
            baseHandling = 0.89f,
            baseNitro = 0.88f,
            defaultPaintHex = "#00E676",
            defaultUnderglowHex = "#00E676",
            bodyLength = 4.72f,
            bodyWidth = 2.10f,
            noseSlant = 0.75f,
            wingHeight = 0.52f
        ),
        CarSpec(
            id = "aether_v12",
            name = "Aether V12 Hyper",
            manufacturer = "Aether Atelier",
            tier = CarTier.HYPER,
            unlockCost = 24000L,
            baseSpeedKmh = 398f,
            baseAccel = 0.95f,
            baseHandling = 0.93f,
            baseNitro = 0.92f,
            defaultPaintHex = "#FFB800",
            defaultUnderglowHex = "#FFB800",
            bodyLength = 4.80f,
            bodyWidth = 2.14f,
            noseSlant = 0.80f,
            wingHeight = 0.56f
        ),
        CarSpec(
            id = "zenith_hyperion",
            name = "Zenith Hyperion",
            manufacturer = "Apex Skunkworks",
            tier = CarTier.HYPER,
            unlockCost = 40000L,
            baseSpeedKmh = 425f,
            baseAccel = 1.00f,
            baseHandling = 0.97f,
            baseNitro = 0.98f,
            defaultPaintHex = "#F4F7FF",
            defaultUnderglowHex = "#00F0FF",
            bodyLength = 4.86f,
            bodyWidth = 2.16f,
            noseSlant = 0.84f,
            wingHeight = 0.60f
        )
    )

    fun byId(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
}

data class TrackSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val lengthLabel: String,
    val laps: Int,
    val isSprint: Boolean = false
)

object TrackCatalog {
    val tracks: List<TrackSpec> = listOf(
        TrackSpec(
            id = "coastal_neon",
            name = "Neon Alley Circuit",
            subtitle = "Monthly Tournament Official • Storefront Canyons & Subway Bore",
            lengthLabel = "2.8 km / 2 Laps",
            laps = 2,
            isSprint = false
        ),
        TrackSpec(
            id = "harbor_sprint",
            name = "Subway Underpass Sprint",
            subtitle = "Point-to-Point Street Sprint • Metro Tunnel & Alley Hairpins",
            lengthLabel = "2.4 km Sprint",
            laps = 1,
            isSprint = true
        ),
        TrackSpec(
            id = "skyline_loop",
            name = "Midnight Expressway",
            subtitle = "Elevated Sign Gantries, Storefronts & Wet Neon Corners",
            lengthLabel = "3.1 km / 2 Laps",
            laps = 2,
            isSprint = false
        ),
        TrackSpec(
            id = "alley_dash",
            name = "Shinjuku Alley Dash",
            subtitle = "Point-to-Point • Narrow Backstreet Neon & Dual Subways",
            lengthLabel = "2.2 km Sprint",
            laps = 1,
            isSprint = true
        )
    )

    val defaultCircuitTrack: TrackSpec get() = tracks[0]
    val defaultSprintTrack: TrackSpec get() = tracks[1]

    fun byId(id: String): TrackSpec = tracks.firstOrNull { it.id == id } ?: tracks.first()
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val racerName: String = "ApexRacer",
    val credits: Long = 5000L,
    val totalWins: Long = 0L,
    val totalRaces: Long = 0L,
    val selectedCarId: String = "apex_volt",
    val touchDriveDefault: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GarageCar(
    @DocumentId val id: String = "",
    val userId: String = "",
    val carId: String = "apex_volt",
    val speedLevel: Long = 1L,
    val accelLevel: Long = 1L,
    val handlingLevel: Long = 1L,
    val nitroLevel: Long = 1L,
    val gearRatio: Double = 0.5,
    val suspensionStiffness: Double = 0.5,
    val driftBias: Double = 0.5,
    val downforce: Double = 0.5,
    val paintHex: String = "#00F0FF",
    val underglowHex: String = "#00F0FF",
    val rimStyle: String = RimStyle.CARBON_AERO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun spec(): CarSpec = CarCatalog.byId(carId)

    fun effectiveTopSpeedKmh(): Float {
        val base = spec().baseSpeedKmh
        val levelBonus = (speedLevel - 1) * 14f
        val gearAdjust = ((gearRatio - 0.5) * 22.0).toFloat()
        val dragAdjust = ((0.5 - downforce) * 12.0).toFloat()
        return (base + levelBonus + gearAdjust + dragAdjust).coerceAtLeast(200f)
    }

    fun effectiveAccel(): Float {
        val base = spec().baseAccel
        val levelBonus = (accelLevel - 1) * 0.055f
        val gearAdjust = ((0.5 - gearRatio) * 0.12).toFloat()
        return (base + levelBonus + gearAdjust).coerceIn(0.45f, 1.35f)
    }

    fun effectiveHandling(): Float {
        val base = spec().baseHandling
        val levelBonus = (handlingLevel - 1) * 0.05f
        val suspAdjust = ((suspensionStiffness - 0.5) * 0.08).toFloat()
        val aeroAdjust = ((downforce - 0.5) * 0.12).toFloat()
        return (base + levelBonus + suspAdjust + aeroAdjust).coerceIn(0.45f, 1.35f)
    }

    fun effectiveNitro(): Float {
        val base = spec().baseNitro
        val levelBonus = (nitroLevel - 1) * 0.06f
        return (base + levelBonus).coerceIn(0.50f, 1.35f)
    }

    fun performanceRating(): Int {
        val speedScore = effectiveTopSpeedKmh() * 4.5f
        val accelScore = effectiveAccel() * 680f
        val handlingScore = effectiveHandling() * 620f
        val nitroScore = effectiveNitro() * 480f
        return (speedScore + accelScore + handlingScore + nitroScore).roundToInt()
    }

    companion object {
        fun upgradeCostForNextLevel(currentLevel: Long): Long = when (currentLevel) {
            1L -> 900L
            2L -> 1800L
            3L -> 3200L
            4L -> 5500L
            else -> 0L
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MultiplayerRace(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val roomName: String = "",
    val trackId: String = "coastal_neon",
    val status: String = "waiting",
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val winnerId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RaceTelemetry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val raceId: String = "",
    val racerName: String = "",
    val carId: String = "apex_volt",
    val paintHex: String = "#00F0FF",
    val memberUids: List<String> = emptyList(),
    val posX: Double = 0.0,
    val posZ: Double = 0.0,
    val yaw: Double = 0.0,
    val speedKmh: Double = 0.0,
    val lap: Long = 1L,
    val progress: Double = 0.0,
    val finishedMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val racerName: String = "",
    val carId: String = "apex_volt",
    val carName: String = "Apex Volt RS",
    val carPr: Long = 1000L,
    val bestTimeMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentTop3(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val top1Uid: String = "",
    val top1Name: String = "",
    val top1TimeMs: Long = 0L,
    val top2Uid: String = "",
    val top2Name: String = "",
    val top2TimeMs: Long = 0L,
    val top3Uid: String = "",
    val top3Name: String = "",
    val top3TimeMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun rankOf(uid: String): Int? = when (uid) {
        top1Uid -> 1
        top2Uid -> 2
        top3Uid -> 3
        else -> null
    }

    fun vipUids(): List<String> = listOf(top1Uid, top2Uid, top3Uid).filter { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class VipThread(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val playerName: String = "",
    val monthKey: String = "",
    val rank: Long = 1L,
    val lastMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VipDirectMessage(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "vip",
    val monthKey: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VipLoungeMessage(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "vip",
    val vipRank: Long = 1L,
    val vipUids: List<String> = emptyList(),
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object HostConfig {
    const val HOST_EMAIL = "jvienu549584@gmail.com"
}
