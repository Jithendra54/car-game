package com.example.game.gl

import com.example.game.TrackWorld
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object WorldGeometryBuilder {

    fun buildRoadMesh(world: TrackWorld): PbrGpuMesh {
        val b = PbrMeshBuilder(98304)
        val pts = world.splinePoints
        val n = pts.size
        val segCount = if (world.isClosedLoop) n else (n - 1).coerceAtLeast(1)
        val hw = world.roadHalfWidth
        val startCheckIdx = if (world.isSprint) 2 else 0
        val finishCheckIdx = if (world.isSprint) (segCount - 3).coerceAtLeast(startCheckIdx + 2) else -1
        var accDist = 0f

        for (i in 0 until segCount) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % n]
            val dx = p1.x - p0.x
            val dz = p1.z - p0.z
            val segLen = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
            val tx = dx / segLen
            val tz = dz / segLen
            val nx = -tz
            val nz = tx

            val (nx2, nz2, turnCurv) = if (world.isClosedLoop || i + 2 < n) {
                val p2 = pts[(i + 2) % n]
                val dx2 = p2.x - p1.x
                val dz2 = p2.z - p1.z
                val len2 = hypot(dx2.toDouble(), dz2.toDouble()).toFloat().coerceAtLeast(0.01f)
                val tx2 = dx2 / len2
                val tz2 = dz2 / len2
                Triple(-tz2, tx2, tx * tz2 - tz * tx2)
            } else {
                Triple(nx, nz, 0f)
            }

            val v0 = accDist * 0.085f
            val v1 = (accDist + segLen) * 0.085f
            accDist += segLen

            // 1. High-detail UV-mapped Wet Asphalt Road Surface (+Y CCW normal)
            b.addQuad(
                p0.x - nx * hw, 0.025f, p0.z - nz * hw, 0f, v0,
                p0.x + nx * hw, 0.025f, p0.z + nz * hw, 1f, v0,
                p1.x + nx2 * hw, 0.025f, p1.z + nz2 * hw, 1f, v1,
                p1.x - nx2 * hw, 0.025f, p1.z - nz2 * hw, 0f, v1,
                1f, 1f, 1f,
                PbrMaterials.ASPHALT,
                aoBottom = 0.94f, aoTop = 0.94f
            )

            // 2. Concrete K-Rail Jersey Barriers + Raised Granite Sidewalks + Neon Shoulder Edges
            val curbIn = hw
            val barrierIn = hw + 0.16f
            val barrierTop = hw + 0.58f
            val sidewalkOut = hw + 3.4f

            // Glowing Neon Shoulder Strips bordering the wet asphalt (Cyan left, Magenta right)
            b.addQuad(
                p0.x - nx * (curbIn + 0.02f), 0.042f, p0.z - nz * (curbIn + 0.02f), 0f, v0,
                p0.x - nx * (curbIn - 0.18f), 0.042f, p0.z - nz * (curbIn - 0.18f), 1f, v0,
                p1.x - nx2 * (curbIn - 0.18f), 0.042f, p1.z - nz2 * (curbIn - 0.18f), 1f, v1,
                p1.x - nx2 * (curbIn + 0.02f), 0.042f, p1.z - nz2 * (curbIn + 0.02f), 0f, v1,
                0.04f, 0.92f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.92f
            )
            b.addQuad(
                p0.x + nx * (curbIn - 0.18f), 0.042f, p0.z + nz * (curbIn - 0.18f), 0f, v0,
                p0.x + nx * (curbIn + 0.02f), 0.042f, p0.z + nz * (curbIn + 0.02f), 1f, v0,
                p1.x + nx2 * (curbIn + 0.02f), 0.042f, p1.z + nz2 * (curbIn + 0.02f), 1f, v1,
                p1.x + nx2 * (curbIn - 0.18f), 0.042f, p1.z + nz2 * (curbIn - 0.18f), 0f, v1,
                1.0f, 0.22f, 0.58f, PbrMaterials.CHROME, emissiveRole = 0.92f
            )

            // Red/White Motorsport Apex Rumble Curbs on sharper bends
            if (!world.tunnelMask[i] && kotlin.math.abs(turnCurv) > 0.012f) {
                val apexSide = if (turnCurv > 0f) -1f else 1f
                val isRed = (i % 2 == 0)
                val cr = if (isRed) 0.96f else 0.95f
                val cg = if (isRed) 0.12f else 0.95f
                val cb = if (isRed) 0.16f else 0.96f
                val rIn = curbIn - 0.55f
                val rOut = curbIn - 0.16f
                if (apexSide < 0f) {
                    b.addQuad(
                        p0.x - nx * rOut, 0.045f, p0.z - nz * rOut, 0f, 0f,
                        p0.x - nx * rIn, 0.040f, p0.z - nz * rIn, 1f, 0f,
                        p1.x - nx2 * rIn, 0.040f, p1.z - nz2 * rIn, 1f, 1f,
                        p1.x - nx2 * rOut, 0.045f, p1.z - nz2 * rOut, 0f, 1f,
                        cr, cg, cb, PbrMaterials.CALIPER_OR_MARKING
                    )
                } else {
                    b.addQuad(
                        p0.x + nx * rIn, 0.040f, p0.z + nz * rIn, 0f, 0f,
                        p0.x + nx * rOut, 0.045f, p0.z + nz * rOut, 1f, 0f,
                        p1.x + nx2 * rOut, 0.045f, p1.z + nz2 * rOut, 1f, 1f,
                        p1.x + nx2 * rIn, 0.040f, p1.z + nz2 * rIn, 0f, 1f,
                        cr, cg, cb, PbrMaterials.CALIPER_OR_MARKING
                    )
                }
            }

            // Curb bevel (road -> sidewalk height, +Y CCW)
            b.addQuad(
                p0.x - nx * barrierIn, 0.22f, p0.z - nz * barrierIn, 0f, v0,
                p0.x - nx * curbIn, 0.03f, p0.z - nz * curbIn, 1f, v0,
                p1.x - nx2 * curbIn, 0.03f, p1.z - nz2 * curbIn, 1f, v1,
                p1.x - nx2 * barrierIn, 0.22f, p1.z - nz2 * barrierIn, 0f, v1,
                0.30f, 0.33f, 0.38f, PbrMaterials.INTERIOR, aoBottom = 0.65f, aoTop = 0.92f
            )
            b.addQuad(
                p0.x + nx * curbIn, 0.03f, p0.z + nz * curbIn, 0f, v0,
                p0.x + nx * barrierIn, 0.22f, p0.z + nz * barrierIn, 1f, v0,
                p1.x + nx2 * barrierIn, 0.22f, p1.z + nz2 * barrierIn, 1f, v1,
                p1.x + nx2 * curbIn, 0.03f, p1.z + nz2 * curbIn, 0f, v1,
                0.30f, 0.33f, 0.38f, PbrMaterials.INTERIOR, aoBottom = 0.92f, aoTop = 0.65f
            )

            // Jersey Barrier Inward Sloped Face (+N on left, -N on right)
            b.addQuad(
                p0.x - nx * barrierTop, 0.22f, p0.z - nz * barrierTop, 0f, v0,
                p1.x - nx2 * barrierTop, 0.22f, p1.z - nz2 * barrierTop, 1f, v1,
                p1.x - nx2 * barrierTop, 0.88f, p1.z - nz2 * barrierTop, 1f, v1 + 1f,
                p0.x - nx * barrierTop, 0.88f, p0.z - nz * barrierTop, 0f, v0 + 1f,
                0.42f, 0.45f, 0.52f, PbrMaterials.CHROME, aoBottom = 0.50f, aoTop = 0.95f
            )
            b.addQuad(
                p1.x + nx2 * barrierTop, 0.22f, p1.z + nz2 * barrierTop, 0f, v1,
                p0.x + nx * barrierTop, 0.22f, p0.z + nz * barrierTop, 1f, v0,
                p0.x + nx * barrierTop, 0.88f, p0.z + nz * barrierTop, 1f, v0 + 1f,
                p1.x + nx2 * barrierTop, 0.88f, p1.z + nz2 * barrierTop, 0f, v1 + 1f,
                0.42f, 0.45f, 0.52f, PbrMaterials.CHROME, aoBottom = 0.50f, aoTop = 0.95f
            )

            // Raised Granite Sidewalk Promenade outside barriers (+Y CCW)
            if (!world.tunnelMask[i]) {
                b.addQuad(
                    p0.x - nx * sidewalkOut, 0.22f, p0.z - nz * sidewalkOut, 0f, v0,
                    p0.x - nx * barrierTop, 0.22f, p0.z - nz * barrierTop, 1f, v0,
                    p1.x - nx2 * barrierTop, 0.22f, p1.z - nz2 * barrierTop, 1f, v1,
                    p1.x - nx2 * sidewalkOut, 0.22f, p1.z - nz2 * sidewalkOut, 0f, v1,
                    0.22f, 0.25f, 0.30f, PbrMaterials.INTERIOR, aoBottom = 0.78f, aoTop = 0.85f
                )
                b.addQuad(
                    p0.x + nx * barrierTop, 0.22f, p0.z + nz * barrierTop, 0f, v0,
                    p0.x + nx * sidewalkOut, 0.22f, p0.z + nz * sidewalkOut, 1f, v0,
                    p1.x + nx2 * sidewalkOut, 0.22f, p1.z + nz2 * sidewalkOut, 1f, v1,
                    p1.x + nx2 * barrierTop, 0.22f, p1.z + nz2 * barrierTop, 0f, v1,
                    0.22f, 0.25f, 0.30f, PbrMaterials.INTERIOR, aoBottom = 0.85f, aoTop = 0.78f
                )
            }

            // Guardrail Structural I-Beam Posts + Chevron Neon Guide Strips (inward-facing)
            if (i % 2 == 0) {
                b.addBox(p0.x - nx * (barrierTop + 0.14f), 0.50f, p0.z - nz * (barrierTop + 0.14f), 0.22f, 0.94f, 0.22f, 0.26f, 0.30f, 0.36f, PbrMaterials.CHROME, aoBottom = 0.45f)
                b.addBox(p0.x + nx * (barrierTop + 0.14f), 0.50f, p0.z + nz * (barrierTop + 0.14f), 0.22f, 0.94f, 0.22f, 0.26f, 0.30f, 0.36f, PbrMaterials.CHROME, aoBottom = 0.45f)

                val isSharpTurn = kotlin.math.abs(turnCurv) > 0.015f
                val leftR = if (isSharpTurn) 1.0f else 0.05f
                val leftG = if (isSharpTurn) 0.72f else 0.90f
                val leftB = if (isSharpTurn) 0.10f else 1.0f
                b.addQuad(
                    p0.x - nx * (barrierTop - 0.04f), 0.52f, p0.z - nz * (barrierTop - 0.04f), 0f, 0f,
                    p1.x - nx2 * (barrierTop - 0.04f), 0.52f, p1.z - nz2 * (barrierTop - 0.04f), 1f, 0f,
                    p1.x - nx2 * (barrierTop - 0.04f), 0.62f, p1.z - nz2 * (barrierTop - 0.04f), 1f, 1f,
                    p0.x - nx * (barrierTop - 0.04f), 0.62f, p0.z - nz * (barrierTop - 0.04f), 0f, 1f,
                    leftR, leftG, leftB, PbrMaterials.CHROME, emissiveRole = 0.92f
                )
                b.addQuad(
                    p1.x + nx2 * (barrierTop - 0.04f), 0.52f, p1.z + nz2 * (barrierTop - 0.04f), 0f, 0f,
                    p0.x + nx * (barrierTop - 0.04f), 0.52f, p0.z + nz * (barrierTop - 0.04f), 1f, 0f,
                    p0.x + nx * (barrierTop - 0.04f), 0.62f, p0.z + nz * (barrierTop - 0.04f), 1f, 1f,
                    p1.x + nx2 * (barrierTop - 0.04f), 0.62f, p1.z + nz2 * (barrierTop - 0.04f), 0f, 1f,
                    if (isSharpTurn) 1.0f else 1.0f,
                    if (isSharpTurn) 0.72f else 0.24f,
                    if (isSharpTurn) 0.10f else 0.50f,
                    PbrMaterials.CHROME, emissiveRole = 0.92f
                )
            }

            // 3. Enclosed Subway Underpass Tunnel Roof, Concrete Walls, Structural Ribs, Fans & Ceiling Lights
            if (world.tunnelMask[i]) {
                val wallX = barrierTop + 0.15f
                val wallH = 6.2f

                // Left & Right Concrete Tunnel Walls (facing inward toward road: +N left, -N right)
                b.addQuad(
                    p0.x - nx * wallX, 0.84f, p0.z - nz * wallX, 0f, v0,
                    p1.x - nx2 * wallX, 0.84f, p1.z - nz2 * wallX, 1f, v1,
                    p1.x - nx2 * wallX, wallH, p1.z - nz2 * wallX, 1f, v1 + 2f,
                    p0.x - nx * wallX, wallH, p0.z - nz * wallX, 0f, v0 + 2f,
                    0.24f, 0.27f, 0.34f, PbrMaterials.INTERIOR, aoBottom = 0.45f, aoTop = 0.85f
                )
                b.addQuad(
                    p1.x + nx2 * wallX, 0.84f, p1.z + nz2 * wallX, 0f, v1,
                    p0.x + nx * wallX, 0.84f, p0.z + nz * wallX, 1f, v0,
                    p0.x + nx * wallX, wallH, p0.z + nz * wallX, 1f, v0 + 2f,
                    p1.x + nx2 * wallX, wallH, p1.z + nz2 * wallX, 0f, v1 + 2f,
                    0.24f, 0.27f, 0.34f, PbrMaterials.INTERIOR, aoBottom = 0.45f, aoTop = 0.85f
                )
                // Exterior tunnel walls (facing outward away from road: -N left, +N right)
                b.addQuad(
                    p1.x - nx2 * (wallX + 0.5f), 0.2f, p1.z - nz2 * (wallX + 0.5f), 0f, v1,
                    p0.x - nx * (wallX + 0.5f), 0.2f, p0.z - nz * (wallX + 0.5f), 1f, v0,
                    p0.x - nx * (wallX + 0.5f), wallH + 0.6f, p0.z - nz * (wallX + 0.5f), 1f, v0 + 2f,
                    p1.x - nx2 * (wallX + 0.5f), wallH + 0.6f, p1.z - nz2 * (wallX + 0.5f), 0f, v1 + 2f,
                    0.16f, 0.18f, 0.22f, PbrMaterials.INTERIOR, aoBottom = 0.5f, aoTop = 0.9f
                )
                b.addQuad(
                    p0.x + nx * (wallX + 0.5f), 0.2f, p0.z + nz * (wallX + 0.5f), 0f, v0,
                    p1.x + nx2 * (wallX + 0.5f), 0.2f, p1.z + nz2 * (wallX + 0.5f), 1f, v1,
                    p1.x + nx2 * (wallX + 0.5f), wallH + 0.6f, p1.z + nz2 * (wallX + 0.5f), 1f, v1 + 2f,
                    p0.x + nx * (wallX + 0.5f), wallH + 0.6f, p0.z + nz * (wallX + 0.5f), 0f, v0 + 2f,
                    0.16f, 0.18f, 0.22f, PbrMaterials.INTERIOR, aoBottom = 0.5f, aoTop = 0.9f
                )

                // Tunnel Roof Slab (Underside facing -Y down into tunnel + Overpass Top Deck facing +Y sky)
                b.addQuad(
                    p0.x - nx * wallX, wallH, p0.z - nz * wallX, 0f, v0,
                    p1.x - nx2 * wallX, wallH, p1.z - nz2 * wallX, 0f, v1,
                    p1.x + nx2 * wallX, wallH, p1.z + nz2 * wallX, 1f, v1,
                    p0.x + nx * wallX, wallH, p0.z + nz * wallX, 1f, v0,
                    0.14f, 0.16f, 0.20f, PbrMaterials.INTERIOR, aoBottom = 0.45f, aoTop = 0.45f
                )
                b.addQuad(
                    p0.x - nx * (wallX + 0.5f), wallH + 0.6f, p0.z - nz * (wallX + 0.5f), 0f, v0,
                    p0.x + nx * (wallX + 0.5f), wallH + 0.6f, p0.z + nz * (wallX + 0.5f), 1f, v0,
                    p1.x + nx2 * (wallX + 0.5f), wallH + 0.6f, p1.z + nz2 * (wallX + 0.5f), 1f, v1,
                    p1.x - nx2 * (wallX + 0.5f), wallH + 0.6f, p1.z - nz2 * (wallX + 0.5f), 0f, v1,
                    0.14f, 0.16f, 0.20f, PbrMaterials.INTERIOR, aoBottom = 0.7f, aoTop = 0.7f
                )

                // Twin Overhead Subway Fluorescent / Neon LED Light Strips (facing -Y down onto road)
                for (lightSide in floatArrayOf(-hw * 0.45f, hw * 0.45f)) {
                    b.addQuad(
                        p0.x + nx * (lightSide - 0.28f), wallH - 0.06f, p0.z + nz * (lightSide - 0.28f), 0f, 0f,
                        p1.x + nx2 * (lightSide - 0.28f), wallH - 0.06f, p1.z + nz2 * (lightSide - 0.28f), 0f, 1f,
                        p1.x + nx2 * (lightSide + 0.28f), wallH - 0.06f, p1.z + nz2 * (lightSide + 0.28f), 1f, 1f,
                        p0.x + nx * (lightSide + 0.28f), wallH - 0.06f, p0.z + nz * (lightSide + 0.28f), 1f, 0f,
                        0.72f, 0.94f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL
                    )
                }

                // Tunnel Wall Safety Accent Rail + Glowing Metro Directional Wall Lightboxes + Ceiling Jet Fans
                if (i % 2 == 0) {
                    b.addQuad(
                        p0.x - nx * (wallX - 0.06f), 2.15f, p0.z - nz * (wallX - 0.06f), 0f, 0f,
                        p1.x - nx2 * (wallX - 0.06f), 2.15f, p1.z - nz2 * (wallX - 0.06f), 1f, 0f,
                        p1.x - nx2 * (wallX - 0.06f), 2.32f, p1.z - nz2 * (wallX - 0.06f), 1f, 1f,
                        p0.x - nx * (wallX - 0.06f), 2.32f, p0.z - nz * (wallX - 0.06f), 0f, 1f,
                        1.0f, 0.62f, 0.10f, PbrMaterials.CHROME, emissiveRole = 0.88f
                    )
                    b.addQuad(
                        p1.x + nx2 * (wallX - 0.06f), 2.15f, p1.z + nz2 * (wallX - 0.06f), 0f, 0f,
                        p0.x + nx * (wallX - 0.06f), 2.15f, p0.z + nz * (wallX - 0.06f), 1f, 0f,
                        p0.x + nx * (wallX - 0.06f), 2.32f, p0.z + nz * (wallX - 0.06f), 1f, 1f,
                        p1.x + nx2 * (wallX - 0.06f), 2.32f, p1.z + nz2 * (wallX - 0.06f), 0f, 1f,
                        1.0f, 0.62f, 0.10f, PbrMaterials.CHROME, emissiveRole = 0.88f
                    )
                }
                if (i % 5 == 1) {
                    // Illuminated Metro Station Wall Lightbox Panels
                    b.addBox(p0.x - nx * (wallX - 0.12f), 3.65f, p0.z - nz * (wallX - 0.12f), 0.14f, 0.95f, 2.2f, 0.06f, 0.86f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.88f)
                    b.addBox(p0.x + nx * (wallX - 0.12f), 3.65f, p0.z + nz * (wallX - 0.12f), 0.14f, 0.95f, 2.2f, 1.0f, 0.30f, 0.62f, PbrMaterials.CHROME, emissiveRole = 0.88f)
                }
                if (i % 3 == 0) {
                    b.addBox(p0.x, wallH - 0.22f, p0.z, wallX * 1.95f, 0.36f, 0.45f, 0.12f, 0.14f, 0.18f, PbrMaterials.CHROME)
                }
                if (i % 6 == 2) {
                    // Twin Suspended Tunnel Jet Ventilation Turbines
                    for (fanSide in floatArrayOf(-2.6f, 2.6f)) {
                        val fx = p0.x + nx * fanSide
                        val fz = p0.z + nz * fanSide
                        b.addBox(fx, wallH - 0.58f, fz, 1.15f, 0.72f, 1.85f, 0.18f, 0.21f, 0.26f, PbrMaterials.CHROME)
                        b.addBox(fx, wallH - 0.58f, fz, 1.20f, 0.16f, 0.22f, 0.0f, 0.92f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.85f)
                    }
                }

                // Tunnel Entrance / Exit Glowing Portal Arch Frame
                val prevTunnel = i > 0 && world.tunnelMask[i - 1]
                val nextTunnel = i + 1 < world.tunnelMask.size && world.tunnelMask[i + 1]
                if (!prevTunnel || !nextTunnel) {
                    b.addBox(p0.x, wallH + 0.15f, p0.z, wallX * 2.15f, 0.65f, 0.85f, 0.22f, 0.25f, 0.30f, PbrMaterials.CHROME)
                    b.addBox(p0.x, wallH - 0.20f, p0.z, wallX * 1.92f, 0.18f, 0.14f, 0.0f, 0.92f, 1.0f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
                }
            }

            // 4. Multi-Lane Markings, Amber Double Center Divider, 3D Cat's-Eye Studs & Crosswalks (+Y CCW)
            val edgeIn = hw - 0.56f
            val edgeOut = hw - 0.34f
            b.addQuad(
                p0.x - nx * edgeOut, 0.036f, p0.z - nz * edgeOut, 0f, v0,
                p0.x - nx * edgeIn, 0.036f, p0.z - nz * edgeIn, 1f, v0,
                p1.x - nx2 * edgeIn, 0.036f, p1.z - nz2 * edgeIn, 1f, v1,
                p1.x - nx2 * edgeOut, 0.036f, p1.z - nz2 * edgeOut, 0f, v1,
                0.92f, 0.95f, 0.98f, PbrMaterials.CALIPER_OR_MARKING
            )
            b.addQuad(
                p0.x + nx * edgeIn, 0.036f, p0.z + nz * edgeIn, 0f, v0,
                p0.x + nx * edgeOut, 0.036f, p0.z + nz * edgeOut, 1f, v0,
                p1.x + nx2 * edgeOut, 0.036f, p1.z + nz2 * edgeOut, 1f, v1,
                p1.x + nx2 * edgeIn, 0.036f, p1.z + nz2 * edgeIn, 0f, v1,
                0.92f, 0.95f, 0.98f, PbrMaterials.CALIPER_OR_MARKING
            )

            // Double Amber Center Divider (+Y CCW)
            for (divSign in floatArrayOf(-1f, 1f)) {
                val dIn = divSign * 0.17f - 0.06f
                val dOut = divSign * 0.17f + 0.06f
                b.addQuad(
                    p0.x + nx * dIn, 0.038f, p0.z + nz * dIn, 0f, 0f,
                    p0.x + nx * dOut, 0.038f, p0.z + nz * dOut, 1f, 0f,
                    p1.x + nx2 * dOut, 0.038f, p1.z + nz2 * dOut, 1f, 1f,
                    p1.x + nx2 * dIn, 0.038f, p1.z + nz2 * dIn, 0f, 1f,
                    1.0f, 0.80f, 0.18f, PbrMaterials.CALIPER_OR_MARKING
                )
            }

            // Crisp White Dashed Multi-Lane Separators + 3D Emissive Cat's-Eye Studs
            if (i % 2 == 0) {
                for (laneSign in floatArrayOf(-1f, 1f)) {
                    val laneCenter = laneSign * hw * 0.50f
                    b.addQuad(
                        p0.x + nx * (laneCenter - 0.10f), 0.038f, p0.z + nz * (laneCenter - 0.10f), 0f, 0f,
                        p0.x + nx * (laneCenter + 0.10f), 0.038f, p0.z + nz * (laneCenter + 0.10f), 1f, 0f,
                        p1.x + nx2 * (laneCenter + 0.10f), 0.038f, p1.z + nz2 * (laneCenter + 0.10f), 1f, 1f,
                        p1.x + nx2 * (laneCenter - 0.10f), 0.038f, p1.z + nz2 * (laneCenter - 0.10f), 0f, 1f,
                        0.92f, 0.94f, 0.98f, PbrMaterials.CALIPER_OR_MARKING
                    )
                    if (!world.intersectionMask[i]) {
                        b.addBox(p0.x + nx * laneCenter, 0.044f, p0.z + nz * laneCenter, 0.18f, 0.035f, 0.18f, 0.14f, 0.16f, 0.20f, PbrMaterials.CHROME)
                        b.addBox(p0.x + nx * laneCenter, 0.056f, p0.z + nz * laneCenter, 0.11f, 0.025f, 0.11f, 0.78f, 0.96f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.92f)
                    }
                }
                if (!world.intersectionMask[i]) {
                    // Amber center cat's-eye road reflector stud
                    b.addBox(p0.x, 0.044f, p0.z, 0.18f, 0.035f, 0.18f, 0.14f, 0.16f, 0.20f, PbrMaterials.CHROME)
                    b.addBox(p0.x, 0.056f, p0.z, 0.11f, 0.025f, 0.11f, 1.0f, 0.72f, 0.12f, PbrMaterials.CHROME, emissiveRole = 0.95f)
                }
            }

            // Zebra Pedestrian Crosswalk Bars at Street Intersections (+Y CCW)
            if (world.intersectionMask[i]) {
                val barCount = 8
                val span = (hw * 1.78f) / barCount
                for (bar in 0 until barCount) {
                    val latA = -hw * 0.89f + bar * span + 0.18f
                    val latB = latA + span * 0.56f
                    b.addQuad(
                        p0.x + nx * latA, 0.041f, p0.z + nz * latA, 0f, 0f,
                        p0.x + nx * latB, 0.041f, p0.z + nz * latB, 1f, 0f,
                        p0.x + nx * latB + tx * 2.8f, 0.041f, p0.z + nz * latB + tz * 2.8f, 1f, 1f,
                        p0.x + nx * latA + tx * 2.8f, 0.041f, p0.z + nz * latA + tz * 2.8f, 0f, 1f,
                        0.94f, 0.95f, 0.98f, PbrMaterials.CALIPER_OR_MARKING
                    )
                }
            }

            // Start & Finish Checkered Line Strips (+Y CCW)
            if (i == startCheckIdx || i == finishCheckIdx) {
                val numChecks = 12
                val spanW = (hw * 2f) / numChecks
                for (c in 0 until numChecks) {
                    val latA = -hw + c * spanW
                    val latB = latA + spanW
                    val isWhite = (c % 2 == 0)
                    val col = if (isWhite) 0.95f else 0.06f
                    b.addQuad(
                        p0.x + nx * latA, 0.043f, p0.z + nz * latA, 0f, 0f,
                        p0.x + nx * latB, 0.043f, p0.z + nz * latB, 1f, 0f,
                        p0.x + nx * latB + tx * 2.4f, 0.043f, p0.z + nz * latB + tz * 2.4f, 1f, 1f,
                        p0.x + nx * latA + tx * 2.4f, 0.043f, p0.z + nz * latA + tz * 2.4f, 0f, 1f,
                        col, col, col, PbrMaterials.CALIPER_OR_MARKING
                    )
                }
            }
        }
        return b.build()
    }

    fun buildEnvironmentMesh(world: TrackWorld, propDensityStep: Int = 1): PbrGpuMesh {
        val b = PbrMeshBuilder(98304)

        // Full Urban Night Concrete City Ground Plane (covers deep point-to-point sprints & circuits)
        b.addQuad(
            -1400f, -0.06f, -1600f, 0f, 0f,
            -1400f, -0.06f, 1000f, 0f, 60f,
            1400f, -0.06f, 1000f, 60f, 60f,
            1400f, -0.06f, -1600f, 60f, 0f,
            0.08f, 0.09f, 0.11f, PbrMaterials.INTERIOR, aoBottom = 0.8f, aoTop = 0.8f
        )

        // Detailed Multi-Tiered Street-Canyon Buildings with Recessed Lobbies, Awnings, Rooftop Signs & Blade Signs
        for ((idx, box) in world.buildings.withIndex()) {
            val w = box.width
            val d = box.depth
            val h = box.height
            val uReps = (w / 10f).coerceIn(1f, 4f)
            val vReps = (h / 20f).coerceIn(1f, 6f)

            val (ar, ag, ab) = when (box.accentColorIndex) {
                0 -> Triple(0.05f, 0.88f, 1.0f)
                1 -> Triple(1.0f, 0.22f, 0.55f)
                else -> Triple(1.0f, 0.76f, 0.24f)
            }

            // Ground Podium Concrete Base + Architectural Cornice Ledge
            b.addBox(
                box.x, 2.3f, box.z,
                w * 1.06f, 4.6f, d * 1.06f,
                0.20f, 0.22f, 0.26f, PbrMaterials.INTERIOR, aoBottom = 0.42f, aoTop = 0.90f
            )
            b.addBox(
                box.x, 4.7f, box.z,
                w * 1.12f, 0.35f, d * 1.12f,
                0.12f, 0.13f, 0.16f, PbrMaterials.CHROME
            )

            // Street-Level Illuminated Storefront Windows, Recessed Lobby Portals & Neon Blade Signs
            if (box.hasStorefront) {
                val storeGlowR = if (idx % 3 == 0) 0.15f else if (idx % 3 == 1) 1.0f else 1.0f
                val storeGlowG = if (idx % 3 == 0) 0.92f else if (idx % 3 == 1) 0.78f else 0.26f
                val storeGlowB = if (idx % 3 == 0) 1.0f else if (idx % 3 == 1) 0.42f else 0.58f
                b.addBox(
                    box.x, 1.95f, box.z,
                    w * 1.075f, 2.4f, d * 1.075f,
                    storeGlowR, storeGlowG, storeGlowB, PbrMaterials.CHROME,
                    emissiveRole = 0.78f
                )
                // Recessed Smoked-Glass Lobby Mullion Pillars
                b.addBox(box.x, 1.95f, box.z, w * 1.095f, 2.55f, d * 0.24f, 0.06f, 0.08f, 0.12f, PbrMaterials.GLASS)
                b.addBox(box.x, 1.95f, box.z, w * 0.24f, 2.55f, d * 1.095f, 0.06f, 0.08f, 0.12f, PbrMaterials.GLASS)
                // Dark Steel Sidewalk Awning Canopy + Subtle LED Under-Edge Trim
                b.addBox(
                    box.x, 3.55f, box.z,
                    w * 1.18f, 0.22f, d * 1.18f,
                    0.12f, 0.13f, 0.16f, PbrMaterials.INTERIOR
                )
                b.addBox(
                    box.x, 3.43f, box.z,
                    w * 1.19f, 0.07f, d * 1.19f,
                    ar, ag, ab, PbrMaterials.CHROME, emissiveRole = 0.75f
                )
                // Vertical Projecting Neon Alley Blade Signs on Street-Facing Corners
                val signOffX = if (idx % 2 == 0) w * 0.62f else -w * 0.62f
                val signOffZ = if ((idx / 2) % 2 == 0) d * 0.62f else -d * 0.62f
                val signH = 4.5f + (idx % 3) * 1.6f
                val signBaseY = 6.2f + signH * 0.5f
                b.addBox(box.x + signOffX, signBaseY, box.z + signOffZ, 0.34f, signH, 1.35f, 0.12f, 0.14f, 0.18f, PbrMaterials.CHROME)
                b.addBox(box.x + signOffX, signBaseY, box.z + signOffZ, 0.42f, signH * 0.86f, 1.05f, ar, ag, ab, PbrMaterials.CHROME, emissiveRole = 0.92f)
            }

            // Main Glass Curtain-Wall Tower (samples detailed 384x384 buildingAtlasTex)
            b.addBox(
                box.x, h * 0.44f + 4.4f, box.z,
                w, h * 0.86f, d,
                1f, 1f, 1f, PbrMaterials.BUILDING,
                uvScaleU = uReps, uvScaleV = vReps,
                aoBottom = 0.55f, aoTop = 1.0f
            )

            // Architectural Setback Crown Tier
            if (h > 42f) {
                val crownH = h * 0.18f
                b.addBox(
                    box.x, h * 0.88f + crownH * 0.5f, box.z,
                    w * 0.72f, crownH, d * 0.72f,
                    1f, 1f, 1f, PbrMaterials.BUILDING,
                    uvScaleU = uReps * 0.8f, uvScaleV = 1.2f,
                    aoBottom = 0.75f, aoTop = 1.0f
                )
            }

            // Rooftop HVAC Units, Illuminated Skyline Signboards, Spire Antenna & Aviation Beacon
            val topY = if (h > 42f) h * 1.06f else h * 0.90f
            b.addBox(box.x, topY + 0.35f, box.z, w * 0.64f, 0.5f, d * 0.64f, 0.18f, 0.20f, 0.24f, PbrMaterials.CHROME)
            b.addBox(box.x - w * 0.18f, topY + 1.0f, box.z + d * 0.14f, 2.2f, 1.1f, 1.8f, 0.22f, 0.24f, 0.28f, PbrMaterials.CHROME)
            if (idx % 2 == 0) {
                b.addBox(box.x, topY + 0.75f, box.z, w * 0.52f, 0.28f, d * 0.52f, ar, ag, ab, PbrMaterials.CHROME, emissiveRole = 0.88f)
            }
            if (idx % 3 == 0) {
                // Rooftop Illuminated Billboard Frame
                b.addBox(box.x, topY + 2.35f, box.z, w * 0.56f, 2.2f, 0.28f, 0.12f, 0.14f, 0.18f, PbrMaterials.CHROME)
                b.addBox(box.x, topY + 2.35f, box.z, w * 0.48f, 1.55f, 0.36f, ar, ag, ab, PbrMaterials.CHROME, emissiveRole = 0.92f)
            }
            if (idx % 4 == 0) {
                b.addCylinderY(box.x, topY + 0.6f, topY + 6.5f, box.z, 0.14f, 0.04f, 5, 0.35f, 0.38f, 0.42f, PbrMaterials.CHROME)
                b.addBox(box.x, topY + 6.6f, box.z, 0.32f, 0.32f, 0.32f, 1.0f, 0.16f, 0.20f, PbrMaterials.CHROME, emissiveRole = EmissiveRoles.STEADY_FULL)
            }
        }

        // Roadside Streetlamps + Volumetric Halos, Cantilever Highway Signs, Traffic Gantries & Urban Trees
        val pts = world.splinePoints
        val step = (5 * propDensityStep).coerceAtLeast(4)
        for (i in 0 until pts.size - 1) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % pts.size]
            val dx = p1.x - p0.x
            val dz = p1.z - p0.z
            val len = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
            val nx = -dz / len
            val nz = dx / len

            // Traffic Signal Gantry + Illuminated Pedestrian Safety Bollards at Intersections
            if (world.intersectionMask[i]) {
                val mastDist = world.roadHalfWidth + 1.4f
                val mx = p0.x + nx * mastDist
                val mz = p0.z + nz * mastDist
                b.addCylinderY(mx, 0f, 7.2f, mz, 0.18f, 0.13f, 6, 0.24f, 0.27f, 0.32f, PbrMaterials.CHROME)
                // Horizontal overhang beam spanning partway across lane
                val spanW = world.roadHalfWidth * 1.1f
                val beamCx = mx - nx * spanW * 0.5f
                val beamCz = mz - nz * spanW * 0.5f
                b.addBox(beamCx, 6.85f, beamCz, spanW.coerceAtMost(11f), 0.24f, 0.24f, 0.24f, 0.27f, 0.32f, PbrMaterials.CHROME)
                // Hanging Signal Heads (Red / Amber / Green LED Lenses)
                for (sig in floatArrayOf(-2.4f, 0.2f)) {
                    val sx = beamCx - nx * sig
                    val sz = beamCz - nz * sig
                    b.addBox(sx, 6.25f, sz, 0.42f, 1.05f, 0.35f, 0.09f, 0.10f, 0.12f, PbrMaterials.INTERIOR)
                    val isGreen = (i % 36 < 18)
                    b.addBox(sx, 6.52f, sz, 0.24f, 0.22f, 0.40f, 1.0f, 0.14f, 0.10f, PbrMaterials.CHROME, emissiveRole = if (isGreen) 0.1f else 0.95f)
                    b.addBox(sx, 5.98f, sz, 0.24f, 0.22f, 0.40f, 0.10f, 1.0f, 0.45f, PbrMaterials.CHROME, emissiveRole = if (isGreen) 0.95f else 0.1f)
                }

                // Illuminated Sidewalk Corner Safety Bollards
                for (bSide in floatArrayOf(-1f, 1f)) {
                    val bx = p0.x + nx * (world.roadHalfWidth + 0.95f) * bSide
                    val bz = p0.z + nz * (world.roadHalfWidth + 0.95f) * bSide
                    b.addCylinderY(bx, 0.22f, 1.05f, bz, 0.12f, 0.11f, 6, 0.22f, 0.25f, 0.30f, PbrMaterials.CHROME)
                    b.addCylinderY(bx, 0.92f, 1.02f, bz, 0.125f, 0.125f, 6, 0.05f, 0.92f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.90f)
                }
            }

            if (world.tunnelMask[i]) continue

            // Cantilever Highway Overhead Route Board every 28 segments
            if (i > 6 && i % 28 == 12) {
                val signMastDist = world.roadHalfWidth + 1.65f
                val smx = p0.x - nx * signMastDist
                val smz = p0.z - nz * signMastDist
                b.addCylinderY(smx, 0f, 7.8f, smz, 0.22f, 0.16f, 6, 0.28f, 0.32f, 0.36f, PbrMaterials.CHROME)
                val boardCx = smx + nx * 3.8f
                val boardCz = smz + nz * 3.8f
                b.addBox(boardCx, 7.45f, boardCz, 6.4f, 0.26f, 0.26f, 0.28f, 0.32f, 0.36f, PbrMaterials.CHROME)
                b.addBox(boardCx + nx * 1.4f, 7.15f, boardCz + nz * 1.4f, 4.2f, 1.45f, 0.22f, 0.04f, 0.30f, 0.22f, PbrMaterials.CHROME)
                b.addBox(boardCx + nx * 1.4f, 7.52f, boardCz + nz * 1.4f, 3.6f, 0.18f, 0.28f, 0.05f, 0.94f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.88f)
                b.addBox(boardCx + nx * 1.4f, 6.82f, boardCz + nz * 1.4f, 3.6f, 0.16f, 0.28f, 1.0f, 0.78f, 0.16f, PbrMaterials.CHROME, emissiveRole = 0.82f)
            }

            if (i % step != 0) continue

            val sideSign = if ((i / step) % 2 == 0) -1f else 1f
            val poleDist = world.roadHalfWidth + 1.55f
            val px = p0.x + nx * poleDist * sideSign
            val pz = p0.z + nz * poleDist * sideSign

            // Sleek Streetlight Pole + Warm LED Luminaire + Downward Light-Halo Skirt & Wet Pool
            b.addCylinderY(px, 0f, 7.6f, pz, 0.12f, 0.08f, 6, 0.32f, 0.35f, 0.40f, PbrMaterials.CHROME, aoBottom = 0.5f)
            b.addBox(px - nx * sideSign * 0.9f, 7.5f, pz - nz * sideSign * 0.9f, 1.9f, 0.16f, 0.32f, 0.28f, 0.30f, 0.35f, PbrMaterials.CHROME)
            val lampX = px - nx * sideSign * 1.4f
            val lampZ = pz - nz * sideSign * 1.4f
            b.addBox(lampX, 7.38f, lampZ, 0.95f, 0.09f, 0.28f, 1.0f, 0.93f, 0.78f, PbrMaterials.CHROME, emissiveRole = 0.98f)
            // Soft downward luminaire glow skirt + reflected warm sidewalk light pool disc
            b.addCylinderY(lampX, 7.05f, 7.36f, lampZ, 0.58f, 0.24f, 8, 1.0f, 0.86f, 0.62f, PbrMaterials.CHROME, emissiveRole = 0.36f)
            b.addCylinderY(px, 0.222f, 0.232f, pz, 1.25f, 1.25f, 10, 0.95f, 0.80f, 0.52f, PbrMaterials.CHROME, emissiveRole = 0.28f)

            // Sidewalk Urban Planter & Tree on opposite side
            val treeDist = world.roadHalfWidth + 2.5f
            val tx = p0.x - nx * treeDist * sideSign
            val tz = p0.z - nz * treeDist * sideSign
            b.addBox(tx, 0.45f, tz, 1.4f, 0.5f, 1.4f, 0.24f, 0.26f, 0.30f, PbrMaterials.INTERIOR)
            b.addCylinderY(tx, 0.5f, 5.1f, tz, 0.20f, 0.11f, 6, 0.26f, 0.19f, 0.14f, PbrMaterials.FOLIAGE, aoBottom = 0.45f)
            b.addCylinderY(tx, 4.8f, 6.1f, tz, 1.55f, 0.25f, 7, 0.10f, 0.28f, 0.14f, PbrMaterials.FOLIAGE, aoBottom = 0.65f, aoTop = 1.0f)
            b.addCylinderY(tx, 5.5f, 6.9f, tz, 1.15f, 0.15f, 7, 0.13f, 0.34f, 0.16f, PbrMaterials.FOLIAGE, aoBottom = 0.75f, aoTop = 1.0f)
        }

        // Start Steel Truss Gantry
        val (startPos, startYaw) = world.startPosition(0)
        drawTrussGantry(b, startPos.x, startPos.z, startYaw, world.roadHalfWidth + 1.5f, isFinish = false)

        // Sprint Finish Line Steel Truss Gantry
        if (world.isSprint) {
            val (finPos, finYaw) = world.sampleAtProgress(0.985f, 0f)
            drawTrussGantry(b, finPos.x, finPos.z, finYaw, world.roadHalfWidth + 1.5f, isFinish = true)
        }

        return b.build()
    }

    private fun drawTrussGantry(
        b: PbrMeshBuilder,
        cx: Float,
        cz: Float,
        yaw: Float,
        span: Float,
        isFinish: Boolean
    ) {
        val archRightX = cos(yaw)
        val archRightZ = sin(yaw)
        val mainR = if (isFinish) 1.0f else 0.0f
        val mainG = if (isFinish) 0.22f else 0.92f
        val mainB = if (isFinish) 0.62f else 1.0f

        b.addBox(cx - archRightX * span, 4.6f, cz - archRightZ * span, 1.05f, 9.2f, 1.05f, 0.28f, 0.30f, 0.35f, PbrMaterials.CHROME, aoBottom = 0.45f)
        b.addBox(cx + archRightX * span, 4.6f, cz + archRightZ * span, 1.05f, 9.2f, 1.05f, 0.28f, 0.30f, 0.35f, PbrMaterials.CHROME, aoBottom = 0.45f)
        // Overhead Steel Box Truss + Neon Race Banner + LED Spotlights
        b.addBox(cx, 8.9f, cz, span * 2.15f, 1.25f, 1.35f, 0.16f, 0.18f, 0.22f, PbrMaterials.CARBON)
        b.addBox(cx, 8.9f, cz - 0.70f, span * 1.92f, 0.36f, 0.09f, mainR, mainG, mainB, PbrMaterials.CHROME, emissiveRole = 0.95f)
        b.addBox(cx, 8.9f, cz + 0.70f, span * 1.92f, 0.36f, 0.09f, 1.0f, 0.72f, 0.0f, PbrMaterials.CHROME, emissiveRole = 0.95f)
        b.addBox(cx, 9.7f, cz, span * 1.55f, 0.42f, 0.36f, mainR, mainG, mainB, PbrMaterials.CHROME, emissiveRole = 0.85f)
        for (spot in floatArrayOf(-span * 0.55f, 0f, span * 0.55f)) {
            b.addBox(cx + archRightX * spot, 8.18f, cz + archRightZ * spot, 0.55f, 0.14f, 0.45f, 0.95f, 0.97f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.98f)
        }
    }

    fun buildShowroomFloorMesh(): PbrGpuMesh {
        val b = PbrMeshBuilder(2048)
        // Wide dark studio floor with subtle wet/reflective slate surface
        b.addQuad(
            -42f, 0f, -42f, 0f, 0f,
            -42f, 0f, 42f, 0f, 12f,
            42f, 0f, 42f, 12f, 12f,
            42f, 0f, -42f, 12f, 0f,
            1f, 1f, 1f, PbrMaterials.ASPHALT, aoBottom = 0.9f, aoTop = 0.9f
        )
        // Raised Circular Turntable Plinth
        b.addCylinderY(0f, 0.005f, 0.045f, 0f, 3.25f, 3.15f, 48, 0.14f, 0.16f, 0.20f, PbrMaterials.CARBON, aoBottom = 0.6f, aoTop = 1.0f)
        // Subtle Brushed Steel Turntable Rim Ring
        b.addCylinderY(0f, 0.042f, 0.052f, 0f, 3.18f, 3.12f, 48, 0.0f, 0.88f, 1.0f, PbrMaterials.CHROME, emissiveRole = 0.7f)
        // Studio Backdrop Cyclorama Curved Wall Ring (inward facing)
        b.addCylinderY(0f, 0f, 12f, 0f, 24f, 24f, 40, 0.08f, 0.10f, 0.15f, PbrMaterials.INTERIOR, aoBottom = 0.45f, aoTop = 0.9f, inward = true)
        return b.build()
    }
}
