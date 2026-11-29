package com.example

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
import com.example.model.BehaviorTreeState
import com.example.model.CanyonRacerState
import com.example.model.CaveMapperState
import com.example.model.GridCellType
import com.example.model.HexapodGaitState
import com.example.model.KalmanTrackerState
import com.example.model.LabRenderState
import com.example.model.LabType
import com.example.model.MedBotMode
import com.example.model.PidControlMode
import com.example.model.ProduceKind
import com.example.model.QLearningMazeState
import com.example.model.QMazeCell
import com.example.model.RoboArmState
import com.example.model.SkyCraneState
import com.example.model.SlamState
import com.example.model.SoftGripperState
import com.example.model.SumoArenaState
import com.example.model.SumoFsmState
import com.example.model.SwarmBoidsState
import com.example.model.UnderwaterRovState
import com.example.model.Vec2
import com.example.model.VisionSorterState
import com.example.model.WarehouseSwarmState
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.Paint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.GeneralPath
import java.awt.geom.Line2D
import java.awt.geom.Point2D
import java.awt.geom.QuadCurve2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class LabScreenshotRendererTest {

    // Palette matching Color.kt
    private val cMidnight = Color(0x0B, 0x13, 0x20)
    private val cSurface = Color(0x11, 0x1C, 0x2E)
    private val cSurfaceHigh = Color(0x19, 0x28, 0x40)
    private val cOutline = Color(0x2E, 0x44, 0x66)
    private val cCyan = Color(0x22, 0xD3, 0xEE)
    private val cAmber = Color(0xF5, 0x9E, 0x0B)
    private val cEmerald = Color(0x10, 0xB9, 0x81)
    private val cCrimson = Color(0xEF, 0x44, 0x44)
    private val cViolet = Color(0xA7, 0x8B, 0xFA)
    private val cTextPrimary = Color(0xF1, 0xF5, 0xF9)
    private val cTextSecondary = Color(0x94, 0xA3, 0xB8)

    private fun alpha(c: Color, a: Float): Color =
        Color(c.red, c.green, c.blue, (a * 255f).toInt().coerceIn(0, 255))

    private fun loadProjectRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "app/src").exists()) cwd else cwd.parentFile ?: cwd
    }

    private fun loadFont(root: File, name: String, style: Int, size: Float): Font {
        val f = File(root, "app/src/main/res/font/$name")
        return if (f.exists()) {
            Font.createFont(Font.TRUETYPE_FONT, f).deriveFont(style, size)
        } else {
            Font(Font.MONOSPACED, style, size.toInt())
        }
    }

    @Test
    fun `render all 15 live simulation screenshots`() {
        val root = loadProjectRoot()
        val outDir = File(root, "docs/screenshots").apply { mkdirs() }

        val titleFont = loadFont(root, "space_grotesk.ttf", Font.BOLD, 22f)
        val subtitleFont = loadFont(root, "plus_jakarta_sans.ttf", Font.BOLD, 13f)
        val monoBold = loadFont(root, "jetbrains_mono.ttf", Font.BOLD, 12f)
        val monoSmall = loadFont(root, "jetbrains_mono.ttf", Font.BOLD, 10.5f)

        val outputs = linkedMapOf<String, Pair<LabType, LabRenderState>>()

        // 1. RoboArm Assembly
        run {
            var s = KinematicsEngine.createInitialState()
            s = KinematicsEngine.setTargetPoint(s, -0.22f, 0.08f)
            repeat(45) { s = KinematicsEngine.step(s, 1f / 60f, 1).state }
            s = KinematicsEngine.toggleGripper(s)
            s = KinematicsEngine.toggleElbowConfig(s)
            s = KinematicsEngine.setTargetPoint(s, 0.46f, 0.28f)
            repeat(65) { s = KinematicsEngine.step(s, 1f / 60f, 1).state }
            outputs["lab01_roboarm.png"] = LabType.ROBO_ARM to s
        }

        // 2. Cave Mapper
        run {
            var s = SensorFusionEngine.createInitialState(lidarLevel = 1)
            s = SensorFusionEngine.setAlphaTrust(s, 0.28f)
            s = SensorFusionEngine.setDriveControls(s, throttle = 0.85f, steering = 0.12f)
            repeat(110) { s = SensorFusionEngine.step(s, 1f / 60f, 0, 1, 0).state }
            s = SensorFusionEngine.setDriveControls(s, throttle = 0.70f, steering = -0.35f)
            repeat(55) { s = SensorFusionEngine.step(s, 1f / 60f, 0, 1, 0).state }
            outputs["lab02_cave_mapper.png"] = LabType.CAVE_MAPPER to s
        }

        // 3. Warehouse Swarm
        run {
            var s = PathPlannerEngine.createInitialState()
            s = PathPlannerEngine.setHeuristicWeight(s, 1.35f)
            s = PathPlannerEngine.setSafetyMargin(s, 1)
            s = PathPlannerEngine.spawnForklift(s)
            s = PathPlannerEngine.runPlanner(s)
            repeat(145) { s = PathPlannerEngine.step(s, 1f / 60f, 1).state }
            outputs["lab03_warehouse_swarm.png"] = LabType.WAREHOUSE_SWARM to s
        }

        // 4. SumoBot Arena
        run {
            var s = SumoFsmEngine.createInitialState()
            s = SumoFsmEngine.setSearchSpinSpeed(s, 3.0f)
            s = SumoFsmEngine.setChargeTriggerDist(s, 0.82f)
            repeat(95) { s = SumoFsmEngine.step(s, 1f / 60f, 1, 1).state }
            outputs["lab04_sumo_arena.png"] = LabType.SUMO_ARENA to s
        }

        // 5. Sky-Crane Rescue
        run {
            var s = PidPhysicsEngine.createInitialState()
            s = PidPhysicsEngine.setControlMode(s, PidControlMode.FULL_PID)
            s = PidPhysicsEngine.setPidGains(s, kp = 2.2f, ki = 0.42f, kd = 2.3f)
            repeat(150) { s = PidPhysicsEngine.step(s, 1f / 60f, 1).state }
            outputs["lab05_sky_crane.png"] = LabType.SKY_CRANE to s
        }

        // 6. Disaster Zone Scout (SLAM)
        run {
            var s = SlamEngine.createInitialState()
            repeat(190) { s = SlamEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab06_disaster_scout.png"] = LabType.DISASTER_SCOUT to s
        }

        // 7. AgriBot Harvest Sorter
        run {
            var s = VisionSorterEngine.createInitialState()
            repeat(130) { s = VisionSorterEngine.step(s, 1f / 60f, emptyMap()).state }
            s = VisionSorterEngine.applyControlInput(s, LabControlInput.VisionTriggerDiverter)
            repeat(6) { s = VisionSorterEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab07_agribot_sorter.png"] = LabType.AGRIBOT_SORTER to s
        }

        // 8. Reef Patrol Swarm
        run {
            var s = SwarmBoidsEngine.createInitialState()
            repeat(160) { s = SwarmBoidsEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab08_reef_patrol.png"] = LabType.REEF_PATROL to s
        }

        // 9. Volcano Hexapod
        run {
            var s = HexapodGaitEngine.createInitialState()
            s = HexapodGaitEngine.applyControlInput(
                s,
                LabControlInput.HexapodGait(phaseOffset = 0.24f, stepHeight = 0.72f, strideFreq = 1.45f)
            )
            repeat(145) { s = HexapodGaitEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab09_volcano_hexapod.png"] = LabType.VOLCANO_HEXAPOD to s
        }

        // 10. Micro-Mouse Learner (Q-Learning)
        run {
            var s = QLearningMazeEngine.createInitialState()
            s = QLearningMazeEngine.applyControlInput(s, LabControlInput.QLearningToggleSpeed)
            repeat(680) { s = QLearningMazeEngine.step(s, 0.05f, emptyMap()).state }
            outputs["lab10_micromouse_ql.png"] = LabType.MICROMOUSE_QL to s
        }

        // 11. Deep-Sea Soft Gripper
        run {
            var s = SoftGripperEngine.createInitialState()
            s = SoftGripperEngine.applyControlInput(
                s,
                LabControlInput.SoftGripperParams(pressureKpa = 52f, pulseWidth = 0.65f, stiffness = 0.50f)
            )
            repeat(75) { s = SoftGripperEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab11_soft_gripper.png"] = LabType.DEEPSEA_SOFT_GRIPPER to s
        }

        // 12. Orbital Debris Catcher (Kalman)
        run {
            var s = KalmanTrackerEngine.createInitialState()
            repeat(115) { s = KalmanTrackerEngine.step(s, 1f / 60f, emptyMap()).state }
            s = KalmanTrackerEngine.applyControlInput(s, LabControlInput.KalmanLaunchIntercept)
            repeat(20) { s = KalmanTrackerEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab12_orbital_debris.png"] = LabType.ORBITAL_DEBRIS to s
        }

        // 13. Canyon Racer (Pure Pursuit)
        run {
            var s = PurePursuitEngine.createInitialState()
            repeat(175) { s = PurePursuitEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab13_canyon_racer.png"] = LabType.CANYON_RACER to s
        }

        // 14. Med-Bot Fleet Dispatch (Behavior Trees)
        run {
            var s = BehaviorTreeEngine.createInitialState()
            repeat(160) { s = BehaviorTreeEngine.step(s, 0.04f, emptyMap()).state }
            outputs["lab14_medbot_dispatch.png"] = LabType.MEDBOT_DISPATCH to s
        }

        // 15. Aquanaut ROV
        run {
            var s = UnderwaterRovEngine.createInitialState()
            s = UnderwaterRovEngine.applyControlInput(
                s,
                LabControlInput.RovControls(ballastTrim = 0.52f, thrusterAngleDeg = -18f, ffGain = 0.8f, throttle = 0.72f)
            )
            repeat(110) { s = UnderwaterRovEngine.step(s, 1f / 60f, emptyMap()).state }
            outputs["lab15_aquanaut_rov.png"] = LabType.AQUANAUT_ROV to s
        }

        outputs.forEach { (filename, pair) ->
            val (lab, state) = pair
            val file = File(outDir, filename)
            val img = renderLabScreenshot(lab, state, titleFont, subtitleFont, monoBold, monoSmall)
            ImageIO.write(img, "png", file)
            assertTrue("Expected $filename to be generated", file.exists() && file.length() > 5_000L)
        }
    }

    private fun renderLabScreenshot(
        lab: LabType,
        state: LabRenderState,
        titleFont: Font,
        subtitleFont: Font,
        monoBold: Font,
        monoSmall: Font
    ): BufferedImage {
        val w = 960
        val h = 760
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

        // Screen Background
        g.color = cMidnight
        g.fillRect(0, 0, w, h)

        // Top App Bar
        g.color = cTextPrimary
        g.font = titleFont
        g.drawString(lab.title, 24, 38)

        g.color = cCyan
        g.font = subtitleFont
        g.drawString("${lab.numberLabel} • ${lab.pillar.uppercase()}", 24, 58)

        // Battery badge + Robot Brain active pill on right
        val batStr = "BAT ${state.batteryPct.toInt()}%"
        drawPill(g, w - 280, 20, 108, 32, cSurfaceHigh, cOutline, if (state.batteryPct > 30f) cEmerald else cCrimson, batStr, monoBold)
        drawPill(g, w - 160, 20, 136, 32, alpha(cViolet, 0.22f), cViolet, cViolet, "ROBOT BRAIN", monoBold)

        // Simulation Viewport Frame
        val vx = 24f
        val vy = 76f
        val vw = w - 48f
        val vh = 516f

        val clipShape = RoundRectangle2D.Float(vx, vy, vw, vh, 24f, 24f)
        val prevClip = g.clip
        g.clip = clipShape

        g.color = cMidnight
        g.fillRect(vx.toInt(), vy.toInt(), vw.toInt(), vh.toInt())

        g.translate(vx.toDouble(), vy.toDouble())
        when (state) {
            is RoboArmState -> drawRoboArm(g, state, vw, vh, monoSmall)
            is CaveMapperState -> drawCaveMapper(g, state, vw, vh, monoSmall)
            is WarehouseSwarmState -> drawWarehouse(g, state, vw, vh, monoSmall)
            is SumoArenaState -> drawSumoArena(g, state, vw, vh, monoSmall)
            is SkyCraneState -> drawSkyCrane(g, state, vw, vh, monoSmall)
            is SlamState -> drawSlam(g, state, vw, vh, monoSmall)
            is VisionSorterState -> drawVision(g, state, vw, vh, monoSmall)
            is SwarmBoidsState -> drawBoids(g, state, vw, vh)
            is HexapodGaitState -> drawHexapod(g, state, vw, vh, monoSmall)
            is QLearningMazeState -> drawQLearning(g, state, vw, vh, monoSmall)
            is SoftGripperState -> drawSoftGripper(g, state, vw, vh, monoSmall)
            is KalmanTrackerState -> drawKalman(g, state, vw, vh, monoSmall)
            is CanyonRacerState -> drawPurePursuit(g, state, vw, vh)
            is BehaviorTreeState -> drawBehaviorTree(g, state, vw, vh, monoSmall)
            is UnderwaterRovState -> drawRov(g, state, vw, vh, monoSmall)
        }
        g.translate(-vx.toDouble(), -vy.toDouble())
        g.clip = prevClip

        val borderCol = when (state) {
            is RoboArmState -> if (state.nearSingularity) cCrimson else cOutline
            is CaveMapperState -> if (state.collided) cCrimson else if (state.inMudZone) cAmber else cOutline
            is HexapodGaitState -> if (state.isStaticallyStable) cOutline else cCrimson
            else -> cOutline
        }
        g.color = borderCol
        g.stroke = BasicStroke(2f)
        g.draw(clipShape)

        // Bottom Robot Brain Telemetry Console Card
        val cy = vy + vh + 16f
        val ch = h - cy - 18f
        val consoleBox = RoundRectangle2D.Float(vx, cy, vw, ch, 20f, 20f)
        g.color = cSurface
        g.fill(consoleBox)
        g.color = cOutline
        g.stroke = BasicStroke(1.5f)
        g.draw(consoleBox)

        g.font = subtitleFont
        g.color = cTextPrimary
        g.drawString(sanitizeForFont(state.statusMessage, subtitleFont), vx + 16f, cy + 26f)

        val innerBox = RoundRectangle2D.Float(vx + 14f, cy + 38f, vw - 28f, ch - 50f, 12f, 12f)
        g.color = cMidnight
        g.fill(innerBox)

        g.font = monoBold
        g.color = cCyan
        state.brainLines.take(3).forEachIndexed { idx, line ->
            g.drawString("> ${sanitizeForFont(line, monoBold)}", vx + 26f, cy + 62f + idx * 24f)
        }

        g.dispose()
        return img
    }

    private fun drawPill(
        g: Graphics2D, x: Int, y: Int, w: Int, h: Int,
        bg: Color, border: Color, fg: Color, text: String, font: Font
    ) {
        val rr = RoundRectangle2D.Float(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), 12f, 12f)
        g.color = bg
        g.fill(rr)
        g.color = border
        g.stroke = BasicStroke(1.5f)
        g.draw(rr)
        g.font = font
        g.color = fg
        val fm = g.fontMetrics
        val tx = x + (w - fm.stringWidth(text)) / 2f
        val ty = y + (h - fm.height) / 2f + fm.ascent
        g.drawString(text, tx, ty)
    }

    private fun drawBlueprintGrid(g: Graphics2D, w: Float, h: Float, step: Float = 42f) {
        g.color = alpha(cOutline, 0.28f)
        g.stroke = BasicStroke(1f)
        var x = step
        while (x < w) {
            g.draw(Line2D.Float(x, 0f, x, h))
            x += step
        }
        var y = step
        while (y < h) {
            g.draw(Line2D.Float(0f, y, w, y))
            y += step
        }
    }

    private fun dashedStroke(width: Float, on: Float = 10f, off: Float = 7f) =
        BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, floatArrayOf(on, off), 0f)

    private fun sanitizeForFont(text: String, font: Font): String {
        val normalized = text
            .replace("\u0302", "")
            .replace("θ", "theta")
            .replace("ε", "eps")
            .replace("α", "alpha")
            .replace("γ", "gamma")
            .replace("Δ", "d")
            .replace("←", "<-")
            .replace("→", "->")
            .replace("•", "-")
            .replace("°", "deg")
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            sb.append(if (font.canDisplay(ch)) ch else ' ')
        }
        return sb.toString()
    }

    private fun drawSmallLabel(g: Graphics2D, text: String, x: Float, y: Float, color: Color, font: Font) {
        g.font = font
        g.color = color
        g.drawString(sanitizeForFont(text, font), x, y + 11f)
    }

    // ---- LAB 1 ----
    private fun drawRoboArm(g: Graphics2D, s: RoboArmState, w: Float, h: Float, font: Font) {
        drawBlueprintGrid(g, w, h)
        val scale = min(w * 0.46f, h * 0.78f)
        val ox = w * 0.5f
        val oy = h * 0.84f
        fun sx(wx: Float) = ox + wx * scale
        fun sy(wy: Float) = oy - wy * scale

        val maxReachPx = (s.link1Length + s.link2Length) * scale
        val minReachPx = abs(s.link1Length - s.link2Length) * scale
        val ringCol = if (s.nearSingularity) cCrimson else alpha(cCyan, 0.4f)
        g.color = ringCol
        g.stroke = dashedStroke(if (s.nearSingularity) 3f else 2f, 12f, 8f)
        g.draw(Ellipse2D.Float(ox - maxReachPx, oy - maxReachPx, maxReachPx * 2f, maxReachPx * 2f))
        g.color = alpha(ringCol, 0.45f)
        g.stroke = dashedStroke(1.5f, 8f, 8f)
        g.draw(Ellipse2D.Float(ox - minReachPx, oy - minReachPx, minReachPx * 2f, minReachPx * 2f))

        // Conveyor
        val cx1 = sx(-0.94f)
        val cy1 = sy(0.08f)
        val cx2 = sx(-0.08f)
        g.color = Color(0x1E, 0x29, 0x3B)
        g.fill(RoundRectangle2D.Float(cx1, cy1, cx2 - cx1, 22f, 8f, 8f))
        g.color = alpha(cCyan, 0.6f)
        g.stroke = BasicStroke(2f)
        g.draw(Line2D.Float(cx1, cy1, cx2, cy1))

        // Bins
        s.bins.forEach { bin ->
            val bx1 = sx(bin.x - bin.width / 2f)
            val by1 = sy(bin.y + 0.08f)
            val bx2 = sx(bin.x + bin.width / 2f)
            val by2 = sy(bin.y - 0.04f)
            val rr = RoundRectangle2D.Float(bx1, by1, bx2 - bx1, by2 - by1, 8f, 8f)
            g.color = alpha(cEmerald, 0.22f)
            g.fill(rr)
            g.color = cEmerald
            g.stroke = BasicStroke(2.5f)
            g.draw(rr)
            drawSmallLabel(g, "BIN ${bin.id} (${bin.filledCount})", bx1 + 6f, by2 + 4f, cEmerald, font)
        }

        // Obstacles
        s.obstacles.forEach { obs ->
            val tlx = sx(obs.left)
            val tly = sy(obs.top)
            val brx = sx(obs.right)
            val bry = sy(obs.bottom)
            g.color = alpha(cCrimson, 0.25f)
            g.fillRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
            g.color = cCrimson
            g.stroke = BasicStroke(2.5f)
            g.drawRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
            drawSmallLabel(g, obs.label, tlx + 8f, tly + 6f, cCrimson, font)
        }

        // Chips
        s.chips.forEach { chip ->
            val px = sx(chip.x)
            val py = sy(chip.y)
            val col = when {
                chip.placed -> cEmerald
                chip.picked -> cAmber
                else -> cCyan
            }
            g.color = col
            g.fill(RoundRectangle2D.Float(px - 14f, py - 9f, 28f, 18f, 5f, 5f))
            drawSmallLabel(g, "#${chip.id}", px - 8f, py - 24f, col, font)
        }

        // Reticle
        val tx = sx(s.targetX)
        val ty = sy(s.targetY)
        val retCol = if (s.nearSingularity) cCrimson else cAmber
        g.color = retCol
        g.stroke = BasicStroke(2f)
        g.draw(Ellipse2D.Float(tx - 14f, ty - 14f, 28f, 28f))
        g.draw(Line2D.Float(tx - 18f, ty, tx + 18f, ty))
        g.draw(Line2D.Float(tx, ty - 18f, tx, ty + 18f))

        // Arm links
        val ex = sx(s.elbowX)
        val ey = sy(s.elbowY)
        val eex = sx(s.endEffectorX)
        val eey = sy(s.endEffectorY)

        g.color = Color(0x47, 0x55, 0x69)
        g.stroke = BasicStroke(18f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(ox, oy, ex, ey))
        g.color = cCyan
        g.stroke = BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(ox, oy, ex, ey))

        g.color = Color(0x64, 0x74, 0x8B)
        g.stroke = BasicStroke(14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(ex, ey, eex, eey))
        g.color = if (s.nearSingularity) cCrimson else cAmber
        g.stroke = BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(ex, ey, eex, eey))

        // Joints & Gripper
        g.color = Color(0x0F, 0x17, 0x2A)
        g.fill(Ellipse2D.Float(ox - 15f, oy - 15f, 30f, 30f))
        g.color = cCyan
        g.stroke = BasicStroke(3f)
        g.draw(Ellipse2D.Float(ox - 15f, oy - 15f, 30f, 30f))

        g.color = Color(0x0F, 0x17, 0x2A)
        g.fill(Ellipse2D.Float(ex - 11f, ey - 11f, 22f, 22f))
        g.color = cAmber
        g.stroke = BasicStroke(2.5f)
        g.draw(Ellipse2D.Float(ex - 11f, ey - 11f, 22f, 22f))

        val spread = if (s.gripperClosed) 6f else 15f
        g.color = cTextPrimary
        g.stroke = BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(eex - spread, eey, eex - spread, eey + 16f))
        g.draw(Line2D.Float(eex + spread, eey, eex + spread, eey + 16f))
        g.color = if (s.gripperClosed) cEmerald else cTextPrimary
        g.fill(Ellipse2D.Float(eex - 7f, eey - 7f, 14f, 14f))
    }

    // ---- LAB 2 ----
    private fun drawCaveMapper(g: Graphics2D, s: CaveMapperState, w: Float, h: Float, font: Font) {
        drawBlueprintGrid(g, w, h)
        fun sx(x: Float) = x * w
        fun sy(y: Float) = y * h

        s.mudZones.forEach { mud ->
            val cx = sx(mud.center.x)
            val cy = sy(mud.center.y)
            val r = mud.radius * min(w, h)
            val paint: Paint = RadialGradientPaint(
                Point2D.Float(cx, cy), r, floatArrayOf(0f, 1f),
                arrayOf(alpha(Color(0x78, 0x35, 0x0F), 0.7f), alpha(Color(0x45, 0x1A, 0x03), 0.25f))
            )
            g.paint = paint
            g.fill(Ellipse2D.Float(cx - r, cy - r, r * 2f, r * 2f))
            g.color = alpha(cAmber, 0.55f)
            g.stroke = dashedStroke(1.8f, 8f, 6f)
            g.draw(Ellipse2D.Float(cx - r, cy - r, r * 2f, r * 2f))
            drawSmallLabel(g, "MUD", cx - 12f, cy - 8f, alpha(cAmber, 0.85f), font)
        }

        s.walls.forEach { wall ->
            val tlx = sx(wall.left)
            val tly = sy(min(wall.top, wall.bottom))
            val brx = sx(wall.right)
            val bry = sy(maxOf(wall.top, wall.bottom))
            g.color = Color(0x1E, 0x29, 0x3B)
            g.fillRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
            g.color = cOutline
            g.stroke = BasicStroke(2f)
            g.drawRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
        }

        s.landmarks.forEach { lm ->
            val px = sx(lm.x)
            val py = sy(lm.y)
            g.color = alpha(cAmber, 0.28f)
            g.fill(Ellipse2D.Float(px - 12f, py - 12f, 24f, 24f))
            g.color = cAmber
            g.fill(Ellipse2D.Float(px - 6f, py - 6f, 12f, 12f))
        }

        s.waypoints.forEachIndexed { idx, wp ->
            val px = sx(wp.x)
            val py = sy(wp.y)
            val done = idx < s.currentWaypointIndex
            val active = idx == s.currentWaypointIndex
            val col = if (done) cEmerald else if (active) cCyan else alpha(cTextSecondary, 0.45f)
            g.color = alpha(col, if (active) 0.25f else 0.12f)
            val outerR = if (active) 20f else 13f
            g.fill(Ellipse2D.Float(px - outerR, py - outerR, outerR * 2f, outerR * 2f))
            val innerR = if (active) 10f else 7f
            g.color = col
            g.stroke = BasicStroke(2.5f)
            g.draw(Ellipse2D.Float(px - innerR, py - innerR, innerR * 2f, innerR * 2f))
            drawSmallLabel(g, "WP${idx + 1}", px - 12f, py - 24f, col, font)
        }

        val tcx = sx(s.truePos.x)
        val tcy = sy(s.truePos.y)
        s.lidarRays.forEach { ray ->
            val hx = sx(ray.hitPoint.x)
            val hy = sy(ray.hitPoint.y)
            g.color = if (ray.hitLandmark) alpha(cAmber, 0.7f) else alpha(cCyan, 0.28f)
            g.stroke = BasicStroke(if (ray.hitLandmark) 2.2f else 1.2f)
            g.draw(Line2D.Float(tcx, tcy, hx, hy))
            g.color = if (ray.hitLandmark) cAmber else alpha(cCyan, 0.75f)
            g.fill(Ellipse2D.Float(hx - 2.6f, hy - 2.6f, 5.2f, 5.2f))
        }

        drawPolyline(g, s.trueTrail.map { sx(it.x) to sy(it.y) }, alpha(cCyan, 0.65f), 2.2f, false)
        drawPolyline(g, s.estTrail.map { sx(it.x) to sy(it.y) }, alpha(cViolet, 0.75f), 2.2f, true)

        val ecx = sx(s.estPos.x)
        val ecy = sy(s.estPos.y)
        g.color = alpha(cCrimson, 0.75f)
        g.stroke = dashedStroke(1.8f, 6f, 6f)
        g.draw(Line2D.Float(tcx, tcy, ecx, ecy))

        drawRover(g, ecx, ecy, s.estHeadingRad, cViolet, ghost = true)
        drawSmallLabel(g, "GHOST", ecx - 18f, ecy + 16f, cViolet, font)
        drawRover(g, tcx, tcy, s.trueHeadingRad, cCyan, ghost = false)
        drawSmallLabel(g, "TRUE", tcx - 14f, tcy - 26f, cCyan, font)
    }

    private fun drawRover(g: Graphics2D, cx: Float, cy: Float, heading: Float, col: Color, ghost: Boolean) {
        val old = g.transform
        g.rotate(heading.toDouble(), cx.toDouble(), cy.toDouble())
        val rect = RoundRectangle2D.Float(cx - 14f, cy - 10f, 28f, 20f, 6f, 6f)
        if (!ghost) {
            g.color = alpha(col, 0.3f)
            g.fill(rect)
            g.stroke = BasicStroke(2.4f)
        } else {
            g.stroke = dashedStroke(2.2f, 6f, 4f)
        }
        g.color = col
        g.draw(rect)
        g.stroke = BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(cx, cy, cx + 18f, cy))
        g.transform = old
    }

    private fun drawPolyline(g: Graphics2D, pts: List<Pair<Float, Float>>, col: Color, width: Float, dashed: Boolean) {
        if (pts.size < 2) return
        val path = GeneralPath()
        path.moveTo(pts.first().first, pts.first().second)
        pts.drop(1).forEach { (x, y) -> path.lineTo(x, y) }
        g.color = col
        g.stroke = if (dashed) dashedStroke(width, 8f, 6f) else BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(path)
    }

    // ---- LAB 3 ----
    private fun drawWarehouse(g: Graphics2D, s: WarehouseSwarmState, w: Float, h: Float, font: Font) {
        val cw = w / s.cols
        val ch = h / s.rows
        for (r in 0 until s.rows) {
            for (c in 0 until s.cols) {
                val cell = s.grid.getOrNull(r * s.cols + c) ?: GridCellType.EMPTY
                val x = c * cw
                val y = r * ch
                when (cell) {
                    GridCellType.SHELF -> {
                        g.color = Color(0x28, 0x35, 0x48)
                        g.fillRect(x.toInt(), y.toInt(), cw.toInt() + 1, ch.toInt() + 1)
                        g.color = cOutline
                        g.stroke = BasicStroke(1.5f)
                        g.drawRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        g.color = alpha(cOutline, 0.5f)
                        g.draw(Line2D.Float(x, y, x + cw, y + ch))
                    }
                    GridCellType.CHARGER -> {
                        g.color = alpha(cEmerald, 0.25f)
                        g.fillRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        g.color = cEmerald
                        g.stroke = BasicStroke(2f)
                        g.drawRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        drawSmallLabel(g, "CHG", x + 6f, y + ch * 0.35f, cEmerald, font)
                    }
                    GridCellType.EMPTY -> {
                        g.color = alpha(cOutline, 0.25f)
                        g.stroke = BasicStroke(1f)
                        g.drawRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                    }
                }
            }
        }

        s.exploredOrder.take(s.animatedExploredCount).forEach { node ->
            g.color = alpha(cCyan, 0.24f)
            g.fillRect((node.col * cw + 2f).toInt(), (node.row * ch + 2f).toInt(), (cw - 4f).toInt(), (ch - 4f).toInt())
        }
        s.frontierNodes.forEach { node ->
            g.color = alpha(cViolet, 0.35f)
            g.stroke = BasicStroke(1.5f)
            g.drawRect((node.col * cw + 3f).toInt(), (node.row * ch + 3f).toInt(), (cw - 6f).toInt(), (ch - 6f).toInt())
        }
        if (s.optimalPath.size >= 2) {
            drawPolyline(
                g,
                s.optimalPath.map { (it.col + 0.5f) * cw to (it.row + 0.5f) * ch },
                cEmerald, 5f, false
            )
        }
        val gx = (s.goal.col + 0.5f) * cw
        val gy = (s.goal.row + 0.5f) * ch
        val gr = min(cw, ch) * 0.36f
        g.color = cEmerald
        g.fill(Ellipse2D.Float(gx - gr, gy - gr, gr * 2f, gr * 2f))
        drawSmallLabel(g, "DOCK", gx - 14f, gy - 6f, cMidnight, font)

        s.forklifts.forEach { fk ->
            val fx = fk.pos.x * cw
            val fy = fk.pos.y * ch
            val r = min(cw, ch) * 0.34f
            g.color = cAmber
            g.fill(RoundRectangle2D.Float(fx - r, fy - r * 0.8f, r * 2f, r * 1.6f, 6f, 6f))
            drawSmallLabel(g, "FK", fx - 7f, fy - 6f, cMidnight, font)
        }

        val rx = s.robotPos.x * cw
        val ry = s.robotPos.y * ch
        val rr = min(cw, ch) * 0.35f
        g.color = cCyan
        g.fill(Ellipse2D.Float(rx - rr, ry - rr, rr * 2f, rr * 2f))
        g.color = cTextPrimary
        g.fill(Ellipse2D.Float(rx - rr * 0.45f, ry - rr * 0.45f, rr * 0.9f, rr * 0.9f))
    }

    // ---- LAB 4 ----
    private fun drawSumoArena(g: Graphics2D, s: SumoArenaState, w: Float, h: Float, font: Font) {
        drawBlueprintGrid(g, w, h)
        val cx = w * 0.5f
        val cy = h * 0.54f
        val ringPx = min(w, h) * 0.38f
        val scale = ringPx / s.ringRadius

        val fsmStates = SumoFsmState.entries
        val chipW = (w - 32f) / 3f
        fsmStates.forEachIndexed { i, fsm ->
            val active = s.player.fsmState == fsm
            val x = 16f + i * chipW
            val col = when (fsm) {
                SumoFsmState.SEARCH -> cCyan
                SumoFsmState.CHARGE -> cAmber
                SumoFsmState.EDGE_RETREAT -> cCrimson
            }
            val rr = RoundRectangle2D.Float(x + 4f, 12f, chipW - 8f, 30f, 8f, 8f)
            g.color = if (active) alpha(col, 0.26f) else cSurface
            g.fill(rr)
            g.color = if (active) col else cOutline
            g.stroke = BasicStroke(if (active) 2.5f else 1f)
            g.draw(rr)
            drawSmallLabel(g, fsm.label, x + 16f, 19f, if (active) col else cTextSecondary, font)
        }

        g.color = Color(0x15, 0x22, 0x36)
        g.fill(Ellipse2D.Float(cx - ringPx, cy - ringPx, ringPx * 2f, ringPx * 2f))
        g.color = if (s.playerEdgeTriggered) cCrimson else alpha(cTextPrimary, 0.85f)
        g.stroke = BasicStroke(7f)
        g.draw(Ellipse2D.Float(cx - ringPx, cy - ringPx, ringPx * 2f, ringPx * 2f))

        g.color = alpha(cTextSecondary, 0.35f)
        g.stroke = BasicStroke(3f)
        g.draw(Line2D.Float(cx - 14f, cy - 24f, cx - 14f, cy + 24f))
        g.draw(Line2D.Float(cx + 14f, cy - 24f, cx + 14f, cy + 24f))

        fun sx(x: Float) = cx + x * scale
        fun sy(y: Float) = cy + y * scale

        val px = sx(s.player.pos.x)
        val py = sy(s.player.pos.y)
        val coneDist = s.chargeTriggerDist * scale
        val sweep = 41f
        val deg = Math.toDegrees(s.player.headingRad.toDouble()).toFloat()
        g.color = if (s.playerUltrasonicDist != null) alpha(cAmber, 0.28f) else alpha(cCyan, 0.16f)
        g.fill(Arc2D.Float(px - coneDist, py - coneDist, coneDist * 2f, coneDist * 2f, -(deg + sweep / 2f), sweep, Arc2D.PIE))

        listOf(Triple(s.opponent, cCrimson, "RIVAL"), Triple(s.player, cCyan, "YOU")).forEach { (bot, col, label) ->
            val bx = sx(bot.pos.x)
            val by = sy(bot.pos.y)
            val rad = bot.radius * scale
            val old = g.transform
            g.rotate(bot.headingRad.toDouble(), bx.toDouble(), by.toDouble())
            g.color = alpha(col, 0.28f)
            g.fill(Ellipse2D.Float(bx - rad, by - rad, rad * 2f, rad * 2f))
            g.color = col
            g.stroke = BasicStroke(3f)
            g.draw(Ellipse2D.Float(bx - rad, by - rad, rad * 2f, rad * 2f))
            g.color = cTextPrimary
            g.stroke = BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(Line2D.Float(bx + rad * 0.7f, by - rad * 0.65f, bx + rad * 0.7f, by + rad * 0.65f))
            g.color = col
            g.stroke = BasicStroke(3f)
            g.draw(Line2D.Float(bx, by, bx + rad * 0.95f, by))
            g.transform = old
            drawSmallLabel(g, label, bx - 16f, by - rad - 18f, col, font)
        }
    }

    // ---- LAB 5 ----
    private fun drawSkyCrane(g: Graphics2D, s: SkyCraneState, w: Float, h: Float, font: Font) {
        drawBlueprintGrid(g, w, h)
        val shaftW = w * 0.44f
        val oscLeft = shaftW + 14f
        val oscW = w - oscLeft - 16f

        g.color = cOutline
        g.stroke = BasicStroke(2f)
        g.draw(Line2D.Float(shaftW, 12f, shaftW, h - 12f))

        fun altToY(alt: Float): Float {
            val norm = ((alt - 4f) / 96f).coerceIn(0f, 1f)
            return h - 26f - norm * (h - 48f)
        }

        val targetY = altToY(s.targetAltitude)
        g.color = cAmber
        g.stroke = dashedStroke(2.5f, 10f, 6f)
        g.draw(Line2D.Float(14f, targetY, shaftW - 12f, targetY))
        drawSmallLabel(g, "SET ${s.targetAltitude.toInt()}m", 16f, targetY - 18f, cAmber, font)

        val padY = altToY(s.padAltitude)
        val padRr = RoundRectangle2D.Float(shaftW * 0.22f, padY, shaftW * 0.56f, 14f, 6f, 6f)
        g.color = alpha(cEmerald, 0.25f)
        g.fill(padRr)
        g.color = cEmerald
        g.stroke = BasicStroke(2f)
        g.draw(padRr)

        val droneX = shaftW * 0.5f + s.windForce * 5f
        val droneY = altToY(s.altitude)
        val podY = droneY + 34f

        g.color = cTextSecondary
        g.stroke = BasicStroke(2f)
        g.draw(Line2D.Float(droneX, droneY + 6f, droneX, podY))
        val podCol = if (s.podIntegrityPct > 70f) cEmerald else if (s.podIntegrityPct > 35f) cAmber else cCrimson
        g.color = podCol
        g.fill(RoundRectangle2D.Float(droneX - 14f, podY, 28f, 18f, 6f, 6f))
        drawSmallLabel(g, "${s.payloadMassKg.toInt()}kg", droneX - 12f, podY + 20f, podCol, font)

        g.color = cCyan
        g.stroke = BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(droneX - 28f, droneY, droneX + 28f, droneY))
        g.color = cTextPrimary
        g.fill(Ellipse2D.Float(droneX - 7f, droneY - 7f, 14f, 14f))

        val thrustLen = (s.controlOutput * 26f).coerceAtLeast(3f)
        g.color = cAmber
        g.stroke = BasicStroke(4f)
        g.draw(Line2D.Float(droneX - 22f, droneY + 4f, droneX - 22f, droneY + 4f + thrustLen))
        g.draw(Line2D.Float(droneX + 22f, droneY + 4f, droneX + 22f, droneY + 4f + thrustLen))

        val oscTop = 32f
        val oscH = h - 52f
        val oscBox = RoundRectangle2D.Float(oscLeft, oscTop, oscW, oscH, 12f, 12f)
        g.color = Color(0x07, 0x0D, 0x17)
        g.fill(oscBox)
        g.color = cOutline
        g.stroke = BasicStroke(1.5f)
        g.draw(oscBox)
        drawSmallLabel(g, "OSCILLOSCOPE (Alt vs Set)", oscLeft + 8f, 12f, cCyan, font)

        val samples = s.oscilloscope
        if (samples.size >= 2) {
            fun sampleY(alt: Float): Float {
                val norm = ((alt - 4f) / 96f).coerceIn(0f, 1f)
                return oscTop + oscH - 12f - norm * (oscH - 24f)
            }
            val tgtPts = samples.mapIndexed { idx, smp ->
                oscLeft + 10f + (idx.toFloat() / (samples.size - 1)) * (oscW - 20f) to sampleY(smp.targetAlt)
            }
            val actPts = samples.mapIndexed { idx, smp ->
                oscLeft + 10f + (idx.toFloat() / (samples.size - 1)) * (oscW - 20f) to sampleY(smp.actualAlt)
            }
            drawPolyline(g, tgtPts, cAmber, 2f, true)
            drawPolyline(g, actPts, cCyan, 3f, false)
        }
    }

    // ---- LAB 6 ----
    private fun drawSlam(g: Graphics2D, s: SlamState, w: Float, h: Float, font: Font) {
        val cw = w / s.gridCols
        val ch = h / s.gridRows
        for (r in 0 until s.gridRows) {
            for (c in 0 until s.gridCols) {
                val idx = r * s.gridCols + c
                val lo = s.logOddsGrid.getOrNull(idx) ?: 0f
                val prob = 1f / (1f + exp(-lo))
                val x = c * cw
                val y = r * ch
                val cellCol = when {
                    prob >= s.confidenceThreshold -> alpha(cTextPrimary, 0.85f)
                    prob <= (1f - s.confidenceThreshold) -> alpha(cCyan, 0.22f)
                    else -> Color(0x0A, 0x10, 0x1C)
                }
                g.color = cellCol
                g.fillRect(x.toInt(), y.toInt(), cw.toInt() + 1, ch.toInt() + 1)
                if (abs(lo) > 0.15f) {
                    g.color = if (lo > 0f) alpha(cCrimson, prob * 0.45f) else alpha(cEmerald, 0.14f)
                    g.fillRect(x.toInt(), y.toInt(), cw.toInt() + 1, ch.toInt() + 1)
                }
                g.color = alpha(cOutline, 0.18f)
                g.stroke = BasicStroke(0.8f)
                g.drawRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
            }
        }
        val hx = s.homeBase.x * cw
        val hy = s.homeBase.y * ch
        val hr = cw * 0.55f
        g.color = alpha(cEmerald, 0.25f)
        g.fill(Ellipse2D.Float(hx - hr, hy - hr, hr * 2f, hr * 2f))
        drawSmallLabel(g, "BASE", hx - 14f, hy + 10f, cEmerald, font)

        s.currentFrontier?.let { f ->
            val fx = (f.col + 0.5f) * cw
            val fy = (f.row + 0.5f) * ch
            val fr = cw * 0.35f
            g.color = cViolet
            g.stroke = BasicStroke(2f)
            g.draw(Ellipse2D.Float(fx - fr, fy - fr, fr * 2f, fr * 2f))
            drawSmallLabel(g, "FRNT", fx - 14f, fy - 18f, cViolet, font)
        }

        s.beacons.forEach { b ->
            val bx = b.pos.x * cw
            val by = b.pos.y * ch
            val br = cw * if (b.found) 0.35f else 0.22f
            if (b.found) {
                g.color = cAmber
                g.fill(Ellipse2D.Float(bx - br, by - br, br * 2f, br * 2f))
                drawSmallLabel(g, "SOS", bx - 10f, by - 18f, cAmber, font)
            } else {
                g.color = alpha(cAmber, 0.3f)
                g.stroke = BasicStroke(1.5f)
                g.draw(Ellipse2D.Float(bx - br, by - br, br * 2f, br * 2f))
            }
        }

        val dx = s.dronePos.x * cw
        val dy = s.dronePos.y * ch
        s.lidarRays.forEach { ray ->
            g.color = alpha(cCyan, 0.32f)
            g.stroke = BasicStroke(1.3f)
            g.draw(Line2D.Float(dx, dy, ray.hitPoint.x * cw, ray.hitPoint.y * ch))
        }
        val dr = cw * 0.32f
        g.color = cCyan
        g.fill(Ellipse2D.Float(dx - dr, dy - dr, dr * 2f, dr * 2f))
        val ir = cw * 0.14f
        g.color = cTextPrimary
        g.fill(Ellipse2D.Float(dx - ir, dy - ir, ir * 2f, ir * 2f))
    }

    // ---- LAB 7 ----
    private fun drawVision(g: Graphics2D, s: VisionSorterState, w: Float, h: Float, font: Font) {
        drawBlueprintGrid(g, w, h)
        val flickerAlpha = ((s.greenhouseFlicker + 0.2f) * 0.18f).coerceIn(0f, 0.12f)
        g.color = alpha(cAmber, flickerAlpha)
        g.fillRect(0, 0, w.toInt(), h.toInt())

        val beltTop = h * 0.28f
        val beltH = h * 0.32f
        g.color = Color(0x1E, 0x29, 0x3B)
        g.fillRect(0, beltTop.toInt(), w.toInt(), beltH.toInt())
        g.color = cOutline
        g.stroke = BasicStroke(2f)
        g.draw(Line2D.Float(0f, beltTop, w, beltTop))
        g.draw(Line2D.Float(0f, beltTop + beltH, w, beltTop + beltH))

        val chuteX = w * 0.65f
        val chuteW = w * 0.16f
        g.color = if (s.diverterActiveSec > 0f) alpha(cEmerald, 0.28f) else alpha(cOutline, 0.16f)
        g.fillRect(chuteX.toInt(), beltTop.toInt(), chuteW.toInt(), (h - beltTop).toInt())
        drawSmallLabel(g, "GATE", chuteX + 12f, beltTop - 20f, cEmerald, font)

        s.items.forEach { item ->
            val cx = item.x * w
            val cy = item.y * h
            val r = item.radius * min(w, h)
            val col = when (item.kind) {
                ProduceKind.RIPE_TOMATO -> cCrimson
                ProduceKind.UNRIPE_GREEN -> Color(0x65, 0xA3, 0x0D)
                ProduceKind.LEAF -> Color(0x15, 0x80, 0x3D)
            }
            g.color = col
            if (item.kind == ProduceKind.LEAF) {
                g.fill(Ellipse2D.Float(cx - r * 1.2f, cy - r * 0.6f, r * 2.4f, r * 1.2f))
            } else {
                g.fill(Ellipse2D.Float(cx - r, cy - r, r * 2f, r * 2f))
            }

            if (item.segmentedMask) {
                g.color = alpha(cCyan, 0.35f)
                g.fill(Ellipse2D.Float(cx - r * 1.1f, cy - r * 1.1f, r * 2.2f, r * 2.2f))
                g.color = cCyan
                g.stroke = BasicStroke(2.2f)
                g.drawRect((cx - r * 1.25f).toInt(), (cy - r * 1.25f).toInt(), (r * 2.5f).toInt(), (r * 2.5f).toInt())
                g.color = cAmber
                g.fill(Ellipse2D.Float(cx - 3.5f, cy - 3.5f, 7f, 7f))
                drawSmallLabel(g, "H:${item.hueDeg.toInt()}°", cx - 18f, cy - r * 1.25f - 16f, cCyan, font)
            }
        }
    }

    // ---- LAB 8 ----
    private fun drawBoids(g: Graphics2D, s: SwarmBoidsState, w: Float, h: Float) {
        drawBlueprintGrid(g, w, h)
        val gx = s.containmentGoal.x * w
        val gy = s.containmentGoal.y * h
        val gr = 0.23f * min(w, h)
        g.color = alpha(cEmerald, 0.10f)
        g.fill(Ellipse2D.Float(gx - gr, gy - gr, gr * 2f, gr * 2f))
        g.color = alpha(cEmerald, 0.55f)
        g.stroke = dashedStroke(2f, 10f, 6f)
        g.draw(Ellipse2D.Float(gx - gr, gy - gr, gr * 2f, gr * 2f))

        s.oilParticles.forEach { p ->
            val px = p.pos.x * w
            val py = p.pos.y * h
            g.color = if (p.contained) Color(0x92, 0x40, 0x0E) else alpha(cCrimson, 0.85f)
            g.fill(Ellipse2D.Float(px - 6.5f, py - 6.5f, 13f, 13f))
        }

        s.meshLinks.forEach { (idA, idB) ->
            val a = s.boids.firstOrNull { it.id == idA }
            val b = s.boids.firstOrNull { it.id == idB }
            if (a != null && b != null) {
                g.color = alpha(cViolet, 0.40f)
                g.stroke = BasicStroke(1.5f)
                g.draw(Line2D.Float(a.pos.x * w, a.pos.y * h, b.pos.x * w, b.pos.y * h))
            }
        }

        s.boids.forEach { boid ->
            val cx = boid.pos.x * w
            val cy = boid.pos.y * h
            val old = g.transform
            g.rotate(boid.headingRad.toDouble(), cx.toDouble(), cy.toDouble())
            val path = GeneralPath().apply {
                moveTo(cx + 12f, cy)
                lineTo(cx - 8f, cy - 6.5f)
                lineTo(cx - 5f, cy)
                lineTo(cx - 8f, cy + 6.5f)
                closePath()
            }
            g.color = cCyan
            g.fill(path)
            g.transform = old

            g.color = alpha(cAmber, 0.7f)
            g.stroke = BasicStroke(1.8f)
            g.draw(Line2D.Float(cx, cy, cx + boid.vel.x * 75f, cy + boid.vel.y * 75f))
        }
    }

    // ---- LAB 9 ----
    private fun drawHexapod(g: Graphics2D, s: HexapodGaitState, w: Float, h: Float, font: Font) {
        g.color = Color(0x1A, 0x12, 0x14)
        g.fillRect(0, 0, w.toInt(), h.toInt())
        drawBlueprintGrid(g, w, h)

        s.fissures.forEach { f ->
            val tlx = f.left * w
            val tly = f.bottom * h
            val brx = f.right * w
            val bry = f.top * h
            g.color = alpha(cCrimson, 0.35f)
            g.fillRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
            g.color = cAmber
            g.stroke = BasicStroke(2f)
            g.drawRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
            drawSmallLabel(g, f.label, tlx + 5f, tly + 5f, cAmber, font)
        }

        val goalX = s.goalX * w
        g.color = cEmerald
        g.stroke = dashedStroke(3f, 10f, 6f)
        g.draw(Line2D.Float(goalX, 0f, goalX, h))

        if (s.supportPolygon.size >= 3) {
            val polyCol = if (s.isStaticallyStable) cEmerald else cCrimson
            val path = GeneralPath().apply {
                moveTo(s.supportPolygon.first().x * w, s.supportPolygon.first().y * h)
                s.supportPolygon.drop(1).forEach { lineTo(it.x * w, it.y * h) }
                closePath()
            }
            g.color = alpha(polyCol, 0.24f)
            g.fill(path)
            g.color = polyCol
            g.stroke = BasicStroke(2.5f)
            g.draw(path)
        }

        val bx = s.bodyX * w
        val by = s.bodyY * h
        s.legs.forEach { leg ->
            val mx = (s.bodyX + leg.mountOffset.x) * w
            val my = (s.bodyY + leg.mountOffset.y) * h
            val fx = leg.footPos.x * w
            val fy = leg.footPos.y * h
            g.color = if (leg.isStance) cCyan else cAmber
            g.stroke = BasicStroke(if (leg.isStance) 4.5f else 3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(Line2D.Float(mx, my, fx, fy))
            val fr = if (leg.isStance) 6.5f else 4.5f
            g.color = if (leg.isStance) cEmerald else alpha(cAmber, 0.55f)
            g.fill(Ellipse2D.Float(fx - fr, fy - fr, fr * 2f, fr * 2f))
        }

        val body = RoundRectangle2D.Float(bx - 26f, by - 16f, 52f, 32f, 10f, 10f)
        g.color = Color(0x33, 0x41, 0x55)
        g.fill(body)
        g.color = cCyan
        g.stroke = BasicStroke(2f)
        g.draw(body)

        val comX = s.comWorld.x * w
        val comY = s.comWorld.y * h
        g.color = if (s.isStaticallyStable) cEmerald else cCrimson
        g.fill(Ellipse2D.Float(comX - 6f, comY - 6f, 12f, 12f))
    }

    // ---- LAB 10 ----
    private fun drawQLearning(g: Graphics2D, s: QLearningMazeState, w: Float, h: Float, font: Font) {
        val cw = w / s.cols
        val ch = h / s.rows
        for (r in 0 until s.rows) {
            for (c in 0 until s.cols) {
                val cell = s.maze.getOrNull(r * s.cols + c) ?: QMazeCell.EMPTY
                val x = c * cw
                val y = r * ch
                val cx = x + cw * 0.5f
                val cy = y + ch * 0.5f
                when (cell) {
                    QMazeCell.WALL -> {
                        g.color = Color(0x28, 0x35, 0x48)
                        g.fillRect(x.toInt(), y.toInt(), cw.toInt() + 1, ch.toInt() + 1)
                    }
                    QMazeCell.SHOCK_TRAP -> {
                        g.color = alpha(cCrimson, 0.25f)
                        g.fillRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        drawSmallLabel(g, "ZAP", cx - 12f, cy - 7f, cCrimson, font)
                    }
                    QMazeCell.CHEESE_GOAL -> {
                        g.color = alpha(cAmber, 0.28f)
                        g.fillRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        drawSmallLabel(g, "GOAL", cx - 16f, cy - 7f, cAmber, font)
                    }
                    QMazeCell.EMPTY -> {
                        val base = (r * s.cols + c) * 4
                        var bestA = 0
                        var maxQ = s.qTable.getOrElse(base) { 0f }
                        for (a in 1..3) {
                            val qv = s.qTable.getOrElse(base + a) { 0f }
                            if (qv > maxQ) { maxQ = qv; bestA = a }
                        }
                        val heatA = (abs(maxQ) / 18f).coerceIn(0f, 0.45f)
                        if (maxQ > 0.05f) {
                            g.color = alpha(cEmerald, heatA)
                            g.fillRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        } else if (maxQ < -0.5f) {
                            g.color = alpha(cCrimson, heatA)
                            g.fillRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
                        }
                        if (abs(maxQ) > 0.05f) {
                            val angleRad = when (bestA) {
                                0 -> -PI / 2.0
                                1 -> 0.0
                                2 -> PI / 2.0
                                else -> PI
                            }
                            val old = g.transform
                            g.rotate(angleRad, cx.toDouble(), cy.toDouble())
                            g.color = cCyan
                            g.stroke = BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                            g.draw(Line2D.Float(cx - 10f, cy, cx + 10f, cy))
                            g.draw(Line2D.Float(cx + 4f, cy - 5f, cx + 10f, cy))
                            g.draw(Line2D.Float(cx + 4f, cy + 5f, cx + 10f, cy))
                            g.transform = old
                        }
                    }
                }
                g.color = alpha(cOutline, 0.3f)
                g.stroke = BasicStroke(1f)
                g.drawRect(x.toInt(), y.toInt(), cw.toInt(), ch.toInt())
            }
        }
        val ax = (s.agentCell.col + 0.5f) * cw
        val ay = (s.agentCell.row + 0.5f) * ch
        val ar = min(cw, ch) * 0.28f
        g.color = cCyan
        g.fill(Ellipse2D.Float(ax - ar, ay - ar, ar * 2f, ar * 2f))
        g.color = cTextPrimary
        g.fill(Ellipse2D.Float(ax - ar * 0.4f, ay - ar * 0.4f, ar * 0.8f, ar * 0.8f))
    }

    // ---- LAB 11 ----
    private fun drawSoftGripper(g: Graphics2D, s: SoftGripperState, w: Float, h: Float, font: Font) {
        g.color = Color(0x06, 0x15, 0x26)
        g.fillRect(0, 0, w.toInt(), h.toInt())
        drawBlueprintGrid(g, w, h)

        val active = s.specimens.getOrNull(s.activeIndex)
        if (active != null) {
            val jx = active.pos.x * w
            val jy = active.pos.y * h
            val col = if (active.integrityPct > 65f) cCyan else if (active.integrityPct > 30f) cAmber else cCrimson
            g.color = alpha(col, 0.28f)
            g.fill(Ellipse2D.Float(jx - 38f, jy - 38f, 76f, 76f))
            g.color = col
            g.stroke = BasicStroke(2.5f)
            g.draw(Ellipse2D.Float(jx - 22f, jy - 22f, 44f, 44f))
            drawSmallLabel(g, "JELLY #${active.id} (${active.integrityPct.toInt()}%)", jx - 52f, jy - 50f, col, font)

            val bx = w * 0.5f
            val by = h * 0.08f
            val spread = 56f * s.gripperOpenRatio
            val left = QuadCurve2D.Float(bx - 16f, by, jx - spread * 1.4f, jy * 0.65f, jx - spread * 0.55f, jy + 18f)
            val right = QuadCurve2D.Float(bx + 16f, by, jx + spread * 1.4f, jy * 0.65f, jx + spread * 0.55f, jy + 18f)

            g.color = cViolet
            g.stroke = BasicStroke(11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(left)
            g.draw(right)

            g.color = cCyan
            g.stroke = dashedStroke(2.5f, 8f, 6f)
            g.draw(left)
            g.draw(right)
        }

        val barW = w * 0.80f
        val barX = w * 0.10f
        val barY = h * 0.86f
        g.color = Color(0x1E, 0x29, 0x3B)
        g.fill(RoundRectangle2D.Float(barX, barY, barW, 18f, 8f, 8f))
        val safeStart = barX + (s.slipThresholdKpa / 120f) * barW
        val safeEnd = barX + (s.crushThresholdKpa / 120f) * barW
        g.color = alpha(cEmerald, 0.35f)
        g.fillRect(safeStart.toInt(), barY.toInt(), (safeEnd - safeStart).toInt(), 18)
        val curX = barX + (s.contactStressKpa / 120f).coerceIn(0f, 1f) * barW
        g.color = cTextPrimary
        g.stroke = BasicStroke(4f)
        g.draw(Line2D.Float(curX, barY - 4f, curX, barY + 22f))
        drawSmallLabel(g, "STRESS ${s.contactStressKpa.toInt()} kPa (SAFE 26–72)", barX, barY - 20f, cTextPrimary, font)
    }

    // ---- LAB 12 ----
    private fun drawKalman(g: Graphics2D, s: KalmanTrackerState, w: Float, h: Float, font: Font) {
        g.color = Color(0x06, 0x0B, 0x16)
        g.fillRect(0, 0, w.toInt(), h.toInt())
        drawBlueprintGrid(g, w, h)

        s.rawRadarDots.forEachIndexed { idx, dot ->
            val a = 0.25f + (idx.toFloat() / s.rawRadarDots.size.coerceAtLeast(1)) * 0.65f
            g.color = alpha(cAmber, a)
            g.fill(Ellipse2D.Float(dot.x * w - 4f, dot.y * h - 4f, 8f, 8f))
        }

        if (s.predictedArc.size >= 2) {
            drawPolyline(g, s.predictedArc.map { it.x * w to it.y * h }, alpha(cCyan, 0.75f), 2.4f, true)
        }

        val ex = s.estPos.x * w
        val ey = s.estPos.y * h
        val sigma = (sqrt(s.covPosVar) * min(w, h) * 1.9f).coerceIn(18f, 120f)
        val ell = Ellipse2D.Float(ex - sigma, ey - sigma * 0.72f, sigma * 2f, sigma * 1.44f)
        g.color = alpha(cViolet, 0.22f)
        g.fill(ell)
        g.color = cViolet
        g.stroke = BasicStroke(2f)
        g.draw(ell)

        g.color = cCyan
        g.stroke = BasicStroke(2.5f)
        g.draw(Ellipse2D.Float(ex - 9f, ey - 9f, 18f, 18f))

        val tx = s.truePos.x * w
        val ty = s.truePos.y * h
        g.color = cCrimson
        g.fill(RoundRectangle2D.Float(tx - 10f, ty - 7f, 20f, 14f, 5f, 5f))
        drawSmallLabel(g, "CAPSULE", tx - 22f, ty - 22f, cCrimson, font)

        val ix = s.interceptorPos.x * w
        val iy = s.interceptorPos.y * h
        g.color = if (s.interceptorActive) cEmerald else cCyan
        g.fill(Ellipse2D.Float(ix - 11f, iy - 11f, 22f, 22f))
        drawSmallLabel(g, "INTERCEPTOR", ix - 36f, iy + 14f, cEmerald, font)
    }

    // ---- LAB 13 ----
    private fun drawPurePursuit(g: Graphics2D, s: CanyonRacerState, w: Float, h: Float) {
        g.color = Color(0x1B, 0x12, 0x0C)
        g.fillRect(0, 0, w.toInt(), h.toInt())
        drawBlueprintGrid(g, w, h)

        drawPolyline(g, s.leftWallSpline.map { it.x * w to it.y * h }, alpha(cCrimson, 0.85f), 4f, false)
        drawPolyline(g, s.rightWallSpline.map { it.x * w to it.y * h }, alpha(cCrimson, 0.85f), 4f, false)
        drawPolyline(g, s.centerSpline.map { it.x * w to it.y * h }, alpha(cTextSecondary, 0.5f), 2f, true)
        drawPolyline(g, s.trail.map { it.x * w to it.y * h }, cEmerald, 3.2f, false)

        val rx = s.roverPos.x * w
        val ry = s.roverPos.y * h
        val ldPx = s.lookaheadDist * min(w, h)
        g.color = alpha(cCyan, 0.42f)
        g.stroke = BasicStroke(1.8f)
        g.draw(Ellipse2D.Float(rx - ldPx, ry - ldPx, ldPx * 2f, ldPx * 2f))

        val tx = s.lookaheadTarget.x * w
        val ty = s.lookaheadTarget.y * h
        g.color = cAmber
        g.fill(Ellipse2D.Float(tx - 7f, ty - 7f, 14f, 14f))
        g.color = alpha(cAmber, 0.8f)
        g.stroke = BasicStroke(2f)
        g.draw(Line2D.Float(rx, ry, tx, ty))

        val old = g.transform
        g.rotate(s.roverHeadingRad.toDouble(), rx.toDouble(), ry.toDouble())
        g.color = cCyan
        g.fill(RoundRectangle2D.Float(rx - 13f, ry - 9f, 26f, 18f, 5f, 5f))
        g.transform = old
    }

    // ---- LAB 14 ----
    private fun drawBehaviorTree(g: Graphics2D, s: BehaviorTreeState, w: Float, h: Float, font: Font) {
        drawBlueprintGrid(g, w, h)
        val nodes = listOf(
            "Sel:Root" to true,
            "Seq:Charge" to s.bots.any { it.mode == MedBotMode.CHARGE_SEQUENCE },
            "Seq:CodeBlue" to s.bots.any { it.mode == MedBotMode.EMERGENCY_SEQUENCE },
            "Seq:Routine" to s.bots.any { it.mode == MedBotMode.ROUTINE_SEQUENCE }
        )
        val nw = (w - 24f) / nodes.size
        nodes.forEachIndexed { idx, (label, active) ->
            val x = 12f + idx * nw
            val col = when {
                !active -> cOutline
                idx == 2 -> cCrimson
                idx == 1 -> cAmber
                else -> cCyan
            }
            val rr = RoundRectangle2D.Float(x + 3f, 10f, nw - 6f, 28f, 8f, 8f)
            g.color = if (active) alpha(col, 0.22f) else cSurface
            g.fill(rr)
            g.color = col
            g.stroke = BasicStroke(if (active) 2f else 1f)
            g.draw(rr)
            drawSmallLabel(g, label, x + 10f, 16f, if (active) col else cTextSecondary, font)
        }

        val chgX = s.chargerPos.x * w
        val chgY = s.chargerPos.y * h
        g.color = alpha(cEmerald, 0.25f)
        g.fill(RoundRectangle2D.Float(chgX - 24f, chgY - 16f, 48f, 32f, 8f, 8f))
        drawSmallLabel(g, "CHARGE", chgX - 20f, chgY - 6f, cEmerald, font)

        s.tasks.forEach { t ->
            val px = t.pickup.x * w
            val py = t.pickup.y * h
            val dx = t.dropoff.x * w
            val dy = t.dropoff.y * h
            val col = if (t.isCodeBlue) cCrimson else cCyan
            g.color = alpha(col, 0.4f)
            g.stroke = dashedStroke(2f, 6f, 6f)
            g.draw(Line2D.Float(px, py, dx, dy))
            if (!t.pickedUp) {
                g.color = col
                g.fill(Ellipse2D.Float(px - 9f, py - 9f, 18f, 18f))
                drawSmallLabel(g, if (t.isCodeBlue) "BLUE ${t.timeRemainingSec.toInt()}s" else "RX", px - 16f, py - 24f, col, font)
            } else {
                g.color = col
                g.stroke = BasicStroke(2.5f)
                g.draw(Ellipse2D.Float(dx - 9f, dy - 9f, 18f, 18f))
            }
        }

        s.bots.forEach { bot ->
            val bx = bot.pos.x * w
            val by = bot.pos.y * h
            val col = when (bot.mode) {
                MedBotMode.CHARGE_SEQUENCE -> cAmber
                MedBotMode.EMERGENCY_SEQUENCE -> cCrimson
                MedBotMode.ROUTINE_SEQUENCE -> cCyan
                MedBotMode.PATROL_IDLE -> cEmerald
            }
            g.color = alpha(col, 0.25f)
            g.fill(Ellipse2D.Float(bx - 18f, by - 18f, 36f, 36f))
            g.color = col
            g.stroke = BasicStroke(2.5f)
            g.draw(Ellipse2D.Float(bx - 12f, by - 12f, 24f, 24f))
            drawSmallLabel(g, "B${bot.id}:${bot.battery.toInt()}%", bx - 22f, by + 16f, col, font)
        }
    }

    // ---- LAB 15 ----
    private fun drawRov(g: Graphics2D, s: UnderwaterRovState, w: Float, h: Float, font: Font) {
        g.color = Color(0x04, 0x14, 0x26)
        g.fillRect(0, 0, w.toInt(), h.toInt())
        drawBlueprintGrid(g, w, h)

        s.ruinsWalls.forEach { wall ->
            val tlx = wall.left * w
            val tly = min(wall.top, wall.bottom) * h
            val brx = wall.right * w
            val bry = maxOf(wall.top, wall.bottom) * h
            g.color = Color(0x23, 0x32, 0x47)
            g.fillRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
            g.color = cOutline
            g.stroke = BasicStroke(2f)
            g.drawRect(tlx.toInt(), tly.toInt(), (brx - tlx).toInt(), (bry - tly).toInt())
        }

        val rx = s.recoveryZone.x * w
        val ry = s.recoveryZone.y * h
        g.color = alpha(cEmerald, 0.22f)
        g.fill(Ellipse2D.Float(rx - 28f, ry - 28f, 56f, 56f))
        g.color = cEmerald
        g.stroke = BasicStroke(2f)
        g.draw(Ellipse2D.Float(rx - 28f, ry - 28f, 56f, 56f))
        drawSmallLabel(g, "DOCK", rx - 14f, ry - 6f, cEmerald, font)

        s.artifacts.filter { !it.delivered && !it.collected }.forEach { art ->
            val ax = art.pos.x * w
            val ay = art.pos.y * h
            g.color = cAmber
            g.fill(RoundRectangle2D.Float(ax - 11f, ay - 9f, 22f, 18f, 5f, 5f))
            drawSmallLabel(g, "${art.massKg.toInt()}kg", ax - 12f, ay - 24f, cAmber, font)
        }

        val px = s.pos.x * w
        val py = s.pos.y * h
        val fScale = 5.5f
        g.stroke = BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.color = cEmerald
        g.draw(Line2D.Float(px, py, px, py + s.buoyancyForceY * fScale))
        g.color = cCrimson
        g.draw(Line2D.Float(px, py, px, py + s.gravityForceY * fScale))
        g.color = cViolet
        g.draw(Line2D.Float(px, py, px + s.dragForce.x * 80f, py + s.dragForce.y * 80f))
        g.color = cCyan
        g.draw(Line2D.Float(px, py, px + s.thrustForce.x * 16f, py + s.thrustForce.y * 16f))

        g.color = cCyan
        g.fill(RoundRectangle2D.Float(px - 16f, py - 11f, 32f, 22f, 8f, 8f))
        val angRad = Math.toRadians(s.thrusterAngleDeg.toDouble()).toFloat()
        g.color = cAmber
        g.stroke = BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(Line2D.Float(px, py, px - cos(angRad) * 20f, py - sin(angRad) * 20f))
    }
}
