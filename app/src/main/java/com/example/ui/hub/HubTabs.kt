package com.example.ui.hub

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Attractions
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SuryaRepository
import com.example.model.MissionCatalog
import com.example.model.PowerUpType
import com.example.model.RunHistoryEntry
import com.example.model.RunnerCatalog
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.ChandraCyan
import com.example.ui.theme.ChandraMint
import com.example.ui.theme.ChandraViolet
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.SanctumSurfaceElevated
import com.example.ui.theme.SuryaAmber
import com.example.ui.theme.SuryaGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun TempleHomeTab(
    profile: UserProfile,
    historyState: UiState<List<RunHistoryEntry>>,
    onStartRun: () -> Unit
) {
    val activeRunner = RunnerCatalog.byId(profile.selectedRunnerId)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(MaterialTheme.shapes.large)
                    .border(1.dp, SuryaGold.copy(alpha = 0.45f), MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_guardian_chase_1797067644965),
                    contentDescription = "Surya Dash realistic temple chase",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianNight.copy(alpha = 0.25f),
                                    ObsidianNight.copy(alpha = 0.88f)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.border(1.dp, activeRunner.primaryColor.copy(alpha = 0.7f), RoundedCornerShape(50.dp))
                        ) {
                            Text(
                                text = "RUNNER: ${activeRunner.name.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = activeRunner.primaryColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = if (profile.tiltEnabled) "SWIPE + TILT" else "SWIPE CONTROLS",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChandraCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Ready to Dash, ${profile.displayName}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Swipe to dodge & turn 90° corners. Double-tap when Chakra hits 100%!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStartRun,
                            colors = ButtonDefaults.buttonColors(containerColor = SuryaGold, contentColor = ObsidianNight),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_run_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.play_now),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                }
            }
        }

        // Player High Score / Best Distance / Total Runs Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile("HIGH SCORE", "${profile.highScore}", SuryaGold, Modifier.weight(1f))
                StatTile("BEST RUN", "${profile.bestDistanceMeters}m", ChandraCyan, Modifier.weight(1f))
                StatTile("TOTAL RUNS", "${profile.totalRuns}", ChandraViolet, Modifier.weight(1f))
            }
        }

        // Missions Checklist
        item {
            Text(
                text = "TEMPLE MISSIONS",
                style = MaterialTheme.typography.labelSmall,
                color = SuryaGold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(MissionCatalog.all, key = { it.id }) { mission ->
            val done = profile.completedMissionIds.contains(mission.id)
            Surface(
                color = if (done) SanctumSurface.copy(alpha = 0.6f) else SanctumSurfaceElevated,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (done) ChandraMint.copy(alpha = 0.45f) else OutlineSubtle,
                        MaterialTheme.shapes.medium
                    )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (done) ChandraMint else SuryaGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = mission.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (done) TextMuted else TextPrimary
                        )
                    }
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            text = if (done) "DONE" else "+${mission.rewardCoins}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (done) ChandraMint else SuryaGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Recent Runs History
        item {
            Text(
                text = "RECENT RUNS",
                style = MaterialTheme.typography.labelSmall,
                color = ChandraCyan,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        when (historyState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = SuryaGold)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = historyState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val runs = historyState.data
                if (runs.isEmpty()) {
                    item {
                        Surface(
                            color = SanctumSurface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No dashes recorded yet. Tap START RUN to set your first Temple record!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(runs, key = { it.id }) { run ->
                        Surface(
                            color = SanctumSurface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, MaterialTheme.shapes.medium)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${run.score} pts · ${run.distanceMeters}m",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${RunnerCatalog.byId(run.runnerId).name} · ${run.endedReason}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = "+${run.coinsCollected} coins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuryaGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RunnersTab(
    profile: UserProfile,
    onSelectOrUnlock: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "TEMPLE RUNNERS",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Each hero brings a distinct ability across Surya & Chandra realms.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        items(RunnerCatalog.all, key = { it.id }) { runner ->
            val unlocked = profile.unlockedRunnerIds.contains(runner.id)
            val equipped = profile.selectedRunnerId == runner.id
            val canAfford = profile.coins >= runner.unlockCost

            Surface(
                color = if (equipped) SanctumSurfaceElevated else SanctumSurface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.5.dp,
                        if (equipped) runner.primaryColor else OutlineSubtle,
                        MaterialTheme.shapes.large
                    )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(runner.primaryColor, runner.scarfColor))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                            contentDescription = runner.name,
                            tint = ObsidianNight,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = runner.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(text = runner.title, style = MaterialTheme.typography.labelSmall, color = runner.primaryColor)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = runner.perkDescription, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    when {
                        equipped -> {
                            Surface(
                                color = runner.primaryColor.copy(alpha = 0.2f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.border(1.dp, runner.primaryColor, MaterialTheme.shapes.small)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = runner.primaryColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                        unlocked -> {
                            OutlinedButton(
                                onClick = { onSelectOrUnlock(runner.id) },
                                modifier = Modifier.testTag("equip_runner_${runner.id}")
                            ) {
                                Text("EQUIP", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        else -> {
                            Button(
                                onClick = { onSelectOrUnlock(runner.id) },
                                enabled = canAfford,
                                colors = ButtonDefaults.buttonColors(containerColor = SuryaGold, contentColor = ObsidianNight),
                                modifier = Modifier.testTag("unlock_runner_${runner.id}")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${runner.unlockCost}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SanctumUpgradesTab(
    profile: UserProfile,
    onUpgrade: (PowerUpType) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "RELIC SANCTUM",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Spend Surya coins to extend power-up duration up to Level 5.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        items(PowerUpType.entries, key = { it.name }) { power ->
            val level = when (power) {
                PowerUpType.MAGNET -> profile.magnetLevel
                PowerUpType.SHIELD -> profile.shieldLevel
                PowerUpType.AGNI_BOOST -> profile.boostLevel
                PowerUpType.MULTIPLIER_2X -> profile.multiplierLevel
            }
            val isMax = level >= 5L
            val cost = SuryaRepository.upgradeCostForLevel(level)
            val canAfford = profile.coins >= cost
            val icon = when (power) {
                PowerUpType.MAGNET -> Icons.Filled.Attractions
                PowerUpType.SHIELD -> Icons.Filled.Shield
                PowerUpType.AGNI_BOOST -> Icons.Filled.Bolt
                PowerUpType.MULTIPLIER_2X -> Icons.Filled.Star
            }

            Surface(
                color = SanctumSurface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSubtle, MaterialTheme.shapes.large)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = power.accent.copy(alpha = 0.18f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = power.title, tint = power.accent, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "${power.title} · Lv.$level/5", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(text = power.description, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (pip in 1..5) {
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (pip <= level) power.accent else OutlineSubtle)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (isMax) {
                        Text("MAX", style = MaterialTheme.typography.labelSmall, color = ChandraMint)
                    } else {
                        Button(
                            onClick = { onUpgrade(power) },
                            enabled = canAfford,
                            colors = ButtonDefaults.buttonColors(containerColor = SuryaGold, contentColor = ObsidianNight),
                            modifier = Modifier.testTag("upgrade_${power.name.lowercase()}")
                        ) {
                            Icon(Icons.Filled.Upgrade, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("$cost", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardTab(
    topRunsState: UiState<List<RunHistoryEntry>>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "TEMPLE HALL OF FAME",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Your highest Surya Dash scores saved locally on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        when (topRunsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SuryaGold)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(topRunsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val entries = topRunsState.data
                if (entries.isEmpty()) {
                    item {
                        Surface(color = SanctumSurface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = SuryaGold, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Complete your first run to claim the #1 Temple Record!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(entries, key = { _, e -> e.id }) { index, entry ->
                        val isTop = index == 0
                        val rankColor = when (index) {
                            0 -> SuryaGold
                            1 -> Color(0xFFD9E1EE)
                            2 -> SuryaAmber
                            else -> TextMuted
                        }
                        Surface(
                            color = if (isTop) SanctumSurfaceElevated else SanctumSurface,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isTop) SuryaGold.copy(alpha = 0.7f) else OutlineSubtle,
                                    MaterialTheme.shapes.medium
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = rankColor,
                                    modifier = Modifier.width(42.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${RunnerCatalog.byId(entry.runnerId).name} · ${entry.distanceMeters}m",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "+${entry.coinsCollected} coins · ${entry.endedReason}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = "${entry.score}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SuryaGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SanctumSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.border(1.dp, OutlineSubtle, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = accent)
        }
    }
}
