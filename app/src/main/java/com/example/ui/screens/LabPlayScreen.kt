package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.LabControlInput
import com.example.model.BehaviorTreeState
import com.example.model.CanyonRacerState
import com.example.model.CaveMapperState
import com.example.model.HexapodGaitState
import com.example.model.KalmanTrackerState
import com.example.model.LabRenderState
import com.example.model.LabType
import com.example.model.PidControlMode
import com.example.model.QLearningMazeState
import com.example.model.RoboArmState
import com.example.model.RunScorecard
import com.example.model.SkyCraneState
import com.example.model.SlamState
import com.example.model.SoftGripperState
import com.example.model.SumoArenaState
import com.example.model.SwarmBoidsState
import com.example.model.UnderwaterRovState
import com.example.model.VisionSorterState
import com.example.model.WarehouseSwarmState
import com.example.ui.components.BehaviorTreeCanvas
import com.example.ui.components.BehaviorTreeControls
import com.example.ui.components.CaveMapperCanvas
import com.example.ui.components.CaveMapperControls
import com.example.ui.components.HexapodGaitCanvas
import com.example.ui.components.HexapodGaitControls
import com.example.ui.components.KalmanTrackerCanvas
import com.example.ui.components.KalmanTrackerControls
import com.example.ui.components.PurePursuitCanvas
import com.example.ui.components.PurePursuitControls
import com.example.ui.components.QLearningMazeCanvas
import com.example.ui.components.QLearningMazeControls
import com.example.ui.components.RoboArmCanvas
import com.example.ui.components.RoboArmControls
import com.example.ui.components.ScorecardDialog
import com.example.ui.components.SkyCraneCanvas
import com.example.ui.components.SkyCraneControls
import com.example.ui.components.SlamScoutCanvas
import com.example.ui.components.SlamScoutControls
import com.example.ui.components.SoftGripperCanvas
import com.example.ui.components.SoftGripperControls
import com.example.ui.components.SumoArenaCanvas
import com.example.ui.components.SumoArenaControls
import com.example.ui.components.SwarmBoidsCanvas
import com.example.ui.components.SwarmBoidsControls
import com.example.ui.components.UnderwaterRovCanvas
import com.example.ui.components.UnderwaterRovControls
import com.example.ui.components.VisionSorterCanvas
import com.example.ui.components.VisionSorterControls
import com.example.ui.components.WarehouseSwarmCanvas
import com.example.ui.components.WarehouseSwarmControls
import com.example.ui.theme.BlueprintMidnight
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceHigh
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletLogic

