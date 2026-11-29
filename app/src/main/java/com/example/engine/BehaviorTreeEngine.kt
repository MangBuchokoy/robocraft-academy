package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.BehaviorTreeState
import com.example.model.LabType
import com.example.model.MedBotMode
import com.example.model.MedBotUnit
import com.example.model.MedTask
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import com.example.model.Vec2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

object BehaviorTreeEngine : RoboticsLabEngine<BehaviorTreeState> {

    private val wardStations = listOf(
        Vec2(0.18f, 0.22f),
        Vec2(0.50f, 0.20f),
        Vec2(0.84f, 0.24f),
        Vec2(0.82f, 0.78f),
        Vec2(0.48f, 0.78f)
    )

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): BehaviorTreeState {
        val bots = listOf(
            MedBotUnit(1, Vec2(0.22f, 0.50f), battery = 90f),
            MedBotUnit(2, Vec2(0.52f, 0.50f), battery = 78f),
            MedBotUnit(3, Vec2(0.80f, 0.50f), battery = 62f)
        )
        val initialTasks = listOf(
            MedTask(1, wardStations[0], wardStations[2], isCodeBlue = false, timeRemainingSec = 18f),
            MedTask(2, wardStations[4], wardStations[1], isCodeBlue = true, timeRemainingSec = 13f)
        )
        return BehaviorTreeState(
            bots = bots,
            tasks = initialTasks,
            nextTaskId = 3,
            brainLines = listOf(
                "BT Root: Selector[ChargeSeq | CodeBlueSeq | RoutineSeq | Idle]",
                "Bid = (Priority - dist * 1.20) | LowBat <= 26%",
                "Delivered: CodeBlue=0 Routine=0 | Expired=0"
            )
        )
    }

    override fun applyControlInput(state: BehaviorTreeState, input: LabControlInput): BehaviorTreeState = when (input) {
        is LabControlInput.BehaviorTreeParams -> state.copy(
            emergencyPriorityWeight = input.emergencyWeight.coerceIn(1.0f, 5.0f),
            lowBatteryThreshold = input.lowBatThreshold.coerceIn(10f, 45f),
            distanceBidPenalty = input.distPenalty.coerceIn(0.2f, 3.0f)
        )
        else -> state
    }

    override fun injectDisturbance(state: BehaviorTreeState, lateralG: Float, verticalShakeG: Float): BehaviorTreeState {
        if (state.isFinished) return state
        // Heavy shake spawns an immediate extra Code Blue!
        return if (kotlin.math.abs(verticalShakeG) > 3.5f && state.tasks.count { !it.completed && !it.expired } < 5) {
            val t = spawnTask(state.nextTaskId, forceCodeBlue = true)
            state.copy(tasks = state.tasks + t, nextTaskId = state.nextTaskId + 1)
        } else state
    }

    override fun step(state: BehaviorTreeState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<BehaviorTreeState> {
        if (state.isFinished) return EngineStepResult(state)

        val servoLvl = upgrades[UpgradeType.HIGH_TORQUE_SERVOS] ?: 0
        val neuralLvl = upgrades[UpgradeType.NEURAL_COMPUTE_CORE] ?: 0
        val botSpeed = 0.25f * ProgressRepository.servoSpeedMultiplier(servoLvl)

        var spawnTimer = state.spawnTimerSec + dt
        var nextTaskId = state.nextTaskId
        val taskList = state.tasks.map { t ->
            if (t.completed || t.expired) t
            else {
                val rem = t.timeRemainingSec - dt
                if (rem <= 0f) t.copy(timeRemainingSec = 0f, expired = true) else t.copy(timeRemainingSec = rem)
            }
        }.toMutableList()

        if (spawnTimer >= 4.2f && taskList.count { !it.completed && !it.expired } < 4) {
            spawnTimer = 0f
            taskList.add(spawnTask(nextTaskId, forceCodeBlue = (nextTaskId % 2 == 0)))
            nextTaskId++
        }

        var codeBlueDel = state.codeBlueDelivered
        var routineDel = state.routineDelivered
        var expiredNow = taskList.count { it.expired }

        // Behavior Tree Tick + Market-Based Task Bidding
        val bots = state.bots.toMutableList()
        var activeNodeSummary = "Selector(Root) -> PatrolIdle"

        for (i in bots.indices) {
            var bot = bots[i]

            // 1) CHARGE SEQUENCE: If battery <= threshold and not carrying Code Blue
            val carryingCodeBlue = bot.carryingPayload && taskList.any { it.id == bot.assignedTaskId && it.isCodeBlue }
            if (bot.battery <= state.lowBatteryThreshold && !carryingCodeBlue) {
                // Release non-emergency task if held
                if (bot.assignedTaskId != null) {
                    val tIdx = taskList.indexOfFirst { it.id == bot.assignedTaskId }
                    if (tIdx >= 0 && !taskList[tIdx].pickedUp) {
                        taskList[tIdx] = taskList[tIdx].copy(assignedBotId = null)
                    }
                }
                bot = bot.copy(mode = MedBotMode.CHARGE_SEQUENCE, assignedTaskId = null, carryingPayload = false)
                activeNodeSummary = "Bot#${bot.id}: ChargeSeq [RUNNING]"
            } else if (bot.mode == MedBotMode.CHARGE_SEQUENCE && bot.battery < 85f) {
                activeNodeSummary = "Bot#${bot.id}: ChargeSeq [CHARGING]"
            } else {
                // 2) EMERGENCY / ROUTINE BIDDING SELECTOR
                val currentTask = taskList.firstOrNull { it.id == bot.assignedTaskId && !it.completed && !it.expired }
                if (currentTask == null) {
                    // Bid on highest utility unassigned task
                    val candidates = taskList.filter { !it.completed && !it.expired && it.assignedBotId == null }
                    val bestTask = candidates.maxByOrNull { t ->
                        val base = if (t.isCodeBlue) state.emergencyPriorityWeight * 3.0f else 3.2f
                        val dist = hypot(t.pickup.x - bot.pos.x, t.pickup.y - bot.pos.y)
                        val computeBonus = ProgressRepository.neuralComputeMultiplier(neuralLvl) * 0.1f
                        base - dist * state.distanceBidPenalty + computeBonus
                    }
                    if (bestTask != null) {
                        val tIdx = taskList.indexOfFirst { it.id == bestTask.id }
                        taskList[tIdx] = bestTask.copy(assignedBotId = bot.id)
                        bot = bot.copy(
                            assignedTaskId = bestTask.id,
                            carryingPayload = false,
                            mode = if (bestTask.isCodeBlue) MedBotMode.EMERGENCY_SEQUENCE else MedBotMode.ROUTINE_SEQUENCE
                        )
                    } else {
                        bot = bot.copy(mode = MedBotMode.PATROL_IDLE, assignedTaskId = null, carryingPayload = false)
                    }
                } else {
                    // Preempt routine task if Code Blue appears and payload isn't picked up yet!
                    if (!currentTask.isCodeBlue && !currentTask.pickedUp) {
                        val urgentBlue = taskList.firstOrNull { it.isCodeBlue && !it.completed && !it.expired && it.assignedBotId == null }
                        if (urgentBlue != null && state.emergencyPriorityWeight >= 2.0f) {
                            val oldIdx = taskList.indexOfFirst { it.id == currentTask.id }
                            if (oldIdx >= 0) taskList[oldIdx] = currentTask.copy(assignedBotId = null)
                            val blueIdx = taskList.indexOfFirst { it.id == urgentBlue.id }
                            taskList[blueIdx] = urgentBlue.copy(assignedBotId = bot.id)
                            bot = bot.copy(assignedTaskId = urgentBlue.id, mode = MedBotMode.EMERGENCY_SEQUENCE)
                        }
                    }
                }
            }

            // Execute active bot movement
            val targetPos: Vec2 = when (bot.mode) {
                MedBotMode.CHARGE_SEQUENCE -> state.chargerPos
                MedBotMode.EMERGENCY_SEQUENCE, MedBotMode.ROUTINE_SEQUENCE -> {
                    val t = taskList.firstOrNull { it.id == bot.assignedTaskId }
                    if (t == null) bot.pos else if (!t.pickedUp) t.pickup else t.dropoff
                }
                MedBotMode.PATROL_IDLE -> Vec2(0.32f + i * 0.18f, 0.52f)
            }

            val dx = targetPos.x - bot.pos.x
            val dy = targetPos.y - bot.pos.y
            val dist = hypot(dx, dy)
            val stepD = botSpeed * dt
            val nextPos = if (dist <= stepD || dist < 1e-4f) targetPos else Vec2(bot.pos.x + (dx / dist) * stepD, bot.pos.y + (dy / dist) * stepD)

            var nextBat = bot.battery
            if (bot.mode == MedBotMode.CHARGE_SEQUENCE && hypot(nextPos.x - state.chargerPos.x, nextPos.y - state.chargerPos.y) < 0.05f) {
                nextBat = (nextBat + 32f * dt).coerceAtMost(100f)
                if (nextBat >= 88f) bot = bot.copy(mode = MedBotMode.PATROL_IDLE)
            } else {
                nextBat = (nextBat - 3.1f * dt).coerceAtLeast(0f)
            }

            // Check pickup/dropoff arrival
            val tIdx = taskList.indexOfFirst { it.id == bot.assignedTaskId }
            if (tIdx >= 0) {
                val t = taskList[tIdx]
                if (!t.pickedUp && hypot(nextPos.x - t.pickup.x, nextPos.y - t.pickup.y) < 0.045f) {
                    taskList[tIdx] = t.copy(pickedUp = true)
                    bot = bot.copy(carryingPayload = true)
                } else if (t.pickedUp && hypot(nextPos.x - t.dropoff.x, nextPos.y - t.dropoff.y) < 0.045f) {
                    taskList[tIdx] = t.copy(completed = true)
                    if (t.isCodeBlue) codeBlueDel++ else routineDel++
                    bot = bot.copy(assignedTaskId = null, carryingPayload = false, mode = MedBotMode.PATROL_IDLE)
                }
                if (t.isCodeBlue) activeNodeSummary = "Bot#${bot.id}: CodeBlueSeq [RUNNING]"
            }

            bots[i] = bot.copy(pos = nextPos, battery = nextBat)
        }

        val nextElapsed = state.elapsedSec + dt
        val avgFleetBat = bots.map { it.battery }.average().toFloat()
        val finished = nextElapsed >= state.matchDurationSec

        val brain = listOf(
            "Active BT: $activeNodeSummary",
            "Urgency=${"%.1f".format(state.emergencyPriorityWeight)}x | LowBat=${state.lowBatteryThreshold.toInt()}% | DistPen=${"%.1f".format(state.distanceBidPenalty)}",
            "CodeBlue=$codeBlueDel | Routine=$routineDel | Expired=$expiredNow"
        )

        val updated = state.copy(
            bots = bots,
            tasks = taskList.filter { !it.completed && !it.expired }.takeLast(6),
            codeBlueDelivered = codeBlueDel,
            routineDelivered = routineDel,
            expiredCount = expiredNow,
            spawnTimerSec = spawnTimer,
            nextTaskId = nextTaskId,
            activeTreeNode = activeNodeSummary,
            batteryPct = avgFleetBat,
            elapsedSec = nextElapsed,
            statusMessage = "Code Blue: $codeBlueDel | Routine: $routineDel | ${(state.matchDurationSec - nextElapsed).coerceAtLeast(0f).toInt()}s left",
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = false,
            completedThisFrame = finished
        )
    }

    private fun spawnTask(id: Int, forceCodeBlue: Boolean): MedTask {
        val p = wardStations[Random.nextInt(wardStations.size)]
        var d = wardStations[Random.nextInt(wardStations.size)]
        if (d == p) d = wardStations[(wardStations.indexOf(p) + 2) % wardStations.size]
        return MedTask(
            id = id,
            pickup = p,
            dropoff = d,
            isCodeBlue = forceCodeBlue,
            timeRemainingSec = if (forceCodeBlue) 12.5f else 18f
        )
    }

    override fun computeScorecard(state: BehaviorTreeState): RunScorecard {
        val totalDel = state.codeBlueDelivered + state.routineDelivered
        val passed = totalDel >= 3 && state.codeBlueDelivered >= 1
        val accuracy = ((state.codeBlueDelivered * 24 + state.routineDelivered * 14) - state.expiredCount * 10).coerceIn(20, 100)
        val safety = (100 - state.expiredCount * 16).coerceIn(20, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 -> 3
            overall >= 60 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.MEDBOT_DISPATCH.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Zero Code Blue timeouts — crisp Behavior Tree preemption!"
            2 -> "Hospital fleet delivered well. Boost Emergency Weight for faster triage."
            1 -> "Deliveries made, though battery or distance bidding caused delays."
            else -> "Too many expired hospital requests! Lower Low-Bat threshold or boost Urgency."
        }
        return RunScorecard(
            labType = LabType.MEDBOT_DISPATCH,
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
