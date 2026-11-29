package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CaveMapperState
import com.example.model.PidControlMode
import com.example.model.PlannerPhase
import com.example.model.RoboArmState
import com.example.model.SkyCraneState
import com.example.model.SumoArenaState
import com.example.model.WarehouseSwarmState
import com.example.ui.theme.BlueprintMidnight
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurfaceHigh
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletLogic

@Composable
fun RoboArmControls(
    state: RoboArmState,
    onToggleElbow: () -> Unit,
    onToggleGripper: () -> Unit,
    onSetManualAngles: (Float, Float) -> Unit
) {
    val deg1 = Math.toDegrees(state.theta1Rad.toDouble()).toFloat()
    val deg2 = Math.toDegrees(state.theta2Rad.toDouble()).toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleElbow,
                border = BorderStroke(1.dp, ElectricCyan),
                modifier = Modifier
                    .weight(1f)
                    .testTag("arm_elbow_toggle")
            ) {
                Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.elbowUp) "Elbow-Up" else "Elbow-Down")
            }

            Button(
                onClick = onToggleGripper,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.gripperClosed) EmeraldOptimal else IndustrialAmber,
                    contentColor = BlueprintMidnight
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("arm_gripper_button")
            ) {
                Icon(Icons.Filled.PanTool, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.gripperClosed) "Release Jaw" else "Clamp Jaw",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        CompactSliderRow(
            label = "Base θ₁ (${deg1.toInt()}°)",
            value = deg1.coerceIn(5f, 175f),
            range = 5f..175f,
            accent = ElectricCyan,
            onValueChange = { onSetManualAngles(it, deg2) }
        )
        CompactSliderRow(
            label = "Elbow θ₂ (${deg2.toInt()}°)",
            value = deg2.coerceIn(-160f, 160f),
            range = -160f..160f,
            accent = IndustrialAmber,
            onValueChange = { onSetManualAngles(deg1, it) }
        )
    }
}

@Composable
fun CaveMapperControls(
    state: CaveMapperState,
    onAlphaChange: (Float) -> Unit,
    onDriveChange: (throttle: Float, steering: Float) -> Unit
) {
    var autoCruise by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CompactSliderRow(
            label = "Filter α (Odom ↔ LiDAR): ${"%.2f".format(state.alphaTrust)}",
            value = state.alphaTrust,
            range = 0f..1f,
            accent = VioletLogic,
            testTag = "cave_alpha_slider",
            onValueChange = onAlphaChange
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldDriveButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                label = "L",
                onHold = { onDriveChange(if (autoCruise) 0.7f else state.throttle, -1f) },
                onRelease = { onDriveChange(if (autoCruise) 0.7f else 0f, 0f) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("cave_steer_left")
            )
            HoldDriveButton(
                icon = Icons.Filled.ArrowUpward,
                label = "FWD",
                accent = ElectricCyan,
                onHold = { onDriveChange(1f, state.steering) },
                onRelease = { onDriveChange(if (autoCruise) 0.7f else 0f, 0f) },
                modifier = Modifier
                    .weight(1.2f)
                    .testTag("cave_throttle_fwd")
            )
            HoldDriveButton(
                icon = Icons.Filled.ArrowDownward,
                label = "REV",
                accent = IndustrialAmber,
                onHold = {
                    autoCruise = false
                    onDriveChange(-0.75f, state.steering)
                },
                onRelease = { onDriveChange(0f, 0f) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("cave_throttle_rev")
            )
            HoldDriveButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                label = "R",
                onHold = { onDriveChange(if (autoCruise) 0.7f else state.throttle, 1f) },
                onRelease = { onDriveChange(if (autoCruise) 0.7f else 0f, 0f) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("cave_steer_right")
            )
            FilterChip(
                selected = autoCruise,
                onClick = {
                    autoCruise = !autoCruise
                    onDriveChange(if (autoCruise) 0.7f else 0f, 0f)
                },
                label = { Text("Cruise", style = MaterialTheme.typography.labelMedium) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EmeraldOptimal.copy(alpha = 0.22f),
                    selectedLabelColor = EmeraldOptimal
                )
            )
        }
    }
}

@Composable
private fun HoldDriveButton(
    icon: ImageVector,
    label: String,
    accent: Color = TextPrimary,
    onHold: () -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BlueprintSurfaceHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .height(48.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onHold()
                        tryAwaitRelease()
                        onRelease()
                    }
                )
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = accent)
        }
    }
}

@Composable
fun WarehouseSwarmControls(
    state: WarehouseSwarmState,
    onWeightChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onRunPlanner: () -> Unit,
    onSpawnForklift: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CompactSliderRow(
            label = "Heuristic Weight w (f = g + w·h): ${"%.2f".format(state.heuristicWeight)}",
            value = state.heuristicWeight,
            range = 0.5f..4.0f,
            accent = EmeraldOptimal,
            onValueChange = onWeightChange
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Safety Margin",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..2).forEach { margin ->
                    FilterChip(
                        selected = state.safetyMargin == margin,
                        onClick = { onMarginChange(margin) },
                        label = { Text("${margin}x") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onRunPlanner,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldOptimal,
                    contentColor = BlueprintMidnight
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("warehouse_run_planner")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.phase == PlannerPhase.IDLE) "Run Planner" else "Re-Plan A*",
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onSpawnForklift,
                border = BorderStroke(1.dp, IndustrialAmber),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = IndustrialAmber),
                modifier = Modifier
                    .weight(1f)
                    .testTag("warehouse_spawn_forklift")
            ) {
                Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Spawn Forklift")
            }
        }
    }
}