@Composable
fun LabPlayScreen(
    lab: LabType,
    showRobotBrain: Boolean,
    sensorDisturbanceEnabled: Boolean,
    hasAccelerometer: Boolean,
    roboArmState: RoboArmState,
    caveMapperState: CaveMapperState,
    warehouseState: WarehouseSwarmState,
    sumoState: SumoArenaState,
    skyCraneState: SkyCraneState,
    slamState: SlamState,
    visionState: VisionSorterState,
    swarmBoidsState: SwarmBoidsState,
    hexapodState: HexapodGaitState,
    qLearningState: QLearningMazeState,
    softGripperState: SoftGripperState,
    kalmanState: KalmanTrackerState,
    purePursuitState: CanyonRacerState,
    behaviorTreeState: BehaviorTreeState,
    rovState: UnderwaterRovState,
    activeScorecard: RunScorecard?,
    onBack: () -> Unit,
    onReset: () -> Unit,
    onOpenUpgrades: () -> Unit,
    onToggleRobotBrain: () -> Unit,
    onToggleSensorDisturbance: () -> Unit,
    onSendLabControl: (LabControlInput) -> Unit,
    onArmTapTarget: (Float, Float) -> Unit,
    onArmManualAngles: (Float, Float) -> Unit,
    onArmToggleElbow: () -> Unit,
    onArmToggleGripper: () -> Unit,
    onCaveAlphaChange: (Float) -> Unit,
    onCaveDriveChange: (Float, Float) -> Unit,
    onWarehouseWeightChange: (Float) -> Unit,
    onWarehouseMarginChange: (Int) -> Unit,
    onWarehouseRunPlanner: () -> Unit,
    onWarehouseSpawnForklift: () -> Unit,
    onSumoSpinSpeed: (Float) -> Unit,
    onSumoChargeDist: (Float) -> Unit,
    onSumoRetreatDuration: (Float) -> Unit,
    onPidModeChange: (PidControlMode) -> Unit,
    onPidGainsChange: (Float, Float, Float) -> Unit,
    onPidToggleLpf: () -> Unit,
    onPidManualThrust: (Float) -> Unit,
    onPidTargetAlt: (Float) -> Unit
) {
    BackHandler(onBack = onBack)

    val activeRenderState: LabRenderState = when (lab) {
        LabType.ROBO_ARM -> roboArmState
        LabType.CAVE_MAPPER -> caveMapperState
        LabType.WAREHOUSE_SWARM -> warehouseState
        LabType.SUMO_ARENA -> sumoState
        LabType.SKY_CRANE -> skyCraneState
        LabType.DISASTER_SCOUT -> slamState
        LabType.AGRIBOT_SORTER -> visionState
        LabType.REEF_PATROL -> swarmBoidsState
        LabType.VOLCANO_HEXAPOD -> hexapodState
        LabType.MICROMOUSE_QL -> qLearningState
        LabType.DEEPSEA_SOFT_GRIPPER -> softGripperState
        LabType.ORBITAL_DEBRIS -> kalmanState
        LabType.CANYON_RACER -> purePursuitState
        LabType.MEDBOT_DISPATCH -> behaviorTreeState
        LabType.AQUANAUT_ROV -> rovState
    }

    Scaffold(
        containerColor = BlueprintMidnight,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LabTopBar(
                lab = lab,
                batteryPct = activeRenderState.batteryPct,
                hasAccelerometer = hasAccelerometer,
                sensorDisturbanceEnabled = sensorDisturbanceEnabled,
                onBack = onBack,
                onReset = onReset,
                onOpenUpgrades = onOpenUpgrades,
                onToggleSensor = onToggleSensorDisturbance
            )

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 720.dp

                val canvasContent: @Composable (Modifier) -> Unit = { mod ->
                    LabCanvasArea(
                        lab = lab,
                        showRobotBrain = showRobotBrain,
                        roboArmState = roboArmState,
                        caveMapperState = caveMapperState,
                        warehouseState = warehouseState,
                        sumoState = sumoState,
                        skyCraneState = skyCraneState,
                        slamState = slamState,
                        visionState = visionState,
                        swarmBoidsState = swarmBoidsState,
                        hexapodState = hexapodState,
                        qLearningState = qLearningState,
                        softGripperState = softGripperState,
                        kalmanState = kalmanState,
                        purePursuitState = purePursuitState,
                        behaviorTreeState = behaviorTreeState,
                        rovState = rovState,
                        onArmTapTarget = onArmTapTarget,
                        modifier = mod
                    )
                }

                val controlsContent: @Composable (Modifier) -> Unit = { mod ->
                    LabControlDeckCard(
                        lab = lab,
                        statusMsg = activeRenderState.statusMessage,
                        showRobotBrain = showRobotBrain,
                        brainLines = activeRenderState.brainLines,
                        roboArmState = roboArmState,
                        caveMapperState = caveMapperState,
                        warehouseState = warehouseState,
                        sumoState = sumoState,
                        skyCraneState = skyCraneState,
                        slamState = slamState,
                        visionState = visionState,
                        swarmBoidsState = swarmBoidsState,
                        hexapodState = hexapodState,
                        qLearningState = qLearningState,
                        softGripperState = softGripperState,
                        kalmanState = kalmanState,
                        purePursuitState = purePursuitState,
                        behaviorTreeState = behaviorTreeState,
                        rovState = rovState,
                        onToggleRobotBrain = onToggleRobotBrain,
                        onSendLabControl = onSendLabControl,
                        onArmManualAngles = onArmManualAngles,
                        onArmToggleElbow = onArmToggleElbow,
                        onArmToggleGripper = onArmToggleGripper,
                        onCaveAlphaChange = onCaveAlphaChange,
                        onCaveDriveChange = onCaveDriveChange,
                        onWarehouseWeightChange = onWarehouseWeightChange,
                        onWarehouseMarginChange = onWarehouseMarginChange,
                        onWarehouseRunPlanner = onWarehouseRunPlanner,
                        onWarehouseSpawnForklift = onWarehouseSpawnForklift,
                        onSumoSpinSpeed = onSumoSpinSpeed,
                        onSumoChargeDist = onSumoChargeDist,
                        onSumoRetreatDuration = onSumoRetreatDuration,
                        onPidModeChange = onPidModeChange,
                        onPidGainsChange = onPidGainsChange,
                        onPidToggleLpf = onPidToggleLpf,
                        onPidManualThrust = onPidManualThrust,
                        onPidTargetAlt = onPidTargetAlt,
                        modifier = mod
                    )
                }

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        canvasContent(Modifier.weight(1.25f).fillMaxHeight())
                        controlsContent(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        canvasContent(Modifier.fillMaxWidth().weight(0.50f))
                        controlsContent(Modifier.fillMaxWidth().weight(0.50f))
                    }
                }
            }
        }
    }

    if (activeScorecard != null) {
        ScorecardDialog(
            scorecard = activeScorecard,
            onRetry = onReset,
            onExitToHub = onBack
        )
    }
}

