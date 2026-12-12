package com.example.data

import com.example.model.PowerUpType
import com.example.model.RunHistoryEntry
import com.example.model.RunnerCatalog
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SuryaRepository(
    private val dao: SuryaDao
) {
    fun observeProfile(): Flow<UserProfile> =
        dao.observeProfile().map { entity ->
            entity?.toDomain() ?: UserProfile()
        }

    fun observeRunHistory(): Flow<List<RunHistoryEntry>> =
        dao.observeRecentRuns().map { list ->
            list.map { it.toDomain() }
        }

    fun observeTopRuns(): Flow<List<RunHistoryEntry>> =
        dao.observeTopRuns().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun ensureProfileExists() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
    }

    suspend fun recordRunCompletion(
        score: Long,
        distanceMeters: Long,
        coinsCollected: Long,
        runnerId: String,
        realmShifts: Long,
        endedReason: String,
        newlyCompletedMissionIds: List<String>,
        missionBonusCoins: Long
    ) {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val safeScore = score.coerceAtLeast(0L)
        val safeDistance = distanceMeters.coerceAtLeast(0L)
        val totalCoinsAdded = (coinsCollected + missionBonusCoins).coerceAtLeast(0L)

        val existingMissions = current.completedMissionIdsCsv
            .split(",")
            .filter { it.isNotBlank() }
        val mergedMissions = (existingMissions + newlyCompletedMissionIds).distinct()

        dao.upsertProfile(
            current.copy(
                coins = current.coins + totalCoinsAdded,
                highScore = maxOf(current.highScore, safeScore),
                bestDistanceMeters = maxOf(current.bestDistanceMeters, safeDistance),
                totalRuns = current.totalRuns + 1L,
                completedMissionIdsCsv = mergedMissions.joinToString(","),
            )
        )

        dao.insertRun(
            RunHistoryEntity(
                score = safeScore,
                distanceMeters = safeDistance,
                coinsCollected = coinsCollected.coerceAtLeast(0L),
                runnerId = RunnerCatalog.byId(runnerId).id,
                realmShifts = realmShifts.coerceAtLeast(0L),
                endedReason = endedReason.trim().take(40).ifEmpty { "Run Ended" }
            )
        )
    }

    suspend fun unlockOrEquipRunner(runnerId: String): Result<Unit> {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val runner = RunnerCatalog.byId(runnerId)
        val unlocked = current.unlockedRunnerIdsCsv.split(",").filter { it.isNotBlank() }.toMutableList()
        val alreadyUnlocked = unlocked.contains(runner.id)

        val nextCoins = if (alreadyUnlocked) {
            current.coins
        } else {
            if (current.coins < runner.unlockCost) {
                return Result.failure(IllegalStateException("Need ${runner.unlockCost} coins to unlock ${runner.name}."))
            }
            unlocked.add(runner.id)
            current.coins - runner.unlockCost
        }

        dao.upsertProfile(
            current.copy(
                coins = nextCoins,
                selectedRunnerId = runner.id,
                unlockedRunnerIdsCsv = unlocked.distinct().joinToString(",")
            )
        )
        return Result.success(Unit)
    }

    suspend fun upgradePowerUp(type: PowerUpType): Result<Unit> {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val currentLevel = when (type) {
            PowerUpType.MAGNET -> current.magnetLevel
            PowerUpType.SHIELD -> current.shieldLevel
            PowerUpType.AGNI_BOOST -> current.boostLevel
            PowerUpType.MULTIPLIER_2X -> current.multiplierLevel
        }
        if (currentLevel >= 5L) {
            return Result.failure(IllegalStateException("${type.title} is already at Max Level."))
        }
        val cost = upgradeCostForLevel(currentLevel)
        if (current.coins < cost) {
            return Result.failure(IllegalStateException("Need $cost coins to upgrade ${type.title}."))
        }

        val nextCoins = current.coins - cost
        val updated = when (type) {
            PowerUpType.MAGNET -> current.copy(coins = nextCoins, magnetLevel = currentLevel + 1L)
            PowerUpType.SHIELD -> current.copy(coins = nextCoins, shieldLevel = currentLevel + 1L)
            PowerUpType.AGNI_BOOST -> current.copy(coins = nextCoins, boostLevel = currentLevel + 1L)
            PowerUpType.MULTIPLIER_2X -> current.copy(coins = nextCoins, multiplierLevel = currentLevel + 1L)
        }
        dao.upsertProfile(updated)
        return Result.success(Unit)
    }

    suspend fun updateSettings(
        displayName: String,
        tiltEnabled: Boolean,
        soundEnabled: Boolean
    ): Result<Unit> {
        val cleanName = displayName.trim().take(40)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Runner name cannot be empty."))
        }
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            current.copy(
                displayName = cleanName,
                tiltEnabled = tiltEnabled,
                soundEnabled = soundEnabled
            )
        )
        return Result.success(Unit)
    }

    private fun PlayerProfileEntity.toDomain(): UserProfile = UserProfile(
        displayName = displayName,
        coins = coins,
        highScore = highScore,
        bestDistanceMeters = bestDistanceMeters,
        totalRuns = totalRuns,
        selectedRunnerId = selectedRunnerId,
        unlockedRunnerIds = unlockedRunnerIdsCsv.split(",").filter { it.isNotBlank() }.ifEmpty { listOf("aarav") },
        magnetLevel = magnetLevel,
        shieldLevel = shieldLevel,
        boostLevel = boostLevel,
        multiplierLevel = multiplierLevel,
        completedMissionIds = completedMissionIdsCsv.split(",").filter { it.isNotBlank() },
        tiltEnabled = tiltEnabled,
        soundEnabled = soundEnabled
    )

    private fun RunHistoryEntity.toDomain(): RunHistoryEntry = RunHistoryEntry(
        id = id,
        score = score,
        distanceMeters = distanceMeters,
        coinsCollected = coinsCollected,
        runnerId = runnerId,
        realmShifts = realmShifts,
        endedReason = endedReason,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun upgradeCostForLevel(currentLevel: Long): Long = currentLevel * 120L
    }
}
