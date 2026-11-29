package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.LabType
import com.example.model.ProduceItem
import com.example.model.ProduceKind
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import com.example.model.VisionSorterState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object VisionSorterEngine : RoboticsLabEngine<VisionSorterState> {

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): VisionSorterState = VisionSorterState(
        items = listOf(spawnProduce(1)),
        nextSpawnId = 2,
        brainLines = listOf(
            "HSV Filter: H=[0°, 26°]  S>=0.52  Median=ON",
            "Flicker=+0.00  |  Segmented Masks: 0",
            "Tap 'Divert Gate' when ripe red bounding box enters zone!"
        )
    )

    override fun applyControlInput(state: VisionSorterState, input: LabControlInput): VisionSorterState = when (input) {
        is LabControlInput.VisionHueRange -> state.copy(
            hueMinDeg = input.minDeg.coerceIn(0f, 160f),
            hueMaxDeg = input.maxDeg.coerceIn(input.minDeg + 4f, 180f)
        )
        is LabControlInput.VisionSaturation -> state.copy(saturationMin = input.minSat.coerceIn(0.1f, 0.95f))
        is LabControlInput.VisionToggleMedian -> state.copy(medianFilterEnabled = !state.medianFilterEnabled)
        is LabControlInput.VisionTriggerDiverter -> state.copy(diverterActiveSec = 0.28f)
        else -> state
    }

    override fun injectDisturbance(state: VisionSorterState, lateralG: Float, verticalShakeG: Float): VisionSorterState {
        if (state.isFinished) return state
        val extraNoise = (abs(verticalShakeG) * 0.04f).coerceIn(0f, 0.28f)
        return state.copy(noiseLevel = (0.18f + extraNoise).coerceIn(0.1f, 0.5f))
    }

    override fun step(state: VisionSorterState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<VisionSorterState> {
        if (state.isFinished) return EngineStepResult(state)

        val neuralLvl = upgrades[UpgradeType.NEURAL_COMPUTE_CORE] ?: 0
        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0

        val nextElapsed = state.elapsedSec + dt
        val flicker = sin(nextElapsed * 5.2f) * 0.14f + sin(nextElapsed * 11.7f) * 0.06f
        val effectiveNoise = if (state.medianFilterEnabled) {
            state.noiseLevel * 0.22f / ProgressRepository.neuralComputeMultiplier(neuralLvl)
        } else {
            state.noiseLevel
        }

        val beltSpeed = 0.26f
        val gateSpeedBoost = ProgressRepository.servoSpeedMultiplier(servoLvl)
        val nextDiverterSec = (state.diverterActiveSec - dt / gateSpeedBoost).coerceAtLeast(0f)
        val diverterOpen = nextDiverterSec > 0f

        var ripeSorted = state.ripeSortedCount
        var falseRejects = state.falseRejectCount
        var missedRipe = state.missedRipeCount
        var processed = state.processedCount
        var impact = false

        val movedItems = state.items.mapNotNull { item ->
            val nx = item.x + beltSpeed * dt
            val ny = if (item.diverted) item.y + 0.45f * dt else item.y

            // Evaluate CV thresholding with flicker & camera noise
            val perceivedHue = (item.hueDeg + (Random.nextFloat() - 0.5f) * effectiveNoise * 75f).coerceIn(0f, 180f)
            val perceivedSat = (item.saturation + flicker * 0.6f + (Random.nextFloat() - 0.5f) * effectiveNoise * 0.35f).coerceIn(0f, 1f)
            val segmented = perceivedHue in state.hueMinDeg..state.hueMaxDeg && perceivedSat >= state.saturationMin

            var diverted = item.diverted
            var resolved = item.resolved

            // Diverter zone x in [0.66, 0.80]
            if (!diverted && !resolved && diverterOpen && segmented && nx in 0.65f..0.81f) {
                diverted = true
                resolved = true
                processed++
                if (item.kind == ProduceKind.RIPE_TOMATO) {
                    ripeSorted++
                } else {
                    falseRejects++
                    impact = true
                }
            }

            // Passed end of belt without diversion
            if (!diverted && !resolved && nx >= 0.94f) {
                resolved = true
                processed++
                if (item.kind == ProduceKind.RIPE_TOMATO) {
                    missedRipe++
                    impact = true
                }
            }

            if (nx > 1.05f || ny > 0.95f) null
            else item.copy(x = nx, y = ny, segmentedMask = segmented, diverted = diverted, resolved = resolved)
        }.toMutableList()

        var nextId = state.nextSpawnId
        var spawnTimer = state.spawnTimerSec + dt
        val totalSpawned = nextId - 1
        if (spawnTimer >= 1.35f && totalSpawned < state.targetTotal) {
            spawnTimer = 0f
            movedItems.add(spawnProduce(nextId))
            nextId++
        }

        val nextBattery = (state.batteryPct - (1.2f + if (diverterOpen) 5f else 0f) * dt).coerceIn(0f, 100f)
        val finished = (processed >= state.targetTotal && movedItems.isEmpty()) || nextBattery <= 0f

        val activeMasks = movedItems.count { it.segmentedMask && !it.diverted }
        val status = when {
            finished -> "Shift complete! Sorted $ripeSorted ripe tomatoes ($falseRejects false triggers)"
            diverterOpen -> "DIVERTER FIRING! Sweeping segmented red masks into chute"
            else -> "Items: $processed/${state.targetTotal}  |  Ripe Sorted: $ripeSorted  |  Tap Divert when red mask enters gate!"
        }

        val brain = listOf(
            "HSV Mask: H∈[${state.hueMinDeg.toInt()}°,${state.hueMaxDeg.toInt()}°] S≥${"%.2f".format(state.saturationMin)} | Median=${if (state.medianFilterEnabled) "ON" else "OFF"}",
            "Greenhouse Flicker=${"%.2f".format(flicker)} | Noise σ=${"%.2f".format(effectiveNoise)} | Blobs=$activeMasks",
            "Ripe=$ripeSorted | FalseReject=$falseRejects | Missed=$missedRipe"
        )

        val updated = state.copy(
            items = movedItems,
            greenhouseFlicker = flicker,
            diverterActiveSec = nextDiverterSec,
            ripeSortedCount = ripeSorted,
            falseRejectCount = falseRejects,
            missedRipeCount = missedRipe,
            processedCount = processed,
            nextSpawnId = nextId,
            spawnTimerSec = spawnTimer,
            batteryPct = nextBattery,
            elapsedSec = nextElapsed,
            statusMessage = status,
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = impact,
            completedThisFrame = finished
        )
    }

    private fun spawnProduce(id: Int): ProduceItem {
        val kind = when (id % 3) {
            1 -> ProduceKind.RIPE_TOMATO
            2 -> ProduceKind.UNRIPE_GREEN
            else -> ProduceKind.LEAF
        }
        val (hue, sat, rad) = when (kind) {
            ProduceKind.RIPE_TOMATO -> Triple(8f + Random.nextFloat() * 12f, 0.72f + Random.nextFloat() * 0.22f, 0.044f)
            ProduceKind.UNRIPE_GREEN -> Triple(85f + Random.nextFloat() * 30f, 0.62f + Random.nextFloat() * 0.2f, 0.040f)
            ProduceKind.LEAF -> Triple(95f + Random.nextFloat() * 40f, 0.30f + Random.nextFloat() * 0.25f, 0.036f)
        }
        return ProduceItem(
            id = id,
            x = 0.06f,
            y = 0.44f + (Random.nextFloat() - 0.5f) * 0.08f,
            hueDeg = hue,
            saturation = sat,
            value = 0.85f,
            radius = rad,
            kind = kind
        )
    }

    override fun computeScorecard(state: VisionSorterState): RunScorecard {
        val totalErrors = state.falseRejectCount + state.missedRipeCount
        val passed = state.ripeSortedCount >= 2 && totalErrors <= 4
        val accuracy = (100 - totalErrors * 14).coerceIn(20, 100)
        val safety = (100 - state.falseRejectCount * 18).coerceIn(25, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.50f + safety * 0.30f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 84 -> 3
            overall >= 64 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.AGRIBOT_SORTER.baseBoltsReward + stars * 12 else 12
        val msg = when (stars) {
            3 -> "Razor-sharp HSV thresholding with median noise rejection!"
            2 -> "Good harvest sort. Tighten Hue max & turn Median Filter ON to eliminate false triggers."
            1 -> "Harvest sorted, though flickering light caused some misclassifications."
            else -> "Too many missed or mis-sorted produce! Keep Hue 0–25° and Sat >= 0.50."
        }
        return RunScorecard(
            labType = LabType.AGRIBOT_SORTER,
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
