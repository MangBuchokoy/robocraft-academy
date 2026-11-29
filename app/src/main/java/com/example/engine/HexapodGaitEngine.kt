package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.HexapodGaitState
import com.example.model.HexapodLeg
import com.example.model.LabType
import com.example.model.RectObstacle
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

object HexapodGaitEngine : RoboticsLabEngine<HexapodGaitState> {

    private val mountOffsets = listOf(
        Vec2(0.055f, -0.09f),  // 0: Front-Left
        Vec2(0.055f, 0.09f),   // 1: Front-Right
        Vec2(0.0f, -0.105f),   // 2: Mid-Left
        Vec2(0.0f, 0.105f),    // 3: Mid-Right
        Vec2(-0.055f, -0.09f), // 4: Rear-Left
        Vec2(-0.055f, 0.09f)   // 5: Rear-Right
    )

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): HexapodGaitState {
        val fissures = listOf(
            RectObstacle(left = 0.28f, top = 0.72f, right = 0.36f, bottom = 0.30f, label = "LAVA"),
            RectObstacle(left = 0.56f, top = 0.66f, right = 0.64f, bottom = 0.22f, label = "FISSURE"),
            RectObstacle(left = 0.74f, top = 0.86f, right = 0.81f, bottom = 0.42f, label = "VENT")
        )
        val startX = 0.10f
        val startY = 0.50f
        val legs = mountOffsets.mapIndexed { i, off ->
            HexapodLeg(
                index = i,
                side = if (off.y < 0) -1 else 1,
                mountOffset = off,
                footPos = Vec2(startX + off.x, startY + off.y),
                isStance = true,
                liftHeight = 0f,
                phase = 0f
            )
        }
        val poly = convexHull(legs.map { it.footPos })
        return HexapodGaitState(
            bodyX = startX,
            bodyY = startY,
            comWorld = Vec2(startX, startY),
            legs = legs,
            supportPolygon = poly,
            fissures = fissures,
            brainLines = listOf(
                "Gait: Tripod (Offset=0.50) | Stance Feet: 6/6",
                "CoM inside Support Polygon: STABLE | Tilt=0.0°",
                "Tip: Lower Phase Offset toward 0.17 for Wave Gait stability"
            )
        )
    }

    override fun applyControlInput(state: HexapodGaitState, input: LabControlInput): HexapodGaitState = when (input) {
        is LabControlInput.HexapodGait -> state.copy(
            gaitPhaseOffset = input.phaseOffset.coerceIn(0.15f, 0.65f),
            stepHeight = input.stepHeight.coerceIn(0.15f, 1.0f),
            strideFrequency = input.strideFreq.coerceIn(0.4f, 3.2f)
        )
        else -> state
    }

    override fun injectDisturbance(state: HexapodGaitState, lateralG: Float, verticalShakeG: Float): HexapodGaitState {
        if (state.isFinished) return state
        return state.copy(
            comWorld = Vec2(
                state.bodyX + verticalShakeG * 0.004f,
                (state.bodyY + lateralG * 0.045f).coerceIn(0.20f, 0.80f)
            )
        )
    }

    override fun step(state: HexapodGaitState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<HexapodGaitState> {
        if (state.isFinished) return EngineStepResult(state)

        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val imuLvl = upgrades[UpgradeType.LOW_NOISE_IMU] ?: 0
        val servoMult = ProgressRepository.servoSpeedMultiplier(servoLvl)

        val nextCycle = state.cycleTime + dt * state.strideFrequency * servoMult

        // Duty factor: Wave gait (~0.17 offset) keeps 5 legs down (duty ~0.82); Tripod (~0.50) keeps 3 legs down (duty ~0.52)
        // High stride frequency with high phase offset narrows stance duty factor and risks tipping!
        val dutyFactor = (0.86f - state.gaitPhaseOffset * 0.66f - (state.strideFrequency - 1.5f).coerceAtLeast(0f) * 0.06f)
            .coerceIn(0.38f, 0.85f)

        // Tripod order indices vs sequential Wave order indices
        val tripodGroup = listOf(0f, 0.5f, 0.5f, 0f, 0f, 0.5f)
        val waveOrder = listOf(0f, 0.166f, 0.333f, 0.5f, 0.666f, 0.833f)
        val blendToTripod = ((state.gaitPhaseOffset - 0.17f) / 0.33f).coerceIn(0f, 1f)

        var forwardVel = 0.036f * state.strideFrequency * servoMult
        var fissureHitThisTick = false

        val prelimBodyX = state.bodyX + forwardVel * dt
        val prelimBodyY = 0.50f + sin(nextCycle * 1.4f) * 0.025f

        val nextLegs = state.legs.mapIndexed { idx, leg ->
            val rawPhaseOffset = waveOrder[idx] * (1f - blendToTripod) + tripodGroup[idx] * blendToTripod
            val phase = (nextCycle + rawPhaseOffset) % 1f
            val isStance = phase < dutyFactor
            val swingT = if (!isStance) ((phase - dutyFactor) / (1f - dutyFactor)).coerceIn(0f, 1f) else 0f
            val lift = if (!isStance) sin(swingT * PI.toFloat()) * state.stepHeight else 0f

            // Stride sweep in X
            val strideLen = 0.075f
            val sweepX = if (isStance) {
                (0.5f - (phase / dutyFactor)) * strideLen
            } else {
                (-0.5f + swingT) * strideLen
            }

            val footX = prelimBodyX + leg.mountOffset.x + sweepX
            val footY = prelimBodyY + leg.mountOffset.y

            // Check if stance foot stepped into an uncovered lava fissure (insufficient stepHeight)
            val inFissure = isStance && state.fissures.any { f ->
                footX in f.left..f.right && footY in f.bottom..f.top
            }
            if (inFissure && state.stepHeight < 0.48f) {
                fissureHitThisTick = true
            }

            leg.copy(
                footPos = Vec2(footX, footY),
                isStance = isStance && !(inFissure && state.stepHeight < 0.48f),
                liftHeight = lift,
                phase = phase
            )
        }

        val stancePoints = nextLegs.filter { it.isStance }.map { it.footPos }
        val supportPoly = convexHull(stancePoints)
        val com = Vec2(prelimBodyX, prelimBodyY)
        val stable = stancePoints.size >= 3 && pointInPolygon(com, supportPoly)

        val imuDamp = ProgressRepository.imuNoiseMultiplier(imuLvl)
        val nextTilt = if (stable) {
            (state.tiltAngleDeg * 0.85f)
        } else {
            (state.tiltAngleDeg + 28f * imuDamp * dt).coerceAtMost(35f)
        }

        // Tipping slows forward speed heavily
        val actualBodyX = if (!stable || fissureHitThisTick) state.bodyX + forwardVel * 0.20f * dt else prelimBodyX
        val nextTipCount = if (!stable) state.tipCount + 1 else state.tipCount
        val nextFissureHits = if (fissureHitThisTick) state.fissureHits + 1 else state.fissureHits

        val nextBattery = (state.batteryPct - (1.8f + state.strideFrequency * 0.8f + state.stepHeight * 0.9f) * dt).coerceIn(0f, 100f)
        val reachedGoal = actualBodyX >= state.goalX
        val finished = reachedGoal || nextBattery <= 0f

        val gaitName = when {
            state.gaitPhaseOffset < 0.26f -> "WAVE GAIT"
            state.gaitPhaseOffset < 0.40f -> "RIPPLE GAIT"
            else -> "TRIPOD GAIT"
        }

        val brain = listOf(
            "$gaitName (Offset=${"%.2f".format(state.gaitPhaseOffset)}) | Stance=${stancePoints.size}/6 | Duty=${(dutyFactor * 100).toInt()}%",
            "Support Polygon: ${if (stable) "CoM INSIDE (STABLE)" else "CoM OUTSIDE (TIPPING!)"} | Tilt=${"%.1f".format(nextTilt)}°",
            "Progress=${((actualBodyX / state.goalX) * 100).toInt().coerceIn(0, 100)}% | Fissure Slips=$nextFissureHits"
        )

        val updated = state.copy(
            bodyX = actualBodyX,
            bodyY = prelimBodyY,
            comWorld = com,
            legs = nextLegs,
            supportPolygon = supportPoly,
            isStaticallyStable = stable,
            cycleTime = nextCycle,
            tiltAngleDeg = nextTilt,
            tipCount = nextTipCount,
            fissureHits = nextFissureHits,
            batteryPct = nextBattery,
            elapsedSec = state.elapsedSec + dt,
            statusMessage = when {
                reachedGoal -> "Volcanic ridge crossed!"
                !stable -> "INSTABILITY! Lower Gait Offset or Stride Freq to widen Support Polygon"
                fissureHitThisTick -> "Lava fissure snag! Increase Step Height slider"
                else -> "$gaitName active — ${stancePoints.size} feet planted"
            },
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = !stable || fissureHitThisTick,
            completedThisFrame = finished
        )
    }

    private fun convexHull(points: List<Vec2>): List<Vec2> {
        if (points.size < 3) return points
        val sorted = points.sortedWith(compareBy<Vec2> { it.x }.thenBy { it.y })
        fun cross(o: Vec2, a: Vec2, b: Vec2) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

        val lower = mutableListOf<Vec2>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower.last(), p) <= 0f) {
                lower.removeAt(lower.lastIndex)
            }
            lower.add(p)
        }
        val upper = mutableListOf<Vec2>()
        for (p in sorted.reversed()) {
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper.last(), p) <= 0f) {
                upper.removeAt(upper.lastIndex)
            }
            upper.add(p)
        }
        lower.removeAt(lower.lastIndex)
        upper.removeAt(upper.lastIndex)
        return lower + upper
    }

    private fun pointInPolygon(p: Vec2, poly: List<Vec2>): Boolean {
        if (poly.size < 3) return false
        var inside = false
        var j = poly.lastIndex
        for (i in poly.indices) {
            val pi = poly[i]
            val pj = poly[j]
            val intersect = ((pi.y > p.y) != (pj.y > p.y)) &&
                (p.x < (pj.x - pi.x) * (p.y - pi.y) / ((pj.y - pi.y).takeIf { abs(it) > 1e-6f } ?: 1e-6f) + pi.x)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    override fun computeScorecard(state: HexapodGaitState): RunScorecard {
        val passed = state.bodyX >= state.goalX
        val accuracy = if (passed) 94 else ((state.bodyX / state.goalX) * 75f).roundToInt()
        val safety = (100 - state.tipCount / 2 - state.fissureHits * 2).coerceIn(20, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.40f + safety * 0.40f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 -> 3
            overall >= 62 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.VOLCANO_HEXAPOD.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Flawless static stability across the volcanic ridge!"
            2 -> "Crossed ridge. Morph toward Wave Gait & higher Step Height over fissures."
            1 -> "Reached goal, though CoM left the Support Polygon during high-speed strides."
            else -> "Hexapod ran out of power on the lava rocks!"
        }
        return RunScorecard(
            labType = LabType.VOLCANO_HEXAPOD,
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
