package com.example.game.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object PbrMaterials {
    const val PAINT = 0f
    const val CARBON = 1f
    const val GLASS = 2f
    const val RUBBER = 3f
    const val CHROME = 4f
    const val INTERIOR = 5f
    const val ASPHALT = 6f
    const val BUILDING = 7f
    const val WATER = 8f
    const val FOLIAGE = 9f
    const val CALIPER_OR_MARKING = 10f
    const val SHADOW_AO_DECAL = 11f
}

object EmissiveRoles {
    const val NONE = 0f
    const val STEADY_FULL = 1.0f
    const val BRAKE_LIGHT = 2.0f
    const val INDICATOR_LEFT = 3.0f
    const val INDICATOR_RIGHT = 4.0f
    const val HEADLIGHT = 5.0f
    const val EXHAUST_NITRO = 6.0f
}

class PbrGpuMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    private val vaoId: Int
    private val vboId: Int

    init {
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        vaoId = vaos[0]
        vboId = vbos[0]

        val buf = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(vertices).position(0)

        GLES30.glBindVertexArray(vaoId)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, buf, GLES30.GL_STATIC_DRAW)

        // Layout locations match ApexPbrShaders vertex layout(location = 0..5)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0)

        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 3 * 4)

        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 6 * 4)

        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, STRIDE_BYTES, 9 * 4)

        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 11 * 4)

        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 14 * 4)

        GLES30.glBindVertexArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun draw() {
        if (vertexCount == 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 17
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

data class GridPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val u: Float,
    val v: Float,
    val r: Float = 1f,
    val g: Float = 1f,
    val b: Float = 1f,
    val ao: Float = 1f
)

class PbrMeshBuilder(initialCapacityFloats: Int = 8192) {
    private var data = FloatArray(initialCapacityFloats.coerceAtLeast(256))
    private var size = 0

    private fun ensureCapacity(extra: Int) {
        val needed = size + extra
        if (needed > data.size) {
            var newCap = data.size * 2
            while (newCap < needed) newCap *= 2
            data = data.copyOf(newCap)
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        tx: Float, ty: Float, tz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float,
        materialId: Float,
        ao: Float = 1f,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        ensureCapacity(17)
        val arr = data
        var i = size
        arr[i++] = x; arr[i++] = y; arr[i++] = z
        arr[i++] = nx; arr[i++] = ny; arr[i++] = nz
        arr[i++] = tx; arr[i++] = ty; arr[i++] = tz
        arr[i++] = u; arr[i++] = v
        arr[i++] = r; arr[i++] = g; arr[i++] = b
        arr[i++] = materialId; arr[i++] = ao; arr[i++] = emissiveRole
        size = i
    }

    fun addTri(
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        r: Float, g: Float, b: Float,
        materialId: Float,
        ao1: Float = 1f, ao2: Float = 1f, ao3: Float = 1f,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val nLen = hypot(hypot(nx.toDouble(), ny.toDouble()), nz.toDouble()).toFloat().coerceAtLeast(1e-5f)
        nx /= nLen; ny /= nLen; nz /= nLen

        // Tangent along edge (u2-u1, v2-v1)
        val du1 = u2 - u1; val dv1 = v2 - v1
        val du2 = u3 - u1; val dv2 = v3 - v1
        val det = du1 * dv2 - du2 * dv1
        var tx: Float; var ty: Float; var tz: Float
        if (kotlin.math.abs(det) > 1e-6f) {
            val invDet = 1f / det
            tx = (dv2 * ux - dv1 * vx) * invDet
            ty = (dv2 * uy - dv1 * vy) * invDet
            tz = (dv2 * uz - dv1 * vz) * invDet
        } else {
            tx = ux; ty = uy; tz = uz
        }
        val tLen = hypot(hypot(tx.toDouble(), ty.toDouble()), tz.toDouble()).toFloat().coerceAtLeast(1e-5f)
        tx /= tLen; ty /= tLen; tz /= tLen

        addVertex(x1, y1, z1, nx, ny, nz, tx, ty, tz, u1, v1, r, g, b, materialId, ao1, emissiveRole)
        addVertex(x2, y2, z2, nx, ny, nz, tx, ty, tz, u2, v2, r, g, b, materialId, ao2, emissiveRole)
        addVertex(x3, y3, z3, nx, ny, nz, tx, ty, tz, u3, v3, r, g, b, materialId, ao3, emissiveRole)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        x4: Float, y4: Float, z4: Float, u4: Float, v4: Float,
        r: Float, g: Float, b: Float,
        materialId: Float,
        aoBottom: Float = 1f,
        aoTop: Float = 1f,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        addTri(x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, r, g, b, materialId, aoBottom, aoTop, aoTop, emissiveRole)
        addTri(x1, y1, z1, u1, v1, x3, y3, z3, u3, v3, x4, y4, z4, u4, v4, r, g, b, materialId, aoBottom, aoTop, aoBottom, emissiveRole)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        materialId: Float,
        uvScaleU: Float = 1f,
        uvScaleV: Float = 1f,
        aoBottom: Float = 1f,
        aoTop: Float = 1f,
        emissiveRole: Float = EmissiveRoles.NONE
    ) {
        val hx = w * 0.5f; val hy = h * 0.5f; val hz = d * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (-Z)
        addQuad(x0, y0, z0, 0f, 0f, x0, y1, z0, 0f, uvScaleV, x1, y1, z0, uvScaleU, uvScaleV, x1, y0, z0, uvScaleU, 0f, r, g, b, materialId, aoBottom, aoTop, emissiveRole)
        // Back (+Z)
        addQuad(x1, y0, z1, 0f, 0f, x1, y1, z1, 0f, uvScaleV, x0, y1, z1, uvScaleU, uvScaleV, x0, y0, z1, uvScaleU, 0f, r, g, b, materialId, aoBottom, aoTop, emissiveRole)
        // Left (-X)
        addQuad(x0, y0, z1, 0f, 0f, x0, y1, z1, 0f, uvScaleV, x0, y1, z0, uvScaleU, uvScaleV, x0, y0, z0, uvScaleU, 0f, r, g, b, materialId, aoBottom, aoTop, emissiveRole)
        // Right (+X)
        addQuad(x1, y0, z0, 0f, 0f, x1, y1, z0, 0f, uvScaleV, x1, y1, z1, uvScaleU, uvScaleV, x1, y0, z1, uvScaleU, 0f, r, g, b, materialId, aoBottom, aoTop, emissiveRole)
        // Top (+Y)
        addQuad(x0, y1, z0, 0f, 0f, x0, y1, z1, 0f, uvScaleV, x1, y1, z1, uvScaleU, uvScaleV, x1, y1, z0, uvScaleU, 0f, r, g, b, materialId, aoTop, aoTop, emissiveRole)
        // Bottom (-Y)
        addQuad(x0, y0, z1, 0f, 0f, x0, y0, z0, 0f, uvScaleV, x1, y0, z0, uvScaleU, uvScaleV, x1, y0, z1, uvScaleU, 0f, r, g, b, materialId, aoBottom, aoBottom, emissiveRole)
    }

    /**
     * Builds a smoothly shaded lofted surface from a 2D grid of points [rows][cols].
     * Computes area-weighted smooth normals and tangents across adjacent grid quads.
     */
    fun addSmoothGrid(
        grid: Array<Array<GridPoint>>,
        materialId: Float,
        emissiveRole: Float = EmissiveRoles.NONE,
        flipWinding: Boolean = false
    ) {
        val rows = grid.size
        if (rows < 2) return
        val cols = grid[0].size
        if (cols < 2) return

        val normX = Array(rows) { FloatArray(cols) }
        val normY = Array(rows) { FloatArray(cols) }
        val normZ = Array(rows) { FloatArray(cols) }
        val tanX = Array(rows) { FloatArray(cols) }
        val tanY = Array(rows) { FloatArray(cols) }
        val tanZ = Array(rows) { FloatArray(cols) }

        for (r in 0 until rows - 1) {
            for (c in 0 until cols - 1) {
                val p00 = grid[r][c]
                val p10 = grid[r + 1][c]
                val p11 = grid[r + 1][c + 1]
                val p01 = grid[r][c + 1]

                // Accumulate face normal from both triangles of quad
                accumulateTri(p00, p10, p11, r, c, r + 1, c, r + 1, c + 1, flipWinding, normX, normY, normZ, tanX, tanY, tanZ)
                accumulateTri(p00, p11, p01, r, c, r + 1, c + 1, r, c + 1, flipWinding, normX, normY, normZ, tanX, tanY, tanZ)
            }
        }

        // Normalize accumulated vertex normals & tangents
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val nLen = hypot(hypot(normX[r][c].toDouble(), normY[r][c].toDouble()), normZ[r][c].toDouble()).toFloat().coerceAtLeast(1e-5f)
                normX[r][c] /= nLen; normY[r][c] /= nLen; normZ[r][c] /= nLen

                val tLen = hypot(hypot(tanX[r][c].toDouble(), tanY[r][c].toDouble()), tanZ[r][c].toDouble()).toFloat()
                if (tLen > 1e-5f) {
                    tanX[r][c] /= tLen; tanY[r][c] /= tLen; tanZ[r][c] /= tLen
                } else {
                    tanX[r][c] = 1f; tanY[r][c] = 0f; tanZ[r][c] = 0f
                }
            }
        }

        fun emit(r: Int, c: Int) {
            val p = grid[r][c]
            addVertex(
                p.x, p.y, p.z,
                normX[r][c], normY[r][c], normZ[r][c],
                tanX[r][c], tanY[r][c], tanZ[r][c],
                p.u, p.v,
                p.r, p.g, p.b,
                materialId, p.ao, emissiveRole
            )
        }

        for (r in 0 until rows - 1) {
            for (c in 0 until cols - 1) {
                if (!flipWinding) {
                    emit(r, c); emit(r + 1, c); emit(r + 1, c + 1)
                    emit(r, c); emit(r + 1, c + 1); emit(r, c + 1)
                } else {
                    emit(r, c); emit(r + 1, c + 1); emit(r + 1, c)
                    emit(r, c); emit(r, c + 1); emit(r + 1, c + 1)
                }
            }
        }
    }

    private fun accumulateTri(
        a: GridPoint, b: GridPoint, c: GridPoint,
        ra: Int, ca: Int, rb: Int, cb: Int, rc: Int, cc: Int,
        flip: Boolean,
        nx: Array<FloatArray>, ny: Array<FloatArray>, nz: Array<FloatArray>,
        tx: Array<FloatArray>, ty: Array<FloatArray>, tz: Array<FloatArray>
    ) {
        val ux = b.x - a.x; val uy = b.y - a.y; val uz = b.z - a.z
        val vx = c.x - a.x; val vy = c.y - a.y; val vz = c.z - a.z
        var fnx = uy * vz - uz * vy
        var fny = uz * vx - ux * vz
        var fnz = ux * vy - uy * vx
        if (flip) {
            fnx = -fnx; fny = -fny; fnz = -fnz
        }
        nx[ra][ca] += fnx; ny[ra][ca] += fny; nz[ra][ca] += fnz
        nx[rb][cb] += fnx; ny[rb][cb] += fny; nz[rb][cb] += fnz
        nx[rc][cc] += fnx; ny[rc][cc] += fny; nz[rc][cc] += fnz

        val du1 = b.u - a.u; val dv1 = b.v - a.v
        val du2 = c.u - a.u; val dv2 = c.v - a.v
        val det = du1 * dv2 - du2 * dv1
        val ftx: Float; val fty: Float; val ftz: Float
        if (kotlin.math.abs(det) > 1e-6f) {
            val inv = 1f / det
            ftx = (dv2 * ux - dv1 * vx) * inv
            fty = (dv2 * uy - dv1 * vy) * inv
            ftz = (dv2 * uz - dv1 * vz) * inv
        } else {
            ftx = ux; fty = uy; ftz = uz
        }
        tx[ra][ca] += ftx; ty[ra][ca] += fty; tz[ra][ca] += ftz
        tx[rb][cb] += ftx; ty[rb][cb] += fty; tz[rb][cb] += ftz
        tx[rc][cc] += ftx; ty[rc][cc] += fty; tz[rc][cc] += ftz
    }

    fun addCylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        r0: Float, r1: Float, segments: Int,
        red: Float, green: Float, blue: Float,
        materialId: Float,
        aoBottom: Float = 0.8f,
        aoTop: Float = 1f,
        emissiveRole: Float = EmissiveRoles.NONE,
        inward: Boolean = false
    ) {
        val grid = Array(2) { row ->
            val y = if (row == 0) y0 else y1
            val rad = if (row == 0) r0 else r1
            val ao = if (row == 0) aoBottom else aoTop
            Array(segments + 1) { col ->
                val ang = (col.toFloat() / segments.toFloat()) * (2f * PI.toFloat())
                GridPoint(
                    x = cx + cos(ang) * rad,
                    y = y,
                    z = cz + sin(ang) * rad,
                    u = col.toFloat() / segments.toFloat(),
                    v = row.toFloat(),
                    r = red, g = green, b = blue,
                    ao = ao
                )
            }
        }
        addSmoothGrid(grid, materialId, emissiveRole, flipWinding = inward)
    }

    fun build(): PbrGpuMesh = PbrGpuMesh(data.copyOf(size))
}
