# RoboCraft Academy

**RoboCraft Academy** is a gamified 2D Android robotics simulator built with Kotlin and Jetpack Compose (Material 3). Designed for high school and introductory engineering students, it turns foundational robotics mathematics, perception, planning, and control theory into **15 interactive, 60 Hz playable labs**—paired with live **"View Robot Brain"** visualizations, physical `SensorManager` disturbance injection, haptic feedback, and a cross-lab Scrap Bolts upgrade economy.

![RoboCraft Academy Workshop Banner](app/src/main/res/drawable/img_hub_banner.jpg)

---

## App Preview

| Academy Hub (15 Labs & Upgrades) | Lab Simulation & Robot Brain Telemetry |
| :---: | :---: |
| <img src="docs/screenshots/hub_screen.jpg" alt="RoboCraft Academy Hub Screen" width="320" /> | <img src="docs/screenshots/lab_play.jpg" alt="Sky-Crane Rescue PID Simulation" width="320" /> |

---

## Installation & Getting Started

### Prerequisites
- **Android Studio** (Ladybug / Meerkat or newer) with **Android SDK 36** (`minSdk 24`, `targetSdk 36`)
- **JDK 11+** (configured in `app/build.gradle.kts`)
- **Gradle** (included toolchain via system `gradle` or Android Studio sync)
- An Android device or emulator (API 24+) — motion sensor disturbance injection uses `TYPE_ACCELEROMETER` when present

### Setup & Installation Steps

1. **Clone the repository:**
   ```bash
   git clone <repository-url>
   cd robocraft-academy
   ```

2. **Open in Android Studio (Recommended):**
   - Launch Android Studio and choose **File → Open**, selecting the project root folder.
   - Let Gradle sync dependencies (Jetpack Compose Material 3, Navigation Compose, `DataStore` Preferences, Coroutines, and Robolectric/JUnit test dependencies).
   - Select a target emulator or USB-debugging Android device and click **Run (`app`)**.

3. **Build & Install via Command Line:**
   - Ensure `ANDROID_SDK_ROOT` is set in your environment.
   - Build the debug APK:
     ```bash
     gradle assembleDebug
     ```
   - Install the APK onto a connected device or running emulator:
     ```bash
     adb install -r app/build/outputs/apk/debug/app-debug.apk
     ```

4. **Run Automated Verification Tests:**
   - Run all pure-JVM simulation engine tests (covers all 15 labs):
     ```bash
     gradle :app:testDebugUnitTest --tests "com.example.RoboticsEnginesTest"
     ```
   - Run the full unit test suite (note: `ExampleRobolectricTest` requires Maven access or cached Robolectric SDK jars on first run):
     ```bash
     gradle :app:testDebugUnitTest
     ```

---

## Pedagogical Design & Shared Mechanics

- **Glass-Box Learning ("View Robot Brain"):** Every lab has a live telemetry toggle that displays the exact equations, state transitions, open/closed node counts, covariance values, or force vectors running at 60 Hz alongside visual overlays on the `Canvas`.
- **3-Metric Grading:** Each run is scored `0–100%` on **Accuracy**, **Safety / Stability**, and **Battery Efficiency**, awarding **1–3 Stars**, **Badges**, and **Scrap Bolts**.
- **Cross-Lab Hardware Upgrade Bay:** Scrap Bolts earned in any lab persist via Jetpack `DataStore` (`ProgressRepository.kt`) and unlock 5 hardware upgrades (**Precision Encoders**, **Long-Range LiDAR**, **High-Torque Servos**, **Low-Noise IMU**, and **Neural Compute Core**) that measurably improve physical performance across labs.

---

## The 15 Robotics Labs: Descriptions, Educational Rationale & Simulation Screenshots

### Tier 1 — Core Foundations (Labs 1–5)

