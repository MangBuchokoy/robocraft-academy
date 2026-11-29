package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.GridPos
import com.example.model.LabType
import com.example.model.LidarRay
import com.example.model.RunScorecard
import com.example.model.SlamState
import com.example.model.TrappedBeacon
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object SlamEngine : RoboticsLabEngine<SlamState> {

    private const val COLS = 20
    private const val ROWS = 14

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): SlamState {
        val walls = BooleanArray(COLS * ROWS) { false }
        for (c in 0 until COLS) {
            walls[c] = true
            walls[(ROWS - 1) * COLS + c] = true
        }
        for (r in 0 until ROWS) {
            walls[r * COLS] = true
            walls[r * COLS + (COLS - 1)] = true
        }
        // Collapsed interior partitions with doorways
        for (r in 2..9) walls[r * COLS + 6] = true
        walls[5 * COLS + 6] = false
        walls[6 * COLS + 6] = false

        for (c in 8..16) walls[4 * COLS + c] = true
        walls[4 * COLS + 12] = false

        for (r in 7..11) walls[r * COLS + 13] = true
        walls[9 * COLS + 13] = false

        walls[9 * COLS + 3] = true
        walls[9 * COLS + 4] = true

        val beacons = listOf(
            TrappedBeacon(1, Vec2(3.5f, 3.0f)),
            TrappedBeacon(2, Vec2(16.5f, 2.2f)),
            TrappedBeacon(3, Vec2(16.8f, 11.2f))
        )
        val home = Vec2(2.5f, 11.5f)
        val logOdds = MutableList(COLS * ROWS) { 0f }
        // Mark immediate start tile free
        logOdds[11 * COLS + 2] = -2.0f

        return SlamState(
            gridCols = COLS,
            gridRows = ROWS,
            trueWalls = walls.toList(),
            logOddsGrid = logOdds,
            dronePos = home,
            homeBase = home,
            beacons = beacons,
            brainLines = listOf(
                "Log-Odds SLAM: L(m|z) = L_prev + log(p_occ / (1 - p_occ))",
                "Rays/tick: ${24 + (upgrades[UpgradeType.NEURAL_COMPUTE_CORE] ?: 0) * 4}  |  Explored: 0%",
                "State: FRONTIER_EXPLORE  |  Beacons: 0/3"
            )
        )
    }

    override fun applyControlInput(state: SlamState, input: LabControlInput): SlamState = when (input) {
        is LabControlInput.SlamConfidence -> state.copy(confidenceThreshold = input.value.coerceIn(0.50f, 0.92f))
        is LabControlInput.SlamRtbBattery -> state.copy(rtbBatteryThreshold = input.value.coerceIn(10f, 45f))
        else -> state
    }

    override fun injectDisturbance(state: SlamState, lateralG: Float, verticalShakeG: Float): SlamState {
        if (state.isFinished) return state
        val nudgedX = (state.dronePos.x + lateralG * 0.04f).coerceIn(1.3f, COLS - 1.3f)
        val c = nudgedX.toInt().coerceIn(0, COLS - 1)
        val r = state.dronePos.y.toInt().coerceIn(0, ROWS - 1)
        return if (!state.trueWalls[r * COLS + c]) {
            state.copy(dronePos = Vec2(nudgedX, state.dronePos.y))
        } else state
    }

    override fun step(state: SlamState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<SlamState> {
        if (state.isFinished) return EngineStepResult(state)

        val lidarLvl = upgrades[UpgradeType.LONG_RANGE_LIDAR] ?: 0
        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val neuralLvl = upgrades[UpgradeType.NEURAL_COMPUTE_CORE] ?: 0

        val numRays = 24 + neuralLvl * 4
        val maxRange = 5.8f * ProgressRepository.lidarRangeBonus(lidarLvl)
        val logOdds = state.logOddsGrid.toMutableList()
        val rays = ArrayList<LidarRay>(numRays)

        // Cast 24+ LiDAR rays & update log-odds grid
        for (i in 0 until numRays) {
            val angle = state.droneHeadingRad + (i * 2f * PI.toFloat() / numRays)
            val dx = cos(angle)
            val dy = sin(angle)
            var dist = 0.25f
            var hitWall = false
            val visitedFree = HashSet<Int>()

            while (dist <= maxRange) {
                val wx = state.dronePos.x + dx * dist
                val wy = state.dronePos.y + dy * dist
                val c = wx.toInt()
                val r = wy.toInt()
                if (c !in 0 until COLS || r !in 0 until ROWS) {
                    hitWall = true
                    break
                }
                val idx = r * COLS + c
                if (state.trueWalls[idx]) {
                    logOdds[idx] = (logOdds[idx] + 0.72f).coerceIn(-4.5f, 4.5f)
                    hitWall = true
                    break
                } else {
                    visitedFree.add(idx)
                }
                dist += 0.22f
            }
            for (freeIdx in visitedFree) {
                logOdds[freeIdx] = (logOdds[freeIdx] - 0.34f).coerceIn(-4.5f, 4.5f)
            }
            val finalDist = dist.coerceAtMost(maxRange)
            rays.add(
                LidarRay(
                    angleRad = angle,
                    distance = finalDist,
                    maxRange = maxRange,
                    hitPoint = Vec2(state.dronePos.x + dx * finalDist, state.dronePos.y + dy * finalDist),
                    hitLandmark = hitWall
                )
            )
        }

        // Discover beacons when scanned or close
        val updatedBeacons = state.beacons.map { b ->
            if (b.found) b
            else {
                val d = hypot(b.pos.x - state.dronePos.x, b.pos.y - state.dronePos.y)
                b.copy(found = d <= maxRange * 0.62f)
            }
        }
        val foundCount = updatedBeacons.count { it.found }

        // Compute known/explored grid ratio using confidence threshold
        val freeThresholdLogOdds = -kotlin.math.ln((state.confidenceThreshold / (1f - state.confidenceThreshold)).toDouble()).toFloat()
        val occThresholdLogOdds = -freeThresholdLogOdds
        var knownCount = 0
        var interiorTotal = 0
        val frontiers = mutableListOf<GridPos>()

        for (r in 1 until ROWS - 1) {
            for (c in 1 until COLS - 1) {
                interiorTotal++
                val l = logOdds[r * COLS + c]
                val isFree = l <= freeThresholdLogOdds
                val isOcc = l >= occThresholdLogOdds
                if (isFree || isOcc) knownCount++
                if (isFree) {
                    val hasUnknownNeighbor = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dc, dr) ->
                        val nl = logOdds[(r + dr) * COLS + (c + dc)]
                        nl > freeThresholdLogOdds && nl < occThresholdLogOdds
                    }
                    if (hasUnknownNeighbor) frontiers.add(GridPos(c, r))
                }
            }
        }
        val exploredPct = ((knownCount.toFloat() / interiorTotal) * 100f).roundToInt().coerceIn(0, 100)

        // Decide Return-to-Base vs Frontier Exploration
        val allBeaconsFound = foundCount >= updatedBeacons.size
        val shouldReturn = state.returningToBase ||
            state.batteryPct <= state.rtbBatteryThreshold ||
            (allBeaconsFound && exploredPct >= 62)

        val targetPos: Vec2
        val chosenFrontier: GridPos?
        if (shouldReturn) {
            targetPos = state.homeBase
            chosenFrontier = null
        } else {
            // Pick frontier balancing distance and unfound beacons
            chosenFrontier = frontiers.minByOrNull { f ->
                val distToDrone = hypot(f.col + 0.5f - state.dronePos.x, f.row + 0.5f - state.dronePos.y)
                // Prefer unexplored regions away from home slightly if confidence is high
                distToDrone
            }
            targetPos = if (chosenFrontier != null) {
                Vec2(chosenFrontier.col + 0.5f, chosenFrontier.row + 0.5f)
            } else {
                state.homeBase
            }
        }

        // Autonomous steering with simple local wall repulsion
        val toTargetX = targetPos.x - state.dronePos.x
        val toTargetY = targetPos.y - state.dronePos.y
        val distToTarget = hypot(toTargetX, toTargetY).coerceAtLeast(1e-4f)
        var steerX = toTargetX / distToTarget
        var steerY = toTargetY / distToTarget

        // Wall repulsion from close LiDAR rays
        for (ray in rays) {
            if (ray.hitLandmark && ray.distance < 1.15f) {
                val push = (1.15f - ray.distance) * 1.4f
                steerX -= cos(ray.angleRad) * push
                steerY -= sin(ray.angleRad) * push
            }
        }
        val sMag = hypot(steerX, steerY).coerceAtLeast(1e-4f)
        steerX /= sMag
        steerY /= sMag

        val speed = 2.6f * ProgressRepository.servoSpeedMultiplier(servoLvl)
        var nextX = state.dronePos.x + steerX * speed * dt
        var nextY = state.dronePos.y + steerY * speed * dt
        var collided = false

        val checkC = nextX.toInt().coerceIn(0, COLS - 1)
        val checkR = nextY.toInt().coerceIn(0, ROWS - 1)
        if (state.trueWalls[checkR * COLS + checkC]) {
            collided = true
            // Slide along safe axis
            val curC = state.dronePos.x.toInt().coerceIn(0, COLS - 1)
            val curR = state.dronePos.y.toInt().coerceIn(0, ROWS - 1)
            if (!state.trueWalls[curR * COLS + checkC]) {
                nextY = state.dronePos.y
            } else if (!state.trueWalls[checkR * COLS + curC]) {
                nextX = state.dronePos.x
            } else {
                nextX = state.dronePos.x
                nextY = state.dronePos.y
            }
        }

        val nextPos = Vec2(nextX, nextY)
        val nextHeading = atan2(steerY, steerX)
        val nextCollisions = if (collided) state.collisionCount + 1 else state.collisionCount
        val nextBattery = (state.batteryPct - 2.35f * dt).coerceIn(0f, 100f)

        val returnedHome = shouldReturn && hypot(nextPos.x - state.homeBase.x, nextPos.y - state.homeBase.y) < 0.7f
        val outOfBattery = nextBattery <= 0f
        val finished = returnedHome || outOfBattery

        val status = when {
            returnedHome -> "Scout returned to base! Mapped $exploredPct%, found $foundCount/3 beacons"
            outOfBattery -> "Battery depleted before returning to base!"
            shouldReturn -> "RTB triggered (Bat ${nextBattery.toInt()}%) — homing to launch pad"
            else -> "Mapping frontiers ($exploredPct%) • Beacons located: $foundCount/${updatedBeacons.size}"
        }

        val centerIdx = (nextPos.y.toInt().coerceIn(0, ROWS - 1)) * COLS + nextPos.x.toInt().coerceIn(0, COLS - 1)
        val pHere = 1f / (1f + exp(-logOdds[centerIdx]))
        val brain = listOf(
            "Rays=$numRays | ConfThresh=${"%.2f".format(state.confidenceThreshold)} | P(cell)=${"%.2f".format(pHere)}",
            "Explored=$exploredPct% | Frontiers=${frontiers.size} | RTB<=${state.rtbBatteryThreshold.toInt()}%",
            "Beacons=$foundCount/3 | Mode=${if (shouldReturn) "RTB_HOMING" else "FRONTIER_SLAM"}"
        )

        val updated = state.copy(
            logOddsGrid = logOdds,
            dronePos = nextPos,
            droneHeadingRad = nextHeading,
            currentFrontier = chosenFrontier,
            returningToBase = shouldReturn,
            lidarRays = rays,
            beacons = updatedBeacons,
            exploredPct = exploredPct,
            collisionCount = nextCollisions,
            batteryPct = nextBattery,
            elapsedSec = state.elapsedSec + dt,
            statusMessage = status,
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = collided,
            completedThisFrame = finished
        )
    }

    override fun computeScorecard(state: SlamState): RunScorecard {
        val found = state.beacons.count { it.found }
        val returned = hypot(state.dronePos.x - state.homeBase.x, state.dronePos.y - state.homeBase.y) < 1.1f && state.batteryPct > 0f
        val passed = found >= 2 && returned
        val accuracy = ((found / 3f) * 65f + (state.exploredPct * 0.35f)).roundToInt().coerceIn(0, 100)
        val safety = (100 - state.collisionCount * 3 - (if (!returned) 35 else 0)).coerceIn(15, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 80 && found == 3 -> 3
            overall >= 60 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.DISASTER_SCOUT.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Complete building SLAM with all 3 survivor beacons and safe RTB!"
            2 -> "Mission success. Raise confidence or RTB margin for cleaner sweeps."
            1 -> "Returned safely, though some rooms or beacons remained unmapped."
            else -> "Drone failed to return to base before battery ran dry."
        }
        return RunScorecard(
            labType = LabType.DISASTER_SCOUT,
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