@Composable
private fun LabTopBar(
    lab: LabType,
    batteryPct: Float,
    hasAccelerometer: Boolean,
    sensorDisturbanceEnabled: Boolean,
    onBack: () -> Unit,
    onReset: () -> Unit,
    onOpenUpgrades: () -> Unit,
    onToggleSensor: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("lab_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Hub", tint = TextPrimary)
            }
            Column {
                Text(lab.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${lab.numberLabel} • ${lab.pillar}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(shape = RoundedCornerShape(8.dp), color = BlueprintSurfaceHigh, border = BorderStroke(1.dp, BlueprintOutline)) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Filled.BatteryChargingFull, contentDescription = "Battery", tint = if (batteryPct > 30f) EmeraldOptimal else SignalCrimson, modifier = Modifier.size(14.dp))
                    Text("${batteryPct.toInt()}%", style = MaterialTheme.typography.labelMedium, color = if (batteryPct > 30f) TextPrimary else SignalCrimson)
                }
            }

            if (hasAccelerometer) {
                IconButton(onClick = onToggleSensor, modifier = Modifier.testTag("lab_sensor_toggle")) {
                    Icon(Icons.Filled.Sensors, contentDescription = "Toggle Physical Accelerometer Disturbance", tint = if (sensorDisturbanceEnabled) IndustrialAmber else TextSecondary)
                }
            }

            IconButton(onClick = onOpenUpgrades, modifier = Modifier.testTag("lab_upgrades_button")) {
                Icon(Icons.Filled.Build, contentDescription = "Hardware Upgrades", tint = IndustrialAmber)
            }

            IconButton(onClick = onReset, modifier = Modifier.testTag("lab_reset_button")) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reset Lab Simulation", tint = ElectricCyan)
            }
        }
    }
}

@Composable
private fun LabCanvasArea(
    lab: LabType,
    showRobotBrain: Boolean,
    roboArmState: RoboArmState,
    caveMapperState: CaveMapperState,
    warehouseState: WarehouseSwarmState,
    sumoState: SumoArenaState,
    skyCraneState: SkyCraneState,
    slamState: SlamState,
    visionState: VisionSorterState,
    swarmBoidsState: SwarmBoidsState,
    hexapodState: HexapodGaitState,
    qLearningState: QLearningMazeState,
    softGripperState: SoftGripperState,
    kalmanState: KalmanTrackerState,
    purePursuitState: CanyonRacerState,
    behaviorTreeState: BehaviorTreeState,
    rovState: UnderwaterRovState,
    onArmTapTarget: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    when (lab) {
        LabType.ROBO_ARM -> RoboArmCanvas(roboArmState, onArmTapTarget, modifier)
        LabType.CAVE_MAPPER -> CaveMapperCanvas(caveMapperState, modifier)
        LabType.WAREHOUSE_SWARM -> WarehouseSwarmCanvas(warehouseState, modifier)
        LabType.SUMO_ARENA -> SumoArenaCanvas(sumoState, modifier)
        LabType.SKY_CRANE -> SkyCraneCanvas(skyCraneState, modifier)
        LabType.DISASTER_SCOUT -> SlamScoutCanvas(slamState, showRobotBrain, modifier)
        LabType.AGRIBOT_SORTER -> VisionSorterCanvas(visionState, showRobotBrain, modifier)
        LabType.REEF_PATROL -> SwarmBoidsCanvas(swarmBoidsState, showRobotBrain, modifier)
        LabType.VOLCANO_HEXAPOD -> HexapodGaitCanvas(hexapodState, showRobotBrain, modifier)
        LabType.MICROMOUSE_QL -> QLearningMazeCanvas(qLearningState, showRobotBrain, modifier)
        LabType.DEEPSEA_SOFT_GRIPPER -> SoftGripperCanvas(softGripperState, showRobotBrain, modifier)
        LabType.ORBITAL_DEBRIS -> KalmanTrackerCanvas(kalmanState, showRobotBrain, modifier)
        LabType.CANYON_RACER -> PurePursuitCanvas(purePursuitState, showRobotBrain, modifier)
        LabType.MEDBOT_DISPATCH -> BehaviorTreeCanvas(behaviorTreeState, showRobotBrain, modifier)
        LabType.AQUANAUT_ROV -> UnderwaterRovCanvas(rovState, showRobotBrain, modifier)
    }
}