@Composable
fun SumoArenaControls(
    state: SumoArenaState,
    onSpinSpeedChange: (Float) -> Unit,
    onChargeDistChange: (Float) -> Unit,
    onRetreatDurChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SCORE: YOU ${state.playerScore} - ${state.opponentScore} RIVAL",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan
            )
            Text(
                text = "TIME ${"%.1f".format(state.matchTimeLeftSec)}s",
                style = MaterialTheme.typography.labelMedium,
                color = IndustrialAmber
            )
        }

        CompactSliderRow(
            label = "SEARCH Spin Speed: ${"%.1f".format(state.searchSpinSpeed)} rad/s",
            value = state.searchSpinSpeed,
            range = 0.8f..6.0f,
            accent = ElectricCyan,
            onValueChange = onSpinSpeedChange
        )
        CompactSliderRow(
            label = "CHARGE Sonar Trigger: ${"%.2f".format(state.chargeTriggerDist)}m",
            value = state.chargeTriggerDist,
            range = 0.35f..1.35f,
            accent = IndustrialAmber,
            onValueChange = onChargeDistChange
        )
        CompactSliderRow(
            label = "EDGE_RETREAT Hysteresis: ${"%.2f".format(state.retreatDurationSec)}s",
            value = state.retreatDurationSec,
            range = 0.20f..1.20f,
            accent = SignalCrimson,
            onValueChange = onRetreatDurChange
        )
    }
}

@Composable
fun SkyCraneControls(
    state: SkyCraneState,
    onModeChange: (PidControlMode) -> Unit,
    onGainsChange: (kp: Float, ki: Float, kd: Float) -> Unit,
    onToggleLpf: () -> Unit,
    onManualThrustChange: (Float) -> Unit,
    onTargetAltChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Mode switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PidControlMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.controlMode == mode,
                    onClick = { onModeChange(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ElectricCyan
                    )
                )
            }
        }

        // Target altitude quick buttons & pod status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pod Integrity: ${state.podIntegrityPct.toInt()}%  •  Hold: ${"%.1f".format(state.landingHoldSec)}s",
                style = MaterialTheme.typography.labelMedium,
                color = if (state.podIntegrityPct > 65f) EmeraldOptimal else SignalCrimson
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(14f, 35f, 55f).forEach { alt ->
                    OutlinedButton(
                        onClick = { onTargetAltChange(alt) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("${alt.toInt()}m", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        when (state.controlMode) {
            PidControlMode.OPEN_LOOP -> {
                CompactSliderRow(
                    label = "Manual Thrust: ${(state.manualThrust * 100).toInt()}%",
                    value = state.manualThrust,
                    range = 0f..1f,
                    accent = IndustrialAmber,
                    onValueChange = onManualThrustChange
                )
            }
            PidControlMode.BANG_BANG -> {
                Text(
                    text = "Bang-Bang switches max/min thrust on error sign — observe oscillation on oscilloscope!",
                    style = MaterialTheme.typography.bodySmall,
                    color = IndustrialAmber
                )
            }
            PidControlMode.FULL_PID -> {
                CompactSliderRow(
                    label = "Kp (Proportional): ${"%.2f".format(state.kp)}",
                    value = state.kp,
                    range = 0f..6f,
                    accent = ElectricCyan,
                    onValueChange = { onGainsChange(it, state.ki, state.kd) }
                )
                CompactSliderRow(
                    label = "Ki (Integral): ${"%.2f".format(state.ki)}",
                    value = state.ki,
                    range = 0f..2.5f,
                    accent = EmeraldOptimal,
                    onValueChange = { onGainsChange(state.kp, it, state.kd) }
                )
                CompactSliderRow(
                    label = "Kd (Derivative): ${"%.2f".format(state.kd)}",
                    value = state.kd,
                    range = 0f..6f,
                    accent = IndustrialAmber,
                    onValueChange = { onGainsChange(state.kp, state.ki, it) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.FilterAlt, contentDescription = null, tint = VioletLogic, modifier = Modifier.size(16.dp))
                        Text("Derivative Low-Pass Filter (LPF)", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                    Switch(
                        checked = state.useLowPassFilter,
                        onCheckedChange = { onToggleLpf() },
                        colors = SwitchDefaults.colors(checkedThumbColor = BlueprintMidnight, checkedTrackColor = VioletLogic)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String? = null,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = BlueprintOutline
            ),
            modifier = if (testTag != null) Modifier.height(34.dp).testTag(testTag) else Modifier.height(34.dp)
        )
    }
}
