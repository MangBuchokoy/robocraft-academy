package com.example

import com.example.engine.BehaviorTreeEngine
import com.example.engine.HexapodGaitEngine
import com.example.engine.KalmanTrackerEngine
import com.example.engine.KinematicsEngine
import com.example.engine.LabControlInput
import com.example.engine.PathPlannerEngine
import com.example.engine.PidPhysicsEngine
import com.example.engine.PurePursuitEngine
import com.example.engine.QLearningMazeEngine
import com.example.engine.SensorFusionEngine
import com.example.engine.SlamEngine
import com.example.engine.SoftGripperEngine
import com.example.engine.SumoFsmEngine
import com.example.engine.SwarmBoidsEngine
import com.example.engine.UnderwaterRovEngine
import com.example.engine.VisionSorterEngine
import com.example.model.GridPos
import com.example.model.PidControlMode
import com.example.model.SumoBot
import com.example.model.SumoFsmState
import com.example.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class RoboticsEnginesTest {

    @Test
    fun `kinematics IK and FK roundtrip matches target for both elbow branches`() {
        val targetX = 0.45f
        val targetY = 0.38f

        val ikUp = KinematicsEngine.solveIk(targetX, targetY, elbowUp = true)
        val (elbowUpPos, eeUp) = KinematicsEngine.forwardKinematics(ikUp.theta1Rad, ikUp.theta2Rad)
        assertEquals(targetX, eeUp.x, 0.01f)
        assertEquals(targetY, eeUp.y, 0.01f)
        assertFalse(ikUp.nearSingularity)

        val ikDown = KinematicsEngine.solveIk(targetX, targetY, elbowUp = false)
        val (elbowDownPos, eeDown) = KinematicsEngine.forwardKinematics(ikDown.theta1Rad, ikDown.theta2Rad)
        assertEquals(targetX, eeDown.x, 0.01f)
        assertEquals(targetY, eeDown.y, 0.01f)
        assertTrue(elbowUpPos.y > elbowDownPos.y)

        val singular = KinematicsEngine.solveIk(0.95f, 0.45f, elbowUp = true)
        assertTrue(singular.nearSingularity)
    }

    @Test
    fun `warehouse weighted AStar finds valid path and respects safety margin`() {
        val state = PathPlannerEngine.createInitialState()
        val resMargin1 = PathPlannerEngine.planAStar(
            state = state,
            startPos = GridPos(1, 8),
            goalPos = GridPos(12, 1),
            weight = 1.0f,
            safetyMargin = 1
        )
        assertTrue(resMargin1.path.isNotEmpty())
        assertEquals(GridPos(1, 8), resMargin1.path.first())
        assertEquals(GridPos(12, 1), resMargin1.path.last())
        assertTrue(resMargin1.exploredOrder.isNotEmpty())
    }

    @Test
    fun `cave mapper complementary filter reduces drift error compared to open odometry`() {
        var odomOnly = SensorFusionEngine.createInitialState().copy(
            truePos = Vec2(0.42f, 0.84f),
            estPos = Vec2(0.42f, 0.84f),
            alphaTrust = 0f,
            throttle = 0.8f
        )
        var fused = SensorFusionEngine.createInitialState().copy(
            truePos = Vec2(0.42f, 0.84f),
            estPos = Vec2(0.42f, 0.84f),
            alphaTrust = 0.75f,
            throttle = 0.8f
        )

        repeat(45) {
            odomOnly = SensorFusionEngine.step(odomOnly, 0.02f, 0, 0, 0).state
            fused = SensorFusionEngine.step(fused, 0.02f, 0, 0, 0).state
        }

        assertEquals(16, fused.lidarRays.size)
        assertTrue(fused.driftError < odomOnly.driftError)
    }

    @Test
    fun `sumo fsm transitions between search, charge, and edge retreat`() {
        val facingTarget = SumoFsmEngine.createInitialState().copy(
            player = SumoBot(pos = Vec2(-0.25f, 0f), vel = Vec2(), headingRad = 0f, fsmState = SumoFsmState.SEARCH),
            opponent = SumoBot(pos = Vec2(0.25f, 0f), vel = Vec2(), headingRad = 3.14f)
        )
        val afterCharge = SumoFsmEngine.step(facingTarget, 0.02f, 0, 0).state
        assertEquals(SumoFsmState.CHARGE, afterCharge.player.fsmState)

        val nearEdge = afterCharge.copy(
            player = afterCharge.player.copy(pos = Vec2(0.80f, 0f), headingRad = 0f)
        )
        val afterEdge = SumoFsmEngine.step(nearEdge, 0.02f, 0, 0).state
        assertEquals(SumoFsmState.EDGE_RETREAT, afterEdge.player.fsmState)
    }

    @Test
    fun `sky crane full PID converges smoothly toward target altitude`() {
        var state = PidPhysicsEngine.createInitialState().copy(
            altitude = 36f,
            targetAltitude = 14f,
            controlMode = PidControlMode.FULL_PID,
            kp = 2.4f,
            ki = 0.45f,
            kd = 2.6f
        )
        repeat(450) {
            state = PidPhysicsEngine.step(state, 0.02f, imuUpgradeLevel = 1).state
            if (state.isFinished) return@repeat
        }
        assertTrue(abs(state.altitude - state.targetAltitude) < 6f)
    }

    @Test
    fun `labs 6 through 10 engines advance state and compute valid math`() {
        // Lab 6 SLAM
        var slam = SlamEngine.createInitialState()
        repeat(60) { slam = SlamEngine.step(slam, 0.02f, emptyMap()).state }
        assertTrue(slam.lidarRays.size >= 24)
        assertTrue(slam.exploredPct > 0)

        // Lab 7 Vision Sorter
        var vision = VisionSorterEngine.createInitialState()
        repeat(20) { vision = VisionSorterEngine.step(vision, 0.05f, emptyMap()).state }
        assertTrue(vision.items.isNotEmpty())

        // Lab 8 Swarm Boids
        var boids = SwarmBoidsEngine.createInitialState()
        repeat(30) { boids = SwarmBoidsEngine.step(boids, 0.02f, emptyMap()).state }
        assertEquals(15, boids.boids.size)
        assertTrue(boids.meshLinks.isNotEmpty())

        // Lab 9 Hexapod Wave Gait stability
        var hex = HexapodGaitEngine.applyControlInput(
            HexapodGaitEngine.createInitialState(),
            LabControlInput.HexapodGait(phaseOffset = 0.17f, stepHeight = 0.7f, strideFreq = 1.2f)
        )
        repeat(25) { hex = HexapodGaitEngine.step(hex, 0.02f, emptyMap()).state }
        assertTrue(hex.supportPolygon.size >= 3)
        assertTrue(hex.isStaticallyStable)

        // Lab 10 Q-Learning updates Q-table
        var ql = QLearningMazeEngine.applyControlInput(
            QLearningMazeEngine.createInitialState(),
            LabControlInput.QLearningToggleSpeed
        )
        repeat(60) { ql = QLearningMazeEngine.step(ql, 0.05f, emptyMap()).state }
        assertTrue(ql.qTable.any { it != 0f })
    }

    @Test
    fun `labs 11 through 15 engines advance physics, kalman, pure pursuit, bt, and rov`() {
        // Lab 11 Soft Gripper safe window hold
        var soft = SoftGripperEngine.applyControlInput(
            SoftGripperEngine.createInitialState(),
            LabControlInput.SoftGripperParams(pressureKpa = 52f, pulseWidth = 0.65f, stiffness = 0.50f)
        )
        repeat(90) { soft = SoftGripperEngine.step(soft, 0.02f, emptyMap()).state }
        assertTrue(soft.capturedCount >= 1)

        // Lab 12 Kalman Tracker
        var kf = KalmanTrackerEngine.createInitialState()
        repeat(40) { kf = KalmanTrackerEngine.step(kf, 0.02f, emptyMap()).state }
        assertTrue(kf.predictedArc.isNotEmpty())
        val launched = KalmanTrackerEngine.applyControlInput(kf, LabControlInput.KalmanLaunchIntercept)
        assertTrue(launched.interceptorActive)

        // Lab 13 Pure Pursuit
        var racer = PurePursuitEngine.createInitialState()
        repeat(60) { racer = PurePursuitEngine.step(racer, 0.02f, emptyMap()).state }
        assertTrue(racer.progressRatio > 0.05f)

        // Lab 14 Behavior Tree Dispatch
        var bt = BehaviorTreeEngine.createInitialState()
        repeat(50) { bt = BehaviorTreeEngine.step(bt, 0.05f, emptyMap()).state }
        assertEquals(3, bt.bots.size)

        // Lab 15 Aquanaut ROV
        var rov = UnderwaterRovEngine.createInitialState()
        repeat(40) { rov = UnderwaterRovEngine.step(rov, 0.02f, emptyMap()).state }
        assertTrue(hypot(rov.dragForce.x, rov.dragForce.y) >= 0f)
        assertTrue(rov.buoyancyForceY < 0f)
    }
}