@Composable
private fun LabControlDeckCard(
    lab: LabType,
    statusMsg: String,
    showRobotBrain: Boolean,
    brainLines: List<String>,
    roboArmState: RoboArmState,
    caveMapperState: CaveMapperState,
    warehouseState: WarehouseSwarmState,
    sumoState: SumoArenaState,
    skyCraneState: SkyCraneState,
    slamState: SlamState,
    visionState: VisionSorterState,
    swarmBoidsState: SwarmBoidsState,
    hexapodState: HexapodGaitState,
    qLearningState: QLearningMazeState,
    softGripperState: SoftGripperState,
    kalmanState: KalmanTrackerState,
    purePursuitState: CanyonRacerState,
    behaviorTreeState: BehaviorTreeState,
    rovState: UnderwaterRovState,
    onToggleRobotBrain: () -> Unit,
    onSendLabControl: (LabControlInput) -> Unit,
    onArmManualAngles: (Float, Float) -> Unit,
    onArmToggleElbow: () -> Unit,
    onArmToggleGripper: () -> Unit,
    onCaveAlphaChange: (Float) -> Unit,
    onCaveDriveChange: (Float, Float) -> Unit,
    onWarehouseWeightChange: (Float) -> Unit,
    onWarehouseMarginChange: (Int) -> Unit,
    onWarehouseRunPlanner: () -> Unit,
    onWarehouseSpawnForklift: () -> Unit,
    onSumoSpinSpeed: (Float) -> Unit,
    onSumoChargeDist: (Float) -> Unit,
    onSumoRetreatDuration: (Float) -> Unit,
    onPidModeChange: (PidControlMode) -> Unit,
    onPidGainsChange: (Float, Float, Float) -> Unit,
    onPidToggleLpf: () -> Unit,
    onPidManualThrust: (Float) -> Unit,
    onPidTargetAlt: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BlueprintSurface,
        border = BorderStroke(1.dp, BlueprintOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                FilterChip(
                    selected = showRobotBrain,
                    onClick = onToggleRobotBrain,
                    leadingIcon = { Icon(Icons.Filled.Psychology, contentDescription = "View Robot Brain", modifier = Modifier.size(16.dp)) },
                    label = { Text("Robot Brain", style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VioletLogic.copy(alpha = 0.22f),
                        selectedLabelColor = VioletLogic,
                        selectedLeadingIconColor = VioletLogic
                    ),
                    modifier = Modifier.testTag("robot_brain_toggle")
                )
            }

            AnimatedVisibility(visible = showRobotBrain) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BlueprintMidnight, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    brainLines.forEach { line ->
                        Text("> $line", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    }
                }
            }

            when (lab) {
                LabType.ROBO_ARM -> RoboArmControls(roboArmState, onArmToggleElbow, onArmToggleGripper, onArmManualAngles)
                LabType.CAVE_MAPPER -> CaveMapperControls(caveMapperState, onCaveAlphaChange, onCaveDriveChange)
                LabType.WAREHOUSE_SWARM -> WarehouseSwarmControls(warehouseState, onWarehouseWeightChange, onWarehouseMarginChange, onWarehouseRunPlanner, onWarehouseSpawnForklift)
                LabType.SUMO_ARENA -> SumoArenaControls(sumoState, onSumoSpinSpeed, onSumoChargeDist, onSumoRetreatDuration)
                LabType.SKY_CRANE -> SkyCraneControls(skyCraneState, onPidModeChange, onPidGainsChange, onPidToggleLpf, onPidManualThrust, onPidTargetAlt)
                LabType.DISASTER_SCOUT -> SlamScoutControls(slamState, onSendLabControl)
                LabType.AGRIBOT_SORTER -> VisionSorterControls(visionState, onSendLabControl)
                LabType.REEF_PATROL -> SwarmBoidsControls(swarmBoidsState, onSendLabControl)
                LabType.VOLCANO_HEXAPOD -> HexapodGaitControls(hexapodState, onSendLabControl)
                LabType.MICROMOUSE_QL -> QLearningMazeControls(qLearningState, onSendLabControl)
                LabType.DEEPSEA_SOFT_GRIPPER -> SoftGripperControls(softGripperState, onSendLabControl)
                LabType.ORBITAL_DEBRIS -> KalmanTrackerControls(kalmanState, onSendLabControl)
                LabType.CANYON_RACER -> PurePursuitControls(purePursuitState, onSendLabControl)
                LabType.MEDBOT_DISPATCH -> BehaviorTreeControls(behaviorTreeState, onSendLabControl)
                LabType.AQUANAUT_ROV -> UnderwaterRovControls(rovState, onSendLabControl)
            }
        }
    }
}
