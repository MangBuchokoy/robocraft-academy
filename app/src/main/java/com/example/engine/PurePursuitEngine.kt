package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.CanyonRacerState
import com.example.model.LabType
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object PurePursuitEngine : RoboticsLabEngine<CanyonRacerState> {

    private const val HALF_TRACK_WIDTH = 0.088f

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): CanyonRacerState {
        // Winding canyon spline across [0.10..0.90]
        val samples = 42
        val center = (0 until samples).map { i ->
            val t = i / (samples - 1f)
            val x = 0.10f + t * 0.80f
            val y = 0.52f + sin(t * 2.5f * PI.toFloat()) * 0.24f - sin(t * 5.0f * PI.toFloat()) * 0.06f
            Vec2(x, y)
        }
        val left = mutableListOf<Vec2>()
        val right = mutableListOf<Vec2>()
        for (i in center.indices) {
            val prev = center[(i - 1).coerceAtLeast(0)]
            val next = center[(i + 1).coerceAtMost(center.lastIndex)]
            val dx = next.x - prev.x
            val dy = next.y - prev.y
            val len = hypot(dx, dy).coerceAtLeast(1e-4f)
            val nx = -dy / len
            val ny = dx / len
            left.add(Vec2(center[i].x + nx * HALF_TRACK_WIDTH, center[i].y + ny * HALF_TRACK_WIDTH))
            right.add(Vec2(center[i].x - nx * HALF_TRACK_WIDTH, center[i].y - ny * HALF_TRACK_WIDTH))
        }

        val start = center.first()
        val second = center[1]
        val startHeading = kotlin.math.atan2(second.y - start.y, second.x - start.x)

        return CanyonRacerState(
            roverPos = start,
            roverHeadingRad = startHeading,
            roverSpeed = 0.22f,
            centerSpline = center,
            leftWallSpline = left,
            rightWallSpline = right,
            lookaheadTarget = center[3],
            trail = listOf(start),
            brainLines = listOf(
                "Pure Pursuit: κ = 2·y_local / Ld²",
                "Ld=0.16m | Speed=0.28 m/s | CTE=0.00m",
                "Short Ld -> oscillation | Long Ld -> corner cutting"
            )
        )
    }

    override fun applyControlInput(state: CanyonRacerState, input: LabControlInput): CanyonRacerState = when (input) {
        is LabControlInput.PurePursuitParams -> state.copy(
            lookaheadDist = input.lookaheadDist.coerceIn(0.05f, 0.34f),
            targetCruiseSpeed = input.cruiseSpeed.coerceIn(0.10f, 0.45f)
        )
        else -> state
    }

    override fun injectDisturbance(state: CanyonRacerState, lateralG: Float, verticalShakeG: Float): CanyonRacerState {
        if (state.isFinished) return state
        return state.copy(roverHeadingRad = state.roverHeadingRad + lateralG * 0.08f)
    }

    override fun step(state: CanyonRacerState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<CanyonRacerState> {
        if (state.isFinished) return EngineStepResult(state)

        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val encLvl = upgrades[UpgradeType.PRECISION_ENCODERS] ?: 0
        val imuLvl = upgrades[UpgradeType.LOW_NOISE_IMU] ?: 0

        val spline = state.centerSpline
        // Find closest point index on spline
        var closestIdx = 0
        var closestDist = Float.POSITIVE_INFINITY
        spline.forEachIndexed { idx, p ->
            val d = hypot(p.x - state.roverPos.x, p.y - state.roverPos.y)
            if (d < closestDist) {
                closestDist = d
                closestIdx = idx
            }
        }

        // Find lookahead point forward along spline at distance >= Ld
        var targetPt = spline.last()
        for (i in closestIdx until spline.size) {
            val d = hypot(spline[i].x - state.roverPos.x, spline[i].y - state.roverPos.y)
            if (d >= state.lookaheadDist) {
                targetPt = spline[i]
                break
            }
        }

        // Transform lookahead point into rover body frame
        val dx = targetPt.x - state.roverPos.x
        val dy = targetPt.y - state.roverPos.y
        val cosH = cos(state.roverHeadingRad)
        val sinH = sin(state.roverHeadingRad)
        val localY = -sinH * dx + cosH * dy
        val actualLd = hypot(dx, dy).coerceAtLeast(0.04f)

        // Geometric Pure Pursuit curvature: kappa = 2 * y_local / Ld^2
        val rawCurvature = (2f * localY) / (actualLd * actualLd)
        val dampFactor = ProgressRepository.imuNoiseMultiplier(imuLvl)
        // High speed + very short Ld creates underdamped steering oscillation
        val oscillationRipple = if (state.lookaheadDist < 0.09f) {
            sin(state.elapsedSec * 16f) * 2.2f * dampFactor
        } else 0f

        val curvature = (rawCurvature + oscillationRipple).coerceIn(-14f, 14f)
        val speed = state.targetCruiseSpeed * ProgressRepository.servoSpeedMultiplier(servoLvl) *
            (1f - (encLvl * 0.02f)) // smooth high-traction turns

        val omega = speed * curvature
        val nextHeading = state.roverHeadingRad + omega * dt
        val nextPos = Vec2(
            (state.roverPos.x + cos(nextHeading) * speed * dt).coerceIn(0.03f, 0.97f),
            (state.roverPos.y + sin(nextHeading) * speed * dt).coerceIn(0.05f, 0.95f)
        )

        val wallHit = closestDist > HALF_TRACK_WIDTH
        val nextWallHits = if (wallHit) state.wallHits + 1 else state.wallHits
        val maxCte = maxOf(state.maxCrossTrackError, closestDist)
        val progress = (closestIdx.toFloat() / (spline.size - 1)).coerceIn(0f, 1f)
        val nextTrail = if (state.trail.isEmpty() || hypot(nextPos.x - state.trail.last().x, nextPos.y - state.trail.last().y) > 0.015f) {
            (state.trail + nextPos).takeLast(140)
        } else state.trail

        val nextBattery = (state.batteryPct - (1.4f + speed * 4.2f) * dt).coerceIn(0f, 100f)
        val finished = closestIdx >= spline.lastIndex - 1 || nextBattery <= 0f

        val brain = listOf(
            "κ = 2·y_local/Ld² = ${"%.2f".format(curvature)} m⁻¹ | ω=${"%.2f".format(omega)} rad/s",
            "Ld=${"%.2f".format(state.lookaheadDist)}m | Speed=${"%.2f".format(speed)} | CTE=${"%.3f".format(closestDist)}m",
            "Progress=${(progress * 100).toInt()}% | Wall Scrapes=$nextWallHits"
        )

        val updated = state.copy(
            roverPos = nextPos,
            roverHeadingRad = nextHeading,
            roverSpeed = speed,
            lookaheadTarget = targetPt,
            turningCurvature = curvature,
            crossTrackError = closestDist,
            maxCrossTrackError = maxCte,
            progressRatio = progress,
            wallHits = nextWallHits,
            trail = nextTrail,
            batteryPct = nextBattery,
            elapsedSec = state.elapsedSec + dt,
            statusMessage = when {
                finished && closestIdx >= spline.lastIndex - 1 -> "Canyon run complete! Max CTE: ${"%.3f".format(maxCte)}m"
                wallHit -> "WALL SCRAPE! Shorten Ld to stop cutting corners (or raise Ld if oscillating)"
                else -> "Tracking canyon spline (${(progress * 100).toInt()}%) — CTE ${"%.2f".format(closestDist)}m"
            },
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = wallHit,
            completedThisFrame = finished
        )
    }

    override fun computeScorecard(state: CanyonRacerState): RunScorecard {
        val passed = state.progressRatio >= 0.90f
        val accuracy = (100 - (state.maxCrossTrackError * 450f).roundToInt()).coerceIn(25, 100)
        val safety = (100 - state.wallHits * 3).coerceIn(15, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 -> 3
            overall >= 62 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.CANYON_RACER.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Apex Pure Pursuit! Minimal cross-track error at high speed."
            2 -> "Canyon cleared. Tune Ld around 0.12–0.18m for tightest apex lines."
            1 -> "Finished canyon with wall scrapes from corner-cutting or oscillation."
            else -> "Battery ran dry before canyon exit!"
        }
        return RunScorecard(
            labType = LabType.CANYON_RACER,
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
