package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.ChipItem
import com.example.model.LabType
import com.example.model.RectObstacle
import com.example.model.RoboArmState
import com.example.model.RunScorecard
import com.example.model.TargetBin
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class IkSolution(
    val theta1Rad: Float,
    val theta2Rad: Float,
    val nearSingularity: Boolean,
    val reachRatio: Float
)

object KinematicsEngine {

    private const val L1 = 0.56f
    private const val L2 = 0.48f

    fun createInitialState(): RoboArmState {
        val initialChips = listOf(
            ChipItem(id = 1, x = -0.82f, y = 0.08f),
            ChipItem(id = 2, x = -0.54f, y = 0.08f),
            ChipItem(id = 3, x = -0.26f, y = 0.08f)
        )
        val initialBins = listOf(
            TargetBin(id = 1, x = 0.46f, y = 0.06f, width = 0.18f),
            TargetBin(id = 2, x = 0.74f, y = 0.06f, width = 0.18f)
        )
        // Coordinate space: +y is UP. Base is at (0, 0).
        // Obstacle beam hangs in upper center workspace (top=0.88, bottom=0.52).
        val obstacles = listOf(
            RectObstacle(left = -0.14f, top = 0.90f, right = 0.22f, bottom = 0.54f, label = "GANTRY BEAM")
        )
        val startTargetX = -0.35f
        val startTargetY = 0.34f
        val ik = solveIk(startTargetX, startTargetY, elbowUp = true)
        val (elbow, ee) = forwardKinematics(ik.theta1Rad, ik.theta2Rad)
        return RoboArmState(
            link1Length = L1,
            link2Length = L2,
            theta1Rad = ik.theta1Rad,
            theta2Rad = ik.theta2Rad,
            targetTheta1Rad = ik.theta1Rad,
            targetTheta2Rad = ik.theta2Rad,
            targetX = startTargetX,
            targetY = startTargetY,
            elbowX = elbow.x,
            elbowY = elbow.y,
            endEffectorX = ee.x,
            endEffectorY = ee.y,
            elbowUp = true,
            nearSingularity = ik.nearSingularity,
            reachRatio = ik.reachRatio,
            chips = initialChips,
            bins = initialBins,
            obstacles = obstacles,
            brainLines = buildBrainLines(ik.theta1Rad, ik.theta2Rad, startTargetX, startTargetY, true, ik.nearSingularity, false)
        )
    }

    fun solveIk(
        rawX: Float,
        rawY: Float,
        elbowUp: Boolean,
        l1: Float = L1,
        l2: Float = L2
    ): IkSolution {
        val clampedY = rawY.coerceAtLeast(-0.04f)
        val dist = hypot(rawX, clampedY)
        val maxReach = l1 + l2
        val minReach = abs(l1 - l2) + 0.03f
        val safeMax = maxReach - 0.01f
        val reachRatio = (dist / maxReach).coerceIn(0f, 1.35f)
        val nearSingularity = reachRatio >= 0.92f || dist <= minReach + 0.04f

        val clampedDist = dist.coerceIn(minReach, safeMax)
        val scale = if (dist > 1e-5f) clampedDist / dist else 1f
        val x = rawX * scale
        val y = clampedY * scale

        val cosTheta2 = ((x * x + y * y - l1 * l1 - l2 * l2) / (2f * l1 * l2)).coerceIn(-1f, 1f)
        val absTheta2 = acos(cosTheta2)
        val theta2 = if (elbowUp) -absTheta2 else absTheta2
        val k1 = l1 + l2 * cos(theta2)
        val k2 = l2 * sin(theta2)
        val theta1 = atan2(y, x) - atan2(k2, k1)

        return IkSolution(
            theta1Rad = theta1,
            theta2Rad = theta2,
            nearSingularity = nearSingularity,
            reachRatio = reachRatio
        )
    }

