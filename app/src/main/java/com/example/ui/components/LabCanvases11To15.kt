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
import com.example.model.BehaviorTreeState
import com.example.model.CanyonRacerState
import com.example.model.KalmanTrackerState
import com.example.model.MedBotMode
import com.example.model.SoftGripperState
import com.example.model.UnderwaterRovState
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// ==================== LAB 11: DEEP-SEA SOFT GRIPPER ====================

@Composable
fun SoftGripperCanvas(
    state: SoftGripperState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFF061526))

            val active = state.specimens.getOrNull(state.activeIndex)
            if (active != null) {
                val jPos = Offset(active.pos.x * size.width, active.pos.y * size.height)
                val jellyColor = when {
                    active.integrityPct > 65f -> ElectricCyan
                    active.integrityPct > 30f -> IndustrialAmber
                    else -> SignalCrimson
                }
                // Bioluminescent jellyfish dome
                drawCircle(jellyColor.copy(alpha = 0.28f), radius = 34f, center = jPos)
                drawCircle(jellyColor, radius = 20f, center = jPos, style = Stroke(2.5f))
                drawLabel11(textMeasurer, "JELLY #${active.id} (${active.integrityPct.toInt()}%)", Offset(jPos.x - 42f, jPos.y - 42f), jellyColor)

                // Soft continuum pneumatic tentacles wrapping from top
                val baseTop = Offset(size.width * 0.5f, size.height * 0.08f)
                val spread = 52f * state.gripperOpenRatio
                val leftPath = Path().apply {
                    moveTo(baseTop.x - 16f, baseTop.y)
                    quadraticTo(jPos.x - spread * 1.4f, jPos.y * 0.65f, jPos.x - spread * 0.55f, jPos.y + 18f)
                }
                val rightPath = Path().apply {
                    moveTo(baseTop.x + 16f, baseTop.y)
                    quadraticTo(jPos.x + spread * 1.4f, jPos.y * 0.65f, jPos.x + spread * 0.55f, jPos.y + 18f)
                }
                drawPath(leftPath, VioletLogic, style = Stroke(10f, cap = StrokeCap.Round))
                drawPath(rightPath, VioletLogic, style = Stroke(10f, cap = StrokeCap.Round))

                if (showBrainOverlay) {
                    drawPath(leftPath, ElectricCyan, style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                    drawPath(rightPath, ElectricCyan, style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                }
            }

            // Real-time contact stress gauge along bottom
            val barW = size.width * 0.80f
            val barX = size.width * 0.10f
            val barY = size.height * 0.86f
            drawRoundRect(Color(0xFF1E293B), topLeft = Offset(barX, barY), size = Size(barW, 16f), cornerRadius = CornerRadius(6f, 6f))
            // Safe window highlight [26..72] out of 120 kPa
            val safeStart = barX + (state.slipThresholdKpa / 120f) * barW
            val safeEnd = barX + (state.crushThresholdKpa / 120f) * barW
            drawRect(EmeraldOptimal.copy(alpha = 0.35f), topLeft = Offset(safeStart, barY), size = Size(safeEnd - safeStart, 16f))
            val curX = barX + (state.contactStressKpa / 120f).coerceIn(0f, 1f) * barW
            drawLine(TextPrimary, Offset(curX, barY - 4f), Offset(curX, barY + 20f), strokeWidth = 4f)
            drawLabel11(textMeasurer, "STRESS ${state.contactStressKpa.toInt()} kPa (SAFE 26–72)", Offset(barX, barY - 18f), TextPrimary)
        }
    }
}

// ==================== LAB 12: ORBITAL DEBRIS CATCHER (KALMAN) ====================

