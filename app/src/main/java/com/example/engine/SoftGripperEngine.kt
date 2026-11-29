package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.JellySpecimen
import com.example.model.LabType
import com.example.model.RunScorecard
import com.example.model.SoftGripperState
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

object SoftGripperEngine : RoboticsLabEngine<SoftGripperState> {

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): SoftGripperState {
        val specimens = listOf(
            JellySpecimen(1, Vec2(0.55f, 0.56f), Vec2(0.55f, 0.56f)),
            JellySpecimen(2, Vec2(0.62f, 0.50f), Vec2(0.62f, 0.50f)),
            JellySpecimen(3, Vec2(0.50f, 0.60f), Vec2(0.50f, 0.60f))
        )
        return SoftGripperState(
            specimens = specimens,
            brainLines = listOf(
                "Pneumatic P=48 kPa | PWM=0.55 | Stiffness=0.50",
                "Contact Stress: 0.0 kPa (Safe Window: 26–72 kPa)",
                "Captured: 0/3 | Specimen Integrity: 100%"
            )
        )
    }

    override fun applyControlInput(state: SoftGripperState, input: LabControlInput): SoftGripperState = when (input) {
        is LabControlInput.SoftGripperParams -> state.copy(
            airPressureKpa = input.pressureKpa.coerceIn(10f, 110f),
            valvePulseWidth = input.pulseWidth.coerceIn(0.15f, 1.0f),
            elastomerStiffness = input.stiffness.coerceIn(0.15f, 0.95f)
        )
        else -> state
    }

    override fun injectDisturbance(state: SoftGripperState, lateralG: Float, verticalShakeG: Float): SoftGripperState {
        if (state.isFinished) return state
        return state.copy(currentStrength = (0.35f + abs(lateralG) * 0.55f).coerceIn(0.15f, 1.0f))
    }

    override fun step(state: SoftGripperState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<SoftGripperState> {
        if (state.isFinished) return EngineStepResult(state)

        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val imuLvl = upgrades[UpgradeType.LOW_NOISE_IMU] ?: 0
        val nextElapsed = state.elapsedSec + dt

        // Swaying underwater current pulse
        val currentWave = 0.25f + 0.35f * abs(sin(nextElapsed * 1.15f))
        val effectiveCurrent = (currentWave * (1f - imuLvl * 0.05f)).coerceIn(0.15f, 0.95f)

        // Continuum pneumatic grip physics:
        // Effective contact stress increases with pressure and PWM, damped slightly by higher elastomer stiffness
        val rawStress = state.airPressureKpa * (0.45f + state.valvePulseWidth * 0.72f) * (1.18f - state.elastomerStiffness * 0.38f)
        val contactStress = rawStress.coerceIn(0f, 120f)
        val openRatio = (1f - (contactStress / 100f)).coerceIn(0.12f, 0.95f)
        val tendonAngle = 0.2f + (contactStress / 100f) * 1.1f + sin(nextElapsed * 2.1f) * effectiveCurrent * 0.12f

        val list = state.specimens.toMutableList()
        var idx = state.activeIndex.coerceIn(0, list.lastIndex)
        var active = list[idx]
        var hold = state.graspHoldSec
        var captured = state.capturedCount
        var crushed = state.crushedCount
        var swept = state.sweptCount
        var impact = false

        // Sway active jellyfish gently in ocean current
        val swayX = active.basePos.x + sin(nextElapsed * 1.8f + idx) * 0.06f * effectiveCurrent
        val swayY = active.basePos.y + sin(nextElapsed * 1.1f) * 0.03f
        var integrity = active.integrityPct

        val inSafeWindow = contactStress in state.slipThresholdKpa..state.crushThresholdKpa
        val overPressure = contactStress > state.crushThresholdKpa
        val underPressure = contactStress < (state.slipThresholdKpa + effectiveCurrent * 10f)

        if (overPressure) {
            integrity = (integrity - (contactStress - state.crushThresholdKpa) * 1.9f * dt).coerceAtLeast(0f)
            hold = (hold - 0.8f * dt).coerceAtLeast(0f)
            impact = true
        } else if (underPressure) {
            hold = (hold - 0.6f * dt).coerceAtLeast(0f)
            // Current threatens to sweep away if under-inflated too long during peak surge
            if (effectiveCurrent > 0.52f && contactStress < 19f) {
                integrity = (integrity - 26f * dt).coerceAtLeast(0f)
            }
        } else {
            // Compliant soft grasp!
            hold += dt * ProgressRepository.servoSpeedMultiplier(servoLvl)
        }

        var nextActiveIdx = idx
        var msg = when {
            overPressure -> "CRUSHING! Drop Air Pressure or Pulse Width (< 72 kPa)"
            underPressure -> "SLIPPING in current! Increase Air Pressure (> 30 kPa)"
            else -> "Compliant grasp holding (${"%.1f".format(hold)}/1.4s) — Specimen #$idx"
        }

        if (integrity <= 0f) {
            val wasCrushed = overPressure
            if (wasCrushed) crushed++ else swept++
            list[idx] = active.copy(pos = Vec2(swayX, swayY), integrityPct = 0f, crushed = wasCrushed, sweptAway = !wasCrushed)
            hold = 0f
            nextActiveIdx = idx + 1
            msg = if (wasCrushed) "Specimen #${active.id} crushed!" else "Specimen #${active.id} swept away by current!"
        } else if (hold >= 1.4f) {
            captured++
            list[idx] = active.copy(pos = Vec2(swayX, swayY), integrityPct = integrity, captured = true)
            hold = 0f
            nextActiveIdx = idx + 1
            msg = "Specimen #${active.id} safely harvested!"
        } else {
            list[idx] = active.copy(pos = Vec2(swayX, swayY), integrityPct = integrity)
        }

        val nextBattery = (state.batteryPct - (1.4f + state.airPressureKpa * 0.025f) * dt).coerceIn(0f, 100f)
        val finished = nextActiveIdx >= list.size || nextBattery <= 0f

        val brain = listOf(
            "P_air=${state.airPressureKpa.toInt()} kPa | PWM=${"%.2f".format(state.valvePulseWidth)} | Stiff=${"%.2f".format(state.elastomerStiffness)}",
            "Stress=${"%.1f".format(contactStress)} kPa (Safe: ${state.slipThresholdKpa.toInt()}–${state.crushThresholdKpa.toInt()}) | Current=${"%.2f".format(effectiveCurrent)}",
            "Captured=$captured/3 | Crushed=$crushed | Swept=$swept | Hold=${"%.1f".format(hold)}s"
        )

        val updated = state.copy(
            currentStrength = effectiveCurrent,
            gripperOpenRatio = openRatio,
            contactStressKpa = contactStress,
            tendonAngleRad = tendonAngle,
            specimens = list,
            activeIndex = nextActiveIdx.coerceAtMost(list.lastIndex),
            graspHoldSec = hold,
            capturedCount = captured,
            crushedCount = crushed,
            sweptCount = swept,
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

    override fun computeScorecard(state: SoftGripperState): RunScorecard {
        val passed = state.capturedCount >= 2
        val accuracy = ((state.capturedCount / 3f) * 100f).roundToInt().coerceIn(0, 100)
        val avgIntegrity = state.specimens.map { it.integrityPct }.average().toFloat()
        val safety = (avgIntegrity - state.crushedCount * 12f).roundToInt().coerceIn(15, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 && state.capturedCount == 3 -> 3
            overall >= 62 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.DEEPSEA_SOFT_GRIPPER.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Silky-smooth pneumatic compliance! All 3 specimens intact."
            2 -> "Harvest complete. Tune Elastomer Stiffness & PWM for wider safe margin."
            1 -> "Recovered specimens, though currents or pressure stressed one."
            else -> "Specimens lost! Keep contact stress inside 26–72 kPa."
        }
        return RunScorecard(
            labType = LabType.DEEPSEA_SOFT_GRIPPER,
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
