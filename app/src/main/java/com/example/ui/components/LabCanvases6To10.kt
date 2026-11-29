package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.model.HexapodGaitState
import com.example.model.ProduceKind
import com.example.model.QMazeCell
import com.example.model.QLearningMazeState
import com.example.model.SlamState
import com.example.model.SwarmBoidsState
import com.example.model.VisionSorterState
import com.example.ui.theme.BlueprintMidnight
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletLogic
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

// ==================== LAB 6: DISASTER ZONE SCOUT (SLAM) ====================

@Composable
fun SlamScoutCanvas(
    state: SlamState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / state.gridCols
            val cellH = size.height / state.gridRows

            for (r in 0 until state.gridRows) {
                for (c in 0 until state.gridCols) {
                    val idx = r * state.gridCols + c
                    val logOdds = state.logOddsGrid.getOrNull(idx) ?: 0f
                    val probOcc = 1f / (1f + exp(-logOdds))
                    val tl = Offset(c * cellW, r * cellH)

                    val cellColor = when {
                        probOcc >= state.confidenceThreshold -> TextPrimary.copy(alpha = 0.85f)
                        probOcc <= (1f - state.confidenceThreshold) -> ElectricCyan.copy(alpha = if (showBrainOverlay) 0.22f else 0.12f)
                        else -> Color(0xFF0A101C)
                    }
                    drawRect(cellColor, topLeft = tl, size = Size(cellW, cellH))
                    if (showBrainOverlay && abs(logOdds) > 0.15f) {
                        val heatCol = if (logOdds > 0f) SignalCrimson.copy(alpha = (probOcc * 0.45f)) else EmeraldOptimal.copy(alpha = 0.14f)
                        drawRect(heatCol, topLeft = tl, size = Size(cellW, cellH))
                    }
                    drawRect(BlueprintOutline.copy(alpha = 0.18f), topLeft = tl, size = Size(cellW, cellH), style = Stroke(0.8f))
                }
            }

            // Home base
            val homePx = Offset(state.homeBase.x * cellW, state.homeBase.y * cellH)
            drawCircle(EmeraldOptimal.copy(alpha = 0.25f), radius = cellW * 0.55f, center = homePx)
            drawLabel6(textMeasurer, "BASE", Offset(homePx.x - 14f, homePx.y + 10f), EmeraldOptimal)

            // Frontier target
            state.currentFrontier?.let { f ->
                val fPx = Offset((f.col + 0.5f) * cellW, (f.row + 0.5f) * cellH)
                drawCircle(VioletLogic, radius = cellW * 0.35f, center = fPx, style = Stroke(2f))
                if (showBrainOverlay) {
                    drawLabel6(textMeasurer, "FRNT", Offset(fPx.x - 14f, fPx.y - 16f), VioletLogic)
                }
            }

            // Trapped beacons
            state.beacons.forEach { b ->
                val bPx = Offset(b.pos.x * cellW, b.pos.y * cellH)
                if (b.found) {
                    drawCircle(IndustrialAmber, radius = cellW * 0.35f, center = bPx)
                    drawLabel6(textMeasurer, "SOS", Offset(bPx.x - 10f, bPx.y - 18f), IndustrialAmber)
                } else {
                    drawCircle(IndustrialAmber.copy(alpha = 0.22f), radius = cellW * 0.22f, center = bPx, style = Stroke(1.5f))
                }
            }

            // 24+ LiDAR rays
            val dronePx = Offset(state.dronePos.x * cellW, state.dronePos.y * cellH)
            state.lidarRays.forEach { ray ->
                val hitPx = Offset(ray.hitPoint.x * cellW, ray.hitPoint.y * cellH)
                drawLine(ElectricCyan.copy(alpha = 0.28f), dronePx, hitPx, strokeWidth = 1.2f)
            }

            // Drone icon
            drawCircle(ElectricCyan, radius = cellW * 0.32f, center = dronePx)
            drawCircle(TextPrimary, radius = cellW * 0.14f, center = dronePx)
        }
    }
}

// ==================== LAB 7: AGRIBOT HARVEST SORTER (CV) ====================

