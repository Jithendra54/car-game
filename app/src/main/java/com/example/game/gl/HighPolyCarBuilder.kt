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
        BMW_M4_GT,       // apex_volt: tall kidney grilles, power-dome hood, Hofmeister kink, L-blade taillights, quad staggered exhaust
        AMG_GT_R,        // valkyrie_gt: long front-mid hood, Panamericana vertical-slat grille, muscular haunches, dual-tier carbon wing
        FERRARI_SF90,    // spectre_neon: low F1 nose bridge, carved side intakes, glass twin-turbo V8 bay, quad square taillights, high central twin exhaust
        LAMBO_REVUELTO,  // phantom_m9: razor origami wedge, Y-DRLs & Y-taillights, hexagonal vents, slatted V12 deck, high hex exhaust
        PORSCHE_911_GT3, // aether_v12: raised rounded fender barrels, frog-eye headlights, fastback 911 roof, swan-neck wing, full lightbar
        HYPER_JESKO      // zenith_hyperion: fighter canopy, roof snorkel scoop, dihedral hypercar wing, tri-fin diffuser, central megaphone exhaust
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

    private fun buildStations(arch: CarArchetype, noseDrop: Float): List<BodyStation> = when (arch) {
        CarArchetype.BMW_M4_GT -> listOf(
            // Upright muscular Bavarian GT coupe with prominent tall nose & sculpted hood power dome
            BodyStation(-1.00f, 0.80f, 0.17f, 0.48f + noseDrop, 0.45f + noseDrop, 0.00f, 0.00f, 0.80f),
            BodyStation(-0.94f, 0.90f, 0.16f, 0.56f + noseDrop, 0.55f + noseDrop, 0.00f, 0.03f, 0.86f),
            BodyStation(-0.84f, 0.97f, 0.16f, 0.65f + noseDrop, 0.66f + noseDrop, 0.01f, 0.06f, 0.92f),
            BodyStation(-0.68f, 1.02f, 0.16f, 0.72f, 0.74f, 0.00f, 0.11f, 0.97f),
            BodyStation(-0.52f, 1.01f, 0.16f, 0.75f, 0.76f, 0.01f, 0.10f, 1.00f),
            BodyStation(-0.34f, 0.96f, 0.15f, 0.76f, 0.74f, 0.05f, 0.02f, 0.97f),
            BodyStation(-0.10f, 0.95f, 0.15f, 0.77f, 0.75f, 0.06f, 0.00f, 0.96f),
            BodyStation(0.16f, 0.97f, 0.15f, 0.79f, 0.76f, 0.05f, 0.03f, 0.97f),
            BodyStation(0.42f, 1.03f, 0.16f, 0.83f, 0.79f, 0.01f, 0.10f, 0.99f),
            BodyStation(0.62f, 1.04f, 0.17f, 0.84f, 0.80f, 0.00f, 0.12f, 1.00f),
            BodyStation(0.78f, 1.00f, 0.19f, 0.82f, 0.79f, 0.00f, 0.06f, 0.96f),
            BodyStation(0.91f, 0.95f, 0.24f, 0.80f, 0.79f, 0.00f, 0.01f, 0.92f),
            BodyStation(0.99f, 0.89f, 0.28f, 0.79f, 0.78f, 0.00f, 0.00f, 0.88f)
        )
        CarArchetype.AMG_GT_R -> listOf(
            // Iconic long front-mid hood, deep wide Panamericana nose & broad rear haunches
            BodyStation(-1.02f, 0.78f, 0.15f, 0.38f + noseDrop, 0.36f + noseDrop, 0.00f, 0.00f, 0.78f),
            BodyStation(-0.93f, 0.91f, 0.15f, 0.50f + noseDrop, 0.49f + noseDrop, 0.01f, 0.05f, 0.87f),
            BodyStation(-0.78f, 1.01f, 0.15f, 0.64f + noseDrop, 0.62f + noseDrop, 0.00f, 0.12f, 0.96f),
            BodyStation(-0.58f, 1.04f, 0.15f, 0.73f, 0.70f, 0.00f, 0.15f, 1.00f),
            BodyStation(-0.34f, 0.99f, 0.14f, 0.74f, 0.72f, 0.04f, 0.05f, 0.97f),
            BodyStation(-0.08f, 0.95f, 0.14f, 0.74f, 0.73f, 0.09f, 0.00f, 0.95f),
            BodyStation(0.18f, 0.97f, 0.14f, 0.78f, 0.74f, 0.08f, 0.03f, 0.96f),
            BodyStation(0.42f, 1.04f, 0.15f, 0.85f, 0.78f, 0.02f, 0.13f, 0.99f),
            BodyStation(0.64f, 1.08f, 0.16f, 0.88f, 0.80f, 0.00f, 0.18f, 1.00f),
            BodyStation(0.80f, 1.03f, 0.19f, 0.84f, 0.78f, 0.00f, 0.09f, 0.96f),
            BodyStation(0.93f, 0.96f, 0.25f, 0.78f, 0.75f, 0.00f, 0.02f, 0.91f),
            BodyStation(1.00f, 0.90f, 0.31f, 0.74f, 0.72f, 0.00f, 0.00f, 0.87f)
        )
        CarArchetype.FERRARI_SF90 -> listOf(
            // Cab-forward sculpted Italian mid-engine body with sunken central hood channel & dramatic rear haunches
            BodyStation(-1.02f, 0.72f, 0.14f, 0.28f + noseDrop, 0.25f + noseDrop, 0.00f, 0.00f, 0.77f),
            BodyStation(-0.92f, 0.88f, 0.14f, 0.43f + noseDrop, 0.36f + noseDrop, 0.01f, 0.05f, 0.86f),
            BodyStation(-0.76f, 1.01f, 0.14f, 0.64f + noseDrop, 0.49f + noseDrop, 0.00f, 0.13f, 0.96f),
            BodyStation(-0.58f, 1.04f, 0.14f, 0.71f, 0.56f, 0.00f, 0.14f, 1.00f),
            BodyStation(-0.38f, 0.95f, 0.13f, 0.69f, 0.60f, 0.09f, 0.03f, 0.95f),
            BodyStation(-0.14f, 0.89f, 0.13f, 0.70f, 0.64f, 0.20f, 0.00f, 0.91f), // Carved air curtain waist
            BodyStation(0.12f, 0.95f, 0.13f, 0.77f, 0.68f, 0.16f, 0.04f, 0.95f),
            BodyStation(0.38f, 1.05f, 0.14f, 0.86f, 0.72f, 0.05f, 0.14f, 0.99f),
            BodyStation(0.62f, 1.08f, 0.15f, 0.89f, 0.73f, 0.00f, 0.18f, 1.00f),
            BodyStation(0.80f, 1.02f, 0.19f, 0.84f, 0.72f, 0.00f, 0.08f, 0.96f),
            BodyStation(0.93f, 0.96f, 0.27f, 0.77f, 0.70f, 0.00f, 0.02f, 0.91f),
            BodyStation(1.01f, 0.90f, 0.34f, 0.72f, 0.68f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.LAMBO_REVUELTO -> listOf(
            // Razor-low sharp Lamborghini wedge nose, wide hexagonal side intakes & high tail deck
            BodyStation(-1.04f, 0.70f, 0.13f, 0.21f + noseDrop, 0.19f + noseDrop, 0.00f, 0.00f, 0.76f),
            BodyStation(-0.94f, 0.86f, 0.13f, 0.33f + noseDrop, 0.30f + noseDrop, 0.01f, 0.03f, 0.84f),
            BodyStation(-0.78f, 0.98f, 0.13f, 0.50f + noseDrop, 0.45f + noseDrop, 0.01f, 0.09f, 0.92f),
            BodyStation(-0.60f, 1.04f, 0.13f, 0.64f, 0.56f, 0.00f, 0.13f, 0.98f),
            BodyStation(-0.38f, 0.98f, 0.13f, 0.69f, 0.62f, 0.09f, 0.04f, 0.95f),
            BodyStation(-0.14f, 0.91f, 0.13f, 0.73f, 0.66f, 0.21f, 0.00f, 0.91f),
            BodyStation(0.12f, 0.97f, 0.13f, 0.79f, 0.71f, 0.16f, 0.04f, 0.95f),
            BodyStation(0.38f, 1.06f, 0.14f, 0.86f, 0.76f, 0.05f, 0.12f, 0.99f),
            BodyStation(0.62f, 1.08f, 0.15f, 0.88f, 0.78f, 0.00f, 0.16f, 1.00f),
            BodyStation(0.82f, 1.03f, 0.20f, 0.85f, 0.77f, 0.00f, 0.06f, 0.96f),
            BodyStation(0.95f, 0.97f, 0.28f, 0.80f, 0.75f, 0.00f, 0.01f, 0.90f),
            BodyStation(1.02f, 0.93f, 0.35f, 0.76f, 0.73f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.PORSCHE_911_GT3 -> listOf(
            // Unmistakable 911 silhouette: low central trunk between raised rounded front fender barrels + wide hip rear
            BodyStation(-0.98f, 0.74f, 0.16f, 0.35f + noseDrop, 0.28f + noseDrop, 0.00f, 0.02f, 0.78f),
            BodyStation(-0.88f, 0.89f, 0.15f, 0.56f + noseDrop, 0.39f + noseDrop, 0.01f, 0.08f, 0.88f),
            BodyStation(-0.72f, 0.99f, 0.15f, 0.73f, 0.50f, 0.00f, 0.14f, 0.96f), // High raised 911 headlight fender barrels
            BodyStation(-0.54f, 1.02f, 0.15f, 0.75f, 0.56f, 0.00f, 0.14f, 1.00f),
            BodyStation(-0.32f, 0.95f, 0.14f, 0.73f, 0.62f, 0.05f, 0.03f, 0.96f),
            BodyStation(-0.08f, 0.93f, 0.14f, 0.74f, 0.67f, 0.07f, 0.00f, 0.95f),
            BodyStation(0.18f, 0.97f, 0.14f, 0.79f, 0.71f, 0.05f, 0.04f, 0.96f),
            BodyStation(0.44f, 1.05f, 0.15f, 0.85f, 0.75f, 0.01f, 0.13f, 0.99f),
            BodyStation(0.66f, 1.07f, 0.17f, 0.87f, 0.77f, 0.00f, 0.16f, 1.00f),
            BodyStation(0.83f, 1.01f, 0.20f, 0.81f, 0.75f, 0.00f, 0.08f, 0.95f),
            BodyStation(0.94f, 0.94f, 0.25f, 0.74f, 0.72f, 0.00f, 0.02f, 0.90f),
            BodyStation(1.00f, 0.87f, 0.30f, 0.69f, 0.68f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.HYPER_JESKO -> listOf(
            // Megacar teardrop: dramatic front fender pods, deep Venturi undercut, wide rear deck
            BodyStation(-1.02f, 0.76f, 0.14f, 0.33f + noseDrop, 0.24f + noseDrop, 0.02f, 0.02f, 0.78f),
            BodyStation(-0.92f, 0.92f, 0.14f, 0.52f + noseDrop, 0.34f + noseDrop, 0.02f, 0.09f, 0.88f),
            BodyStation(-0.76f, 1.04f, 0.14f, 0.72f, 0.44f, 0.00f, 0.17f, 0.97f),
            BodyStation(-0.58f, 1.07f, 0.14f, 0.77f, 0.51f, 0.00f, 0.19f, 1.00f),
            BodyStation(-0.38f, 0.96f, 0.13f, 0.73f, 0.58f, 0.13f, 0.05f, 0.95f),
            BodyStation(-0.14f, 0.88f, 0.13f, 0.73f, 0.64f, 0.23f, 0.00f, 0.90f),
            BodyStation(0.12f, 0.94f, 0.13f, 0.80f, 0.69f, 0.19f, 0.04f, 0.94f),
            BodyStation(0.38f, 1.05f, 0.14f, 0.87f, 0.74f, 0.06f, 0.14f, 0.99f),
            BodyStation(0.62f, 1.09f, 0.15f, 0.90f, 0.76f, 0.00f, 0.19f, 1.00f),
            BodyStation(0.81f, 1.03f, 0.19f, 0.84f, 0.74f, 0.00f, 0.09f, 0.96f),
            BodyStation(0.94f, 0.96f, 0.27f, 0.76f, 0.71f, 0.00f, 0.02f, 0.91f),
            BodyStation(1.01f, 0.89f, 0.34f, 0.70f, 0.68f, 0.00f, 0.00f, 0.86f)
        )
    }

    fun buildCarChassisMesh(spec: CarSpec): PbrGpuMesh {
        val b = PbrMeshBuilder(56000)
        val arch = archetypeFor(spec.id)
        val l = spec.bodyLength
        val w = spec.bodyWidth
        val hl = l * 0.5f
        val hw = w * 0.5f
        val paint = parseHexColor(spec.defaultPaintHex)
        val pr = paint[0]; val pg = paint[1]; val pb = paint[2]

        val zFrontAxle = -hl * 0.62f
        val zRearAxle = hl * 0.60f
        val noseDrop = (1f - spec.noseSlant) * 0.06f
        val stations = buildStations(arch, noseDrop)

        val crossSteps = 22
        val bodyGrid = Array(stations.size) { r ->
            val st = stations[r]
            val z = st.zNorm * hl

            val dFront = abs(z - zFrontAxle)
            val dRear = abs(z - zRearAxle)
            val frontArchLift = if (dFront < 0.43f) sqrt((0.43f * 0.43f - dFront * dFront).coerceAtLeast(0f)) * 0.97f else 0f
            val rearArchLift = if (dRear < 0.46f) sqrt((0.46f * 0.46f - dRear * dRear).coerceAtLeast(0f)) * 0.98f else 0f
            val archLift = max(frontArchLift, rearArchLift)

            Array(crossSteps + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / crossSteps.toFloat())
                val absS = abs(s)
                val signS = if (s < 0f) -1f else if (s > 0f) 1f else 0f

                val sideProfile = when {
                    absS <= 0.60f -> absS / 0.60f * 0.84f
                    else -> 0.84f + sin(((absS - 0.60f) / 0.40f) * PI.toFloat() * 0.56f) * 0.16f
                }
                val scoopMask = ((absS - 0.64f) / 0.30f).coerceIn(0f, 1f)
                val x = signS * hw * (st.halfWidth + st.fenderFlare * sideProfile - st.scoopDepth * scoopMask) * sideProfile

                val y: Float = if (absS >= 0.60f) {
                    val sideT = ((1f - absS) / 0.40f).coerceIn(0f, 1f)
                    val baseBottom = st.sillY + archLift
                    val curve = sideT.pow(0.56f)
                    baseBottom + (st.beltY - baseBottom) * curve
                } else {
                    val centerT = (absS / 0.60f).coerceIn(0f, 1f)
                    val ridge = centerT * centerT * (3f - 2f * centerT)
                    st.centerY + (st.beltY - st.centerY) * ridge
                }

                val vertAo = st.aoFactor * if (absS > 0.88f) 0.70f else 1.0f

                GridPoint(
                    x = x, y = y, z = z,
                    u = (s * 0.5f + 0.5f) * 2f,
                    v = (st.zNorm * 0.5f + 0.5f) * 4f,
                    r = pr, g = pg, b = pb,
                    ao = vertAo
                )
            }
        }
        b.addSmoothGrid(bodyGrid, materialId = PbrMaterials.PAINT)

        // Marque-Specific Front Fascia, Grilles, Splitters & Hood Sculpting
        when (arch) {
            CarArchetype.BMW_M4_GT -> {
                // Iconic Dual Tall M4 Kidney Grilles with Gloss Frame + Horizontal M-Slats + Lower Bumper Intakes
                for (side in floatArrayOf(-1f, 1f)) {
                    val gx = side * 0.21f
                    b.addBox(gx, 0.33f + noseDrop, -hl + 0.02f, 0.32f, 0.30f, 0.09f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                    b.addBox(gx, 0.33f + noseDrop, -hl + 0.005f, 0.25f, 0.24f, 0.08f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)
                    for (slat in -2..2) {
                        b.addBox(gx, 0.33f + noseDrop + slat * 0.046f, -hl - 0.02f, 0.24f, 0.018f, 0.04f, 0.14f, 0.16f, 0.18f, PbrMaterials.CHROME)
                    }
                    // Outboard vertical air curtains
                    b.addBox(side * hw * 0.66f, 0.26f + noseDrop, -hl + 0.07f, 0.26f, 0.15f, 0.10f, 0.04f, 0.04f, 0.06f, PbrMaterials.INTERIOR)
                    // Twin sculpted hood power-dome creases
                    b.addBox(side * 0.20f, 0.68f, -hl * 0.56f, 0.16f, 0.045f, hl * 0.52f, pr, pg, pb, PbrMaterials.PAINT)
                }
                // Carbon front chin splitter + M-stripe motorsport accent
                b.addBox(0f, 0.135f, -hl + 0.18f, w * 1.02f, 0.038f, 0.44f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(-0.18f, 0.145f, -hl - 0.03f, 0.16f, 0.025f, 0.04f, 0.05f, 0.55f, 1.0f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0f, 0.145f, -hl - 0.03f, 0.16f, 0.025f, 0.04f, 0.12f, 0.18f, 0.72f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0.18f, 0.145f, -hl - 0.03f, 0.16f, 0.025f, 0.04f, 0.92f, 0.12f, 0.18f, PbrMaterials.CALIPER_OR_MARKING)
            }
            CarArchetype.AMG_GT_R -> {
                // Wide Panamericana Vertical-Slat Grille + Black Series Hood Cooling Vents + Front Canards
                b.addBox(0f, 0.28f + noseDrop, -hl + 0.01f, w * 0.56f, 0.21f, 0.12f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)
                b.addBox(0f, 0.39f + noseDrop, -hl + 0.01f, w * 0.58f, 0.028f, 0.11f, 0.14f, 0.16f, 0.18f, PbrMaterials.CARBON)
                for (slat in -4..4) {
                    b.addBox(slat * 0.105f, 0.28f + noseDrop, -hl - 0.03f, 0.022f, 0.19f, 0.04f, 0.80f, 0.84f, 0.90f, PbrMaterials.CHROME)
                }
                // Central recessed hood NACA vents
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * 0.28f, 0.65f, -hl * 0.44f, 0.24f, 0.03f, 0.32f, 0.06f, 0.07f, 0.09f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.04f, 0.25f, -hl + 0.18f, 0.045f, 0.16f, 0.34f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
                b.addBox(0f, 0.125f, -hl + 0.22f, w * 1.08f, 0.042f, 0.54f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON, uvScaleU = 4f, uvScaleV = 2f)
            }
            CarArchetype.FERRARI_SF90 -> {
                // Sculpted F1 nose wing bridge, dual side radiator ducts, twin central hood aero S-duct
                b.addBox(0f, 0.21f + noseDrop, -hl + 0.02f, w * 0.78f, 0.13f, 0.14f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)
                b.addBox(0f, 0.22f + noseDrop, -hl - 0.02f, w * 0.42f, 0.04f, 0.14f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(0f, 0.43f + noseDrop, -hl * 0.66f, w * 0.34f, 0.035f, 0.30f, 0.05f, 0.05f, 0.07f, PbrMaterials.INTERIOR)
                b.addBox(0f, 0.12f, -hl + 0.20f, w * 1.06f, 0.038f, 0.50f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                // Yellow Scuderia fender shield badges
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.99f, 0.62f, -hl * 0.38f, 0.025f, 0.08f, 0.07f, 0.98f, 0.82f, 0.08f, PbrMaterials.CALIPER_OR_MARKING)
                }
            }
            CarArchetype.LAMBO_REVUELTO -> {
                // Sharp stealth-fighter front carbon splitter + protruding angular fangs + recessed Y-intakes
                b.addBox(0f, 0.11f, -hl + 0.18f, w * 1.08f, 0.035f, 0.56f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, 0.20f + noseDrop, -hl + 0.02f, w * 0.84f, 0.11f, 0.14f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.54f, 0.19f + noseDrop, -hl - 0.01f, 0.06f, 0.13f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.04f, 0.21f, -hl + 0.18f, 0.045f, 0.16f, 0.38f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                // Wide GT3 RS front bumper radiator openings + hood twin NACA cooling slots + front arch louvers
                b.addBox(0f, 0.21f + noseDrop, -hl + 0.03f, w * 0.72f, 0.14f, 0.12f, 0.04f, 0.04f, 0.05f, PbrMaterials.INTERIOR)
                b.addBox(0f, 0.125f, -hl + 0.18f, w * 1.04f, 0.036f, 0.48f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * 0.22f, 0.47f + noseDrop, -hl * 0.62f, 0.18f, 0.03f, 0.28f, 0.06f, 0.06f, 0.08f, PbrMaterials.CARBON)
                    for (louv in 0..3) {
                        b.addBox(side * hw * 0.74f, 0.74f, zFrontAxle - 0.12f + louv * 0.085f, 0.18f, 0.022f, 0.042f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                    }
                }
            }
            CarArchetype.HYPER_JESKO -> {
                // Deep megacar active splitter + strut rods + twin aero canards + central nose air bridge
                b.addBox(0f, 0.23f, -hl + 0.04f, w * 0.72f, 0.16f, 0.12f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)
                b.addBox(0f, 0.12f, -hl + 0.24f, w * 1.12f, 0.042f, 0.58f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON, uvScaleU = 4f, uvScaleV = 2f)
                for (strutX in floatArrayOf(-0.28f, 0.28f)) {
                    b.addBox(strutX, 0.18f, -hl + 0.06f, 0.024f, 0.11f, 0.03f, 0.78f, 0.80f, 0.86f, PbrMaterials.CHROME)
                }
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 1.08f, 0.24f, -hl + 0.18f, 0.045f, 0.20f, 0.36f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.03f, 0.34f, -hl + 0.28f, 0.11f, 0.025f, 0.24f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
            }
        }

        // Side Rocker Skirts, Intake Strakes & Carbon Door Blades
        for (side in floatArrayOf(-1f, 1f)) {
            b.addBox(side * hw * 1.01f, 0.14f, 0f, 0.14f, 0.046f, l * 0.54f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON, uvScaleU = 2f, uvScaleV = 5f)
            if (arch == CarArchetype.FERRARI_SF90 || arch == CarArchetype.LAMBO_REVUELTO || arch == CarArchetype.HYPER_JESKO) {
                b.addBox(side * hw * 0.90f, 0.45f, hl * 0.14f, 0.09f, 0.36f, 0.18f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON)
                b.addBox(side * hw * 0.96f, 0.44f, hl * 0.02f, 0.04f, 0.05f, 0.56f, pr, pg, pb, PbrMaterials.PAINT)
            }
            if (arch == CarArchetype.AMG_GT_R || arch == CarArchetype.BMW_M4_GT) {
                // Front fender vertical aero gill trim behind front wheels
                b.addBox(side * hw * 0.97f, 0.48f, -hl * 0.32f, 0.035f, 0.22f, 0.14f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
            }
        }

        // Recessed Wheel-Well Arch Cavities + Flat Carbon Undertray
        for (axZ in floatArrayOf(zFrontAxle, zRearAxle)) {
            b.addBox(-hw * 0.78f, 0.44f, axZ, 0.35f, 0.50f, 0.82f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR, aoBottom = 0.4f)
            b.addBox(hw * 0.78f, 0.44f, axZ, 0.35f, 0.50f, 0.82f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR, aoBottom = 0.4f)
        }
        b.addBox(0f, 0.132f, 0f, w * 0.90f, 0.045f, l * 0.92f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)

        // Authentic Cabin Greenhouse Silhouette per Marque
        val cabinStations = when (arch) {
            CarArchetype.BMW_M4_GT -> listOf(
                Triple(-hl * 0.20f, 0.74f, 0.74f),
                Triple(-hl * 0.08f, 1.03f, 0.68f),
                Triple(hl * 0.08f, 1.22f, 0.64f),
                Triple(hl * 0.28f, 1.21f, 0.62f),
                Triple(hl * 0.50f, 1.03f, 0.58f),
                Triple(hl * 0.68f, 0.84f, 0.54f)
            )
            CarArchetype.AMG_GT_R -> listOf(
                // Classic setback cabin after long front-mid AMG hood
                Triple(-hl * 0.06f, 0.72f, 0.74f),
                Triple(hl * 0.06f, 0.99f, 0.66f),
                Triple(hl * 0.20f, 1.15f, 0.60f),
                Triple(hl * 0.38f, 1.12f, 0.56f),
                Triple(hl * 0.56f, 0.94f, 0.51f),
                Triple(hl * 0.72f, 0.80f, 0.46f)
            )
            CarArchetype.FERRARI_SF90 -> listOf(
                // Cab-forward exotic teardrop
                Triple(-hl * 0.40f, 0.60f, 0.72f),
                Triple(-hl * 0.24f, 0.92f, 0.64f),
                Triple(-hl * 0.04f, 1.07f, 0.57f),
                Triple(hl * 0.14f, 1.04f, 0.52f),
                Triple(hl * 0.36f, 0.88f, 0.44f),
                Triple(hl * 0.66f, 0.75f, 0.38f)
            )
            CarArchetype.LAMBO_REVUELTO -> listOf(
                // Sharp forward-swept Lamborghini fighter greenhouse
                Triple(-hl * 0.44f, 0.56f, 0.76f),
                Triple(-hl * 0.26f, 0.87f, 0.69f),
                Triple(-hl * 0.06f, 1.04f, 0.62f),
                Triple(hl * 0.16f, 1.02f, 0.57f),
                Triple(hl * 0.44f, 0.88f, 0.50f),
                Triple(hl * 0.74f, 0.77f, 0.44f)
            )
            CarArchetype.PORSCHE_911_GT3 -> listOf(
                // Iconic arched 911 fastback sweeping to the tail
                Triple(-hl * 0.30f, 0.64f, 0.72f),
                Triple(-hl * 0.14f, 0.98f, 0.65f),
                Triple(hl * 0.04f, 1.18f, 0.60f),
                Triple(hl * 0.24f, 1.15f, 0.56f),
                Triple(hl * 0.48f, 0.97f, 0.50f),
                Triple(hl * 0.74f, 0.79f, 0.44f)
            )
            CarArchetype.HYPER_JESKO -> listOf(
                Triple(-hl * 0.36f, 0.62f, 0.72f),
                Triple(-hl * 0.20f, 0.94f, 0.64f),
                Triple(-hl * 0.02f, 1.09f, 0.56f),
                Triple(hl * 0.16f, 1.05f, 0.52f),
                Triple(hl * 0.42f, 0.88f, 0.44f),
                Triple(hl * 0.74f, 0.75f, 0.38f)
            )
        }
        val canopyCols = 14
        val canopyGrid = Array(cabinStations.size) { r ->
            val (cz, cy, cWidthFrac) = cabinStations[r]
            Array(canopyCols + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / canopyCols.toFloat())
                val absS = abs(s)
                val x = s * hw * cWidthFrac
                val crownDrop = (absS * absS) * (cy - 0.66f) * 0.56f
                val y = (cy - crownDrop).coerceAtLeast(0.64f)
                GridPoint(
                    x = x, y = y, z = cz,
                    u = s * 0.5f + 0.5f,
                    v = r.toFloat() / cabinStations.lastIndex,
                    r = 0.04f, g = 0.07f, b = 0.12f,
                    ao = 0.95f
                )
            }
        }
        b.addSmoothGrid(canopyGrid, materialId = PbrMaterials.GLASS)

        // Roof Caps, Pillars, Exposed V8/V12 Engine Bays & Snorkels per Marque
        when (arch) {
            CarArchetype.BMW_M4_GT -> {
                // Double-bubble CFRP carbon roof + Hofmeister C-pillar trim
                b.addBox(0f, 1.21f, hl * 0.17f, w * 0.56f, 0.036f, l * 0.24f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.58f, 1.02f, hl * 0.48f, 0.06f, 0.08f, 0.48f, pr, pg, pb, PbrMaterials.PAINT)
                }
            }
            CarArchetype.AMG_GT_R -> {
                // Carbon roof panel + painted A/C pillars
                b.addBox(0f, 1.15f, hl * 0.28f, w * 0.52f, 0.035f, l * 0.19f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.54f, 0.96f, hl * 0.48f, 0.06f, 0.06f, 0.46f, pr, pg, pb, PbrMaterials.PAINT)
                }
            }
            CarArchetype.FERRARI_SF90 -> {
                // Painted roof cap + flying buttresses + Exposed Rosso Red Ferrari Twin-Turbo V8 Plenum
                b.addBox(0f, 1.06f, hl * 0.04f, w * 0.48f, 0.032f, l * 0.18f, pr, pg, pb, PbrMaterials.PAINT)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.52f, 0.92f, hl * 0.34f, 0.09f, 0.07f, 0.90f, pr, pg, pb, PbrMaterials.PAINT)
                }
                b.addBox(-0.15f, 0.77f, hl * 0.56f, 0.14f, 0.065f, 0.54f, 0.88f, 0.08f, 0.10f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0.15f, 0.77f, hl * 0.56f, 0.14f, 0.065f, 0.54f, 0.88f, 0.08f, 0.10f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0f, 0.80f, hl * 0.56f, 0.12f, 0.055f, 0.50f, 0.82f, 0.84f, 0.88f, PbrMaterials.CHROME)
            }
            CarArchetype.LAMBO_REVUELTO -> {
                // Roof spine + hexagonal stepped engine deck louvers + exposed gold/bronze V12 intake struts
                b.addBox(0f, 1.04f, 0f, w * 0.30f, 0.032f, l * 0.20f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (louver in 0..5) {
                    val lz = hl * (0.28f + louver * 0.095f)
                    b.addBox(0f, 0.94f - louver * 0.032f, lz, w * 0.48f, 0.024f, 0.065f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON)
                }
                b.addBox(0f, 0.82f, hl * 0.54f, 0.24f, 0.05f, 0.48f, 0.85f, 0.68f, 0.26f, PbrMaterials.CHROME)
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                // Roof dual aero vanes + rear slatted cooling deck grille
                b.addBox(0f, 1.18f, hl * 0.12f, w * 0.54f, 0.035f, l * 0.20f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.44f, 1.20f, hl * 0.12f, 0.025f, 0.045f, l * 0.22f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
                for (louver in 0..3) {
                    b.addBox(0f, 0.81f, hl * (0.56f + louver * 0.07f), w * 0.52f, 0.022f, 0.04f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.HYPER_JESKO -> {
                // Roof snorkel air intake + carbon dorsal spine + engine deck louvers
                b.addBox(0f, 1.16f, hl * 0.02f, 0.32f, 0.16f, 0.56f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, 1.17f, -hl * 0.09f, 0.22f, 0.09f, 0.05f, 0.03f, 0.04f, 0.06f, PbrMaterials.INTERIOR)
                for (louver in 0..3) {
                    val lz = hl * (0.34f + louver * 0.10f)
                    b.addBox(0f, 0.93f - louver * 0.034f, lz, w * 0.44f, 0.024f, 0.06f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
            }
        }

        // Modeled Cockpit Interior (Bucket Seats, Dash, Telemetry Display)
        for (sx in floatArrayOf(-0.32f, 0.32f)) {
            b.addBox(sx, 0.54f, 0.06f, 0.34f, 0.12f, 0.42f, 0.07f, 0.07f, 0.09f, PbrMaterials.INTERIOR)
            b.addBox(sx, 0.75f, 0.23f, 0.32f, 0.34f, 0.10f, 0.08f, 0.08f, 0.10f, PbrMaterials.INTERIOR)
        }
        b.addBox(0f, 0.71f, -0.40f, w * 0.50f, 0.14f, 0.24f, 0.06f, 0.07f, 0.09f, PbrMaterials.INTERIOR)
        b.addBox(-0.30f, 0.75f, -0.28f, 0.20f, 0.08f, 0.03f, 0.0f, 0.85f, 1.0f, PbrMaterials.INTERIOR, emissiveRole = 0.75f)

        // Sculpted Aero Wing Mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            val mirrorZ = if (arch == CarArchetype.AMG_GT_R || arch == CarArchetype.BMW_M4_GT) 0.02f else -hl * 0.20f
            b.addBox(side * hw * 0.82f, 0.75f, mirrorZ, 0.16f, 0.03f, 0.06f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            b.addBox(side * hw * 0.92f, 0.78f, mirrorZ + 0.02f, 0.16f, 0.085f, 0.15f, pr, pg, pb, PbrMaterials.PAINT)
        }

        // Rear Carbon Venturi Diffuser + Exhaust Pipes aligned precisely with spec.exhaustPorts
        b.addBox(0f, 0.21f, hl - 0.05f, w * 0.88f, 0.18f, 0.26f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON, uvScaleU = 4f, uvScaleV = 2f)
        for (finX in floatArrayOf(-0.54f, -0.28f, 0f, 0.28f, 0.54f)) {
            b.addBox(finX, 0.20f, hl - 0.01f, 0.03f, 0.16f, 0.30f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
        }
        val pipeRadius = if (arch == CarArchetype.HYPER_JESKO) 0.095f else if (spec.exhaustPorts.size <= 2) 0.072f else 0.054f
        for (port in spec.exhaustPorts) {
            addCylinderZ(
                b, port.x, port.y,
                hl - 0.06f, hl + port.zOffsetFromTail,
                pipeRadius, 14, 0.78f, 0.80f, 0.86f, PbrMaterials.CHROME
            )
            addCylinderZ(
                b, port.x, port.y,
                hl + 0.01f, hl + port.zOffsetFromTail + 0.005f,
                pipeRadius * 0.72f, 12, 0.10f, 0.85f, 1.0f, PbrMaterials.CHROME,
                emissiveRole = EmissiveRoles.EXHAUST_NITRO
            )
        }

        // Marque-Specific Rear Spoilers & Wings
        val deckY = 0.75f
        val wingZ = hl - 0.14f
        when (arch) {
            CarArchetype.BMW_M4_GT -> {
                // CSL integrated carbon ducktail + optional clubman Gurney lip
                b.addBox(0f, 0.83f, hl - 0.08f, w * 0.88f, 0.10f, 0.22f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(0f, 0.89f, hl - 0.05f, w * 0.86f, 0.032f, 0.11f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            }
            CarArchetype.AMG_GT_R -> {
                // Signature AMG GT Black Series Dual-Tier Carbon Wing with tall endplates
                val wingY1 = deckY + spec.wingHeight * 0.62f
                val wingY2 = deckY + spec.wingHeight * 1.05f
                b.addBox(-hw * 0.34f, deckY + spec.wingHeight * 0.5f, wingZ - 0.05f, 0.05f, spec.wingHeight, 0.20f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(hw * 0.34f, deckY + spec.wingHeight * 0.5f, wingZ - 0.05f, 0.05f, spec.wingHeight, 0.20f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, wingY1, wingZ - 0.04f, w * 0.98f, 0.032f, 0.20f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(0f, wingY2, wingZ + 0.03f, w * 1.06f, 0.044f, 0.34f, 0.11f, 0.12f, 0.15f, PbrMaterials.CARBON, uvScaleU = 5f, uvScaleV = 2f)
                b.addBox(-hw * 1.06f, (wingY1 + wingY2) * 0.5f, wingZ, 0.04f, 0.28f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(hw * 1.06f, (wingY1 + wingY2) * 0.5f, wingZ, 0.04f, 0.28f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
            }
            CarArchetype.FERRARI_SF90 -> {
                // Ferrari SF90 XX fixed rear carbon wing integrated cleanly onto rear flying deck
                val wingY = deckY + spec.wingHeight * 0.85f
                b.addBox(-hw * 0.42f, deckY + spec.wingHeight * 0.42f, wingZ - 0.04f, 0.05f, spec.wingHeight * 0.85f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(hw * 0.42f, deckY + spec.wingHeight * 0.42f, wingZ - 0.04f, 0.05f, spec.wingHeight * 0.85f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, wingY, wingZ, w * 1.02f, 0.042f, 0.30f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(-hw * 1.02f, wingY - 0.02f, wingZ, 0.04f, 0.18f, 0.36f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(hw * 1.02f, wingY - 0.02f, wingZ, 0.04f, 0.18f, 0.36f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            }
            CarArchetype.LAMBO_REVUELTO -> {
                // Sleek wide active split aero wing + side stabilizer fins
                val wingY = deckY + spec.wingHeight * 0.65f
                b.addBox(-hw * 0.44f, deckY + spec.wingHeight * 0.32f, wingZ - 0.03f, 0.06f, spec.wingHeight * 0.65f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(hw * 0.44f, deckY + spec.wingHeight * 0.32f, wingZ - 0.03f, 0.06f, spec.wingHeight * 0.65f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, wingY, wingZ, w * 1.02f, 0.038f, 0.28f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                // Signature Porsche 911 GT3 RS High-Mount Swan-Neck DRS Wing
                val wingY = deckY + spec.wingHeight
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.30f, deckY + spec.wingHeight * 0.52f, wingZ - 0.08f, 0.045f, spec.wingHeight * 1.08f, 0.16f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 0.30f, wingY + 0.04f, wingZ - 0.02f, 0.048f, 0.05f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.06f, wingY - 0.02f, wingZ, 0.042f, 0.28f, 0.42f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
                b.addBox(0f, wingY, wingZ, w * 1.06f, 0.044f, 0.34f, pr, pg, pb, PbrMaterials.PAINT)
            }
            CarArchetype.HYPER_JESKO -> {
                // Top-Mounted Boomerang Dihedral Hypercar Wing
                val wingY = deckY + spec.wingHeight
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.32f, deckY + spec.wingHeight * 0.54f, wingZ - 0.06f, 0.05f, spec.wingHeight * 1.12f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.10f, wingY - 0.03f, wingZ, 0.045f, 0.34f, 0.48f, pr, pg, pb, PbrMaterials.PAINT)
                }
                b.addBox(0f, wingY, wingZ, w * 1.10f, 0.048f, 0.38f, 0.10f, 0.11f, 0.14f, PbrMaterials.CARBON, uvScaleU = 5f, uvScaleV = 2f)
            }
        }

        // Authentic Front Headlight Signatures per Marque
        when (arch) {
            CarArchetype.BMW_M4_GT -> {
                // Twin-L BMW Laser Angel-Eye DRLs + CSL Yellow-White Racing Accent
                for (side in floatArrayOf(-1f, 1f)) {
                    val hx = side * hw * 0.66f
                    val hz = -hl + 0.14f
                    val hy = 0.50f + noseDrop
                    b.addBox(hx, hy, hz, 0.38f, 0.09f, 0.12f, 0.04f, 0.04f, 0.06f, PbrMaterials.INTERIOR)
                    b.addBox(hx - side * 0.07f, hy, hz - 0.03f, 0.11f, 0.048f, 0.05f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    b.addBox(hx + side * 0.07f, hy, hz - 0.02f, 0.11f, 0.048f, 0.05f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    // CSL amber-gold/white bottom L-DRLs
                    b.addBox(hx, hy - 0.04f, hz - 0.035f, 0.36f, 0.022f, 0.04f, 1.0f, 0.88f, 0.35f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(hx + side * 0.14f, hy + 0.03f, hz - 0.02f, 0.08f, 0.022f, 0.04f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            CarArchetype.LAMBO_REVUELTO -> {
                // Signature Lamborghini Y-Shaped LED DRLs
                for (side in floatArrayOf(-1f, 1f)) {
                    val hx = side * hw * 0.68f
                    val hz = -hl + 0.18f
                    val hy = 0.34f + noseDrop
                    b.addBox(hx, hy, hz, 0.34f, 0.08f, 0.12f, 0.04f, 0.04f, 0.06f, PbrMaterials.INTERIOR)
                    b.addBox(hx, hy, hz - 0.03f, 0.24f, 0.028f, 0.04f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    b.addBox(hx + side * 0.12f, hy + 0.04f, hz - 0.02f, 0.12f, 0.024f, 0.04f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                    b.addBox(hx + side * 0.12f, hy - 0.04f, hz - 0.02f, 0.12f, 0.024f, 0.04f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(hx + side * 0.16f, hy, hz - 0.02f, 0.06f, 0.024f, 0.04f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                // Iconic 911 Oval Fender Barrel Projectors + 4-Point Quad LED Daytime Dots
                for (side in floatArrayOf(-1f, 1f)) {
                    val hx = side * hw * 0.72f
                    val hz = -hl + 0.28f
                    val hy = 0.62f + noseDrop
                    addCylinderZ(b, hx, hy, hz - 0.04f, hz + 0.04f, 0.115f, 14, 0.05f, 0.05f, 0.07f, PbrMaterials.INTERIOR)
                    addCylinderZ(b, hx, hy, hz - 0.05f, hz - 0.01f, 0.065f, 12, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(hx, 0.34f + noseDrop, -hl + 0.12f, 0.24f, 0.026f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            else -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    val hx = side * hw * 0.68f
                    val hz = -hl + 0.16f
                    val hy = 0.45f + noseDrop
                    b.addBox(hx, hy, hz, 0.36f, 0.08f, 0.12f, 0.05f, 0.05f, 0.07f, PbrMaterials.INTERIOR)
                    b.addBox(hx - side * 0.06f, hy, hz - 0.03f, 0.11f, 0.050f, 0.05f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    b.addBox(hx + side * 0.07f, hy, hz - 0.02f, 0.10f, 0.046f, 0.05f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    b.addBox(hx, hy - 0.038f, hz - 0.035f, 0.34f, 0.020f, 0.04f, 0.90f, 0.97f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(hx + side * 0.14f, hy + 0.03f, hz - 0.02f, 0.08f, 0.022f, 0.04f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
        }

        // Authentic Rear Taillight Signatures per Marque
        when (arch) {
            CarArchetype.FERRARI_SF90 -> {
                // Ferrari Quad Rounded-Square Twin Taillights
                for (side in floatArrayOf(-1f, 1f)) {
                    for (off in floatArrayOf(0.54f, 0.76f)) {
                        b.addBox(side * hw * off, 0.62f, hl - 0.01f, 0.15f, 0.09f, 0.07f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    }
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.82f, 0.53f, hl - 0.01f, 0.14f, 0.026f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            CarArchetype.LAMBO_REVUELTO -> {
                // Signature Lamborghini Y-Blade Taillights flanking high hex exhausts
                for (side in floatArrayOf(-1f, 1f)) {
                    val tx = side * hw * 0.68f
                    b.addBox(tx, 0.63f, hl - 0.01f, 0.28f, 0.035f, 0.07f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    b.addBox(tx + side * 0.12f, 0.68f, hl - 0.01f, 0.14f, 0.03f, 0.07f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    b.addBox(tx + side * 0.12f, 0.58f, hl - 0.01f, 0.14f, 0.03f, 0.07f, 1.0f, 0.05f, 0.08f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(tx, 0.52f, hl - 0.01f, 0.14f, 0.024f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            CarArchetype.PORSCHE_911_GT3 -> {
                // Iconic Porsche Full-Width Continuous Crimson Lightbar
                b.addBox(0f, 0.60f, hl - 0.015f, w * 0.88f, 0.042f, 0.06f, 1.0f, 0.04f, 0.06f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                for (side in floatArrayOf(-1f, 1f)) {
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.78f, 0.54f, hl - 0.01f, 0.16f, 0.024f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            else -> {
                // BMW L-blades / AMG horizontal blades / Hypercar OLED blades
                b.addBox(0f, 0.65f, hl - 0.02f, w * 0.82f, 0.032f, 0.06f, 0.95f, 0.06f, 0.12f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.68f, 0.64f, hl - 0.01f, 0.36f, 0.068f, 0.07f, 1.0f, 0.05f, 0.09f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    if (arch == CarArchetype.BMW_M4_GT) {
                        b.addBox(side * hw * 0.84f, 0.68f, hl - 0.01f, 0.05f, 0.11f, 0.07f, 1.0f, 0.05f, 0.09f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    }
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.78f, 0.57f, hl - 0.01f, 0.16f, 0.028f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
        }

        return b.build()
    }

    private fun addCylinderZ(
        b: PbrMeshBuilder,
        cx: Float, cy: Float, z0: Float, z1: Float,
        radius: Float, segs: Int,
        r: Float, g: Float, blue: Float,
        materialId: Float,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        val grid = Array(2) { row ->
            val z = if (row == 0) z0 else z1
            Array(segs + 1) { col ->
                val ang = (col.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
                GridPoint(
                    x = cx + cos(ang) * radius,
                    y = cy + sin(ang) * radius,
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
        val b = PbrMeshBuilder(16384)
        val outerR = 0.35f
        val rimR = 0.245f
        val hubR = 0.065f
        val halfW = 0.145f
        val segs = 32

        val tireProfile = listOf(
            Pair(-halfW * 0.88f, rimR),
            Pair(-halfW * 0.98f, rimR + 0.045f),
            Pair(-halfW * 0.96f, outerR - 0.025f),
            Pair(-halfW * 0.78f, outerR),
            Pair(0f, outerR),
            Pair(halfW * 0.78f, outerR),
            Pair(halfW * 0.96f, outerR - 0.025f),
            Pair(halfW * 0.98f, rimR + 0.045f),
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
                    r = 0.14f, g = 0.15f, b = 0.17f,
                    ao = if (pIdx == 0 || pIdx == tireProfile.lastIndex) 0.55f else 0.95f
                )
            }
        }
        b.addSmoothGrid(tireGrid, materialId = PbrMaterials.RUBBER, flipWinding = false)

        val (rimRCol, rimGCol, rimBCol, spokeCount) = when (rimStyle) {
            RimStyle.CARBON_AERO -> listOf(0.22f, 0.24f, 0.28f, 5f)
            RimStyle.NEON_FORGED -> listOf(0.82f, 0.86f, 0.94f, 10f)
            RimStyle.GOLD_MESH -> listOf(0.88f, 0.72f, 0.34f, 14f)
            RimStyle.TITAN_SPLIT -> listOf(0.68f, 0.72f, 0.78f, 5f)
        }
        val spokes = spokeCount.toInt()

        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs.toFloat()) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs.toFloat()) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            for (side in floatArrayOf(-1f, 1f)) {
                val xOut = side * halfW * 0.90f
                val xIn = side * halfW * 0.64f
                if (side > 0) {
                    b.addQuad(
                        xOut, c0 * rimR, s0 * rimR, 0f, 0f,
                        xOut, c1 * rimR, s1 * rimR, 1f, 0f,
                        xIn, c1 * (rimR - 0.025f), s1 * (rimR - 0.025f), 1f, 1f,
                        xIn, c0 * (rimR - 0.025f), s0 * (rimR - 0.025f), 0f, 1f,
                        0.85f, 0.88f, 0.92f, PbrMaterials.CHROME
                    )
                } else {
                    b.addQuad(
                        xOut, c1 * rimR, s1 * rimR, 0f, 0f,
                        xOut, c0 * rimR, s0 * rimR, 1f, 0f,
                        xIn, c0 * (rimR - 0.025f), s0 * (rimR - 0.025f), 1f, 1f,
                        xIn, c1 * (rimR - 0.025f), s1 * (rimR - 0.025f), 0f, 1f,
                        0.85f, 0.88f, 0.92f, PbrMaterials.CHROME
                    )
                }
            }

            // Cross-drilled metallic Brake Disc Rotor inside the wheel
            val rotorR = 0.20f
            val rx = 0.022f
            val rotorShade = if (i % 2 == 0) 0.60f else 0.46f
            b.addTri(rx, 0f, 0f, 0.5f, 0.5f, rx, c0 * rotorR, s0 * rotorR, 1f, 0f, rx, c1 * rotorR, s1 * rotorR, 1f, 1f, rotorShade, rotorShade, rotorShade + 0.03f, PbrMaterials.CHROME, 0.6f, 0.9f, 0.9f)
            b.addTri(-rx, 0f, 0f, 0.5f, 0.5f, -rx, c1 * rotorR, s1 * rotorR, 1f, 0f, -rx, c0 * rotorR, s0 * rotorR, 1f, 1f, rotorShade, rotorShade, rotorShade + 0.03f, PbrMaterials.CHROME, 0.6f, 0.9f, 0.9f)
        }

        // Concave Multi-Stage 3D Alloy Spokes
        for (k in 0 until spokes) {
            val baseAng = (k.toFloat() / spokes.toFloat()) * (2f * PI.toFloat())
            val offsets = if (rimStyle == RimStyle.TITAN_SPLIT || rimStyle == RimStyle.CARBON_AERO) {
                floatArrayOf(-0.11f, 0.11f)
            } else {
                floatArrayOf(0f)
            }
            for (angOff in offsets) {
                val ang = baseAng + angOff
                val spokeHalfAng = if (rimStyle == RimStyle.CARBON_AERO) 0.13f else 0.055f
                val ca0 = cos(ang - spokeHalfAng); val sa0 = sin(ang - spokeHalfAng)
                val ca1 = cos(ang + spokeHalfAng); val sa1 = sin(ang + spokeHalfAng)
                val rIn = hubR * 0.9f
                val rOut = rimR - 0.015f

                for (side in floatArrayOf(-1f, 1f)) {
                    val xHub = side * halfW * 0.64f
                    val xRim = side * halfW * 0.86f
                    if (side > 0) {
                        b.addQuad(
                            xHub, ca0 * rIn, sa0 * rIn, 0f, 0f,
                            xRim, ca0 * rOut, sa0 * rOut, 0f, 1f,
                            xRim, ca1 * rOut, sa1 * rOut, 1f, 1f,
                            xHub, ca1 * rIn, sa1 * rIn, 1f, 0f,
                            rimRCol, rimGCol, rimBCol, PbrMaterials.CHROME, aoBottom = 0.72f, aoTop = 1f
                        )
                    } else {
                        b.addQuad(
                            xHub, ca1 * rIn, sa1 * rIn, 0f, 0f,
                            xRim, ca1 * rOut, sa1 * rOut, 0f, 1f,
                            xRim, ca0 * rOut, sa0 * rOut, 1f, 1f,
                            xHub, ca0 * rIn, sa0 * rIn, 1f, 0f,
                            rimRCol, rimGCol, rimBCol, PbrMaterials.CHROME, aoBottom = 0.72f, aoTop = 1f
                        )
                    }
                }
            }
        }

        // 5-Lug Forged Bolt Ring & Center-Lock Hub Cap
        b.addBox(0f, 0f, 0f, halfW * 1.48f, hubR * 1.65f, hubR * 1.65f, 0.14f, 0.16f, 0.20f, PbrMaterials.CHROME)
        for (lug in 0 until 5) {
            val la = (lug / 5f) * (2f * PI.toFloat())
            b.addBox(0f, cos(la) * 0.052f, sin(la) * 0.052f, halfW * 1.56f, 0.018f, 0.018f, 0.86f, 0.88f, 0.92f, PbrMaterials.CHROME)
        }
        if (rimStyle == RimStyle.NEON_FORGED) {
            b.addBox(0f, 0f, 0f, halfW * 1.60f, hubR * 0.92f, hubR * 0.92f, 0.0f, 0.92f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.85f)
        }

        return b.build()
    }

    fun buildBrakeCaliperMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(512)
        b.addBox(0f, 0.085f, 0.14f, 0.135f, 0.145f, 0.105f, 0.88f, 0.12f, 0.14f, PbrMaterials.CALIPER_OR_MARKING, aoBottom = 0.65f)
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
        // Tapered 4-sided diamond needle along Z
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