#### Lab 01 — RoboArm Assembly (*Inverse Kinematics*)
- **Simulation Description:** Tap or drag anywhere in the 2D workspace (or scrub joint angle sliders $\theta_1, \theta_2$) to guide a 2-link planar robotic arm ($L_1, L_2$). Pick fragile silicon chips from a moving conveyor belt and place them into target green bins while avoiding a ceiling gantry beam. Toggle **Elbow-Up / Elbow-Down** and clamp/release the articulated gripper jaw.
- **Educational Rationale:** Students build physical intuition for **analytical Inverse Kinematics** ($\arccos$ law of cosines), **multiple IK solution branches** (seeing how switching Elbow-Up vs. Elbow-Down clears overhead obstacles without changing target coordinates), and **kinematic singularities** (highlighted in red when approaching $L_1 + L_2$, where $\det(J) \to 0$).

![Lab 01 — RoboArm Assembly 2D Simulation](docs/screenshots/lab01_roboarm.png)

#### Lab 02 — Cave Mapper (*LiDAR & Sensor Fusion*)
- **Simulation Description:** Pilot a top-down rover through a dark, S-curved subterranean cavern filled with slippery mud zones and retro-reflective wall landmarks using 16-ray 2D LiDAR scans. Both the **True Robot** and the robot's **Estimated Ghost Position** are rendered simultaneously while you tune the **Complementary Filter Trust ($\alpha$)** slider.
- **Educational Rationale:** Teaches **why single sensors fail in isolation**: wheel odometry drifts catastrophically during mud slip when $\alpha$ is near `0`, whereas pure LiDAR suffers jitter when $\alpha$ is near `1`. Watching the Ghost diverge from the True pose demonstrates how Complementary Filtering ($\hat{x} = (1-\alpha)x_{\text{odom}} + \alpha x_{\text{LiDAR}}$) anchors state estimation.

![Lab 02 — Cave Mapper 2D Simulation](docs/screenshots/lab02_cave_mapper.png)

#### Lab 03 — Warehouse Swarm (*Weighted $A^*$ Path Planning*)
- **Simulation Description:** Plan and execute an AGV trajectory across a 14×10 warehouse grid containing static shelving racks, a charging pad, and patrolling dynamic forklifts. Adjust the **Heuristic Weight ($w$ in $f = g + w \cdot h$)** and **Obstacle Safety Margin (`0x–2x`)**, trigger **Run Planner**, or **Spawn Forklift** mid-run to force live replanning.
- **Educational Rationale:** Visualizes graph search mechanics by animating explored closed nodes (translucent cyan) before locking the optimal emerald path. Students directly observe the classic **optimality vs. search-speed trade-off** of Weighted $A^*$ and how conservative safety-margin inflation can seal narrow aisles.

![Lab 03 — Warehouse Swarm 2D Simulation](docs/screenshots/lab03_warehouse_swarm.png)

#### Lab 04 — SumoBot Arena (*Finite State Machines*)
- **Simulation Description:** Watch your autonomous SumoBot battle an AI rival inside a circular Dohyo ring using a front ultrasonic cone and bottom white-line reflectance sensors. Tune `SEARCH` spin speed, `CHARGE` ultrasonic trigger distance, and `EDGE_RETREAT` reverse hysteresis duration while the active state node lights up in real time.
- **Educational Rationale:** Introduces **deterministic Finite State Machines (FSMs)** for reactive robotics—showing how sensor guards drive state transitions (`SEARCH` → `CHARGE` → `EDGE_RETREAT`) and why **hysteresis timers** are essential to prevent rapid oscillation at ring boundaries.

![Lab 04 — SumoBot Arena 2D Simulation](docs/screenshots/lab04_sumo_arena.png)