@Composable
fun VisionSorterCanvas(
    state: VisionSorterState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Greenhouse flicker background tint
            val flickerAlpha = ((state.greenhouseFlicker + 0.2f) * 0.18f).coerceIn(0f, 0.12f)
            drawRect(IndustrialAmber.copy(alpha = flickerAlpha))

            // Conveyor belt
            val beltTop = size.height * 0.28f
            val beltHeight = size.height * 0.32f
            drawRect(Color(0xFF1E293B), topLeft = Offset(0f, beltTop), size = Size(size.width, beltHeight))
            drawLine(BlueprintOutline, Offset(0f, beltTop), Offset(size.width, beltTop), strokeWidth = 2f)
            drawLine(BlueprintOutline, Offset(0f, beltTop + beltHeight), Offset(size.width, beltTop + beltHeight), strokeWidth = 2f)

            // Diverter chute at x in [0.65..0.81]
            val chuteLeft = size.width * 0.65f
            val chuteWidth = size.width * 0.16f
            drawRect(
                color = if (state.diverterActiveSec > 0f) EmeraldOptimal.copy(alpha = 0.28f) else BlueprintOutline.copy(alpha = 0.16f),
                topLeft = Offset(chuteLeft, beltTop),
                size = Size(chuteWidth, size.height - beltTop)
            )
            drawLabel6(textMeasurer, "GATE", Offset(chuteLeft + 10f, beltTop - 18f), EmeraldOptimal)

            // Produce items + live CV bounding boxes / segmentation masks
            state.items.forEach { item ->
                val cx = item.x * size.width
                val cy = item.y * size.height
                val r = item.radius * min(size.width, size.height)
                val baseColor = when (item.kind) {
                    ProduceKind.RIPE_TOMATO -> SignalCrimson
                    ProduceKind.UNRIPE_GREEN -> Color(0xFF65A30D)
                    ProduceKind.LEAF -> Color(0xFF15803D)
                }

                if (item.kind == ProduceKind.LEAF) {
                    drawOval(baseColor, topLeft = Offset(cx - r * 1.2f, cy - r * 0.6f), size = Size(r * 2.4f, r * 1.2f))
                } else {
                    drawCircle(baseColor, radius = r, center = Offset(cx, cy))
                }

                if (showBrainOverlay && item.segmentedMask) {
                    // CV segmentation mask & bounding box
                    drawCircle(ElectricCyan.copy(alpha = 0.35f), radius = r * 1.1f, center = Offset(cx, cy))
                    drawRect(
                        color = ElectricCyan,
                        topLeft = Offset(cx - r * 1.25f, cy - r * 1.25f),
                        size = Size(r * 2.5f, r * 2.5f),
                        style = Stroke(2.2f)
                    )
                    drawCircle(IndustrialAmber, radius = 3.5f, center = Offset(cx, cy))
                    drawLabel6(textMeasurer, "H:${item.hueDeg.toInt()}°", Offset(cx - 18f, cy - r * 1.25f - 14f), ElectricCyan)
                }
            }
        }
    }
}

// ==================== LAB 8: REEF PATROL SWARM (BOIDS) ====================

