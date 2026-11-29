package com.example.engine

import com.example.model.LabRenderState
import com.example.model.RunScorecard
import com.example.model.UpgradeType

data class EngineStepResult<S : LabRenderState>(
    val state: S,
    val hapticImpact: Boolean = false,
    val heavyImpact: Boolean = false,
    val completedThisFrame: Boolean = false
)

sealed interface LabControlInput {
    // Lab 6: SLAM
    data class SlamConfidence(val value: Float) : LabControlInput
    data class SlamRtbBattery(val value: Float) : LabControlInput

    // Lab 7: CV Sorter
    data class VisionHueRange(val minDeg: Float, val maxDeg: Float) : LabControlInput
    data class VisionSaturation(val minSat: Float) : LabControlInput
    data object VisionToggleMedian : LabControlInput
    data object VisionTriggerDiverter : LabControlInput

    // Lab 8: Swarm Boids
    data class SwarmWeights(val sep: Float, val align: Float, val coh: Float) : LabControlInput
    data class SwarmRadioRange(val range: Float) : LabControlInput

    // Lab 9: Hexapod Gait
    data class HexapodGait(val phaseOffset: Float, val stepHeight: Float, val strideFreq: Float) : LabControlInput

    // Lab 10: Q-Learning
    data class QLearningParams(val alpha: Float, val gamma: Float, val epsilon: Float) : LabControlInput
    data object QLearningToggleSpeed : LabControlInput
    data object QLearningResetTable : LabControlInput

    // Lab 11: Soft Gripper
    data class SoftGripperParams(val pressureKpa: Float, val pulseWidth: Float, val stiffness: Float) : LabControlInput

    // Lab 12: Kalman Tracker
    data class KalmanNoiseParams(val q: Float, val r: Float) : LabControlInput
    data object KalmanLaunchIntercept : LabControlInput

    // Lab 13: Pure Pursuit
    data class PurePursuitParams(val lookaheadDist: Float, val cruiseSpeed: Float) : LabControlInput

    // Lab 14: Behavior Tree Dispatch
    data class BehaviorTreeParams(val emergencyWeight: Float, val lowBatThreshold: Float, val distPenalty: Float) : LabControlInput

    // Lab 15: Underwater ROV
    data class RovControls(val ballastTrim: Float, val thrusterAngleDeg: Float, val ffGain: Float, val throttle: Float) : LabControlInput
}

interface RoboticsLabEngine<S : LabRenderState> {
    fun createInitialState(upgrades: Map<UpgradeType, Int> = emptyMap()): S
    fun step(state: S, dt: Float, upgrades: Map<UpgradeType, Int>): EngineStepResult<S>
    fun applyControlInput(state: S, input: LabControlInput): S
    fun injectDisturbance(state: S, lateralG: Float, verticalShakeG: Float): S
    fun computeScorecard(state: S): RunScorecard
}