#### Lab 05 — Sky-Crane Rescue (*Feedback & PID Control*)
- **Simulation Description:** Stabilize a 2D quadrotor carrying a fragile suspended medical pod onto a landing pad under wind gusts, optional phone-shake accelerometer disturbances, and a mid-run $+5\text{ kg}$ payload mass increase. Switch between **Open-Loop**, **Bang-Bang**, and **Full PID** ($K_p, K_i, K_d$ + Derivative Low-Pass Filter toggle) while watching a live scrolling **Oscilloscope**.
- **Educational Rationale:** Provides immediate visual feedback on control loop behavior: Open-Loop drifts with disturbances, Bang-Bang chatters violently, Proportional-only sags under added payload mass, **Integral ($K_i$)** removes steady-state error, and **Derivative ($K_d$) + LPF** damps overshoot without amplifying IMU noise.

![Lab 05 — Sky-Crane Rescue 2D Simulation](docs/screenshots/lab05_sky_crane.png)

---

### Tier 2 — Autonomy & AI (Labs 6–10)

#### Lab 06 — Disaster Zone Scout (*SLAM & Occupancy Grid Mapping*)
- **Simulation Description:** Deploy an autonomous scout drone into an unmapped collapsed building. Casting 24+ LiDAR rays per tick, it updates a 20×14 **log-odds occupancy probability grid** (`UNKNOWN`, `FREE`, `OCCUPIED`), locates 3 trapped survivor beacons, and returns to base before battery depletion. Tune **LiDAR Confidence Threshold** and **Return-to-Base Battery Margin**.
- **Educational Rationale:** Demystifies **Simultaneous Localization and Mapping (SLAM)** and **frontier-based exploration**. Students see how binary ray hits/misses accumulate into probabilistic log-odds beliefs and learn mission-level energy budgeting (exploration depth vs. safe RTB reserve).

![Lab 06 — Disaster Zone Scout 2D Simulation](docs/screenshots/lab06_disaster_scout.png)

#### Lab 07 — AgriBot Harvest Sorter (*Computer Vision & HSV Thresholding*)
- **Simulation Description:** Inspect ripe red tomatoes, unripe green tomatoes, and leaves speeding down a conveyor belt under flickering greenhouse lights and camera noise. Tune **Hue Min/Max**, **Saturation Min**, toggle the **Median Noise Filter**, and fire the pneumatic **Divert Gate** as segmented masks pass the chute.
- **Educational Rationale:** Explains why **HSV color space** outperforms raw RGB under variable illumination and demonstrates how **median filtering** eliminates salt-and-pepper pixel noise before connected-component bounding boxes and centroids trigger physical actuation.

![Lab 07 — AgriBot Harvest Sorter 2D Simulation](docs/screenshots/lab07_agribot_sorter.png)

#### Lab 08 — Reef Patrol Swarm (*Swarm Robotics & Reynolds Boids*)
- **Simulation Description:** Coordinate 15 decentralized ocean-cleaning micro-boats corralling an expanding, wind-drifted oil slick inside a containment perimeter. Adjust **Separation**, **Alignment**, **Cohesion**, and **Radio Mesh Range** sliders while inspecting peer-to-peer mesh links and velocity vectors.
- **Educational Rationale:** Demonstrates **emergent multi-agent behavior** from purely local rules. Students discover how excessive Cohesion causes boat collisions, low Alignment scatters formation, and insufficient Radio Mesh Range fractures the fleet into disconnected subgroups.

![Lab 08 — Reef Patrol Swarm 2D Simulation](docs/screenshots/lab08_reef_patrol.png)

#### Lab 09 — Volcano Hexapod (*Legged Locomotion & Gait Generation*)
- **Simulation Description:** Walk a 6-legged robot across jagged lava fissures. Morph **Gait Phase Offset** smoothly from **Tripod Gait** (`0.50`) to **Wave Gait** (`0.17`), tune **Step Height** and **Stride Frequency**, and watch the dynamic green/red **Support Polygon** and projected **Center of Mass (CoM)** dot.
- **Educational Rationale:** Teaches **static walking stability** in legged robotics: lifting too many legs simultaneously (or stepping into a fissure with low clearance) shrinks or breaks the convex-hull Support Polygon so the CoM falls outside, causing the robot to tip.

