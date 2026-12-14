package com.example.game

import com.example.data.model.TrackCatalog
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec2(val x: Float, val z: Float)

data class RoadSample(
    val x: Float,
    val z: Float,
    val tangentX: Float,
    val tangentZ: Float,
    val normalX: Float,
    val normalZ: Float,
    val distanceFromCenter: Float,
    val signedOffset: Float,
    val splineIndex: Int,
    val normalizedProgress: Float
)

data class NitroPad(
    val id: Int,
    val x: Float,
    val z: Float,
    val isSuper: Boolean = false
)

data class BuildingBox(
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float,
    val height: Float,
    val accentColorIndex: Int, // 0=cyan, 1=magenta, 2=gold
    val hasStorefront: Boolean = true
)

class TrackWorld(val trackId: String) {
    private val spec = TrackCatalog.byId(trackId)
    val isSprint: Boolean = spec.isSprint
    val isClosedLoop: Boolean = !isSprint
    val roadHalfWidth: Float = when (trackId) {
        "alley_dash" -> 9.6f
        "harbor_sprint" -> 10.2f
        "skyline_loop" -> 11.4f
        else -> 10.6f
    }
    val totalLaps: Int = spec.laps.coerceAtLeast(1)

    val splinePoints: List<Vec2>
    val tunnelMask: BooleanArray
    val intersectionMask: BooleanArray
    val nitroPads: List<NitroPad>
    val buildings: List<BuildingBox>

    private val segmentLengths: FloatArray
    val totalLength: Float

    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float
    val spanX: Float
    val spanZ: Float
    val maxSpan: Float