@Composable
fun KalmanTrackerCanvas(
    state: KalmanTrackerState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFF060B16))
            fun toScreen(x: Float, y: Float) = Offset(x * size.width, y * size.height)

            // Raw noisy radar dots
            if (showBrainOverlay) {
                state.rawRadarDots.forEachIndexed { idx, dot ->
                    val alpha = 0.25f + (idx.toFloat() / state.rawRadarDots.size.coerceAtLeast(1)) * 0.65f
                    drawCircle(IndustrialAmber.copy(alpha = alpha), radius = 4f, center = toScreen(dot.x, dot.y))
                }
            }

            // Predicted trajectory arc
            if (showBrainOverlay && state.predictedArc.size >= 2) {
                val path = Path().apply {
                    val f = toScreen(state.predictedArc.first().x, state.predictedArc.first().y)
                    moveTo(f.x, f.y)
                    state.predictedArc.drop(1).forEach { p ->
                        val s = toScreen(p.x, p.y)
                        lineTo(s.x, s.y)
                    }
                }
                drawPath(path, ElectricCyan.copy(alpha = 0.7f), style = Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            }

            // Kalman Covariance Uncertainty Ellipse
            val estPx = toScreen(state.estPos.x, state.estPos.y)
            if (showBrainOverlay) {
                val sigmaPx = (sqrt(state.covPosVar) * min(size.width, size.height) * 1.9f).coerceIn(14f, 120f)
                drawOval(
                    color = VioletLogic.copy(alpha = 0.20f),
                    topLeft = Offset(estPx.x - sigmaPx, estPx.y - sigmaPx * 0.72f),
                    size = Size(sigmaPx * 2f, sigmaPx * 1.44f)
                )
                drawOval(
                    color = VioletLogic,
                    topLeft = Offset(estPx.x - sigmaPx, estPx.y - sigmaPx * 0.72f),
                    size = Size(sigmaPx * 2f, sigmaPx * 1.44f),
                    style = Stroke(2f)
                )
            }

            // Estimated pose vs True capsule
            drawCircle(ElectricCyan, radius = 9f, center = estPx, style = Stroke(2.5f))
            val truePx = toScreen(state.truePos.x, state.truePos.y)
            drawRoundRect(
                color = SignalCrimson,
                topLeft = Offset(truePx.x - 10f, truePx.y - 7f),
                size = Size(20f, 14f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawLabel11(textMeasurer, "CAPSULE", Offset(truePx.x - 22f, truePx.y - 22f), SignalCrimson)

            // Orbital Interceptor
            val intPx = toScreen(state.interceptorPos.x, state.interceptorPos.y)
            drawCircle(if (state.interceptorActive) EmeraldOptimal else ElectricCyan, radius = 11f, center = intPx)
            drawLabel11(textMeasurer, "INTERCEPTOR", Offset(intPx.x - 36f, intPx.y + 14f), EmeraldOptimal)
        }
    }
}

// ==================== LAB 13: CANYON RACER (PURE PURSUIT) ====================

@Composable
fun PurePursuitCanvas(
    state: CanyonRacerState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    LabViewportFrame(
        modifier = modifier,
        borderColor = if (state.crossTrackError > 0.088f) SignalCrimson else BlueprintOutline
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFF1B120C))
            fun toScreen(x: Float, y: Float) = Offset(x * size.width, y * size.height)

            fun drawSpline(pts: List<com.example.model.Vec2>, col: Color, width: Float, dashed: Boolean = false) {
                if (pts.size < 2) return
                val p = Path().apply {
                    val f = toScreen(pts.first().x, pts.first().y)
                    moveTo(f.x, f.y)
                    pts.drop(1).forEach { pt ->
                        val s = toScreen(pt.x, pt.y)
                        lineTo(s.x, s.y)
                    }
                }
                drawPath(
                    p, col,
                    style = Stroke(width = width, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) else null)
                )
            }

            drawSpline(state.leftWallSpline, SignalCrimson.copy(alpha = 0.85f), 4f)
            drawSpline(state.rightWallSpline, SignalCrimson.copy(alpha = 0.85f), 4f)
            drawSpline(state.centerSpline, TextSecondary.copy(alpha = 0.5f), 2f, dashed = true)
            drawSpline(state.trail, EmeraldOptimal, 3f)

            val roverPx = toScreen(state.roverPos.x, state.roverPos.y)
            if (showBrainOverlay) {
                val ldPx = state.lookaheadDist * min(size.width, size.height)
                drawCircle(ElectricCyan.copy(alpha = 0.35f), radius = ldPx, center = roverPx, style = Stroke(1.8f))
                val tgtPx = toScreen(state.lookaheadTarget.x, state.lookaheadTarget.y)
                drawCircle(IndustrialAmber, radius = 7f, center = tgtPx)
                drawLine(IndustrialAmber.copy(alpha = 0.8f), roverPx, tgtPx, strokeWidth = 2f)
            }

            // Rover chassis
            val deg = Math.toDegrees(state.roverHeadingRad.toDouble()).toFloat()
            rotate(deg, pivot = roverPx) {
                drawRoundRect(ElectricCyan, topLeft = Offset(roverPx.x - 12f, roverPx.y - 8f), size = Size(24f, 16f), cornerRadius = CornerRadius(4f, 4f))
            }
        }
    }
}

