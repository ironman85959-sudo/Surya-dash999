package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ChandraCyan
import com.example.ui.theme.ChandraMint
import com.example.ui.theme.ChandraViolet
import com.example.ui.theme.SuryaAmber
import com.example.ui.theme.SuryaGold

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UserProfile(
    val displayName: String = "Surya Runner",
    val coins: Long = 150L,
    val highScore: Long = 0L,
    val bestDistanceMeters: Long = 0L,
    val totalRuns: Long = 0L,
    val selectedRunnerId: String = "aarav",
    val unlockedRunnerIds: List<String> = listOf("aarav"),
    val magnetLevel: Long = 1L,
    val shieldLevel: Long = 1L,
    val boostLevel: Long = 1L,
    val multiplierLevel: Long = 1L,
    val completedMissionIds: List<String> = emptyList(),
    val tiltEnabled: Boolean = false,
    val soundEnabled: Boolean = true
)

data class RunHistoryEntry(
    val id: Long = 0L,
    val score: Long = 0L,
    val distanceMeters: Long = 0L,
    val coinsCollected: Long = 0L,
    val runnerId: String = "aarav",
    val realmShifts: Long = 0L,
    val endedReason: String = "Caught by Guardian",
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class PowerUpType(
    val title: String,
    val description: String,
    val accent: Color
) {
    MAGNET("Gold Magnet", "Pulls Surya coins & Chandra orbs across all 3 lanes.", SuryaGold),
    SHIELD("Surya Shield", "Absorbs one obstacle collision without stumbling.", ChandraCyan),
    AGNI_BOOST("Agni Boost", "Blazes forward invincibly at supersonic speed.", SuryaAmber),
    MULTIPLIER_2X("2x Relic Gem", "Doubles your distance score & coin value.", ChandraViolet)
}

data class RunnerCharacter(
    val id: String,
    val name: String,
    val title: String,
    val perkDescription: String,
    val unlockCost: Long,
    val primaryColor: Color,
    val scarfColor: Color,
    val coinMultiplierBonus: Float = 1.0f,
    val jumpHangBonus: Float = 1.0f,
    val startsWithShield: Boolean = false,
    val chakraChargeMultiplier: Float = 1.0f
)

object RunnerCatalog {
    val all: List<RunnerCharacter> = listOf(
        RunnerCharacter(
            id = "aarav",
            name = "Aarav",
            title = "Sun Temple Explorer",
            perkDescription = "Balanced agility & fast corner recovery across both realms.",
            unlockCost = 0L,
            primaryColor = SuryaGold,
            scarfColor = SuryaAmber
        ),
        RunnerCharacter(
            id = "tara",
            name = "Tara",
            title = "Vayu Wind Dancer",
            perkDescription = "+18% jump hang-time & faster Chakra energy charge.",
            unlockCost = 350L,
            primaryColor = ChandraCyan,
            scarfColor = ChandraMint,
            jumpHangBonus = 1.18f,
            chakraChargeMultiplier = 1.25f
        ),
        RunnerCharacter(
            id = "veer",
            name = "Veer",
            title = "Agni Sanctum Guardian",
            perkDescription = "Begins every run protected by an active Surya Shield.",
            unlockCost = 750L,
            primaryColor = Color(0xFFFF6D3B),
            scarfColor = SuryaGold,
            startsWithShield = true
        ),
        RunnerCharacter(
            id = "kaya",
            name = "Kaya",
            title = "Chandra Shadow Blade",
            perkDescription = "Earns +50% bonus coins on every pickup in both realms.",
            unlockCost = 1400L,
            primaryColor = ChandraViolet,
            scarfColor = ChandraCyan,
            coinMultiplierBonus = 1.5f
        )
    )

    fun byId(id: String): RunnerCharacter = all.firstOrNull { it.id == id } ?: all.first()
}

data class MissionDefinition(
    val id: String,
    val title: String,
    val rewardCoins: Long,
    val checkCompleted: (distanceMeters: Long, coins: Long, score: Long, realmShifts: Long, jumps: Int, slides: Int) -> Boolean
)

object MissionCatalog {
    val all: List<MissionDefinition> = listOf(
        MissionDefinition(
            id = "first_300m",
            title = "Reach 300m in a single run",
            rewardCoins = 100L,
            checkCompleted = { d, _, _, _, _, _ -> d >= 300L }
        ),
        MissionDefinition(
            id = "coin_hoarder_50",
            title = "Collect 50 coins in one run",
            rewardCoins = 120L,
            checkCompleted = { _, c, _, _, _, _ -> c >= 50L }
        ),
        MissionDefinition(
            id = "realm_walker_2",
            title = "Survive 2 Surya-Chandra Realm Shifts",
            rewardCoins = 180L,
            checkCompleted = { _, _, _, shifts, _, _ -> shifts >= 2L }
        ),
        MissionDefinition(
            id = "acrobat_12",
            title = "Perform 12 Jumps in one run",
            rewardCoins = 110L,
            checkCompleted = { _, _, _, _, jumps, _ -> jumps >= 12 }
        ),
        MissionDefinition(
            id = "shadow_slider_8",
            title = "Slide under 8 obstacles in one run",
            rewardCoins = 110L,
            checkCompleted = { _, _, _, _, _, slides -> slides >= 8 }
        ),
        MissionDefinition(
            id = "legend_5000",
            title = "Score 5,000+ points in a single dash",
            rewardCoins = 300L,
            checkCompleted = { _, _, score, _, _, _ -> score >= 5000L }
        )
    )
}