    init {
        val controlPoints = when (trackId) {
            "skyline_loop" -> listOf(
                Vec2(0f, 0f),
                Vec2(0f, -170f),
                Vec2(85f, -290f),
                Vec2(235f, -305f),
                Vec2(325f, -185f),
                Vec2(255f, -45f),
                Vec2(290f, 105f),
                Vec2(175f, 205f),
                Vec2(25f, 150f)
            )
            "harbor_sprint" -> listOf(
                // Point-to-point Subway Underpass Sprint
                Vec2(0f, 60f),
                Vec2(0f, -110f),
                Vec2(68f, -250f),
                Vec2(195f, -310f),
                Vec2(280f, -450f),
                Vec2(215f, -610f),
                Vec2(95f, -725f),
                Vec2(180f, -890f),
                Vec2(335f, -1010f)
            )
            "alley_dash" -> listOf(
                // Point-to-point Tight Shinjuku Alley Dash
                Vec2(0f, 40f),
                Vec2(0f, -130f),
                Vec2(-115f, -230f),
                Vec2(-120f, -395f),
                Vec2(25f, -490f),
                Vec2(165f, -430f),
                Vec2(235f, -580f),
                Vec2(140f, -760f),
                Vec2(25f, -920f)
            )
            else -> listOf(
                // coastal_neon -> Neon Alley Circuit (Official Tournament Street Circuit)
                Vec2(0f, 0f),
                Vec2(0f, -185f),
                Vec2(90f, -325f),
                Vec2(245f, -335f),
                Vec2(335f, -200f),
                Vec2(285f, -45f),
                Vec2(320f, 115f),
                Vec2(205f, 215f),
                Vec2(55f, 175f)
            )
        }

        splinePoints = if (isClosedLoop) {
            buildCatmullRomLoop(controlPoints, samplesPerSegment = 18)
        } else {
            buildCatmullRomSprint(controlPoints, samplesPerSegment = 20)
        }

        val segCount = if (isClosedLoop) splinePoints.size else (splinePoints.size - 1).coerceAtLeast(1)
        segmentLengths = FloatArray(segCount)
        var accLen = 0f
        for (i in 0 until segCount) {
            val a = splinePoints[i]
            val b = splinePoints[(i + 1) % splinePoints.size]
            val len = hypot((b.x - a.x).toDouble(), (b.z - a.z).toDouble()).toFloat()
            segmentLengths[i] = len
            accLen += len
        }
        totalLength = accLen.coerceAtLeast(1f)

        var bMinX = Float.MAX_VALUE
        var bMaxX = -Float.MAX_VALUE
        var bMinZ = Float.MAX_VALUE
        var bMaxZ = -Float.MAX_VALUE
        for (p in splinePoints) {
            if (p.x < bMinX) bMinX = p.x
            if (p.x > bMaxX) bMaxX = p.x
            if (p.z < bMinZ) bMinZ = p.z
            if (p.z > bMaxZ) bMaxZ = p.z
        }
        if (splinePoints.isEmpty()) {
            bMinX = 0f; bMaxX = 1f; bMinZ = 0f; bMaxZ = 1f
        }
        minX = bMinX
        maxX = bMaxX
        minZ = bMinZ
        maxZ = bMaxZ
        spanX = (bMaxX - bMinX).coerceAtLeast(1f)
        spanZ = (bMaxZ - bMinZ).coerceAtLeast(1f)
        maxSpan = maxOf(spanX, spanZ, 1f)

        // Mark Subway Underpass Tunnel segments & Street Intersection Crosswalks
        val n = splinePoints.size
        tunnelMask = BooleanArray(n)
        intersectionMask = BooleanArray(n)
        for (i in 0 until n) {
            val frac = i.toFloat() / n.toFloat()
            tunnelMask[i] = when (trackId) {
                "harbor_sprint" -> frac in 0.24f..0.46f || frac in 0.68f..0.84f
                "alley_dash" -> frac in 0.30f..0.48f || frac in 0.72f..0.87f
                "skyline_loop" -> frac in 0.48f..0.64f
                else -> frac in 0.32f..0.48f || frac in 0.74f..0.86f
            }
            intersectionMask[i] = !tunnelMask[i] && (i % 18 == 8)
        }

        // Nitro Pads placed cleanly inside non-tunnel & tunnel racing lines
        val pads = mutableListOf<NitroPad>()
        val step = (n / 10).coerceAtLeast(6)
        var padId = 1
        for (i in step until n - 4 step step) {
            val p = splinePoints[i]
            val next = splinePoints[(i + 1).coerceAtMost(n - 1)]
            val dx = next.x - p.x
            val dz = next.z - p.z
            val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
            val nx = -dz / len
            val nz = dx / len
            val lateral = when (padId % 3) {
                0 -> 0f
                1 -> roadHalfWidth * 0.44f
                else -> -roadHalfWidth * 0.44f
            }
            pads.add(
                NitroPad(
                    id = padId,
                    x = p.x + nx * lateral,
                    z = p.z + nz * lateral,
                    isSuper = padId % 3 == 0
                )
            )
            padId++
        }
        nitroPads = pads

        // Build Dense Street-Canyon Architecture flanking both sides of the asphalt + skyline depth
        val bList = mutableListOf<BuildingBox>()
        var seed = 31

        // 1. Tight street-corridor flanking buildings (guaranteed visibility from chase cam!)
        for (i in 0 until n step 3) {
            val p0 = splinePoints[i]
            val p1 = splinePoints[(i + 1) % n]
            val dx = p1.x - p0.x
            val dz = p1.z - p0.z
            val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
            val nx = -dz / len
            val nz = dx / len

            for (side in floatArrayOf(-1f, 1f)) {
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val w = 13f + (seed % 9)
                val d = 13f + ((seed / 5) % 9)
                val setBack = roadHalfWidth + 4.4f + maxOf(w, d) * 0.56f + ((seed / 11) % 3)
                val bx = p0.x + nx * setBack * side
                val bz = p0.z + nz * setBack * side

                val nearest = nearestRoadPoint(bx, bz)
                val requiredClearance = roadHalfWidth + maxOf(w, d) * 0.72f + 3.2f
                if (nearest.distanceFromCenter > requiredClearance) {
                    val overlaps = bList.any { existing ->
                        hypot((existing.x - bx).toDouble(), (existing.z - bz).toDouble()) <
                            (maxOf(existing.width, existing.depth) * 0.5f + maxOf(w, d) * 0.5f + 2.0f)
                    }
                    if (!overlaps) {
                        val h = 24f + ((seed / 13) % 58).toFloat()
                        bList.add(
                            BuildingBox(
                                x = bx,
                                z = bz,
                                width = w,
                                depth = d,
                                height = h,
                                accentColorIndex = seed % 3,
                                hasStorefront = true
                            )
                        )
                    }
                }
            }
        }

        // 2. Second-row skyline towers for deep urban canyon backdrop
        val minGx = (minX - 160f).toInt()
        val maxGx = (maxX + 160f).toInt()
        val minGz = (minZ - 160f).toInt()
        val maxGz = (maxZ + 160f).toInt()
        for (gx in minGx..maxGx step 56) {
            for (gz in minGz..maxGz step 56) {
                if (bList.size >= 118) break
                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                val wx = gx + ((seed % 15) - 7).toFloat()
                val wz = gz + (((seed / 3) % 15) - 7).toFloat()
                val w = 18f + (seed % 12)
                val d = 18f + ((seed / 7) % 12)
                val nearest = nearestRoadPoint(wx, wz)
                val minClearance = roadHalfWidth + maxOf(w, d) * 0.75f + 18f
                if (nearest.distanceFromCenter > minClearance) {
                    val overlaps = bList.any { existing ->
                        hypot((existing.x - wx).toDouble(), (existing.z - wz).toDouble()) <
                            (maxOf(existing.width, existing.depth) * 0.52f + maxOf(w, d) * 0.52f)
                    }
                    if (!overlaps) {
                        val h = 44f + ((seed / 17) % 72).toFloat()
                        bList.add(
                            BuildingBox(
                                x = wx,
                                z = wz,
                                width = w,
                                depth = d,
                                height = h,
                                accentColorIndex = seed % 3,
                                hasStorefront = false
                            )
                        )
                    }
                }
            }
        }
        buildings = bList
    }

