package com.example.engine

import com.example.data.ProgressRepository
import com.example.model.DynamicForklift
import com.example.model.GridCellType
import com.example.model.GridPos
import com.example.model.LabType
import com.example.model.PlannerPhase
import com.example.model.RunScorecard
import com.example.model.Vec2
import com.example.model.WarehouseSwarmState
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class AStarResult(
    val path: List<GridPos>,
    val exploredOrder: List<GridPos>,
    val frontierNodes: Set<GridPos>,
    val openCount: Int,
    val closedCount: Int,
    val totalCost: Float
)

object PathPlannerEngine {

    private const val COLS = 14
    private const val ROWS = 10

    fun createInitialState(): WarehouseSwarmState {
        val grid = MutableList(COLS * ROWS) { GridCellType.EMPTY }

        fun setShelf(c: Int, r: Int) {
            if (c in 0 until COLS && r in 0 until ROWS) grid[r * COLS + c] = GridCellType.SHELF
        }

        // Warehouse rack layout creating real greedy vs optimal trade-offs
        for (r in 2..7) setShelf(4, r)
        for (c in 5..8) setShelf(c, 2)
        for (r in 4..8) setShelf(9, r)
        setShelf(6, 5)
        setShelf(7, 5)
        setShelf(11, 4)
        setShelf(11, 5)

        // Charging pad in middle aisle
        grid[3 * COLS + 7] = GridCellType.CHARGER

        val forklifts = listOf(
            DynamicForklift(
                id = 1,
                pos = Vec2(6.5f, 7.5f),
                vel = Vec2(1.45f, 0f),
                minX = 5.4f,
                maxX = 8.4f,
                minY = 7.5f,
                maxY = 7.5f
            )
        )

        val start = GridPos(1, 8)
        val goal = GridPos(12, 1)

        return WarehouseSwarmState(
            cols = COLS,
            rows = ROWS,
            grid = grid,
            start = start,
            goal = goal,
            robotPos = Vec2(start.col + 0.5f, start.row + 0.5f),
            forklifts = forklifts,
            brainLines = listOf(
                "Weighted A*: f(n) = g(n) + 1.20 * h(n)",
                "Safety Margin: 1 cell inflation around racks",
                "Tap 'Run Planner' to visualize open/closed frontier"
            )
        )
    }

    fun planAStar(
        state: WarehouseSwarmState,
        startPos: GridPos,
        goalPos: GridPos,
        weight: Float,
        safetyMargin: Int
    ): AStarResult {
        val blocked = BooleanArray(state.cols * state.rows)
        for (r in 0 until state.rows) {
            for (c in 0 until state.cols) {
                val cell = state.grid[r * state.cols + c]
                if (cell == GridCellType.SHELF) {
                    for (dr in -safetyMargin..safetyMargin) {
                        for (dc in -safetyMargin..safetyMargin) {
                            val nr = r + dr
                            val nc = c + dc
                            if (nc in 0 until state.cols && nr in 0 until state.rows) {
                                blocked[nr * state.cols + nc] = true
                            }
                        }
                    }
                }
            }
        }

        // Also block dynamic forklift footprints (smaller margin so aisles stay navigable)
        for (fk in state.forklifts) {
            val fc = fk.pos.x.toInt().coerceIn(0, state.cols - 1)
            val fr = fk.pos.y.toInt().coerceIn(0, state.rows - 1)
            blocked[fr * state.cols + fc] = true
        }

        // Always keep start & goal unblocked
        blocked[startPos.row * state.cols + startPos.col] = false
        blocked[goalPos.row * state.cols + goalPos.col] = false

        data class Node(val pos: GridPos, val g: Float, val f: Float)

        val openQueue = PriorityQueue<Node>(compareBy<Node> { it.f }.thenBy { it.g })
        val gScore = HashMap<GridPos, Float>()
        val cameFrom = HashMap<GridPos, GridPos>()
        val closedSet = LinkedHashSet<GridPos>()
        val openSet = HashSet<GridPos>()

        fun heuristic(a: GridPos, b: GridPos): Float {
            val dx = abs(a.col - b.col).toFloat()
            val dy = abs(a.row - b.row).toFloat()
            // Octile distance
            val minD = min(dx, dy)
            val maxD = max(dx, dy)
            return 1.414f * minD + (maxD - minD)
        }

        gScore[startPos] = 0f
        openQueue.add(Node(startPos, 0f, weight * heuristic(startPos, goalPos)))
        openSet.add(startPos)

        val dirs = listOf(
            1 to 0, -1 to 0, 0 to 1, 0 to -1,
            1 to 1, 1 to -1, -1 to 1, -1 to -1
        )

        var found = false
        while (openQueue.isNotEmpty()) {
            val current = openQueue.poll() ?: break
            if (current.pos in closedSet) continue
            openSet.remove(current.pos)
            closedSet.add(current.pos)

            if (current.pos == goalPos) {
                found = true
                break
            }

            for ((dc, dr) in dirs) {
                val nc = current.pos.col + dc
                val nr = current.pos.row + dr
                if (nc !in 0 until state.cols || nr !in 0 until state.rows) continue
                if (blocked[nr * state.cols + nc]) continue

                // Prevent diagonal corner cutting across blocked cells
                if (dc != 0 && dr != 0) {
                    if (blocked[current.pos.row * state.cols + nc] ||
                        blocked[nr * state.cols + current.pos.col]
                    ) continue
                }

                val neighbor = GridPos(nc, nr)
                if (neighbor in closedSet) continue

                val stepCost = if (dc != 0 && dr != 0) 1.414f else 1f
                val tentativeG = current.g + stepCost
                val prevG = gScore[neighbor] ?: Float.POSITIVE_INFINITY
                if (tentativeG < prevG) {
                    cameFrom[neighbor] = current.pos
                    gScore[neighbor] = tentativeG
                    val f = tentativeG + weight * heuristic(neighbor, goalPos)
                    openQueue.add(Node(neighbor, tentativeG, f))
                    openSet.add(neighbor)
                }
            }
        }

        val path = mutableListOf<GridPos>()
        if (found) {
            var cur: GridPos? = goalPos
            while (cur != null) {
                path.add(cur)
                cur = cameFrom[cur]
            }
            path.reverse()
        }

        return AStarResult(
            path = path,
            exploredOrder = closedSet.toList(),
            frontierNodes = openSet,
            openCount = openSet.size,
            closedCount = closedSet.size,
            totalCost = gScore[goalPos] ?: 0f
        )
    }

