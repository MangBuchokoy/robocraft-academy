package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CaveMapperState
import com.example.model.GridCellType
import com.example.model.RoboArmState
import com.example.model.SkyCraneState
import com.example.model.SumoArenaState
import com.example.model.SumoBot
import com.example.model.SumoFsmState
import com.example.model.WarehouseSwarmState
import com.example.ui.theme.BlueprintMidnight
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.IndustrialAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletLogic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun LabViewportFrame(
    modifier: Modifier = Modifier,
    borderColor: Color = BlueprintOutline,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(BlueprintMidnight)
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
    ) {
        content()
    }
}

private fun DrawScope.drawBlueprintGrid(stepDp: Float = 28f) {
    val step = stepDp * density
    var x = step
    while (x < size.width) {
        drawLine(BlueprintOutline.copy(alpha = 0.25f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(BlueprintOutline.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

// ==================== LAB 1: ROBOARM ASSEMBLY ====================

@Composable
fun RoboArmCanvas(
    state: RoboArmState,
    onTapTarget: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(
        modifier = modifier,
        borderColor = if (state.nearSingularity) SignalCrimson else BlueprintOutline
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val (wx, wy) = screenToArmWorld(offset, size.width.toFloat(), size.height.toFloat())
                        onTapTarget(wx, wy)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val (wx, wy) = screenToArmWorld(change.position, size.width.toFloat(), size.height.toFloat())
                        onTapTarget(wx, wy)
                    }
                }
        ) {
            drawBlueprintGrid()
            val scale = min(size.width * 0.46f, size.height * 0.78f)
            val origin = Offset(size.width * 0.5f, size.height * 0.84f)
            fun toScreen(wx: Float, wy: Float) = Offset(origin.x + wx * scale, origin.y - wy * scale)

            // Outer reach boundary (singularity ring)
            val maxReachPx = (state.link1Length + state.link2Length) * scale
            val minReachPx = kotlin.math.abs(state.link1Length - state.link2Length) * scale
            val ringColor = if (state.nearSingularity) SignalCrimson else ElectricCyan.copy(alpha = 0.35f)
            drawCircle(
                color = ringColor,
                radius = maxReachPx,
                center = origin,
                style = Stroke(width = if (state.nearSingularity) 3.5f else 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.45f),
                radius = minReachPx,
                center = origin,
                style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            )

            // Conveyor belt on bottom left
            val convLeft = toScreen(-0.94f, 0.08f)
            val convRight = toScreen(-0.08f, 0.0f)
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(convLeft.x, convLeft.y),
                size = Size(convRight.x - convLeft.x, 20f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawLine(ElectricCyan.copy(alpha = 0.5f), Offset(convLeft.x, convLeft.y), Offset(convRight.x, convLeft.y), strokeWidth = 2f)

            // Target bins on bottom right
            state.bins.forEach { bin ->
                val bLeft = toScreen(bin.x - bin.width / 2f, bin.y + 0.08f)
                val bRight = toScreen(bin.x + bin.width / 2f, bin.y - 0.04f)
                drawRoundRect(
                    color = EmeraldOptimal.copy(alpha = 0.22f),
                    topLeft = bLeft,
                    size = Size(bRight.x - bLeft.x, bRight.y - bLeft.y),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = EmeraldOptimal,
                    topLeft = bLeft,
                    size = Size(bRight.x - bLeft.x, bRight.y - bLeft.y),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(2.5f)
                )
                drawSmallLabel(textMeasurer, "BIN ${bin.id} (${bin.filledCount})", Offset(bLeft.x + 6f, bRight.y + 4f), EmeraldOptimal)
            }

            // Ceiling obstacles
            state.obstacles.forEach { obs ->
                val tl = toScreen(obs.left, obs.top)
                val br = toScreen(obs.right, obs.bottom)
                drawRect(
                    color = SignalCrimson.copy(alpha = 0.25f),
                    topLeft = tl,
                    size = Size(br.x - tl.x, br.y - tl.y)
                )
                drawRect(
                    color = SignalCrimson,
                    topLeft = tl,
                    size = Size(br.x - tl.x, br.y - tl.y),
                    style = Stroke(2.5f)
                )
                drawSmallLabel(textMeasurer, obs.label, Offset(tl.x + 6f, tl.y + 6f), SignalCrimson)
            }

            // Chips
            state.chips.forEach { chip ->
                val cPos = toScreen(chip.x, chip.y)
                val cColor = when {
                    chip.placed -> EmeraldOptimal
                    chip.picked -> IndustrialAmber
                    else -> ElectricCyan
                }
                drawRoundRect(
                    color = cColor,
                    topLeft = Offset(cPos.x - 13f, cPos.y - 8f),
                    size = Size(26f, 16f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawSmallLabel(textMeasurer, "#${chip.id}", Offset(cPos.x - 8f, cPos.y - 24f), cColor)
            }

            // Target reticle
            val tgt = toScreen(state.targetX, state.targetY)
            val reticleColor = if (state.nearSingularity) SignalCrimson else IndustrialAmber
            drawCircle(reticleColor, radius = 14f, center = tgt, style = Stroke(2f))
            drawLine(reticleColor, Offset(tgt.x - 18f, tgt.y), Offset(tgt.x + 18f, tgt.y), strokeWidth = 1.5f)
            drawLine(reticleColor, Offset(tgt.x, tgt.y - 18f), Offset(tgt.x, tgt.y + 18f), strokeWidth = 1.5f)

            // Robotic Arm Links
            val elbow = toScreen(state.elbowX, state.elbowY)
            val ee = toScreen(state.endEffectorX, state.endEffectorY)

            // Link 1
            drawLine(Color(0xFF475569), origin, elbow, strokeWidth = 18f, cap = StrokeCap.Round)
            drawLine(ElectricCyan, origin, elbow, strokeWidth = 6f, cap = StrokeCap.Round)
            // Link 2
            drawLine(Color(0xFF64748B), elbow, ee, strokeWidth = 14f, cap = StrokeCap.Round)
            drawLine(if (state.nearSingularity) SignalCrimson else IndustrialAmber, elbow, ee, strokeWidth = 5f, cap = StrokeCap.Round)

            // Joints
            drawCircle(Color(0xFF0F172A), radius = 15f, center = origin)
            drawCircle(ElectricCyan, radius = 15f, center = origin, style = Stroke(3f))
            drawCircle(Color(0xFF0F172A), radius = 11f, center = elbow)
            drawCircle(IndustrialAmber, radius = 11f, center = elbow, style = Stroke(2.5f))

            // Gripper claws
            val jawSpread = if (state.gripperClosed) 6f else 15f
            drawLine(TextPrimary, Offset(ee.x - jawSpread, ee.y), Offset(ee.x - jawSpread, ee.y + 16f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(TextPrimary, Offset(ee.x + jawSpread, ee.y), Offset(ee.x + jawSpread, ee.y + 16f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawCircle(if (state.gripperClosed) EmeraldOptimal else TextPrimary, radius = 7f, center = ee)
        }
    }
}

private fun screenToArmWorld(offset: Offset, w: Float, h: Float): Pair<Float, Float> {
    val scale = min(w * 0.46f, h * 0.78f)
    val originX = w * 0.5f
    val originY = h * 0.84f
    val wx = (offset.x - originX) / scale
    val wy = (originY - offset.y) / scale
    return wx to wy
}

// ==================== LAB 2: CAVE MAPPER ====================

@Composable
fun CaveMapperCanvas(
    state: CaveMapperState,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(
        modifier = modifier,
        borderColor = if (state.collided) SignalCrimson else if (state.inMudZone) IndustrialAmber else BlueprintOutline
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawBlueprintGrid()
            fun toScreen(x: Float, y: Float) = Offset(x * size.width, y * size.height)

            // Mud Zones
            state.mudZones.forEach { mud ->
                val c = toScreen(mud.center.x, mud.center.y)
                val r = mud.radius * min(size.width, size.height)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF78350F).copy(alpha = 0.65f), Color(0xFF451A03).copy(alpha = 0.25f)),
                        center = c,
                        radius = r
                    ),
                    radius = r,
                    center = c
                )
                drawCircle(IndustrialAmber.copy(alpha = 0.5f), radius = r, center = c, style = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                drawSmallLabel(textMeasurer, "MUD", Offset(c.x - 14f, c.y - 8f), IndustrialAmber.copy(alpha = 0.8f))
            }

            // Walls
            state.walls.forEach { w ->
                val top = min(w.top, w.bottom)
                val bottom = maxOf(w.top, w.bottom)
                val tl = toScreen(w.left, top)
                val br = toScreen(w.right, bottom)
                drawRect(Color(0xFF1E293B), topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y))
                drawRect(BlueprintOutline, topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y), style = Stroke(2f))
            }

            // Landmarks
            state.landmarks.forEach { lm ->
                val p = toScreen(lm.x, lm.y)
                drawCircle(IndustrialAmber, radius = 6f, center = p)
                drawCircle(IndustrialAmber.copy(alpha = 0.3f), radius = 12f, center = p)
            }

            // Waypoints
            state.waypoints.forEachIndexed { idx, wp ->
                val p = toScreen(wp.x, wp.y)
                val done = idx < state.currentWaypointIndex
                val active = idx == state.currentWaypointIndex
                val col = when {
                    done -> EmeraldOptimal
                    active -> ElectricCyan
                    else -> TextSecondary.copy(alpha = 0.4f)
                }
                drawCircle(col.copy(alpha = if (active) 0.25f else 0.12f), radius = if (active) 20f else 13f, center = p)
                drawCircle(col, radius = if (active) 10f else 7f, center = p, style = Stroke(2.5f))
                drawSmallLabel(textMeasurer, "WP${idx + 1}", Offset(p.x - 12f, p.y - 24f), col)
            }

            // LiDAR rays from True Pose
            val trueCenter = toScreen(state.truePos.x, state.truePos.y)
            state.lidarRays.forEach { ray ->
                val hit = toScreen(ray.hitPoint.x, ray.hitPoint.y)
                val rayCol = if (ray.hitLandmark) IndustrialAmber.copy(alpha = 0.65f) else ElectricCyan.copy(alpha = 0.22f)
                drawLine(rayCol, trueCenter, hit, strokeWidth = if (ray.hitLandmark) 2.2f else 1.2f)
                drawCircle(if (ray.hitLandmark) IndustrialAmber else ElectricCyan.copy(alpha = 0.7f), radius = 2.6f, center = hit)
            }

            // Trails
            drawTrail(state.trueTrail.map { toScreen(it.x, it.y) }, ElectricCyan.copy(alpha = 0.55f), dashed = false)
            drawTrail(state.estTrail.map { toScreen(it.x, it.y) }, VioletLogic.copy(alpha = 0.65f), dashed = true)

            // Drift tether line between True & Ghost
            val estCenter = toScreen(state.estPos.x, state.estPos.y)
            drawLine(
                SignalCrimson.copy(alpha = 0.7f),
                trueCenter,
                estCenter,
                strokeWidth = 1.8f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )

            // Estimated Ghost Robot
            drawRoverIcon(estCenter, state.estHeadingRad, VioletLogic, isGhost = true)
            drawSmallLabel(textMeasurer, "GHOST", Offset(estCenter.x - 18f, estCenter.y + 16f), VioletLogic)

            // True Robot
            drawRoverIcon(trueCenter, state.trueHeadingRad, if (state.collided) SignalCrimson else ElectricCyan, isGhost = false)
            drawSmallLabel(textMeasurer, "TRUE", Offset(trueCenter.x - 14f, trueCenter.y - 26f), ElectricCyan)
        }
    }
}

private fun DrawScope.drawRoverIcon(center: Offset, headingRad: Float, color: Color, isGhost: Boolean) {
    val deg = Math.toDegrees(headingRad.toDouble()).toFloat()
    rotate(degrees = deg, pivot = center) {
        if (isGhost) {
            drawRoundRect(
                color = color,
                topLeft = Offset(center.x - 13f, center.y - 10f),
                size = Size(26f, 20f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
            )
        } else {
            drawRoundRect(
                color = color.copy(alpha = 0.3f),
                topLeft = Offset(center.x - 13f, center.y - 10f),
                size = Size(26f, 20f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(center.x - 13f, center.y - 10f),
                size = Size(26f, 20f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(2.4f)
            )
        }
        drawLine(color, center, Offset(center.x + 17f, center.y), strokeWidth = 3f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawTrail(points: List<Offset>, color: Color, dashed: Boolean) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = 2f,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
        )
    )
}

// ==================== LAB 3: WAREHOUSE SWARM ====================

@Composable
fun WarehouseSwarmCanvas(
    state: WarehouseSwarmState,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / state.cols
            val cellH = size.height / state.rows

            // Grid cells & Shelves
            for (r in 0 until state.rows) {
                for (c in 0 until state.cols) {
                    val cell = state.grid.getOrNull(r * state.cols + c) ?: GridCellType.EMPTY
                    val tl = Offset(c * cellW, r * cellH)
                    when (cell) {
                        GridCellType.SHELF -> {
                            drawRect(Color(0xFF283548), topLeft = tl, size = Size(cellW, cellH))
                            drawRect(BlueprintOutline, topLeft = tl, size = Size(cellW, cellH), style = Stroke(1.5f))
                            drawLine(BlueprintOutline.copy(alpha = 0.5f), tl, Offset(tl.x + cellW, tl.y + cellH), strokeWidth = 1f)
                        }
                        GridCellType.CHARGER -> {
                            drawRect(EmeraldOptimal.copy(alpha = 0.25f), topLeft = tl, size = Size(cellW, cellH))
                            drawRect(EmeraldOptimal, topLeft = tl, size = Size(cellW, cellH), style = Stroke(2f))
                            drawSmallLabel(textMeasurer, "CHG", Offset(tl.x + 4f, tl.y + cellH * 0.3f), EmeraldOptimal)
                        }
                        GridCellType.EMPTY -> {
                            drawRect(BlueprintOutline.copy(alpha = 0.25f), topLeft = tl, size = Size(cellW, cellH), style = Stroke(1f))
                        }
                    }
                }
            }

            // Animated Explored Nodes (translucent blue)
            val exploredSlice = state.exploredOrder.take(state.animatedExploredCount)
            exploredSlice.forEach { node ->
                drawRect(
                    color = ElectricCyan.copy(alpha = 0.24f),
                    topLeft = Offset(node.col * cellW + 2f, node.row * cellH + 2f),
                    size = Size(cellW - 4f, cellH - 4f)
                )
            }

            // Frontier nodes (subtle violet)
            state.frontierNodes.forEach { node ->
                drawRect(
                    color = VioletLogic.copy(alpha = 0.22f),
                    topLeft = Offset(node.col * cellW + 3f, node.row * cellH + 3f),
                    size = Size(cellW - 6f, cellH - 6f),
                    style = Stroke(1.5f)
                )
            }

            // Optimal Path (Emerald)
            if (state.optimalPath.size >= 2 && state.animatedExploredCount >= state.exploredOrder.size) {
                val path = Path().apply {
                    val first = state.optimalPath.first()
                    moveTo((first.col + 0.5f) * cellW, (first.row + 0.5f) * cellH)
                    state.optimalPath.drop(1).forEach { p ->
                        lineTo((p.col + 0.5f) * cellW, (p.row + 0.5f) * cellH)
                    }
                }
                drawPath(path, EmeraldOptimal, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            // Start & Goal markers
            val goalCenter = Offset((state.goal.col + 0.5f) * cellW, (state.goal.row + 0.5f) * cellH)
            drawCircle(EmeraldOptimal, radius = min(cellW, cellH) * 0.34f, center = goalCenter)
            drawSmallLabel(textMeasurer, "DOCK", Offset(goalCenter.x - 16f, goalCenter.y - 8f), BlueprintMidnight)

            // Dynamic Forklifts
            state.forklifts.forEach { fk ->
                val fPos = Offset(fk.pos.x * cellW, fk.pos.y * cellH)
                val r = min(cellW, cellH) * 0.34f
                drawRoundRect(
                    color = IndustrialAmber,
                    topLeft = Offset(fPos.x - r, fPos.y - r * 0.8f),
                    size = Size(r * 2f, r * 1.6f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawSmallLabel(textMeasurer, "FK", Offset(fPos.x - 8f, fPos.y - 7f), BlueprintMidnight)
            }

            // AGV Robot
            val rCenter = Offset(state.robotPos.x * cellW, state.robotPos.y * cellH)
            val rRad = min(cellW, cellH) * 0.35f
            drawCircle(ElectricCyan, radius = rRad, center = rCenter)
            drawCircle(TextPrimary, radius = rRad * 0.45f, center = rCenter)
        }
    }
}

// ==================== LAB 4: SUMOBOT ARENA ====================

@Composable
fun SumoArenaCanvas(
    state: SumoArenaState,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(
        modifier = modifier,
        borderColor = if (state.clashFlash > 0.1f) IndustrialAmber else BlueprintOutline
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawBlueprintGrid()
            val center = Offset(size.width * 0.5f, size.height * 0.54f)
            val ringPx = min(size.width, size.height) * 0.39f
            val scale = ringPx / state.ringRadius

            // FSM Node Strip along top
            val fsmStates = SumoFsmState.entries
            val chipW = (size.width - 32f) / 3f
            fsmStates.forEachIndexed { i, fsm ->
                val active = state.player.fsmState == fsm
                val x = 16f + i * chipW
                val col = when (fsm) {
                    SumoFsmState.SEARCH -> ElectricCyan
                    SumoFsmState.CHARGE -> IndustrialAmber
                    SumoFsmState.EDGE_RETREAT -> SignalCrimson
                }
                drawRoundRect(
                    color = if (active) col.copy(alpha = 0.26f) else BlueprintSurface,
                    topLeft = Offset(x + 4f, 10f),
                    size = Size(chipW - 8f, 28f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRoundRect(
                    color = if (active) col else BlueprintOutline,
                    topLeft = Offset(x + 4f, 10f),
                    size = Size(chipW - 8f, 28f),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(if (active) 2.5f else 1f)
                )
                drawSmallLabel(textMeasurer, fsm.label, Offset(x + 14f, 16f), if (active) col else TextSecondary)
            }

            // Dohyo Ring
            drawCircle(Color(0xFF152236), radius = ringPx, center = center)
            drawCircle(
                color = if (state.playerEdgeTriggered) SignalCrimson else TextPrimary.copy(alpha = 0.85f),
                radius = ringPx,
                center = center,
                style = Stroke(width = 7f)
            )
            // Center lines
            drawLine(TextSecondary.copy(alpha = 0.35f), Offset(center.x - 14f, center.y - 24f), Offset(center.x - 14f, center.y + 24f), strokeWidth = 3f)
            drawLine(TextSecondary.copy(alpha = 0.35f), Offset(center.x + 14f, center.y - 24f), Offset(center.x + 14f, center.y + 24f), strokeWidth = 3f)

            fun toScreen(x: Float, y: Float) = Offset(center.x + x * scale, center.y + y * scale)

            // Player ultrasonic cone
            val pCenter = toScreen(state.player.pos.x, state.player.pos.y)
            val coneDistPx = state.chargeTriggerDist * scale
            val coneCol = if (state.playerUltrasonicDist != null) IndustrialAmber.copy(alpha = 0.26f) else ElectricCyan.copy(alpha = 0.14f)
            val sweepDeg = 41f
            val startDeg = Math.toDegrees(state.player.headingRad.toDouble()).toFloat() - sweepDeg / 2f
            drawArc(
                color = coneCol,
                startAngle = startDeg,
                sweepAngle = sweepDeg,
                useCenter = true,
                topLeft = Offset(pCenter.x - coneDistPx, pCenter.y - coneDistPx),
                size = Size(coneDistPx * 2f, coneDistPx * 2f)
            )

            // Draw Opponent & Player SumoBots
            drawSumoBot(
                center = toScreen(state.opponent.pos.x, state.opponent.pos.y),
                bot = state.opponent,
                scale = scale,
                color = SignalCrimson,
                label = "RIVAL",
                textMeasurer = textMeasurer
            )
            drawSumoBot(
                center = pCenter,
                bot = state.player,
                scale = scale,
                color = ElectricCyan,
                label = "YOU",
                textMeasurer = textMeasurer
            )
        }
    }
}

private fun DrawScope.drawSumoBot(
    center: Offset,
    bot: SumoBot,
    scale: Float,
    color: Color,
    label: String,
    textMeasurer: TextMeasurer
) {
    val rad = bot.radius * scale
    val deg = Math.toDegrees(bot.headingRad.toDouble()).toFloat()
    rotate(degrees = deg, pivot = center) {
        drawCircle(color.copy(alpha = 0.28f), radius = rad, center = center)
        drawCircle(color, radius = rad, center = center, style = Stroke(3f))
        // Front plow wedge
        drawLine(TextPrimary, Offset(center.x + rad * 0.7f, center.y - rad * 0.65f), Offset(center.x + rad * 0.7f, center.y + rad * 0.65f), strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(color, center, Offset(center.x + rad * 0.95f, center.y), strokeWidth = 3f)
    }
    drawSmallLabel(textMeasurer, label, Offset(center.x - 14f, center.y - rad - 16f), color)
}

// ==================== LAB 5: SKY-CRANE RESCUE ====================

@Composable
fun SkyCraneCanvas(
    state: SkyCraneState,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(
        modifier = modifier,
        borderColor = if (state.podIntegrityPct < 45f) SignalCrimson else BlueprintOutline
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawBlueprintGrid()
            val shaftWidth = size.width * 0.44f
            val oscLeft = shaftWidth + 12f
            val oscWidth = size.width - oscLeft - 14f

            // Shaft divider
            drawLine(BlueprintOutline, Offset(shaftWidth, 12f), Offset(shaftWidth, size.height - 12f), strokeWidth = 2f)

            fun altToY(alt: Float): Float {
                val norm = ((alt - 4f) / 96f).coerceIn(0f, 1f)
                return size.height - 26f - norm * (size.height - 48f)
            }

            // Target altitude band
            val targetY = altToY(state.targetAltitude)
            drawLine(
                color = IndustrialAmber,
                start = Offset(14f, targetY),
                end = Offset(shaftWidth - 12f, targetY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
            )
            drawSmallLabel(textMeasurer, "SET ${state.targetAltitude.toInt()}m", Offset(16f, targetY - 16f), IndustrialAmber)

            // Landing Pad at 12m
            val padY = altToY(state.padAltitude)
            drawRoundRect(
                color = EmeraldOptimal.copy(alpha = 0.25f),
                topLeft = Offset(shaftWidth * 0.22f, padY),
                size = Size(shaftWidth * 0.56f, 14f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = EmeraldOptimal,
                topLeft = Offset(shaftWidth * 0.22f, padY),
                size = Size(shaftWidth * 0.56f, 14f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(2f)
            )

            // Quadrotor & Suspended Pod
            val droneX = shaftWidth * 0.5f + state.windForce * 5f
            val droneY = altToY(state.altitude)
            val podY = droneY + 34f

            // Tether & Medical Pod
            drawLine(TextSecondary, Offset(droneX, droneY + 6f), Offset(droneX, podY), strokeWidth = 2f)
            val podColor = when {
                state.podIntegrityPct > 70f -> EmeraldOptimal
                state.podIntegrityPct > 35f -> IndustrialAmber
                else -> SignalCrimson
            }
            drawRoundRect(
                color = podColor,
                topLeft = Offset(droneX - 13f, podY),
                size = Size(26f, 18f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawSmallLabel(textMeasurer, "${state.payloadMassKg.toInt()}kg", Offset(droneX - 12f, podY + 20f), podColor)

            // Drone body & rotors
            drawLine(ElectricCyan, Offset(droneX - 28f, droneY), Offset(droneX + 28f, droneY), strokeWidth = 5f, cap = StrokeCap.Round)
            drawCircle(TextPrimary, radius = 7f, center = Offset(droneX, droneY))
            val thrustLen = (state.controlOutput * 26f).coerceAtLeast(3f)
            drawLine(IndustrialAmber, Offset(droneX - 22f, droneY + 4f), Offset(droneX - 22f, droneY + 4f + thrustLen), strokeWidth = 4f)
            drawLine(IndustrialAmber, Offset(droneX + 22f, droneY + 4f), Offset(droneX + 22f, droneY + 4f + thrustLen), strokeWidth = 4f)

            // Real-time Oscilloscope on right side
            val oscTop = 28f
            val oscHeight = size.height - 48f
            drawRoundRect(
                color = Color(0xFF070D17),
                topLeft = Offset(oscLeft, oscTop),
                size = Size(oscWidth, oscHeight),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = BlueprintOutline,
                topLeft = Offset(oscLeft, oscTop),
                size = Size(oscWidth, oscHeight),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(1.5f)
            )
            drawSmallLabel(textMeasurer, "OSCILLOSCOPE (Alt vs Set)", Offset(oscLeft + 8f, 10f), ElectricCyan)

            val samples = state.oscilloscope
            if (samples.size >= 2) {
                fun sampleY(alt: Float): Float {
                    val norm = ((alt - 4f) / 96f).coerceIn(0f, 1f)
                    return oscTop + oscHeight - 10f - norm * (oscHeight - 20f)
                }
                val targetPath = Path()
                val actualPath = Path()
                samples.forEachIndexed { idx, s ->
                    val x = oscLeft + 8f + (idx.toFloat() / (samples.size - 1)) * (oscWidth - 16f)
                    val ty = sampleY(s.targetAlt)
                    val ay = sampleY(s.actualAlt)
                    if (idx == 0) {
                        targetPath.moveTo(x, ty)
                        actualPath.moveTo(x, ay)
                    } else {
                        targetPath.lineTo(x, ty)
                        actualPath.lineTo(x, ay)
                    }
                }
                drawPath(targetPath, IndustrialAmber, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                drawPath(actualPath, ElectricCyan, style = Stroke(3f, cap = StrokeCap.Round))
            }
        }
    }
}

private fun DrawScope.drawSmallLabel(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    color: Color
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = color
        )
    )
    val clampedX = topLeft.x.coerceIn(2f, (size.width - result.size.width - 2f).coerceAtLeast(2f))
    val clampedY = topLeft.y.coerceIn(2f, (size.height - result.size.height - 2f).coerceAtLeast(2f))
    drawText(result, topLeft = Offset(clampedX, clampedY))
}
