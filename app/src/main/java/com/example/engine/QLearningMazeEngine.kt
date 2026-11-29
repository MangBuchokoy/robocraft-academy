package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.GridPos
import com.example.model.LabType
import com.example.model.QMazeCell
import com.example.model.QLearningMazeState
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import kotlin.math.roundToInt
import kotlin.random.Random

object QLearningMazeEngine : RoboticsLabEngine<QLearningMazeState> {

    private const val COLS = 7
    private const val ROWS = 6
    private val actionDirs = listOf(
        0 to -1, // 0: Up
        1 to 0,  // 1: Right
        0 to 1,  // 2: Down
        -1 to 0  // 3: Left
    )

    override fun createInitialState(upgrades: Map<UpgradeType, Int>): QLearningMazeState {
        val maze = MutableList(COLS * ROWS) { QMazeCell.EMPTY }
        // Walls
        listOf(
            GridPos(1, 4), GridPos(1, 3), GridPos(1, 1),
            GridPos(3, 4), GridPos(3, 2), GridPos(3, 1),
            GridPos(5, 3), GridPos(5, 2)
        ).forEach { maze[it.row * COLS + it.col] = QMazeCell.WALL }

        // Shock traps
        listOf(
            GridPos(2, 5), GridPos(2, 2), GridPos(4, 3), GridPos(4, 0)
        ).forEach { maze[it.row * COLS + it.col] = QMazeCell.SHOCK_TRAP }

        val goal = GridPos(6, 0)
        maze[goal.row * COLS + goal.col] = QMazeCell.CHEESE_GOAL

        return QLearningMazeState(
            cols = COLS,
            rows = ROWS,
            maze = maze,
            qTable = List(COLS * ROWS * 4) { 0f },
            agentCell = GridPos(0, 5),
            startCell = GridPos(0, 5),
            goalCell = goal,
            brainLines = listOf(
                "Q(s,a) ← Q + α[r + γ·max Q(s',a') - Q]",
                "α=0.35  γ=0.90  ε=0.25 | Speed=1x",
                "Ep=1 | Cheese Wins=0 | Shock Traps=0"
            )
        )
    }

    override fun applyControlInput(state: QLearningMazeState, input: LabControlInput): QLearningMazeState = when (input) {
        is LabControlInput.QLearningParams -> state.copy(
            alpha = input.alpha.coerceIn(0.05f, 0.95f),
            gamma = input.gamma.coerceIn(0.50f, 0.99f),
            epsilon = input.epsilon.coerceIn(0.0f, 0.90f)
        )
        is LabControlInput.QLearningToggleSpeed -> state.copy(fastTraining10x = !state.fastTraining10x)
        is LabControlInput.QLearningResetTable -> state.copy(
            qTable = List(COLS * ROWS * 4) { 0f },
            agentCell = state.startCell,
            episodeCount = 1,
            successCount = 0,
            trapHits = 0,
            currentEpisodeSteps = 0,
            statusMessage = "Q-Table reset to 0.0 — agent re-learning policy"
        )
        else -> state
    }

    override fun injectDisturbance(state: QLearningMazeState, lateralG: Float, verticalShakeG: Float): QLearningMazeState = state

