package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.BoidBoat
import com.example.model.LabType
import com.example.model.OilParticle
import com.example.model.RunScorecard
import com.example.model.SwarmBoidsState
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object SwarmBoidsEngine : RoboticsLabEngine<SwarmBoidsState> {

    private const val BOID_COUNT = 15
    private const val OIL_COUNT = 26

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): SwarmBoidsState {
        val rng = Random(42)
        val boids = List(BOID_COUNT) { i ->
            val angle = (i.toFloat() / BOID_COUNT) * 2f * PI.toFloat()
            val rad = 0.34f
            BoidBoat(
                id = i + 1,
                pos = Vec2(0.50f + cos(angle) * rad, 0.50f + sin(angle) * rad),
                vel = Vec2(-sin(angle) * 0.12f, cos(angle) * 0.12f),
                headingRad = angle + PI.toFloat() * 0.5f
            )
        }
        val oil = List(OIL_COUNT) {
            val a = rng.nextFloat() * 2f * PI.toFloat()
            val r = rng.nextFloat() * 0.22f
            OilParticle(
                pos = Vec2(0.50f + cos(a) * r, 0.50f + sin(a) * r),
                vel = Vec2((rng.nextFloat() - 0.5f) * 0.04f, (rng.nextFloat() - 0.5f) * 0.04f)
            )
        }
        return SwarmBoidsState(
            boids = boids,
            oilParticles = oil,
            brainLines = listOf(
                "Reynolds Boids: Sep=1.40 | Align=1.00 | Coh=1.10",
                "Mesh Range=0.28m | Active Links: 0 | Contained: 0%",
                "Corralling drifting oil slick within target perimeter"
            )
        )
    }

    override fun applyControlInput(state: SwarmBoidsState, input: LabControlInput): SwarmBoidsState = when (input) {
        is LabControlInput.SwarmWeights -> state.copy(
            separationWeight = input.sep.coerceIn(0f, 3f),
            alignmentWeight = input.align.coerceIn(0f, 3f),
            cohesionWeight = input.coh.coerceIn(0f, 3f)
        )
        is LabControlInput.SwarmRadioRange -> state.copy(radioRange = input.range.coerceIn(0.10f, 0.55f))
        else -> state
    }

    override fun injectDisturbance(state: SwarmBoidsState, lateralG: Float, verticalShakeG: Float): SwarmBoidsState {
        if (state.isFinished) return state
        return state.copy(
            windCurrent = Vec2(
                (0.03f + lateralG * 0.07f).coerceIn(-0.12f, 0.12f),
                (0.01f + verticalShakeG * 0.01f).coerceIn(-0.09f, 0.09f)
            )
        )
    }

    override fun step(state: SwarmBoidsState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<SwarmBoidsState> {
        if (state.isFinished) return EngineStepResult(state)

        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val lidarLvl = upgrades[UpgradeType.LONG_RANGE_LIDAR] ?: 0
        val maxSpeed = 0.24f * ProgressRepository.servoSpeedMultiplier(servoLvl)
        val effectiveRange = state.radioRange * ProgressRepository.lidarRangeBonus(lidarLvl)

        val links = mutableListOf<Pair<Int, Int>>()
        var collisionsThisTick = 0
        var isolatedCount = 0

        // Compute oil center of mass so boats gently shepherd around the slick
        val oilCenter = if (state.oilParticles.isNotEmpty()) {
            Vec2(
                state.oilParticles.map { it.pos.x }.average().toFloat(),
                state.oilParticles.map { it.pos.y }.average().toFloat()
            )
        } else state.containmentGoal

        val nextBoids = state.boids.mapIndexed { idx, me ->
            var sepX = 0f; var sepY = 0f
            var aliX = 0f; var aliY = 0f
            var cohX = 0f; var cohY = 0f
            var neighbors = 0

            state.boids.forEachIndexed { j, other ->
                if (idx == j) return@forEachIndexed
                val dx = other.pos.x - me.pos.x
                val dy = other.pos.y - me.pos.y
                val d = hypot(dx, dy)
                if (d < 0.032f) collisionsThisTick++
                if (d < effectiveRange && d > 1e-4f) {
                    neighbors++
                    if (idx < j) links.add(me.id to other.id)
                    if (d < 0.11f) {
                        val push = (0.11f - d) / 0.11f
                        sepX -= (dx / d) * push
                        sepY -= (dy / d) * push
                    }
                    aliX += other.vel.x
                    aliY += other.vel.y
                    cohX += other.pos.x
                    cohY += other.pos.y
                }
            }

            if (neighbors == 0) isolatedCount++

            var ax = sepX * state.separationWeight * 0.45f
            var ay = sepY * state.separationWeight * 0.45f

            if (neighbors > 0) {
                ax += ((aliX / neighbors) - me.vel.x) * state.alignmentWeight * 0.9f
                ay += ((aliY / neighbors) - me.vel.y) * state.alignmentWeight * 0.9f

                val cx = (cohX / neighbors) - me.pos.x
                val cy = (cohY / neighbors) - me.pos.y
                ax += cx * state.cohesionWeight * 0.85f
                ay += cy * state.cohesionWeight * 0.85f
            }

            // Orbit / corral around oil center at ideal ~0.23 radius
            val toOilX = oilCenter.x - me.pos.x
            val toOilY = oilCenter.y - me.pos.y
            val oilDist = hypot(toOilX, toOilY).coerceAtLeast(1e-4f)
            val radialErr = oilDist - 0.23f
            ax += (toOilX / oilDist) * radialErr * 0.55f + (-toOilY / oilDist) * 0.12f
            ay += (toOilY / oilDist) * radialErr * 0.55f + (toOilX / oilDist) * 0.12f

            // Soft arena walls
            if (me.pos.x < 0.08f) ax += 0.6f
            if (me.pos.x > 0.92f) ax -= 0.6f
            if (me.pos.y < 0.08f) ay += 0.6f
            if (me.pos.y > 0.92f) ay -= 0.6f

            var vx = me.vel.x + ax * dt
            var vy = me.vel.y + ay * dt
            val spd = hypot(vx, vy)
            if (spd > maxSpeed) {
                vx = (vx / spd) * maxSpeed
                vy = (vy / spd) * maxSpeed
            }
            val nx = (me.pos.x + vx * dt).coerceIn(0.04f, 0.96f)
            val ny = (me.pos.y + vy * dt).coerceIn(0.04f, 0.96f)
            me.copy(pos = Vec2(nx, ny), vel = Vec2(vx, vy), headingRad = atan2(vy, vx))
        }

        // Oil particles drift & get pushed inward by nearby micro-boats
        var containedCount = 0
        val nextOil = state.oilParticles.map { p ->
            var ovx = p.vel.x * 0.97f + state.windCurrent.x * dt * 0.45f
            var ovy = p.vel.y * 0.97f + state.windCurrent.y * dt * 0.45f

            // Natural slick expansion away from oilCenter
            val ex = p.pos.x - oilCenter.x
            val ey = p.pos.y - oilCenter.y
            ovx += ex * 0.08f * dt
            ovy += ey * 0.08f * dt

            // Nearby micro-boats herd oil back toward containment goal
            for (b in nextBoids) {
                val dx = p.pos.x - b.pos.x
                val dy = p.pos.y - b.pos.y
                val d = hypot(dx, dy)
                if (d < 0.14f) {
                    val toGoalX = state.containmentGoal.x - p.pos.x
                    val toGoalY = state.containmentGoal.y - p.pos.y
                    ovx += toGoalX * 0.85f * dt
                    ovy += toGoalY * 0.85f * dt
                }
            }

            val nx = (p.pos.x + ovx * dt).coerceIn(0.06f, 0.94f)
            val ny = (p.pos.y + ovy * dt).coerceIn(0.06f, 0.94f)
            val isContained = hypot(nx - state.containmentGoal.x, ny - state.containmentGoal.y) <= 0.23f
            if (isContained) containedCount++
            OilParticle(Vec2(nx, ny), Vec2(ovx, ovy), isContained)
        }

        val containedPct = ((containedCount.toFloat() / OIL_COUNT) * 100f).roundToInt().coerceIn(0, 100)
        val nextElapsed = state.elapsedSec + dt
        val nextBattery = (state.batteryPct - (2.4f + effectiveRange * 2.1f) * dt).coerceIn(0f, 100f)
        val finished = nextElapsed >= state.durationTargetSec || nextBattery <= 0f

        val brain = listOf(
            "Sep=${"%.2f".format(state.separationWeight)} Ali=${"%.2f".format(state.alignmentWeight)} Coh=${"%.2f".format(state.cohesionWeight)}",
            "Mesh Range=${"%.2f".format(effectiveRange)} | Links=${links.size} | Isolated=$isolatedCount",
            "Oil Contained=$containedPct% | Collisions=${state.boatCollisions + collisionsThisTick / 2}"
        )

        val updated = state.copy(
            boids = nextBoids,
            oilParticles = nextOil,
            meshLinks = links,
            containedPct = containedPct,
            boatCollisions = state.boatCollisions + collisionsThisTick / 2,
            isolatedFrames = state.isolatedFrames + (if (isolatedCount > 2) 1 else 0),
            batteryPct = nextBattery,
            elapsedSec = nextElapsed,
            statusMessage = "Corralling oil slick ($containedPct% contained) • ${(state.durationTargetSec - nextElapsed).coerceAtLeast(0f).toInt()}s left",
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = collisionsThisTick > 0,
            completedThisFrame = finished
        )
    }

    override fun computeScorecard(state: SwarmBoidsState): RunScorecard {
        val passed = state.containedPct >= 50
        val accuracy = state.containedPct.coerceIn(0, 100)
        val safety = (100 - state.boatCollisions * 2 - state.isolatedFrames / 8).coerceIn(20, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 80 -> 3
            overall >= 60 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.REEF_PATROL.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Cohesive decentralized fleet! Oil slick tightly corralled."
            2 -> "Patrol succeeded. Balance Separation & Cohesion to boost containment."
            1 -> "Slick partially contained, with mesh splits or collisions."
            else -> "Oil slick dispersed! Increase Cohesion and Radio Mesh range."
        }
        return RunScorecard(
            labType = LabType.REEF_PATROL,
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
