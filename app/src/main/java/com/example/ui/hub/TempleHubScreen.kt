package com.example.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.SuryaGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.SuryaViewModel

enum class HubTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TEMPLE(R.string.tab_home, Icons.Filled.Explore, Icons.Outlined.Explore),
    RUNNERS(R.string.tab_runners, Icons.AutoMirrored.Filled.DirectionsRun, Icons.AutoMirrored.Outlined.DirectionsRun),
    SANCTUM(R.string.tab_upgrades, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    RANKS(R.string.tab_ranks, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)
}

@Composable
fun TempleHubScreen(
    viewModel: SuryaViewModel,
    onLaunchRun: (UserProfile) -> Unit
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val historyState by viewModel.runHistoryState.collectAsStateWithLifecycle()
    val topRunsState by viewModel.topRunsState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(HubTab.TEMPLE) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianNight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                val coins = (profileState as? UiState.Success)?.data?.coins ?: 0L
                Surface(color = ObsidianNight) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.app_name).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = SuryaGold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = SanctumSurface,
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.border(1.dp, SuryaGold.copy(alpha = 0.45f), RoundedCornerShape(50.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MonetizationOn,
                                        contentDescription = "Coins",
                                        tint = SuryaGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "$coins",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Settings",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = SanctumSurface) {
                        HubTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SanctumSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HubTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
                        when (val state = profileState) {
                            is UiState.Loading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = SuryaGold)
                                }
                            }
                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val profile = state.data
                                when (selectedTab) {
                                    HubTab.TEMPLE -> TempleHomeTab(
                                        profile = profile,
                                        historyState = historyState,
                                        onStartRun = { onLaunchRun(profile) }
                                    )
                                    HubTab.RUNNERS -> RunnersTab(
                                        profile = profile,
                                        onSelectOrUnlock = { runnerId -> viewModel.selectOrUnlockRunner(runnerId) }
                                    )
                                    HubTab.SANCTUM -> SanctumUpgradesTab(
                                        profile = profile,
                                        onUpgrade = { power -> viewModel.upgradePowerUp(power) }
                                    )
                                    HubTab.RANKS -> LeaderboardTab(
                                        topRunsState = topRunsState
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val loadedProfile = (profileState as? UiState.Success)?.data
    if (showSettingsDialog && loadedProfile != null) {
        var nameInput by remember(loadedProfile.displayName) { mutableStateOf(loadedProfile.displayName) }
        var tiltEnabled by remember(loadedProfile.tiltEnabled) { mutableStateOf(loadedProfile.tiltEnabled) }
        var soundEnabled by remember(loadedProfile.soundEnabled) { mutableStateOf(loadedProfile.soundEnabled) }

        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = SanctumSurface,
            title = { Text("Runner Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 40) nameInput = it },
                        label = { Text("Runner Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("runner_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tilt-to-Steer", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Use device tilt to switch lanes", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        }
                        Switch(
                            checked = tiltEnabled,
                            onCheckedChange = { tiltEnabled = it },
                            modifier = Modifier.testTag("tilt_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Arcade Sound FX", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Synthesized chimes & impact cues", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        }
                        Switch(
                            checked = soundEnabled,
                            onCheckedChange = { soundEnabled = it },
                            modifier = Modifier.testTag("sound_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateSettings(nameInput, tiltEnabled, soundEnabled)
                        showSettingsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuryaGold, contentColor = ObsidianNight),
                    modifier = Modifier.testTag("save_settings_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
