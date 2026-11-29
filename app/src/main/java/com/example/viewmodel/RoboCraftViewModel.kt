package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProgressRepository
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
import com.example.hardware.DeviceFeedbackManager
import com.example.model.BehaviorTreeState
import com.example.model.CanyonRacerState
import com.example.model.CaveMapperState
import com.example.model.HexapodGaitState
import com.example.model.KalmanTrackerState
import com.example.model.LabType
import com.example.model.PidControlMode
import com.example.model.PlayerProgress
import com.example.model.QLearningMazeState
import com.example.model.RoboArmState
import com.example.model.RunScorecard
import com.example.model.SkyCraneState
import com.example.model.SlamState
import com.example.model.SoftGripperState
import com.example.model.SumoArenaState
import com.example.model.SwarmBoidsState
import com.example.model.UnderwaterRovState
import com.example.model.UpgradeType
import com.example.model.VisionSorterState
import com.example.model.WarehouseSwarmState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoboCraftViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProgressRepository(application.applicationContext)
    val feedbackManager = DeviceFeedbackManager(application.applicationContext)

    val progress: StateFlow<PlayerProgress> = repository.progressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlayerProgress()
    )

    private val _activeLab = MutableStateFlow<LabType?>(null)
    val activeLab: StateFlow<LabType?> = _activeLab.asStateFlow()

    private val _showRobotBrain = MutableStateFlow(true)
    val showRobotBrain: StateFlow<Boolean> = _showRobotBrain.asStateFlow()

    private val _sensorDisturbanceEnabled = MutableStateFlow(false)
    val sensorDisturbanceEnabled: StateFlow<Boolean> = _sensorDisturbanceEnabled.asStateFlow()

    // Labs 1-5
    private val _roboArmState = MutableStateFlow(KinematicsEngine.createInitialState())
    val roboArmState: StateFlow<RoboArmState> = _roboArmState.asStateFlow()

    private val _caveMapperState = MutableStateFlow(SensorFusionEngine.createInitialState())
    val caveMapperState: StateFlow<CaveMapperState> = _caveMapperState.asStateFlow()

    private val _warehouseState = MutableStateFlow(PathPlannerEngine.createInitialState())
    val warehouseState: StateFlow<WarehouseSwarmState> = _warehouseState.asStateFlow()

    private val _sumoState = MutableStateFlow(SumoFsmEngine.createInitialState())
    val sumoState: StateFlow<SumoArenaState> = _sumoState.asStateFlow()

    private val _skyCraneState = MutableStateFlow(PidPhysicsEngine.createInitialState())
    val skyCraneState: StateFlow<SkyCraneState> = _skyCraneState.asStateFlow()

    // Labs 6-15
    private val _slamState = MutableStateFlow(SlamEngine.createInitialState())
    val slamState: StateFlow<SlamState> = _slamState.asStateFlow()

    private val _visionState = MutableStateFlow(VisionSorterEngine.createInitialState())
    val visionState: StateFlow<VisionSorterState> = _visionState.asStateFlow()

    private val _swarmBoidsState = MutableStateFlow(SwarmBoidsEngine.createInitialState())
    val swarmBoidsState: StateFlow<SwarmBoidsState> = _swarmBoidsState.asStateFlow()

    private val _hexapodState = MutableStateFlow(HexapodGaitEngine.createInitialState())
    val hexapodState: StateFlow<HexapodGaitState> = _hexapodState.asStateFlow()

    private val _qLearningState = MutableStateFlow(QLearningMazeEngine.createInitialState())
    val qLearningState: StateFlow<QLearningMazeState> = _qLearningState.asStateFlow()

    private val _softGripperState = MutableStateFlow(SoftGripperEngine.createInitialState())
    val softGripperState: StateFlow<SoftGripperState> = _softGripperState.asStateFlow()

    private val _kalmanState = MutableStateFlow(KalmanTrackerEngine.createInitialState())
    val kalmanState: StateFlow<KalmanTrackerState> = _kalmanState.asStateFlow()

    private val _purePursuitState = MutableStateFlow(PurePursuitEngine.createInitialState())
    val purePursuitState: StateFlow<CanyonRacerState> = _purePursuitState.asStateFlow()

    private val _behaviorTreeState = MutableStateFlow(BehaviorTreeEngine.createInitialState())
    val behaviorTreeState: StateFlow<BehaviorTreeState> = _behaviorTreeState.asStateFlow()

    private val _rovState = MutableStateFlow(UnderwaterRovEngine.createInitialState())
    val rovState: StateFlow<UnderwaterRovState> = _rovState.asStateFlow()

    private val _activeScorecard = MutableStateFlow<RunScorecard?>(null)
    val activeScorecard: StateFlow<RunScorecard?> = _activeScorecard.asStateFlow()

    private val _upgradeToast = MutableStateFlow<String?>(null)
    val upgradeToast: StateFlow<String?> = _upgradeToast.asStateFlow()

    private var simJob: Job? = null
    private var lastRecordedLabRunId: Int = 0
    private var currentRunCounter: Int = 0

    fun enterLab(lab: LabType) {
        _activeLab.value = lab
        resetLab(lab)
        startLoop()
    }

    fun exitLab() {
        _activeLab.value = null
        _activeScorecard.value = null
        simJob?.cancel()
        simJob = null
    }

    fun resetLab(lab: LabType) {
        currentRunCounter++
        _activeScorecard.value = null
        val prog = progress.value
        val upg = prog.upgradeLevels
        when (lab) {
            LabType.ROBO_ARM -> _roboArmState.value = KinematicsEngine.createInitialState()
            LabType.CAVE_MAPPER -> _caveMapperState.value = SensorFusionEngine.createInitialState(prog.levelOf(UpgradeType.LONG_RANGE_LIDAR))
            LabType.WAREHOUSE_SWARM -> _warehouseState.value = PathPlannerEngine.createInitialState()
            LabType.SUMO_ARENA -> _sumoState.value = SumoFsmEngine.createInitialState()
            LabType.SKY_CRANE -> _skyCraneState.value = PidPhysicsEngine.createInitialState()
            LabType.DISASTER_SCOUT -> _slamState.value = SlamEngine.createInitialState(upg)
            LabType.AGRIBOT_SORTER -> _visionState.value = VisionSorterEngine.createInitialState(upg)
            LabType.REEF_PATROL -> _swarmBoidsState.value = SwarmBoidsEngine.createInitialState(upg)
            LabType.VOLCANO_HEXAPOD -> _hexapodState.value = HexapodGaitEngine.createInitialState(upg)
            LabType.MICROMOUSE_QL -> _qLearningState.value = QLearningMazeEngine.createInitialState(upg)
            LabType.DEEPSEA_SOFT_GRIPPER -> _softGripperState.value = SoftGripperEngine.createInitialState(upg)
            LabType.ORBITAL_DEBRIS -> _kalmanState.value = KalmanTrackerEngine.createInitialState(upg)
            LabType.CANYON_RACER -> _purePursuitState.value = PurePursuitEngine.createInitialState(upg)
            LabType.MEDBOT_DISPATCH -> _behaviorTreeState.value = BehaviorTreeEngine.createInitialState(upg)
            LabType.AQUANAUT_ROV -> _rovState.value = UnderwaterRovEngine.createInitialState(upg)
        }
        if (_activeLab.value == lab && (simJob == null || simJob?.isActive != true)) {
            startLoop()
        }
    }

    fun toggleRobotBrain() {
        _showRobotBrain.value = !_showRobotBrain.value
    }

    fun toggleSensorDisturbance() {
        val next = !_sensorDisturbanceEnabled.value
        _sensorDisturbanceEnabled.value = next
        if (!next) {
            _skyCraneState.value = PidPhysicsEngine.setExternalDisturbance(_skyCraneState.value, 0f)
        }
    }

    fun onAccelerometerSample(lateralG: Float, verticalShakeG: Float) {
        if (!_sensorDisturbanceEnabled.value) return
        when (_activeLab.value) {
            LabType.SKY_CRANE -> {
                _skyCraneState.value = PidPhysicsEngine.setExternalDisturbance(_skyCraneState.value, verticalShakeG * 0.65f + lateralG * 1.5f)
            }
            LabType.CAVE_MAPPER -> {
                if (kotlin.math.abs(lateralG) > 0.25f) {
                    _caveMapperState.value = SensorFusionEngine.setDriveControls(_caveMapperState.value, _caveMapperState.value.throttle, (-lateralG).coerceIn(-1f, 1f))
                }
            }
            LabType.DISASTER_SCOUT -> _slamState.value = SlamEngine.injectDisturbance(_slamState.value, lateralG, verticalShakeG)
            LabType.AGRIBOT_SORTER -> _visionState.value = VisionSorterEngine.injectDisturbance(_visionState.value, lateralG, verticalShakeG)
            LabType.REEF_PATROL -> _swarmBoidsState.value = SwarmBoidsEngine.injectDisturbance(_swarmBoidsState.value, lateralG, verticalShakeG)
            LabType.VOLCANO_HEXAPOD -> _hexapodState.value = HexapodGaitEngine.injectDisturbance(_hexapodState.value, lateralG, verticalShakeG)
            LabType.DEEPSEA_SOFT_GRIPPER -> _softGripperState.value = SoftGripperEngine.injectDisturbance(_softGripperState.value, lateralG, verticalShakeG)
            LabType.ORBITAL_DEBRIS -> _kalmanState.value = KalmanTrackerEngine.injectDisturbance(_kalmanState.value, lateralG, verticalShakeG)
            LabType.CANYON_RACER -> _purePursuitState.value = PurePursuitEngine.injectDisturbance(_purePursuitState.value, lateralG, verticalShakeG)
            LabType.MEDBOT_DISPATCH -> _behaviorTreeState.value = BehaviorTreeEngine.injectDisturbance(_behaviorTreeState.value, lateralG, verticalShakeG)
            LabType.AQUANAUT_ROV -> _rovState.value = UnderwaterRovEngine.injectDisturbance(_rovState.value, lateralG, verticalShakeG)
            else -> Unit
        }
    }

    fun sendLabControl(input: LabControlInput) {
        when (input) {
            is LabControlInput.SlamConfidence, is LabControlInput.SlamRtbBattery ->
                _slamState.value = SlamEngine.applyControlInput(_slamState.value, input)
            is LabControlInput.VisionHueRange, is LabControlInput.VisionSaturation,
            is LabControlInput.VisionToggleMedian, is LabControlInput.VisionTriggerDiverter ->
                _visionState.value = VisionSorterEngine.applyControlInput(_visionState.value, input)
            is LabControlInput.SwarmWeights, is LabControlInput.SwarmRadioRange ->
                _swarmBoidsState.value = SwarmBoidsEngine.applyControlInput(_swarmBoidsState.value, input)
            is LabControlInput.HexapodGait ->
                _hexapodState.value = HexapodGaitEngine.applyControlInput(_hexapodState.value, input)
            is LabControlInput.QLearningParams, is LabControlInput.QLearningToggleSpeed, is LabControlInput.QLearningResetTable ->
                _qLearningState.value = QLearningMazeEngine.applyControlInput(_qLearningState.value, input)
            is LabControlInput.SoftGripperParams ->
                _softGripperState.value = SoftGripperEngine.applyControlInput(_softGripperState.value, input)
            is LabControlInput.KalmanNoiseParams, is LabControlInput.KalmanLaunchIntercept ->
                _kalmanState.value = KalmanTrackerEngine.applyControlInput(_kalmanState.value, input)
            is LabControlInput.PurePursuitParams ->
                _purePursuitState.value = PurePursuitEngine.applyControlInput(_purePursuitState.value, input)
            is LabControlInput.BehaviorTreeParams ->
                _behaviorTreeState.value = BehaviorTreeEngine.applyControlInput(_behaviorTreeState.value, input)
            is LabControlInput.RovControls ->
                _rovState.value = UnderwaterRovEngine.applyControlInput(_rovState.value, input)
        }
    }

    fun purchaseUpgrade(upgrade: UpgradeType) {
        viewModelScope.launch {
            val ok = repository.purchaseUpgrade(upgrade)
            _upgradeToast.value = if (ok) {
                feedbackManager.pulseSuccess()
                "${upgrade.title} upgraded!"
            } else {
                "Need more Scrap Bolts or already at Max Level"
            }
        }
    }

    fun clearUpgradeToast() {
        _upgradeToast.value = null
    }

    // Labs 1-5 explicit handlers
    fun setArmTargetPoint(x: Float, y: Float) { _roboArmState.value = KinematicsEngine.setTargetPoint(_roboArmState.value, x, y) }
    fun setArmManualAngles(t1: Float, t2: Float) { _roboArmState.value = KinematicsEngine.setManualAngles(_roboArmState.value, t1, t2) }
    fun toggleArmElbow() { _roboArmState.value = KinematicsEngine.toggleElbowConfig(_roboArmState.value) }
    fun toggleArmGripper() {
        val next = KinematicsEngine.toggleGripper(_roboArmState.value)
        _roboArmState.value = next
        if (next.isFinished && next.scorecard != null) onRunCompleted(next.scorecard)
    }

    fun setCaveAlpha(alpha: Float) { _caveMapperState.value = SensorFusionEngine.setAlphaTrust(_caveMapperState.value, alpha) }
    fun setCaveDrive(throttle: Float, steering: Float) { _caveMapperState.value = SensorFusionEngine.setDriveControls(_caveMapperState.value, throttle, steering) }
    fun setHeuristicWeight(weight: Float) { _warehouseState.value = PathPlannerEngine.setHeuristicWeight(_warehouseState.value, weight) }
    fun setSafetyMargin(margin: Int) { _warehouseState.value = PathPlannerEngine.setSafetyMargin(_warehouseState.value, margin) }
    fun runWarehousePlanner() { _warehouseState.value = PathPlannerEngine.runPlanner(_warehouseState.value) }
    fun spawnForklift() { _warehouseState.value = PathPlannerEngine.spawnForklift(_warehouseState.value) }
    fun setSumoSpinSpeed(speed: Float) { _sumoState.value = SumoFsmEngine.setSearchSpinSpeed(_sumoState.value, speed) }
    fun setSumoChargeDist(dist: Float) { _sumoState.value = SumoFsmEngine.setChargeTriggerDist(_sumoState.value, dist) }
    fun setSumoRetreatDuration(sec: Float) { _sumoState.value = SumoFsmEngine.setRetreatDuration(_sumoState.value, sec) }
    fun setPidMode(mode: PidControlMode) { _skyCraneState.value = PidPhysicsEngine.setControlMode(_skyCraneState.value, mode) }
    fun setPidGains(kp: Float, ki: Float, kd: Float) { _skyCraneState.value = PidPhysicsEngine.setPidGains(_skyCraneState.value, kp, ki, kd) }
    fun togglePidLpf() { _skyCraneState.value = PidPhysicsEngine.toggleLowPassFilter(_skyCraneState.value) }
    fun setManualThrust(thrust: Float) { _skyCraneState.value = PidPhysicsEngine.setManualThrust(_skyCraneState.value, thrust) }
    fun setTargetAltitude(alt: Float) { _skyCraneState.value = PidPhysicsEngine.setTargetAltitude(_skyCraneState.value, alt) }

    private fun startLoop() {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (_activeLab.value != null) {
                delay(16L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.035f)
                lastNs = nowNs

                val lab = _activeLab.value ?: break
                val prog = progress.value
                val upg = prog.upgradeLevels

                when (lab) {
                    LabType.ROBO_ARM -> {
                        val res = KinematicsEngine.step(_roboArmState.value, dt, prog.levelOf(UpgradeType.HIGH_TORQUE_SERVOS))
                        _roboArmState.value = res.state
                        if (res.collidedThisFrame) feedbackManager.pulseImpact(false)
                        if (res.completedThisFrame) res.state.scorecard?.let(::onRunCompleted)
                    }
                    LabType.CAVE_MAPPER -> {
                        val res = SensorFusionEngine.step(_caveMapperState.value, dt, prog.levelOf(UpgradeType.PRECISION_ENCODERS), prog.levelOf(UpgradeType.LONG_RANGE_LIDAR), prog.levelOf(UpgradeType.HIGH_TORQUE_SERVOS))
                        _caveMapperState.value = res.state
                        if (res.collidedThisFrame) feedbackManager.pulseImpact(true)
                        if (res.completedThisFrame) res.state.scorecard?.let(::onRunCompleted)
                    }
                    LabType.WAREHOUSE_SWARM -> {
                        val res = PathPlannerEngine.step(_warehouseState.value, dt, prog.levelOf(UpgradeType.HIGH_TORQUE_SERVOS))
                        _warehouseState.value = res.state
                        if (res.collidedThisFrame) feedbackManager.pulseImpact(false)
                        if (res.completedThisFrame) res.state.scorecard?.let(::onRunCompleted)
                    }
                    LabType.SUMO_ARENA -> {
                        val res = SumoFsmEngine.step(_sumoState.value, dt, prog.levelOf(UpgradeType.LONG_RANGE_LIDAR), prog.levelOf(UpgradeType.HIGH_TORQUE_SERVOS))
                        _sumoState.value = res.state
                        if (res.clashThisFrame) feedbackManager.pulseImpact(false)
                        if (res.completedThisFrame) res.state.scorecard?.let(::onRunCompleted)
                    }
                    LabType.SKY_CRANE -> {
                        val res = PidPhysicsEngine.step(_skyCraneState.value, dt, prog.levelOf(UpgradeType.LOW_NOISE_IMU))
                        _skyCraneState.value = res.state
                        if (res.impactThisFrame) feedbackManager.pulseImpact(true)
                        if (res.completedThisFrame) res.state.scorecard?.let(::onRunCompleted)
                    }
                    LabType.DISASTER_SCOUT -> handleStepResult(SlamEngine.step(_slamState.value, dt, upg), _slamState)
                    LabType.AGRIBOT_SORTER -> handleStepResult(VisionSorterEngine.step(_visionState.value, dt, upg), _visionState)
                    LabType.REEF_PATROL -> handleStepResult(SwarmBoidsEngine.step(_swarmBoidsState.value, dt, upg), _swarmBoidsState)
                    LabType.VOLCANO_HEXAPOD -> handleStepResult(HexapodGaitEngine.step(_hexapodState.value, dt, upg), _hexapodState)
                    LabType.MICROMOUSE_QL -> handleStepResult(QLearningMazeEngine.step(_qLearningState.value, dt, upg), _qLearningState)
                    LabType.DEEPSEA_SOFT_GRIPPER -> handleStepResult(SoftGripperEngine.step(_softGripperState.value, dt, upg), _softGripperState)
                    LabType.ORBITAL_DEBRIS -> handleStepResult(KalmanTrackerEngine.step(_kalmanState.value, dt, upg), _kalmanState)
                    LabType.CANYON_RACER -> handleStepResult(PurePursuitEngine.step(_purePursuitState.value, dt, upg), _purePursuitState)
                    LabType.MEDBOT_DISPATCH -> handleStepResult(BehaviorTreeEngine.step(_behaviorTreeState.value, dt, upg), _behaviorTreeState)
                    LabType.AQUANAUT_ROV -> handleStepResult(UnderwaterRovEngine.step(_rovState.value, dt, upg), _rovState)
                }
            }
        }
    }

    private fun <S : com.example.model.LabRenderState> handleStepResult(
        res: com.example.engine.EngineStepResult<S>,
        flow: MutableStateFlow<S>
    ) {
        flow.value = res.state
        if (res.hapticImpact || res.heavyImpact) {
            feedbackManager.pulseImpact(heavy = res.heavyImpact)
        }
        if (res.completedThisFrame) {
            res.state.scorecard?.let(::onRunCompleted)
        }
    }

    private fun onRunCompleted(scorecard: RunScorecard) {
        if (lastRecordedLabRunId == currentRunCounter) return
        lastRecordedLabRunId = currentRunCounter
        if (scorecard.passed) feedbackManager.pulseSuccess() else feedbackManager.pulseImpact(true)
        viewModelScope.launch {
            val badge = repository.recordRunResult(scorecard)
            _activeScorecard.value = scorecard.copy(newlyUnlockedBadge = badge)
        }
    }

    override fun onCleared() {
        super.onCleared()
        feedbackManager.stopAccelerometer()
    }
}