    fun startPosition(gridSlot: Int = 0): Pair<Vec2, Float> {
        val startIdx = if (isSprint) 2 else 0
        val p0 = splinePoints[startIdx]
        val p1 = splinePoints[startIdx + 1]
        val dx = p1.x - p0.x
        val dz = p1.z - p0.z
        val yaw = atan2(dx, -dz)
        val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
        val tx = dx / len
        val tz = dz / len
        val nx = -tz
        val nz = tx
        val row = gridSlot / 2
        val side = if (gridSlot % 2 == 0) -1f else 1f
        val backDist = row * 8.5f
        val latDist = side * 3.1f
        return Pair(
            Vec2(p0.x - tx * backDist + nx * latDist, p0.z - tz * backDist + nz * latDist),
            yaw
        )
    }

    fun sampleAtProgress(progress: Float, lateralOffset: Float = 0f): Pair<Vec2, Float> {
        val segCount = segmentLengths.size
        val norm = if (isClosedLoop) {
            ((progress % 1f) + 1f) % 1f
        } else {
            progress.coerceIn(0f, 0.9999f)
        }
        val exactIdx = norm * segCount
        val idx = exactIdx.toInt().coerceIn(0, segCount - 1)
        val frac = exactIdx - idx
        val a = splinePoints[idx]
        val b = if (isClosedLoop) {
            splinePoints[(idx + 1) % splinePoints.size]
        } else {
            splinePoints[(idx + 1).coerceAtMost(splinePoints.lastIndex)]
        }
        val px = a.x + (b.x - a.x) * frac
        val pz = a.z + (b.z - a.z) * frac
        val dx = b.x - a.x
        val dz = b.z - a.z
        val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
        val nx = -dz / len
        val nz = dx / len
        val yaw = atan2(dx, -dz)
        return Pair(Vec2(px + nx * lateralOffset, pz + nz * lateralOffset), yaw)
    }