![Lab 09 — Volcano Hexapod 2D Simulation](docs/screenshots/lab09_volcano_hexapod.png)

#### Lab 10 — Micro-Mouse Learner (*Reinforcement Learning / Tabular Q-Learning*)
- **Simulation Description:** Train an autonomous grid rover on-device to navigate around walls and electric shock traps (`-12` reward) to reach the cheese goal (`+25` reward). Tune **Learning Rate ($\alpha$)**, **Discount Factor ($\gamma$)**, and **Exploration Rate ($\epsilon$)**, toggle **1x / 10x Training Speed**, or **Reset Q-Table** while live directional policy arrows and Q-value heatmaps form in every cell.
- **Educational Rationale:** Makes **Bellman Q-Learning** concrete: students observe the exploration-exploitation dilemma ($\epsilon$), see how $\gamma$ propagates future cheese rewards backward across cells, and watch chaotic random walks crystallize into an optimal directional policy.

![Lab 10 — Micro-Mouse Learner 2D Simulation](docs/screenshots/lab10_micromouse_ql.png)

---

### Tier 3 — Field & Control (Labs 11–15)

#### Lab 11 — Deep-Sea Soft Gripper (*Soft Continuum Robotics*)
- **Simulation Description:** Operate a soft pneumatic tentacle robot harvesting delicate bioluminescent jellyfish swaying in underwater current surges. Adjust **Air Pressure (kPa)**, **Valve Pulse Width**, and **Elastomer Stiffness** to keep real-time contact stress inside the `26–72 kPa` safe compliance window.
- **Educational Rationale:** Contrasts soft robotics with rigid grippers by showing how **structural compliance and pneumatic modulation** enable delicate object handling under uncertain hydrodynamic loads—too much pressure crushes tissue, too little lets ocean surges sweep the specimen away.

![Lab 11 — Deep-Sea Soft Gripper 2D Simulation](docs/screenshots/lab11_soft_gripper.png)

#### Lab 12 — Orbital Debris Catcher (*Kalman Filter Prediction*)
- **Simulation Description:** Track a tumbling space capsule using intermittent, noisy radar pings and fire an orbital interceptor along the predicted trajectory. Tune **Process Noise ($Q$)** and **Measurement Noise ($R$)** while observing raw radar dots, the predicted future arc, and the **Kalman Covariance Uncertainty Ellipse**.
- **Educational Rationale:** Builds intuition for **Bayesian state estimation and Kalman Filtering**: setting $R$ too small causes the estimate to chase noisy radar dots; setting $Q$ too small makes the filter lag behind maneuvers; tuning $Q/R$ balances trust between dynamics and measurements to collapse the uncertainty ellipse before launch.

![Lab 12 — Orbital Debris Catcher 2D Simulation](docs/screenshots/lab12_orbital_debris.png)

#### Lab 13 — Canyon Racer (*Pure Pursuit Trajectory Tracking*)
- **Simulation Description:** Drive an autonomous rover through a winding planetary canyon spline flanked by rocky walls. Adjust **Lookahead Distance ($L_d$)** and **Target Cruise Speed** while watching the lookahead circle, target waypoint intersection, and turning curvature arc ($\kappa = 2 y_{\text{local}} / L_d^2$).
- **Educational Rationale:** Demonstrates geometric **Pure Pursuit path tracking** and the fundamental $L_d$ trade-off: short lookahead distances trigger high-gain steering oscillation at speed, while overly long lookahead distances cause the vehicle to cut corners straight into canyon walls.

![Lab 13 — Canyon Racer 2D Simulation](docs/screenshots/lab13_canyon_racer.png)

