package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.PlayerProgress
import com.example.model.RunScorecard
import com.example.model.UpgradeType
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HardwareUpgradeSheet(
    progress: PlayerProgress,
    toastMessage: String?,
    onPurchaseUpgrade: (UpgradeType) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BlueprintSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hardware Upgrade Bay",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Spend Scrap Bolts to boost all 5 robotics labs",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IndustrialAmber.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, IndustrialAmber)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = "Scrap Bolts",
                            tint = IndustrialAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${progress.scrapBolts} Bolts",
                            style = MaterialTheme.typography.labelLarge,
                            color = IndustrialAmber
                        )
                    }
                }
            }

            if (toastMessage != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElectricCyan.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = toastMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            UpgradeType.entries.forEach { upgrade ->
                val level = progress.levelOf(upgrade)
                val maxed = level >= upgrade.maxLevel
                val cost = upgrade.costForNextLevel(level)
                val canAfford = !maxed && progress.scrapBolts >= cost

                UpgradeItemCard(
                    upgrade = upgrade,
                    level = level,
                    cost = cost,
                    maxed = maxed,
                    canAfford = canAfford,
                    onUpgrade = { onPurchaseUpgrade(upgrade) }
                )
            }
        }
    }
}

@Composable
private fun UpgradeItemCard(
    upgrade: UpgradeType,
    level: Int,
    cost: Int,
    maxed: Boolean,
    canAfford: Boolean,
    onUpgrade: () -> Unit
) {
    val icon: ImageVector = when (upgrade) {
        UpgradeType.PRECISION_ENCODERS -> Icons.Filled.SettingsInputComponent
        UpgradeType.LONG_RANGE_LIDAR -> Icons.Filled.Radar
        UpgradeType.HIGH_TORQUE_SERVOS -> Icons.Filled.PrecisionManufacturing
        UpgradeType.LOW_NOISE_IMU -> Icons.Filled.Speed
        UpgradeType.NEURAL_COMPUTE_CORE -> Icons.Filled.Memory
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = BlueprintSurfaceHigh),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BlueprintOutline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = upgrade.title,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = upgrade.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = upgrade.effectLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldOptimal
                        )
                    }
                }

                Button(
                    onClick = onUpgrade,
                    enabled = canAfford,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (maxed) EmeraldOptimal.copy(alpha = 0.2f) else IndustrialAmber,
                        contentColor = BlueprintMidnight,
                        disabledContainerColor = BlueprintOutline.copy(alpha = 0.4f),
                        disabledContentColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("upgrade_${upgrade.key}")
                ) {
                    Text(
                        text = if (maxed) "MAX" else "$cost ⚙",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = upgrade.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            // 5-pip level bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..upgrade.maxLevel) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i <= level) ElectricCyan else BlueprintMidnight)
                            .border(0.5.dp, BlueprintOutline, RoundedCornerShape(3.dp))
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Lv $level/${upgrade.maxLevel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun ScorecardDialog(
    scorecard: RunScorecard,
    onRetry: () -> Unit,
    onExitToHub: () -> Unit
) {
    Dialog(onDismissRequest = onExitToHub) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BlueprintSurface,
            border = androidx.compose.foundation.BorderStroke(
                1.5.dp,
                if (scorecard.passed) EmeraldOptimal else SignalCrimson
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (scorecard.passed) "SIMULATION PASSED" else "MISSION INCOMPLETE",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (scorecard.passed) EmeraldOptimal else SignalCrimson
                )
                Text(
                    text = scorecard.labType.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )

                // Stars Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 1..3) {
                        val filled = i <= scorecard.starsEarned
                        Icon(
                            imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Star $i",
                            tint = if (filled) IndustrialAmber else TextSecondary.copy(alpha = 0.4f),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // 3-Metric Breakdown
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScoreMetricBar("Accuracy", scorecard.accuracyPct, ElectricCyan)
                    ScoreMetricBar("Safety / Stability", scorecard.safetyPct, EmeraldOptimal)
                    ScoreMetricBar("Battery Efficiency", scorecard.batteryPct, IndustrialAmber)
                }

                // Bolts & Overall
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BlueprintSurfaceHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grade: ${scorecard.overallPct}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "Earned Bolts",
                                tint = IndustrialAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "+${scorecard.boltsEarned} Scrap Bolts",
                                style = MaterialTheme.typography.labelLarge,
                                color = IndustrialAmber
                            )
                        }
                    }
                }

                if (scorecard.newlyUnlockedBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IndustrialAmber.copy(alpha = 0.16f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, IndustrialAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Badge Unlocked",
                                tint = IndustrialAmber
                            )
                            Text(
                                text = "Badge Unlocked: ${scorecard.newlyUnlockedBadge}",
                                style = MaterialTheme.typography.labelLarge,
                                color = IndustrialAmber
                            )
                        }
                    }
                }

                Text(
                    text = scorecard.summaryMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExitToHub,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scorecard_hub_button")
                    ) {
                        Text("Academy Hub")
                    }
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = BlueprintMidnight
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scorecard_retry_button")
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Again")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreMetricBar(label: String, pct: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(text = "$pct%", style = MaterialTheme.typography.labelMedium, color = color)
        }
        LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = BlueprintMidnight
        )
    }
}
