package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.LabControlInput
import com.example.model.BehaviorTreeState
import com.example.model.CanyonRacerState
import com.example.model.HexapodGaitState
import com.example.model.KalmanTrackerState
import com.example.model.QLearningMazeState
import com.example.model.SlamState
import com.example.model.SoftGripperState
import com.example.model.SwarmBoidsState
import com.example.model.UnderwaterRovState
import com.example.model.VisionSorterState
import com.example.ui.theme.BlueprintMidnight
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VioletLogic

@Composable
fun SlamScoutControls(
    state: SlamState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "LiDAR Confidence Threshold: ${"%.2f".format(state.confidenceThreshold)}",
            value = state.confidenceThreshold,
            range = 0.50f..0.92f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.SlamConfidence(it)) }
        )
        SliderRow6To15(
            label = "Return-to-Base Battery Margin: ${state.rtbBatteryThreshold.toInt()}%",
            value = state.rtbBatteryThreshold,
            range = 10f..45f,
            accent = EmeraldOptimal,
            onValueChange = { onInput(LabControlInput.SlamRtbBattery(it)) }
        )
    }
}

@Composable
fun VisionSorterControls(
    state: VisionSorterState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Hue Min (${state.hueMinDeg.toInt()}°)",
            value = state.hueMinDeg,
            range = 0f..140f,
            accent = SignalCrimson,
            onValueChange = { onInput(LabControlInput.VisionHueRange(it, state.hueMaxDeg)) }
        )
        SliderRow6To15(
            label = "Hue Max (${state.hueMaxDeg.toInt()}°)",
            value = state.hueMaxDeg,
            range = 10f..180f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.VisionHueRange(state.hueMinDeg, it)) }
        )
        SliderRow6To15(
            label = "Saturation Min (${"%.2f".format(state.saturationMin)})",
            value = state.saturationMin,
            range = 0.1f..0.95f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.VisionSaturation(it)) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.FilterAlt, contentDescription = null, tint = VioletLogic, modifier = Modifier.size(16.dp))
                Text("Median Filter", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Switch(
                    checked = state.medianFilterEnabled,
                    onCheckedChange = { onInput(LabControlInput.VisionToggleMedian) },
                    colors = SwitchDefaults.colors(checkedThumbColor = BlueprintMidnight, checkedTrackColor = VioletLogic)
                )
            }
            Button(
                onClick = { onInput(LabControlInput.VisionTriggerDiverter) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldOptimal, contentColor = BlueprintMidnight),
                modifier = Modifier.testTag("vision_divert_button")
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Divert Gate", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SwarmBoidsControls(
    state: SwarmBoidsState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SliderRow6To15(
            label = "Separation: ${"%.2f".format(state.separationWeight)}",
            value = state.separationWeight,
            range = 0f..3f,
            accent = SignalCrimson,
            onValueChange = { onInput(LabControlInput.SwarmWeights(it, state.alignmentWeight, state.cohesionWeight)) }
        )
        SliderRow6To15(
            label = "Alignment: ${"%.2f".format(state.alignmentWeight)}",
            value = state.alignmentWeight,
            range = 0f..3f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.SwarmWeights(state.separationWeight, it, state.cohesionWeight)) }
        )
        SliderRow6To15(
            label = "Cohesion: ${"%.2f".format(state.cohesionWeight)}",
            value = state.cohesionWeight,
            range = 0f..3f,
            accent = EmeraldOptimal,
            onValueChange = { onInput(LabControlInput.SwarmWeights(state.separationWeight, state.alignmentWeight, it)) }
        )
        SliderRow6To15(
            label = "Radio Mesh Range: ${"%.2f".format(state.radioRange)}",
            value = state.radioRange,
            range = 0.10f..0.55f,
            accent = VioletLogic,
            onValueChange = { onInput(LabControlInput.SwarmRadioRange(it)) }
        )
    }
}

