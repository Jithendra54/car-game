package com.example.game.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

private object PbrTextureCpuCache {
    private class TextureData(val width: Int, val height: Int, val rgba: ByteArray)

    private var asphaltAlbedo: TextureData? = null
    private var asphaltNormal: TextureData? = null
    private var carbonAlbedo: TextureData? = null
    private var carbonNormal: TextureData? = null
    private var buildingAtlas: TextureData? = null
    private var waterNormal: TextureData? = null
    private var tireTread: TextureData? = null

    @Synchronized
    fun ensureGenerated() {
        if (asphaltAlbedo != null) return
        buildAsphaltMaps(384)
        buildCarbonMaps(96)
        buildingAtlas = buildBuildingAtlas(384)
        waterNormal = buildWaterNormal(96)
        tireTread = buildTireTread(96)
    }

    fun getAsphaltAlbedo(): Pair<Int, ByteArray> { ensureGenerated(); val t = asphaltAlbedo!!; return t.width to t.rgba }
    fun getAsphaltNormal(): Pair<Int, ByteArray> { ensureGenerated(); val t = asphaltNormal!!; return t.width to t.rgba }
    fun getCarbonAlbedo(): Pair<Int, ByteArray> { ensureGenerated(); val t = carbonAlbedo!!; return t.width to t.rgba }
    fun getCarbonNormal(): Pair<Int, ByteArray> { ensureGenerated(); val t = carbonNormal!!; return t.width to t.rgba }
    fun getBuildingAtlas(): Pair<Int, ByteArray> { ensureGenerated(); val t = buildingAtlas!!; return t.width to t.rgba }
    fun getWaterNormal(): Pair<Int, ByteArray> { ensureGenerated(); val t = waterNormal!!; return t.width to t.rgba }
    fun getTireTread(): Pair<Int, ByteArray> { ensureGenerated(); val t = tireTread!!; return t.width to t.rgba }

    private fun hash2D(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return ((n and 0x7fffffff) / 2147483647f)
    }

    private fun smoothNoise(fx: Float, fy: Float, period: Int, seed: Int): Float {
        val x0 = floor(fx).toInt()
        val y0 = floor(fy).toInt()
        val tx = fx - x0
        val ty = fy - y0
        val sx = tx * tx * (3f - 2f * tx)
        val sy = ty * ty * (3f - 2f * ty)

        val ix0 = ((x0 % period) + period) % period
        val iy0 = ((y0 % period) + period) % period
        val ix1 = (ix0 + 1) % period
        val iy1 = (iy0 + 1) % period

        val n00 = hash2D(ix0, iy0, seed)
        val n10 = hash2D(ix1, iy0, seed)
        val n01 = hash2D(ix0, iy1, seed)
        val n11 = hash2D(ix1, iy1, seed)

        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    private fun fbmTile(u: Float, v: Float, baseFreq: Int, octaves: Int, seed: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = baseFreq
        var norm = 0f
        for (o in 0 until octaves) {
            sum += amp * smoothNoise(u * freq, v * freq, freq, seed + o * 31)
            norm += amp
            amp *= 0.5f
            freq *= 2
        }
        return sum / norm.coerceAtLeast(1e-4f)
    }

    private fun buildAsphaltMaps(size: Int) {
        val heightMap = FloatArray(size * size)
        val albedoBytes = ByteArray(size * size * 4)
        val normalBytes = ByteArray(size * size * 4)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val macro = fbmTile(u, v, 4, 3, 101)
                val aggregate = fbmTile(u, v, 24, 2, 207)
                val fine = hash2D(x, y, 313)
                val sparkle = if (fine > 0.965f) 0.14f else 0f

                // Expansion tar seam + organic wavy tar-filled road crack
                val crackWarp = (fbmTile(u, v, 6, 2, 419) - 0.5f) * 0.14f
                val tarSeam = if (abs(u - 0.5f) < 0.006f || abs(v - 0.5f) < 0.0045f || abs(u + crackWarp - 0.28f) < 0.0032f) 0.16f else 0f

                val grain = (macro * 0.40f + aggregate * 0.42f + fine * 0.18f + sparkle - tarSeam).coerceIn(0f, 1f)
                heightMap[y * size + x] = grain

                val puddleField = fbmTile(u, v, 3, 3, 555)
                val puddleDetail = fbmTile(u, v, 9, 2, 773)
                val wear1 = exp(-((u - 0.25f) * 13f) * ((u - 0.25f) * 13f))
                val wear2 = exp(-((u - 0.75f) * 13f) * ((u - 0.75f) * 13f))
                val wear = (wear1 + wear2).coerceIn(0f, 1f)

                val baseLum = (0.076f + grain * 0.095f + sparkle * 0.18f - wear * 0.028f - tarSeam * 0.22f).coerceIn(0.022f, 0.26f)
                val puddleShape = (puddleField * 0.78f + puddleDetail * 0.22f)
                val puddleMask = ((puddleShape - 0.41f) / 0.18f).coerceIn(0f, 1f)
                val wetnessPotential = (puddleMask * 0.92f + wear * 0.30f).coerceIn(0.10f, 0.995f)

                val idx = (y * size + x) * 4
                albedoBytes[idx] = (baseLum * 0.94f * 255f).toInt().coerceIn(0, 255).toByte()
                albedoBytes[idx + 1] = (baseLum * 0.99f * 255f).toInt().coerceIn(0, 255).toByte()
                albedoBytes[idx + 2] = (baseLum * 1.10f * 255f).toInt().coerceIn(0, 255).toByte()
                albedoBytes[idx + 3] = (wetnessPotential * 255f).toInt().coerceIn(0, 255).toByte()
            }
        }

