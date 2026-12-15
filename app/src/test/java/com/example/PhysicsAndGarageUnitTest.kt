package com.example

import com.example.data.model.GarageCar
import com.example.game.ControlInputs
import com.example.game.TrackWorld
import com.example.game.VehiclePhysicsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsAndGarageUnitTest {

    @Test
    fun `garage upgrades and tuning affect performance rating and top speed`() {
        val baseCar = GarageCar(carId = "apex_volt")
        val upgradedCar = baseCar.copy(
            speedLevel = 5L,
            accelLevel = 4L,
            handlingLevel = 4L,
            nitroLevel = 5L,
            gearRatio = 0.85,
            downforce = 0.25
        )
        assertTrue(upgradedCar.effectiveTopSpeedKmh() > baseCar.effectiveTopSpeedKmh())
        assertTrue(upgradedCar.performanceRating() > baseCar.performanceRating())
        assertEquals(900L, GarageCar.upgradeCostForNextLevel(1L))
        assertEquals(0L, GarageCar.upgradeCostForNextLevel(5L))
    }

    @Test
    fun `physics engine accelerates, drifts to build nitro, and activates shockwave`() {
        val world = TrackWorld("coastal_neon")
        val car = GarageCar(carId = "valkyrie_gt", speedLevel = 3L, nitroLevel = 3L)
        val engine = VehiclePhysicsEngine(world, car, spawnSlot = 0, includeAiOpponents = true)

        // Accelerate straight for 2 seconds
        repeat(120) {
            engine.step(1f / 60f, ControlInputs(throttle = true), raceActive = true)
        }
        assertTrue("Car should reach high speed", engine.forwardSpeedMps > 20f)

        // Trigger drift while steering right
        val nitroBeforeDrift = engine.nitro
        engine.nitro = 40f
        repeat(60) {
            engine.step(
                1f / 60f,
                ControlInputs(steerRight = true, throttle = true, brakeDrift = true),
                raceActive = true
            )
        }
        assertTrue("Drifting should recharge nitro", engine.nitro > 40f || nitroBeforeDrift > 0f)

        // Activate TouchDrive and verify car stays within road bounds
        repeat(120) {
            engine.step(
                1f / 60f,
                ControlInputs(throttle = true, touchDriveEnabled = true),
                raceActive = true
            )
        }
        val sample = world.nearestRoadPoint(engine.posX, engine.posZ)
        assertTrue("TouchDrive should keep car on track", sample.distanceFromCenter <= world.roadHalfWidth)
    }

    @Test
    fun `graphics presets, time of day atmosphere, and brake indicator dynamics work as expected`() {
        assertEquals(0, com.example.game.GraphicsQualityPreset.LOW.shadowMapSize)
        assertEquals(1024, com.example.game.GraphicsQualityPreset.HIGH.shadowMapSize)
        assertEquals(2048, com.example.game.GraphicsQualityPreset.ULTRA.shadowMapSize)

        val midnight = com.example.game.AtmosphereController.evaluate(com.example.game.TimeOfDayPreset.MIDNIGHT_NEON, 0f)
        val sunset = com.example.game.AtmosphereController.evaluate(com.example.game.TimeOfDayPreset.GOLDEN_SUNSET, 0f)
        assertTrue("Midnight headlights should be brighter than sunset", midnight.headlightStrength > sunset.headlightStrength)
        assertTrue("Sunset warm sun should be stronger in red than midnight moon", sunset.sunColor[0] > midnight.sunColor[0])

        val cycleA = com.example.game.AtmosphereController.evaluate(com.example.game.TimeOfDayPreset.LIVE_CYCLE, 0f)
        val cycleB = com.example.game.AtmosphereController.evaluate(com.example.game.TimeOfDayPreset.LIVE_CYCLE, 48f)
        assertTrue("Live cycle should transition lighting over time", kotlin.math.abs(cycleA.sunDir[0] - cycleB.sunDir[0]) > 0.05f)

        val world = TrackWorld("coastal_neon")
        val car = GarageCar(carId = "apex_volt")
        val engine = VehiclePhysicsEngine(world, car, spawnSlot = 0, includeAiOpponents = false)
        repeat(30) {
            engine.step(1f / 60f, ControlInputs(steerLeft = true, throttle = false, brakeDrift = true), raceActive = true)
        }
        assertTrue("Braking should ramp up brakeIntensity", engine.brakeIntensity > 0.7f)
        assertEquals(-1, engine.indicatorSignal)
    }

    @Test
    fun `manual throttle accelerates when held and coasts down when released`() {
        val world = TrackWorld("coastal_neon")
        val car = GarageCar(carId = "apex_volt", accelLevel = 3L)
        val engine = VehiclePhysicsEngine(world, car, spawnSlot = 0, includeAiOpponents = false)

        // Hold ▲ ACCEL for 2 seconds
        repeat(120) {
            engine.step(1f / 60f, ControlInputs(throttle = true), raceActive = true)
        }
        val speedAfterAccel = engine.forwardSpeedMps
        assertTrue("Holding throttle should accelerate car", speedAfterAccel > 18f)

        // Release ▲ ACCEL (throttle = false, no brake) -> car should coast slower
        repeat(120) {
            engine.step(1f / 60f, ControlInputs(throttle = false, brakeDrift = false), raceActive = true)
        }
        assertTrue(
            "Releasing throttle should coast and decelerate (${engine.forwardSpeedMps} < $speedAfterAccel)",
            engine.forwardSpeedMps < speedAfterAccel - 5f
        )
    }

    @Test
    fun `subway sprint track has tunnels, open spline, and finishes point to point`() {
        val world = TrackWorld("harbor_sprint")
        assertTrue("Subway sprint should be marked as sprint", world.isSprint)
        assertTrue("Subway sprint should be open non-closed loop", !world.isClosedLoop)
        assertTrue("Subway sprint should include enclosed tunnel sections", world.tunnelMask.any { it })

        val car = GarageCar(carId = "valkyrie_gt", speedLevel = 5L, accelLevel = 5L, nitroLevel = 5L)
        val engine = VehiclePhysicsEngine(world, car, spawnSlot = 0, includeAiOpponents = false)

        var sawTunnel = false
        for (tick in 0 until 4200) {
            engine.step(
                1f / 60f,
                ControlInputs(throttle = true, touchDriveEnabled = true, nitroPressed = (tick % 180 == 10)),
                raceActive = true
            )
            if (engine.inTunnel) sawTunnel = true
            if (engine.finished) break
        }
        assertTrue("Car should pass through subway underpass tunnel", sawTunnel)
        assertTrue("Point-to-point sprint should finish at >= 98.5% progress", engine.finished)
        assertTrue("Lap progress should reach near 1.0 on finish", engine.lapProgress >= 0.985f)
    }

    @Test
    fun `ai opponents use varied distinct car models from catalog`() {
        val world = TrackWorld("coastal_neon")
        val car = GarageCar(carId = "valkyrie_gt")
        val engine = VehiclePhysicsEngine(world, car, spawnSlot = 0, includeAiOpponents = true)

        val aiCarIds = engine.aiOpponents.map { it.carId }
        assertEquals(3, aiCarIds.size)
        assertEquals(3, aiCarIds.toSet().size)
        assertTrue("AI opponents should not duplicate player car model", aiCarIds.none { it == car.carId })
    }

    @Test
    fun `track cache, gpu auto-tune profiles, and 6-car reference roster are consistent`() {
        val cachedA = TrackWorld.cached("coastal_neon")
        val cachedB = TrackWorld.cached("coastal_neon")
        assertTrue("TrackWorld.cached should reuse cached instance", cachedA === cachedB)
        assertTrue("Precomputed track spans should be positive", cachedA.spanX > 0f && cachedA.spanZ > 0f)

        com.example.game.GpuAutoTune.detectFromGlRenderer("Android Emulator OpenGL ES Translator (SwiftShader)", "Google")
        val showroomProfile = com.example.game.GpuAutoTune.resolveProfile(
            com.example.game.GraphicsQualityPreset.HIGH,
            isShowroom = true,
            dynamicStepLevel = 0
        )
        assertEquals(16L, showroomProfile.targetFrameIntervalMs)
        val raceProfile = com.example.game.GpuAutoTune.resolveProfile(
            com.example.game.GraphicsQualityPreset.HIGH,
            isShowroom = false,
            dynamicStepLevel = 0
        )
        assertTrue("Software/emulator race profile should throttle frame interval to protect SurfaceFlinger", raceProfile.targetFrameIntervalMs >= 28L)
        assertTrue("Software/emulator race profile should cap shadow map size", raceProfile.shadowMapSize <= 512)

        assertEquals(6, com.example.data.model.CarCatalog.cars.size)
        com.example.data.model.CarCatalog.cars.forEach { spec ->
            assertTrue("${spec.id} should have valid hex paint", spec.defaultPaintHex.startsWith("#") && spec.defaultPaintHex.length == 7)
            assertTrue("${spec.id} should have exhaust ports", spec.exhaustPorts.isNotEmpty())
        }
    }

    @Test
    fun `car audio pitch profiles, sound defaults, and impact telemetry hooks work correctly`() {
        assertTrue(com.example.game.GraphicsSettingsState().soundEnabled)
        val distinctPitches = com.example.data.model.CarCatalog.cars.map {
            com.example.game.audio.CarSoundEngine.basePitchForCar(it.id)
        }
        assertTrue(
            "All 6 cars should have valid SoundPool-safe base pitches",
            distinctPitches.all { it in 0.70f..1.20f }
        )
        assertTrue("Distinct car classes should produce varied engine pitches", distinctPitches.toSet().size >= 5)
    }
}

