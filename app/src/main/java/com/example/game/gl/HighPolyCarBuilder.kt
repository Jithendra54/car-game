package com.example.game.gl

import com.example.data.model.CarSpec
import com.example.data.model.RimStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object HighPolyCarBuilder {

    fun parseHexColor(hex: String): FloatArray {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return floatArrayOf(0f, 0.94f, 1f)
        return try {
            val r = clean.substring(0, 2).toInt(16) / 255f
            val g = clean.substring(2, 4).toInt(16) / 255f
            val b = clean.substring(4, 6).toInt(16) / 255f
            floatArrayOf(r, g, b)
        } catch (_: Exception) {
            floatArrayOf(0f, 0.94f, 1f)
        }
    }

    private enum class CarArchetype {
        BMW_M4_GT,       // apex_volt: Isle of Man coupe proportions, tall dual kidney grilles w/ crimson border, yellow CSL DRLs, carbon roof & ducktail
        AMG_GT_R,        // valkyrie_gt: AMG ONE + Black Series wide stance, roof snorkel + dorsal shark-fin spine, twin hood NACA extractors, cyan sill pinstripe, triple-blade tail & dual wing
        FERRARI_SF90,    // spectre_neon: low F1 nose bridge, sculpted side intakes, flying buttresses, glass V8 bay, quad rounded-square tails
        LAMBO_REVUELTO,  // phantom_m9: razor origami wedge, hex side intakes, Y-DRLs & Y-tails, slatted V12 spine, high hex exhausts
        PORSCHE_911_GT3, // aether_v12: raised rounded front fender barrels, oval projectors, fastback 911 roof, swan-neck DRS airfoil wing, crimson lightbar
        HYPER_JESKO      // zenith_hyperion: wrap-around fighter visor glass, boomerang side intake, roof snorkel, top-mounted curved dihedral wing, central oval megaphone exhaust & 4-strake diffuser
    }

    private fun archetypeFor(carId: String): CarArchetype = when (carId) {
        "apex_volt" -> CarArchetype.BMW_M4_GT
        "valkyrie_gt" -> CarArchetype.AMG_GT_R
        "spectre_neon" -> CarArchetype.FERRARI_SF90
        "phantom_m9" -> CarArchetype.LAMBO_REVUELTO
        "aether_v12" -> CarArchetype.PORSCHE_911_GT3
        "zenith_hyperion" -> CarArchetype.HYPER_JESKO
        else -> CarArchetype.AMG_GT_R
    }

    private data class BodyStation(
        val zNorm: Float,       // -1.0 (nose) to +1.0 (tail)
        val halfWidth: Float,   // normalized to spec halfWidth
        val sillY: Float,       // bottom rocker height (m)
        val beltY: Float,       // shoulder / fender crest height (m)
        val centerY: Float,     // hood / deck centerline height (m)
        val scoopDepth: Float,  // side air intake inward indent (0..0.24)
        val fenderFlare: Float, // extra outward flare over wheels (0..0.22)
        val aoFactor: Float = 1f
    )

    private fun rawStations(arch: CarArchetype, noseDrop: Float): List<BodyStation> = when (arch) {
        CarArchetype.BMW_M4_GT -> listOf(
            // Muscular wide-body M4 CSL GT stance: lower front nose, flared wide fenders, taut rear quarter haunches
            BodyStation(-1.00f, 0.80f, 0.135f, 0.44f + noseDrop, 0.43f + noseDrop, 0.00f, 0.00f, 0.80f),
            BodyStation(-0.94f, 0.90f, 0.130f, 0.54f + noseDrop, 0.54f + noseDrop, 0.00f, 0.03f, 0.87f),
            BodyStation(-0.83f, 0.97f, 0.130f, 0.64f + noseDrop, 0.65f + noseDrop, 0.01f, 0.07f, 0.93f),
            BodyStation(-0.66f, 1.03f, 0.132f, 0.72f, 0.74f, 0.00f, 0.12f, 0.98f),
            BodyStation(-0.48f, 1.01f, 0.132f, 0.75f, 0.76f, 0.01f, 0.10f, 1.00f),
            BodyStation(-0.28f, 0.95f, 0.128f, 0.76f, 0.74f, 0.06f, 0.01f, 0.96f),
            BodyStation(-0.04f, 0.94f, 0.128f, 0.77f, 0.75f, 0.07f, 0.00f, 0.95f),
            BodyStation(0.20f, 0.97f, 0.130f, 0.80f, 0.76f, 0.05f, 0.04f, 0.97f),
            BodyStation(0.45f, 1.04f, 0.136f, 0.84f, 0.79f, 0.01f, 0.11f, 0.99f),
            BodyStation(0.64f, 1.05f, 0.142f, 0.85f, 0.80f, 0.00f, 0.13f, 1.00f),
            BodyStation(0.80f, 1.00f, 0.165f, 0.83f, 0.80f, 0.00f, 0.06f, 0.96f),
            BodyStation(0.92f, 0.94f, 0.215f, 0.81f, 0.81f, 0.00f, 0.01f, 0.92f),
            BodyStation(1.00f, 0.88f, 0.260f, 0.80f, 0.81f, 0.00f, 0.00f, 0.87f)
        )
        CarArchetype.AMG_GT_R -> listOf(
            // AMG ONE / Black Series organic hyper-GT silhouette: low broad splitter nose, curved front fenders, wide muscular rear haunches
            BodyStation(-1.01f, 0.77f, 0.125f, 0.34f + noseDrop, 0.31f + noseDrop, 0.00f, 0.00f, 0.78f),
            BodyStation(-0.92f, 0.91f, 0.122f, 0.48f + noseDrop, 0.43f + noseDrop, 0.01f, 0.06f, 0.87f),
            BodyStation(-0.76f, 1.02f, 0.122f, 0.65f + noseDrop, 0.56f + noseDrop, 0.00f, 0.13f, 0.96f),
            BodyStation(-0.56f, 1.04f, 0.124f, 0.72f, 0.63f, 0.00f, 0.15f, 1.00f),
            BodyStation(-0.34f, 0.96f, 0.120f, 0.72f, 0.66f, 0.07f, 0.04f, 0.96f),
            BodyStation(-0.08f, 0.91f, 0.120f, 0.73f, 0.68f, 0.14f, 0.00f, 0.93f),
            BodyStation(0.18f, 0.96f, 0.122f, 0.79f, 0.71f, 0.10f, 0.04f, 0.96f),
            BodyStation(0.42f, 1.05f, 0.130f, 0.86f, 0.76f, 0.02f, 0.14f, 0.99f),
            BodyStation(0.64f, 1.08f, 0.140f, 0.88f, 0.77f, 0.00f, 0.18f, 1.00f),
            BodyStation(0.81f, 1.02f, 0.172f, 0.82f, 0.75f, 0.00f, 0.08f, 0.95f),
            BodyStation(0.93f, 0.95f, 0.235f, 0.76f, 0.73f, 0.00f, 0.01f, 0.90f),
            BodyStation(1.00f, 0.89f, 0.290f, 0.71f, 0.70f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.FERRARI_SF90 -> listOf(
            BodyStation(-1.02f, 0.72f, 0.122f, 0.27f + noseDrop, 0.24f + noseDrop, 0.00f, 0.00f, 0.77f),
            BodyStation(-0.92f, 0.89f, 0.120f, 0.43f + noseDrop, 0.35f + noseDrop, 0.01f, 0.06f, 0.86f),
            BodyStation(-0.76f, 1.02f, 0.120f, 0.64f + noseDrop, 0.48f + noseDrop, 0.00f, 0.14f, 0.96f),
            BodyStation(-0.58f, 1.05f, 0.122f, 0.71f, 0.55f, 0.00f, 0.15f, 1.00f),
            BodyStation(-0.38f, 0.95f, 0.118f, 0.69f, 0.59f, 0.10f, 0.03f, 0.95f),
            BodyStation(-0.14f, 0.89f, 0.118f, 0.70f, 0.63f, 0.21f, 0.00f, 0.91f),
            BodyStation(0.12f, 0.95f, 0.120f, 0.77f, 0.67f, 0.16f, 0.04f, 0.95f),
            BodyStation(0.38f, 1.05f, 0.128f, 0.86f, 0.71f, 0.05f, 0.15f, 0.99f),
            BodyStation(0.62f, 1.08f, 0.138f, 0.89f, 0.73f, 0.00f, 0.18f, 1.00f),
            BodyStation(0.80f, 1.02f, 0.175f, 0.83f, 0.72f, 0.00f, 0.08f, 0.96f),
            BodyStation(0.93f, 0.95f, 0.250f, 0.76f, 0.70f, 0.00f, 0.02f, 0.90f),
            BodyStation(1.01f, 0.89f, 0.315f, 0.71f, 0.68f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.LAMBO_REVUELTO -> listOf(
            BodyStation(-1.04f, 0.70f, 0.118f, 0.21f + noseDrop, 0.19f + noseDrop, 0.00f, 0.00f, 0.76f),
            BodyStation(-0.94f, 0.87f, 0.118f, 0.33f + noseDrop, 0.30f + noseDrop, 0.01f, 0.04f, 0.84f),
            BodyStation(-0.78f, 0.99f, 0.118f, 0.50f + noseDrop, 0.45f + noseDrop, 0.01f, 0.10f, 0.92f),
            BodyStation(-0.60f, 1.05f, 0.120f, 0.64f, 0.56f, 0.00f, 0.14f, 0.98f),
            BodyStation(-0.38f, 0.98f, 0.118f, 0.69f, 0.62f, 0.10f, 0.04f, 0.95f),
            BodyStation(-0.14f, 0.91f, 0.118f, 0.73f, 0.66f, 0.22f, 0.00f, 0.91f),
            BodyStation(0.12f, 0.97f, 0.120f, 0.79f, 0.71f, 0.16f, 0.04f, 0.95f),
            BodyStation(0.38f, 1.06f, 0.128f, 0.86f, 0.76f, 0.05f, 0.13f, 0.99f),
            BodyStation(0.62f, 1.08f, 0.140f, 0.88f, 0.78f, 0.00f, 0.17f, 1.00f),
            BodyStation(0.82f, 1.03f, 0.185f, 0.85f, 0.77f, 0.00f, 0.06f, 0.96f),
            BodyStation(0.95f, 0.96f, 0.260f, 0.80f, 0.75f, 0.00f, 0.01f, 0.90f),
            BodyStation(1.02f, 0.92f, 0.325f, 0.76f, 0.73f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.PORSCHE_911_GT3 -> listOf(
            BodyStation(-0.99f, 0.74f, 0.135f, 0.34f + noseDrop, 0.27f + noseDrop, 0.00f, 0.02f, 0.78f),
            BodyStation(-0.88f, 0.90f, 0.130f, 0.56f + noseDrop, 0.38f + noseDrop, 0.01f, 0.09f, 0.88f),
            BodyStation(-0.72f, 1.00f, 0.130f, 0.73f, 0.49f, 0.00f, 0.15f, 0.96f),
            BodyStation(-0.54f, 1.03f, 0.130f, 0.75f, 0.55f, 0.00f, 0.14f, 1.00f),
            BodyStation(-0.32f, 0.95f, 0.125f, 0.73f, 0.62f, 0.06f, 0.03f, 0.96f),
            BodyStation(-0.08f, 0.93f, 0.125f, 0.74f, 0.67f, 0.08f, 0.00f, 0.95f),
            BodyStation(0.18f, 0.97f, 0.125f, 0.79f, 0.71f, 0.05f, 0.04f, 0.96f),
            BodyStation(0.44f, 1.05f, 0.135f, 0.85f, 0.75f, 0.01f, 0.14f, 0.99f),
            BodyStation(0.66f, 1.08f, 0.148f, 0.87f, 0.77f, 0.00f, 0.17f, 1.00f),
            BodyStation(0.83f, 1.01f, 0.182f, 0.81f, 0.75f, 0.00f, 0.08f, 0.95f),
            BodyStation(0.94f, 0.94f, 0.235f, 0.74f, 0.72f, 0.00f, 0.02f, 0.90f),
            BodyStation(1.00f, 0.87f, 0.285f, 0.69f, 0.68f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.HYPER_JESKO -> listOf(
            // Jesko organic hypercar silhouette: rounded swept nose, sculpted deep boomerang doors, voluptuous rear haunches
            BodyStation(-1.02f, 0.75f, 0.120f, 0.30f + noseDrop, 0.23f + noseDrop, 0.01f, 0.02f, 0.78f),
            BodyStation(-0.92f, 0.92f, 0.118f, 0.50f + noseDrop, 0.33f + noseDrop, 0.01f, 0.09f, 0.88f),
            BodyStation(-0.76f, 1.04f, 0.118f, 0.71f, 0.43f, 0.00f, 0.17f, 0.97f),
            BodyStation(-0.56f, 1.07f, 0.120f, 0.76f, 0.50f, 0.00f, 0.18f, 1.00f),
            BodyStation(-0.36f, 0.95f, 0.115f, 0.72f, 0.57f, 0.14f, 0.05f, 0.94f),
            BodyStation(-0.12f, 0.87f, 0.115f, 0.72f, 0.64f, 0.24f, 0.00f, 0.89f),
            BodyStation(0.14f, 0.94f, 0.118f, 0.80f, 0.69f, 0.19f, 0.05f, 0.94f),
            BodyStation(0.40f, 1.05f, 0.128f, 0.87f, 0.74f, 0.06f, 0.15f, 0.99f),
            BodyStation(0.64f, 1.09f, 0.140f, 0.90f, 0.76f, 0.00f, 0.19f, 1.00f),
            BodyStation(0.82f, 1.03f, 0.178f, 0.84f, 0.75f, 0.00f, 0.09f, 0.96f),
            BodyStation(0.94f, 0.96f, 0.245f, 0.76f, 0.72f, 0.00f, 0.02f, 0.91f),
            BodyStation(1.01f, 0.89f, 0.305f, 0.70f, 0.69f, 0.00f, 0.00f, 0.86f)
        )
    }

    private fun catmull(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * (
            (2f * b) +
                (-a + c) * t +
                (2f * a - 5f * b + 4f * c - d) * t2 +
                (-a + 3f * b - 3f * c + d) * t3
            )
    }

    /**
     * Subdivides coarse archetype stations into 36 dense smooth stations so semicircular wheel arches,
     * fender flares, and panel shutlines render cleanly with zero faceted polygons.
     */
    private fun resampleStations(raw: List<BodyStation>, steps: Int = 36): List<BodyStation> {
        val out = ArrayList<BodyStation>(steps + 1)
        val segs = raw.size - 1
        for (i in 0..steps) {
            val u = (i.toFloat() / steps.toFloat()) * segs
            val idx = u.toInt().coerceIn(0, segs - 1)
            val t = (u - idx).coerceIn(0f, 1f)
            val s0 = raw[(idx - 1).coerceAtLeast(0)]
            val s1 = raw[idx]
            val s2 = raw[(idx + 1).coerceAtMost(segs)]
            val s3 = raw[(idx + 2).coerceAtMost(segs)]
            out.add(
                BodyStation(
                    zNorm = catmull(s0.zNorm, s1.zNorm, s2.zNorm, s3.zNorm, t),
                    halfWidth = catmull(s0.halfWidth, s1.halfWidth, s2.halfWidth, s3.halfWidth, t),
                    sillY = catmull(s0.sillY, s1.sillY, s2.sillY, s3.sillY, t),
                    beltY = catmull(s0.beltY, s1.beltY, s2.beltY, s3.beltY, t),
                    centerY = catmull(s0.centerY, s1.centerY, s2.centerY, s3.centerY, t),
                    scoopDepth = catmull(s0.scoopDepth, s1.scoopDepth, s2.scoopDepth, s3.scoopDepth, t).coerceAtLeast(0f),
                    fenderFlare = catmull(s0.fenderFlare, s1.fenderFlare, s2.fenderFlare, s3.fenderFlare, t).coerceAtLeast(0f),
                    aoFactor = catmull(s0.aoFactor, s1.aoFactor, s2.aoFactor, s3.aoFactor, t).coerceIn(0.45f, 1f)
                )
            )
        }
        return out
    }

    fun buildCarChassisMesh(spec: CarSpec): PbrGpuMesh {
        val b = PbrMeshBuilder(65536)
        val arch = archetypeFor(spec.id)
        val l = spec.bodyLength
        val w = spec.bodyWidth
        val hl = l * 0.5f
        val hw = w * 0.5f
        val paint = parseHexColor(spec.defaultPaintHex)
        val pr = paint[0]; val pg = paint[1]; val pb = paint[2]

        val zFrontAxle = -hl * 0.62f
        val zRearAxle = hl * 0.60f
        val wheelCenterY = 0.355f
        val archRadius = 0.415f
        val noseDrop = (1f - spec.noseSlant) * 0.055f
        val stations = resampleStations(rawStations(arch, noseDrop), steps = 36)

        // 1. Main Sculpted Body Skin with True Circular Fender Arch Lip & Panel Shutlines
        val crossSteps = 26
        val bodyGrid = Array(stations.size) { r ->
            val st = stations[r]
            val z = st.zNorm * hl

            val dFront = abs(z - zFrontAxle)
            val dRear = abs(z - zRearAxle)
            val frontArchCircle = if (dFront < archRadius) sqrt((archRadius * archRadius - dFront * dFront).coerceAtLeast(0f)) else 0f
            val rearArchCircle = if (dRear < archRadius) sqrt((archRadius * archRadius - dRear * dRear).coerceAtLeast(0f)) else 0f
            val archCircle = max(frontArchCircle, rearArchCircle)
            val archMask = (archCircle / archRadius).coerceIn(0f, 1f)

            // Crisp subtle panel-seam AO lines for hood shutline, door cuts & bumper seams
            val doorSeamAo = if (abs(st.zNorm + 0.34f) < 0.025f || abs(st.zNorm - 0.25f) < 0.025f) 0.72f else 1.0f
            val bumperSeamAo = if (abs(st.zNorm + 0.79f) < 0.022f || abs(st.zNorm - 0.82f) < 0.022f) 0.76f else 1.0f

            Array(crossSteps + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / crossSteps.toFloat())
                val absS = abs(s)
                val signS = if (s < 0f) -1f else if (s > 0f) 1f else 0f

                val sideProfile = when {
                    absS <= 0.58f -> absS / 0.58f * 0.83f
                    else -> 0.83f + sin(((absS - 0.58f) / 0.42f) * PI.toFloat() * 0.54f) * 0.17f
                }
                val scoopMask = ((absS - 0.62f) / 0.32f).coerceIn(0f, 1f)
                val lipFlare = if (absS >= 0.78f) archMask * ((absS - 0.78f) / 0.22f) * 0.055f else 0f
                val x = signS * (hw * (st.halfWidth + st.fenderFlare * sideProfile - st.scoopDepth * scoopMask) * sideProfile + lipFlare)

                val y: Float = if (absS >= 0.58f) {
                    val sideT = ((1f - absS) / 0.42f).coerceIn(0f, 1f)
                    val archCutY = if (archCircle > 0.01f && absS > 0.76f) {
                        val edgeBlend = ((absS - 0.76f) / 0.24f).coerceIn(0f, 1f)
                        max(st.sillY, wheelCenterY + archCircle * 0.86f * edgeBlend)
                    } else {
                        st.sillY
                    }
                    val curve = sideT.pow(0.55f)
                    archCutY + (st.beltY - archCutY) * curve
                } else {
                    val centerT = (absS / 0.58f).coerceIn(0f, 1f)
                    val ridge = centerT * centerT * (3f - 2f * centerT)
                    st.centerY + (st.beltY - st.centerY) * ridge
                }

                val hoodSeamAo = if (st.zNorm in -0.78f..-0.28f && abs(absS - 0.44f) < 0.04f) 0.76f else 1.0f
                val vertAo = st.aoFactor * doorSeamAo * bumperSeamAo * hoodSeamAo *
                    (if (absS > 0.88f) 0.72f else 1.0f) *
                    (if (archCircle > 0.05f && absS > 0.84f) 0.78f else 1.0f)

                GridPoint(
                    x = x, y = y, z = z,
                    u = (s * 0.5f + 0.5f) * 2f,
                    v = (st.zNorm * 0.5f + 0.5f) * 4f,
                    r = pr, g = pg, b = pb,
                    ao = vertAo.coerceIn(0.35f, 1f)
                )
            }
        }
        b.addSmoothGrid(bodyGrid, materialId = PbrMaterials.PAINT)

        // 2. Curved Dark Wheelhouse Arch Liner Tubs + Flat Carbon Floor Tray
        val halfTrack = hw * 0.87f
        for (axZ in floatArrayOf(zFrontAxle, zRearAxle)) {
            addWheelArchTub(b, -halfTrack, axZ, wheelCenterY, archRadius - 0.012f, isLeft = true)
            addWheelArchTub(b, halfTrack, axZ, wheelCenterY, archRadius - 0.012f, isLeft = false)
        }
        addCurvedUndertray(b, hw * 0.88f, hl * 0.90f, 0.115f)

        // 3. Sculpted Side Carbon Rocker Skirts & Pinstripe Accent (AMG ONE cyan / Jesko lime / M4 crimson)
        val stripeCol = when (arch) {
            CarArchetype.AMG_GT_R -> floatArrayOf(0.0f, 0.88f, 0.92f)       // Petronas cyan sill stripe
            CarArchetype.BMW_M4_GT -> floatArrayOf(0.92f, 0.12f, 0.22f)      // CSL crimson stripe
            CarArchetype.HYPER_JESKO -> floatArrayOf(0.88f, 0.95f, 0.15f)    // Acid lime hypercar stripe
            CarArchetype.PORSCHE_911_GT3 -> floatArrayOf(0.95f, 0.78f, 0.15f)
            else -> null
        }
        addSculptedSideSkirts(b, hw, zFrontAxle + 0.43f, zRearAxle - 0.44f, 0.118f, stripeCol)

        // 4. Marque-Specific Sculpted Front Splitter, Nose Fascia, Hood Vents & Side Scoops
        when (arch) {
            CarArchetype.BMW_M4_GT -> {
                addCurvedSplitter(b, hw * 1.01f, -hl - 0.04f, -hl + 0.42f, 0.116f, hasEndplates = true, endplateRgb = floatArrayOf(0.08f, 0.09f, 0.11f))
                // Sculpted twin vertical kidney grille pockets with CSL crimson outline & horizontal double slats
                for (side in floatArrayOf(-1f, 1f)) {
                    val gx = side * 0.20f
                    addRecessedIntakeBucket(b, gx, 0.30f + noseDrop, -hl + 0.02f, 0.26f, 0.26f, 0.08f)
                    // Crimson CSL border frame
                    addSlimTrimBlade(b, gx, 0.43f + noseDrop, -hl - 0.005f, 0.27f, 0.014f, 0.03f, 0.90f, 0.10f, 0.16f, PbrMaterials.CALIPER_OR_MARKING)
                    addSlimTrimBlade(b, gx, 0.17f + noseDrop, -hl - 0.005f, 0.25f, 0.014f, 0.03f, 0.90f, 0.10f, 0.16f, PbrMaterials.CALIPER_OR_MARKING)
                    addSlimTrimBlade(b, gx + side * 0.13f, 0.30f + noseDrop, -hl - 0.005f, 0.014f, 0.26f, 0.03f, 0.90f, 0.10f, 0.16f, PbrMaterials.CALIPER_OR_MARKING)
                    for (slat in -2..2) {
                        addSlimTrimBlade(b, gx, 0.30f + noseDrop + slat * 0.046f, -hl - 0.01f, 0.22f, 0.013f, 0.03f, 0.12f, 0.13f, 0.16f, PbrMaterials.CARBON)
                    }
                    // Lower outer bumper brake ducts
                    addRecessedIntakeBucket(b, side * hw * 0.65f, 0.24f + noseDrop, -hl + 0.08f, 0.28f, 0.14f, 0.09f)
                    // Sculpted hood power dome & dark carbon vent inserts (matching Photo 3!)
                    addHoodPowerDome(b, side * 0.19f, 0.66f, -hl * 0.56f, 0.15f, hl * 0.44f, 0.032f, pr, pg, pb, PbrMaterials.PAINT)
                    addHoodNacaVent(b, side * 0.25f, 0.695f, -hl * 0.50f, 0.14f, 0.34f)
                }
            }
            CarArchetype.AMG_GT_R -> {
                addCurvedSplitter(b, hw * 1.05f, -hl - 0.06f, -hl + 0.48f, 0.112f, hasEndplates = true, endplateRgb = floatArrayOf(0.08f, 0.09f, 0.11f))
                // Wide recessed lower Panamericana/ONE grille + swept carbon aero flics
                addRecessedIntakeBucket(b, 0f, 0.25f + noseDrop, -hl + 0.02f, w * 0.56f, 0.18f, 0.10f)
                for (slat in -4..4) {
                    addSlimTrimBlade(b, slat * 0.105f, 0.25f + noseDrop, -hl - 0.015f, 0.016f, 0.17f, 0.03f, 0.72f, 0.76f, 0.82f, PbrMaterials.CHROME)
                }
                for (side in floatArrayOf(-1f, 1f)) {
                    addRecessedIntakeBucket(b, side * hw * 0.68f, 0.22f + noseDrop, -hl + 0.09f, 0.28f, 0.14f, 0.08f)
                    addHoodNacaVent(b, side * 0.25f, 0.58f + noseDrop * 0.4f, -hl * 0.54f, 0.20f, 0.42f)
                    // Sculpted AMG fender aero gill
                    addSlimTrimBlade(b, side * hw * 0.96f, 0.44f, -hl * 0.32f, 0.02f, 0.22f, 0.12f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.FERRARI_SF90 -> {
                addCurvedSplitter(b, hw * 1.04f, -hl - 0.05f, -hl + 0.46f, 0.112f, hasEndplates = true, endplateRgb = floatArrayOf(0.08f, 0.09f, 0.11f))
                addRecessedIntakeBucket(b, 0f, 0.20f + noseDrop, -hl + 0.03f, w * 0.76f, 0.12f, 0.10f)
                addHoodNacaVent(b, 0f, 0.42f + noseDrop, -hl * 0.64f, w * 0.32f, 0.28f)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSlimTrimBlade(b, side * hw * 0.99f, 0.60f, -hl * 0.38f, 0.018f, 0.07f, 0.06f, 0.98f, 0.82f, 0.08f, PbrMaterials.CALIPER_OR_MARKING)
                    addSideIntakeBlade(b, side * hw * 0.88f, 0.44f, hl * 0.12f, 0.28f, 0.36f, side < 0f, pr, pg, pb)
                }
            }
            CarArchetype.LAMBO_REVUELTO -> {
                addCurvedSplitter(b, hw * 1.06f, -hl - 0.07f, -hl + 0.50f, 0.108f, hasEndplates = true, endplateRgb = floatArrayOf(0.08f, 0.09f, 0.11f))
                addRecessedIntakeBucket(b, 0f, 0.19f + noseDrop, -hl + 0.03f, w * 0.82f, 0.11f, 0.10f)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSideIntakeBlade(b, side * hw * 0.89f, 0.45f, hl * 0.12f, 0.30f, 0.42f, side < 0f, pr, pg, pb)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                addCurvedSplitter(b, hw * 1.02f, -hl - 0.04f, -hl + 0.44f, 0.114f, hasEndplates = true, endplateRgb = floatArrayOf(0.08f, 0.09f, 0.11f))
                addRecessedIntakeBucket(b, 0f, 0.20f + noseDrop, -hl + 0.03f, w * 0.72f, 0.13f, 0.10f)
                for (side in floatArrayOf(-1f, 1f)) {
                    addHoodNacaVent(b, side * 0.22f, 0.45f + noseDrop, -hl * 0.62f, 0.16f, 0.26f)
                    for (louv in 0..3) {
                        addSlimTrimBlade(b, side * hw * 0.72f, 0.735f, zFrontAxle - 0.10f + louv * 0.085f, 0.16f, 0.015f, 0.038f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                    }
                }
            }
            CarArchetype.HYPER_JESKO -> {
                // Papaya / Glacier Hyperion Jesko front splitter, strut rods, upturned outer aero winglets & boomerang door scoop
                addCurvedSplitter(b, hw * 1.08f, -hl - 0.07f, -hl + 0.54f, 0.108f, hasEndplates = true, endplateRgb = floatArrayOf(0.08f, 0.09f, 0.11f))
                addRecessedIntakeBucket(b, 0f, 0.21f + noseDrop, -hl + 0.04f, w * 0.72f, 0.14f, 0.10f)
                addHoodNacaVent(b, 0f, 0.40f + noseDrop, -hl * 0.62f, 0.36f, 0.34f)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSideIntakeBlade(b, side * hw * 0.87f, 0.44f, hl * 0.11f, 0.32f, 0.48f, side < 0f, pr, pg, pb)
                }
            }
        }

        // 5. Wrap-Around Curved Visor Canopy, Body Roof/Pillars, Snorkel/Shark-Fin & Cockpit Interior
        addCabinGreenhouseAndInterior(b, arch, hl, hw, w, l, pr, pg, pb)

        // 6. Sculpted Teardrop Aerodynamic Mirrors on Angled Stalks
        for (side in floatArrayOf(-1f, 1f)) {
            val mirrorZ = if (arch == CarArchetype.AMG_GT_R || arch == CarArchetype.BMW_M4_GT) -0.02f else -hl * 0.22f
            addTeardropMirror(b, side, hw, mirrorZ, pr, pg, pb)
        }

        // 7. Sculpted Airfoil Wings (Cambered Airfoils + Over-Wing Swan-Neck Pylons + Tapered Endplates)
        addMarqueWing(b, arch, hw, hl, w, spec.wingHeight, pr, pg, pb)

        // 8. Recessed Rear Honeycomb Fascia, Multi-Strake Venturi Diffuser & Contoured Exhausts
        addRearDiffuserAndExhausts(b, arch, spec, hw, hl, w)

        // 9. Recessed Multi-Element Headlights & Sculpted Taillights
        addRecessedHeadlights(b, arch, hw, hl, noseDrop)
        addRecessedTaillights(b, arch, hw, hl, w)

        return b.build()
    }

    private fun addWheelArchTub(
        b: PbrMeshBuilder,
        centerX: Float,
        axleZ: Float,
        centerY: Float,
        radius: Float,
        isLeft: Boolean
    ) {
        val segs = 16
        val xInner = if (isLeft) centerX + 0.24f else centerX - 0.24f
        val xOuter = if (isLeft) centerX - 0.14f else centerX + 0.14f
        val xLow = minOf(xInner, xOuter)
        val xHigh = maxOf(xInner, xOuter)

        val grid = Array(2) { r ->
            val x = if (r == 0) xLow else xHigh
            Array(segs + 1) { c ->
                val ang = -0.10f + (c.toFloat() / segs.toFloat()) * (PI.toFloat() + 0.20f)
                GridPoint(
                    x = x,
                    y = centerY + sin(ang) * radius,
                    z = axleZ - cos(ang) * radius,
                    u = r.toFloat(),
                    v = c.toFloat() / segs,
                    r = 0.025f, g = 0.028f, b = 0.034f,
                    ao = 0.28f
                )
            }
        }
        // Inward facing toward tire center
        b.addSmoothGrid(grid, materialId = PbrMaterials.INTERIOR, flipWinding = true)
    }

    private fun addCurvedUndertray(b: PbrMeshBuilder, hw: Float, hl: Float, y: Float) {
        val grid = Array(2) { r ->
            val z = if (r == 0) -hl else hl
            Array(3) { c ->
                val x = (c - 1) * hw
                GridPoint(x, y, z, c * 0.5f, r.toFloat(), 0.03f, 0.032f, 0.04f, ao = 0.35f)
            }
        }
        b.addSmoothGrid(grid, materialId = PbrMaterials.INTERIOR, flipWinding = true)
    }

    private fun addSculptedSideSkirts(
        b: PbrMeshBuilder,
        hw: Float,
        zStart: Float,
        zEnd: Float,
        yBottom: Float,
        stripeRgb: FloatArray?
    ) {
        val rows = 6
        for (side in floatArrayOf(-1f, 1f)) {
            val grid = Array(rows) { r ->
                val t = r.toFloat() / (rows - 1)
                val z = zStart + (zEnd - zStart) * t
                val xIn = side * hw * 0.86f
                val xOut = side * hw * (1.015f + sin(t * PI.toFloat()) * 0.025f)
                val x0 = minOf(xIn, xOut)
                val x1 = maxOf(xIn, xOut)
                arrayOf(
                    GridPoint(x0, yBottom + 0.028f, z, 0f, t * 4f, 0.08f, 0.09f, 0.11f, ao = 0.85f),
                    GridPoint(x1, yBottom + 0.022f, z, 0.5f, t * 4f, 0.10f, 0.11f, 0.13f, ao = 1f),
                    GridPoint(x1, yBottom, z, 1f, t * 4f, 0.07f, 0.08f, 0.10f, ao = 0.72f)
                )
            }
            b.addSmoothGrid(grid, materialId = PbrMaterials.CARBON, flipWinding = side < 0f)

            if (stripeRgb != null) {
                val stripeGrid = Array(rows) { r ->
                    val t = r.toFloat() / (rows - 1)
                    val z = zStart + (zEnd - zStart) * t
                    val x = side * hw * (1.022f + sin(t * PI.toFloat()) * 0.025f)
                    arrayOf(
                        GridPoint(x, yBottom + 0.020f, z, 0f, t, stripeRgb[0], stripeRgb[1], stripeRgb[2], ao = 1f),
                        GridPoint(x, yBottom + 0.008f, z, 1f, t, stripeRgb[0], stripeRgb[1], stripeRgb[2], ao = 1f)
                    )
                }
                b.addSmoothGrid(stripeGrid, materialId = PbrMaterials.CALIPER_OR_MARKING, flipWinding = side < 0f)
            }
        }
    }

    private fun addCurvedSplitter(
        b: PbrMeshBuilder,
        halfW: Float,
        zTip: Float,
        zRear: Float,
        yBase: Float,
        hasEndplates: Boolean,
        endplateRgb: FloatArray
    ) {
        val cols = 14
        val rows = 3
        val topGrid = Array(rows) { r ->
            val rt = r.toFloat() / (rows - 1)
            Array(cols + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / cols)
                val curveZ = zTip + (1f - cos(s * PI.toFloat() * 0.44f)) * 0.18f
                val z = curveZ + (zRear - curveZ) * rt
                val y = yBase + 0.022f * (1f - rt * 0.3f)
                GridPoint(s * halfW, y, z, (s * 0.5f + 0.5f) * 3f, rt * 1.5f, 0.10f, 0.11f, 0.13f, ao = 0.92f)
            }
        }
        b.addSmoothGrid(topGrid, materialId = PbrMaterials.CARBON)

        // Tapered front splitter lip edge
        val edgeGrid = Array(2) { r ->
            Array(cols + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / cols)
                val curveZ = zTip + (1f - cos(s * PI.toFloat() * 0.44f)) * 0.18f
                val y = if (r == 0) yBase + 0.022f else yBase - 0.004f
                val z = if (r == 0) curveZ else curveZ + 0.018f
                GridPoint(s * halfW, y, z, s * 0.5f + 0.5f, r.toFloat(), 0.09f, 0.10f, 0.12f, ao = 0.78f)
            }
        }
        b.addSmoothGrid(edgeGrid, materialId = PbrMaterials.CARBON, flipWinding = true)

        if (hasEndplates) {
            for (side in floatArrayOf(-1f, 1f)) {
                val ex = side * halfW
                val z0 = zTip + 0.18f
                val z1 = zRear - 0.02f
                val finGrid = Array(3) { r ->
                    val rt = r.toFloat() / 2f
                    val z = z0 + (z1 - z0) * rt
                    val h = 0.045f + sin(rt * PI.toFloat() * 0.75f) * 0.11f
                    arrayOf(
                        GridPoint(ex, yBase, z, rt, 0f, endplateRgb[0], endplateRgb[1], endplateRgb[2], ao = 0.85f),
                        GridPoint(ex, yBase + h, z, rt, 1f, endplateRgb[0], endplateRgb[1], endplateRgb[2], ao = 1f)
                    )
                }
                b.addSmoothGrid(finGrid, materialId = PbrMaterials.CARBON, flipWinding = side < 0f)
            }
        }
    }

    private fun addRecessedIntakeBucket(
        b: PbrMeshBuilder,
        cx: Float,
        cy: Float,
        cz: Float,
        width: Float,
        height: Float,
        depth: Float
    ) {
        // Curved recessed dark mesh backdrop facing forward (-Z)
        val cols = 6
        val rows = 3
        val grid = Array(rows) { r ->
            val vy = -0.5f + r.toFloat() / (rows - 1)
            Array(cols + 1) { c ->
                val vx = -0.5f + c.toFloat() / cols
                val inset = (1f - (vx * vx * 2.2f + vy * vy * 1.6f).coerceIn(0f, 0.9f)) * depth
                GridPoint(
                    x = cx + vx * width,
                    y = cy + vy * height,
                    z = cz + inset,
                    u = vx + 0.5f,
                    v = vy + 0.5f,
                    r = 0.02f, g = 0.022f, b = 0.028f,
                    ao = 0.35f
                )
            }
        }
        // Facing -Z (rows increase +Y, cols increase +X -> d/dr=(0,+1,0) x d/dc=(+1,0,0) = (0,0,-1)!)
        b.addSmoothGrid(grid, materialId = PbrMaterials.INTERIOR, flipWinding = false)
    }

    private fun addHoodPowerDome(
        b: PbrMeshBuilder,
        cx: Float,
        yBase: Float,
        cz: Float,
        w: Float,
        len: Float,
        lift: Float,
        rCol: Float,
        gCol: Float,
        bCol: Float,
        matId: Float
    ) {
        val rows = 6
        val cols = 6
        val grid = Array(rows) { r ->
            val vt = r.toFloat() / (rows - 1)
            val z = cz + (vt - 0.5f) * len
            val lonEnv = sin(vt * PI.toFloat()).pow(0.7f)
            Array(cols + 1) { c ->
                val ut = -1f + 2f * (c.toFloat() / cols)
                val latEnv = cos(ut * PI.toFloat() * 0.5f).coerceAtLeast(0f)
                GridPoint(
                    x = cx + ut * w * 0.5f,
                    y = yBase + lift * lonEnv * latEnv,
                    z = z,
                    u = ut * 0.5f + 0.5f,
                    v = vt,
                    r = rCol, g = gCol, b = bCol,
                    ao = 0.96f
                )
            }
        }
        b.addSmoothGrid(grid, materialId = matId)
    }

    private fun addHoodNacaVent(b: PbrMeshBuilder, cx: Float, yBase: Float, cz: Float, w: Float, len: Float) {
        val rows = 5
        val cols = 6
        val grid = Array(rows) { r ->
            val vt = r.toFloat() / (rows - 1)
            val z = cz + (vt - 0.5f) * len
            val taper = 0.55f + 0.45f * vt
            Array(cols + 1) { c ->
                val ut = -1f + 2f * (c.toFloat() / cols)
                val dip = if (abs(ut) < 0.72f) -0.022f * vt else 0.004f
                GridPoint(
                    x = cx + ut * w * 0.5f * taper,
                    y = yBase + dip,
                    z = z,
                    u = ut * 0.5f + 0.5f,
                    v = vt * 2f,
                    r = 0.06f, g = 0.07f, b = 0.09f,
                    ao = 0.55f + 0.40f * abs(ut)
                )
            }
        }
        b.addSmoothGrid(grid, materialId = PbrMaterials.CARBON)
    }

    private fun addSideIntakeBlade(
        b: PbrMeshBuilder,
        xPos: Float,
        yCenter: Float,
        zCenter: Float,
        height: Float,
        length: Float,
        isLeft: Boolean,
        pr: Float,
        pg: Float,
        pb: Float
    ) {
        val sign = if (isLeft) -1f else 1f
        // Dark sculpted intake mouth + swept outer boomerang blade
        val finGrid = Array(4) { r ->
            val vt = r.toFloat() / 3f
            val z = zCenter - length * 0.4f + length * vt
            val flareOut = sin(vt * PI.toFloat() * 0.85f) * 0.07f
            arrayOf(
                GridPoint(xPos + sign * flareOut, yCenter - height * 0.48f, z, vt, 0f, 0.06f, 0.07f, 0.09f, ao = 0.65f),
                GridPoint(xPos + sign * (flareOut + 0.025f), yCenter, z - 0.04f, vt, 0.5f, 0.10f, 0.11f, 0.13f, ao = 1f),
                GridPoint(xPos + sign * flareOut, yCenter + height * 0.48f, z, vt, 1f, pr, pg, pb, ao = 0.90f)
            )
        }
        b.addSmoothGrid(finGrid, materialId = PbrMaterials.CARBON, flipWinding = isLeft)
    }

    private fun addSlimTrimBlade(
        b: PbrMeshBuilder,
        cx: Float,
        cy: Float,
        cz: Float,
        w: Float,
        h: Float,
        d: Float,
        r: Float,
        g: Float,
        blue: Float,
        matId: Float,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        b.addBox(cx, cy, cz, w, h, d, r, g, blue, matId, aoBottom = 0.78f, aoTop = 1f, emissiveRole = emissiveRole)
    }

    private fun addCabinGreenhouseAndInterior(
        b: PbrMeshBuilder,
        arch: CarArchetype,
        hl: Float,
        hw: Float,
        w: Float,
        l: Float,
        pr: Float,
        pg: Float,
        pb: Float
    ) {
        val rawCabin = when (arch) {
            CarArchetype.BMW_M4_GT -> listOf(
                Triple(-hl * 0.22f, 0.73f, 0.75f),
                Triple(-hl * 0.10f, 1.00f, 0.69f),
                Triple(hl * 0.06f, 1.21f, 0.64f),
                Triple(hl * 0.28f, 1.20f, 0.62f),
                Triple(hl * 0.50f, 1.01f, 0.57f),
                Triple(hl * 0.68f, 0.83f, 0.52f)
            )
            CarArchetype.AMG_GT_R -> listOf(
                Triple(-hl * 0.30f, 0.62f, 0.73f),
                Triple(-hl * 0.14f, 0.96f, 0.64f),
                Triple(hl * 0.04f, 1.12f, 0.57f),
                Triple(hl * 0.22f, 1.09f, 0.52f),
                Triple(hl * 0.44f, 0.91f, 0.45f),
                Triple(hl * 0.70f, 0.75f, 0.39f)
            )
            CarArchetype.FERRARI_SF90 -> listOf(
                Triple(-hl * 0.40f, 0.59f, 0.72f),
                Triple(-hl * 0.24f, 0.91f, 0.64f),
                Triple(-hl * 0.04f, 1.06f, 0.57f),
                Triple(hl * 0.14f, 1.03f, 0.52f),
                Triple(hl * 0.36f, 0.87f, 0.44f),
                Triple(hl * 0.66f, 0.74f, 0.38f)
            )
            CarArchetype.LAMBO_REVUELTO -> listOf(
                Triple(-hl * 0.44f, 0.56f, 0.76f),
                Triple(-hl * 0.26f, 0.87f, 0.69f),
                Triple(-hl * 0.06f, 1.04f, 0.62f),
                Triple(hl * 0.16f, 1.02f, 0.57f),
                Triple(hl * 0.44f, 0.88f, 0.50f),
                Triple(hl * 0.74f, 0.76f, 0.44f)
            )
            CarArchetype.PORSCHE_911_GT3 -> listOf(
                Triple(-hl * 0.30f, 0.63f, 0.72f),
                Triple(-hl * 0.14f, 0.97f, 0.65f),
                Triple(hl * 0.04f, 1.17f, 0.60f),
                Triple(hl * 0.24f, 1.14f, 0.56f),
                Triple(hl * 0.48f, 0.96f, 0.50f),
                Triple(hl * 0.74f, 0.78f, 0.44f)
            )
            CarArchetype.HYPER_JESKO -> listOf(
                Triple(-hl * 0.38f, 0.60f, 0.73f),
                Triple(-hl * 0.22f, 0.94f, 0.64f),
                Triple(-hl * 0.02f, 1.09f, 0.56f),
                Triple(hl * 0.16f, 1.05f, 0.51f),
                Triple(hl * 0.42f, 0.87f, 0.43f),
                Triple(hl * 0.74f, 0.74f, 0.37f)
            )
        }

        // Resample cabin canopy to 12 smooth rows x 18 cols for flush fighter-jet glass dome
        val cabRows = 12
        val cabCols = 18
        val segs = rawCabin.size - 1
        val smoothCab = Array(cabRows + 1) { r ->
            val u = (r.toFloat() / cabRows) * segs
            val idx = u.toInt().coerceIn(0, segs - 1)
            val t = (u - idx).coerceIn(0f, 1f)
            val p0 = rawCabin[(idx - 1).coerceAtLeast(0)]
            val p1 = rawCabin[idx]
            val p2 = rawCabin[(idx + 1).coerceAtMost(segs)]
            val p3 = rawCabin[(idx + 2).coerceAtMost(segs)]
            Triple(
                catmull(p0.first, p1.first, p2.first, p3.first, t),
                catmull(p0.second, p1.second, p2.second, p3.second, t),
                catmull(p0.third, p1.third, p2.third, p3.third, t)
            )
        }

        val canopyGrid = Array(smoothCab.size) { r ->
            val (cz, cy, cWidthFrac) = smoothCab[r]
            Array(cabCols + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / cabCols.toFloat())
                val absS = abs(s)
                val x = s * hw * cWidthFrac
                val crownDrop = (absS * absS) * (cy - 0.64f) * 0.52f
                val y = (cy - crownDrop).coerceAtLeast(0.62f)
                GridPoint(x, y, cz, s * 0.5f + 0.5f, r.toFloat() / cabRows, 0.02f, 0.03f, 0.05f, ao = 0.95f)
            }
        }
        b.addSmoothGrid(canopyGrid, materialId = PbrMaterials.GLASS)

        // Sculpted Roof Cap & Pillars conforming cleanly to canopy curvature (no rectangular blocks!)
        val roofStartIdx = 4
        val roofEndIdx = 9
        val roofCols = 8
        val roofMat = if (arch == CarArchetype.FERRARI_SF90) PbrMaterials.PAINT else PbrMaterials.CARBON
        val roofGrid = Array(roofEndIdx - roofStartIdx + 1) { rr ->
            val (cz, cy, cWidthFrac) = smoothCab[roofStartIdx + rr]
            val maxS = if (arch == CarArchetype.BMW_M4_GT) 0.72f else 0.62f
            Array(roofCols + 1) { c ->
                val s = -maxS + 2f * maxS * (c.toFloat() / roofCols)
                val absS = abs(s)
                val bubble = if (arch == CarArchetype.BMW_M4_GT) (sin(absS / maxS * PI.toFloat()) * 0.012f) else 0f
                val crownDrop = (absS * absS) * (cy - 0.64f) * 0.52f
                val y = cy - crownDrop + 0.011f + bubble
                val rC = if (roofMat == PbrMaterials.PAINT) pr else 0.10f
                val gC = if (roofMat == PbrMaterials.PAINT) pg else 0.11f
                val bC = if (roofMat == PbrMaterials.PAINT) pb else 0.13f
                GridPoint(s * hw * cWidthFrac, y, cz, s * 0.5f + 0.5f, rr.toFloat() / 5f, rC, gC, bC, ao = 0.96f)
            }
        }
        b.addSmoothGrid(roofGrid, materialId = roofMat)

        // Curved Body Pillars framing side windows (except Jesko's wrap-around blacked-out fighter visor!)
        if (arch != CarArchetype.HYPER_JESKO) {
            for (side in floatArrayOf(-1f, 1f)) {
                val pillarGrid = Array(smoothCab.size - 2) { rr ->
                    val (cz, cy, cWidthFrac) = smoothCab[rr + 1]
                    val sIn = side * 0.64f
                    val sOut = side * 0.78f
                    val x0 = minOf(sIn, sOut) * hw * cWidthFrac
                    val x1 = maxOf(sIn, sOut) * hw * cWidthFrac
                    val y0 = cy - (0.78f * 0.78f) * (cy - 0.64f) * 0.52f + 0.010f
                    val y1 = cy - (0.64f * 0.64f) * (cy - 0.64f) * 0.52f + 0.012f
                    if (side < 0f) {
                        arrayOf(
                            GridPoint(x0, y0, cz, 0f, rr.toFloat(), pr, pg, pb, ao = 0.92f),
                            GridPoint(x1, y1, cz, 1f, rr.toFloat(), pr, pg, pb, ao = 0.98f)
                        )
                    } else {
                        arrayOf(
                            GridPoint(x0, y1, cz, 0f, rr.toFloat(), pr, pg, pb, ao = 0.98f),
                            GridPoint(x1, y0, cz, 1f, rr.toFloat(), pr, pg, pb, ao = 0.92f)
                        )
                    }
                }
                b.addSmoothGrid(pillarGrid, materialId = PbrMaterials.PAINT)
            }
        }

        // Signature Hypercar / Supercar Roof & Engine Deck Architecture
        when (arch) {
            CarArchetype.AMG_GT_R -> {
                // Iconic AMG ONE F1 Roof Snorkel transitioning seamlessly into vertical dorsal shark-fin spine (Photo 1 & 2!)
                addRoofSnorkelAndSharkFin(b, zSnorkelStart = -hl * 0.06f, zFinEnd = hl * 0.80f, yRoof = 1.12f, finHeight = 0.22f, includeSharkFin = true)
            }
            CarArchetype.HYPER_JESKO -> {
                // Jesko teardrop roof intake scoop + central spine glass/carbon spine (Photo 4)
                addRoofSnorkelAndSharkFin(b, zSnorkelStart = -hl * 0.14f, zFinEnd = hl * 0.68f, yRoof = 1.09f, finHeight = 0.08f, includeSharkFin = false)
            }
            CarArchetype.FERRARI_SF90 -> {
                // Sculpted Rosso Red twin-turbo V8 engine bay slats visible along rear deck
                b.addBox(-0.15f, 0.75f, hl * 0.54f, 0.13f, 0.055f, 0.50f, 0.88f, 0.08f, 0.10f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0.15f, 0.75f, hl * 0.54f, 0.13f, 0.055f, 0.50f, 0.88f, 0.08f, 0.10f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0f, 0.78f, hl * 0.54f, 0.11f, 0.045f, 0.46f, 0.82f, 0.84f, 0.88f, PbrMaterials.CHROME)
            }
            CarArchetype.LAMBO_REVUELTO -> {
                for (louver in 0..5) {
                    val lz = hl * (0.30f + louver * 0.09f)
                    addSlimTrimBlade(b, 0f, 0.91f - louver * 0.030f, lz, w * 0.46f, 0.018f, 0.055f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                for (louver in 0..3) {
                    addSlimTrimBlade(b, 0f, 0.79f, hl * (0.56f + louver * 0.07f), w * 0.50f, 0.016f, 0.036f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.BMW_M4_GT -> Unit
        }

        // Modeled Cockpit Interior (Bucket Seats, Curved Dash Cowl, Telemetry Display)
        for (sx in floatArrayOf(-0.31f, 0.31f)) {
            b.addBox(sx, 0.54f, 0.05f, 0.30f, 0.10f, 0.40f, 0.06f, 0.06f, 0.08f, PbrMaterials.INTERIOR)
            b.addBox(sx, 0.73f, 0.22f, 0.28f, 0.32f, 0.08f, 0.07f, 0.07f, 0.09f, PbrMaterials.INTERIOR)
        }
        b.addBox(0f, 0.69f, -0.38f, w * 0.48f, 0.12f, 0.22f, 0.05f, 0.06f, 0.08f, PbrMaterials.INTERIOR)
        b.addBox(-0.29f, 0.73f, -0.27f, 0.18f, 0.07f, 0.025f, 0.0f, 0.85f, 1.0f, PbrMaterials.INTERIOR, emissiveRole = 0.70f)
    }

    private fun addRoofSnorkelAndSharkFin(
        b: PbrMeshBuilder,
        zSnorkelStart: Float,
        zFinEnd: Float,
        yRoof: Float,
        finHeight: Float,
        includeSharkFin: Boolean
    ) {
        val rows = 8
        val cols = 10
        val grid = Array(rows) { r ->
            val vt = r.toFloat() / (rows - 1)
            val z = zSnorkelStart + (zFinEnd - zSnorkelStart) * vt
            val halfW = if (vt < 0.45f) 0.16f - vt * 0.18f else 0.08f * (1f - (vt - 0.45f) / 0.55f).coerceAtLeast(0.15f)
            val roofBase = yRoof - (vt * vt) * 0.24f
            val scoopBump = if (vt < 0.35f) sin(vt / 0.35f * PI.toFloat()) * 0.12f else 0.03f
            Array(cols + 1) { c ->
                val ang = (c.toFloat() / cols) * PI.toFloat()
                val x = -cos(ang) * halfW
                val y = roofBase + sin(ang) * (0.04f + scoopBump)
                GridPoint(x, y, z, c.toFloat() / cols, vt * 2f, 0.10f, 0.11f, 0.13f, ao = 0.92f)
            }
        }
        b.addSmoothGrid(grid, materialId = PbrMaterials.CARBON)

        if (includeSharkFin) {
            // Tall AMG ONE vertical carbon stabilizer fin tapering down toward rear wing
            val finRows = 6
            for (side in floatArrayOf(-1f, 1f)) {
                val fin = Array(finRows) { r ->
                    val vt = r.toFloat() / (finRows - 1)
                    val z = (zSnorkelStart + 0.32f) + (zFinEnd - zSnorkelStart - 0.32f) * vt
                    val yBot = yRoof - 0.06f - vt * 0.28f
                    val yTop = yBot + finHeight * (1f - vt * 0.45f)
                    val x = side * 0.016f * (1f - vt * 0.3f)
                    arrayOf(
                        GridPoint(x, yBot, z, vt, 0f, 0.09f, 0.10f, 0.12f, ao = 0.85f),
                        GridPoint(x, yTop, z, vt, 1f, 0.12f, 0.13f, 0.15f, ao = 1f)
                    )
                }
                b.addSmoothGrid(fin, materialId = PbrMaterials.CARBON, flipWinding = side < 0f)
            }
        }
    }

    private fun addTeardropMirror(
        b: PbrMeshBuilder,
        side: Float,
        hw: Float,
        mirrorZ: Float,
        pr: Float,
        pg: Float,
        pb: Float
    ) {
        // Angled carbon stalk
        val stalk = Array(2) { r ->
            val t = r.toFloat()
            val x = side * hw * (0.76f + t * 0.14f)
            val y = 0.72f + t * 0.055f
            val z = mirrorZ + t * 0.03f
            arrayOf(
                GridPoint(x, y - 0.015f, z - 0.02f, t, 0f, 0.09f, 0.10f, 0.12f, ao = 0.8f),
                GridPoint(x, y + 0.015f, z + 0.02f, t, 1f, 0.10f, 0.11f, 0.13f, ao = 1f)
            )
        }
        b.addSmoothGrid(stalk, materialId = PbrMaterials.CARBON, flipWinding = side > 0f)

        // Smooth ellipsoid aerodynamic mirror shell
        val cx = side * hw * 0.92f
        val cy = 0.785f
        val cz = mirrorZ + 0.04f
        val rings = 5
        val segs = 10
        val pod = Array(rings) { r ->
            val vt = r.toFloat() / (rings - 1)
            val z = cz - 0.08f + vt * 0.17f
            val radScale = sin(vt * PI.toFloat()).pow(0.65f)
            Array(segs + 1) { c ->
                val ang = (c.toFloat() / segs) * (2f * PI.toFloat())
                GridPoint(
                    x = cx + cos(ang) * 0.072f * radScale,
                    y = cy + sin(ang) * 0.044f * radScale,
                    z = z,
                    u = c.toFloat() / segs,
                    v = vt,
                    r = pr, g = pg, b = pb,
                    ao = 0.95f
                )
            }
        }
        b.addSmoothGrid(pod, materialId = PbrMaterials.PAINT, flipWinding = true)
    }

    private fun addAirfoilBlade(
        b: PbrMeshBuilder,
        spanW: Float,
        centerY: Float,
        centerZ: Float,
        chord: Float,
        thickness: Float,
        dihedralArch: Float,
        sweepBack: Float,
        rCol: Float,
        gCol: Float,
        bCol: Float,
        matId: Float
    ) {
        val spanSteps = 12
        val chordCols = 8
        val grid = Array(spanSteps + 1) { r ->
            val s = -1f + 2f * (r.toFloat() / spanSteps)
            val x = s * spanW * 0.5f
            val yOff = sin(abs(s) * PI.toFloat() * 0.5f) * dihedralArch
            val zOff = (s * s) * sweepBack
            Array(chordCols + 1) { c ->
                val ang = (c.toFloat() / chordCols) * (2f * PI.toFloat())
                // Cambered airfoil profile around circumference
                val chordT = 0.5f - 0.5f * cos(ang) // 0 leading -> 1 trailing
                val camber = sin(chordT * PI.toFloat()) * thickness * 0.55f
                val envY = sin(ang) * thickness * (1f - chordT * 0.45f)
                GridPoint(
                    x = x,
                    y = centerY + yOff + camber + envY,
                    z = centerZ + zOff + (chordT - 0.5f) * chord,
                    u = (s * 0.5f + 0.5f) * 4f,
                    v = chordT * 2f,
                    r = rCol, g = gCol, b = bCol,
                    ao = 0.96f
                )
            }
        }
        b.addSmoothGrid(grid, materialId = matId, flipWinding = false)
    }

    private fun addTaperedEndplate(
        b: PbrMeshBuilder,
        xPos: Float,
        yBottom: Float,
        yTop: Float,
        zFront: Float,
        zRear: Float,
        isLeft: Boolean,
        rCol: Float,
        gCol: Float,
        bCol: Float,
        matId: Float
    ) {
        val fin = Array(3) { r ->
            val rt = r.toFloat() / 2f
            val z = zFront + (zRear - zFront) * rt
            val yb = yBottom + rt * 0.04f
            val yt = yTop - (1f - rt) * 0.05f
            arrayOf(
                GridPoint(xPos, yb, z, rt, 0f, rCol, gCol, bCol, ao = 0.85f),
                GridPoint(xPos, yt, z, rt, 1f, rCol, gCol, bCol, ao = 1f)
            )
        }
        b.addSmoothGrid(fin, materialId = matId, flipWinding = isLeft)
    }

    private fun addSwanNeckPylon(
        b: PbrMeshBuilder,
        xPos: Float,
        yDeck: Float,
        yWingTop: Float,
        zDeck: Float,
        zWingCenter: Float,
        isLeft: Boolean
    ) {
        val rows = 5
        for (side in floatArrayOf(-1f, 1f)) {
            val px = xPos + side * 0.018f
            val pylon = Array(rows) { r ->
                val t = r.toFloat() / (rows - 1)
                val zCenter = zDeck + (zWingCenter - zDeck) * sin(t * PI.toFloat() * 0.5f)
                val y = yDeck + (yWingTop - yDeck) * (1f - cos(t * PI.toFloat() * 0.58f))
                val chord = 0.14f - t * 0.04f
                arrayOf(
                    GridPoint(px, y, zCenter - chord * 0.5f, 0f, t, 0.09f, 0.10f, 0.12f, ao = 0.82f),
                    GridPoint(px, y, zCenter + chord * 0.5f, 1f, t, 0.10f, 0.11f, 0.13f, ao = 0.98f)
                )
            }
            b.addSmoothGrid(pylon, materialId = PbrMaterials.CARBON, flipWinding = (side < 0f) xor isLeft)
        }
    }

    private fun addMarqueWing(
        b: PbrMeshBuilder,
        arch: CarArchetype,
        hw: Float,
        hl: Float,
        w: Float,
        wingHeight: Float,
        pr: Float,
        pg: Float,
        pb: Float
    ) {
        val deckY = 0.74f
        val wingZ = hl - 0.13f
        when (arch) {
            CarArchetype.BMW_M4_GT -> {
                // Sculpted integrated CSL carbon ducktail lip sweeping seamlessly upward from trunk
                val duck = Array(4) { r ->
                    val t = r.toFloat() / 3f
                    val z = hl - 0.24f + t * 0.21f
                    val y = 0.79f + t * t * 0.11f
                    Array(9) { c ->
                        val s = -1f + 2f * (c.toFloat() / 8f)
                        val tipDrop = (s * s) * 0.03f
                        GridPoint(s * hw * 0.88f, y - tipDrop, z, s * 0.5f + 0.5f, t, 0.10f, 0.11f, 0.13f, ao = 0.95f)
                    }
                }
                b.addSmoothGrid(duck, materialId = PbrMaterials.CARBON)
            }
            CarArchetype.AMG_GT_R -> {
                // AMG ONE / Black Series dual-tier contoured carbon wing + painted endplates
                val y1 = deckY + wingHeight * 0.55f
                val y2 = deckY + wingHeight * 1.02f
                addAirfoilBlade(b, w * 0.94f, y1, wingZ - 0.04f, 0.18f, 0.022f, dihedralArch = -0.02f, sweepBack = 0.04f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                addAirfoilBlade(b, w * 1.05f, y2, wingZ + 0.04f, 0.30f, 0.030f, dihedralArch = 0.03f, sweepBack = 0.08f, 0.10f, 0.11f, 0.14f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSwanNeckPylon(b, side * hw * 0.34f, deckY, y2 - 0.02f, wingZ - 0.12f, wingZ + 0.02f, side < 0f)
                    addTaperedEndplate(b, side * hw * 1.05f, y1 - 0.08f, y2 + 0.08f, wingZ - 0.16f, wingZ + 0.22f, side < 0f, pr, pg, pb, PbrMaterials.PAINT)
                }
            }
            CarArchetype.FERRARI_SF90 -> {
                val yWing = deckY + wingHeight * 0.84f
                addAirfoilBlade(b, w * 1.00f, yWing, wingZ, 0.28f, 0.028f, dihedralArch = 0.02f, sweepBack = 0.05f, pr, pg, pb, PbrMaterials.PAINT)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSwanNeckPylon(b, side * hw * 0.40f, deckY, yWing, wingZ - 0.10f, wingZ, side < 0f)
                    addTaperedEndplate(b, side * hw * 1.00f, yWing - 0.10f, yWing + 0.08f, wingZ - 0.14f, wingZ + 0.18f, side < 0f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.LAMBO_REVUELTO -> {
                val yWing = deckY + wingHeight * 0.65f
                addAirfoilBlade(b, w * 1.00f, yWing, wingZ, 0.26f, 0.026f, dihedralArch = 0.02f, sweepBack = 0.07f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSwanNeckPylon(b, side * hw * 0.42f, deckY, yWing, wingZ - 0.08f, wingZ, side < 0f)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                val yWing = deckY + wingHeight
                addAirfoilBlade(b, w * 1.06f, yWing, wingZ + 0.02f, 0.32f, 0.032f, dihedralArch = 0.03f, sweepBack = 0.06f, pr, pg, pb, PbrMaterials.PAINT)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSwanNeckPylon(b, side * hw * 0.30f, deckY, yWing + 0.055f, wingZ - 0.16f, wingZ + 0.02f, side < 0f)
                    addTaperedEndplate(b, side * hw * 1.06f, yWing - 0.14f, yWing + 0.12f, wingZ - 0.18f, wingZ + 0.22f, side < 0f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.HYPER_JESKO -> {
                // Iconic Koenigsegg top-mounted curved boomerang dihedral wing on swept over-wing pylons (Photos 4 & 5!)
                val yWing = deckY + wingHeight
                addAirfoilBlade(b, w * 1.09f, yWing, wingZ + 0.04f, 0.34f, 0.032f, dihedralArch = -0.055f, sweepBack = 0.11f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    addSwanNeckPylon(b, side * hw * 0.28f, deckY, yWing + 0.06f, wingZ - 0.22f, wingZ + 0.04f, side < 0f)
                    addTaperedEndplate(b, side * hw * 1.09f, yWing - 0.18f, yWing + 0.12f, wingZ - 0.12f, wingZ + 0.28f, side < 0f, pr, pg, pb, PbrMaterials.PAINT)
                }
            }
        }
    }

    private fun addRearDiffuserAndExhausts(
        b: PbrMeshBuilder,
        arch: CarArchetype,
        spec: CarSpec,
        hw: Float,
        hl: Float,
        w: Float
    ) {
        // Recessed Rear Honeycomb/Carbon Grille Pocket (matches Photo 1 AMG ONE & Photo 5 White Jesko)
        val meshGrid = Array(3) { r ->
            val vt = -0.5f + r.toFloat() / 2f
            Array(7) { c ->
                val ut = -0.5f + c.toFloat() / 6f
                GridPoint(
                    x = ut * w * 0.78f,
                    y = 0.50f + vt * 0.22f,
                    z = hl - 0.035f,
                    u = ut + 0.5f,
                    v = vt + 0.5f,
                    r = 0.025f, g = 0.028f, b = 0.034f,
                    ao = 0.35f
                )
            }
        }
        // Facing +Z (rows increase +Y, cols increase +X -> d/dr=(0,+1,0) x d/dc=(+1,0,0) = (0,0,-1) -> flipWinding = true!)
        b.addSmoothGrid(meshGrid, materialId = PbrMaterials.INTERIOR, flipWinding = true)

        // Sculpted Ramp Carbon Venturi Diffuser + Swept Vertical Strake Fins
        val diffRamp = Array(3) { r ->
            val rt = r.toFloat() / 2f
            val z = hl - 0.34f + rt * 0.36f
            val y = 0.125f + rt * rt * 0.13f
            Array(7) { c ->
                val ut = -1f + 2f * (c.toFloat() / 6f)
                GridPoint(ut * hw * 0.86f, y, z, ut * 0.5f + 0.5f, rt * 2f, 0.08f, 0.09f, 0.11f, ao = 0.75f + rt * 0.2f)
            }
        }
        b.addSmoothGrid(diffRamp, materialId = PbrMaterials.CARBON, flipWinding = true)

        val finPositions = floatArrayOf(-0.56f, -0.32f, -0.10f, 0.10f, 0.32f, 0.56f)
        for (finX in finPositions) {
            for (side in floatArrayOf(-1f, 1f)) {
                val fx = finX + side * 0.012f
                val fin = Array(3) { r ->
                    val rt = r.toFloat() / 2f
                    val z = hl - 0.26f + rt * 0.29f
                    val yLow = 0.125f + rt * 0.04f
                    val yHigh = 0.22f + rt * 0.10f
                    arrayOf(
                        GridPoint(fx, yLow, z, rt, 0f, 0.10f, 0.11f, 0.13f, ao = 0.72f),
                        GridPoint(fx, yHigh, z, rt, 1f, 0.12f, 0.13f, 0.15f, ao = 1f)
                    )
                }
                b.addSmoothGrid(fin, materialId = PbrMaterials.CARBON, flipWinding = side < 0f)
            }
        }

        // Contoured Exhaust Pipes aligned with spec.exhaustPorts
        for (port in spec.exhaustPorts) {
            val isCentralBig = arch == CarArchetype.HYPER_JESKO || (arch == CarArchetype.AMG_GT_R && abs(port.x) < 0.05f)
            val pipeR = if (arch == CarArchetype.HYPER_JESKO) 0.105f else if (isCentralBig) 0.072f else if (spec.exhaustPorts.size <= 2) 0.068f else 0.048f
            val rxScale = if (arch == CarArchetype.HYPER_JESKO) 1.48f else 1.0f // Oval Jesko megaphone exhaust!
            addEllipticalTubeZ(
                b, port.x, port.y,
                hl - 0.05f, hl + port.zOffsetFromTail,
                pipeR * rxScale, pipeR, 16,
                0.76f, 0.79f, 0.85f, PbrMaterials.CHROME
            )
            addEllipticalTubeZ(
                b, port.x, port.y,
                hl + 0.005f, hl + port.zOffsetFromTail + 0.005f,
                pipeR * rxScale * 0.72f, pipeR * 0.72f, 12,
                0.10f, 0.85f, 1.0f, PbrMaterials.CHROME,
                emissiveRole = EmissiveRoles.EXHAUST_NITRO
            )
        }
    }

    private fun addRecessedHeadlights(b: PbrMeshBuilder, arch: CarArchetype, hw: Float, hl: Float, noseDrop: Float) {
        for (side in floatArrayOf(-1f, 1f)) {
            val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
            when (arch) {
                CarArchetype.BMW_M4_GT -> {
                    // Photo 3 M4 CSL: dark sculpted angled bucket + twin projectors + glowing yellow-amber inverted-L DRLs
                    val hx = side * hw * 0.64f
                    val hz = -hl + 0.14f
                    val hy = 0.48f + noseDrop
                    addRecessedIntakeBucket(b, hx, hy, hz + 0.01f, 0.36f, 0.085f, 0.06f)
                    addEllipticalTubeZ(b, hx - side * 0.07f, hy, hz - 0.02f, hz + 0.02f, 0.032f, 0.032f, 10, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.HEADLIGHT)
                    addEllipticalTubeZ(b, hx + side * 0.07f, hy, hz - 0.02f, hz + 0.02f, 0.030f, 0.030f, 10, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.HEADLIGHT)
                    // CSL Yellow Racing DRL blades
                    addSlimTrimBlade(b, hx, hy - 0.032f, hz - 0.025f, 0.32f, 0.015f, 0.028f, 1.0f, 0.82f, 0.18f, PbrMaterials.CHROME, EmissiveRoles.STEADY_FULL)
                    addSlimTrimBlade(b, hx + side * 0.14f, hy + 0.024f, hz - 0.015f, 0.075f, 0.014f, 0.025f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
                CarArchetype.AMG_GT_R -> {
                    // Photo 2 AMG ONE: sleek swept teardrop housing + 3 distinct LED projector dots + upper eyebrow blade
                    val hx = side * hw * 0.64f
                    val hz = -hl + 0.18f
                    val hy = 0.46f + noseDrop
                    addRecessedIntakeBucket(b, hx, hy, hz + 0.02f, 0.34f, 0.085f, 0.06f)
                    for (dot in -1..1) {
                        addEllipticalTubeZ(b, hx + dot * 0.075f, hy, hz - 0.025f + abs(dot) * 0.01f, hz + 0.015f, 0.024f, 0.022f, 10, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.HEADLIGHT)
                    }
                    addSlimTrimBlade(b, hx, hy + 0.034f, hz - 0.02f, 0.30f, 0.012f, 0.025f, 0.92f, 0.97f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.STEADY_FULL)
                    addSlimTrimBlade(b, hx + side * 0.13f, hy - 0.028f, hz - 0.015f, 0.08f, 0.014f, 0.025f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
                CarArchetype.LAMBO_REVUELTO -> {
                    val hx = side * hw * 0.66f
                    val hz = -hl + 0.19f
                    val hy = 0.33f + noseDrop
                    addRecessedIntakeBucket(b, hx, hy, hz + 0.01f, 0.32f, 0.08f, 0.06f)
                    addSlimTrimBlade(b, hx, hy, hz - 0.02f, 0.22f, 0.018f, 0.03f, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.HEADLIGHT)
                    addSlimTrimBlade(b, hx + side * 0.11f, hy + 0.032f, hz - 0.015f, 0.11f, 0.016f, 0.03f, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.STEADY_FULL)
                    addSlimTrimBlade(b, hx + side * 0.11f, hy - 0.032f, hz - 0.015f, 0.11f, 0.016f, 0.03f, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.STEADY_FULL)
                    addSlimTrimBlade(b, hx + side * 0.14f, hy, hz - 0.015f, 0.055f, 0.016f, 0.03f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
                CarArchetype.PORSCHE_911_GT3 -> {
                    val hx = side * hw * 0.71f
                    val hz = -hl + 0.28f
                    val hy = 0.61f + noseDrop
                    addEllipticalTubeZ(b, hx, hy, hz - 0.03f, hz + 0.04f, 0.105f, 0.105f, 14, 0.04f, 0.04f, 0.06f, PbrMaterials.INTERIOR)
                    addEllipticalTubeZ(b, hx, hy, hz - 0.045f, hz - 0.005f, 0.058f, 0.058f, 12, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.HEADLIGHT)
                    addSlimTrimBlade(b, hx, 0.33f + noseDrop, -hl + 0.12f, 0.22f, 0.018f, 0.04f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
                else -> {
                    // Ferrari SF90 & Hyperion Jesko sleek swept blade headlights
                    val hx = side * hw * 0.66f
                    val hz = -hl + 0.18f
                    val hy = 0.44f + noseDrop
                    addRecessedIntakeBucket(b, hx, hy, hz + 0.01f, 0.32f, 0.075f, 0.06f)
                    addEllipticalTubeZ(b, hx - side * 0.05f, hy, hz - 0.02f, hz + 0.02f, 0.030f, 0.026f, 10, 0.95f, 0.98f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.HEADLIGHT)
                    addSlimTrimBlade(b, hx, hy - 0.026f, hz - 0.02f, 0.30f, 0.014f, 0.028f, 0.92f, 0.97f, 1.0f, PbrMaterials.CHROME, EmissiveRoles.STEADY_FULL)
                    addSlimTrimBlade(b, hx + side * 0.13f, hy + 0.024f, hz - 0.015f, 0.07f, 0.014f, 0.025f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
        }
    }

    private fun addRecessedTaillights(b: PbrMeshBuilder, arch: CarArchetype, hw: Float, hl: Float, w: Float) {
        when (arch) {
            CarArchetype.AMG_GT_R -> {
                // Photo 1 AMG ONE: Triple horizontal stacked crimson OLED blades per side
                for (side in floatArrayOf(-1f, 1f)) {
                    for (seg in -1..1) {
                        addSlimTrimBlade(b, side * hw * (0.64f + seg * 0.09f), 0.62f, hl - 0.012f, 0.07f, 0.024f, 0.035f, 1.0f, 0.06f, 0.08f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    }
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    addSlimTrimBlade(b, side * hw * 0.72f, 0.57f, hl - 0.012f, 0.14f, 0.018f, 0.03f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
            CarArchetype.HYPER_JESKO -> {
                // Photo 5 White Jesko: Sculpted recessed wide crimson LED blade pods flanking rear deck
                for (side in floatArrayOf(-1f, 1f)) {
                    addSlimTrimBlade(b, side * hw * 0.68f, 0.62f, hl - 0.015f, 0.34f, 0.034f, 0.045f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    addSlimTrimBlade(b, side * hw * 0.74f, 0.57f, hl - 0.012f, 0.15f, 0.018f, 0.035f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
            CarArchetype.FERRARI_SF90 -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    for (off in floatArrayOf(0.54f, 0.76f)) {
                        addSlimTrimBlade(b, side * hw * off, 0.61f, hl - 0.01f, 0.14f, 0.07f, 0.045f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    }
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    addSlimTrimBlade(b, side * hw * 0.80f, 0.53f, hl - 0.01f, 0.13f, 0.018f, 0.035f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
            CarArchetype.LAMBO_REVUELTO -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    val tx = side * hw * 0.68f
                    addSlimTrimBlade(b, tx, 0.63f, hl - 0.01f, 0.26f, 0.024f, 0.045f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    addSlimTrimBlade(b, tx + side * 0.11f, 0.67f, hl - 0.01f, 0.13f, 0.022f, 0.045f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    addSlimTrimBlade(b, tx + side * 0.11f, 0.59f, hl - 0.01f, 0.13f, 0.022f, 0.045f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    addSlimTrimBlade(b, tx, 0.52f, hl - 0.01f, 0.13f, 0.018f, 0.035f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                addSlimTrimBlade(b, 0f, 0.60f, hl - 0.015f, w * 0.86f, 0.030f, 0.042f, 1.0f, 0.04f, 0.06f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                for (side in floatArrayOf(-1f, 1f)) {
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    addSlimTrimBlade(b, side * hw * 0.76f, 0.55f, hl - 0.01f, 0.15f, 0.018f, 0.035f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
            CarArchetype.BMW_M4_GT -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    addSlimTrimBlade(b, side * hw * 0.66f, 0.65f, hl - 0.012f, 0.34f, 0.038f, 0.045f, 1.0f, 0.05f, 0.09f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    addSlimTrimBlade(b, side * hw * 0.82f, 0.69f, hl - 0.012f, 0.035f, 0.09f, 0.045f, 1.0f, 0.05f, 0.09f, PbrMaterials.CHROME, EmissiveRoles.BRAKE_LIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    addSlimTrimBlade(b, side * hw * 0.76f, 0.58f, hl - 0.012f, 0.15f, 0.018f, 0.035f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, indRole)
                }
            }
        }
    }

    private fun addEllipticalTubeZ(
        b: PbrMeshBuilder,
        cx: Float, cy: Float, z0: Float, z1: Float,
        rx: Float, ry: Float, segs: Int,
        r: Float, g: Float, blue: Float,
        materialId: Float,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        val grid = Array(2) { row ->
            val z = if (row == 0) z0 else z1
            Array(segs + 1) { col ->
                val ang = (col.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
                GridPoint(
                    x = cx + cos(ang) * rx,
                    y = cy + sin(ang) * ry,
                    z = z,
                    u = col.toFloat() / segs.toFloat(),
                    v = row.toFloat(),
                    r = r, g = g, b = blue,
                    ao = 0.9f
                )
            }
        }
        b.addSmoothGrid(grid, materialId, emissiveRole = emissiveRole, flipWinding = true)
    }

    fun buildWheelMesh(rimStyle: RimStyle): PbrGpuMesh {
        val b = PbrMeshBuilder(20480)
        val outerR = 0.355f
        val rimR = 0.268f
        val hubR = 0.068f
        val halfW = 0.148f
        val segs = 36

        // Low-profile sculpted Michelin/Pirelli tire carcass
        val tireProfile = listOf(
            Pair(-halfW * 0.88f, rimR),
            Pair(-halfW * 0.98f, rimR + 0.035f),
            Pair(-halfW * 0.96f, outerR - 0.018f),
            Pair(-halfW * 0.78f, outerR),
            Pair(0f, outerR),
            Pair(halfW * 0.78f, outerR),
            Pair(halfW * 0.96f, outerR - 0.018f),
            Pair(halfW * 0.98f, rimR + 0.035f),
            Pair(halfW * 0.88f, rimR)
        )
        val tireGrid = Array(segs + 1) { sIdx ->
            val a = (sIdx.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
            val cosA = cos(a)
            val sinA = sin(a)
            Array(tireProfile.size) { pIdx ->
                val (px, rad) = tireProfile[pIdx]
                GridPoint(
                    x = px,
                    y = cosA * rad,
                    z = sinA * rad,
                    u = pIdx.toFloat() / (tireProfile.size - 1),
                    v = (sIdx.toFloat() / segs.toFloat()) * 2f,
                    r = 0.11f, g = 0.12f, b = 0.14f,
                    ao = if (pIdx == 0 || pIdx == tireProfile.lastIndex) 0.45f else 0.95f
                )
            }
        }
        b.addSmoothGrid(tireGrid, materialId = PbrMaterials.RUBBER, flipWinding = false)

        val (rimRCol, rimGCol, rimBCol, spokeCount) = when (rimStyle) {
            RimStyle.CARBON_AERO -> listOf(0.20f, 0.22f, 0.26f, 10f)
            RimStyle.NEON_FORGED -> listOf(0.84f, 0.88f, 0.95f, 5f)
            RimStyle.GOLD_MESH -> listOf(0.82f, 0.65f, 0.28f, 7f)
            RimStyle.TITAN_SPLIT -> listOf(0.68f, 0.72f, 0.78f, 5f)
        }
        val spokes = spokeCount.toInt()
        val spokeMat = if (rimStyle == RimStyle.CARBON_AERO) PbrMaterials.CARBON else PbrMaterials.CHROME

        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs.toFloat()) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            // Deep-dish inner forged alloy barrel
            for (side in floatArrayOf(-1f, 1f)) {
                val xOut = side * halfW * 0.90f
                val xIn = side * halfW * 0.56f
                if (side > 0) {
                    b.addQuad(
                        xOut, c0 * rimR, s0 * rimR, 0f, 0f,
                        xOut, c1 * rimR, s1 * rimR, 1f, 0f,
                        xIn, c1 * (rimR - 0.022f), s1 * (rimR - 0.022f), 1f, 1f,
                        xIn, c0 * (rimR - 0.022f), s0 * (rimR - 0.022f), 0f, 1f,
                        0.82f, 0.85f, 0.90f, PbrMaterials.CHROME, aoBottom = 0.95f, aoTop = 0.68f
                    )
                } else {
                    b.addQuad(
                        xOut, c1 * rimR, s1 * rimR, 0f, 0f,
                        xOut, c0 * rimR, s0 * rimR, 1f, 0f,
                        xIn, c0 * (rimR - 0.022f), s0 * (rimR - 0.022f), 1f, 1f,
                        xIn, c1 * (rimR - 0.022f), s1 * (rimR - 0.022f), 0f, 1f,
                        0.82f, 0.85f, 0.90f, PbrMaterials.CHROME, aoBottom = 0.95f, aoTop = 0.68f
                    )
                }
            }

            // Cross-drilled Carbon-Ceramic Brake Disc Rotor
            val rotorR = 0.215f
            val rx = 0.020f
            val rotorShade = if (i % 2 == 0) 0.54f else 0.38f
            b.addTri(rx, 0f, 0f, 0.5f, 0.5f, rx, c0 * rotorR, s0 * rotorR, 1f, 0f, rx, c1 * rotorR, s1 * rotorR, 1f, 1f, rotorShade, rotorShade, rotorShade + 0.03f, PbrMaterials.CHROME, 0.5f, 0.88f, 0.88f)
            b.addTri(-rx, 0f, 0f, 0.5f, 0.5f, -rx, c1 * rotorR, s1 * rotorR, 1f, 0f, -rx, c0 * rotorR, s0 * rotorR, 1f, 1f, rotorShade, rotorShade, rotorShade + 0.03f, PbrMaterials.CHROME, 0.5f, 0.88f, 0.88f)
        }

        // Concave Y-Split Forged Spokes / AMG Aero-Fan Blades
        for (k in 0 until spokes) {
            val baseAng = (k.toFloat() / spokes.toFloat()) * (2f * PI.toFloat())
            val isSplitY = rimStyle != RimStyle.CARBON_AERO
            val branchOffsets = if (isSplitY) floatArrayOf(-0.15f, 0.15f) else floatArrayOf(0f)
            for (branch in branchOffsets) {
                val rIn = hubR * 0.92f
                val rOut = rimR - 0.012f
                val angIn = baseAng
                val angOut = baseAng + branch
                val wIn = if (rimStyle == RimStyle.CARBON_AERO) 0.14f else 0.068f
                val wOut = if (rimStyle == RimStyle.CARBON_AERO) 0.16f else 0.044f

                val caIn0 = cos(angIn - wIn); val saIn0 = sin(angIn - wIn)
                val caIn1 = cos(angIn + wIn); val saIn1 = sin(angIn + wIn)
                val caOut0 = cos(angOut - wOut); val saOut0 = sin(angOut - wOut)
                val caOut1 = cos(angOut + wOut); val saOut1 = sin(angOut + wOut)

                for (side in floatArrayOf(-1f, 1f)) {
                    val xHub = side * halfW * 0.58f
                    val xRim = side * halfW * 0.88f
                    if (side > 0) {
                        b.addQuad(
                            xHub, caIn0 * rIn, saIn0 * rIn, 0f, 0f,
                            xRim, caOut0 * rOut, saOut0 * rOut, 0f, 1f,
                            xRim, caOut1 * rOut, saOut1 * rOut, 1f, 1f,
                            xHub, caIn1 * rIn, saIn1 * rIn, 1f, 0f,
                            rimRCol, rimGCol, rimBCol, spokeMat, aoBottom = 0.68f, aoTop = 1f
                        )
                    } else {
                        b.addQuad(
                            xHub, caIn1 * rIn, saIn1 * rIn, 0f, 0f,
                            xRim, caOut1 * rOut, saOut1 * rOut, 0f, 1f,
                            xRim, caOut0 * rOut, saOut0 * rOut, 1f, 1f,
                            xHub, caIn0 * rIn, saIn0 * rIn, 1f, 0f,
                            rimRCol, rimGCol, rimBCol, spokeMat, aoBottom = 0.68f, aoTop = 1f
                        )
                    }
                }
            }
        }

        // Forged Center-Lock Hub Cylinder + Anodized Nut Ring
        val hubGrid = Array(2) { r ->
            val x = if (r == 0) -halfW * 0.72f else halfW * 0.72f
            Array(13) { c ->
                val a = (c.toFloat() / 12f) * (2f * PI.toFloat())
                GridPoint(x, cos(a) * hubR, sin(a) * hubR, c / 12f, r.toFloat(), 0.14f, 0.16f, 0.20f, ao = 0.9f)
            }
        }
        b.addSmoothGrid(hubGrid, materialId = PbrMaterials.CHROME, flipWinding = true)

        val lockCol = if (rimStyle == RimStyle.GOLD_MESH) floatArrayOf(0.92f, 0.12f, 0.18f) else floatArrayOf(0.88f, 0.14f, 0.16f)
        val lockMat = if (rimStyle == RimStyle.NEON_FORGED) PbrMaterials.CHROME else PbrMaterials.CALIPER_OR_MARKING
        val lockEmissive = if (rimStyle == RimStyle.NEON_FORGED) 0.85f else EmissiveRoles.NONE
        val nutGrid = Array(2) { r ->
            val x = if (r == 0) -halfW * 0.80f else halfW * 0.80f
            Array(9) { c ->
                val a = (c.toFloat() / 8f) * (2f * PI.toFloat())
                val rr = hubR * 0.56f
                GridPoint(
                    x, cos(a) * rr, sin(a) * rr, c / 8f, r.toFloat(),
                    if (rimStyle == RimStyle.NEON_FORGED) 0f else lockCol[0],
                    if (rimStyle == RimStyle.NEON_FORGED) 0.92f else lockCol[1],
                    if (rimStyle == RimStyle.NEON_FORGED) 1f else lockCol[2],
                    ao = 1f
                )
            }
        }
        b.addSmoothGrid(nutGrid, materialId = lockMat, emissiveRole = lockEmissive, flipWinding = true)

        return b.build()
    }

    fun buildBrakeCaliperMesh(): PbrGpuMesh {
        // Curved 6-piston Brembo caliper arc hugging the 0.215m rotor
        val b = PbrMeshBuilder(1024)
        val rInner = 0.145f
        val rOuter = 0.228f
        val segs = 5
        val rows = 2
        for (side in floatArrayOf(-1f, 1f)) {
            val x = side * 0.056f
            val arc = Array(rows) { r ->
                val xOff = if (r == 0) -0.025f else 0.025f
                Array(segs + 1) { c ->
                    val ang = 0.55f + (c.toFloat() / segs) * 0.95f
                    val rad = if (r == 0) rInner else rOuter
                    GridPoint(
                        x = x + xOff,
                        y = cos(ang) * rad,
                        z = sin(ang) * rad,
                        u = c.toFloat() / segs,
                        v = r.toFloat(),
                        r = 0.92f, g = 0.14f, b = 0.12f,
                        ao = 0.82f + 0.18f * r
                    )
                }
            }
            b.addSmoothGrid(arc, materialId = PbrMaterials.CALIPER_OR_MARKING, flipWinding = side < 0f)
        }
        return b.build()
    }

    fun buildContactShadowMesh(width: Float, length: Float): PbrGpuMesh {
        val b = PbrMeshBuilder(256)
        val hw = width * 0.64f
        val hl = length * 0.56f
        b.addQuad(
            -hw, 0.042f, -hl, 0f, 0f,
            -hw, 0.042f, hl, 0f, 1f,
            hw, 0.042f, hl, 1f, 1f,
            hw, 0.042f, -hl, 1f, 0f,
            0f, 0f, 0f,
            PbrMaterials.SHADOW_AO_DECAL,
            aoBottom = 0.15f, aoTop = 0.15f,
            emissiveRole = EmissiveRoles.NONE
        )
        return b.build()
    }

    fun buildUnderglowPlaneMesh(width: Float, length: Float): PbrGpuMesh {
        val b = PbrMeshBuilder(256)
        val hw = width * 0.68f
        val hl = length * 0.56f
        b.addQuad(
            -hw, 0.048f, -hl, 0f, 0f,
            -hw, 0.048f, hl, 0f, 1f,
            hw, 0.048f, hl, 1f, 1f,
            hw, 0.048f, -hl, 1f, 0f,
            1f, 1f, 1f,
            PbrMaterials.SHADOW_AO_DECAL,
            emissiveRole = EmissiveRoles.STEADY_FULL
        )
        return b.build()
    }

    /**
     * Multi-ring tapered volumetric jet plume (UV.y = 0 at exhaust port -> 1 at tip for soft shader fade).
     */
    fun buildNitroConeMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(2048)
        val segs = 16
        val rings = listOf(
            Pair(0.00f, 0.056f),
            Pair(0.14f, 0.092f),
            Pair(0.36f, 0.074f),
            Pair(0.65f, 0.042f),
            Pair(1.00f, 0.004f)
        )
        val grid = Array(rings.size) { r ->
            val (rz, rad) = rings[r]
            Array(segs + 1) { c ->
                val a = (c.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
                GridPoint(
                    x = cos(a) * rad,
                    y = sin(a) * rad,
                    z = rz,
                    u = c.toFloat() / segs.toFloat(),
                    v = rz,
                    r = 1f, g = 1f, b = 1f,
                    ao = 1f
                )
            }
        }
        b.addSmoothGrid(grid, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL, flipWinding = true)
        return b.build()
    }

    /**
     * Smooth glowing exhaust Mach shock-diamond ring centered along +Z.
     */
    fun buildMachShockRingMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(1536)
        val segs = 18
        val rings = listOf(
            Pair(-0.04f, 0.022f),
            Pair(0.0f, 0.088f),
            Pair(0.05f, 0.026f)
        )
        val grid = Array(rings.size) { r ->
            val (rz, rad) = rings[r]
            Array(segs + 1) { c ->
                val a = (c.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
                GridPoint(
                    x = cos(a) * rad,
                    y = sin(a) * rad,
                    z = rz,
                    u = c.toFloat() / segs.toFloat(),
                    v = (r.toFloat() / (rings.size - 1)),
                    r = 1f, g = 1f, b = 1f,
                    ao = 1f
                )
            }
        }
        b.addSmoothGrid(grid, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL, flipWinding = true)
        return b.build()
    }

    /**
     * Soft radial billboard quad (UV 0..1 across X/Y) for realistic flame puffs & billowing drift smoke.
     */
    fun buildSoftParticleQuadMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(256)
        b.addQuad(
            -0.5f, -0.5f, 0f, 0f, 0f,
            -0.5f, 0.5f, 0f, 0f, 1f,
            0.5f, 0.5f, 0f, 1f, 1f,
            0.5f, -0.5f, 0f, 1f, 0f,
            1f, 1f, 1f,
            PbrMaterials.SHADOW_AO_DECAL,
            emissiveRole = EmissiveRoles.STEADY_FULL
        )
        return b.build()
    }

    /**
     * Velocity-aligned elongated needle streak for realistic hot metal & turbo sparks (replaces cubes).
     */
    fun buildSparkStreakMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(512)
        val r = 0.045f
        val zTail = -0.55f
        val zHead = 0.55f
        val zMid = 0.0f
        b.addTri(0f, r, zMid, 0.5f, 0.5f, r, 0f, zMid, 1f, 0.5f, 0f, 0f, zHead, 0.5f, 1f, 1f, 0.9f, 0.5f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        b.addTri(r, 0f, zMid, 0.5f, 0.5f, 0f, -r, zMid, 1f, 0.5f, 0f, 0f, zHead, 0.5f, 1f, 1f, 0.9f, 0.5f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        b.addTri(0f, -r, zMid, 0.5f, 0.5f, -r, 0f, zMid, 1f, 0.5f, 0f, 0f, zHead, 0.5f, 1f, 1f, 0.9f, 0.5f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        b.addTri(-r, 0f, zMid, 0.5f, 0.5f, 0f, r, zMid, 1f, 0.5f, 0f, 0f, zHead, 0.5f, 1f, 1f, 0.9f, 0.5f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)

        b.addTri(r, 0f, zMid, 0.5f, 0.5f, 0f, r, zMid, 1f, 0.5f, 0f, 0f, zTail, 0.5f, 0f, 1f, 0.6f, 0.2f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        b.addTri(0f, -r, zMid, 0.5f, 0.5f, r, 0f, zMid, 1f, 0.5f, 0f, 0f, zTail, 0.5f, 0f, 1f, 0.6f, 0.2f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        b.addTri(-r, 0f, zMid, 0.5f, 0.5f, 0f, -r, zMid, 1f, 0.5f, 0f, 0f, zTail, 0.5f, 0f, 1f, 0.6f, 0.2f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        b.addTri(0f, r, zMid, 0.5f, 0.5f, -r, 0f, zMid, 1f, 0.5f, 0f, 0f, zTail, 0.5f, 0f, 1f, 0.6f, 0.2f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        return b.build()
    }

    fun buildSkidQuadMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(128)
        b.addQuad(
            -0.5f, 0f, 0f, 0f, 0f,
            -0.5f, 0f, 1f, 0f, 1f,
            0.5f, 0f, 1f, 1f, 1f,
            0.5f, 0f, 0f, 1f, 0f,
            0.05f, 0.05f, 0.06f,
            PbrMaterials.SHADOW_AO_DECAL,
            emissiveRole = EmissiveRoles.NONE
        )
        return b.build()
    }
}