    fun forwardKinematics(theta1Rad: Float, theta2Rad: Float, l1: Float = L1, l2: Float = L2): Pair<Vec2, Vec2> {
        val elbow = Vec2(l1 * cos(theta1Rad), l1 * sin(theta1Rad))
        val ee = Vec2(
            elbow.x + l2 * cos(theta1Rad + theta2Rad),
            elbow.y + l2 * sin(theta1Rad + theta2Rad)
        )
        return elbow to ee
    }

    fun setTargetPoint(state: RoboArmState, x: Float, y: Float): RoboArmState {
        if (state.isFinished) return state
        val clampedX = x.coerceIn(-0.96f, 0.96f)
        val clampedY = y.coerceIn(0.02f, 0.96f)
        val ik = solveIk(clampedX, clampedY, state.elbowUp, state.link1Length, state.link2Length)
        return state.copy(
            manualJointMode = false,
            targetX = clampedX,
            targetY = clampedY,
            targetTheta1Rad = ik.theta1Rad,
            targetTheta2Rad = ik.theta2Rad,
            nearSingularity = ik.nearSingularity,
            reachRatio = ik.reachRatio,
            statusMessage = if (ik.nearSingularity) {
                "Singularity zone! Arm near full extension/retraction"
            } else {
                "Moving end-effector to (${"%.2f".format(clampedX)}, ${"%.2f".format(clampedY)})"
            }
        )
    }

    fun setManualAngles(state: RoboArmState, theta1Deg: Float, theta2Deg: Float): RoboArmState {
        if (state.isFinished) return state
        val t1 = Math.toRadians(theta1Deg.toDouble()).toFloat()
        val t2 = Math.toRadians(theta2Deg.toDouble()).toFloat()
        val (_, ee) = forwardKinematics(t1, t2, state.link1Length, state.link2Length)
        val dist = hypot(ee.x, ee.y)
        val reachRatio = dist / (state.link1Length + state.link2Length)
        return state.copy(
            manualJointMode = true,
            targetTheta1Rad = t1,
            targetTheta2Rad = t2,
            targetX = ee.x,
            targetY = ee.y,
            nearSingularity = reachRatio >= 0.92f || abs(sin(t2)) < 0.16f,
            reachRatio = reachRatio
        )
    }

    fun toggleElbowConfig(state: RoboArmState): RoboArmState {
        if (state.isFinished) return state
        val nextElbowUp = !state.elbowUp
        val ik = solveIk(state.targetX, state.targetY, nextElbowUp, state.link1Length, state.link2Length)
        return state.copy(
            elbowUp = nextElbowUp,
            manualJointMode = false,
            targetTheta1Rad = ik.theta1Rad,
            targetTheta2Rad = ik.theta2Rad,
            nearSingularity = ik.nearSingularity,
            reachRatio = ik.reachRatio,
            statusMessage = if (nextElbowUp) "Switched IK branch: ELBOW-UP" else "Switched IK branch: ELBOW-DOWN"
        )
    }

