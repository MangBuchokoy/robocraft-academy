package com.example.model

import androidx.compose.runtime.Immutable

enum class LabType(
    val routeKey: String,
    val numberLabel: String,
    val title: String,
    val pillar: String,
    val brief: String,
    val baseBoltsReward: Int
) {
    ROBO_ARM(
        routeKey = "robo_arm",
        numberLabel = "LAB 01",
        title = "RoboArm Assembly",
        pillar = "Inverse Kinematics",
        brief = "Pick fragile silicon chips off a moving belt and dock them in bins while dodging ceiling beams and joint singularities.",
        baseBoltsReward = 45
    ),
    CAVE_MAPPER(
        routeKey = "cave_mapper",
        numberLabel = "LAB 02",
        title = "Cave Mapper",
        pillar = "LiDAR & Sensor Fusion",
        brief = "Steer a rover through slick mud tunnels by tuning the Complementary Filter between wheel encoders and 16-ray LiDAR.",
        baseBoltsReward = 55
    ),
    WAREHOUSE_SWARM(
        routeKey = "warehouse_swarm",
        numberLabel = "LAB 03",
        title = "Warehouse Swarm",
        pillar = "A* Path Planning",
        brief = "Tune heuristic weight and safety padding to guide an AGV around shelves and live forklifts to the dock.",
        baseBoltsReward = 50
    ),
    SUMO_ARENA(
        routeKey = "sumo_arena",
        numberLabel = "LAB 04",
        title = "SumoBot Arena",
        pillar = "Finite State Machines",
        brief = "Program SEARCH, CHARGE, and EDGE_RETREAT transitions to knock an autonomous rival out of the Dohyo ring.",
        baseBoltsReward = 60
    ),
    SKY_CRANE(
        routeKey = "sky_crane",
        numberLabel = "LAB 05",
        title = "Sky-Crane Rescue",
        pillar = "Feedback & PID Control",
        brief = "Land a fragile medical pod through wind gusts and mid-air mass shifts using tuned Kp, Ki, Kd and LPF.",
        baseBoltsReward = 65
    ),
    DISASTER_SCOUT(
        routeKey = "disaster_scout",
        numberLabel = "LAB 06",
        title = "Disaster Zone Scout",
        pillar = "SLAM & Occupancy Grid",
        brief = "Explore a dark collapsed structure with zero prior map using 24-ray log-odds LiDAR SLAM to locate trapped beacons.",
        baseBoltsReward = 70
    ),
    AGRIBOT_SORTER(
        routeKey = "agribot_sorter",
        numberLabel = "LAB 07",
        title = "AgriBot Harvest Sorter",
        pillar = "Computer Vision",
        brief = "Segment ripe red tomatoes from green produce and leaves under flickering greenhouse light using HSV thresholds and median filtering.",
        baseBoltsReward = 65
    ),
    REEF_PATROL(
        routeKey = "reef_patrol",
        numberLabel = "LAB 08",
        title = "Reef Patrol Swarm",
        pillar = "Swarm & Reynolds Boids",
        brief = "Coordinate 15 decentralized micro-boats via Separation, Alignment, Cohesion, and Radio Mesh to corral a drifting oil slick.",
        baseBoltsReward = 75
    ),
    VOLCANO_HEXAPOD(
        routeKey = "volcano_hexapod",
        numberLabel = "LAB 09",
        title = "Volcano Hexapod",
        pillar = "Legged Gait & Stability",
        brief = "Morph from Tripod to Wave Gait across jagged lava fissures while keeping the Center of Mass inside the dynamic Support Polygon.",
        baseBoltsReward = 80
    ),
    MICROMOUSE_QL(
        routeKey = "micromouse_ql",
        numberLabel = "LAB 10",
        title = "Micro-Mouse Learner",
        pillar = "Tabular Q-Learning",
        brief = "Train a reinforcement learning rover on-device using alpha, gamma, and epsilon to avoid shock traps and reach the cheese.",
        baseBoltsReward = 80
    ),
    DEEPSEA_SOFT_GRIPPER(
        routeKey = "deepsea_soft_gripper",
        numberLabel = "LAB 11",
        title = "Deep-Sea Soft Gripper",
        pillar = "Soft Continuum Robotics",
        brief = "Modulate pneumatic pressure, valve pulse width, and elastomer stiffness to pluck delicate jellyfish in swaying currents.",
        baseBoltsReward = 85
    ),
    ORBITAL_DEBRIS(
        routeKey = "orbital_debris",
        numberLabel = "LAB 12",
        title = "Orbital Debris Catcher",
        pillar = "Kalman Filter Tracking",
        brief = "Tune process noise Q and measurement noise R to shrink the covariance uncertainty ellipse and intercept a tumbling capsule.",
        baseBoltsReward = 85
    ),
    CANYON_RACER(
        routeKey = "canyon_racer",
        numberLabel = "LAB 13",
        title = "Canyon Racer",
        pillar = "Pure Pursuit Tracking",
        brief = "Balance lookahead distance Ld and cruise speed along a winding planetary canyon spline without oscillating or clipping walls.",
        baseBoltsReward = 80
    ),
    MEDBOT_DISPATCH(
        routeKey = "medbot_dispatch",
        numberLabel = "LAB 14",
        title = "Med-Bot Fleet Dispatch",
        pillar = "Behavior Trees & Bidding",
        brief = "Configure Selector/Sequence Behavior Trees and task bidding so 3 hospital bots handle routine runs and sudden Code Blue alerts.",
        baseBoltsReward = 85
    ),
    AQUANAUT_ROV(
        routeKey = "aquanaut_rov",
        numberLabel = "LAB 15",
        title = "Aquanaut ROV",
        pillar = "Buoyancy & Quadratic Drag",
        brief = "Pilot an underwater ROV through currents using neutral ballast trim, thruster vectoring, and feedforward compensation.",
        baseBoltsReward = 95
    );

    companion object {
        fun fromRouteKey(key: String?): LabType =
            entries.firstOrNull { it.routeKey == key } ?: ROBO_ARM
    }
}

