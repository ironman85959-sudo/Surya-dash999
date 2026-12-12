package com.example.game

import androidx.compose.runtime.Immutable
import com.example.audio.SuryaAudioHaptics
import com.example.model.MissionCatalog
import com.example.model.PowerUpType
import com.example.model.RunnerCatalog
import com.example.model.RunnerCharacter
import com.example.model.UserProfile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class ObstacleKind {
    LOW_BARRIER,
    HIGH_ARCH,
    BROKEN_GAP,
    SIDE_ROOT
}

enum class TurnKind {
    LEFT,
    RIGHT,
    T_FORK
}

data class TrackObstacle(
    val id: Long,
    var z: Float,
    val lanes: Set<Int>,
    val kind: ObstacleKind,
    var passed: Boolean = false,
    var hit: Boolean = false
)

data class TrackCoin(
    val id: Long,
    var z: Float,
    var laneX: Float,
    var y: Float,
    var collected: Boolean = false
)

data class TrackPowerUp(
    val id: Long,
    var z: Float,
    val lane: Int,
    val type: PowerUpType,
    var collected: Boolean = false
)

data class TrackTurn(
    val id: Long,
    var z: Float,
    val kind: TurnKind,
    var resolved: Boolean = false
)

data class TrackPortal(
    val id: Long,
    var z: Float,
    val targetChandra: Boolean,
    var triggered: Boolean = false
)

data class BurstParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val colorIndex: Int
)

@Immutable
data class GameHudSnapshot(
    val score: Long = 0L,
    val distanceMeters: Long = 0L,
    val coinsCollected: Long = 0L,
    val isChandraRealm: Boolean = false,
    val realmShifts: Long = 0L,
    val magnetTimeLeft: Float = 0f,
    val shieldActive: Boolean = false,
    val boostTimeLeft: Float = 0f,
    val multiplierTimeLeft: Float = 0f,
    val chakraCharge: Float = 0f,
    val beastProximity: Float = 0.15f,
    val upcomingTurn: TurnKind? = null,
    val upcomingTurnDistance: Float = 999f,
    val bannerMessage: String? = null,
    val isGameOver: Boolean = false,
    val endedReason: String = "",
    val jumpsPerformed: Int = 0,
    val slidesPerformed: Int = 0,
    val newlyCompletedMissions: List<String> = emptyList(),
    val missionBonusCoins: Long = 0L
)