#### Lab 14 — Med-Bot Fleet Dispatch (*Behavior Trees & Task Allocation*)
- **Simulation Description:** Manage three autonomous hospital delivery bots handling routine pharmacy runs while sudden **Code Blue** emergency blood-pack orders spawn mid-run. Tune **Emergency Priority Weight**, **Low-Battery Return Threshold**, and **Distance Bidding Penalty** while a live mini-diagram highlights active `Selector` and `Sequence` Behavior Tree nodes.
- **Educational Rationale:** Introduces **Behavior Trees (BTs)** and **market-based multi-robot task allocation**—showing how hierarchical fallback selectors enforce safety invariants (battery charging) while utility bidding enables decentralized preemption when life-critical Code Blue tasks appear.

![Lab 14 — Med-Bot Fleet Dispatch 2D Simulation](docs/screenshots/lab14_medbot_dispatch.png)

#### Lab 15 — Aquanaut ROV (*Buoyancy, Quadratic Drag & Thrust Vectoring*)
- **Simulation Description:** Pilot an underwater Remotely Operated Vehicle through sunken ruins to recover heavy artifacts (`+4 kg` and `+7 kg`) in shifting ocean currents. Tune **Ballast Tank Trim**, **Thruster Vector Angle**, **Throttle**, and **Current Feedforward Gain** while the Brain overlay plots live **Buoyancy, Gravity, Quadratic Drag, and Thrust** force vectors.
- **Educational Rationale:** Integrates full 2D **rigid-body fluid dynamics**—teaching Archimedes neutral buoyancy trimming (especially after picking up dense cargo), nonlinear **quadratic water drag** ($F_d = -\frac{1}{2}\rho C_d A |\vec{v}|\vec{v}$), and **feedforward current disturbance rejection**.

![Lab 15 — Aquanaut ROV 2D Simulation](docs/screenshots/lab15_aquanaut_rov.png)

---

## Architecture & Project Structure

- **Pure-Kotlin 60 Hz Engines (`com.example.engine`):** All physics and robotics math are decoupled from Jetpack Compose via `RoboticsLabEngine<S : LabRenderState>`, `LabControlInput`, and `EngineStepResult`, enabling fast headless JVM unit tests.
- **Custom Compose `Canvas` Renderers (`com.example.ui.components`):** Zero external game/charting libraries; dynamically sized via `DrawScope` and `BoxWithConstraints` for handhelds and tablets.
- **Hardware & Persistence (`com.example.hardware`, `com.example.data`):** Lifecycle-aware `SensorManager` + `Vibrator` feedback and local Jetpack `DataStore` persistence.

```text
app/src/
├── main/
│   ├── AndroidManifest.xml                  # VIBRATE permission & launcher config
│   ├── res/
│   │   ├── font/                            # Bundled Space Grotesk, Plus Jakarta Sans, JetBrains Mono
│   │   ├── drawable/                        # Adaptive icon layers & img_hub_banner.jpg
│   │   └── mipmap-*/                        # Custom adaptive & round launcher icons
│   └── java/com/example/
│       ├── MainActivity.kt                  # Edge-to-edge Navigation Compose host & SensorManager lifecycle
│       ├── data/ProgressRepository.kt       # DataStore persistence for stars, Scrap Bolts, badges, upgrades
│       ├── engine/                          # RoboticsLabEngine.kt + 15 pure-Kotlin simulation engines
│       ├── hardware/DeviceFeedbackManager.kt# Accelerometer disturbance & Vibrator tactile feedback
│       ├── model/RoboticsModels.kt          # LabType, UpgradeType, LabRenderState & 15 state models
│       ├── ui/components/                   # LabCanvases*.kt, LabControlDecks*.kt, UpgradeSheet.kt
│       ├── ui/screens/                      # HubScreen.kt & LabPlayScreen.kt
│       ├── ui/theme/                        # Color.kt, Theme.kt, Type.kt
│       └── viewmodel/RoboCraftViewModel.kt  # 60 Hz simulation loop & state coordination
└── test/java/com/example/
    ├── RoboticsEnginesTest.kt               # JVM unit tests covering all 15 robotics engines
    ├── ExampleRobolectricTest.kt            # Android resource verification test
    └── ExampleUnitTest.kt
```