    fun toggleGripper(state: RoboArmState): RoboArmState {
        if (state.isFinished) return state
        val closing = !state.gripperClosed
        if (closing) {
            // Try grabbing nearest unpicked chip
            val candidate = state.chips
                .filter { !it.placed && !it.picked }
                .minByOrNull { hypot(it.x - state.endEffectorX, it.y - state.endEffectorY) }
            val grabbed = if (candidate != null && hypot(candidate.x - state.endEffectorX, candidate.y - state.endEffectorY) <= 0.15f) {
                candidate
            } else null

            val updatedChips = if (grabbed != null) {
                state.chips.map { if (it.id == grabbed.id) it.copy(picked = true) else it }
            } else state.chips

            return state.copy(
                gripperClosed = true,
                heldChipId = grabbed?.id,
                chips = updatedChips,
                statusMessage = if (grabbed != null) {
                    "Chip #${grabbed.id} clamped! Guide over a green bin & release"
                } else {
                    "Gripper closed (no chip within clamp radius)"
                }
            )
        } else {
            // Releasing gripper
            val heldId = state.heldChipId ?: return state.copy(
                gripperClosed = false,
                statusMessage = "Gripper opened"
            )
            val targetBin = state.bins.firstOrNull { bin ->
                abs(state.endEffectorX - bin.x) <= bin.width * 0.65f &&
                    state.endEffectorY in -0.02f..0.24f
            }
            if (targetBin != null) {
                val updatedChips = state.chips.map {
                    if (it.id == heldId) it.copy(picked = false, placed = true, x = targetBin.x, y = targetBin.y + 0.03f)
                    else it
                }
                val updatedBins = state.bins.map {
                    if (it.id == targetBin.id) it.copy(filledCount = it.filledCount + 1) else it
                }
                val placedCount = updatedChips.count { it.placed }
                val finished = placedCount >= state.chipsTarget
                val nextState = state.copy(
                    gripperClosed = false,
                    heldChipId = null,
                    chips = updatedChips,
                    bins = updatedBins,
                    chipsPlaced = placedCount,
                    statusMessage = if (finished) "All chips assembled!" else "Chip #$heldId docked in Bin ${targetBin.id} ($placedCount/${state.chipsTarget})",
                    isFinished = finished
                )
                return if (finished) nextState.copy(scorecard = evaluateScorecard(nextState)) else nextState
            } else {
                // Dropped onto conveyor or floor -> reset chip onto conveyor start
                val updatedChips = state.chips.map {
                    if (it.id == heldId) it.copy(picked = false, x = -0.85f, y = 0.08f) else it
                }
                return state.copy(
                    gripperClosed = false,
                    heldChipId = null,
                    chips = updatedChips,
                    statusMessage = "Missed bin! Chip #${heldId} returned to conveyor"
                )
            }
        }
    }

    data class StepResult(
        val state: RoboArmState,
        val collidedThisFrame: Boolean,
        val completedThisFrame: Boolean
    )

    fun step(state: RoboArmState, dt: Float, servoUpgradeLevel: Int): StepResult {
        if (state.isFinished) return StepResult(state, collidedThisFrame = false, completedThisFrame = false)

        val servoMult = ProgressRepository.servoSpeedMultiplier(servoUpgradeLevel)
        val maxStepRad = (2.75f * servoMult) * dt

        val d1 = wrapAngle(state.targetTheta1Rad - state.theta1Rad)
        val d2 = wrapAngle(state.targetTheta2Rad - state.theta2Rad)
        val nextTheta1 = state.theta1Rad + d1.coerceIn(-maxStepRad, maxStepRad)
        val nextTheta2 = state.theta2Rad + d2.coerceIn(-maxStepRad, maxStepRad)

        val (elbow, ee) = forwardKinematics(nextTheta1, nextTheta2, state.link1Length, state.link2Length)

        // Move conveyor chips slowly rightwards between -0.90f and -0.10f
        val conveyorSpeed = 0.085f
        val nextChips = state.chips.map { chip ->
            when {
                chip.placed -> chip
                chip.id == state.heldChipId -> chip.copy(x = ee.x, y = ee.y - 0.03f)
                else -> {
                    var nx = chip.x + conveyorSpeed * dt
                    if (nx > -0.10f) nx = -0.90f
                    chip.copy(x = nx, y = 0.08f)
                }
            }
        }

        // Check beam collision on upper-arm or forearm
        val origin = Vec2(0f, 0f)
        val collided = state.obstacles.any { obs ->
            segmentIntersectsRect(origin, elbow, obs) || segmentIntersectsRect(elbow, ee, obs)
        }

        val motionDrain = (abs(d1).coerceAtMost(maxStepRad) + abs(d2).coerceAtMost(maxStepRad)) * 2.1f
        val collisionPenalty = if (collided) 5.5f * dt else 0f
        val nextBattery = (state.batteryPct - motionDrain - collisionPenalty - 0.35f * dt).coerceIn(0f, 100f)

        val nextCollisions = if (collided) state.collisionCount + 1 else state.collisionCount
        val nextSingularityFrames = if (state.nearSingularity) state.singularityFrames + 1 else state.singularityFrames
        val nextElapsed = state.elapsedSec + dt

        val outOfBattery = nextBattery <= 0f
        val nextStatus = when {
            outOfBattery -> "Battery depleted before assembly finished"
            collided -> "COLLISION with gantry beam! Toggle Elbow-Up/Down to clear"
            else -> state.statusMessage
        }

        val brain = buildBrainLines(
            nextTheta1,
            nextTheta2,
            state.targetX,
            state.targetY,
            state.elbowUp,
            state.nearSingularity,
            collided
        )

        var updated = state.copy(
            theta1Rad = nextTheta1,
            theta2Rad = nextTheta2,
            elbowX = elbow.x,
            elbowY = elbow.y,
            endEffectorX = ee.x,
            endEffectorY = ee.y,
            chips = nextChips,
            collisionCount = nextCollisions,
            singularityFrames = nextSingularityFrames,
            batteryPct = nextBattery,
            elapsedSec = nextElapsed,
            statusMessage = nextStatus,
            brainLines = brain,
            isFinished = outOfBattery
        )

        if (outOfBattery) {
            updated = updated.copy(scorecard = evaluateScorecard(updated))
        }

        return StepResult(
            state = updated,
            collidedThisFrame = collided,
            completedThisFrame = updated.isFinished
        )
    }