    fun nearestRoadPoint(x: Float, z: Float): RoadSample {
        var bestIdx = 0
        var bestDistSq = Float.MAX_VALUE
        var bestProjX = splinePoints[0].x
        var bestProjZ = splinePoints[0].z
        var bestTx = 0f
        var bestTz = -1f
        var bestT = 0f

        val count = splinePoints.size
        val segCount = if (isClosedLoop) count else (count - 1).coerceAtLeast(1)
        for (i in 0 until segCount) {
            val a = splinePoints[i]
            val b = splinePoints[(i + 1) % count]
            val abx = b.x - a.x
            val abz = b.z - a.z
            val abLenSq = abx * abx + abz * abz
            if (abLenSq < 1e-5f) continue
            val t = (((x - a.x) * abx + (z - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
            val px = a.x + abx * t
            val pz = a.z + abz * t
            val dx = x - px
            val dz = z - pz
            val dSq = dx * dx + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                bestIdx = i
                bestProjX = px
                bestProjZ = pz
                val len = sqrt(abLenSq)
                bestTx = abx / len
                bestTz = abz / len
                bestT = t
            }
        }

        val nx = -bestTz
        val nz = bestTx
        val signedOffset = (x - bestProjX) * nx + (z - bestProjZ) * nz
        val normProgress = ((bestIdx + bestT) / segCount.toFloat()).coerceIn(0f, 0.9999f)

        return RoadSample(
            x = bestProjX,
            z = bestProjZ,
            tangentX = bestTx,
            tangentZ = bestTz,
            normalX = nx,
            normalZ = nz,
            distanceFromCenter = sqrt(bestDistSq),
            signedOffset = signedOffset,
            splineIndex = bestIdx,
            normalizedProgress = normProgress
        )
    }

    private fun buildCatmullRomLoop(points: List<Vec2>, samplesPerSegment: Int): List<Vec2> {
        val result = ArrayList<Vec2>(points.size * samplesPerSegment)
        val n = points.size
        for (i in 0 until n) {
            val p0 = points[(i - 1 + n) % n]
            val p1 = points[i]
            val p2 = points[(i + 1) % n]
            val p3 = points[(i + 2) % n]
            for (s in 0 until samplesPerSegment) {
                val t = s.toFloat() / samplesPerSegment.toFloat()
                result.add(evalCatmullRom(p0, p1, p2, p3, t))
            }
        }
        return result
    }

    private fun buildCatmullRomSprint(points: List<Vec2>, samplesPerSegment: Int): List<Vec2> {
        val result = ArrayList<Vec2>(points.size * samplesPerSegment)
        val n = points.size
        for (i in 0 until n - 1) {
            val p0 = points[(i - 1).coerceAtLeast(0)]
            val p1 = points[i]
            val p2 = points[i + 1]
            val p3 = points[(i + 2).coerceAtMost(n - 1)]
            for (s in 0 until samplesPerSegment) {
                val t = s.toFloat() / samplesPerSegment.toFloat()
                result.add(evalCatmullRom(p0, p1, p2, p3, t))
            }
        }
        result.add(points.last())
        return result
    }

    private fun evalCatmullRom(p0: Vec2, p1: Vec2, p2: Vec2, p3: Vec2, t: Float): Vec2 {
        val t2 = t * t
        val t3 = t2 * t
        val x = 0.5f * (
            (2f * p1.x) +
                (-p0.x + p2.x) * t +
                (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 +
                (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3
            )
        val z = 0.5f * (
            (2f * p1.z) +
                (-p0.z + p2.z) * t +
                (2f * p0.z - 5f * p1.z + 4f * p2.z - p3.z) * t2 +
                (-p0.z + 3f * p1.z - 3f * p2.z + p3.z) * t3
            )
        return Vec2(x, z)
    }

    companion object {
        private val worldCache = java.util.concurrent.ConcurrentHashMap<String, TrackWorld>()

        fun peekCached(trackId: String): TrackWorld? = worldCache[trackId]

        fun cached(trackId: String): TrackWorld =
            worldCache.computeIfAbsent(trackId) { TrackWorld(it) }

        fun normalizeAngle(angle: Float): Float {
            var a = angle
            val twoPi = (2.0 * PI).toFloat()
            while (a > PI.toFloat()) a -= twoPi
            while (a < -PI.toFloat()) a += twoPi
            return a
        }

        fun angleDelta(from: Float, to: Float): Float {
            return normalizeAngle(to - from)
        }
    }
}