// ==================== LAB 14: MED-BOT FLEET DISPATCH (BEHAVIOR TREE) ====================

@Composable
fun BehaviorTreeCanvas(
    state: BehaviorTreeState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(BlueprintMidnight)
            fun toScreen(x: Float, y: Float) = Offset(x * size.width, y * size.height)

            // Live mini Behavior Tree node bar along top
            if (showBrainOverlay) {
                val nodes = listOf(
                    "Sel:Root" to true,
                    "Seq:Charge" to state.bots.any { it.mode == MedBotMode.CHARGE_SEQUENCE },
                    "Seq:CodeBlue" to state.bots.any { it.mode == MedBotMode.EMERGENCY_SEQUENCE },
                    "Seq:Routine" to state.bots.any { it.mode == MedBotMode.ROUTINE_SEQUENCE }
                )
                val w = (size.width - 24f) / nodes.size
                nodes.forEachIndexed { idx, (label, active) ->
                    val x = 12f + idx * w
                    val col = when {
                        !active -> BlueprintOutline
                        idx == 2 -> SignalCrimson
                        idx == 1 -> IndustrialAmber
                        else -> ElectricCyan
                    }
                    drawRoundRect(
                        color = if (active) col.copy(alpha = 0.22f) else BlueprintSurface,
                        topLeft = Offset(x + 2f, 8f),
                        size = Size(w - 4f, 24f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x + 2f, 8f),
                        size = Size(w - 4f, 24f),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(if (active) 2f else 1f)
                    )
                    drawLabel11(textMeasurer, label, Offset(x + 6f, 13f), if (active) col else TextSecondary)
                }
            }

            // Charger pad
            val chgPx = toScreen(state.chargerPos.x, state.chargerPos.y)
            drawRoundRect(EmeraldOptimal.copy(alpha = 0.25f), topLeft = Offset(chgPx.x - 22f, chgPx.y - 16f), size = Size(44f, 32f), cornerRadius = CornerRadius(6f, 6f))
            drawLabel11(textMeasurer, "CHARGE", Offset(chgPx.x - 20f, chgPx.y - 6f), EmeraldOptimal)

            // Tasks
            state.tasks.forEach { t ->
                val pPx = toScreen(t.pickup.x, t.pickup.y)
                val dPx = toScreen(t.dropoff.x, t.dropoff.y)
                val col = if (t.isCodeBlue) SignalCrimson else ElectricCyan
                drawLine(col.copy(alpha = 0.35f), pPx, dPx, strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                if (!t.pickedUp) {
                    drawCircle(col, radius = 9f, center = pPx)
                    drawLabel11(textMeasurer, if (t.isCodeBlue) "BLUE ${t.timeRemainingSec.toInt()}s" else "RX", Offset(pPx.x - 16f, pPx.y - 22f), col)
                } else {
                    drawCircle(col, radius = 9f, center = dPx, style = Stroke(2.5f))
                }
            }

            // 3 Med-Bots
            state.bots.forEach { bot ->
                val bPx = toScreen(bot.pos.x, bot.pos.y)
                val col = when (bot.mode) {
                    MedBotMode.CHARGE_SEQUENCE -> IndustrialAmber
                    MedBotMode.EMERGENCY_SEQUENCE -> SignalCrimson
                    MedBotMode.ROUTINE_SEQUENCE -> ElectricCyan
                    MedBotMode.PATROL_IDLE -> EmeraldOptimal
                }
                drawCircle(col.copy(alpha = 0.25f), radius = 18f, center = bPx)
                drawCircle(col, radius = 12f, center = bPx, style = Stroke(2.5f))
                drawLabel11(textMeasurer, "B${bot.id}:${bot.battery.toInt()}%", Offset(bPx.x - 22f, bPx.y + 14f), col)
            }
        }
    }
}