@Composable
fun HexapodGaitControls(
    state: HexapodGaitState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Gait Phase Offset (Wave ↔ Tripod): ${"%.2f".format(state.gaitPhaseOffset)}",
            value = state.gaitPhaseOffset,
            range = 0.15f..0.65f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.HexapodGait(it, state.stepHeight, state.strideFrequency)) }
        )
        SliderRow6To15(
            label = "Step Height: ${"%.2f".format(state.stepHeight)}",
            value = state.stepHeight,
            range = 0.15f..1.0f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.HexapodGait(state.gaitPhaseOffset, it, state.strideFrequency)) }
        )
        SliderRow6To15(
            label = "Stride Frequency: ${"%.2f".format(state.strideFrequency)} Hz",
            value = state.strideFrequency,
            range = 0.4f..3.2f,
            accent = EmeraldOptimal,
            onValueChange = { onInput(LabControlInput.HexapodGait(state.gaitPhaseOffset, state.stepHeight, it)) }
        )
    }
}

@Composable
fun QLearningMazeControls(
    state: QLearningMazeState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Learning Rate α: ${"%.2f".format(state.alpha)}",
            value = state.alpha,
            range = 0.05f..0.95f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.QLearningParams(it, state.gamma, state.epsilon)) }
        )
        SliderRow6To15(
            label = "Discount γ: ${"%.2f".format(state.gamma)}",
            value = state.gamma,
            range = 0.50f..0.99f,
            accent = EmeraldOptimal,
            onValueChange = { onInput(LabControlInput.QLearningParams(state.alpha, it, state.epsilon)) }
        )
        SliderRow6To15(
            label = "Exploration ε: ${"%.2f".format(state.epsilon)}",
            value = state.epsilon,
            range = 0.0f..0.90f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.QLearningParams(state.alpha, state.gamma, it)) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = state.fastTraining10x,
                onClick = { onInput(LabControlInput.QLearningToggleSpeed) },
                leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (state.fastTraining10x) "10x Speed" else "1x Speed") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                    selectedLabelColor = ElectricCyan
                ),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onInput(LabControlInput.QLearningResetTable) },
                border = BorderStroke(1.dp, SignalCrimson),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCrimson),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset Q-Table")
            }
        }
    }
}

@Composable
fun SoftGripperControls(
    state: SoftGripperState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Air Pressure: ${state.airPressureKpa.toInt()} kPa",
            value = state.airPressureKpa,
            range = 10f..110f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.SoftGripperParams(it, state.valvePulseWidth, state.elastomerStiffness)) }
        )
        SliderRow6To15(
            label = "Valve Pulse Width: ${"%.2f".format(state.valvePulseWidth)}",
            value = state.valvePulseWidth,
            range = 0.15f..1.0f,
            accent = VioletLogic,
            onValueChange = { onInput(LabControlInput.SoftGripperParams(state.airPressureKpa, it, state.elastomerStiffness)) }
        )
        SliderRow6To15(
            label = "Elastomer Stiffness: ${"%.2f".format(state.elastomerStiffness)}",
            value = state.elastomerStiffness,
            range = 0.15f..0.95f,
            accent = EmeraldOptimal,
            onValueChange = { onInput(LabControlInput.SoftGripperParams(state.airPressureKpa, state.valvePulseWidth, it)) }
        )
    }
}

