package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LabType
import com.example.model.PlayerProgress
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

private enum class LabTierFilter(val label: String) {
    ALL("All 15 Labs"),
    CORE("Core (1–5)"),
    AUTONOMY("Autonomy & AI (6–10)"),
    ADVANCED("Field & Control (11–15)")
}

@Composable
fun HubScreen(
    progress: PlayerProgress,
    onSelectLab: (LabType) -> Unit,
    onOpenUpgrades: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(LabTierFilter.ALL) }
    val filteredLabs = remember(selectedFilter) {
        when (selectedFilter) {
            LabTierFilter.ALL -> LabType.entries
            LabTierFilter.CORE -> LabType.entries.slice(0..4)
            LabTierFilter.AUTONOMY -> LabType.entries.slice(5..9)
            LabTierFilter.ADVANCED -> LabType.entries.slice(10..14)
        }
    }

    Scaffold(
        containerColor = BlueprintMidnight,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val columns = if (maxWidth >= 700.dp) 2 else 1

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(span = { GridItemSpan(columns) }) {
                    HubHeaderBar(progress = progress, onOpenUpgrades = onOpenUpgrades)
                }

                item(span = { GridItemSpan(columns) }) {
                    HeroBannerCard(progress = progress)
                }

                if (progress.badges.isNotEmpty()) {
                    item(span = { GridItemSpan(columns) }) {
                        BadgesStrip(badges = progress.badges.toList())
                    }
                }

                item(span = { GridItemSpan(columns) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(LabTierFilter.entries) { tier ->
                            FilterChip(
                                selected = selectedFilter == tier,
                                onClick = { selectedFilter = tier },
                                label = { Text(tier.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                }

                items(filteredLabs, key = { it.routeKey }) { lab ->
                    LabMissionCard(
                        lab = lab,
                        stars = progress.labStars[lab] ?: 0,
                        bestScore = progress.labBestScores[lab] ?: 0,
                        onLaunch = { onSelectLab(lab) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HubHeaderBar(
    progress: PlayerProgress,
    onOpenUpgrades: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ROBOCRAFT ACADEMY",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Text(
                text = "15-Lab Robotics Simulation Suite",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricCyan
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BlueprintSurfaceHigh,
                border = BorderStroke(1.dp, BlueprintOutline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Total Stars",
                        tint = IndustrialAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${progress.totalStars}/${progress.maxStars}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }

            FilledTonalButton(
                onClick = onOpenUpgrades,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = IndustrialAmber.copy(alpha = 0.18f),
                    contentColor = IndustrialAmber
                ),
                border = BorderStroke(1.dp, IndustrialAmber.copy(alpha = 0.7f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("open_upgrades_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = "Open Hardware Upgrades",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${progress.scrapBolts} ⚙",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HeroBannerCard(progress: PlayerProgress) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hub_banner),
            contentDescription = "RoboCraft Academy robotics engineering workshop",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            BlueprintMidnight.copy(alpha = 0.92f),
                            BlueprintMidnight.copy(alpha = 0.62f),
                            BlueprintMidnight.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ElectricCyan.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "60 Hz PHYSICS, SLAM, RL & CONTROL BENCH",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Master 15 Robotics Disciplines",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Runs completed: ${progress.totalRunsCompleted}  •  Spend Scrap Bolts on LiDAR, Servos, IMU & Neural Core",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun BadgesStrip(badges: List<String>) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(badges) { badge ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IndustrialAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, IndustrialAmber.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = IndustrialAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = IndustrialAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun LabMissionCard(
    lab: LabType,
    stars: Int,
    bestScore: Int,
    onLaunch: () -> Unit
) {
    val (accentColor, icon) = labVisuals(lab)

    Card(
        onClick = onLaunch,
        colors = CardDefaults.cardColors(containerColor = BlueprintSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BlueprintOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_${lab.routeKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = lab.title,
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lab.numberLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor
                            )
                            Text(
                                text = "• ${lab.pillar}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = lab.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (i in 1..3) {
                        Icon(
                            imageVector = if (i <= stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (i <= stars) IndustrialAmber else TextSecondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = lab.brief,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (bestScore > 0) "Best Grade: $bestScore%" else "Reward: +${lab.baseBoltsReward} Bolts",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (bestScore > 0) EmeraldOptimal else TextSecondary
                    )
                }

                Button(
                    onClick = onLaunch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = BlueprintMidnight
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("launch_${lab.routeKey}")
                ) {
                    Text(text = "Launch", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun labVisuals(lab: LabType): Pair<Color, ImageVector> = when (lab) {
    LabType.ROBO_ARM -> ElectricCyan to Icons.Filled.PrecisionManufacturing
    LabType.CAVE_MAPPER -> VioletLogic to Icons.Filled.Radar
    LabType.WAREHOUSE_SWARM -> EmeraldOptimal to Icons.Filled.Route
    LabType.SUMO_ARENA -> SignalCrimson to Icons.Filled.Shield
    LabType.SKY_CRANE -> IndustrialAmber to Icons.Filled.FlightTakeoff
    LabType.DISASTER_SCOUT -> ElectricCyan to Icons.Filled.Explore
    LabType.AGRIBOT_SORTER -> SignalCrimson to Icons.Filled.CameraAlt
    LabType.REEF_PATROL -> VioletLogic to Icons.Filled.Hub
    LabType.VOLCANO_HEXAPOD -> IndustrialAmber to Icons.Filled.BugReport
    LabType.MICROMOUSE_QL -> EmeraldOptimal to Icons.Filled.Psychology
    LabType.DEEPSEA_SOFT_GRIPPER -> VioletLogic to Icons.Filled.Waves
    LabType.ORBITAL_DEBRIS -> ElectricCyan to Icons.Filled.SatelliteAlt
    LabType.CANYON_RACER -> IndustrialAmber to Icons.Filled.Gesture
    LabType.MEDBOT_DISPATCH -> SignalCrimson to Icons.Filled.AccountTree
    LabType.AQUANAUT_ROV -> EmeraldOptimal to Icons.Filled.Anchor
}