    fun setHeuristicWeight(state: WarehouseSwarmState, weight: Float): WarehouseSwarmState =
        state.copy(heuristicWeight = weight.coerceIn(0.5f, 4.0f))

    fun setSafetyMargin(state: WarehouseSwarmState, margin: Int): WarehouseSwarmState =
        state.copy(safetyMargin = margin.coerceIn(0, 2))

    fun runPlanner(state: WarehouseSwarmState): WarehouseSwarmState {
        if (state.isFinished) return state
        val startCell = GridPos(
            state.robotPos.x.toInt().coerceIn(0, state.cols - 1),
            state.robotPos.y.toInt().coerceIn(0, state.rows - 1)
        )
        val result = planAStar(
            state = state,
            startPos = startCell,
            goalPos = state.goal,
            weight = state.heuristicWeight,
            safetyMargin = state.safetyMargin
        )
        if (result.path.isEmpty()) {
            return state.copy(
                exploredOrder = result.exploredOrder,
                frontierNodes = result.frontierNodes,
                animatedExploredCount = result.exploredOrder.size,
                optimalPath = emptyList(),
                openCount = result.openCount,
                closedCount = result.closedCount,
                pathCost = 0f,
                phase = PlannerPhase.IDLE,
                statusMessage = "No valid path! Reduce Safety Margin or move when forklift clears.",
                brainLines = listOf(
                    "Weighted A* (w=${"%.2f".format(state.heuristicWeight)}): PATH BLOCKED",
                    "Closed=${result.closedCount}  Open=${result.openCount}  Margin=${state.safetyMargin}",
                    "Hint: Margin=2 seals narrow 1-tile aisles!"
                )
            )
        }
        return state.copy(
            exploredOrder = result.exploredOrder,
            frontierNodes = result.frontierNodes,
            animatedExploredCount = 0,
            optimalPath = result.path,
            pathStepIndex = 0,
            openCount = result.openCount,
            closedCount = result.closedCount,
            pathCost = result.totalCost,
            phase = PlannerPhase.SEARCHING,
            statusMessage = "Expanding A* frontier (w=${"%.2f".format(state.heuristicWeight)})...",
            brainLines = listOf(
                "f(n) = g(n) + ${"%.2f".format(state.heuristicWeight)} * h(n)",
                "Closed=${result.closedCount} nodes | Open=${result.openCount} | Cost=${"%.1f".format(result.totalCost)}",
                "Mode: ${if (state.heuristicWeight > 1.8f) "Greedy Weighted (Fast, Suboptimal)" else "Near-Optimal Search"}"
            )
        )
    }