@Composable
fun KalmanTrackerControls(
    state: KalmanTrackerState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Process Noise Q: ${"%.3f".format(state.processNoiseQ)}",
            value = state.processNoiseQ,
            range = 0.001f..0.12f,
            accent = VioletLogic,
            onValueChange = { onInput(LabControlInput.KalmanNoiseParams(it, state.measurementNoiseR)) }
        )
        SliderRow6To15(
            label = "Measurement Noise R: ${"%.3f".format(state.measurementNoiseR)}",
            value = state.measurementNoiseR,
            range = 0.005f..0.15f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.KalmanNoiseParams(state.processNoiseQ, it)) }
        )
        Button(
            onClick = { onInput(LabControlInput.KalmanLaunchIntercept) },
            enabled = !state.interceptorActive && state.attemptsLeft > 0,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOptimal, contentColor = BlueprintMidnight),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kalman_launch_button")
        ) {
            Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (state.interceptorActive) "Interceptor In Flight..." else "Launch Intercept (${state.attemptsLeft} left)",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PurePursuitControls(
    state: CanyonRacerState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Lookahead Distance Ld: ${"%.2f".format(state.lookaheadDist)}m",
            value = state.lookaheadDist,
            range = 0.05f..0.34f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.PurePursuitParams(it, state.targetCruiseSpeed)) }
        )
        SliderRow6To15(
            label = "Target Cruise Speed: ${"%.2f".format(state.targetCruiseSpeed)} m/s",
            value = state.targetCruiseSpeed,
            range = 0.10f..0.45f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.PurePursuitParams(state.lookaheadDist, it)) }
        )
    }
}

@Composable
fun BehaviorTreeControls(
    state: BehaviorTreeState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow6To15(
            label = "Emergency Priority Weight: ${"%.1f".format(state.emergencyPriorityWeight)}x",
            value = state.emergencyPriorityWeight,
            range = 1.0f..5.0f,
            accent = SignalCrimson,
            onValueChange = { onInput(LabControlInput.BehaviorTreeParams(it, state.lowBatteryThreshold, state.distanceBidPenalty)) }
        )
        SliderRow6To15(
            label = "Low-Battery Return Threshold: ${state.lowBatteryThreshold.toInt()}%",
            value = state.lowBatteryThreshold,
            range = 10f..45f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.BehaviorTreeParams(state.emergencyPriorityWeight, it, state.distanceBidPenalty)) }
        )
        SliderRow6To15(
            label = "Distance Bidding Penalty: ${"%.1f".format(state.distanceBidPenalty)}",
            value = state.distanceBidPenalty,
            range = 0.2f..3.0f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.BehaviorTreeParams(state.emergencyPriorityWeight, state.lowBatteryThreshold, it)) }
        )
    }
}

@Composable
fun UnderwaterRovControls(
    state: UnderwaterRovState,
    onInput: (LabControlInput) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SliderRow6To15(
            label = "Ballast Tank Trim (Buoyancy): ${"%.2f".format(state.ballastTrim)}",
            value = state.ballastTrim,
            range = 0f..1f,
            accent = EmeraldOptimal,
            onValueChange = { onInput(LabControlInput.RovControls(it, state.thrusterAngleDeg, state.currentFeedforwardGain, state.manualThrottle)) }
        )
        SliderRow6To15(
            label = "Thruster Vector Angle: ${state.thrusterAngleDeg.toInt()}°",
            value = state.thrusterAngleDeg,
            range = -90f..90f,
            accent = ElectricCyan,
            onValueChange = { onInput(LabControlInput.RovControls(state.ballastTrim, it, state.currentFeedforwardGain, state.manualThrottle)) }
        )
        SliderRow6To15(
            label = "Throttle: ${(state.manualThrottle * 100).toInt()}%",
            value = state.manualThrottle,
            range = 0f..1f,
            accent = IndustrialAmber,
            onValueChange = { onInput(LabControlInput.RovControls(state.ballastTrim, state.thrusterAngleDeg, state.currentFeedforwardGain, it)) }
        )
        SliderRow6To15(
            label = "Current Feedforward Gain: ${"%.2f".format(state.currentFeedforwardGain)}",
            value = state.currentFeedforwardGain,
            range = 0f..1.5f,
            accent = VioletLogic,
            onValueChange = { onInput(LabControlInput.RovControls(state.ballastTrim, state.thrusterAngleDeg, it, state.manualThrottle)) }
        )
    }
}

@Composable
private fun SliderRow6To15(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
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
            modifier = Modifier.height(32.dp)
        )
    }
}
