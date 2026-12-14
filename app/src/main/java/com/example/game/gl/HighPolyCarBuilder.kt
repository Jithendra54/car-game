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
        STREET_COUPE,   // apex_volt: nimble coupe, twin front intakes, integrated ducktail, dual single exhausts
        GT_WIDEBODY,    // valkyrie_gt: muscular box flares, big carbon GT wing, quad-ring taillights, quad exhausts
        CYBER_WEDGE,    // spectre_neon: low sharp wedge nose, fastback louver slats, full-width front/rear lightbars
        LMP_PROTOTYPE,  // phantom_m9: raised wheel-arch pods, bubble canopy, dorsal shark-fin, center dual megaphone
        MID_ENGINE_V12, // aether_v12: cab-forward teardrop, flying buttresses, visible V12 gold intake, boomerang lights
        HYPER_FLAGSHIP  // zenith_hyperion: roof snorkel scoop, bi-plane split rear wing, tri-center exhaust, laser lights
    }

    private fun archetypeFor(carId: String): CarArchetype = when (carId) {
        "apex_volt" -> CarArchetype.STREET_COUPE
        "valkyrie_gt" -> CarArchetype.GT_WIDEBODY
        "spectre_neon" -> CarArchetype.CYBER_WEDGE
        "phantom_m9" -> CarArchetype.LMP_PROTOTYPE
        "aether_v12" -> CarArchetype.MID_ENGINE_V12
        "zenith_hyperion" -> CarArchetype.HYPER_FLAGSHIP
        else -> CarArchetype.GT_WIDEBODY
    }

    private data class BodyStation(
        val zNorm: Float,       // -1.0 (nose) to +1.0 (tail)
        val halfWidth: Float,   // normalized to spec halfWidth
        val sillY: Float,       // bottom rocker height (m)
        val beltY: Float,       // shoulder / fender crest height (m)
        val centerY: Float,     // hood / deck centerline height (m)
        val scoopDepth: Float,  // side air intake inward indent (0..0.24)
        val fenderFlare: Float, // extra outward flare over wheels (0..0.20)
        val aoFactor: Float = 1f
    )

    private fun buildStations(arch: CarArchetype, noseDrop: Float): List<BodyStation> = when (arch) {
        CarArchetype.STREET_COUPE -> listOf(
            BodyStation(-1.00f, 0.78f, 0.19f, 0.38f + noseDrop, 0.36f + noseDrop, 0.00f, 0.00f, 0.80f),
            BodyStation(-0.95f, 0.88f, 0.18f, 0.46f + noseDrop, 0.45f + noseDrop, 0.00f, 0.02f, 0.85f),
            BodyStation(-0.88f, 0.94f, 0.17f, 0.56f + noseDrop, 0.53f + noseDrop, 0.01f, 0.04f, 0.90f),
            BodyStation(-0.76f, 0.98f, 0.17f, 0.66f + noseDrop, 0.62f + noseDrop, 0.00f, 0.07f, 0.95f),
            BodyStation(-0.62f, 1.00f, 0.17f, 0.74f, 0.68f, 0.00f, 0.09f, 1.00f),
            BodyStation(-0.46f, 0.97f, 0.16f, 0.74f, 0.70f, 0.02f, 0.04f, 0.98f),
            BodyStation(-0.26f, 0.95f, 0.16f, 0.74f, 0.72f, 0.05f, 0.01f, 0.96f),
            BodyStation(-0.04f, 0.95f, 0.16f, 0.75f, 0.73f, 0.06f, 0.01f, 0.96f),
            BodyStation(0.18f, 0.97f, 0.16f, 0.77f, 0.75f, 0.05f, 0.03f, 0.97f),
            BodyStation(0.40f, 1.00f, 0.17f, 0.80f, 0.77f, 0.02f, 0.07f, 0.99f),
            BodyStation(0.60f, 1.01f, 0.18f, 0.81f, 0.78f, 0.00f, 0.09f, 1.00f),
            BodyStation(0.76f, 0.98f, 0.20f, 0.79f, 0.77f, 0.00f, 0.05f, 0.96f),
            BodyStation(0.90f, 0.94f, 0.24f, 0.77f, 0.76f, 0.00f, 0.01f, 0.92f),
            BodyStation(0.99f, 0.88f, 0.28f, 0.76f, 0.75f, 0.00f, 0.00f, 0.88f)
        )
        CarArchetype.CYBER_WEDGE -> listOf(
            BodyStation(-1.04f, 0.70f, 0.15f, 0.23f + noseDrop, 0.21f + noseDrop, 0.00f, 0.00f, 0.76f),
            BodyStation(-0.96f, 0.84f, 0.15f, 0.31f + noseDrop, 0.28f + noseDrop, 0.01f, 0.02f, 0.84f),
            BodyStation(-0.84f, 0.95f, 0.15f, 0.43f + noseDrop, 0.39f + noseDrop, 0.02f, 0.05f, 0.90f),
            BodyStation(-0.66f, 1.02f, 0.15f, 0.59f, 0.54f, 0.01f, 0.09f, 0.97f),
            BodyStation(-0.46f, 1.00f, 0.14f, 0.65f, 0.61f, 0.06f, 0.04f, 0.96f),
            BodyStation(-0.22f, 0.97f, 0.14f, 0.69f, 0.66f, 0.12f, 0.01f, 0.94f),
            BodyStation(0.04f, 0.98f, 0.14f, 0.73f, 0.71f, 0.14f, 0.02f, 0.95f),
            BodyStation(0.30f, 1.02f, 0.15f, 0.77f, 0.75f, 0.08f, 0.07f, 0.98f),
            BodyStation(0.56f, 1.04f, 0.16f, 0.80f, 0.78f, 0.01f, 0.10f, 1.00f),
            BodyStation(0.78f, 1.01f, 0.20f, 0.79f, 0.77f, 0.00f, 0.05f, 0.96f),
            BodyStation(0.93f, 0.96f, 0.26f, 0.77f, 0.75f, 0.00f, 0.01f, 0.91f),
            BodyStation(1.01f, 0.92f, 0.31f, 0.74f, 0.73f, 0.00f, 0.00f, 0.87f)
        )
        CarArchetype.LMP_PROTOTYPE -> listOf(
            BodyStation(-1.02f, 0.78f, 0.14f, 0.34f, 0.24f, 0.02f, 0.04f, 0.78f),
            BodyStation(-0.92f, 0.92f, 0.14f, 0.56f, 0.31f, 0.03f, 0.12f, 0.88f),
            BodyStation(-0.76f, 1.03f, 0.14f, 0.76f, 0.38f, 0.02f, 0.20f, 0.97f), // High LMP front fender pods
            BodyStation(-0.60f, 1.04f, 0.14f, 0.78f, 0.42f, 0.02f, 0.20f, 1.00f),
            BodyStation(-0.42f, 0.94f, 0.13f, 0.68f, 0.46f, 0.16f, 0.05f, 0.93f), // Deep sidepod undercut
            BodyStation(-0.18f, 0.92f, 0.13f, 0.66f, 0.52f, 0.22f, 0.02f, 0.91f),
            BodyStation(0.10f, 0.95f, 0.13f, 0.70f, 0.56f, 0.18f, 0.04f, 0.94f),
            BodyStation(0.36f, 1.02f, 0.14f, 0.80f, 0.58f, 0.06f, 0.14f, 0.99f),
            BodyStation(0.60f, 1.05f, 0.15f, 0.84f, 0.60f, 0.00f, 0.19f, 1.00f), // Rear wheel aero pods
            BodyStation(0.80f, 1.00f, 0.19f, 0.79f, 0.56f, 0.00f, 0.10f, 0.95f),
            BodyStation(0.95f, 0.94f, 0.26f, 0.70f, 0.52f, 0.00f, 0.02f, 0.89f),
            BodyStation(1.02f, 0.88f, 0.32f, 0.64f, 0.50f, 0.00f, 0.00f, 0.84f)
        )
        CarArchetype.MID_ENGINE_V12 -> listOf(
            BodyStation(-1.00f, 0.72f, 0.16f, 0.30f + noseDrop, 0.27f + noseDrop, 0.00f, 0.00f, 0.78f),
            BodyStation(-0.92f, 0.88f, 0.15f, 0.44f + noseDrop, 0.37f + noseDrop, 0.01f, 0.05f, 0.86f),
            BodyStation(-0.78f, 1.00f, 0.15f, 0.65f + noseDrop, 0.48f + noseDrop, 0.00f, 0.11f, 0.95f),
            BodyStation(-0.62f, 1.05f, 0.15f, 0.74f, 0.54f, 0.00f, 0.15f, 1.00f),
            BodyStation(-0.44f, 0.96f, 0.14f, 0.72f, 0.60f, 0.08f, 0.04f, 0.95f),
            BodyStation(-0.20f, 0.90f, 0.14f, 0.71f, 0.64f, 0.19f, 0.00f, 0.91f), // Sculpted V12 side scoop
            BodyStation(0.06f, 0.94f, 0.14f, 0.76f, 0.68f, 0.17f, 0.02f, 0.94f),
            BodyStation(0.32f, 1.04f, 0.15f, 0.85f, 0.72f, 0.07f, 0.11f, 0.99f),
            BodyStation(0.58f, 1.08f, 0.16f, 0.88f, 0.74f, 0.00f, 0.17f, 1.00f), // Muscular rear haunches
            BodyStation(0.78f, 1.03f, 0.20f, 0.83f, 0.72f, 0.00f, 0.08f, 0.96f),
            BodyStation(0.92f, 0.96f, 0.27f, 0.75f, 0.69f, 0.00f, 0.02f, 0.91f),
            BodyStation(1.00f, 0.90f, 0.34f, 0.69f, 0.67f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.HYPER_FLAGSHIP -> listOf(
            BodyStation(-1.02f, 0.76f, 0.14f, 0.33f + noseDrop, 0.25f + noseDrop, 0.02f, 0.02f, 0.78f),
            BodyStation(-0.92f, 0.92f, 0.14f, 0.50f + noseDrop, 0.35f + noseDrop, 0.02f, 0.08f, 0.88f),
            BodyStation(-0.76f, 1.04f, 0.14f, 0.70f, 0.45f, 0.00f, 0.16f, 0.97f),
            BodyStation(-0.60f, 1.07f, 0.14f, 0.76f, 0.52f, 0.00f, 0.18f, 1.00f),
            BodyStation(-0.42f, 0.97f, 0.13f, 0.73f, 0.58f, 0.12f, 0.05f, 0.95f),
            BodyStation(-0.18f, 0.89f, 0.13f, 0.73f, 0.64f, 0.23f, 0.00f, 0.90f), // Deep aero Venturi channel
            BodyStation(0.08f, 0.93f, 0.13f, 0.79f, 0.69f, 0.19f, 0.03f, 0.94f),
            BodyStation(0.34f, 1.05f, 0.14f, 0.87f, 0.74f, 0.07f, 0.13f, 0.99f),
            BodyStation(0.58f, 1.09f, 0.15f, 0.90f, 0.77f, 0.00f, 0.18f, 1.00f),
            BodyStation(0.78f, 1.04f, 0.19f, 0.85f, 0.75f, 0.00f, 0.09f, 0.96f),
            BodyStation(0.93f, 0.96f, 0.27f, 0.77f, 0.72f, 0.00f, 0.02f, 0.91f),
            BodyStation(1.01f, 0.90f, 0.34f, 0.71f, 0.70f, 0.00f, 0.00f, 0.86f)
        )
        CarArchetype.GT_WIDEBODY -> listOf(
            BodyStation(-1.00f, 0.76f, 0.17f, 0.32f + noseDrop, 0.30f + noseDrop, 0.00f, 0.00f, 0.78f),
            BodyStation(-0.92f, 0.91f, 0.16f, 0.48f + noseDrop, 0.43f + noseDrop, 0.01f, 0.05f, 0.88f),
            BodyStation(-0.78f, 1.02f, 0.16f, 0.65f + noseDrop, 0.55f + noseDrop, 0.00f, 0.12f, 0.96f),
            BodyStation(-0.62f, 1.07f, 0.16f, 0.76f, 0.62f, 0.00f, 0.17f, 1.00f),
            BodyStation(-0.44f, 1.00f, 0.15f, 0.75f, 0.65f, 0.05f, 0.06f, 0.97f),
            BodyStation(-0.20f, 0.94f, 0.15f, 0.74f, 0.68f, 0.13f, 0.00f, 0.94f),
            BodyStation(0.06f, 0.95f, 0.15f, 0.77f, 0.72f, 0.12f, 0.02f, 0.95f),
            BodyStation(0.32f, 1.03f, 0.15f, 0.83f, 0.75f, 0.05f, 0.10f, 0.99f),
            BodyStation(0.58f, 1.08f, 0.17f, 0.86f, 0.78f, 0.00f, 0.17f, 1.00f),
            BodyStation(0.78f, 1.03f, 0.19f, 0.83f, 0.77f, 0.00f, 0.09f, 0.96f),
            BodyStation(0.92f, 0.97f, 0.24f, 0.77f, 0.74f, 0.00f, 0.02f, 0.91f),
            BodyStation(0.99f, 0.92f, 0.30f, 0.73f, 0.71f, 0.00f, 0.00f, 0.87f)
        )
    }

    fun buildCarChassisMesh(spec: CarSpec): PbrGpuMesh {
        val b = PbrMeshBuilder(45056)
        val arch = archetypeFor(spec.id)
        val l = spec.bodyLength
        val w = spec.bodyWidth
        val hl = l * 0.5f
        val hw = w * 0.5f
        val paint = parseHexColor(spec.defaultPaintHex)
        val pr = paint[0]; val pg = paint[1]; val pb = paint[2]

        val zFrontAxle = -hl * 0.62f
        val zRearAxle = hl * 0.60f
        val noseDrop = (1f - spec.noseSlant) * 0.08f
        val stations = buildStations(arch, noseDrop)

        val crossSteps = 20
        val bodyGrid = Array(stations.size) { r ->
            val st = stations[r]
            val z = st.zNorm * hl

            val dFront = abs(z - zFrontAxle)
            val dRear = abs(z - zRearAxle)
            val frontArchLift = if (dFront < 0.42f) sqrt((0.42f * 0.42f - dFront * dFront).coerceAtLeast(0f)) * 0.96f else 0f
            val rearArchLift = if (dRear < 0.45f) sqrt((0.45f * 0.45f - dRear * dRear).coerceAtLeast(0f)) * 0.97f else 0f
            val archLift = max(frontArchLift, rearArchLift)

            Array(crossSteps + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / crossSteps.toFloat())
                val absS = abs(s)
                val signS = if (s < 0f) -1f else if (s > 0f) 1f else 0f

                val sideProfile = when {
                    absS <= 0.60f -> absS / 0.60f * 0.84f
                    else -> 0.84f + sin(((absS - 0.60f) / 0.40f) * PI.toFloat() * 0.56f) * 0.16f
                }
                val scoopMask = ((absS - 0.66f) / 0.28f).coerceIn(0f, 1f)
                val x = signS * hw * (st.halfWidth + st.fenderFlare * sideProfile - st.scoopDepth * scoopMask) * sideProfile

                val y: Float = if (absS >= 0.60f) {
                    val sideT = ((1f - absS) / 0.40f).coerceIn(0f, 1f)
                    val baseBottom = st.sillY + archLift
                    val curve = sideT.pow(0.58f)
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

        // Nose Grille / Splitter / Hood Vents tailored per archetype
        when (arch) {
            CarArchetype.STREET_COUPE -> {
                // Twin front kidney/mesh grilles + clean painted chin lip
                b.addBox(-0.24f, 0.27f, -hl + 0.03f, 0.34f, 0.15f, 0.10f, 0.05f, 0.05f, 0.07f, PbrMaterials.INTERIOR)
                b.addBox(0.24f, 0.27f, -hl + 0.03f, 0.34f, 0.15f, 0.10f, 0.05f, 0.05f, 0.07f, PbrMaterials.INTERIOR)
                b.addBox(0f, 0.16f, -hl + 0.12f, w * 0.92f, 0.04f, 0.30f, pr * 0.7f, pg * 0.7f, pb * 0.7f, PbrMaterials.PAINT)
            }
            CarArchetype.LMP_PROTOTYPE -> {
                // Wide endurance nose blade splitter + twin front aero endplates + center keel
                b.addBox(0f, 0.115f, -hl + 0.22f, w * 1.12f, 0.04f, 0.58f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 1.10f, 0.25f, -hl + 0.20f, 0.045f, 0.24f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
                }
                b.addBox(0f, 0.40f, -hl * 0.65f, 0.12f, 0.10f, 0.85f, 0.11f, 0.12f, 0.15f, PbrMaterials.CARBON)
            }
            CarArchetype.CYBER_WEDGE -> {
                // Razor-edge carbon wedge splitter + recessed hood vent slot
                b.addBox(0f, 0.12f, -hl + 0.16f, w * 1.06f, 0.035f, 0.52f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, 0.38f + noseDrop, -hl * 0.72f, w * 0.46f, 0.03f, 0.24f, 0.06f, 0.07f, 0.09f, PbrMaterials.INTERIOR)
            }
            else -> {
                // Deep GT / Hyper front intake + carbon splitter + strut rods + canard winglets
                b.addBox(0f, 0.24f, -hl + 0.04f, w * 0.70f, 0.16f, 0.12f, 0.04f, 0.04f, 0.05f, PbrMaterials.INTERIOR, aoBottom = 0.50f)
                b.addBox(0f, 0.50f + noseDrop, -hl * 0.74f, w * 0.36f, 0.032f, 0.36f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON)
                b.addBox(0f, 0.130f, -hl + 0.22f, w * 1.08f, 0.042f, 0.54f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON, uvScaleU = 4f, uvScaleV = 2f)
                for (strutX in floatArrayOf(-0.28f, 0.28f)) {
                    b.addBox(strutX, 0.19f, -hl + 0.07f, 0.024f, 0.11f, 0.03f, 0.74f, 0.78f, 0.84f, PbrMaterials.CHROME)
                }
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 1.05f, 0.22f, -hl + 0.16f, 0.04f, 0.16f, 0.32f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.02f, 0.31f, -hl + 0.26f, 0.09f, 0.025f, 0.22f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
                }
            }
        }

        // Side Rocker Skirts + Archetype Side Blades / Fender Louvers
        for (side in floatArrayOf(-1f, 1f)) {
            b.addBox(side * hw * 1.00f, 0.14f, 0f, 0.14f, 0.048f, l * 0.52f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON, uvScaleU = 2f, uvScaleV = 5f)
            if (arch != CarArchetype.STREET_COUPE) {
                b.addBox(side * hw * 1.04f, 0.21f, hl * 0.24f, 0.04f, 0.14f, 0.22f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
                b.addBox(side * hw * 0.90f, 0.46f, hl * 0.16f, 0.08f, 0.35f, 0.15f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            }
            if (arch == CarArchetype.GT_WIDEBODY || arch == CarArchetype.LMP_PROTOTYPE || arch == CarArchetype.HYPER_FLAGSHIP) {
                for (g in 0..2) {
                    b.addBox(side * hw * 0.76f, 0.755f, zFrontAxle - 0.10f + g * 0.09f, 0.14f, 0.022f, 0.045f, 0.08f, 0.09f, 0.11f, PbrMaterials.CARBON)
                }
            }
        }

        // Recessed Dark Wheel-Well Arch Liners + Undertray Floorpan
        for (axZ in floatArrayOf(zFrontAxle, zRearAxle)) {
            b.addBox(-hw * 0.78f, 0.44f, axZ, 0.34f, 0.48f, 0.80f, 0.04f, 0.04f, 0.05f, PbrMaterials.INTERIOR, aoBottom = 0.4f)
            b.addBox(hw * 0.78f, 0.44f, axZ, 0.34f, 0.48f, 0.80f, 0.04f, 0.04f, 0.05f, PbrMaterials.INTERIOR, aoBottom = 0.4f)
        }
        b.addBox(0f, 0.135f, 0f, w * 0.88f, 0.05f, l * 0.90f, 0.03f, 0.03f, 0.04f, PbrMaterials.INTERIOR)

        // Canopy / Cockpit Greenhouse Silhouette per archetype
        val cabinStations = when (arch) {
            CarArchetype.STREET_COUPE -> listOf(
                Triple(-hl * 0.28f, 0.70f, 0.76f),
                Triple(-hl * 0.15f, 0.98f, 0.70f),
                Triple(hl * 0.02f, 1.18f, 0.65f),
                Triple(hl * 0.22f, 1.16f, 0.62f),
                Triple(hl * 0.44f, 1.00f, 0.58f),
                Triple(hl * 0.66f, 0.82f, 0.54f)
            )
            CarArchetype.LMP_PROTOTYPE -> listOf(
                Triple(-hl * 0.32f, 0.44f, 0.48f),
                Triple(-hl * 0.20f, 0.88f, 0.46f),
                Triple(-hl * 0.02f, 1.04f, 0.43f),
                Triple(hl * 0.18f, 0.96f, 0.38f),
                Triple(hl * 0.38f, 0.74f, 0.30f),
                Triple(hl * 0.58f, 0.62f, 0.24f)
            )
            CarArchetype.CYBER_WEDGE -> listOf(
                Triple(-hl * 0.44f, 0.58f, 0.76f),
                Triple(-hl * 0.26f, 0.86f, 0.70f),
                Triple(-hl * 0.06f, 1.03f, 0.64f),
                Triple(hl * 0.18f, 1.01f, 0.58f),
                Triple(hl * 0.46f, 0.89f, 0.52f),
                Triple(hl * 0.78f, 0.76f, 0.46f)
            )
            CarArchetype.MID_ENGINE_V12 -> listOf(
                Triple(-hl * 0.40f, 0.62f, 0.72f),
                Triple(-hl * 0.24f, 0.92f, 0.65f),
                Triple(-hl * 0.06f, 1.06f, 0.58f),
                Triple(hl * 0.12f, 1.02f, 0.52f),
                Triple(hl * 0.34f, 0.86f, 0.44f),
                Triple(hl * 0.66f, 0.75f, 0.38f)
            )
            CarArchetype.HYPER_FLAGSHIP -> listOf(
                Triple(-hl * 0.36f, 0.64f, 0.72f),
                Triple(-hl * 0.20f, 0.93f, 0.64f),
                Triple(-hl * 0.02f, 1.08f, 0.56f),
                Triple(hl * 0.16f, 1.05f, 0.52f),
                Triple(hl * 0.42f, 0.88f, 0.44f),
                Triple(hl * 0.74f, 0.75f, 0.38f)
            )
            CarArchetype.GT_WIDEBODY -> listOf(
                Triple(-hl * 0.32f, 0.66f, 0.74f),
                Triple(-hl * 0.18f, 0.92f, 0.67f),
                Triple(0f, 1.11f, 0.60f),
                Triple(hl * 0.20f, 1.09f, 0.57f),
                Triple(hl * 0.42f, 0.94f, 0.52f),
                Triple(hl * 0.66f, 0.80f, 0.46f)
            )
        }
        val canopyCols = 12
        val canopyGrid = Array(cabinStations.size) { r ->
            val (cz, cy, cWidthFrac) = cabinStations[r]
            Array(canopyCols + 1) { c ->
                val s = -1f + 2f * (c.toFloat() / canopyCols.toFloat())
                val absS = abs(s)
                val x = s * hw * cWidthFrac
                val crownDrop = (absS * absS) * (cy - 0.66f) * 0.58f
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

        // Archetype-Specific Roof, Pillars, Louvers, Snorkels, Shark-Fin & V12 Engine Bay
        when (arch) {
            CarArchetype.STREET_COUPE -> {
                // Painted roof cap + sleek rear hatch glass framing
                b.addBox(0f, 1.17f, hl * 0.08f, w * 0.58f, 0.04f, l * 0.24f, pr, pg, pb, PbrMaterials.PAINT)
            }
            CarArchetype.GT_WIDEBODY -> {
                b.addBox(0f, 1.11f, hl * 0.04f, w * 0.56f, 0.035f, l * 0.22f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.62f, 0.88f, -hl * 0.20f, 0.055f, 0.055f, 0.62f, pr, pg, pb, PbrMaterials.PAINT)
                    b.addBox(side * hw * 0.54f, 0.98f, hl * 0.22f, 0.06f, 0.06f, 0.56f, pr, pg, pb, PbrMaterials.PAINT)
                }
            }
            CarArchetype.CYBER_WEDGE -> {
                // Angled carbon rear fastback louvers
                b.addBox(0f, 1.03f, 0f, w * 0.30f, 0.032f, l * 0.20f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                for (louver in 0..5) {
                    val lz = hl * (0.28f + louver * 0.095f)
                    b.addBox(0f, 0.94f - louver * 0.034f, lz, w * 0.48f, 0.025f, 0.065f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON)
                }
            }
            CarArchetype.LMP_PROTOTYPE -> {
                // Roof endurance air intake + Towering Dorsal Shark-Fin Stabilizer!
                b.addBox(0f, 1.06f, hl * 0.06f, 0.26f, 0.14f, 0.45f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(0f, 0.96f, hl * 0.46f, 0.055f, 0.44f, l * 0.42f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(0f, 1.18f, hl * 0.46f, 0.065f, 0.04f, l * 0.40f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            }
            CarArchetype.MID_ENGINE_V12 -> {
                // Flying buttress C-pillars + Exposed Twin Gold & Red V12 Engine Bay
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.52f, 0.92f, hl * 0.34f, 0.09f, 0.07f, 0.92f, pr, pg, pb, PbrMaterials.PAINT)
                }
                b.addBox(-0.16f, 0.78f, hl * 0.56f, 0.15f, 0.07f, 0.56f, 0.78f, 0.10f, 0.12f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0.16f, 0.78f, hl * 0.56f, 0.15f, 0.07f, 0.56f, 0.78f, 0.10f, 0.12f, PbrMaterials.CALIPER_OR_MARKING)
                b.addBox(0f, 0.81f, hl * 0.56f, 0.14f, 0.06f, 0.52f, 0.86f, 0.70f, 0.28f, PbrMaterials.CHROME)
            }
            CarArchetype.HYPER_FLAGSHIP -> {
                // Roof snorkel air scoop + carbon spine + split louvers
                b.addBox(0f, 1.15f, hl * 0.02f, 0.32f, 0.16f, 0.54f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(0f, 1.16f, -hl * 0.08f, 0.22f, 0.09f, 0.05f, 0.03f, 0.04f, 0.06f, PbrMaterials.INTERIOR)
                for (louver in 0..3) {
                    val lz = hl * (0.34f + louver * 0.10f)
                    b.addBox(0f, 0.93f - louver * 0.035f, lz, w * 0.44f, 0.024f, 0.06f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                }
            }
        }

        // Modeled Interior Cockpit (Racing Seats, Dash, Steering Wheel)
        for (sx in floatArrayOf(-0.32f, 0.32f)) {
            b.addBox(sx, 0.54f, 0.05f, 0.34f, 0.12f, 0.42f, 0.08f, 0.08f, 0.10f, PbrMaterials.INTERIOR)
            b.addBox(sx, 0.75f, 0.22f, 0.32f, 0.34f, 0.10f, 0.09f, 0.09f, 0.11f, PbrMaterials.INTERIOR)
        }
        b.addBox(0f, 0.71f, -0.44f, w * 0.52f, 0.14f, 0.24f, 0.06f, 0.07f, 0.09f, PbrMaterials.INTERIOR)
        b.addBox(-0.30f, 0.75f, -0.32f, 0.20f, 0.08f, 0.03f, 0.0f, 0.85f, 1.0f, PbrMaterials.INTERIOR, emissiveRole = 0.75f)

        // Sculpted Side Wing Mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            b.addBox(side * hw * 0.82f, 0.75f, -hl * 0.20f, 0.16f, 0.03f, 0.06f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
            b.addBox(side * hw * 0.92f, 0.78f, -hl * 0.18f, 0.16f, 0.085f, 0.15f, pr, pg, pb, PbrMaterials.PAINT)
        }

        // Rear Carbon Venturi Diffuser + Archetype Exhaust Cluster
        b.addBox(0f, 0.21f, hl - 0.05f, w * 0.88f, 0.18f, 0.25f, 0.09f, 0.10f, 0.12f, PbrMaterials.CARBON, uvScaleU = 4f, uvScaleV = 2f)
        for (finX in floatArrayOf(-0.52f, -0.28f, 0f, 0.28f, 0.52f)) {
            b.addBox(finX, 0.20f, hl - 0.01f, 0.03f, 0.16f, 0.30f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
        }
        when (arch) {
            CarArchetype.STREET_COUPE -> {
                for (ex in floatArrayOf(-0.46f, 0.46f)) {
                    addCylinderZ(b, ex, 0.27f, hl - 0.06f, hl + 0.09f, 0.068f, 12, 0.76f, 0.78f, 0.86f, PbrMaterials.CHROME)
                    addCylinderZ(b, ex, 0.27f, hl + 0.02f, hl + 0.095f, 0.046f, 10, 0.10f, 0.80f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.EXHAUST_NITRO)
                }
            }
            CarArchetype.LMP_PROTOTYPE -> {
                for (ex in floatArrayOf(-0.14f, 0.14f)) {
                    addCylinderZ(b, ex, 0.34f, hl - 0.06f, hl + 0.12f, 0.075f, 12, 0.80f, 0.76f, 0.68f, PbrMaterials.CHROME)
                    addCylinderZ(b, ex, 0.34f, hl + 0.04f, hl + 0.125f, 0.052f, 10, 0.10f, 0.80f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.EXHAUST_NITRO)
                }
            }
            CarArchetype.HYPER_FLAGSHIP -> {
                // Triangular center triple-exhaust cluster
                val triCoords = arrayOf(Pair(-0.12f, 0.34f), Pair(0.12f, 0.34f), Pair(0f, 0.45f))
                for ((ex, ey) in triCoords) {
                    addCylinderZ(b, ex, ey, hl - 0.06f, hl + 0.10f, 0.055f, 12, 0.82f, 0.74f, 0.56f, PbrMaterials.CHROME)
                    addCylinderZ(b, ex, ey, hl + 0.02f, hl + 0.105f, 0.036f, 10, 0.10f, 0.80f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.EXHAUST_NITRO)
                }
            }
            else -> {
                for (ex in floatArrayOf(-0.38f, -0.24f, 0.24f, 0.38f)) {
                    addCylinderZ(b, ex, 0.31f, hl - 0.06f, hl + 0.08f, 0.055f, 12, 0.76f, 0.78f, 0.86f, PbrMaterials.CHROME)
                    addCylinderZ(b, ex, 0.31f, hl + 0.02f, hl + 0.085f, 0.036f, 10, 0.10f, 0.80f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.EXHAUST_NITRO)
                }
            }
        }

        // Archetype-Specific Rear Wing / Ducktail / Bi-Plane Aero
        val deckY = 0.74f
        val wingZ = hl - 0.14f
        when (arch) {
            CarArchetype.STREET_COUPE -> {
                // Sculpted integrated ducktail lip spoiler
                b.addBox(0f, 0.81f, hl - 0.08f, w * 0.90f, 0.11f, 0.22f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(0f, 0.87f, hl - 0.05f, w * 0.86f, 0.03f, 0.10f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
            }
            CarArchetype.CYBER_WEDGE -> {
                // Sleek low split aero lip + outboard side stabilizers
                b.addBox(-hw * 0.76f, 0.80f, wingZ, 0.07f, 0.14f, 0.22f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(hw * 0.76f, 0.80f, wingZ, 0.07f, 0.14f, 0.22f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(0f, 0.87f, wingZ, w * 1.02f, 0.035f, 0.28f, 0.12f, 0.13f, 0.16f, PbrMaterials.CARBON)
            }
            CarArchetype.LMP_PROTOTYPE -> {
                // High-mount LMP swan-neck endurance wing fused with wide tall endplates
                val wingY = 0.64f + spec.wingHeight * 1.15f
                b.addBox(-hw * 0.26f, wingY - 0.22f, wingZ - 0.04f, 0.05f, 0.44f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(hw * 0.26f, wingY - 0.22f, wingZ - 0.04f, 0.05f, 0.44f, 0.18f, 0.10f, 0.11f, 0.13f, PbrMaterials.CARBON)
                b.addBox(0f, wingY, wingZ, w * 1.08f, 0.05f, 0.38f, 0.11f, 0.12f, 0.15f, PbrMaterials.CARBON, uvScaleU = 5f, uvScaleV = 2f)
                b.addBox(-hw * 1.08f, wingY - 0.08f, wingZ, 0.045f, 0.34f, 0.46f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(hw * 1.08f, wingY - 0.08f, wingZ, 0.045f, 0.34f, 0.46f, pr, pg, pb, PbrMaterials.PAINT)
            }
            CarArchetype.HYPER_FLAGSHIP -> {
                // Active Bi-Plane Dual-Element Hypercar Wing
                val wingY1 = deckY + spec.wingHeight * 0.72f
                val wingY2 = deckY + spec.wingHeight * 1.05f
                b.addBox(-hw * 0.34f, deckY + spec.wingHeight * 0.5f, wingZ - 0.05f, 0.05f, spec.wingHeight, 0.18f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(hw * 0.34f, deckY + spec.wingHeight * 0.5f, wingZ - 0.05f, 0.05f, spec.wingHeight, 0.18f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(0f, wingY1, wingZ - 0.05f, w * 1.04f, 0.036f, 0.24f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(0f, wingY2, wingZ + 0.04f, w * 1.08f, 0.042f, 0.28f, 0.12f, 0.13f, 0.16f, PbrMaterials.CARBON, uvScaleU = 5f, uvScaleV = 2f)
                b.addBox(-hw * 1.08f, (wingY1 + wingY2) * 0.5f, wingZ, 0.045f, 0.30f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(hw * 1.08f, (wingY1 + wingY2) * 0.5f, wingZ, 0.045f, 0.30f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
            }
            CarArchetype.MID_ENGINE_V12 -> {
                // Split twin active rear aero flaps with central cutout
                val wingY = deckY + spec.wingHeight * 0.75f
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.48f, deckY + spec.wingHeight * 0.38f, wingZ - 0.04f, 0.05f, spec.wingHeight * 0.75f, 0.16f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 0.52f, wingY, wingZ, hw * 0.96f, 0.04f, 0.30f, 0.12f, 0.13f, 0.15f, PbrMaterials.CARBON)
                    b.addBox(side * hw * 1.00f, wingY - 0.01f, wingZ, 0.04f, 0.16f, 0.34f, pr, pg, pb, PbrMaterials.PAINT)
                }
            }
            CarArchetype.GT_WIDEBODY -> {
                // Classic tall GT twin-pylon carbon wing
                val wingY = deckY + spec.wingHeight
                b.addBox(-hw * 0.36f, deckY + spec.wingHeight * 0.5f, wingZ - 0.05f, 0.05f, spec.wingHeight, 0.18f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(hw * 0.36f, deckY + spec.wingHeight * 0.5f, wingZ - 0.05f, 0.05f, spec.wingHeight, 0.18f, 0.11f, 0.12f, 0.14f, PbrMaterials.CARBON)
                b.addBox(0f, wingY, wingZ, w * 1.06f, 0.045f, 0.34f, 0.12f, 0.13f, 0.16f, PbrMaterials.CARBON, uvScaleU = 5f, uvScaleV = 2f)
                b.addBox(-hw * 1.06f, wingY - 0.01f, wingZ, 0.04f, 0.21f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
                b.addBox(hw * 1.06f, wingY - 0.01f, wingZ, 0.04f, 0.21f, 0.42f, pr, pg, pb, PbrMaterials.PAINT)
            }
        }

        // Front Headlight Signatures per archetype
        when (arch) {
            CarArchetype.CYBER_WEDGE -> {
                // Continuous full-width cyberpunk cyan visor lightbar
                b.addBox(0f, 0.34f + noseDrop, -hl + 0.04f, w * 0.80f, 0.042f, 0.08f, 0.88f, 0.97f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                for (side in floatArrayOf(-1f, 1f)) {
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.82f, 0.34f + noseDrop, -hl + 0.05f, 0.10f, 0.042f, 0.06f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            CarArchetype.LMP_PROTOTYPE -> {
                // Vertical endurance stacked headlight blades on front fenders
                for (side in floatArrayOf(-1f, 1f)) {
                    val hx = side * hw * 0.72f
                    val hz = -hl + 0.16f
                    b.addBox(hx, 0.52f, hz, 0.11f, 0.24f, 0.10f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(hx + side * 0.08f, 0.52f, hz + 0.02f, 0.05f, 0.18f, 0.06f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            else -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    val hx = side * hw * 0.66f
                    val hz = -hl + 0.16f
                    val hy = 0.43f + noseDrop
                    b.addBox(hx, hy, hz, 0.38f, 0.085f, 0.12f, 0.05f, 0.05f, 0.07f, PbrMaterials.INTERIOR)
                    b.addBox(hx - side * 0.06f, hy, hz - 0.03f, 0.11f, 0.055f, 0.05f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    b.addBox(hx + side * 0.07f, hy, hz - 0.02f, 0.10f, 0.050f, 0.05f, 0.94f, 0.98f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.HEADLIGHT)
                    b.addBox(hx, hy - 0.04f, hz - 0.035f, 0.36f, 0.022f, 0.04f, 0.88f, 0.97f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(hx + side * 0.14f, hy + 0.03f, hz - 0.02f, 0.08f, 0.022f, 0.04f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
        }

        // Rear Taillight Signatures per archetype
        when (arch) {
            CarArchetype.GT_WIDEBODY -> {
                // Iconic Quad-Circle Afterburner Taillights
                for (side in floatArrayOf(-1f, 1f)) {
                    for (ringOff in floatArrayOf(0.56f, 0.76f)) {
                        addCylinderZ(b, side * hw * ringOff, 0.62f, hl - 0.04f, hl + 0.02f, 0.072f, 12, 1.0f, 0.08f, 0.10f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    }
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.82f, 0.52f, hl - 0.01f, 0.14f, 0.026f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            CarArchetype.LMP_PROTOTYPE -> {
                // Twin Vertical Endurance Taillight Blades
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.78f, 0.54f, hl - 0.01f, 0.07f, 0.28f, 0.07f, 1.0f, 0.06f, 0.10f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.68f, 0.44f, hl - 0.01f, 0.08f, 0.04f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
                }
            }
            else -> {
                // Full-width OLED taillight blade + outboard brake clusters
                b.addBox(0f, 0.65f, hl - 0.02f, w * 0.84f, 0.038f, 0.06f, 0.95f, 0.06f, 0.14f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                for (side in floatArrayOf(-1f, 1f)) {
                    b.addBox(side * hw * 0.68f, 0.63f, hl - 0.01f, 0.34f, 0.072f, 0.07f, 1.0f, 0.06f, 0.10f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.BRAKE_LIGHT)
                    val indRole = if (side < 0f) EmissiveRoles.INDICATOR_LEFT else EmissiveRoles.INDICATOR_RIGHT
                    b.addBox(side * hw * 0.80f, 0.57f, hl - 0.01f, 0.16f, 0.028f, 0.05f, 1.0f, 0.58f, 0.04f, PbrMaterials.CHROME, emissiveRole = indRole)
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

    fun buildNitroConeMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(1024)
        val segs = 12
        val rings = listOf(Pair(0.0f, 0.058f), Pair(0.30f, 0.082f), Pair(1.0f, 0.008f))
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

    fun buildUnitBoxMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(512)
        b.addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
        return b.build()
    }
}
