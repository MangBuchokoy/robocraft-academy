package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LabType
import com.example.model.PlayerProgress
import com.example.model.RunScorecard
import com.example.model.UpgradeType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.max

private val Context.progressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "robocraft_academy_progress"
)

class ProgressRepository(private val context: Context) {

    private object Keys {
        val SCRAP_BOLTS = intPreferencesKey("scrap_bolts")
        val TOTAL_RUNS = intPreferencesKey("total_runs")
        val BADGES = stringSetPreferencesKey("badges")

        fun starsKey(lab: LabType) = intPreferencesKey("stars_${lab.routeKey}")
        fun bestScoreKey(lab: LabType) = intPreferencesKey("best_score_${lab.routeKey}")
        fun upgradeKey(upgrade: UpgradeType) = intPreferencesKey("upgrade_${upgrade.key}")
    }

    val progressFlow: Flow<PlayerProgress> = context.progressDataStore.data.map { prefs ->
        val stars = LabType.entries.associateWith { lab ->
            (prefs[Keys.starsKey(lab)] ?: 0).coerceIn(0, 3)
        }
        val bestScores = LabType.entries.associateWith { lab ->
            (prefs[Keys.bestScoreKey(lab)] ?: 0).coerceIn(0, 100)
        }
        val upgrades = UpgradeType.entries.associateWith { upg ->
            (prefs[Keys.upgradeKey(upg)] ?: 0).coerceIn(0, upg.maxLevel)
        }
        PlayerProgress(
            scrapBolts = prefs[Keys.SCRAP_BOLTS] ?: 40,
            labStars = stars,
            labBestScores = bestScores,
            upgradeLevels = upgrades,
            badges = prefs[Keys.BADGES] ?: emptySet(),
            totalRunsCompleted = prefs[Keys.TOTAL_RUNS] ?: 0
        )
    }

    suspend fun recordRunResult(scorecard: RunScorecard): String? {
        var unlockedBadge: String? = null
        context.progressDataStore.edit { prefs ->
            val currentBolts = prefs[Keys.SCRAP_BOLTS] ?: 40
            prefs[Keys.SCRAP_BOLTS] = currentBolts + scorecard.boltsEarned

            val currentRuns = prefs[Keys.TOTAL_RUNS] ?: 0
            prefs[Keys.TOTAL_RUNS] = currentRuns + 1

            val prevStars = prefs[Keys.starsKey(scorecard.labType)] ?: 0
            if (scorecard.starsEarned > prevStars) {
                prefs[Keys.starsKey(scorecard.labType)] = scorecard.starsEarned
            }

            val prevBest = prefs[Keys.bestScoreKey(scorecard.labType)] ?: 0
            if (scorecard.overallPct > prevBest) {
                prefs[Keys.bestScoreKey(scorecard.labType)] = scorecard.overallPct
            }

            val existingBadges = prefs[Keys.BADGES]?.toMutableSet() ?: mutableSetOf()
            if (scorecard.starsEarned == 3) {
                val labBadge = when (scorecard.labType) {
                    LabType.ROBO_ARM -> "Kinematic Ace"
                    LabType.CAVE_MAPPER -> "Ghost Hunter"
                    LabType.WAREHOUSE_SWARM -> "Optimal Pathfinder"
                    LabType.SUMO_ARENA -> "Dohyo Champion"
                    LabType.SKY_CRANE -> "PID Virtuoso"
                    LabType.DISASTER_SCOUT -> "SLAM Cartographer"
                    LabType.AGRIBOT_SORTER -> "Pixel Sorter"
                    LabType.REEF_PATROL -> "Swarm Admiral"
                    LabType.VOLCANO_HEXAPOD -> "Hexapod Walker"
                    LabType.MICROMOUSE_QL -> "RL Grandmaster"
                    LabType.DEEPSEA_SOFT_GRIPPER -> "Gentle Touch"
                    LabType.ORBITAL_DEBRIS -> "Kalman Sniper"
                    LabType.CANYON_RACER -> "Apex Pursuer"
                    LabType.MEDBOT_DISPATCH -> "Code Blue Chief"
                    LabType.AQUANAUT_ROV -> "Abyssal Pilot"
                }
                if (existingBadges.add(labBadge)) {
                    unlockedBadge = labBadge
                }
            }

            val totalStars = LabType.entries.sumOf { lab ->
                if (lab == scorecard.labType) max(prevStars, scorecard.starsEarned)
                else (prefs[Keys.starsKey(lab)] ?: 0)
            }
            if (totalStars >= 25 && existingBadges.add("Master Roboticist")) {
                unlockedBadge = unlockedBadge ?: "Master Roboticist"
            }

            if (currentRuns + 1 >= 8 && existingBadges.add("Lab Veteran")) {
                unlockedBadge = unlockedBadge ?: "Lab Veteran"
            }
            prefs[Keys.BADGES] = existingBadges
        }
        return unlockedBadge
    }

    suspend fun purchaseUpgrade(upgrade: UpgradeType): Boolean {
        val currentProgress = progressFlow.first()
        val level = currentProgress.levelOf(upgrade)
        if (level >= upgrade.maxLevel) return false
        val cost = upgrade.costForNextLevel(level)
        if (currentProgress.scrapBolts < cost) return false

        var purchased = false
        context.progressDataStore.edit { prefs ->
            val bolts = prefs[Keys.SCRAP_BOLTS] ?: 40
            val curLvl = prefs[Keys.upgradeKey(upgrade)] ?: 0
            val actualCost = upgrade.costForNextLevel(curLvl)
            if (curLvl < upgrade.maxLevel && bolts >= actualCost) {
                prefs[Keys.SCRAP_BOLTS] = bolts - actualCost
                prefs[Keys.upgradeKey(upgrade)] = curLvl + 1
                val totalUpgrades = UpgradeType.entries.sumOf { u ->
                    if (u == upgrade) curLvl + 1 else (prefs[Keys.upgradeKey(u)] ?: 0)
                }
                if (totalUpgrades >= 3) {
                    val badges = prefs[Keys.BADGES]?.toMutableSet() ?: mutableSetOf()
                    badges.add("Hardware Tinkerer")
                    prefs[Keys.BADGES] = badges
                }
                purchased = true
            }
        }
        return purchased
    }

    companion object {
        fun encoderDriftMultiplier(level: Int): Float = (1f - level * 0.14f).coerceAtLeast(0.25f)
        fun lidarRangeBonus(level: Int): Float = 1f + level * 0.15f
        fun servoSpeedMultiplier(level: Int): Float = 1f + level * 0.16f
        fun imuNoiseMultiplier(level: Int): Float = (1f - level * 0.16f).coerceAtLeast(0.20f)
        fun neuralComputeMultiplier(level: Int): Float = 1f + level * 0.20f
    }
}
