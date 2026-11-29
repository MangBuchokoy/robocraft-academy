package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.LabType
import com.example.model.RectObstacle
import com.example.model.RunScorecard
import com.example.model.SunkenArtifact
import com.example.model.UnderwaterRovState
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object UnderwaterRovEngine : RoboticsLabEngine<UnderwaterRovState> {

    private const val ROV_BASE_MASS = 14f
    private const val GRAVITY = 9.81f
    private const val DRAG_COEFF = 2.4f // 0.5 * rho * Cd * A

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): UnderwaterRovState {
        val walls = listOf(
            RectObstacle(left = 0.34f, top = 0.58f, right = 0.42f, bottom = 0.0f, label = "ARCH"),
            RectObstacle(left = 0.62f, top = 1.0f, right = 0.70f, bottom = 0.45f, label = "PILLAR")
        )
        val artifacts = listOf(
            SunkenArtifact(1, Vec2(0.24f, 0.80f), massKg = 4f),
            SunkenArtifact(2, Vec2(0.52f, 0.76f), massKg = 7f)
        )
        return UnderwaterRovState(
            artifacts = artifacts,
            ruinsWalls = walls,
            brainLines = listOf(
                "Forces: F_net = F_thrust + F_buoy + F_grav + F_drag(v²)",
                "Ballast=0.50 | Thruster=-15° | Current FF=0.70",
                "Artifacts Delivered: 0/2 | Mass: 14 kg"
            )
        )
    }

    override fun applyControlInput(state: UnderwaterRovState, input: LabControlInput): UnderwaterRovState = when (input) {
        is LabControlInput.RovControls -> state.copy(
            ballastTrim = input.ballastTrim.coerceIn(0f, 1f),
            thrusterAngleDeg = input.thrusterAngleDeg.coerceIn(-90f, 90f),
            currentFeedforwardGain = input.ffGain.coerceIn(0f, 1.5f),
            manualThrottle = input.throttle.coerceIn(0f, 1f)
        )
        else -> state
    }

    override fun injectDisturbance(state: UnderwaterRovState, lateralG: Float, verticalShakeG: Float): UnderwaterRovState {
        if (state.isFinished) return state
        return state.copy(
            oceanCurrent = Vec2(
                (0.12f + lateralG * 0.14f).coerceIn(-0.25f, 0.30f),
                (0.04f + verticalShakeG * 0.02f).coerceIn(-0.15f, 0.15f)
            )
        )
    }

    override fun step(state: UnderwaterRovState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<UnderwaterRovState> {
        if (state.isFinished) return EngineStepResult(state)

        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val imuLvl = upgrades[UpgradeType.LOW_NOISE_IMU] ?: 0
        val nextElapsed = state.elapsedSec + dt

        // Variable underwater surge current
        val curX = 0.11f + sin(nextElapsed * 0.9f) * 0.06f
        val curY = 0.03f + sin(nextElapsed * 1.4f) * 0.04f
        val current = Vec2(curX, curY)

        // Pick up artifact or deliver to recovery zone
        var carriedMass = 0f
        var delivered = state.artifactsDelivered
        val updatedArtifacts = state.artifacts.map { art ->
            if (art.delivered) {
                art
            } else if (!art.collected && hypot(state.pos.x - art.pos.x, state.pos.y - art.pos.y) < 0.07f) {
                art.copy(collected = true)
            } else if (art.collected && hypot(state.pos.x - state.recoveryZone.x, state.pos.y - state.recoveryZone.y) < 0.085f) {
                delivered++
                art.copy(collected = false, delivered = true, pos = state.recoveryZone)
            } else {
                if (art.collected) carriedMass += art.massKg
                art
            }
        }

        val totalMass = ROV_BASE_MASS + carriedMass

        // Buoyancy vs Gravity (in screen Y-down coordinates: +Y is down, -Y is up)
        val gravityForceY = totalMass * GRAVITY * 0.08f
        val maxBuoyancy = (ROV_BASE_MASS + 8f) * GRAVITY * 0.08f
        val buoyancyForceY = -(state.ballastTrim * maxBuoyancy)

        // Quadratic hydrodynamic drag relative to ocean current: F_d = -k * |v_rel| * v_rel
        val relVx = state.vel.x - current.x
        val relVy = state.vel.y - current.y
        val relSpeed = hypot(relVx, relVy)
        val dragX = -DRAG_COEFF * relSpeed * relVx
        val dragY = -DRAG_COEFF * relSpeed * relVy

        // Vectored thruster + current feedforward compensation
        val thrustMag = state.manualThrottle * 3.8f * ProgressRepository.servoSpeedMultiplier(servoLvl)
        val angleRad = Math.toRadians(state.thrusterAngleDeg.toDouble()).toFloat()
        val ffScale = state.currentFeedforwardGain * (1f + imuLvl * 0.04f)
        val thrustX = cos(angleRad) * thrustMag - current.x * ffScale * 3.0f
        val thrustY = sin(angleRad) * thrustMag - current.y * ffScale * 3.0f

        val netFx = thrustX + dragX
        val netFy = thrustY + dragY + gravityForceY + buoyancyForceY

        val ax = netFx / totalMass
        val ay = netFy / totalMass

        var vx = (state.vel.x + ax * dt).coerceIn(-0.45f, 0.45f)
        var vy = (state.vel.y + ay * dt).coerceIn(-0.45f, 0.45f)
        var nx = (state.pos.x + vx * dt).coerceIn(0.05f, 0.95f)
        var ny = (state.pos.y + vy * dt).coerceIn(0.08f, 0.92f)

        var scraped = false
        for (wall in state.ruinsWalls) {
            if (nx in (wall.left - 0.03f)..(wall.right + 0.03f) &&
                ny in (wall.bottom - 0.03f)..(wall.top + 0.03f)
            ) {
                scraped = true
                nx = state.pos.x
                ny = state.pos.y
                vx *= -0.25f
                vy *= -0.25f
            }
        }

        val nextScrapes = if (scraped) state.wallScrapes + 1 else state.wallScrapes
        val nextBattery = (state.batteryPct - (1.3f + state.manualThrottle * 2.2f) * dt).coerceIn(0f, 100f)
        val finished = delivered >= updatedArtifacts.size || nextBattery <= 0f

        val brain = listOf(
            "Fd = -0.5ρCdA|v|v = (${"%.2f".format(dragX)}, ${"%.2f".format(dragY)}) | Mass=${totalMass.toInt()}kg",
            "F_buoy=${"%.2f".format(buoyancyForceY)} vs F_grav=${"%.2f".format(gravityForceY)} (Trim=${"%.2f".format(state.ballastTrim)})",
            "Thrust=(${"%.2f".format(thrustX)}, ${"%.2f".format(thrustY)}) | Delivered=$delivered/2"
        )

        val updated = state.copy(
            pos = Vec2(nx, ny),
            vel = Vec2(vx, vy),
            oceanCurrent = current,
            buoyancyForceY = buoyancyForceY,
            gravityForceY = gravityForceY,
            dragForce = Vec2(dragX, dragY),
            thrustForce = Vec2(thrustX, thrustY),
            carriedMassKg = carriedMass,
            artifacts = updatedArtifacts,
            artifactsDelivered = delivered,
            wallScrapes = nextScrapes,
            batteryPct = nextBattery,
            elapsedSec = nextElapsed,
            statusMessage = when {
                delivered >= updatedArtifacts.size -> "All sunken artifacts recovered!"
                carriedMass > 0f -> "Carrying +${carriedMass.toInt()}kg artifact! Increase Ballast Trim & aim to Recovery Zone"
                else -> "Dive to gold artifacts, then return to top-right Recovery Zone"
            },
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = scraped,
            completedThisFrame = finished
        )
    }

    override fun computeScorecard(state: UnderwaterRovState): RunScorecard {
        val passed = state.artifactsDelivered >= 1
        val accuracy = ((state.artifactsDelivered / 2f) * 100f).roundToInt().coerceIn(0, 100)
        val safety = (100 - state.wallScrapes * 5).coerceIn(20, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 80 && state.artifactsDelivered == 2 -> 3
            overall >= 60 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.AQUANAUT_ROV.baseBoltsReward + stars * 15 else 15
        val msg = when (stars) {
            3 -> "Masterful underwater trim, drag compensation, and vectoring!"
            2 -> "Artifacts recovered. Adjust ballast trim quickly when picking up heavy cargo."
            1 -> "Partial recovery — ruins scrapes or battery drain reduced grade."
            else -> "ROV lost power before recovering sunken artifacts!"
        }
        return RunScorecard(
            labType = LabType.AQUANAUT_ROV,
            passed = passed,
            accuracyPct = accuracy,
            safetyPct = safety,
            batteryPct = battery,
            overallPct = overall,
            starsEarned = stars,
            boltsEarned = bolts,
            summaryMessage = msg
        )
    }
}