enum class UpgradeType(
    val key: String,
    val title: String,
    val effectLabel: String,
    val description: String,
    val baseCost: Int,
    val maxLevel: Int = 5
) {
    PRECISION_ENCODERS(
        key = "precision_encoders",
        title = "Precision Encoders",
        effectLabel = "-14% Wheel Drift / lvl",
        description = "Optical quadrature ticks sharply reduce wheel odometry slip in cave mud & canyon turns.",
        baseCost = 35
    ),
    LONG_RANGE_LIDAR(
        key = "long_range_lidar",
        title = "Long-Range LiDAR",
        effectLabel = "+15% Ray & Sonar Range / lvl",
        description = "Boosts 2D LiDAR reach in Labs 2 & 6 and front ultrasonic detection in Lab 4.",
        baseCost = 40
    ),
    HIGH_TORQUE_SERVOS(
        key = "high_torque_servos",
        title = "High-Torque Servos",
        effectLabel = "+16% Arm, Leg & Drive Speed / lvl",
        description = "Increases actuator slew & thrust across RoboArm, AGV, SumoBot, Hexapod, and ROV.",
        baseCost = 40
    ),
    LOW_NOISE_IMU(
        key = "low_noise_imu",
        title = "Low-Noise IMU",
        effectLabel = "-16% Sensor & PID Jitter / lvl",
        description = "Stabilizes inertial rate feedback, cutting derivative noise in Sky-Crane, Pure Pursuit & ROV.",
        baseCost = 45
    ),
    NEURAL_COMPUTE_CORE(
        key = "neural_compute_core",
        title = "Neural Compute Core",
        effectLabel = "+20% SLAM / CV / RL / KF Precision / lvl",
        description = "Accelerates SLAM ray density, CV pipeline throughput, Q-Learning speed, and Kalman prediction.",
        baseCost = 50
    );

    fun costForNextLevel(currentLevel: Int): Int = baseCost + currentLevel * 25
}

@Immutable
data class PlayerProgress(
    val scrapBolts: Int = 40,
    val labStars: Map<LabType, Int> = emptyMap(),
    val labBestScores: Map<LabType, Int> = emptyMap(),
    val upgradeLevels: Map<UpgradeType, Int> = UpgradeType.entries.associateWith { 0 },
    val badges: Set<String> = emptySet(),
    val totalRunsCompleted: Int = 0
) {
    val totalStars: Int get() = labStars.values.sum()
    val maxStars: Int get() = LabType.entries.size * 3

    fun levelOf(upgrade: UpgradeType): Int = upgradeLevels[upgrade] ?: 0
}