    fun spawnForklift(state: WarehouseSwarmState): WarehouseSwarmState {
        if (state.isFinished) return state
        val nextId = (state.forklifts.maxOfOrNull { it.id } ?: 0) + 1
        val newForklift = when (nextId % 3) {
            2 -> DynamicForklift(
                id = nextId,
                pos = Vec2(10.5f, 3.5f),
                vel = Vec2(0f, 1.55f),
                minX = 10.5f,
                maxX = 10.5f,
                minY = 1.6f,
                maxY = 7.4f
            )
            0 -> DynamicForklift(
                id = nextId,
                pos = Vec2(2.5f, 2.5f),
                vel = Vec2(0f, 1.4f),
                minX = 2.5f,
                maxX = 2.5f,
                minY = 1.5f,
                maxY = 7.5f
            )
            else -> DynamicForklift(
                id = nextId,
                pos = Vec2(5.5f, 1.5f),
                vel = Vec2(1.5f, 0f),
                minX = 4.5f,
                maxX = 11.5f,
                minY = 1.5f,
                maxY = 1.5f
            )
        }
        return state.copy(
            forklifts = state.forklifts + newForklift,
            statusMessage = "Dynamic Forklift #$nextId dispatched into aisle!"
        )
    }

    data class StepResult(
        val state: WarehouseSwarmState,
        val collidedThisFrame: Boolean,
        val completedThisFrame: Boolean
    )

    fun step(state: WarehouseSwarmState, dt: Float, servoUpgradeLevel: Int): StepResult {
        if (state.isFinished) return StepResult(state, collidedThisFrame = false, completedThisFrame = false)

        // Update dynamic forklifts
        val updatedForklifts = state.forklifts.map { fk ->
            var nx = fk.pos.x + fk.vel.x * dt
            var ny = fk.pos.y + fk.vel.y * dt
            var vx = fk.vel.x
            var vy = fk.vel.y
            if (nx < fk.minX) { nx = fk.minX; vx = abs(vx) }
            if (nx > fk.maxX) { nx = fk.maxX; vx = -abs(vx) }
            if (ny < fk.minY) { ny = fk.minY; vy = abs(vy) }
            if (ny > fk.maxY) { ny = fk.maxY; vy = -abs(vy) }
            fk.copy(pos = Vec2(nx, ny), vel = Vec2(vx, vy))
        }

        if (state.phase == PlannerPhase.IDLE) {
            return StepResult(
                state.copy(forklifts = updatedForklifts),
                collidedThisFrame = false,
                completedThisFrame = false
            )
        }

        if (state.phase == PlannerPhase.SEARCHING) {
            val nextExplored = (state.animatedExploredCount + max(1, (85f * dt).roundToInt()))
                .coerceAtMost(state.exploredOrder.size)
            val doneSearching = nextExplored >= state.exploredOrder.size
            val nextPhase = if (doneSearching) PlannerPhase.MOVING else PlannerPhase.SEARCHING
            return StepResult(
                state.copy(
                    forklifts = updatedForklifts,
                    animatedExploredCount = nextExplored,
                    phase = nextPhase,
                    elapsedSec = state.elapsedSec + dt,
                    statusMessage = if (doneSearching) "Optimal path locked! AGV executing trajectory..." else state.statusMessage
                ),
                collidedThisFrame = false,
                completedThisFrame = false
            )
        }

        if (state.phase == PlannerPhase.MOVING) {
            val path = state.optimalPath
            if (path.isEmpty() || state.pathStepIndex >= path.size) {
                val done = state.copy(
                    forklifts = updatedForklifts,
                    phase = PlannerPhase.COMPLETED,
                    isFinished = true
                )
                return StepResult(
                    done.copy(scorecard = evaluateScorecard(done)),
                    collidedThisFrame = false,
                    completedThisFrame = true
                )
            }

            // Check if upcoming path cell has a forklift -> trigger live replan
            val lookAheadEnd = min(path.size - 1, state.pathStepIndex + 2)
            val obstacleAhead = (state.pathStepIndex..lookAheadEnd).any { idx ->
                val node = path[idx]
                updatedForklifts.any { fk ->
                    hypot(fk.pos.x - (node.col + 0.5f), fk.pos.y - (node.row + 0.5f)) < 0.85f
                }
            }

            var activeState = state.copy(forklifts = updatedForklifts)
            if (obstacleAhead) {
                val curCell = GridPos(
                    state.robotPos.x.toInt().coerceIn(0, state.cols - 1),
                    state.robotPos.y.toInt().coerceIn(0, state.rows - 1)
                )
                val replan = planAStar(activeState, curCell, state.goal, state.heuristicWeight, state.safetyMargin)
                if (replan.path.isNotEmpty()) {
                    activeState = activeState.copy(
                        optimalPath = replan.path,
                        pathStepIndex = 0,
                        exploredOrder = replan.exploredOrder,
                        animatedExploredCount = replan.exploredOrder.size,
                        openCount = replan.openCount,
                        closedCount = replan.closedCount,
                        pathCost = replan.totalCost,
                        replanCount = state.replanCount + 1,
                        statusMessage = "Dynamic obstacle detected — A* replanned!"
                    )
                }
            }

            val targetNode = activeState.optimalPath.getOrNull(activeState.pathStepIndex) ?: state.goal
            val targetCenter = Vec2(targetNode.col + 0.5f, targetNode.row + 0.5f)
            val dx = targetCenter.x - activeState.robotPos.x
            val dy = targetCenter.y - activeState.robotPos.y
            val dist = hypot(dx, dy)
            val speed = 2.8f * ProgressRepository.servoSpeedMultiplier(servoUpgradeLevel)
            val stepDist = speed * dt

            val nextPos: Vec2
            var nextStepIdx = activeState.pathStepIndex
            if (dist <= stepDist) {
                nextPos = targetCenter
                nextStepIdx++
            } else {
                nextPos = Vec2(
                    activeState.robotPos.x + (dx / dist) * stepDist,
                    activeState.robotPos.y + (dy / dist) * stepDist
                )
            }

            // Check charger cell
            val rCellCol = nextPos.x.toInt().coerceIn(0, state.cols - 1)
            val rCellRow = nextPos.y.toInt().coerceIn(0, state.rows - 1)
            val onCharger = state.grid[rCellRow * state.cols + rCellCol] == GridCellType.CHARGER
            val batteryDelta = if (onCharger) +14f * dt else -4.2f * dt
            val nextBattery = (activeState.batteryPct + batteryDelta).coerceIn(0f, 100f)

            val collidedForklift = updatedForklifts.any { fk ->
                hypot(fk.pos.x - nextPos.x, fk.pos.y - nextPos.y) < 0.62f
            }
            val nextCollisions = if (collidedForklift) activeState.collisionCount + 1 else activeState.collisionCount

            val reachedGoal = nextStepIdx >= activeState.optimalPath.size
            val failedBattery = nextBattery <= 0f
            val finished = reachedGoal || failedBattery

            val nextPhase = when {
                reachedGoal -> PlannerPhase.COMPLETED
                failedBattery -> PlannerPhase.FAILED
                else -> PlannerPhase.MOVING
            }

            val finalState = activeState.copy(
                robotPos = nextPos,
                pathStepIndex = nextStepIdx,
                batteryPct = nextBattery,
                collisionCount = nextCollisions,
                elapsedSec = activeState.elapsedSec + dt,
                phase = nextPhase,
                isFinished = finished,
                brainLines = listOf(
                    "f(n) = g(n) + ${"%.2f".format(activeState.heuristicWeight)} * h(n)  |  Replans=${activeState.replanCount}",
                    "Closed=${activeState.closedCount}  Open=${activeState.openCount}  PathLen=${activeState.optimalPath.size}",
                    "AGV=(${"%.1f".format(nextPos.x)}, ${"%.1f".format(nextPos.y)})  Margin=${activeState.safetyMargin}"
                )
            ).let {
                if (finished) it.copy(scorecard = evaluateScorecard(it)) else it
            }

            return StepResult(
                state = finalState,
                collidedThisFrame = collidedForklift,
                completedThisFrame = finished
            )
        }

        return StepResult(state.copy(forklifts = updatedForklifts), collidedThisFrame = false, completedThisFrame = false)
    }