// ==================== LAB 15: AQUANAUT ROV ====================

@Composable
fun UnderwaterRovCanvas(
    state: UnderwaterRovState,
    showBrainOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    LabViewportFrame(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFF041426))
            fun toScreen(x: Float, y: Float) = Offset(x * size.width, y * size.height)

            // Ruins walls
            state.ruinsWalls.forEach { w ->
                val top = min(w.top, w.bottom)
                val bot = maxOf(w.top, w.bottom)
                val tl = toScreen(w.left, top)
                val br = toScreen(w.right, bot)
                drawRect(Color(0xFF233247), topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y))
                drawRect(BlueprintOutline, topLeft = tl, size = Size(br.x - tl.x, br.y - tl.y), style = Stroke(2f))
            }

            // Recovery Dock
            val recPx = toScreen(state.recoveryZone.x, state.recoveryZone.y)
            drawCircle(EmeraldOptimal.copy(alpha = 0.22f), radius = 26f, center = recPx)
            drawCircle(EmeraldOptimal, radius = 26f, center = recPx, style = Stroke(2f))
            drawLabel11(textMeasurer, "DOCK", Offset(recPx.x - 14f, recPx.y - 6f), EmeraldOptimal)

            // Artifacts
            state.artifacts.filter { !it.delivered && !it.collected }.forEach { art ->
                val aPx = toScreen(art.pos.x, art.pos.y)
                drawRoundRect(IndustrialAmber, topLeft = Offset(aPx.x - 11f, aPx.y - 9f), size = Size(22f, 18f), cornerRadius = CornerRadius(4f, 4f))
                drawLabel11(textMeasurer, "${art.massKg.toInt()}kg", Offset(aPx.x - 12f, aPx.y - 22f), IndustrialAmber)
            }

            // ROV + Force Vectors
            val rovPx = toScreen(state.pos.x, state.pos.y)
            if (showBrainOverlay) {
                val fScale = 5.5f
                // Buoyancy (Up)
                drawLine(EmeraldOptimal, rovPx, Offset(rovPx.x, rovPx.y + state.buoyancyForceY * fScale), strokeWidth = 3f)
                // Gravity (Down)
                drawLine(SignalCrimson, rovPx, Offset(rovPx.x, rovPx.y + state.gravityForceY * fScale), strokeWidth = 3f)
                // Drag
                drawLine(VioletLogic, rovPx, Offset(rovPx.x + state.dragForce.x * 80f, rovPx.y + state.dragForce.y * 80f), strokeWidth = 2.5f)
                // Thrust
                drawLine(ElectricCyan, rovPx, Offset(rovPx.x + state.thrustForce.x * 16f, rovPx.y + state.thrustForce.y * 16f), strokeWidth = 3.5f)
            }

            drawRoundRect(ElectricCyan, topLeft = Offset(rovPx.x - 16f, rovPx.y - 11f), size = Size(32f, 22f), cornerRadius = CornerRadius(7f, 7f))
            val angRad = Math.toRadians(state.thrusterAngleDeg.toDouble()).toFloat()
            drawLine(IndustrialAmber, rovPx, Offset(rovPx.x - cos(angRad) * 20f, rovPx.y - sin(angRad) * 20f), strokeWidth = 4f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawLabel11(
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
