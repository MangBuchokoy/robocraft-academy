package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.LabType
import com.example.model.OscilloscopeSample
import com.example.model.PidControlMode
import com.example.model.RunScorecard
import com.example.model.SkyCraneState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object PidPhysicsEngine {

    private const val GRAVITY = 9.81f
    private const val MAX_ACCEL = 24.5f

    fun createInitialState(): SkyCraneState = SkyCraneState(
        oscilloscope = List(90) { OscilloscopeSample(targetAlt = 14f, actualAlt = 68f) },
        brainLines = listOf(
            "Mode: FULL PID | e = 14.0 - 68.0 = -54.0m",
            "u = P(0.00) + I(0.00) + D(0.00) | LPF=ON",
            "Payload: 12.0 kg | Pad Lock: 0.0 / 2.5s"
        )
    )

    fun setControlMode(state: SkyCraneState, mode: PidControlMode): SkyCraneState =
        state.copy(
            controlMode = mode,
            integralError = 0f,
            statusMessage = "Switched controller to ${mode.label}"
        )

    fun setPidGains(state: SkyCraneState, kp: Float, ki: Float, kd: Float): SkyCraneState =
        state.copy(
            kp = kp.coerceIn(0f, 6f),
            ki = ki.coerceIn(0f, 2.5f),
            kd = kd.coerceIn(0f, 6f)
        )

    fun toggleLowPassFilter(state: SkyCraneState): SkyCraneState =
        state.copy(useLowPassFilter = !state.useLowPassFilter)

    fun setManualThrust(state: SkyCraneState, thrust: Float): SkyCraneState =
        state.copy(manualThrust = thrust.coerceIn(0f, 1f))

    fun setTargetAltitude(state: SkyCraneState, target: Float): SkyCraneState =
        state.copy(targetAltitude = target.coerceIn(10f, 80f))

    fun setExternalDisturbance(state: SkyCraneState, shakeAccel: Float): SkyCraneState =
        state.copy(externalDisturbance = shakeAccel.coerceIn(-6f, 6f))

    data class StepResult(
        val state: SkyCraneState,
        val impactThisFrame: Boolean,
        val completedThisFrame: Boolean
    )

    fun step(state: SkyCraneState, dt: Float, imuUpgradeLevel: Int): StepResult {
        if (state.isFinished) return StepResult(state, impactThisFrame = false, completedThisFrame = false)

        val nextElapsed = state.elapsedSec + dt
        val imuNoiseMult = ProgressRepository.imuNoiseMultiplier(imuUpgradeLevel)

        // Mid-run payload mass change at t >= 5.5s (medical pod receives extra emergency kit +5kg)
        val payloadChanged = nextElapsed >= 5.5f
        val mass = if (payloadChanged) 17f else 12f

        // Dynamic wind gusts
        val wind = (sin(nextElapsed * 1.4f) * 1.6f + sin(nextElapsed * 3.7f) * 0.9f)

        // Altitude & noisy rate measurement
        val error = state.targetAltitude - state.altitude
        val errorNorm = error / 25f
        val rawDerivative = (errorNorm - state.prevError) / dt.coerceAtLeast(0.005f)
        val sensorNoise = (Random.nextFloat() - 0.5f) * 1.1f * imuNoiseMult
        val noisyDerivative = rawDerivative + sensorNoise

        val lpfAlpha = if (state.useLowPassFilter) 0.18f else 0.95f
        val nextFilteredD = state.filteredDerivative + lpfAlpha * (noisyDerivative - state.filteredDerivative)

        var nextIntegral = state.integralError
        var pTerm = 0f
        var iTerm = 0f
        var dTerm = 0f

        val controlOutput = when (state.controlMode) {
            PidControlMode.OPEN_LOOP -> state.manualThrust
            PidControlMode.BANG_BANG -> if (error > 0f) 0.95f else 0.08f
            PidControlMode.FULL_PID -> {
                nextIntegral = (state.integralError + errorNorm * dt).coerceIn(-1.6f, 1.6f)
                pTerm = state.kp * errorNorm
                iTerm = state.ki * nextIntegral
                dTerm = state.kd * nextFilteredD
                // Hover feedforward (~0.48) + PID feedback
                (0.48f + pTerm + iTerm + dTerm).coerceIn(0f, 1f)
            }
        }

        // Vertical dynamics: F_net = Thrust - m*g + wind + externalShake
        val thrustForce = controlOutput * MAX_ACCEL * 12f // calibrated around 12kg baseline
        val netAccel = (thrustForce / mass) - GRAVITY + (wind + state.externalDisturbance) * 0.45f - state.velocity * 0.22f

        var nextVel = state.velocity + netAccel * dt
        var nextAlt = state.altitude + nextVel * dt
        var podIntegrity = state.podIntegrityPct
        var impact = false

        // Ground / pad contact at 8.0m floor
        if (nextAlt <= 8f) {
            if (abs(nextVel) > 6.5f) {
                podIntegrity = (podIntegrity - abs(nextVel) * 4.5f).coerceAtLeast(0f)
                impact = true
            }
            nextAlt = 8f
            nextVel = if (nextVel < 0f) -nextVel * 0.2f else nextVel
        } else if (nextAlt >= 96f) {
            nextAlt = 96f
            nextVel = 0f
        }

        // Excessive jerk / bang-bang shock damages fragile pod
        if (abs(netAccel) > 13.5f) {
            podIntegrity = (podIntegrity - 7.5f * dt).coerceAtLeast(0f)
        }

        // Check landing hold window (within ±2.2m of targetAltitude when target <= 16m, or hold stable)
        val inTargetZone = abs(nextAlt - state.targetAltitude) <= 2.2f && abs(nextVel) <= 2.0f
        val nextHold = if (inTargetZone) state.landingHoldSec + dt else (state.landingHoldSec - 0.5f * dt).coerceAtLeast(0f)

        val nextBattery = (state.batteryPct - (0.8f + controlOutput * 2.4f) * dt).coerceIn(0f, 100f)

        val rescued = nextHold >= state.requiredHoldSec
        val podDestroyed = podIntegrity <= 0f
        val outOfBattery = nextBattery <= 0f
        val finished = rescued || podDestroyed || outOfBattery

        val nextOsc = (state.oscilloscope + OscilloscopeSample(state.targetAltitude, nextAlt)).takeLast(110)

        val status = when {
            rescued -> "Pod stabilized & landed safely!"
            podDestroyed -> "POD DAMAGED! Impact or Bang-Bang oscillation broke payload"
            outOfBattery -> "Battery depleted before stabilizing crane"
            payloadChanged && !state.payloadReleased -> "PAYLOAD MASS +5 kg! Watch Ki eliminate steady-state droop"
            inTargetZone -> "Holding steady on target (${"%.1f".format(nextHold)}/${state.requiredHoldSec}s)..."
            else -> "Mode: ${state.controlMode.label} | Wind=${"%.1f".format(wind)} m/s²"
        }

        val brain = listOf(
            "e=${"%.2f".format(error)}m | P=${"%.2f".format(pTerm)} I=${"%.2f".format(iTerm)} D=${"%.2f".format(dTerm)}",
            "u=${"%.2f".format(controlOutput)} | v=${"%.1f".format(nextVel)} m/s | Mass=${mass.toInt()}kg",
            "D-LPF=${if (state.useLowPassFilter) "ON (α=0.18)" else "OFF (RAW)"} | Hold=${"%.1f".format(nextHold)}s"
        )

        val updated = state.copy(
            altitude = nextAlt,
            velocity = nextVel,
            windForce = wind,
            payloadMassKg = mass,
            payloadReleased = payloadChanged,
            integralError = nextIntegral,
            prevError = errorNorm,
            filteredDerivative = nextFilteredD,
            pTerm = pTerm,
            iTerm = iTerm,
            dTerm = dTerm,
            controlOutput = controlOutput,
            podIntegrityPct = podIntegrity,
            landingHoldSec = nextHold,
            oscilloscope = nextOsc,
            batteryPct = nextBattery,
            elapsedSec = nextElapsed,
            statusMessage = status,
            brainLines = brain,
            isFinished = finished
        ).let {
            if (finished) it.copy(scorecard = evaluateScorecard(it, rescued)) else it
        }

        return StepResult(
            state = updated,
            impactThisFrame = impact,
            completedThisFrame = finished
        )
    }

    private fun evaluateScorecard(state: SkyCraneState, rescued: Boolean): RunScorecard {
        val accuracy = if (rescued) {
            (100 - abs(state.altitude - state.targetAltitude) * 8f).roundToInt().coerceIn(60, 100)
        } else 30
        val safety = state.podIntegrityPct.roundToInt().coerceIn(0, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = ((accuracy * 0.40f) + (safety * 0.40f) + (battery * 0.20f)).roundToInt().coerceIn(0, 100)
        val stars = when {
            !rescued -> 0
            overall >= 84 -> 3
            overall >= 64 -> 2
            else -> 1
        }
        val bolts = if (rescued) LabType.SKY_CRANE.baseBoltsReward + stars * 14 else 12
        val msg = when (stars) {
            3 -> "Text-book critically damped PID landing despite mass shift!"
            2 -> "Pod rescued! Add derivative Kd + LPF to damp overshoot further."
            1 -> "Landed safely, though oscillation or wind gusts taxed the pod."
            else -> "Pod lost! Switch to Full PID and tune Kp/Ki/Kd with LPF enabled."
        }
        return RunScorecard(
            labType = LabType.SKY_CRANE,
            passed = rescued,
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