    override fun step(state: QLearningMazeState, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<QLearningMazeState> {
        if (state.isFinished) return EngineStepResult(state)

        val neuralLvl = upgrades[UpgradeType.NEURAL_COMPUTE_CORE] ?: 0
        val ticksPerSec = (if (state.fastTraining10x) 42f else 5.5f) * ProgressRepository.neuralComputeMultiplier(neuralLvl)
        var acc = state.stepAccumulator + dt * ticksPerSec
        val stepsToRun = acc.toInt().coerceAtMost(12)
        acc -= stepsToRun

        val q = state.qTable.toMutableList()
        var agent = state.agentCell
        var ep = state.episodeCount
        var successes = state.successCount
        var traps = state.trapHits
        var lastReward = state.lastReward
        var curSteps = state.currentEpisodeSteps
        var bestSteps = state.bestEpisodeSteps
        var hitTrapThisTick = false

        repeat(stepsToRun) {
            val sIdx = (agent.row * COLS + agent.col) * 4

            // Epsilon-greedy action selection
            val action = if (Random.nextFloat() < state.epsilon) {
                Random.nextInt(4)
            } else {
                var bestA = 0
                var bestVal = q[sIdx]
                for (a in 1..3) {
                    if (q[sIdx + a] > bestVal) {
                        bestVal = q[sIdx + a]
                        bestA = a
                    }
                }
                bestA
            }

            val (dc, dr) = actionDirs[action]
            val nc = (agent.col + dc).coerceIn(0, COLS - 1)
            val nr = (agent.row + dr).coerceIn(0, ROWS - 1)
            val targetCellType = state.maze[nr * COLS + nc]
            val nextAgent = if (targetCellType == QMazeCell.WALL) agent else GridPos(nc, nr)

            val reward = when {
                targetCellType == QMazeCell.WALL -> -0.8f
                targetCellType == QMazeCell.SHOCK_TRAP -> -12.0f
                targetCellType == QMazeCell.CHEESE_GOAL -> 25.0f
                else -> -0.25f
            }
            lastReward = reward

            val nsIdx = (nextAgent.row * COLS + nextAgent.col) * 4
            val maxNextQ = if (targetCellType == QMazeCell.CHEESE_GOAL || targetCellType == QMazeCell.SHOCK_TRAP) {
                0f
            } else {
                maxOf(q[nsIdx], q[nsIdx + 1], q[nsIdx + 2], q[nsIdx + 3])
            }

            val oldQ = q[sIdx + action]
            q[sIdx + action] = oldQ + state.alpha * (reward + state.gamma * maxNextQ - oldQ)
            curSteps++

            if (targetCellType == QMazeCell.SHOCK_TRAP) {
                traps++
                hitTrapThisTick = true
                agent = state.startCell
                ep++
                curSteps = 0
            } else if (targetCellType == QMazeCell.CHEESE_GOAL) {
                successes++
                if (curSteps < bestSteps) bestSteps = curSteps
                agent = state.startCell
                ep++
                curSteps = 0
            } else if (curSteps >= 48) {
                agent = state.startCell
                ep++
                curSteps = 0
            } else {
                agent = nextAgent
            }
        }

        val nextBattery = (state.batteryPct - (1.9f * dt)).coerceIn(0f, 100f)
        val finished = successes >= 6 || ep > 26 || nextBattery <= 0f

        val brain = listOf(
            "Q(s,a) ← Q + ${"%.2f".format(state.alpha)}[r(${"%.1f".format(lastReward)}) + ${"%.2f".format(state.gamma)}·maxQ - Q]",
            "ε=${"%.2f".format(state.epsilon)} | Speed=${if (state.fastTraining10x) "10x" else "1x"} | Best Path=$bestSteps steps",
            "Episode=$ep | Cheese Wins=$successes/6 | Traps=$traps"
        )

        val updated = state.copy(
            qTable = q,
            agentCell = agent,
            episodeCount = ep,
            successCount = successes,
            trapHits = traps,
            lastReward = lastReward,
            stepAccumulator = acc,
            bestEpisodeSteps = bestSteps,
            currentEpisodeSteps = curSteps,
            batteryPct = nextBattery,
            elapsedSec = state.elapsedSec + dt,
            statusMessage = when {
                successes >= 6 -> "Policy converged! Micro-Mouse mastered the maze in $ep episodes"
                hitTrapThisTick -> "Shock trap hit! Negative Q-value propagated"
                else -> "Training Ep #$ep • Cheese Wins: $successes/6 • Lower ε once arrows form!"
            },
            brainLines = brain,
            isFinished = finished
        ).let { if (finished) it.copy(scorecard = computeScorecard(it)) else it }

        return EngineStepResult(
            state = updated,
            hapticImpact = hitTrapThisTick,
            completedThisFrame = finished
        )
    }

    override fun computeScorecard(state: QLearningMazeState): RunScorecard {
        val passed = state.successCount >= 4
        val accuracy = ((state.successCount / 6f) * 75f + (if (state.bestEpisodeSteps <= 14) 25f else 10f)).roundToInt().coerceIn(0, 100)
        val safety = (100 - state.trapHits * 5).coerceIn(25, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = (accuracy * 0.45f + safety * 0.35f + battery * 0.20f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 82 -> 3
            overall >= 62 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.MICROMOUSE_QL.baseBoltsReward + stars * 14 else 14
        val msg = when (stars) {
            3 -> "Optimal Q-Policy learned quickly with minimal trap penalties!"
            2 -> "Maze solved. Decay ε after early episodes for faster convergence."
            1 -> "Agent found the cheese, though shock traps slowed training."
            else -> "Training did not converge in time! Try α=0.4, γ=0.9, 10x speed."
        }
        return RunScorecard(
            labType = LabType.MICROMOUSE_QL,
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
