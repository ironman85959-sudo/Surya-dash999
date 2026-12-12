package com.example.ui.game

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.SuryaAudioHaptics
import com.example.game.GameHudSnapshot
import com.example.game.TempleRunEngine
import com.example.game.TempleRunGLView
import com.example.game.TurnKind
import com.example.model.UserProfile
import com.example.ui.theme.ChandraCyan
import com.example.ui.theme.ChandraMint
import com.example.ui.theme.ChandraViolet
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.SuryaAmber
import com.example.ui.theme.SuryaGold
import com.example.ui.theme.TextPrimary
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs

@Composable
fun GamePlayScreen(
    profile: UserProfile,
    onRunFinished: (GameHudSnapshot) -> Unit,
    onExitToHub: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 26.dp.toPx() }

    val audio = remember(context) { SuryaAudioHaptics(context) }
    LaunchedEffect(profile.soundEnabled) {
        audio.soundEnabled = profile.soundEnabled
    }

    var runSeed by remember { mutableIntStateOf(0) }
    val engine = remember(runSeed) { TempleRunEngine(profile, audio) }
    val inputQueue = remember(runSeed) { ConcurrentLinkedQueue<() -> Unit>() }
    var isPaused by remember(runSeed) { mutableStateOf(false) }
    var recordedGameOver by remember(runSeed) { mutableStateOf(false) }
    var hud by remember(runSeed) { mutableStateOf(engine.toHudSnapshot()) }

    LaunchedEffect(hud.isGameOver, runSeed) {
        if (hud.isGameOver && !recordedGameOver) {
            recordedGameOver = true
            onRunFinished(hud)
        }
    }

    BackHandler {
        if (hud.isGameOver) {
            onExitToHub()
        } else {
            isPaused = !isPaused
        }
    }

    // Optional Accelerometer Tilt-to-Steer when enabled in player settings
    DisposableEffect(profile.tiltEnabled, isPaused, runSeed) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || isPaused || hud.isGameOver) return
                val normalized = (-event.values[0] / 4.2f).coerceIn(-1f, 1f)
                inputQueue.offer { engine.applyTiltInput(normalized) }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (profile.tiltEnabled && accel != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .pointerInput(runSeed, isPaused) {
                if (isPaused) return@pointerInput
                detectTapGestures(
                    onDoubleTap = {
                        inputQueue.offer { engine.activateChakraSurge() }
                    }
                )
            }
            .pointerInput(runSeed, isPaused) {
                if (isPaused) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var gestureHandled = false
                    var lastPos = down.position

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        val delta = change.position - lastPos
                        lastPos = change.position
                        if (!gestureHandled) {
                            totalDx += delta.x
                            totalDy += delta.y
                            if (abs(totalDx) > swipeThresholdPx || abs(totalDy) > swipeThresholdPx) {
                                gestureHandled = true
                                if (abs(totalDx) > abs(totalDy)) {
                                    if (totalDx < 0f) {
                                        inputQueue.offer { engine.swipeLeft() }
                                    } else {
                                        inputQueue.offer { engine.swipeRight() }
                                    }
                                } else {
                                    if (totalDy < 0f) {
                                        inputQueue.offer { engine.swipeUp() }
                                    } else {
                                        inputQueue.offer { engine.swipeDown() }
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                }
            }
    ) {
        // Real 3D OpenGL ES 2.0 PBR-Textured Temple Run World
        TempleRunGLView(
            engine = engine,
            isPaused = isPaused,
            inputQueue = inputQueue,
            onHudUpdate = { snapshot -> hud = snapshot },
            modifier = Modifier.fillMaxSize()
        )

        // Dynamic Red Danger Vignette when Guardian Beast surges close
        if (hud.beastProximity > 0.52f && !hud.isGameOver) {
            val dangerAlpha = ((hud.beastProximity - 0.52f) / 0.48f).coerceIn(0f, 1f) * 0.45f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, DangerCrimson.copy(alpha = dangerAlpha))
                        )
                    )
            )
        }

        // Top HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    color = SanctumSurface.copy(alpha = 0.78f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.border(
                        1.dp,
                        if (hud.isChandraRealm) ChandraCyan.copy(alpha = 0.6f) else SuryaGold.copy(alpha = 0.6f),
                        MaterialTheme.shapes.medium
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            text = "${hud.score}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${hud.distanceMeters}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.isChandraRealm) ChandraCyan else SuryaGold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hud.isChandraRealm) "CHANDRA · 2X" else "SURYA",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.isChandraRealm) ChandraMint else SuryaAmber
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = SanctumSurface.copy(alpha = 0.78f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.border(1.dp, SuryaGold.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = "Coins collected",
                                tint = SuryaGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${hud.coinsCollected}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = SanctumSurface.copy(alpha = 0.82f),
                        shape = CircleShape,
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    ) {
                        IconButton(
                            onClick = { if (!hud.isGameOver) isPaused = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pause_game_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pause game",
                                tint = TextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hud.shieldActive) PowerBadge("SHIELD", ChandraCyan)
                if (hud.magnetTimeLeft > 0f) PowerBadge("MAGNET ${hud.magnetTimeLeft.toInt() + 1}s", SuryaGold)
                if (hud.boostTimeLeft > 0f) PowerBadge("AGNI ${hud.boostTimeLeft.toInt() + 1}s", SuryaAmber)
                if (hud.multiplierTimeLeft > 0f) PowerBadge("2X ${hud.multiplierTimeLeft.toInt() + 1}s", ChandraViolet)
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedVisibility(
                visible = hud.upcomingTurn != null && hud.upcomingTurnDistance < 30f && !hud.isGameOver,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                val turnLabel = when (hud.upcomingTurn) {
                    TurnKind.LEFT -> "◀ SWIPE LEFT TO TURN"
                    TurnKind.RIGHT -> "SWIPE RIGHT TO TURN ▶"
                    TurnKind.T_FORK -> "◀ SWIPE LEFT OR RIGHT ▶"
                    null -> ""
                }
                Surface(
                    color = SuryaAmber.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = turnLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = ObsidianNight,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = hud.bannerMessage != null && !hud.isGameOver,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp)
            ) {
                Surface(
                    color = ObsidianNight.copy(alpha = 0.80f),
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.border(1.dp, ChandraCyan.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
                ) {
                    Text(
                        text = hud.bannerMessage ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom-Left Chakra Surge Meter / Activation Button
        if (!hud.isGameOver && !isPaused) {
            val ready = hud.chakraCharge >= 1f
            Surface(
                onClick = { if (ready) inputQueue.offer { engine.activateChakraSurge() } },
                color = if (ready) SuryaGold else SanctumSurface.copy(alpha = 0.82f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .border(
                        1.5.dp,
                        if (ready) Color.White else ChandraCyan.copy(alpha = 0.45f),
                        MaterialTheme.shapes.medium
                    )
                    .testTag("chakra_surge_button")
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .width(148.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Chakra Surge",
                            tint = if (ready) ObsidianNight else SuryaGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (ready) "DOUBLE-TAP SURGE!" else "CHAKRA ${(hud.chakraCharge * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ready) ObsidianNight else TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { hud.chakraCharge.coerceIn(0f, 1f) },
                        color = if (ready) ObsidianNight else SuryaGold,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }

        // Pause Modal Overlay
        if (isPaused && !hud.isGameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = SanctumSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 400.dp)
                        .fillMaxWidth()
                        .border(1.dp, SuryaGold.copy(alpha = 0.4f), MaterialTheme.shapes.large)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.pause_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Distance: ${hud.distanceMeters}m  ·  Coins: ${hud.coinsCollected}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        Button(
                            onClick = { isPaused = false },
                            colors = ButtonDefaults.buttonColors(containerColor = SuryaGold, contentColor = ObsidianNight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("resume_run_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.resume_run), style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onExitToHub,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quit_run_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.quit_run), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Cinematic Game Over Summary Overlay
        if (hud.isGameOver) {
            val isNewHigh = hud.score > profile.highScore
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = SanctumSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, SuryaGold.copy(alpha = 0.55f), MaterialTheme.shapes.large)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_guardian_chase_1797067644965),
                                contentDescription = "Shadow Guardian chase",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, SanctumSurface)
                                        )
                                    )
                            )
                            if (isNewHigh) {
                                Surface(
                                    color = SuryaGold,
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = ObsidianNight, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("NEW HIGH SCORE!", style = MaterialTheme.typography.labelSmall, color = ObsidianNight)
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = hud.endedReason.ifEmpty { stringResource(R.string.game_over_title) },
                                style = MaterialTheme.typography.headlineMedium,
                                color = DangerCrimson,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                RunStatItem("SCORE", "${hud.score}", SuryaGold)
                                RunStatItem("DISTANCE", "${hud.distanceMeters}m", ChandraCyan)
                                RunStatItem("COINS", "+${hud.coinsCollected + hud.missionBonusCoins}", SuryaAmber)
                            }

                            if (hud.newlyCompletedMissions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    color = ObsidianNight.copy(alpha = 0.65f),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "MISSIONS COMPLETE (+${hud.missionBonusCoins} COINS)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChandraMint
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        hud.newlyCompletedMissions.forEach { title ->
                                            Text(
                                                text = "✓ $title",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = { runSeed += 1 },
                                colors = ButtonDefaults.buttonColors(containerColor = SuryaGold, contentColor = ObsidianNight),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("play_again_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.play_again), style = MaterialTheme.typography.labelLarge)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onExitToHub,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("back_to_temple_button")
                            ) {
                                Text(stringResource(R.string.back_to_temple), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerBadge(text: String, accent: Color) {
    Surface(
        color = ObsidianNight.copy(alpha = 0.78f),
        shape = RoundedCornerShape(50.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(50.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }
    }
}

@Composable
private fun RunStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}