@Composable
fun SwarmBoidsCanvas(
    state: SwarmBoidsState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Containment target perimeter
            val goalPx = Offset(state.containmentGoal.x * size.width, state.containmentGoal.y * size.height)
            val goalRad = 0.23f * min(size.width, size.height)
            drawCircle(
                color = EmeraldOptimal.copy(alpha = 0.10f),
                radius = goalRad,
                center = goalPx
            )
            drawCircle(
                color = EmeraldOptimal.copy(alpha = 0.55f),
                radius = goalRad,
                center = goalPx,
                style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))
            )

            // Oil particles
            state.oilParticles.forEach { p ->
                val pPx = Offset(p.pos.x * size.width, p.pos.y * size.height)
                drawCircle(
                    color = if (p.contained) Color(0xFF92400E) else SignalCrimson.copy(alpha = 0.8f),
                    radius = 6.5f,
                    center = pPx
                )
            }

            // Radio mesh links
            if (showBrainOverlay) {
                state.meshLinks.forEach { (idA, idB) ->
                    val a = state.boids.firstOrNull { it.id == idA }
                    val b = state.boids.firstOrNull { it.id == idB }
                    if (a != null && b != null) {
                        drawLine(
                            color = VioletLogic.copy(alpha = 0.36f),
                            start = Offset(a.pos.x * size.width, a.pos.y * size.height),
                            end = Offset(b.pos.x * size.width, b.pos.y * size.height),
                            strokeWidth = 1.4f
                        )
                    }
                }
            }

            // 15 Boid micro-boats
            state.boids.forEach { boid ->
                val c = Offset(boid.pos.x * size.width, boid.pos.y * size.height)
                val deg = Math.toDegrees(boid.headingRad.toDouble()).toFloat()
                rotate(deg, pivot = c) {
                    val path = Path().apply {
                        moveTo(c.x + 11f, c.y)
                        lineTo(c.x - 8f, c.y - 6f)
                        lineTo(c.x - 5f, c.y)
                        lineTo(c.x - 8f, c.y + 6f)
                        close()
                    }
                    drawPath(path, ElectricCyan)
                }
                if (showBrainOverlay) {
                    drawLine(
                        color = IndustrialAmber.copy(alpha = 0.65f),
                        start = c,
                        end = Offset(c.x + boid.vel.x * 75f, c.y + boid.vel.y * 75f),
                        strokeWidth = 1.6f
                    )
                }
            }
        }
    }
}

// ==================== LAB 9: VOLCANO HEXAPOD (GAIT) ====================

@Composable
fun HexapodGaitCanvas(
    state: HexapodGaitState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(
        modifier = modifier,
        borderColor = if (state.isStaticallyStable) BlueprintOutline else SignalCrimson
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFF1A1214))

            fun toScreen(x: Float, y: Float) = Offset(x * size.width, y * size.height)

            // Lava fissures
            state.fissures.forEach { f ->
                val tl = toScreen(f.left, f.bottom)
                val br = toScreen(f.right, f.top)
                drawRect(SignalCrimson.copy(alpha = 0.35f), topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y))
                drawRect(IndustrialAmber, topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y), style = Stroke(2f))
                drawLabel6(textMeasurer, f.label, Offset(tl.x + 4f, tl.y + 4f), IndustrialAmber)
            }

            // Goal ridge
            val goalX = state.goalX * size.width
            drawLine(EmeraldOptimal, Offset(goalX, 0f), Offset(goalX, size.height), strokeWidth = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)))

            // Support Polygon (green if stable, red if unstable)
            if (showBrainOverlay && state.supportPolygon.size >= 3) {
                val polyColor = if (state.isStaticallyStable) EmeraldOptimal else SignalCrimson
                val path = Path().apply {
                    val first = toScreen(state.supportPolygon.first().x, state.supportPolygon.first().y)
                    moveTo(first.x, first.y)
                    state.supportPolygon.drop(1).forEach { pt ->
                        val s = toScreen(pt.x, pt.y)
                        lineTo(s.x, s.y)
                    }
                    close()
                }
                drawPath(path, polyColor.copy(alpha = 0.24f))
                drawPath(path, polyColor, style = Stroke(2.4f))
            }

            // Legs
            val bodyPos = toScreen(state.bodyX, state.bodyY)
            state.legs.forEach { leg ->
                val mount = toScreen(state.bodyX + leg.mountOffset.x, state.bodyY + leg.mountOffset.y)
                val foot = toScreen(leg.footPos.x, leg.footPos.y)
                val legCol = if (leg.isStance) ElectricCyan else IndustrialAmber
                drawLine(legCol, mount, foot, strokeWidth = if (leg.isStance) 4.5f else 3f, cap = StrokeCap.Round)
                drawCircle(
                    color = if (leg.isStance) EmeraldOptimal else IndustrialAmber.copy(alpha = 0.5f),
                    radius = if (leg.isStance) 6.5f else 4.5f,
                    center = foot
                )
            }

            // Body chassis
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(bodyPos.x - 26f, bodyPos.y - 16f),
                size = Size(52f, 32f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = ElectricCyan,
                topLeft = Offset(bodyPos.x - 26f, bodyPos.y - 16f),
                size = Size(52f, 32f),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(2f)
            )

            // CoM dot
            val comPx = toScreen(state.comWorld.x, state.comWorld.y)
            drawCircle(if (state.isStaticallyStable) EmeraldOptimal else SignalCrimson, radius = 6f, center = comPx)
        }
    }
}

