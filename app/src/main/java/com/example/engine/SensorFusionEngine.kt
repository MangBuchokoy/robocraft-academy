package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.CaveMapperState
import com.example.model.CircleZone
import com.example.model.LabType
import com.example.model.LidarRay
import com.example.model.RectObstacle
import com.example.model.RunScorecard
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object SensorFusionEngine {

    private const val ROVER_RADIUS = 0.032f
    private const val BASE_LIDAR_RANGE = 0.36f
    private const val NUM_RAYS = 16

    fun createInitialState(lidarLevel: Int = 0): CaveMapperState {
        // Coordinates in normalized [0..1] x [0..1] where y goes top-to-bottom
        val walls = listOf(
            // Outer boundaries
            RectObstacle(0f, 0f, 1f, 0.035f),
            RectObstacle(0f, 0.965f, 1f, 1f),
            RectObstacle(0f, 0f, 0.035f, 1f),
            RectObstacle(0.965f, 0f, 1f, 1f),
            // Internal cavern rock pillars forming S-curve tunnel
            RectObstacle(0.24f, 0.56f, 0.56f, 0.72f, "ROCK"),
            RectObstacle(0.46f, 0.22f, 0.72f, 0.38f, "ROCK")
        )
        val mudZones = listOf(
            CircleZone(Vec2(0.42f, 0.84f), 0.105f, "MUD"),
            CircleZone(Vec2(0.76f, 0.48f), 0.11f, "MUD"),
            CircleZone(Vec2(0.32f, 0.28f), 0.095f, "MUD")
        )
        val landmarks = listOf(
            Vec2(0.06f, 0.52f),
            Vec2(0.58f, 0.93f),
            Vec2(0.93f, 0.65f),
            Vec2(0.44f, 0.44f),
            Vec2(0.12f, 0.12f),
            Vec2(0.92f, 0.12f)
        )
        val waypoints = listOf(
            Vec2(0.78f, 0.78f),
            Vec2(0.82f, 0.24f),
            Vec2(0.18f, 0.16f)
        )

        val startPos = Vec2(0.14f, 0.84f)
        val startHeading = -0.15f
        val maxRange = BASE_LIDAR_RANGE * ProgressRepository.lidarRangeBonus(lidarLevel)
        val initialRays = castLidar(startPos, startHeading, walls, landmarks, maxRange)

        return CaveMapperState(
            truePos = startPos,
            trueHeadingRad = startHeading,
            estPos = startPos,
            estHeadingRad = startHeading,
            lidarRays = initialRays,
            walls = walls,
            mudZones = mudZones,
            landmarks = landmarks,
            waypoints = waypoints,
            trueTrail = listOf(startPos),
            estTrail = listOf(startPos),
            brainLines = buildBrainLines(0.55f, 0f, false, initialRays.count { it.hitLandmark }, 0, waypoints.size)
        )
    }

    fun setAlphaTrust(state: CaveMapperState, alpha: Float): CaveMapperState =
        state.copy(alphaTrust = alpha.coerceIn(0f, 1f))

    fun setDriveControls(state: CaveMapperState, throttle: Float, steering: Float): CaveMapperState =
        state.copy(
            throttle = throttle.coerceIn(-1f, 1f),
            steering = steering.coerceIn(-1f, 1f)
        )

    data class StepResult(
        val state: CaveMapperState,
        val collidedThisFrame: Boolean,
        val completedThisFrame: Boolean
    )

    fun step(
        state: CaveMapperState,
        dt: Float,
        encoderUpgradeLevel: Int,
        lidarUpgradeLevel: Int,
        servoUpgradeLevel: Int
    ): StepResult {
        if (state.isFinished) return StepResult(state, collidedThisFrame = false, completedThisFrame = false)

        val servoMult = ProgressRepository.servoSpeedMultiplier(servoUpgradeLevel)
        val driftMult = ProgressRepository.encoderDriftMultiplier(encoderUpgradeLevel)
        val maxRange = BASE_LIDAR_RANGE * ProgressRepository.lidarRangeBonus(lidarUpgradeLevel)

        val speed = 0.24f * servoMult * state.throttle
        val turnRate = 2.6f * state.steering

        val inMud = state.mudZones.any {
            hypot(state.truePos.x - it.center.x, state.truePos.y - it.center.y) <= it.radius
        }

        // True physics: mud slows rover slightly & introduces slight lateral pull
        val trueSpeed = if (inMud) speed * 0.72f else speed
        val nextTrueHeading = wrapAngle(state.trueHeadingRad + turnRate * dt)
        val nextTruePos = Vec2(
            state.truePos.x + cos(nextTrueHeading) * trueSpeed * dt,
            state.truePos.y + sin(nextTrueHeading) * trueSpeed * dt
        )

        // Wheel encoder odometry prediction (suffers severe slip drift in mud!)
        val slipBiasSpeed = if (inMud) (1.55f * driftMult) else (1.03f)
        val slipYawDrift = if (inMud) (1.25f * driftMult * (if (state.throttle >= 0f) 1f else -1f)) else 0.04f * driftMult
        val odomHeading = wrapAngle(state.estHeadingRad + (turnRate + slipYawDrift * kotlin.math.abs(state.throttle)) * dt)
        val odomPos = Vec2(
            state.estPos.x + cos(odomHeading) * (speed * slipBiasSpeed) * dt,
            state.estPos.y + sin(odomHeading) * (speed * slipBiasSpeed) * dt
        )

        // Cast 16-ray 2D LiDAR from True Robot pose
        val rays = castLidar(nextTruePos, nextTrueHeading, state.walls, state.landmarks, maxRange)
        val landmarkHits = rays.count { it.hitLandmark }

        // LiDAR measurement update (with realistic sensor noise that increases if alpha is pushed to 1.0)
        val lidarNoiseAmp = 0.008f * state.alphaTrust
        val measPos = Vec2(
            nextTruePos.x + (Random.nextFloat() - 0.5f) * lidarNoiseAmp,
            nextTruePos.y + (Random.nextFloat() - 0.5f) * lidarNoiseAmp
        )
        val measHeading = wrapAngle(nextTrueHeading + (Random.nextFloat() - 0.5f) * 0.03f * state.alphaTrust)

        // Complementary Filter Fusion:
        // Low alpha -> trusts odometry (accumulates mud slip!)
        // Balanced/High alpha -> fuses LiDAR landmark/wall observations
        val correctionStrength = if (landmarkHits > 0) 1.0f else 0.55f
        val fuseGain = (state.alphaTrust * correctionStrength * 8.5f * dt).coerceIn(0f, 0.85f)

        val fusedX = odomPos.x + (measPos.x - odomPos.x) * fuseGain
        val fusedY = odomPos.y + (measPos.y - odomPos.y) * fuseGain
        val fusedHeading = wrapAngle(odomHeading + wrapAngle(measHeading - odomHeading) * fuseGain)
        val nextEstPos = Vec2(fusedX.coerceIn(0.02f, 0.98f), fusedY.coerceIn(0.02f, 0.98f))

        val driftErr = hypot(nextTruePos.x - nextEstPos.x, nextTruePos.y - nextEstPos.y)
        val maxDrift = maxOf(state.maxDriftError, driftErr)

        // Check wall collision
        val hitWall = state.walls.any { circleIntersectsRect(nextTruePos, ROVER_RADIUS, it) }

        // Check waypoint progress
        var wpIdx = state.currentWaypointIndex
        if (!hitWall && wpIdx < state.waypoints.size) {
            val wp = state.waypoints[wpIdx]
            if (hypot(nextTruePos.x - wp.x, nextTruePos.y - wp.y) <= 0.075f) {
                wpIdx++
            }
        }
        val reachedAll = wpIdx >= state.waypoints.size

        // Append trails sparingly for crisp canvas rendering
        val nextTrueTrail = if (state.trueTrail.isEmpty() ||
            hypot(nextTruePos.x - state.trueTrail.last().x, nextTruePos.y - state.trueTrail.last().y) > 0.018f
        ) {
            (state.trueTrail + nextTruePos).takeLast(140)
        } else state.trueTrail

        val nextEstTrail = if (state.estTrail.isEmpty() ||
            hypot(nextEstPos.x - state.estTrail.last().x, nextEstPos.y - state.estTrail.last().y) > 0.018f
        ) {
            (state.estTrail + nextEstPos).takeLast(140)
        } else state.estTrail

        val nextBattery = (state.batteryPct - (0.7f + kotlin.math.abs(state.throttle) * 1.9f) * dt).coerceIn(0f, 100f)
        val finished = hitWall || reachedAll || nextBattery <= 0f

        val nextStatus = when {
            hitWall -> "CRASH! Odometry drift sent rover into cavern wall"
            reachedAll -> "Cave mapped! All 3 survey beacons reached"
            nextBattery <= 0f -> "Rover battery depleted inside cavern"
            inMud && state.alphaTrust < 0.25f -> "MUD SLIP! Increase α LiDAR Trust to lock Ghost pose"
            inMud -> "Traversing mud zone — Complementary filter compensating slip"
            else -> "Waypoint ${wpIdx + 1}/${state.waypoints.size}: Follow cyan beacons"
        }

        val updated = state.copy(
            truePos = nextTruePos,
            trueHeadingRad = nextTrueHeading,
            estPos = nextEstPos,
            estHeadingRad = fusedHeading,
            inMudZone = inMud,
            driftError = driftErr,
            maxDriftError = maxDrift,
            lidarRays = rays,
            currentWaypointIndex = wpIdx,
            trueTrail = nextTrueTrail,
            estTrail = nextEstTrail,
            collided = hitWall,
            batteryPct = nextBattery,
            elapsedSec = state.elapsedSec + dt,
            statusMessage = nextStatus,
            brainLines = buildBrainLines(state.alphaTrust, driftErr, inMud, landmarkHits, wpIdx, state.waypoints.size),
            isFinished = finished
        ).let {
            if (finished) it.copy(scorecard = evaluateScorecard(it)) else it
        }

        return StepResult(
            state = updated,
            collidedThisFrame = hitWall,
            completedThisFrame = finished
        )
    }

    private fun castLidar(
        origin: Vec2,
        headingRad: Float,
        walls: List<RectObstacle>,
        landmarks: List<Vec2>,
        maxRange: Float
    ): List<LidarRay> {
        val rays = ArrayList<LidarRay>(NUM_RAYS)
        for (i in 0 until NUM_RAYS) {
            val angle = headingRad + (i * (2f * PI.toFloat() / NUM_RAYS))
            val dx = cos(angle)
            val dy = sin(angle)
            var minDist = maxRange
            var hitLandmark = false

            // Ray-AABB intersection against all walls
            for (w in walls) {
                val d = rayRectIntersect(origin.x, origin.y, dx, dy, w)
                if (d != null && d < minDist) {
                    minDist = d
                }
            }

            // Check landmark beacons (small radius 0.032f)
            for (lm in landmarks) {
                val toLmX = lm.x - origin.x
                val toLmY = lm.y - origin.y
                val proj = toLmX * dx + toLmY * dy
                if (proj > 0f && proj < minDist) {
                    val perp = kotlin.math.abs(toLmX * dy - toLmY * dx)
                    if (perp <= 0.036f) {
                        minDist = proj
                        hitLandmark = true
                    }
                }
            }

            val noisyDist = (minDist + (Random.nextFloat() - 0.5f) * 0.008f).coerceIn(0.02f, maxRange)
            rays.add(
                LidarRay(
                    angleRad = angle,
                    distance = noisyDist,
                    maxRange = maxRange,
                    hitPoint = Vec2(origin.x + dx * noisyDist, origin.y + dy * noisyDist),
                    hitLandmark = hitLandmark
                )
            )
        }
        return rays
    }

    private fun rayRectIntersect(ox: Float, oy: Float, dx: Float, dy: Float, r: RectObstacle): Float? {
        val invDx = if (kotlin.math.abs(dx) > 1e-6f) 1f / dx else 1e6f
        val invDy = if (kotlin.math.abs(dy) > 1e-6f) 1f / dy else 1e6f

        val t1 = (r.left - ox) * invDx
        val t2 = (r.right - ox) * invDx
        val t3 = (r.top - oy) * invDy
        val t4 = (r.bottom - oy) * invDy

        val tmin = maxOf(minOf(t1, t2), minOf(t3, t4))
        val tmax = minOf(maxOf(t1, t2), maxOf(t3, t4))

        if (tmax < 0f || tmin > tmax) return null
        return if (tmin >= 0f) tmin else tmax
    }

    private fun circleIntersectsRect(c: Vec2, radius: Float, r: RectObstacle): Boolean {
        val closestX = c.x.coerceIn(r.left, r.right)
        val closestY = c.y.coerceIn(r.bottom.coerceAtMost(r.top), r.bottom.coerceAtLeast(r.top))
        return hypot(c.x - closestX, c.y - closestY) < radius
    }

    private fun evaluateScorecard(state: CaveMapperState): RunScorecard {
        val passed = !state.collided && state.currentWaypointIndex >= state.waypoints.size
        val wpRatio = state.currentWaypointIndex.toFloat() / state.waypoints.size
        val driftPenalty = (state.maxDriftError * 180f).roundToInt()
        val accuracy = if (passed) (100 - driftPenalty).coerceIn(45, 100) else (wpRatio * 60f).roundToInt()
        val safety = if (state.collided) 15 else (100 - (state.maxDriftError * 120f).roundToInt()).coerceIn(40, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = ((accuracy * 0.45f) + (safety * 0.35f) + (battery * 0.20f)).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 -> 3
            overall >= 62 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.CAVE_MAPPER.baseBoltsReward + stars * 12 else 12
        val msg = when (stars) {
            3 -> "Crisp sensor fusion! Ghost tracked True Pose through mud."
            2 -> "Cavern surveyed. Tune α slightly higher in mud to cut drift."
            1 -> "Survey complete with notable odometry drift."
            else -> "Wall collision! Raise LiDAR α trust so Ghost stays accurate."
        }
        return RunScorecard(
            labType = LabType.CAVE_MAPPER,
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

    private fun buildBrainLines(
        alpha: Float,
        drift: Float,
        inMud: Boolean,
        landmarkHits: Int,
        wpIdx: Int,
        totalWp: Int
    ): List<String> = listOf(
        "Fusion: x̂ = (1-α)x_odom + α·x_LiDAR  |  α=${"%.2f".format(alpha)}",
        "Pose Drift Error: ${"%.3f".format(drift)}m  |  Surface: ${if (inMud) "MUD (HIGH SLIP)" else "ROCK"}",
        "16-Ray LiDAR Landmarks Locked: $landmarkHits  |  Beacons: $wpIdx/$totalWp"
    )

    private fun wrapAngle(a: Float): Float {
        var ang = a
        while (ang > PI) ang -= (2.0 * PI).toFloat()
        while (ang < -PI) ang += (2.0 * PI).toFloat()
        return ang
    }
}