    private fun evaluateScorecard(state: RoboArmState): RunScorecard {
        val passed = state.chipsPlaced >= state.chipsTarget
        val accuracy = ((state.chipsPlaced.toFloat() / state.chipsTarget) * 100f).roundToInt().coerceIn(0, 100)
        val safetyPenalty = (state.collisionCount * 1.4f + state.singularityFrames * 0.2f).roundToInt()
        val safety = (100 - safetyPenalty).coerceIn(15, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = ((accuracy * 0.45f) + (safety * 0.35f) + (battery * 0.20f)).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 85 -> 3
            overall >= 65 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.ROBO_ARM.baseBoltsReward + stars * 12 else 10
        val msg = when (stars) {
            3 -> "Surgical 2-link precision with zero beam strikes!"
            2 -> "Chips assembled. Watch elbow clearance & singularity margins."
            1 -> "Assembly complete, though collisions or battery drain reduced score."
            else -> "Battery ran dry! Use Elbow-Up/Down to take shorter joint paths."
        }
        return RunScorecard(
            labType = LabType.ROBO_ARM,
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
        theta1: Float,
        theta2: Float,
        tx: Float,
        ty: Float,
        elbowUp: Boolean,
        singularity: Boolean,
        collided: Boolean
    ): List<String> {
        val d1 = Math.toDegrees(theta1.toDouble())
        val d2 = Math.toDegrees(theta2.toDouble())
        val r = hypot(tx, ty)
        val branch = if (elbowUp) "ELBOW_UP (-acos)" else "ELBOW_DOWN (+acos)"
        return listOf(
            "IK Target: (${"%.2f".format(tx)}, ${"%.2f".format(ty)})  |r|=${"%.2f".format(r)} / ${"%.2f".format(L1 + L2)}",
            "Branch: $branch  |  θ₁=${"%.1f".format(d1)}°  θ₂=${"%.1f".format(d2)}°",
            "Det(J)=L₁L₂sin(θ₂)=${"%.3f".format(L1 * L2 * sin(theta2))}  ${if (singularity) "[SINGULARITY!]" else "[OK]"}",
            if (collided) "WARNING: Link-Obstacle intersection detected" else "Clearance: Nominal"
        )
    }

    private fun wrapAngle(a: Float): Float {
        var angle = a
        while (angle > PI) angle -= (2.0 * PI).toFloat()
        while (angle < -PI) angle += (2.0 * PI).toFloat()
        return angle
    }

    private fun segmentIntersectsRect(p0: Vec2, p1: Vec2, rect: RectObstacle): Boolean {
        val samples = 10
        for (i in 1..samples) {
            val t = i / samples.toFloat()
            val x = p0.x + (p1.x - p0.x) * t
            val y = p0.y + (p1.y - p0.y) * t
            if (x in rect.left..rect.right && y in rect.bottom..rect.top) {
                return true
            }
        }
        return false
    }
}
