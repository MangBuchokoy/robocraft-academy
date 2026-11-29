package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.KalmanTrackerState
import com.example.model.LabType
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object KalmanTrackerEngine : RoboticsLabEngine<KalmanTrackerState> {

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): KalmanTrackerState = KalmanTrackerState(
        truePos = Vec2(0.14f, 0.28f),
        trueVel = Vec2(0.19f, 0.08f),
        estPos = Vec2(0.16f, 0.30f),
        estVel = Vec2(0.16f, 0.06f),
        brainLines = listOf(
            "Kalman Predict: x̂⁻ = F·x̂, P⁻ = P + Q·dt",
            "Kalman Gain K = P⁻ / (P⁻ + R) | Q=0.015 R=0.035",
            "Tune Q & R to shrink ellipse, then tap Launch Intercept!"
        )
    )

    override fun applyControlInput(state: KalmanTrackerState, input: LabControlInput): KalmanTrackerState = when (input) {
        is LabControlInput.KalmanNoiseParams -> state.copy(
            processNoiseQ = input.q.coerceIn(0.001f, 0.12f),
            measurementNoiseR = input.r.coerceIn(0.005f, 0.15f)
        )
        is LabControlInput.KalmanLaunchIntercept -> {
            if (state.interceptorActive || state.attemptsLeft <= 0 || state.isFinished) state
            else {
                // Aim interceptor at Kalman-predicted future capsule position (~0.85s lead)
                val leadT = 0.85f
                val aimX = (state.estPos.x + state.estVel.x * leadT).coerceIn(0.08f, 0.92f)
                val aimY = (state.estPos.y + state.estVel.y * leadT).coerceIn(0.08f, 0.85f)
                val dx = aimX - state.interceptorPos.x
                val dy = aimY - state.interceptorPos.y
                val dist = hypot(dx, dy).coerceAtLeast(1e-4f)
                val speed = dist / leadT
                state.copy(
                    interceptorActive = true,
                    interceptorVel = Vec2((dx / dist) * speed, (dy / dist) * speed),
                    attemptsLeft = state.attemptsLeft - 1,
                    statusMessage = "Interceptor launched along Kalman predicted trajectory!"
                )
            }
        }
        else -> state
    }

    override fun injectDisturbance(state: KalmanTrackerState, lateralG: Float, verticalShakeG: Float): KalmanTrackerState {
        if (state.isFinished) return state
        return state.copy(
            trueVel = Vec2(
                state.trueVel.x,
                (state.trueVel.y + lateralG * 0.04f).coerceIn(-0.25f, 0.25f)
            )
        )
    }

    override fun step(state: KalmanTrackerState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<KalmanTrackerState> {
        if (state.isFinished) return EngineStepResult(state)

        val neuralLvl = upgrades[UpgradeType.NEURAL_COMPUTE_CORE] ?: 0
        val imuLvl = upgrades[UpgradeType.LOW_NOISE_IMU] ?: 0
        val nextElapsed = state.elapsedSec + dt

        // True orbital capsule motion with slight orbital curvature
        var tx = state.truePos.x + state.trueVel.x * dt
        var ty = state.truePos.y + state.trueVel.y * dt
        var tvx = state.trueVel.x
        var tvy = state.trueVel.y + sin(nextElapsed * 1.3f) * 0.03f * dt
        if (tx < 0.08f) { tx = 0.08f; tvx = abs(tvx) }
        if (tx > 0.92f) { tx = 0.92f; tvx = -abs(tvx) }
        if (ty < 0.10f) { ty = 0.10f; tvy = abs(tvy) }
        if (ty > 0.68f) { ty = 0.68f; tvy = -abs(tvy) }

        // Kalman Predict Step
        var ex = state.estPos.x + state.estVel.x * dt
        var ey = state.estPos.y + state.estVel.y * dt
        var evx = state.estVel.x
        var evy = state.estVel.y
        val imuBonus = ProgressRepository.imuNoiseMultiplier(imuLvl)
        var pPos = (state.covPosVar + state.processNoiseQ * imuBonus * dt).coerceIn(0.001f, 0.22f)
        var pVel = (state.covVelVar + state.processNoiseQ * 1.4f * dt).coerceIn(0.001f, 0.30f)

        // Intermittent noisy radar ping every 0.24s (faster with Neural Compute Core)
        val pingPeriod = (0.26f / ProgressRepository.neuralComputeMultiplier(neuralLvl)).coerceAtLeast(0.11f)
        var radarTimer = state.radarTimerSec + dt
        val dots = state.rawRadarDots.toMutableList()
        var kGain = 0f

        if (radarTimer >= pingPeriod) {
            radarTimer = 0f
            val sensorStd = 0.042f / ProgressRepository.neuralComputeMultiplier(neuralLvl)
            val zx = (tx + (Random.nextFloat() - 0.5f) * 2f * sensorStd).coerceIn(0.02f, 0.98f)
            val zy = (ty + (Random.nextFloat() - 0.5f) * 2f * sensorStd).coerceIn(0.02f, 0.98f)
            dots.add(Vec2(zx, zy))
            if (dots.size > 16) dots.removeAt(0)

            // Kalman Update Step
            val rEff = state.measurementNoiseR
            kGain = pPos / (pPos + rEff)
            val innovX = zx - ex
            val innovY = zy - ey

            ex += kGain * innovX
            ey += kGain * innovY
            // Velocity correction derived from position innovation
            val kVel = (pVel / (pVel + rEff * 2.2f)).coerceIn(0.05f, 0.75f)
            evx += kVel * (innovX / pingPeriod)
            evy += kVel * (innovY / pingPeriod)

            pPos = ((1f - kGain) * pPos).coerceIn(0.0015f, 0.20f)
            pVel = ((1f - kVel * 0.6f) * pVel).coerceIn(0.002f, 0.25f)
        }

        // Build predicted future trajectory arc (next 1.4s)
        val arc = (0..8).map { stepIdx ->
            val t = stepIdx * 0.16f
            Vec2((ex + evx * t).coerceIn(0.02f, 0.98f), (ey + evy * t).coerceIn(0.02f, 0.98f))
        }

        // Step orbital interceptor if launched
        var intActive = state.interceptorActive
        var intPos = state.interceptorPos
        var intVel = state.interceptorVel
        var hits = state.interceptsHit
        var impact = false
        var msg = state.statusMessage

        if (intActive) {
            intPos = Vec2(intPos.x + intVel.x * dt, intPos.y + intVel.y * dt)
            val distToTarget = hypot(intPos.x - tx, intPos.y - ty)
            if (distToTarget <= 0.08f) {
                hits++
                intActive = false
                intPos = Vec2(0.50f, 0.88f)
                impact = true
                // Respawn capsule on new trajectory
                tx = if (hits % 2 == 1) 0.84f else 0.16f
                ty = 0.22f
                tvx = if (hits % 2 == 1) -0.20f else 0.20f
                tvy = 0.09f
                msg = "INTERCEPT HIT! ($hits/${state.targetIntercepts}) — New debris incoming"
            } else if (intPos.x !in 0.02f..0.98f || intPos.y !in 0.02f..0.96f) {
                intActive = false
                intPos = Vec2(0.50f, 0.88f)
                impact = true
                msg = "Intercept missed! Tune Q/R to reduce covariance error"
            }
        }

        val kfError = hypot(tx - ex, ty - ey)
        val nextBattery = (state.batteryPct - 1.6f * dt).coerceIn(0f, 100f)
        val finished = hits >= state.targetIntercepts || (state.attemptsLeft == 0 && !intActive) || nextBattery <= 0f

        val brain = listOf(
            "x̂=(${"%.2f".format(ex)},${"%.2f".format(ey)}) v̂=(${"%.2f".format(evx)},${"%.2f".format(evy)})",
            "Q=${"%.3f".format(state.processNoiseQ)} | R=${"%.3f".format(state.measurementNoiseR)} | P=${"%.4f".format(pPos)}",
            "Est Err=${"%.3f".format(kfError)}m | Intercepts=$hits/${state.targetIntercepts} | Shots=${state.attemptsLeft}"
        )

        val updated = state.copy(
            truePos = Vec2(tx, ty),
            trueVel = Vec2(tvx, tvy),
            estPos = Vec2(ex, ey),
            estVel = Vec2(evx, evy),
            covPosVar = pPos,
            covVelVar = pVel,
            rawRadarDots = dots,
            predictedArc = arc,
            interceptorPos = intPos,
            interceptorActive = intActive,
            interceptorVel = intVel,
            radarTimerSec = radarTimer,
            interceptsHit = hits,
            kalmanError = kfError,
            batteryPct = nextBattery,
            elapsedSec = nextElapsed,
            statusMessage = msg,
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = impact,
            completedThisFrame = finished
        )
    }

    override fun computeScorecard(state: KalmanTrackerState): RunScorecard {
        val passed = state.interceptsHit >= 1
        val accuracy = ((state.interceptsHit.toFloat() / state.targetIntercepts) * 85f + (if (state.kalmanError < 0.06f) 15f else 0f))
            .roundToInt().coerceIn(0, 100)
        val safety = (100 - (3 - state.attemptsLeft - state.interceptsHit).coerceAtLeast(0) * 20).coerceIn(25, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.50f + safety * 0.30f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 && state.interceptsHit == state.targetIntercepts -> 3
            overall >= 60 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.ORBITAL_DEBRIS.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Precision Kalman prediction — zero wasted interceptors!"
            2 -> "Debris captured. Lower R or balance Q for tighter covariance ellipse."
            1 -> "Partial intercept achieved."
            else -> "Missed orbital target! Wait for covariance ellipse to shrink before firing."
        }
        return RunScorecard(
            labType = LabType.ORBITAL_DEBRIS,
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
