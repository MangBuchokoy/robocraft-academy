package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.model.LabType
import com.example.ui.components.HardwareUpgradeSheet
import com.example.ui.screens.HubScreen
import com.example.ui.screens.LabPlayScreen
import com.example.ui.theme.RoboCraftTheme
import com.example.viewmodel.RoboCraftViewModel

private const val ROUTE_HUB = "hub"
private const val ROUTE_LAB = "lab/{labType}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            RoboCraftTheme {
                RoboCraftApp()
            }
        }
    }
}

@Composable
fun RoboCraftApp(
    viewModel: RoboCraftViewModel = viewModel()
) {
    val navController = rememberNavController()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val activeLab by viewModel.activeLab.collectAsStateWithLifecycle()
    val showRobotBrain by viewModel.showRobotBrain.collectAsStateWithLifecycle()
    val sensorDisturbanceEnabled by viewModel.sensorDisturbanceEnabled.collectAsStateWithLifecycle()
    val upgradeToast by viewModel.upgradeToast.collectAsStateWithLifecycle()

    val roboArmState by viewModel.roboArmState.collectAsStateWithLifecycle()
    val caveMapperState by viewModel.caveMapperState.collectAsStateWithLifecycle()
    val warehouseState by viewModel.warehouseState.collectAsStateWithLifecycle()
    val sumoState by viewModel.sumoState.collectAsStateWithLifecycle()
    val skyCraneState by viewModel.skyCraneState.collectAsStateWithLifecycle()
    val slamState by viewModel.slamState.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val swarmBoidsState by viewModel.swarmBoidsState.collectAsStateWithLifecycle()
    val hexapodState by viewModel.hexapodState.collectAsStateWithLifecycle()
    val qLearningState by viewModel.qLearningState.collectAsStateWithLifecycle()
    val softGripperState by viewModel.softGripperState.collectAsStateWithLifecycle()
    val kalmanState by viewModel.kalmanState.collectAsStateWithLifecycle()
    val purePursuitState by viewModel.purePursuitState.collectAsStateWithLifecycle()
    val behaviorTreeState by viewModel.behaviorTreeState.collectAsStateWithLifecycle()
    val rovState by viewModel.rovState.collectAsStateWithLifecycle()
    val activeScorecard by viewModel.activeScorecard.collectAsStateWithLifecycle()

    var showUpgradeSheet by remember { mutableStateOf(false) }

    DisposableEffect(sensorDisturbanceEnabled, activeLab) {
        if (sensorDisturbanceEnabled && activeLab != null && viewModel.feedbackManager.hasAccelerometer) {
            viewModel.feedbackManager.startAccelerometer { lateralG, verticalShakeG ->
                viewModel.onAccelerometerSample(lateralG, verticalShakeG)
            }
        } else {
            viewModel.feedbackManager.stopAccelerometer()
        }
        onDispose {
            viewModel.feedbackManager.stopAccelerometer()
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_HUB
    ) {
        composable(ROUTE_HUB) {
            HubScreen(
                progress = progress,
                onSelectLab = { lab ->
                    viewModel.enterLab(lab)
                    navController.navigate("lab/${lab.routeKey}") {
                        launchSingleTop = true
                    }
                },
                onOpenUpgrades = {
                    viewModel.clearUpgradeToast()
                    showUpgradeSheet = true
                }
            )
        }

        composable(
            route = ROUTE_LAB,
            arguments = listOf(navArgument("labType") { type = NavType.StringType })
        ) { backStackEntry ->
            val lab = LabType.fromRouteKey(backStackEntry.arguments?.getString("labType"))
            LabPlayScreen(
                lab = lab,
                showRobotBrain = showRobotBrain,
                sensorDisturbanceEnabled = sensorDisturbanceEnabled,
                hasAccelerometer = viewModel.feedbackManager.hasAccelerometer,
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
                activeScorecard = activeScorecard,
                onBack = {
                    viewModel.exitLab()
                    navController.popBackStack()
                },
                onReset = { viewModel.resetLab(lab) },
                onOpenUpgrades = {
                    viewModel.clearUpgradeToast()
                    showUpgradeSheet = true
                },
                onToggleRobotBrain = viewModel::toggleRobotBrain,
                onToggleSensorDisturbance = viewModel::toggleSensorDisturbance,
                onSendLabControl = viewModel::sendLabControl,
                onArmTapTarget = viewModel::setArmTargetPoint,
                onArmManualAngles = viewModel::setArmManualAngles,
                onArmToggleElbow = viewModel::toggleArmElbow,
                onArmToggleGripper = viewModel::toggleArmGripper,
                onCaveAlphaChange = viewModel::setCaveAlpha,
                onCaveDriveChange = viewModel::setCaveDrive,
                onWarehouseWeightChange = viewModel::setHeuristicWeight,
                onWarehouseMarginChange = viewModel::setSafetyMargin,
                onWarehouseRunPlanner = viewModel::runWarehousePlanner,
                onWarehouseSpawnForklift = viewModel::spawnForklift,
                onSumoSpinSpeed = viewModel::setSumoSpinSpeed,
                onSumoChargeDist = viewModel::setSumoChargeDist,
                onSumoRetreatDuration = viewModel::setSumoRetreatDuration,
                onPidModeChange = viewModel::setPidMode,
                onPidGainsChange = viewModel::setPidGains,
                onPidToggleLpf = viewModel::togglePidLpf,
                onPidManualThrust = viewModel::setManualThrust,
                onPidTargetAlt = viewModel::setTargetAltitude
            )
        }
    }

    if (showUpgradeSheet) {
        HardwareUpgradeSheet(
            progress = progress,
            toastMessage = upgradeToast,
            onPurchaseUpgrade = viewModel::purchaseUpgrade,
            onDismiss = {
                viewModel.clearUpgradeToast()
                showUpgradeSheet = false
            }
        )
    }
}