class TempleRunEngine(
    private val profile: UserProfile,
    private val audio: SuryaAudioHaptics
) {
    val runner: RunnerCharacter = RunnerCatalog.byId(profile.selectedRunnerId)

    // World & player state (read directly by 60fps Canvas)
    var worldDistance: Float = 0f
    var speed: Float = BASE_SPEED
    var scoreFloat: Double = 0.0
    var coinsCollected: Long = 0L
    var realmShifts: Long = 0L

    var targetLane: Int = 0
    var visualLane: Float = 0f
    var playerY: Float = 0f
    var jumpVelocity: Float = 0f
    var slideTimer: Float = 0f
    var runPhase: Float = 0f

    var isChandraRealm: Boolean = false
    var realmBlend: Float = 0f // 0 = Surya Gold, 1 = Chandra Neon

    var turnCameraBank: Float = 0f
    var turnCameraYawDeg: Float = 0f
    var screenShake: Float = 0f
    var tiltLean: Float = 0f
    private var lastFootstepIndex: Int = 0

    var beastProximity: Float = 0.15f
    var shieldActive: Boolean = runner.startsWithShield
    var magnetTimer: Float = 0f
    var boostTimer: Float = 0f
    var multiplierTimer: Float = 0f
    var chakraCharge: Float = 0f

    var jumpsPerformed: Int = 0
    var slidesPerformed: Int = 0
    var isGameOver: Boolean = false
    var endedReason: String = ""

    var bannerMessage: String? = if (runner.startsWithShield) "VEER SHIELD READY!" else "SWIPE TO DODGE & TURN"
    var bannerTimer: Float = 2.6f

    val obstacles = mutableListOf<TrackObstacle>()
    val coins = mutableListOf<TrackCoin>()
    val powerUps = mutableListOf<TrackPowerUp>()
    val turns = mutableListOf<TrackTurn>()
    val portals = mutableListOf<TrackPortal>()
    val particles = mutableListOf<BurstParticle>()

    private var nextId = 1L
    private var nextPatternZ = 34f
    private var nextTurnDistance = 170f
    private var nextPortalDistance = 320f
    private var nextPortalTargetChandra = true
    private var lastTiltSteerTime = 0f
    private var elapsedTime = 0f

    init {
        // Seed initial coin line and first friendly obstacle so the run starts exciting
        spawnCoinTrail(zStart = 20f, count = 5, lane = 0, arc = false)
        while (nextPatternZ < HORIZON_Z) {
            spawnNextSegment()
        }
    }

    fun swipeLeft() {
        if (isGameOver) return
        val activeTurn = turns.firstOrNull { !it.resolved && it.z in -1.6f..11.5f }
        if (activeTurn != null) {
            if (activeTurn.kind == TurnKind.LEFT || activeTurn.kind == TurnKind.T_FORK) {
                executeTurn(activeTurn, isLeft = true)
            } else {
                triggerCrash("Turned the Wrong Way")
            }
            return
        }
        if (targetLane > -1) {
            targetLane -= 1
            audio.playSlide()
        }
    }

    fun swipeRight() {
        if (isGameOver) return
        val activeTurn = turns.firstOrNull { !it.resolved && it.z in -1.6f..11.5f }
        if (activeTurn != null) {
            if (activeTurn.kind == TurnKind.RIGHT || activeTurn.kind == TurnKind.T_FORK) {
                executeTurn(activeTurn, isLeft = false)
            } else {
                triggerCrash("Turned the Wrong Way")
            }
            return
        }
        if (targetLane < 1) {
            targetLane += 1
            audio.playSlide()
        }
    }

    fun swipeUp() {
        if (isGameOver) return
        if (playerY <= 0.02f) {
            slideTimer = 0f
            jumpVelocity = JUMP_VELOCITY * runner.jumpHangBonus
            jumpsPerformed += 1
            audio.playJump()
            spawnBurst(visualLane * 0.25f, 0.78f, count = 7, colorIndex = if (isChandraRealm) 1 else 0)
        }
    }

    fun swipeDown() {
        if (isGameOver) return
        if (playerY > 0.05f) {
            // Fast drop in mid-air
            jumpVelocity = min(jumpVelocity, -24f)
        }
        if (slideTimer <= 0.05f) {
            slidesPerformed += 1
            audio.playSlide()
        }
        slideTimer = 0.64f
    }

    fun activateChakraSurge(): Boolean {
        if (isGameOver || chakraCharge < 1f) return false
        chakraCharge = 0f
        shieldActive = true
        boostTimer = max(boostTimer, 2.5f)
        beastProximity = max(0.10f, beastProximity - 0.55f)
        showBanner("CHAKRA SURGE UNLEASHED!", 2.2f)
        audio.playPowerUp()
        spawnBurst(0f, 0.72f, count = 18, colorIndex = 2)
        return true
    }

    fun applyTiltInput(normalizedX: Float) {
        if (isGameOver || !profile.tiltEnabled) return
        tiltLean = normalizedX.coerceIn(-1f, 1f)
        if (elapsedTime - lastTiltSteerTime < 0.28f) return
        val desiredLane = when {
            normalizedX < -0.35f -> -1
            normalizedX > 0.35f -> 1
            abs(normalizedX) < 0.16f -> 0
            else -> targetLane
        }
        if (desiredLane != targetLane) {
            targetLane = desiredLane
            lastTiltSteerTime = elapsedTime
        }
    }

    fun update(rawDt: Float) {
        if (isGameOver) {
            updateParticles(rawDt)
            return
        }
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        elapsedTime += dt

        // Speed progression
        val baseRamp = (BASE_SPEED + (worldDistance / 110f) * 1.4f).coerceAtMost(MAX_SPEED)
        speed = if (boostTimer > 0f) baseRamp * 1.55f else baseRamp

        val dz = speed * dt
        worldDistance += dz * 0.9f

        // Score accumulates with distance + realm/power-up multipliers
        val realmMult = if (isChandraRealm) 1.5 else 1.0
        val powerMult = if (multiplierTimer > 0f) 2.0 else 1.0
        scoreFloat += dz * 1.65 * realmMult * powerMult

        // Smooth realm visual transition
        val targetBlend = if (isChandraRealm) 1f else 0f
        realmBlend += (targetBlend - realmBlend) * min(1f, dt * 3.5f)

        // Smooth lane spring & 90-degree camera turn sweep decay
        visualLane += (targetLane.toFloat() - visualLane) * min(1f, dt * 15f)
        turnCameraBank *= max(0f, 1f - dt * 6.5f)
        turnCameraYawDeg *= max(0f, 1f - dt * 7.2f)
        screenShake *= max(0f, 1f - dt * 8.0f)
        runPhase += dt * (speed * 0.48f)

        // Subtle stone footstep cadence when grounded
        if (playerY <= 0.02f && slideTimer <= 0f) {
            val stepIdx = (runPhase * 1.45f / Math.PI.toFloat()).toInt()
            if (stepIdx > lastFootstepIndex) {
                lastFootstepIndex = stepIdx
                audio.playFootstep()
            }
        }

        // Jump physics
        if (playerY > 0f || jumpVelocity != 0f) {
            val gravity = GRAVITY / runner.jumpHangBonus
            playerY += jumpVelocity * dt
            jumpVelocity -= gravity * dt
            if (playerY <= 0f) {
                playerY = 0f
                jumpVelocity = 0f
            }
        }

        // Slide & power-up timers
        if (slideTimer > 0f) slideTimer = max(0f, slideTimer - dt)
        if (magnetTimer > 0f) magnetTimer = max(0f, magnetTimer - dt)
        if (boostTimer > 0f) boostTimer = max(0f, boostTimer - dt)
        if (multiplierTimer > 0f) multiplierTimer = max(0f, multiplierTimer - dt)
        if (bannerTimer > 0f) {
            bannerTimer = max(0f, bannerTimer - dt)
            if (bannerTimer <= 0f) bannerMessage = null
        }

        // Guardian Beast naturally falls back slowly while running cleanly
        if (beastProximity > 0.15f) {
            beastProximity = max(0.15f, beastProximity - dt * 0.085f)
        }

        // Move world entities toward camera
        nextPatternZ -= dz
        for (o in obstacles) o.z -= dz
        for (c in coins) c.z -= dz
        for (p in powerUps) p.z -= dz
        for (t in turns) t.z -= dz
        for (pt in portals) pt.z -= dz

        // Magnet coin attraction
        if (magnetTimer > 0f) {
            for (c in coins) {
                if (!c.collected && c.z in 0.5f..28f) {
                    c.laneX += (visualLane - c.laneX) * min(1f, dt * 11f)
                    c.y += (playerY + 0.45f - c.y) * min(1f, dt * 9f)
                }
            }
        }

        // Check Portal Triggers
        for (pt in portals) {
            if (!pt.triggered && pt.z <= 2.2f) {
                pt.triggered = true
                isChandraRealm = pt.targetChandra
                realmShifts += 1L
                audio.playRealmShift()
                screenShake = 0.5f
                showBanner(
                    if (isChandraRealm) "CHANDRA SANCTUM · 2X ORBS!" else "SURYA RUINS · SOLAR RUSH!",
                    2.2f
                )
                spawnBurst(0f, 0.55f, count = 22, colorIndex = if (isChandraRealm) 1 else 0)
            }
        }

        // Check Turns
        for (t in turns) {
            if (!t.resolved) {
                if (boostTimer > 0f && t.z <= 3.5f) {
                    // Agni Boost auto-navigates sharp corners!
                    val chooseLeft = when (t.kind) {
                        TurnKind.LEFT -> true
                        TurnKind.RIGHT -> false
                        TurnKind.T_FORK -> Random.nextBoolean()
                    }
                    executeTurn(t, isLeft = chooseLeft)
                } else if (t.z < -1.6f) {
                    triggerCrash("Missed Temple Turn")
                    return
                }
            }
        }

        // Check Coins
        for (c in coins) {
            if (!c.collected && c.z in -1.0f..2.6f) {
                val dx = abs(c.laneX - visualLane)
                val dy = abs(c.y - (playerY + if (slideTimer > 0f) 0.2f else 0.55f))
                if (dx < 0.72f && dy < 1.05f) {
                    c.collected = true
                    val realmCoinVal = if (isChandraRealm) 2f else 1f
                    val multVal = if (multiplierTimer > 0f) 2f else 1f
                    val rawEarned = (realmCoinVal * multVal * runner.coinMultiplierBonus).toInt().coerceAtLeast(1)
                    coinsCollected += rawEarned.toLong()
                    scoreFloat += rawEarned * 12.0
                    chakraCharge = min(1f, chakraCharge + 0.038f * runner.chakraChargeMultiplier)
                    audio.playCoin()
                    spawnBurst(visualLane * 0.25f, 0.74f, count = 4, colorIndex = if (isChandraRealm) 1 else 0)
                }
            }
        }

        // Check Power-Ups
        for (p in powerUps) {
            if (!p.collected && p.z in -1.0f..2.8f) {
                if (abs(p.lane - visualLane) < 0.75f && playerY < 1.5f) {
                    p.collected = true
                    applyPowerUp(p.type)
                }
            }
        }

        // Check Obstacles
        for (o in obstacles) {
            if (!o.hit && o.z in -0.8f..2.2f) {
                val playerRoundedLane = when {
                    visualLane < -0.52f -> -1
                    visualLane > 0.52f -> 1
                    else -> 0
                }
                val laneOverlap = o.lanes.contains(playerRoundedLane) ||
                    o.lanes.any { abs(it - visualLane) < 0.48f }

                if (laneOverlap) {
                    val avoided = when (o.kind) {
                        ObstacleKind.LOW_BARRIER -> playerY > 0.42f
                        ObstacleKind.BROKEN_GAP -> playerY > 0.22f
                        ObstacleKind.HIGH_ARCH -> slideTimer > 0f
                        ObstacleKind.SIDE_ROOT -> playerY > 0.36f
                    }
                    if (!avoided) {
                        o.hit = true
                        if (boostTimer > 0f) {
                            // Smash straight through obstacle during Agni Boost!
                            screenShake = 0.6f
                            scoreFloat += 75.0
                            spawnBurst(visualLane * 0.25f, 0.75f, count = 12, colorIndex = 2)
                        } else if (shieldActive) {
                            shieldActive = false
                            screenShake = 0.8f
                            audio.playStumble()
                            showBanner("SURYA SHIELD SAVED YOU!", 1.8f)
                            spawnBurst(visualLane * 0.25f, 0.75f, count = 16, colorIndex = 1)
                        } else if (o.kind == ObstacleKind.SIDE_ROOT && beastProximity < 0.55f) {
                            // Minor stumble: Guardian surges behind you!
                            beastProximity = 0.96f
                            screenShake = 0.9f
                            audio.playStumble()
                            showBanner("STUMBLED! GUARDIAN CLOSE!", 1.9f)
                            spawnBurst(visualLane * 0.25f, 0.78f, count = 10, colorIndex = 2)
                        } else {
                            val reason = when (o.kind) {
                                ObstacleKind.BROKEN_GAP -> "Fell into Chasm"
                                ObstacleKind.HIGH_ARCH -> "Hit Spiked Arch"
                                ObstacleKind.LOW_BARRIER -> "Struck Fire Altar"
                                ObstacleKind.SIDE_ROOT -> "Caught by Guardian"
                            }
                            triggerCrash(reason)
                            return
                        }
                    }
                }
            }
        }

        // Prune passed items & spawn new ones ahead
        obstacles.removeAll { it.z < -6f }
        coins.removeAll { it.collected || it.z < -6f }
        powerUps.removeAll { it.collected || it.z < -6f }
        turns.removeAll { it.resolved && it.z < -6f }
        portals.removeAll { it.triggered && it.z < -6f }

        while (nextPatternZ < HORIZON_Z) {
            spawnNextSegment()
        }

        updateParticles(dt)
    }

    private fun executeTurn(turn: TrackTurn, isLeft: Boolean) {
        turn.resolved = true
        turnCameraBank = if (isLeft) -1f else 1f
        turnCameraYawDeg = if (isLeft) -78f else 78f
        targetLane = 0
        visualLane = 0f
        scoreFloat += 65.0
        audio.playTurn()
        // Clear any immediate obstacles near the corner so turns always feel crisp and fair
        obstacles.removeAll { it.z in -2f..22f }
        turns.removeAll { it.id == turn.id }
        spawnBurst(0f, 0.72f, count = 10, colorIndex = if (isChandraRealm) 1 else 0)
    }

    private fun applyPowerUp(type: PowerUpType) {
        audio.playPowerUp()
        when (type) {
            PowerUpType.MAGNET -> {
                magnetTimer = 6.5f + (profile.magnetLevel - 1) * 1.6f
                showBanner("GOLD MAGNET ACTIVE!", 1.7f)
            }
            PowerUpType.SHIELD -> {
                shieldActive = true
                showBanner("SURYA SHIELD EQUIPPED!", 1.7f)
            }
            PowerUpType.AGNI_BOOST -> {
                boostTimer = 3.2f + (profile.boostLevel - 1) * 0.75f
                beastProximity = max(0.12f, beastProximity - 0.35f)
                showBanner("AGNI HYPER BOOST!", 1.7f)
            }
            PowerUpType.MULTIPLIER_2X -> {
                multiplierTimer = 7.5f + (profile.multiplierLevel - 1) * 1.8f
                showBanner("2X RELIC MULTIPLIER!", 1.7f)
            }
        }
        spawnBurst(visualLane * 0.25f, 0.72f, count = 14, colorIndex = 0)
    }

    private fun triggerCrash(reason: String) {
        isGameOver = true
        endedReason = reason
        screenShake = 1.4f
        beastProximity = 1f
        audio.playCrash()
        spawnBurst(visualLane * 0.25f, 0.75f, count = 24, colorIndex = 2)
    }

    private fun showBanner(text: String, duration: Float) {
        bannerMessage = text
        bannerTimer = duration
    }

    private fun spawnNextSegment() {
        val z = nextPatternZ
        val absDist = worldDistance + z * 0.9f

        // Check if we should place a Realm Portal Gate
        if (absDist >= nextPortalDistance) {
            portals.add(TrackPortal(id = nextId++, z = z, targetChandra = nextPortalTargetChandra))
            nextPortalTargetChandra = !nextPortalTargetChandra
            nextPortalDistance += 320f
            spawnCoinTrail(zStart = z + 8f, count = 5, lane = 0, arc = false)
            nextPatternZ += 34f
            return
        }

        // Check if we should place a 90-degree Temple Turn
        if (absDist >= nextTurnDistance) {
            val turnKind = when (Random.nextInt(3)) {
                0 -> TurnKind.LEFT
                1 -> TurnKind.RIGHT
                else -> TurnKind.T_FORK
            }
            turns.add(TrackTurn(id = nextId++, z = z, kind = turnKind))
            nextTurnDistance += Random.nextInt(175, 245).toFloat()
            nextPatternZ += 36f
            return
        }

        // Spawn standard Temple Run obstacle + coin/powerup pattern
        val roll = Random.nextInt(100)
        when {
            roll < 24 -> {
                // Full or 2-lane low fire barrier -> Jump over!
                val full = Random.nextBoolean()
                val blocked = if (full) setOf(-1, 0, 1) else setOf(-1, 0).let { if (Random.nextBoolean()) it else setOf(0, 1) }
                obstacles.add(TrackObstacle(id = nextId++, z = z, lanes = blocked, kind = ObstacleKind.LOW_BARRIER))
                val coinLane = if (full) 0 else if (blocked.contains(-1)) 1 else -1
                spawnCoinTrail(zStart = z - 4f, count = 4, lane = coinLane, arc = full)
            }
            roll < 46 -> {
                // Overhead spiked arch -> Slide under!
                val lanes = if (Random.nextInt(3) == 0) setOf(-1, 0, 1) else setOf(Random.nextInt(-1, 2), 0).toSet()
                obstacles.add(TrackObstacle(id = nextId++, z = z, lanes = lanes, kind = ObstacleKind.HIGH_ARCH))
                spawnCoinTrail(zStart = z - 3f, count = 4, lane = 0, arc = false)
            }
            roll < 64 -> {
                // Broken bridge chasm -> Must jump across!
                obstacles.add(TrackObstacle(id = nextId++, z = z, lanes = setOf(-1, 0, 1), kind = ObstacleKind.BROKEN_GAP))
                spawnCoinTrail(zStart = z - 3.5f, count = 5, lane = Random.nextInt(-1, 2), arc = true)
            }
            roll < 86 -> {
                // Stumble root / pillar in 1 lane + coin line in safe lane
                val badLane = Random.nextInt(-1, 2)
                val safeLane = listOf(-1, 0, 1).filter { it != badLane }.random()
                obstacles.add(TrackObstacle(id = nextId++, z = z, lanes = setOf(badLane), kind = ObstacleKind.SIDE_ROOT))
                spawnCoinTrail(zStart = z - 2f, count = 5, lane = safeLane, arc = false)
            }
            else -> {
                // Pure coin wave + occasional power-up orb
                val startLane = Random.nextInt(-1, 2)
                spawnCoinTrail(zStart = z, count = 6, lane = startLane, arc = false)
                if (Random.nextInt(100) < 48) {
                    val pLane = Random.nextInt(-1, 2)
                    val pType = PowerUpType.entries[Random.nextInt(PowerUpType.entries.size)]
                    powerUps.add(TrackPowerUp(id = nextId++, z = z + 9f, lane = pLane, type = pType))
                }
            }
        }

        // Tighter spacing as speed grows, always leaving clean reaction window
        val spacing = (29f - (worldDistance / 450f) * 3.5f).coerceIn(21f, 30f)
        nextPatternZ += spacing
    }

    private fun spawnCoinTrail(zStart: Float, count: Int, lane: Int, arc: Boolean) {
        for (i in 0 until count) {
            val cz = zStart + i * 2.6f
            val cy = if (arc) {
                val norm = i.toFloat() / max(1, count - 1)
                sin(norm * Math.PI).toFloat() * 1.45f + 0.35f
            } else 0.35f
            coins.add(TrackCoin(id = nextId++, z = cz, laneX = lane.toFloat(), y = cy))
        }
    }

    private fun spawnBurst(normX: Float, normY: Float, count: Int, colorIndex: Int) {
        for (i in 0 until count) {
            val angle = Random.nextFloat() * (2f * Math.PI.toFloat())
            val mag = 0.25f + Random.nextFloat() * 0.55f
            particles.add(
                BurstParticle(
                    x = normX,
                    y = normY,
                    vx = kotlin.math.cos(angle) * mag,
                    vy = kotlin.math.sin(angle) * mag - 0.2f,
                    life = 0.45f,
                    maxLife = 0.45f,
                    colorIndex = colorIndex
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 0.8f * dt
            p.life -= dt
            if (p.life <= 0f) iter.remove()
        }
    }

    fun toHudSnapshot(): GameHudSnapshot {
        val dist = worldDistance.toLong()
        val sc = scoreFloat.toLong()
        val nearTurn = turns
            .filter { !it.resolved && it.z in 0f..36f }
            .minByOrNull { it.z }

        val completedNow = if (isGameOver) {
            MissionCatalog.all.filter { mission ->
                !profile.completedMissionIds.contains(mission.id) &&
                    mission.checkCompleted(dist, coinsCollected, sc, realmShifts, jumpsPerformed, slidesPerformed)
            }
        } else emptyList()

        return GameHudSnapshot(
            score = sc,
            distanceMeters = dist,
            coinsCollected = coinsCollected,
            isChandraRealm = isChandraRealm,
            realmShifts = realmShifts,
            magnetTimeLeft = magnetTimer,
            shieldActive = shieldActive,
            boostTimeLeft = boostTimer,
            multiplierTimeLeft = multiplierTimer,
            chakraCharge = chakraCharge,
            beastProximity = beastProximity,
            upcomingTurn = nearTurn?.kind,
            upcomingTurnDistance = nearTurn?.z ?: 999f,
            bannerMessage = bannerMessage,
            isGameOver = isGameOver,
            endedReason = endedReason,
            jumpsPerformed = jumpsPerformed,
            slidesPerformed = slidesPerformed,
            newlyCompletedMissions = completedNow.map { it.title },
            missionBonusCoins = completedNow.sumOf { it.rewardCoins }
        )
    }

    companion object {
        const val HORIZON_Z = 105f
        private const val BASE_SPEED = 24f
        private const val MAX_SPEED = 46f
        private const val JUMP_VELOCITY = 17.8f
        private const val GRAVITY = 44f
    }
}