// ==================== LAB 10: MICRO-MOUSE LEARNER (Q-LEARNING) ====================

@Composable
fun QLearningMazeCanvas(
    state: QLearningMazeState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / state.cols
            val cellH = size.height / state.rows

            for (r in 0 until state.rows) {
                for (c in 0 until state.cols) {
                    val cell = state.maze.getOrNull(r * state.cols + c) ?: QMazeCell.EMPTY
                    val tl = Offset(c * cellW, r * cellH)
                    val center = Offset(tl.x + cellW * 0.5f, tl.y + cellH * 0.5f)

                    when (cell) {
                        QMazeCell.WALL -> {
                            drawRect(Color(0xFF283548), topLeft = tl, size = Size(cellW, cellH))
                        }
                        QMazeCell.SHOCK_TRAP -> {
                            drawRect(SignalCrimson.copy(alpha = 0.25f), topLeft = tl, size = Size(cellW, cellH))
                            drawLabel6(textMeasurer, "ZAP", Offset(center.x - 10f, center.y - 6f), SignalCrimson)
                        }
                        QMazeCell.CHEESE_GOAL -> {
                            drawRect(IndustrialAmber.copy(alpha = 0.28f), topLeft = tl, size = Size(cellW, cellH))
                            drawLabel6(textMeasurer, "GOAL", Offset(center.x - 14f, center.y - 6f), IndustrialAmber)
                        }
                        QMazeCell.EMPTY -> {
                            if (showBrainOverlay) {
                                val baseIdx = (r * state.cols + c) * 4
                                var bestA = 0
                                var maxQ = state.qTable.getOrElse(baseIdx) { 0f }
                                for (a in 1..3) {
                                    val qv = state.qTable.getOrElse(baseIdx + a) { 0f }
                                    if (qv > maxQ) { maxQ = qv; bestA = a }
                                }
                                // Q-value heat fill
                                val heatAlpha = (abs(maxQ) / 18f).coerceIn(0f, 0.45f)
                                if (maxQ > 0.05f) {
                                    drawRect(EmeraldOptimal.copy(alpha = heatAlpha), topLeft = tl, size = Size(cellW, cellH))
                                } else if (maxQ < -0.5f) {
                                    drawRect(SignalCrimson.copy(alpha = heatAlpha), topLeft = tl, size = Size(cellW, cellH))
                                }
                                // Policy arrow if learned
                                if (abs(maxQ) > 0.05f) {
                                    val angleDeg = when (bestA) {
                                        0 -> -90f
                                        1 -> 0f
                                        2 -> 90f
                                        else -> 180f
                                    }
                                    rotate(angleDeg, pivot = center) {
                                        drawLine(ElectricCyan, Offset(center.x - 8f, center.y), Offset(center.x + 8f, center.y), strokeWidth = 2.2f)
                                        drawLine(ElectricCyan, Offset(center.x + 3f, center.y - 4f), Offset(center.x + 8f, center.y), strokeWidth = 2.2f)
                                        drawLine(ElectricCyan, Offset(center.x + 3f, center.y + 4f), Offset(center.x + 8f, center.y), strokeWidth = 2.2f)
                                    }
                                }
                            }
                        }
                    }
                    drawRect(BlueprintOutline.copy(alpha = 0.3f), topLeft = tl, size = Size(cellW, cellH), style = Stroke(1f))
                }
            }

            // Agent rover mouse
            val aCenter = Offset((state.agentCell.col + 0.5f) * cellW, (state.agentCell.row + 0.5f) * cellH)
            drawCircle(ElectricCyan, radius = min(cellW, cellH) * 0.30f, center = aCenter)
            drawCircle(TextPrimary, radius = min(cellW, cellH) * 0.12f, center = aCenter)
        }
    }
}

private fun DrawScope.drawLabel6(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    color: Color
) {
    val res = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = color
        )
    )
    drawText(
        res,
        topLeft = Offset(
            topLeft.x.coerceIn(2f, (size.width - res.size.width - 2f).coerceAtLeast(2f)),
            topLeft.y.coerceIn(2f, (size.height - res.size.height - 2f).coerceAtLeast(2f))
        )
    )
}