        val strength = 3.8f
        for (y in 0 until size) {
            val yD = (y - 1 + size) % size
            val yU = (y + 1) % size
            for (x in 0 until size) {
                val xL = (x - 1 + size) % size
                val xR = (x + 1) % size
                val dx = (heightMap[y * size + xL] - heightMap[y * size + xR]) * strength
                val dy = (heightMap[yD * size + x] - heightMap[yU * size + x]) * strength
                val len = hypot(hypot(dx.toDouble(), dy.toDouble()), 1.0).toFloat()
                val idx = (y * size + x) * 4
                normalBytes[idx] = (((dx / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                normalBytes[idx + 1] = (((dy / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                normalBytes[idx + 2] = (((1f / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                normalBytes[idx + 3] = 255.toByte()
            }
        }
        asphaltAlbedo = TextureData(size, size, albedoBytes)
        asphaltNormal = TextureData(size, size, normalBytes)
    }

    private fun buildCarbonMaps(size: Int) {
        val albedoBytes = ByteArray(size * size * 4)
        val normalBytes = ByteArray(size * size * 4)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val cellX = (x / 2) and 3
                val cellY = (y / 2) and 3
                val warp = ((cellX + cellY) and 3) < 2
                val subX = (x and 1) - 0.5f
                val subY = (y and 1) - 0.5f
                val shade = if (warp) 0.22f + (0.05f - abs(subX) * 0.04f) else 0.07f + (0.03f - abs(subY) * 0.02f)
                val lum = (shade * 255f).toInt().coerceIn(0, 255)
                val idx = (y * size + x) * 4
                albedoBytes[idx] = lum.toByte()
                albedoBytes[idx + 1] = lum.toByte()
                albedoBytes[idx + 2] = (lum * 1.10f).toInt().coerceIn(0, 255).toByte()
                albedoBytes[idx + 3] = (if (warp) 225 else 110).toByte()

                val nx = if (warp) 0.62f else 0.42f
                val ny = if (warp) 0.44f else 0.62f
                normalBytes[idx] = (nx * 255f).toInt().coerceIn(0, 255).toByte()
                normalBytes[idx + 1] = (ny * 255f).toInt().coerceIn(0, 255).toByte()
                normalBytes[idx + 2] = (0.88f * 255f).toInt().coerceIn(0, 255).toByte()
                normalBytes[idx + 3] = 255.toByte()
            }
        }
        carbonAlbedo = TextureData(size, size, albedoBytes)
        carbonNormal = TextureData(size, size, normalBytes)
    }

    private fun buildBuildingAtlas(size: Int): TextureData {
        val bytes = ByteArray(size * size * 4)
        val cols = 18
        val rows = 32
        val cellW = (size / cols).coerceAtLeast(2)
        val cellH = (size / rows).coerceAtLeast(2)
        for (y in 0 until size) {
            val row = y / cellH
            val ly = (y % cellH).toFloat() / cellH
            val isMechanicalFloor = (row % 9 == 4)
            for (x in 0 until size) {
                val col = x / cellW
                val lx = (x % cellW).toFloat() / cellW
                val idx = (y * size + x) * 4
                val isSpandrel = ly < 0.20f || ly > 0.90f
                val isMullion = lx < 0.11f || lx > 0.90f
                val isTransom = !isSpandrel && !isMullion && abs(ly - 0.54f) < 0.035f
                if (isSpandrel || isMullion || isTransom) {
                    val baseStone = when {
                        isSpandrel -> 28
                        isTransom -> 36
                        else -> 44
                    }
                    val concrete = baseStone + (hash2D(col, row, 19) * 14f).toInt()
                    bytes[idx] = concrete.toByte()
                    bytes[idx + 1] = (concrete + 4).toByte()
                    bytes[idx + 2] = (concrete + 13).toByte()
                    bytes[idx + 3] = 0.toByte()
                } else if (isMechanicalFloor) {
                    // Louvered dark mechanical HVAC service band with subtle neon edge stripe
                    val louver = if (((ly * 12f).toInt() and 1) == 0) 20 else 34
                    val hasAccent = col % 4 == 0 && ly in 0.40f..0.52f
                    bytes[idx] = (if (hasAccent) 16 else louver).toByte()
                    bytes[idx + 1] = (if (hasAccent) 170 else louver + 2).toByte()
                    bytes[idx + 2] = (if (hasAccent) 215 else louver + 8).toByte()
                    bytes[idx + 3] = (if (hasAccent) 140 else 4).toByte()
                } else {
                    val isLit = hash2D(col, row, 901) > 0.42f
                    val warmRoll = hash2D(col, row, 907)
                    val blindsMask = if (ly < 0.38f && hash2D(col, row, 913) > 0.42f) 0.50f else 1.0f
                    val ceilingFixture = if (ly > 0.78f) 1.18f else 0.92f
                    val interiorDepth = (0.82f + 0.18f * (1f - abs(lx - 0.5f) * 1.4f)).coerceIn(0.65f, 1.0f)
                    if (isLit) {
                        val intensity = (0.58f + hash2D(col, row, 911) * 0.42f) * blindsMask * ceilingFixture * interiorDepth
                        val r: Int; val g: Int; val b: Int
                        when {
                            warmRoll < 0.48f -> {
                                r = (255 * intensity).toInt(); g = (214 * intensity).toInt(); b = (152 * intensity).toInt()
                            }
                            warmRoll < 0.80f -> {
                                r = (145 * intensity).toInt(); g = (232 * intensity).toInt(); b = (255 * intensity).toInt()
                            }
                            else -> {
                                r = (255 * intensity).toInt(); g = (95 * intensity).toInt(); b = (205 * intensity).toInt()
                            }
                        }
                        bytes[idx] = r.coerceIn(0, 255).toByte()
                        bytes[idx + 1] = g.coerceIn(0, 255).toByte()
                        bytes[idx + 2] = b.coerceIn(0, 255).toByte()
                        bytes[idx + 3] = (150 + (intensity * 95).toInt()).coerceIn(0, 255).toByte()
                    } else {
                        // Dark sky-reflecting curtain wall glass (non-zero alpha lets shader give crisp clearcoat mirror)
                        val skyGrad = (18 + ((1f - ly) * 14f) + hash2D(col, row, 919) * 14f).toInt()
                        bytes[idx] = skyGrad.toByte()
                        bytes[idx + 1] = (skyGrad + 10).toByte()
                        bytes[idx + 2] = (skyGrad + 26).toByte()
                        bytes[idx + 3] = 18.toByte()
                    }
                }
            }
        }
        return TextureData(size, size, bytes)
    }

    private fun buildWaterNormal(size: Int): TextureData {
        val bytes = ByteArray(size * size * 4)
        val tau = (2.0 * PI).toFloat()
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val dx = cos(u * tau * 3f + v * tau * 2f) * 0.16f + cos(u * tau * 7f - v * tau * 5f) * 0.08f
                val dy = sin(v * tau * 4f - u * tau * 2f) * 0.16f + sin(v * tau * 9f + u * tau * 4f) * 0.07f
                val len = hypot(hypot(dx.toDouble(), dy.toDouble()), 1.0).toFloat()
                val idx = (y * size + x) * 4
                bytes[idx] = (((dx / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                bytes[idx + 1] = (((dy / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                bytes[idx + 2] = (((1f / len) * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255).toByte()
                bytes[idx + 3] = 255.toByte()
            }
        }
        return TextureData(size, size, bytes)
    }

    private fun buildTireTread(size: Int): TextureData {
        val bytes = ByteArray(size * size * 4)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val distCenter = abs(u - 0.5f)
                val chevron = sin((v * 18f - distCenter * 10f) * 2f * PI.toFloat())
                val groove = distCenter < 0.04f || abs(distCenter - 0.22f) < 0.03f || chevron > 0.72f
                val shade = if (groove) 16 else 34
                val rough = if (groove) 235 else 195
                val idx = (y * size + x) * 4
                bytes[idx] = shade.toByte()
                bytes[idx + 1] = shade.toByte()
                bytes[idx + 2] = (shade + 2).toByte()
                bytes[idx + 3] = rough.toByte()
            }
        }
        return TextureData(size, size, bytes)
    }
}

fun prewarmPbrTextures() {
    PbrTextureCpuCache.ensureGenerated()
}

class PbrTextureSet {
    val asphaltAlbedoRoughnessTex: Int
    val asphaltNormalTex: Int
    val carbonTex: Int
    val carbonNormalTex: Int
    val buildingAtlasTex: Int
    val waterNormalTex: Int
    val tireTex: Int

    init {
        val (aw, ab) = PbrTextureCpuCache.getAsphaltAlbedo()
        asphaltAlbedoRoughnessTex = uploadTexture(aw, aw, ab)
        val (anw, anb) = PbrTextureCpuCache.getAsphaltNormal()
        asphaltNormalTex = uploadTexture(anw, anw, anb)
        val (cw, cb) = PbrTextureCpuCache.getCarbonAlbedo()
        carbonTex = uploadTexture(cw, cw, cb)
        val (cnw, cnb) = PbrTextureCpuCache.getCarbonNormal()
        carbonNormalTex = uploadTexture(cnw, cnw, cnb)
        val (bw, bb) = PbrTextureCpuCache.getBuildingAtlas()
        buildingAtlasTex = uploadTexture(bw, bw, bb)
        val (ww, wb) = PbrTextureCpuCache.getWaterNormal()
        waterNormalTex = uploadTexture(ww, ww, wb)
        val (tw, tb) = PbrTextureCpuCache.getTireTread()
        tireTex = uploadTexture(tw, tw, tb)
    }

    fun release() {
        val ids = intArrayOf(
            asphaltAlbedoRoughnessTex,
            asphaltNormalTex,
            carbonTex,
            carbonNormalTex,
            buildingAtlasTex,
            waterNormalTex,
            tireTex
        )
        GLES30.glDeleteTextures(ids.size, ids, 0)
    }

    private fun uploadTexture(w: Int, h: Int, bytes: ByteArray): Int {
        val buf = ByteBuffer.allocateDirect(bytes.size)
        buf.put(bytes).position(0)
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGBA,
            w,
            h,
            0,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            buf
        )
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_LINEAR_MIPMAP_LINEAR
        )
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MAG_FILTER,
            GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return texId
    }
}
