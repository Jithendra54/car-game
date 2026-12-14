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

data class ExhaustPort(val x: Float, val y: Float, val zOffsetFromTail: Float = 0.08f)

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
    val wingHeight: Float = 0.42f,
    val exhaustPorts: List<ExhaustPort> = listOf(ExhaustPort(-0.32f, 0.30f), ExhaustPort(0.32f, 0.30f))
)

object CarCatalog {
    val cars: List<CarSpec> = listOf(
        CarSpec(
            id = "apex_volt",
            name = "BMW M4 CSL GT",
            manufacturer = "Bavaria Motorsport",
            tier = CarTier.STREET,
            unlockCost = 0L,
            baseSpeedKmh = 286f,
            baseAccel = 0.74f,
            baseHandling = 0.80f,
            baseNitro = 0.75f,
            defaultPaintHex = "#00F0FF",
            defaultUnderglowHex = "#00F0FF",
            bodyLength = 4.52f,
            bodyWidth = 1.98f,
            noseSlant = 0.54f,
            wingHeight = 0.24f,
            exhaustPorts = listOf(
                ExhaustPort(-0.46f, 0.27f),
                ExhaustPort(-0.33f, 0.27f),
                ExhaustPort(0.33f, 0.27f),
                ExhaustPort(0.46f, 0.27f)
            )
        ),
        CarSpec(
            id = "valkyrie_gt",
            name = "AMG GT Black Series",
            manufacturer = "Affalterbach AMG",
            tier = CarTier.GT,
            unlockCost = 3500L,
            baseSpeedKmh = 322f,
            baseAccel = 0.82f,
            baseHandling = 0.84f,
            baseNitro = 0.80f,
            defaultPaintHex = "#F4F7FF",
            defaultUnderglowHex = "#00E676",
            bodyLength = 4.62f,
            bodyWidth = 2.04f,
            noseSlant = 0.60f,
            wingHeight = 0.44f,
            exhaustPorts = listOf(
                ExhaustPort(-0.48f, 0.28f),
                ExhaustPort(-0.34f, 0.28f),
                ExhaustPort(0.34f, 0.28f),
                ExhaustPort(0.48f, 0.28f)
            )
        ),
        CarSpec(
            id = "spectre_neon",
            name = "Ferrari SF90 XX",
            manufacturer = "Maranello Scuderia",
            tier = CarTier.GT,
            unlockCost = 7500L,
            baseSpeedKmh = 348f,
            baseAccel = 0.88f,
            baseHandling = 0.88f,
            baseNitro = 0.86f,
            defaultPaintHex = "#FF3B5C",
            defaultUnderglowHex = "#FF2A85",
            bodyLength = 4.66f,
            bodyWidth = 2.06f,
            noseSlant = 0.76f,
            wingHeight = 0.42f,
            exhaustPorts = listOf(
                ExhaustPort(-0.18f, 0.44f),
                ExhaustPort(0.18f, 0.44f)
            )
        ),
        CarSpec(
            id = "phantom_m9",
            name = "Lamborghini Revuelto",
            manufacturer = "Sant'Agata Automobili",
            tier = CarTier.PROTOTYPE,
            unlockCost = 14000L,
            baseSpeedKmh = 374f,
            baseAccel = 0.92f,
            baseHandling = 0.90f,
            baseNitro = 0.90f,
            defaultPaintHex = "#FFB800",
            defaultUnderglowHex = "#FFB800",
            bodyLength = 4.78f,
            bodyWidth = 2.12f,
            noseSlant = 0.84f,
            wingHeight = 0.36f,
            exhaustPorts = listOf(
                ExhaustPort(-0.19f, 0.56f),
                ExhaustPort(0.19f, 0.56f)
            )
        ),
        CarSpec(
            id = "aether_v12",
            name = "Porsche 911 GT3 RS",
            manufacturer = "Stuttgart Weissach",
            tier = CarTier.HYPER,
            unlockCost = 24000L,
            baseSpeedKmh = 398f,
            baseAccel = 0.95f,
            baseHandling = 0.95f,
            baseNitro = 0.93f,
            defaultPaintHex = "#00E676",
            defaultUnderglowHex = "#00F0FF",
            bodyLength = 4.58f,
            bodyWidth = 2.06f,
            noseSlant = 0.72f,
            wingHeight = 0.56f,
            exhaustPorts = listOf(
                ExhaustPort(-0.14f, 0.29f),
                ExhaustPort(0.14f, 0.29f)
            )
        ),
        CarSpec(
            id = "zenith_hyperion",
            name = "Apex Hyperion Jesko",
            manufacturer = "Apex Skunkworks",
            tier = CarTier.HYPER,
            unlockCost = 40000L,
            baseSpeedKmh = 430f,
            baseAccel = 1.00f,
            baseHandling = 0.98f,
            baseNitro = 0.98f,
            defaultPaintHex = "#7C4DFF",
            defaultUnderglowHex = "#00F0FF",
            bodyLength = 4.86f,
            bodyWidth = 2.16f,
            noseSlant = 0.86f,
            wingHeight = 0.62f,
            exhaustPorts = listOf(
                ExhaustPort(0.0f, 0.36f)
            )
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
    val carName: String = "BMW M4 CSL GT",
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