    private fun evaluateScorecard(state: WarehouseSwarmState): RunScorecard {
        val passed = state.phase == PlannerPhase.COMPLETED
        // Optimal cost around ~16.5 tiles
        val optimalityPenalty = ((state.pathCost - 17f).coerceAtLeast(0f) * 4.5f).roundToInt()
        val accuracy = if (passed) (100 - optimalityPenalty).coerceIn(45, 100) else 25
        val safety = (100 - state.collisionCount * 6 - (if (state.safetyMargin == 0) 10 else 0)).coerceIn(20, 100)
        val battery = state.batteryPct.roundToInt().coerceIn(0, 100)
        val overall = ((accuracy * 0.40f) + (safety * 0.35f) + (battery * 0.25f)).roundToInt().coerceIn(0, 100)
        val stars = when {
            !passed -> 0
            overall >= 84 -> 3
            overall >= 65 -> 2
            else -> 1
        }
        val bolts = if (passed) LabType.WAREHOUSE_SWARM.baseBoltsReward + stars * 12 else 10
        val msg = when (stars) {
            3 -> "Optimal A* pathing with safe aisle clearance!"
            2 -> "Delivery complete. Tune heuristic w closer to 1.0–1.4 for tighter paths."
            1 -> "Reached dock, but high heuristic weight or forklift bumps cost points."
            else -> "AGV battery drained before reaching dock!"
        }
        return RunScorecard(
            labType = LabType.WAREHOUSE_SWARM,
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
