package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.LabType
import com.example.model.RunScorecard
import com.example.model.SumoArenaState
import com.example.model.SumoBot
import com.example.model.SumoFsmState
import com.example.model.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object SumoFsmEngine {

    fun createInitialState(): SumoArenaState = SumoArenaState(
        player = SumoBot(pos = Vec2(-0.34f, 0.05f), vel = Vec2(), headingRad = 0.25f),
        opponent = SumoBot(pos = Vec2(0.34f, -0.05f), vel = Vec2(), headingRad = PI.toFloat() - 0.35f),
        brainLines = listOf(
            "Player FSM State: SEARCH (Spinning 2.6 rad/s)",
            "Transition Guard: ultrasonicDist <= 0.72m -> CHARGE",
            "Safety Guard: distFromCenter >= 0.74m -> EDGE_RETREAT"
        )
    )

    fun setSearchSpinSpeed(state: SumoArenaState, speed: Float): SumoArenaState =
        state.copy(searchSpinSpeed = speed.coerceIn(0.8f, 6.0f))

    fun setChargeTriggerDist(state: SumoArenaState, dist: Float): SumoArenaState =
        state.copy(chargeTriggerDist = dist.coerceIn(0.35f, 1.35f))

    fun setRetreatDuration(state: SumoArenaState, sec: Float): SumoArenaState =
        state.copy(retreatDurationSec = sec.coerceIn(0.20f, 1.20f))

    data class StepResult(
        val state: SumoArenaState,
        val clashThisFrame: Boolean,
        val completedThisFrame: Boolean
    )

    fun step(
        state: SumoArenaState,
        dt: Float,
        lidarUpgradeLevel: Int,
        servoUpgradeLevel: Int
    ): StepResult {
        if (state.isFinished || !state.isRunning) {
            return StepResult(state, clashThisFrame = false, completedThisFrame = false)
        }

        val lidarMult = ProgressRepository.lidarRangeBonus(lidarUpgradeLevel)
        val servoMult = ProgressRepository.servoSpeedMultiplier(servoUpgradeLevel)

        // Player Ultrasonic & Edge Reflectance
        val playerSonarMax = state.chargeTriggerDist * lidarMult
        val playerSonarHit = detectUltrasonic(state.player, state.opponent, playerSonarMax, coneHalfAngleRad = 0.36f)
        val playerEdge = hypot(state.player.pos.x, state.player.pos.y) >= (state.ringRadius - state.player.radius - 0.04f)

        val nextPlayer = stepBotFsm(
            bot = state.player,
            edgeTriggered = playerEdge,
            targetDetected = playerSonarHit != null,
            searchSpin = state.searchSpinSpeed,
            retreatDur = state.retreatDurationSec,
            accelScale = 1.0f * servoMult,
            dt = dt
        )

        // Opponent AI Ultrasonic & Edge Reflectance
        val oppSonarHit = detectUltrasonic(state.opponent, state.player, 0.78f, coneHalfAngleRad = 0.32f)
        val oppEdge = hypot(state.opponent.pos.x, state.opponent.pos.y) >= (state.ringRadius - state.opponent.radius - 0.04f)

        val nextOpp = stepBotFsm(
            bot = state.opponent,
            edgeTriggered = oppEdge,
            targetDetected = oppSonarHit != null,
            searchSpin = 2.4f,
            retreatDur = 0.50f,
            accelScale = 0.94f,
            dt = dt
        )

        // Bot-to-bot collision resolution
        var pPos = nextPlayer.pos
        var pVel = nextPlayer.vel
        var oPos = nextOpp.pos
        var oVel = nextOpp.vel
        var clashed = false
        var nextCollisions = state.collisionCount

        val dx = oPos.x - pPos.x
        val dy = oPos.y - pPos.y
        val dist = hypot(dx, dy)
        val minDist = nextPlayer.radius + nextOpp.radius
        if (dist < minDist && dist > 1e-4f) {
            clashed = true
            nextCollisions++
            val nx = dx / dist
            val ny = dy / dist
            val overlap = minDist - dist
            pPos = Vec2(pPos.x - nx * overlap * 0.5f, pPos.y - ny * overlap * 0.5f)
            oPos = Vec2(oPos.x + nx * overlap * 0.5f, oPos.y + ny * overlap * 0.5f)

            // Momentum transfer along collision normal
            val relVx = pVel.x - oVel.x
            val relVy = pVel.y - oVel.y
            val relNormal = relVx * nx + relVy * ny
            if (relNormal > 0f) {
                val impulse = relNormal * 1.15f
                pVel = Vec2(pVel.x - nx * impulse * 0.85f, pVel.y - ny * impulse * 0.85f)
                oVel = Vec2(oVel.x + nx * impulse * 1.05f, oVel.y + ny * impulse * 1.05f)
            }
        }

        var updatedPlayer = nextPlayer.copy(pos = pPos, vel = pVel)
        var updatedOpp = nextOpp.copy(pos = oPos, vel = oVel)

        // Check ring-out
        val pOut = hypot(updatedPlayer.pos.x, updatedPlayer.pos.y) > state.ringRadius
        val oOut = hypot(updatedOpp.pos.x, updatedOpp.pos.y) > state.ringRadius

        var pScore = state.playerScore
        var oScore = state.opponentScore
        var rounds = state.roundsPlayed
        var statusMsg = when (updatedPlayer.fsmState) {
            SumoFsmState.SEARCH -> "SEARCH: Scanning ring with front ultrasonic cone"
            SumoFsmState.CHARGE -> "CHARGE: Opponent locked at ${"%.2f".format(playerSonarHit ?: 0f)}m — full ram!"
            SumoFsmState.EDGE_RETREAT -> "EDGE_RETREAT: White line detected — reversing!"
        }

        if (oOut || pOut) {
            rounds++
            if (oOut && !pOut) {
                pScore++
                statusMsg = "RING OUT! Player pushed rival out (+1 pt)"
            } else if (pOut && !oOut) {
                oScore++
                statusMsg = "RING OUT! Player crossed boundary (-1 round)"
            } else {
                statusMsg = "Double ring-out! Resetting bots"
            }
            updatedPlayer = SumoBot(pos = Vec2(-0.34f, 0.05f), vel = Vec2(), headingRad = 0.2f)
            updatedOpp = SumoBot(pos = Vec2(0.34f, -0.05f), vel = Vec2(), headingRad = PI.toFloat() - 0.25f)
        }

        val nextTime = (state.matchTimeLeftSec - dt).coerceAtLeast(0f)
        val nextBattery = (state.batteryPct - 2.3f * dt).coerceIn(0f, 100f)
        val finished = pScore >= 2 || oScore >= 2 || nextTime <= 0f || nextBattery <= 0f

        val brain = listOf(
            "Active State: ${updatedPlayer.fsmState.label}  (t=${"%.2f".format(updatedPlayer.stateTimerSec)}s)",
            "Sonar=${playerSonarHit?.let { "${"%.2f".format(it)}m" } ?: "NONE"} (Trigger<=${"%.2f".format(playerSonarMax)}m) | Edge=$playerEdge",
            "Spin=${"%.1f".format(state.searchSpinSpeed)} rad/s | Retreat=${"%.2f".format(state.retreatDurationSec)}s | Score $pScore-$oScore"
        )

        val nextState = state.copy(
            player = updatedPlayer,
            opponent = updatedOpp,
            playerUltrasonicDist = playerSonarHit,
            playerEdgeTriggered = playerEdge,
            matchTimeLeftSec = nextTime,
            playerScore = pScore,
            opponentScore = oScore,
            roundsPlayed = rounds,
            collisionCount = nextCollisions,
            clashFlash = if (clashed) 1f else (state.clashFlash - 4f * dt).coerceAtLeast(0f),
            batteryPct = nextBattery,
            statusMessage = statusMsg,
            brainLines = brain,
            isFinished = finished
        ).let {
            if (finished) it.copy(scorecard = evaluateScorecard(it)) else it
        }

        return StepResult(
            state = nextState,
            clashThisFrame = clashed,
            completedThisFrame = finished
        )
    }

    private fun stepBotFsm(
        bot: SumoBot,
        edgeTriggered: Boolean,
        targetDetected: Boolean,
        searchSpin: Float,
        retreatDur: Float,
        accelScale: Float,
        dt: Float
    ): SumoBot {
        var nextFsm = bot.fsmState
        var nextTimer = bot.stateTimerSec + dt

        when (bot.fsmState) {
            SumoFsmState.EDGE_RETREAT -> {
                if (nextTimer >= retreatDur) {
                    nextFsm = SumoFsmState.SEARCH
                    nextTimer = 0f
                }
            }
            SumoFsmState.SEARCH -> {
                if (edgeTriggered) {
                    nextFsm = SumoFsmState.EDGE_RETREAT
                    nextTimer = 0f
                } else if (targetDetected) {
                    nextFsm = SumoFsmState.CHARGE
                    nextTimer = 0f
                }
            }
            SumoFsmState.CHARGE -> {
                if (edgeTriggered) {
                    nextFsm = SumoFsmState.EDGE_RETREAT
                    nextTimer = 0f
                } else if (!targetDetected && nextTimer > 0.22f) {
                    nextFsm = SumoFsmState.SEARCH
                    nextTimer = 0f
                }
            }
        }

        var heading = bot.headingRad
        var vx = bot.vel.x
        var vy = bot.vel.y

        when (nextFsm) {
            SumoFsmState.SEARCH -> {
                heading = wrapAngle(heading + searchSpin * dt)
                val thrust = 0.38f * accelScale
                vx += cos(heading) * thrust * dt
                vy += sin(heading) * thrust * dt
            }
            SumoFsmState.CHARGE -> {
                val thrust = 1.65f * accelScale
                vx += cos(heading) * thrust * dt
                vy += sin(heading) * thrust * dt
            }
            SumoFsmState.EDGE_RETREAT -> {
                // Steer back toward center (0, 0) while reversing
                val toCenterAngle = atan2(-bot.pos.y, -bot.pos.x)
                val diff = wrapAngle(toCenterAngle - heading)
                heading = wrapAngle(heading + diff.coerceIn(-4.2f * dt, 4.2f * dt))
                val retreatThrust = 1.35f * accelScale
                vx += cos(toCenterAngle) * retreatThrust * dt
                vy += sin(toCenterAngle) * retreatThrust * dt
            }
        }

        // Arena floor friction damping
        val damping = (1f - 2.6f * dt).coerceIn(0.6f, 0.99f)
        vx *= damping
        vy *= damping

        val pos = Vec2(bot.pos.x + vx * dt, bot.pos.y + vy * dt)
        return bot.copy(
            pos = pos,
            vel = Vec2(vx, vy),
            headingRad = heading,
            fsmState = nextFsm,
            stateTimerSec = nextTimer
        )
    }

    private fun detectUltrasonic(
        viewer: SumoBot,
        target: SumoBot,
        maxDist: Float,
        coneHalfAngleRad: Float
    ): Float? {
        val dx = target.pos.x - viewer.pos.x
        val dy = target.pos.y - viewer.pos.y
        val dist = hypot(dx, dy)
        if (dist > maxDist) return null
        val angleToTarget = atan2(dy, dx)
        val relAngle = abs(wrapAngle(angleToTarget - viewer.headingRad))
        return if (relAngle <= coneHalfAngleRad) dist else null
    }

    private fun evaluateScorecard(state: SumoArenaState): RunScorecard {
        val passed = state.playerScore > state.opponentScore ||
            (state.playerScore == state.opponentScore && hypot(state.player.pos.x, state.player.pos.y) < hypot(state.opponent.pos.x, state.opponent.pos.y))
        val accuracy = when {
            state.playerScore >= 2 -> 96
            state.playerScore > state.opponentScore -> 82
            state.playerScore == state.opponentScore -> 66
            else -> 38
        }
        val safety = (100 - state.opponentScore * 28).coerceIn(25, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = ((accuracy * 0.45f) + (safety * 0.35f) + (battery * 0.20f)).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 -> 3
            overall >= 62 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.SUMO_ARENA.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Dominant Dohyo FSM! Fast target lock and crisp edge retreat."
            2 -> "Arena victory! Fine-tune spin speed & trigger range for quicker knockouts."
            1 -> "Close bout! Increase edge retreat hysteresis to avoid boundary slips."
            else -> "Out-pushed by rival FSM! Boost charge trigger or edge retreat duration."
        }
        return RunScorecard(
            labType = LabType.SUMO_ARENA,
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

    private fun wrapAngle(a: Float): Float {
        var ang = a
        while (ang > PI) ang -= (2.0 * PI).toFloat()
        while (ang < -PI) ang += (2.0 * PI).toFloat()
        return ang
    }
}