@Immutable
data class RunScorecard(
    val labType: LabType,
    val passed: Boolean,
    val accuracyPct: Int,
    val safetyPct: Int,
    val batteryPct: Int,
    val overallPct: Int,
    val starsEarned: Int,
    val boltsEarned: Int,
    val summaryMessage: String,
    val newlyUnlockedBadge: String? = null
)

interface LabRenderState {
    val batteryPct: Float
    val statusMessage: String
    val brainLines: List<String>
    val isFinished: Boolean
    val scorecard: RunScorecard?
}

@Immutable
data class Vec2(val x: Float = 0f, val y: Float = 0f)

@Immutable
data class RectObstacle(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val label: String = ""
)

@Immutable
data class CircleZone(
    val center: Vec2,
    val radius: Float,
    val label: String = ""
)

// ==================== LABS 1-5 STATES ====================

@Immutable
data class ChipItem(val id: Int, val x: Float, val y: Float, val picked: Boolean = false, val placed: Boolean = false)

@Immutable
data class TargetBin(val id: Int, val x: Float, val y: Float, val width: Float, val filledCount: Int = 0)

@Immutable
data class RoboArmState(
    val link1Length: Float = 0.56f,
    val link2Length: Float = 0.48f,
    val theta1Rad: Float = 1.05f,
    val theta2Rad: Float = -0.85f,
    val targetTheta1Rad: Float = 1.05f,
    val targetTheta2Rad: Float = -0.85f,
    val targetX: Float = 0.48f,
    val targetY: Float = 0.42f,
    val elbowX: Float = 0.28f,
    val elbowY: Float = 0.48f,
    val endEffectorX: Float = 0.48f,
    val endEffectorY: Float = 0.42f,
    val elbowUp: Boolean = true,
    val manualJointMode: Boolean = false,
    val gripperClosed: Boolean = false,
    val heldChipId: Int? = null,
    val nearSingularity: Boolean = false,
    val reachRatio: Float = 0.61f,
    val chips: List<ChipItem> = emptyList(),
    val bins: List<TargetBin> = emptyList(),
    val obstacles: List<RectObstacle> = emptyList(),
    val chipsPlaced: Int = 0,
    val chipsTarget: Int = 3,
    val collisionCount: Int = 0,
    val singularityFrames: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Tap workspace to position gripper over moving chip",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

@Immutable
data class LidarRay(val angleRad: Float, val distance: Float, val maxRange: Float, val hitPoint: Vec2, val hitLandmark: Boolean)

@Immutable
data class CaveMapperState(
    val truePos: Vec2 = Vec2(0.14f, 0.84f),
    val trueHeadingRad: Float = -0.55f,
    val estPos: Vec2 = Vec2(0.14f, 0.84f),
    val estHeadingRad: Float = -0.55f,
    val alphaTrust: Float = 0.55f,
    val throttle: Float = 0f,
    val steering: Float = 0f,
    val inMudZone: Boolean = false,
    val driftError: Float = 0f,
    val maxDriftError: Float = 0f,
    val lidarRays: List<LidarRay> = emptyList(),
    val walls: List<RectObstacle> = emptyList(),
    val mudZones: List<CircleZone> = emptyList(),
    val landmarks: List<Vec2> = emptyList(),
    val waypoints: List<Vec2> = emptyList(),
    val currentWaypointIndex: Int = 0,
    val trueTrail: List<Vec2> = emptyList(),
    val estTrail: List<Vec2> = emptyList(),
    val collided: Boolean = false,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Drive through waypoints. Watch Ghost vs True pose!",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

enum class GridCellType { EMPTY, SHELF, CHARGER }
enum class PlannerPhase { IDLE, SEARCHING, MOVING, COMPLETED, FAILED }

@Immutable
data class GridPos(val col: Int, val row: Int)

@Immutable
data class DynamicForklift(val id: Int, val pos: Vec2, val vel: Vec2, val minX: Float, val maxX: Float, val minY: Float, val maxY: Float)

@Immutable
data class WarehouseSwarmState(
    val cols: Int = 14,
    val rows: Int = 10,
    val grid: List<GridCellType> = emptyList(),
    val start: GridPos = GridPos(1, 8),
    val goal: GridPos = GridPos(12, 1),
    val robotPos: Vec2 = Vec2(1.5f, 8.5f),
    val exploredOrder: List<GridPos> = emptyList(),
    val frontierNodes: Set<GridPos> = emptySet(),
    val animatedExploredCount: Int = 0,
    val optimalPath: List<GridPos> = emptyList(),
    val pathStepIndex: Int = 0,
    val heuristicWeight: Float = 1.2f,
    val safetyMargin: Int = 1,
    val forklifts: List<DynamicForklift> = emptyList(),
    val phase: PlannerPhase = PlannerPhase.IDLE,
    val openCount: Int = 0,
    val closedCount: Int = 0,
    val pathCost: Float = 0f,
    val replanCount: Int = 0,
    val collisionCount: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Adjust w & Safety Margin, then tap Run Planner",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

enum class SumoFsmState(val label: String) { SEARCH("SEARCH"), CHARGE("CHARGE"), EDGE_RETREAT("EDGE_RETREAT") }

@Immutable
data class SumoBot(val pos: Vec2, val vel: Vec2, val headingRad: Float, val radius: Float = 0.11f, val fsmState: SumoFsmState = SumoFsmState.SEARCH, val stateTimerSec: Float = 0f)

@Immutable
data class SumoArenaState(
    val ringRadius: Float = 0.88f,
    val player: SumoBot = SumoBot(pos = Vec2(-0.36f, 0f), vel = Vec2(), headingRad = 0f),
    val opponent: SumoBot = SumoBot(pos = Vec2(0.36f, 0f), vel = Vec2(), headingRad = Math.PI.toFloat()),
    val searchSpinSpeed: Float = 2.6f,
    val chargeTriggerDist: Float = 0.72f,
    val retreatDurationSec: Float = 0.55f,
    val playerUltrasonicDist: Float? = null,
    val playerEdgeTriggered: Boolean = false,
    val matchTimeLeftSec: Float = 30f,
    val playerScore: Int = 0,
    val opponentScore: Int = 0,
    val roundsPlayed: Int = 0,
    val collisionCount: Int = 0,
    val clashFlash: Float = 0f,
    val isRunning: Boolean = true,
    override val batteryPct: Float = 100f,
    override val statusMessage: String = "Tune FSM parameters to dominate the Dohyo ring",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

enum class PidControlMode(val label: String) { OPEN_LOOP("Open-Loop"), BANG_BANG("Bang-Bang"), FULL_PID("Full PID") }

@Immutable
data class OscilloscopeSample(val targetAlt: Float, val actualAlt: Float)

@Immutable
data class SkyCraneState(
    val altitude: Float = 68f,
    val velocity: Float = 0f,
    val targetAltitude: Float = 14f,
    val padAltitude: Float = 12f,
    val controlMode: PidControlMode = PidControlMode.FULL_PID,
    val kp: Float = 2.2f,
    val ki: Float = 0.35f,
    val kd: Float = 2.4f,
    val useLowPassFilter: Boolean = true,
    val manualThrust: Float = 0.52f,
    val windForce: Float = 0f,
    val externalDisturbance: Float = 0f,
    val payloadMassKg: Float = 12f,
    val payloadReleased: Boolean = false,
    val integralError: Float = 0f,
    val prevError: Float = 0f,
    val filteredDerivative: Float = 0f,
    val pTerm: Float = 0f,
    val iTerm: Float = 0f,
    val dTerm: Float = 0f,
    val controlOutput: Float = 0.5f,
    val podIntegrityPct: Float = 100f,
    val landingHoldSec: Float = 0f,
    val requiredHoldSec: Float = 2.5f,
    val oscilloscope: List<OscilloscopeSample> = emptyList(),
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Stabilize crane at target altitude (14m) with pod intact",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 6: DISASTER ZONE SCOUT (SLAM) ====================

enum class OccupancyCellState { UNKNOWN, FREE, OCCUPIED }

@Immutable
data class TrappedBeacon(val id: Int, val pos: Vec2, val found: Boolean = false)

@Immutable
data class SlamState(
    val gridCols: Int = 20,
    val gridRows: Int = 14,
    val trueWalls: List<Boolean> = emptyList(),
    val logOddsGrid: List<Float> = emptyList(),
    val dronePos: Vec2 = Vec2(2.5f, 11.5f),
    val droneHeadingRad: Float = -0.7f,
    val homeBase: Vec2 = Vec2(2.5f, 11.5f),
    val currentFrontier: GridPos? = null,
    val returningToBase: Boolean = false,
    val lidarRays: List<LidarRay> = emptyList(),
    val beacons: List<TrappedBeacon> = emptyList(),
    val confidenceThreshold: Float = 0.65f,
    val rtbBatteryThreshold: Float = 22f,
    val exploredPct: Int = 0,
    val collisionCount: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Autonomous SLAM drone mapping collapsed structure...",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 7: AGRIBOT HARVEST SORTER (CV) ====================

enum class ProduceKind { RIPE_TOMATO, UNRIPE_GREEN, LEAF }

@Immutable
data class ProduceItem(
    val id: Int,
    val x: Float,
    val y: Float,
    val hueDeg: Float,
    val saturation: Float,
    val value: Float,
    val radius: Float,
    val kind: ProduceKind,
    val segmentedMask: Boolean = false,
    val diverted: Boolean = false,
    val resolved: Boolean = false
)

@Immutable
data class VisionSorterState(
    val items: List<ProduceItem> = emptyList(),
    val hueMinDeg: Float = 0f,
    val hueMaxDeg: Float = 26f,
    val saturationMin: Float = 0.52f,
    val medianFilterEnabled: Boolean = true,
    val greenhouseFlicker: Float = 0f,
    val noiseLevel: Float = 0.18f,
    val diverterActiveSec: Float = 0f,
    val ripeSortedCount: Int = 0,
    val falseRejectCount: Int = 0,
    val missedRipeCount: Int = 0,
    val processedCount: Int = 0,
    val targetTotal: Int = 12,
    val nextSpawnId: Int = 1,
    val spawnTimerSec: Float = 0f,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Tune HSV bounds & trigger diverter on ripe red tomatoes",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 8: REEF PATROL SWARM (BOIDS) ====================

@Immutable
data class BoidBoat(val id: Int, val pos: Vec2, val vel: Vec2, val headingRad: Float)

@Immutable
data class OilParticle(val pos: Vec2, val vel: Vec2, val contained: Boolean = false)

@Immutable
data class SwarmBoidsState(
    val boids: List<BoidBoat> = emptyList(),
    val oilParticles: List<OilParticle> = emptyList(),
    val meshLinks: List<Pair<Int, Int>> = emptyList(),
    val separationWeight: Float = 1.4f,
    val alignmentWeight: Float = 1.0f,
    val cohesionWeight: Float = 1.1f,
    val radioRange: Float = 0.28f,
    val windCurrent: Vec2 = Vec2(0.03f, 0.01f),
    val containmentGoal: Vec2 = Vec2(0.50f, 0.50f),
    val containedPct: Int = 0,
    val boatCollisions: Int = 0,
    val isolatedFrames: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    val durationTargetSec: Float = 24f,
    override val statusMessage: String = "Tune Boids weights & Radio Mesh to corral the oil slick",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 9: VOLCANO HEXAPOD (GAIT) ====================

@Immutable
data class HexapodLeg(
    val index: Int,
    val side: Int, // -1 left, +1 right
    val mountOffset: Vec2,
    val footPos: Vec2,
    val isStance: Boolean,
    val liftHeight: Float,
    val phase: Float
)

@Immutable
data class HexapodGaitState(
    val bodyX: Float = 0.08f,
    val bodyY: Float = 0.50f,
    val comWorld: Vec2 = Vec2(0.08f, 0.50f),
    val legs: List<HexapodLeg> = emptyList(),
    val supportPolygon: List<Vec2> = emptyList(),
    val isStaticallyStable: Boolean = true,
    val gaitPhaseOffset: Float = 0.50f, // 0.50 = Tripod, ~0.17 = Wave
    val stepHeight: Float = 0.65f,
    val strideFrequency: Float = 1.5f,
    val cycleTime: Float = 0f,
    val fissures: List<RectObstacle> = emptyList(),
    val tiltAngleDeg: Float = 0f,
    val tipCount: Int = 0,
    val fissureHits: Int = 0,
    val goalX: Float = 0.90f,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Cross lava fissures while keeping CoM inside Support Polygon",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 10: MICRO-MOUSE LEARNER (Q-LEARNING) ====================

enum class QMazeCell { EMPTY, WALL, SHOCK_TRAP, CHEESE_GOAL }

@Immutable
data class QLearningMazeState(
    val cols: Int = 7,
    val rows: Int = 6,
    val maze: List<QMazeCell> = emptyList(),
    val qTable: List<Float> = emptyList(), // cols * rows * 4 actions (U,R,D,L)
    val agentCell: GridPos = GridPos(0, 5),
    val startCell: GridPos = GridPos(0, 5),
    val goalCell: GridPos = GridPos(6, 0),
    val alpha: Float = 0.35f,
    val gamma: Float = 0.90f,
    val epsilon: Float = 0.25f,
    val fastTraining10x: Boolean = false,
    val episodeCount: Int = 1,
    val successCount: Int = 0,
    val trapHits: Int = 0,
    val lastReward: Float = 0f,
    val stepAccumulator: Float = 0f,
    val bestEpisodeSteps: Int = 99,
    val currentEpisodeSteps: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Agent exploring maze with tabular Q-Learning...",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 11: DEEP-SEA SOFT GRIPPER ====================

@Immutable
data class JellySpecimen(
    val id: Int,
    val pos: Vec2,
    val basePos: Vec2,
    val integrityPct: Float = 100f,
    val captured: Boolean = false,
    val sweptAway: Boolean = false,
    val crushed: Boolean = false
)

@Immutable
data class SoftGripperState(
    val airPressureKpa: Float = 48f,
    val valvePulseWidth: Float = 0.55f,
    val elastomerStiffness: Float = 0.50f,
    val currentStrength: Float = 0.3f,
    val gripperOpenRatio: Float = 0.7f,
    val contactStressKpa: Float = 0f,
    val crushThresholdKpa: Float = 72f,
    val slipThresholdKpa: Float = 26f,
    val tendonAngleRad: Float = 0.3f,
    val specimens: List<JellySpecimen> = emptyList(),
    val activeIndex: Int = 0,
    val graspHoldSec: Float = 0f,
    val capturedCount: Int = 0,
    val crushedCount: Int = 0,
    val sweptCount: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Balance pneumatic pressure to cradle jellyfish without crushing",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 12: ORBITAL DEBRIS CATCHER (KALMAN) ====================

@Immutable
data class KalmanTrackerState(
    val truePos: Vec2 = Vec2(0.15f, 0.25f),
    val trueVel: Vec2 = Vec2(0.18f, 0.11f),
    val estPos: Vec2 = Vec2(0.15f, 0.25f),
    val estVel: Vec2 = Vec2(0.15f, 0.10f),
    val covPosVar: Float = 0.015f,
    val covVelVar: Float = 0.025f,
    val processNoiseQ: Float = 0.015f,
    val measurementNoiseR: Float = 0.035f,
    val rawRadarDots: List<Vec2> = emptyList(),
    val predictedArc: List<Vec2> = emptyList(),
    val interceptorPos: Vec2 = Vec2(0.50f, 0.88f),
    val interceptorActive: Boolean = false,
    val interceptorVel: Vec2 = Vec2(),
    val radarTimerSec: Float = 0f,
    val attemptsLeft: Int = 3,
    val interceptsHit: Int = 0,
    val targetIntercepts: Int = 2,
    val kalmanError: Float = 0f,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Tune Q & R to shrink uncertainty ellipse, then Launch Intercept!",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 13: CANYON RACER (PURE PURSUIT) ====================

@Immutable
data class CanyonRacerState(
    val roverPos: Vec2 = Vec2(0.12f, 0.80f),
    val roverHeadingRad: Float = -0.8f,
    val roverSpeed: Float = 0f,
    val lookaheadDist: Float = 0.16f,
    val targetCruiseSpeed: Float = 0.28f,
    val centerSpline: List<Vec2> = emptyList(),
    val leftWallSpline: List<Vec2> = emptyList(),
    val rightWallSpline: List<Vec2> = emptyList(),
    val lookaheadTarget: Vec2 = Vec2(0.20f, 0.70f),
    val turningCurvature: Float = 0f,
    val crossTrackError: Float = 0f,
    val maxCrossTrackError: Float = 0f,
    val progressRatio: Float = 0f,
    val wallHits: Int = 0,
    val trail: List<Vec2> = emptyList(),
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Tune Lookahead Ld & Speed to carve the canyon cleanly",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 14: MED-BOT FLEET DISPATCH (BEHAVIOR TREE) ====================

enum class BtNodeStatus { IDLE, RUNNING, SUCCESS, FAILURE }
enum class MedBotMode { CHARGE_SEQUENCE, EMERGENCY_SEQUENCE, ROUTINE_SEQUENCE, PATROL_IDLE }

@Immutable
data class MedBotUnit(
    val id: Int,
    val pos: Vec2,
    val battery: Float,
    val mode: MedBotMode = MedBotMode.PATROL_IDLE,
    val assignedTaskId: Int? = null,
    val carryingPayload: Boolean = false
)

@Immutable
data class MedTask(
    val id: Int,
    val pickup: Vec2,
    val dropoff: Vec2,
    val isCodeBlue: Boolean,
    val timeRemainingSec: Float,
    val assignedBotId: Int? = null,
    val pickedUp: Boolean = false,
    val completed: Boolean = false,
    val expired: Boolean = false
)

@Immutable
data class BehaviorTreeState(
    val bots: List<MedBotUnit> = emptyList(),
    val tasks: List<MedTask> = emptyList(),
    val chargerPos: Vec2 = Vec2(0.14f, 0.85f),
    val emergencyPriorityWeight: Float = 2.6f,
    val lowBatteryThreshold: Float = 26f,
    val distanceBidPenalty: Float = 1.2f,
    val codeBlueDelivered: Int = 0,
    val routineDelivered: Int = 0,
    val expiredCount: Int = 0,
    val spawnTimerSec: Float = 0f,
    val nextTaskId: Int = 1,
    val activeTreeNode: String = "Selector(Root) -> EmergencySeq",
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    val matchDurationSec: Float = 32f,
    override val statusMessage: String = "Fleet dispatching routine & Code Blue runs via Behavior Trees",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState

// ==================== LAB 15: AQUANAUT ROV ====================

@Immutable
data class SunkenArtifact(val id: Int, val pos: Vec2, val massKg: Float, val collected: Boolean = false, val delivered: Boolean = false)

@Immutable
data class UnderwaterRovState(
    val pos: Vec2 = Vec2(0.16f, 0.25f),
    val vel: Vec2 = Vec2(),
    val ballastTrim: Float = 0.50f, // 0..1 buoyancy balance
    val thrusterAngleDeg: Float = -15f,
    val currentFeedforwardGain: Float = 0.70f,
    val manualThrottle: Float = 0.55f,
    val oceanCurrent: Vec2 = Vec2(0.12f, 0.04f),
    val buoyancyForceY: Float = 0f,
    val gravityForceY: Float = 0f,
    val dragForce: Vec2 = Vec2(),
    val thrustForce: Vec2 = Vec2(),
    val carriedMassKg: Float = 0f,
    val artifacts: List<SunkenArtifact> = emptyList(),
    val recoveryZone: Vec2 = Vec2(0.84f, 0.20f),
    val ruinsWalls: List<RectObstacle> = emptyList(),
    val artifactsDelivered: Int = 0,
    val wallScrapes: Int = 0,
    override val batteryPct: Float = 100f,
    val elapsedSec: Float = 0f,
    override val statusMessage: String = "Trim ballast & thruster vector to recover sunken artifacts",
    override val brainLines: List<String> = emptyList(),
    override val isFinished: Boolean = false,
    override val scorecard: RunScorecard? = null
) : LabRenderState
