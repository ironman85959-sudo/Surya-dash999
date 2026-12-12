package com.example.game

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.R
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private data class AmbientEmber(
    var x: Float,
    var y: Float,
    var z: Float,
    var speedMult: Float,
    var size: Float,
    var phase: Float
)

class TempleRunGLRenderer(
    private val context: Context,
    val engine: TempleRunEngine,
    private val inputQueue: ConcurrentLinkedQueue<() -> Unit>,
    private val onHudUpdate: (GameHudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    var isPaused: Boolean = false

    private var litProgram = 0
    private var skyProgram = 0

    // Custom PBR-style textures for every world & character element
    private var suryaStoneTexId = 0
    private var chandraStoneTexId = 0
    private var pillarTexId = 0
    private var barkTexId = 0
    private var goldTexId = 0
    private var fireTexId = 0
    private var skinTexId = 0
    private var hairTexId = 0
    private var armorTexId = 0
    private var trousersTexId = 0
    private var scarfTexId = 0
    private var guardianTexId = 0

    // Lit shader handles
    private var aPos = 0
    private var aNorm = 0
    private var aUv = 0
    private var uMvp = 0
    private var uModel = 0
    private var uTexSurya = 0
    private var uTexChandra = 0
    private var uTexPrimary = 0
    private var uRealmBlend = 0
    private var uTexMode = 0
    private var uBaseColor = 0
    private var uEmissive = 0
    private var uAlpha = 0
    private var uSpecStrength = 0
    private var uShininess = 0
    private var uBumpStrength = 0
    private var uRimStrength = 0
    private var uRimColor = 0
    private var uGlowMask = 0
    private var uSkinWrap = 0
    private var uCameraPos = 0
    private var uTorchPos = 0
    private var uTorchColor = 0
    private var uSunDir = 0
    private var uSunColor = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uUvOffset = 0
    private var uUvScale = 0

    // Sky shader handles
    private var sPos = 0
    private var sUv = 0
    private var sRealmBlend = 0
    private var sTime = 0
    private var sSunCenter = 0

    // Environment & Prop Meshes
    private lateinit var boxMesh: MeshBuffer
    private lateinit var tileMesh: MeshBuffer
    private lateinit var cylinderMesh: MeshBuffer
    private lateinit var coneMesh: MeshBuffer
    private lateinit var sphereMesh: MeshBuffer
    private lateinit var quadMesh: MeshBuffer
    private lateinit var templePillarMesh: MeshBuffer
    private lateinit var twistedRootMesh: MeshBuffer
    private lateinit var medallionCoinMesh: MeshBuffer
    private lateinit var flameMesh: MeshBuffer

    // Anatomical Human Runner Meshes
    private lateinit var humanTorsoMesh: MeshBuffer
    private lateinit var humanPelvisMesh: MeshBuffer
    private lateinit var humanHeadMesh: MeshBuffer
    private lateinit var humanHairMesh: MeshBuffer
    private lateinit var upperArmMesh: MeshBuffer
    private lateinit var forearmMesh: MeshBuffer
    private lateinit var handFistMesh: MeshBuffer
    private lateinit var thighMesh: MeshBuffer
    private lateinit var calfMesh: MeshBuffer
    private lateinit var bootMesh: MeshBuffer
    private lateinit var scarfSegMesh: MeshBuffer
    private lateinit var backpackMesh: MeshBuffer

    // Guardian Demon Beast Meshes
    private lateinit var beastTorsoMesh: MeshBuffer
    private lateinit var beastHeadMesh: MeshBuffer
    private lateinit var curvedHornMesh: MeshBuffer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Reusable scratch matrices for skeletal joint hierarchy
    private val rootMat = FloatArray(16)
    private val spineMat = FloatArray(16)
    private val headMat = FloatArray(16)
    private val upperLimbMat = FloatArray(16)
    private val lowerLimbMat = FloatArray(16)
    private val endLimbMat = FloatArray(16)
    private val scarfMat = FloatArray(16)
    private val tempMat = FloatArray(16)

    private var aspectRatio = 0.56f
    private var lastFrameNanos = 0L
    private var animTime = 0f

    private val embers = List(46) {
        AmbientEmber(
            x = (Random.nextFloat() - 0.5f) * 14f,
            y = 0.3f + Random.nextFloat() * 6.5f,
            z = -Random.nextFloat() * 75f,
            speedMult = 0.7f + Random.nextFloat() * 0.75f,
            size = 0.05f + Random.nextFloat() * 0.09f,
            phase = Random.nextFloat() * 6.28f
        )
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        litProgram = GLUtilsHelper.compileProgram(LIT_VERTEX_SHADER, LIT_FRAGMENT_SHADER)
        skyProgram = GLUtilsHelper.compileProgram(SKY_VERTEX_SHADER, SKY_FRAGMENT_SHADER)

        aPos = GLES20.glGetAttribLocation(litProgram, "aPosition")
        aNorm = GLES20.glGetAttribLocation(litProgram, "aNormal")
        aUv = GLES20.glGetAttribLocation(litProgram, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(litProgram, "uMVPMatrix")
        uModel = GLES20.glGetUniformLocation(litProgram, "uModelMatrix")
        uTexSurya = GLES20.glGetUniformLocation(litProgram, "uTexSurya")
        uTexChandra = GLES20.glGetUniformLocation(litProgram, "uTexChandra")
        uTexPrimary = GLES20.glGetUniformLocation(litProgram, "uTexPrimary")
        uRealmBlend = GLES20.glGetUniformLocation(litProgram, "uRealmBlend")
        uTexMode = GLES20.glGetUniformLocation(litProgram, "uTexMode")
        uBaseColor = GLES20.glGetUniformLocation(litProgram, "uBaseColor")
        uEmissive = GLES20.glGetUniformLocation(litProgram, "uEmissive")
        uAlpha = GLES20.glGetUniformLocation(litProgram, "uAlpha")
        uSpecStrength = GLES20.glGetUniformLocation(litProgram, "uSpecStrength")
        uShininess = GLES20.glGetUniformLocation(litProgram, "uShininess")
        uBumpStrength = GLES20.glGetUniformLocation(litProgram, "uBumpStrength")
        uRimStrength = GLES20.glGetUniformLocation(litProgram, "uRimStrength")
        uRimColor = GLES20.glGetUniformLocation(litProgram, "uRimColor")
        uGlowMask = GLES20.glGetUniformLocation(litProgram, "uGlowMask")
        uSkinWrap = GLES20.glGetUniformLocation(litProgram, "uSkinWrap")
        uCameraPos = GLES20.glGetUniformLocation(litProgram, "uCameraPos")
        uTorchPos = GLES20.glGetUniformLocation(litProgram, "uTorchPos")
        uTorchColor = GLES20.glGetUniformLocation(litProgram, "uTorchColor")
        uSunDir = GLES20.glGetUniformLocation(litProgram, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(litProgram, "uSunColor")
        uFogColor = GLES20.glGetUniformLocation(litProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(litProgram, "uFogDensity")
        uUvOffset = GLES20.glGetUniformLocation(litProgram, "uUvOffset")
        uUvScale = GLES20.glGetUniformLocation(litProgram, "uUvScale")

        sPos = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        sUv = GLES20.glGetAttribLocation(skyProgram, "aTexCoord")
        sRealmBlend = GLES20.glGetUniformLocation(skyProgram, "uRealmBlend")
        sTime = GLES20.glGetUniformLocation(skyProgram, "uTime")
        sSunCenter = GLES20.glGetUniformLocation(skyProgram, "uSunCenter")

        // Base & Organic World Meshes
        boxMesh = MeshFactory.createBox(1f, 1f)
        tileMesh = MeshFactory.createBox(1.8f, 1.8f)
        cylinderMesh = MeshFactory.createCylinder(18)
        coneMesh = MeshFactory.createCone(12)
        sphereMesh = MeshFactory.createSphere(12, 16)
        quadMesh = MeshFactory.createQuad()
        templePillarMesh = CharacterMeshes.createTemplePillarMesh()
        twistedRootMesh = CharacterMeshes.createTwistedRootMesh()
        medallionCoinMesh = CharacterMeshes.createMedallionCoinMesh()
        flameMesh = CharacterMeshes.createFlameMesh()

        // High-Poly Anatomical Human Meshes
        humanTorsoMesh = CharacterMeshes.createHumanTorsoMesh()
        humanPelvisMesh = CharacterMeshes.createHumanPelvisMesh()
        humanHeadMesh = CharacterMeshes.createHumanHeadMesh()
        humanHairMesh = CharacterMeshes.createHumanHairMesh()
        upperArmMesh = CharacterMeshes.createLimbMesh(length = 0.30f, topR = 0.068f, midR = 0.062f, botR = 0.048f, midPos = 0.42f)
        forearmMesh = CharacterMeshes.createLimbMesh(length = 0.27f, topR = 0.049f, midR = 0.045f, botR = 0.036f, midPos = 0.35f)
        handFistMesh = CharacterMeshes.createHandFistMesh()
        thighMesh = CharacterMeshes.createLimbMesh(length = 0.43f, topR = 0.095f, midR = 0.086f, botR = 0.065f, midPos = 0.42f)
        calfMesh = CharacterMeshes.createLimbMesh(length = 0.41f, topR = 0.064f, midR = 0.068f, botR = 0.046f, midPos = 0.36f)
        bootMesh = CharacterMeshes.createExplorerBootMesh()
        scarfSegMesh = CharacterMeshes.createScarfSegmentMesh()
        backpackMesh = CharacterMeshes.createBackpackMesh()

        // Guardian Demon Beast Meshes
        beastTorsoMesh = CharacterMeshes.createBeastTorsoMesh()
        beastHeadMesh = CharacterMeshes.createBeastHeadMesh()
        curvedHornMesh = CharacterMeshes.createCurvedHornMesh()

        // Load Custom Textures
        suryaStoneTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_surya_stone_1797067658563)
        chandraStoneTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_chandra_stone_1797067641810)
        pillarTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_temple_pillar_1797069310442)
        barkTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_jungle_bark_1797069296920)
        goldTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_relic_gold_1797069310912)
        fireTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_sacred_fire_1797069325528)
        skinTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_human_skin_1797069294355)
        hairTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_hero_hair_1797069311633)
        armorTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_hero_armor_1797069293515)
        trousersTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_explorer_trousers_1797069326172)
        scarfTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_hero_scarf_1797069311297)
        guardianTexId = GLUtilsHelper.loadTextureFromDrawable(context, R.drawable.tex_guardian_obsidian_1797069295191)

        lastFrameNanos = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / max(1, height).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        while (true) {
            val action = inputQueue.poll() ?: break
            action.invoke()
        }

        if (!isPaused) {
            engine.update(dt)
            animTime += dt
            updateEmbers(dt)
            onHudUpdate(engine.toHudSnapshot())
        }

        val blend = engine.realmBlend
        val fogR = lerp(0.56f, 0.06f, blend)
        val fogG = lerp(0.30f, 0.05f, blend)
        val fogB = lerp(0.18f, 0.19f, blend)

        GLES20.glClearColor(fogR, fogG, fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Atmospheric Sky Dome
        drawSkyBackdrop(blend)

        // 2. 3D Perspective Camera with 90° Turn Sweep, Head Bob, Slide Drop & Agni FOV Surge
        val fov = if (engine.boostTimer > 0f) 68f else 57f
        Matrix.perspectiveM(projMatrix, 0, fov, aspectRatio, 0.25f, 165f)

        val playerX = engine.visualLane * LANE_SPACING
        val playerWorldY = engine.playerY * 1.95f
        val headBob = if (engine.playerY <= 0.02f && engine.slideTimer <= 0f) sin(engine.runPhase * 2.1f) * 0.06f else 0f
        val shakeX = if (engine.screenShake > 0.01f) sin(animTime * 48f) * engine.screenShake * 0.25f else 0f
        val shakeY = if (engine.screenShake > 0.01f) cos(animTime * 53f) * engine.screenShake * 0.18f else 0f

        val camX = playerX * 0.72f + shakeX
        val camY = 3.25f + playerWorldY * 0.45f - (if (engine.slideTimer > 0f) 0.78f else 0f) + headBob + shakeY
        val camZ = 4.65f

        val yawRad = Math.toRadians(engine.turnCameraYawDeg.toDouble())
        val lookDist = 18f
        val lookX = camX * 0.45f + sin(yawRad).toFloat() * lookDist
        val lookY = 1.48f + playerWorldY * 0.38f
        val lookZ = -cos(yawRad).toFloat() * lookDist

        val rollDeg = engine.turnCameraBank * 8f + engine.tiltLean * 4f - engine.visualLane * 2.2f
        val rollRad = Math.toRadians(rollDeg.toDouble())
        val upX = sin(rollRad).toFloat()
        val upY = cos(rollRad).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, upX, upY, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Global Lighting & Stone Texture Slots
        GLES20.glUseProgram(litProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, suryaStoneTexId)
        GLES20.glUniform1i(uTexSurya, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, chandraStoneTexId)
        GLES20.glUniform1i(uTexChandra, 1)

        GLES20.glUniform1f(uRealmBlend, blend)
        GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(uFogDensity, lerp(0.0110f, 0.0130f, blend))

        val flicker = 0.90f + 0.10f * sin(animTime * 15f) + 0.06f * cos(animTime * 27f)
        GLES20.glUniform3f(uTorchPos, playerX, 2.2f + playerWorldY, -1.8f)
        GLES20.glUniform3f(
            uTorchColor,
            lerp(1.45f, 0.30f, blend) * flicker,
            lerp(0.82f, 1.15f, blend) * flicker,
            lerp(0.32f, 1.48f, blend) * flicker
        )
        GLES20.glUniform3f(uSunDir, 0.42f, 0.84f, 0.34f)
        GLES20.glUniform3f(
            uSunColor,
            lerp(1.22f, 0.48f, blend),
            lerp(0.95f, 0.68f, blend),
            lerp(0.72f, 1.12f, blend)
        )

        // 3. Distant Canyon Cliffs & Giant Temple Silhouettes
        drawDistantCanyonRuins()

        // 4. 3D Stone Bridge Corridor + Carved Pillars + Flames
        drawBridgeCorridor(blend)

        // 5. 3D Corner Turn Junctions & Side Bridges
        for (turn in engine.turns) {
            if (turn.z in -4f..108f) draw3DTurnJunction(turn, blend)
        }

        // 6. 3D Realm Portals
        for (portal in engine.portals) {
            if (portal.z in -4f..108f) draw3DPortal(portal)
        }

        // 7. 3D Obstacles (Gnarled Roots, Molten Barriers, Carved Arches)
        for (obs in engine.obstacles) {
            if (obs.z in -4f..108f) draw3DObstacle(obs, blend)
        }

        // 8. 3D Hammered Gold Medallion Coins & Sacred Power-Up Orbs
        for (coin in engine.coins) {
            if (!coin.collected && coin.z in -3f..106f) draw3DCoin(coin, blend)
        }
        for (p in engine.powerUps) {
            if (!p.collected && p.z in -3f..106f) draw3DPowerUp(p)
        }

        // 9. Articulated High-Poly Anatomical 3D Human Runner
        draw3DHumanRunner(playerX, playerWorldY, blend)

        // 10. Articulated Horned Obsidian Guardian Beast
        if (engine.beastProximity > 0.32f) {
            draw3DGuardianBeast(playerX)
        }

        // 11. Floating Fire Embers / Spirit Motes
        draw3DEmbers(blend)
    }

    private fun drawSkyBackdrop(blend: Float) {
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProgram)
        GLES20.glUniform1f(sRealmBlend, blend)
        GLES20.glUniform1f(sTime, animTime)
        val sunX = 0.5f - engine.visualLane * 0.03f
        GLES20.glUniform2f(sSunCenter, sunX, 0.28f)
        quadMesh.draw(sPos, -1, sUv)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
    }

    private fun drawDistantCanyonRuins() {
        val spacing = 22f
        val scroll = engine.worldDistance % spacing
        var zDist = -scroll
        while (zDist < 115f) {
            val z = -zDist
            val seed = ((zDist + engine.worldDistance) / spacing).toInt()
            val cliffH = 18f + (abs(sin(seed * 1.7f)) * 16f)
            drawRealmStoneBox(
                x = -16.5f - abs(cos(seed * 2.1f)) * 5f, y = -8f + cliffH * 0.35f, z = z,
                sx = 12f, sy = cliffH, sz = 14f,
                uvScale = 3f, r = 0.56f, g = 0.50f, b = 0.46f, spec = 0.1f, shininess = 8f, bump = 0.4f
            )
            drawRealmStoneBox(
                x = 16.5f + abs(sin(seed * 2.3f)) * 5f, y = -8f + cliffH * 0.35f, z = z,
                sx = 12f, sy = cliffH, sz = 14f,
                uvScale = 3f, r = 0.56f, g = 0.50f, b = 0.46f, spec = 0.1f, shininess = 8f, bump = 0.4f
            )
            zDist += spacing
        }
    }

    private fun drawBridgeCorridor(blend: Float) {
        val segLen = 4.0f
        val offset = engine.worldDistance % segLen
        val gaps = engine.obstacles.filter { it.kind == ObstacleKind.BROKEN_GAP }

        var zDist = -6f - offset
        while (zDist < 112f) {
            val centerZDist = zDist + segLen * 0.5f
            val isGap = gaps.any { abs(it.z - centerZDist) < 2.25f }
            val worldZ = -centerZDist

            if (!isGap) {
                val uvScroll = ((zDist + engine.worldDistance) / segLen) * 0.5f
                drawRealmStoneBox(
                    x = 0f, y = -0.65f, z = worldZ,
                    sx = BRIDGE_WIDTH, sy = 1.3f, sz = segLen + 0.04f,
                    uvScale = 1.6f, uvOffsetY = uvScroll,
                    r = 1f, g = 1f, b = 1f, spec = 0.34f, shininess = 22f, bump = 0.65f
                )

                // Raised carved stone side curbs using temple pillar carving texture
                drawSingleTexMesh(
                    mesh = boxMesh, texId = pillarTexId,
                    x = -BRIDGE_WIDTH * 0.5f - 0.25f, y = 0.18f, z = worldZ,
                    sx = 0.52f, sy = 0.58f, sz = segLen + 0.04f,
                    uvScale = 1.1f, uvOffsetY = uvScroll * 0.5f,
                    r = lerp(1.0f, 0.72f, blend), g = lerp(0.95f, 0.80f, blend), b = lerp(0.88f, 1.0f, blend),
                    spec = 0.32f, shininess = 22f, bump = 0.7f
                )
                drawSingleTexMesh(
                    mesh = boxMesh, texId = pillarTexId,
                    x = BRIDGE_WIDTH * 0.5f + 0.25f, y = 0.18f, z = worldZ,
                    sx = 0.52f, sy = 0.58f, sz = segLen + 0.04f,
                    uvScale = 1.1f, uvOffsetY = uvScroll * 0.5f,
                    r = lerp(1.0f, 0.72f, blend), g = lerp(0.95f, 0.80f, blend), b = lerp(0.88f, 1.0f, blend),
                    spec = 0.32f, shininess = 22f, bump = 0.7f
                )

                // Engraved gold/cyan lane guide inlay strips
                drawSingleTexMesh(
                    mesh = boxMesh, texId = goldTexId,
                    x = -LANE_SPACING * 0.5f, y = 0.015f, z = worldZ,
                    sx = 0.08f, sy = 0.02f, sz = segLen * 0.72f,
                    r = lerp(1.0f, 0.15f, blend), g = lerp(0.88f, 0.92f, blend), b = lerp(0.45f, 1.0f, blend),
                    emissive = 0.25f, alpha = 0.68f, spec = 0.9f, shininess = 45f
                )
                drawSingleTexMesh(
                    mesh = boxMesh, texId = goldTexId,
                    x = LANE_SPACING * 0.5f, y = 0.015f, z = worldZ,
                    sx = 0.08f, sy = 0.02f, sz = segLen * 0.72f,
                    r = lerp(1.0f, 0.15f, blend), g = lerp(0.88f, 0.92f, blend), b = lerp(0.45f, 1.0f, blend),
                    emissive = 0.25f, alpha = 0.68f, spec = 0.9f, shininess = 45f
                )
            } else {
                // Crumbling stone beam edges on chasm sides
                drawSingleTexMesh(
                    mesh = boxMesh, texId = pillarTexId,
                    x = -BRIDGE_WIDTH * 0.5f - 0.25f, y = -1.4f, z = worldZ,
                    sx = 0.45f, sy = 2.6f, sz = segLen,
                    uvScale = 1.2f, r = 0.72f, g = 0.68f, b = 0.64f, bump = 0.65f
                )
                drawSingleTexMesh(
                    mesh = boxMesh, texId = pillarTexId,
                    x = BRIDGE_WIDTH * 0.5f + 0.25f, y = -1.4f, z = worldZ,
                    sx = 0.45f, sy = 2.6f, sz = segLen,
                    uvScale = 1.2f, r = 0.72f, g = 0.68f, b = 0.64f, bump = 0.65f
                )
            }

            // Sculpted Lotus-Carved Temple Pillars + Torch Braziers every 12m
            val segIndex = Math.round((centerZDist + engine.worldDistance) / segLen)
            if (segIndex % 3 == 0 && !isGap) {
                for (side in listOf(-1f, 1f)) {
                    val px = side * (BRIDGE_WIDTH * 0.5f + 0.62f)
                    drawSingleTexMesh(
                        mesh = templePillarMesh, texId = pillarTexId,
                        x = px, y = 0.0f, z = worldZ,
                        sx = 1f, sy = 1f, sz = 1f,
                        r = lerp(1.0f, 0.68f, blend), g = lerp(0.96f, 0.78f, blend), b = lerp(0.90f, 1.0f, blend),
                        spec = 0.30f, shininess = 24f, bump = 0.85f
                    )
                    // Gold brazier bowl on pillar crown
                    drawSingleTexMesh(
                        mesh = cylinderMesh, texId = goldTexId,
                        x = px, y = 5.45f, z = worldZ,
                        sx = 0.86f, sy = 0.22f, sz = 0.86f,
                        spec = 0.9f, shininess = 48f, bump = 0.4f
                    )
                    // Textured Flame / Chandra Crystal on top
                    val flamePulse = 0.9f + 0.22f * sin(animTime * 14f + segIndex)
                    drawSingleTexMesh(
                        mesh = flameMesh, texId = fireTexId,
                        x = px, y = 5.52f, z = worldZ,
                        sx = 1.1f * flamePulse, sy = 1.1f * flamePulse, sz = 1.1f * flamePulse,
                        rotY = animTime * 90f,
                        uvOffsetY = -animTime * 1.4f,
                        r = lerp(1.1f, 0.25f, blend),
                        g = lerp(0.95f, 0.98f, blend),
                        b = lerp(0.75f, 1.25f, blend),
                        emissive = 1.05f, glowMask = 1.6f
                    )
                }
            }

            zDist += segLen
        }
    }

    private fun draw3DTurnJunction(turn: TrackTurn, blend: Float) {
        val z = -turn.z
        val extendLeft = turn.kind == TurnKind.LEFT || turn.kind == TurnKind.T_FORK
        val extendRight = turn.kind == TurnKind.RIGHT || turn.kind == TurnKind.T_FORK
        if (extendLeft) {
            drawRealmStoneBox(
                x = -11f, y = -0.65f, z = z,
                sx = 18f, sy = 1.3f, sz = BRIDGE_WIDTH + 0.8f,
                uvScale = 3f, r = 1f, g = 0.96f, b = 0.92f, bump = 0.6f
            )
        }
        if (extendRight) {
            drawRealmStoneBox(
                x = 11f, y = -0.65f, z = z,
                sx = 18f, sy = 1.3f, sz = BRIDGE_WIDTH + 0.8f,
                uvScale = 3f, r = 1f, g = 0.96f, b = 0.92f, bump = 0.6f
            )
        }
        // Carved Sandstone Temple Wall Gate blocking straight path
        val wallX = when (turn.kind) {
            TurnKind.LEFT -> 4.2f
            TurnKind.RIGHT -> -4.2f
            TurnKind.T_FORK -> 0f
        }
        drawSingleTexMesh(
            mesh = boxMesh, texId = pillarTexId,
            x = wallX, y = 2.8f, z = z - 4.3f,
            sx = 14f, sy = 6.5f, sz = 1.2f,
            uvScale = 2.6f, r = lerp(1f, 0.72f, blend), g = lerp(0.95f, 0.80f, blend), b = lerp(0.90f, 1f, blend),
            spec = 0.25f, bump = 0.8f
        )

        val pulse = 0.68f + 0.32f * sin(animTime * 8f)
        val gr = lerp(1f, 0.25f, blend)
        val gg = lerp(0.85f, 0.98f, blend)
        val gb = lerp(0.25f, 0.90f, blend)
        if (extendLeft) {
            drawSingleTexMesh(coneMesh, goldTexId, x = -2.2f, y = 0.2f, z = z, sx = 0.85f, sy = 1.4f, sz = 0.85f, rotZ = 90f, r = gr, g = gg, b = gb, emissive = 0.75f * pulse)
        }
        if (extendRight) {
            drawSingleTexMesh(coneMesh, goldTexId, x = 2.2f, y = 0.2f, z = z, sx = 0.85f, sy = 1.4f, sz = 0.85f, rotZ = -90f, r = gr, g = gg, b = gb, emissive = 0.75f * pulse)
        }
    }

    private fun draw3DPortal(portal: TrackPortal) {
        val z = -portal.z
        val pr = if (portal.targetChandra) 0.18f else 1.0f
        val pg = if (portal.targetChandra) 0.92f else 0.78f
        val pb = if (portal.targetChandra) 1.0f else 0.22f

        for (side in listOf(-1f, 1f)) {
            drawSingleTexMesh(
                mesh = templePillarMesh, texId = pillarTexId,
                x = side * (BRIDGE_WIDTH * 0.48f), y = 0f, z = z,
                sx = 1.1f, sy = 1.05f, sz = 1.1f,
                spec = 0.35f, bump = 0.85f
            )
        }
        drawSingleTexMesh(
            mesh = boxMesh, texId = goldTexId,
            x = 0f, y = 5.35f, z = z,
            sx = BRIDGE_WIDTH * 1.12f, sy = 0.65f, sz = 0.9f,
            r = pr, g = pg, b = pb, emissive = 0.85f, spec = 0.9f, shininess = 48f
        )
        drawSingleTexMesh(
            mesh = boxMesh, texId = fireTexId,
            x = 0f, y = 2.6f, z = z,
            sx = BRIDGE_WIDTH * 0.9f, sy = 4.9f, sz = 0.14f,
            uvOffsetY = -animTime * 0.85f,
            r = pr, g = pg, b = pb, emissive = 0.95f, alpha = 0.40f, glowMask = 1.5f
        )
    }

    private fun draw3DObstacle(obs: TrackObstacle, blend: Float) {
        val z = -obs.z
        when (obs.kind) {
            ObstacleKind.BROKEN_GAP -> {
                drawSingleTexMesh(
                    mesh = boxMesh, texId = fireTexId,
                    x = 0f, y = 0.04f, z = z + 2.15f,
                    sx = BRIDGE_WIDTH, sy = 0.08f, sz = 0.18f,
                    r = 1.1f, g = 0.35f, b = 0.2f, emissive = 0.85f, glowMask = 1.5f
                )
            }
            ObstacleKind.LOW_BARRIER -> {
                for (lane in obs.lanes) {
                    val lx = lane * LANE_SPACING
                    drawSingleTexMesh(
                        mesh = boxMesh, texId = pillarTexId,
                        x = lx, y = 0.52f, z = z,
                        sx = LANE_SPACING * 0.88f, sy = 1.04f, sz = 0.86f,
                        uvScale = 1.1f,
                        r = lerp(1.0f, 0.72f, blend), g = lerp(0.86f, 0.82f, blend), b = lerp(0.78f, 1.0f, blend),
                        spec = 0.35f, bump = 0.8f
                    )
                    // Blazing sacred fire crest textured with glowing embers!
                    val flameScale = 0.88f + 0.16f * sin(animTime * 16f + lane)
                    drawSingleTexMesh(
                        mesh = boxMesh, texId = fireTexId,
                        x = lx, y = 1.16f, z = z,
                        sx = LANE_SPACING * 0.84f, sy = 0.28f * flameScale, sz = 0.48f,
                        uvOffsetY = -animTime * 1.5f,
                        r = lerp(1.1f, 0.28f, blend), g = lerp(0.85f, 0.94f, blend), b = lerp(0.5f, 1.25f, blend),
                        emissive = 0.95f, glowMask = 1.8f
                    )
                }
            }
            ObstacleKind.HIGH_ARCH -> {
                val minL = obs.lanes.minOrNull() ?: 0
                val maxL = obs.lanes.maxOrNull() ?: 0
                val leftX = minL * LANE_SPACING - LANE_SPACING * 0.45f
                val rightX = maxL * LANE_SPACING + LANE_SPACING * 0.45f
                val centerX = (leftX + rightX) * 0.5f
                val spanW = max(1.6f, rightX - leftX)

                drawSingleTexMesh(boxMesh, pillarTexId, x = leftX, y = 1.85f, z = z, sx = 0.50f, sy = 3.7f, sz = 0.68f, uvScale = 1.5f, bump = 0.85f)
                drawSingleTexMesh(boxMesh, pillarTexId, x = rightX, y = 1.85f, z = z, sx = 0.50f, sy = 3.7f, sz = 0.68f, uvScale = 1.5f, bump = 0.85f)
                drawSingleTexMesh(boxMesh, pillarTexId, x = centerX, y = 2.65f, z = z, sx = spanW + 0.6f, sy = 1.45f, sz = 0.92f, uvScale = 2f, bump = 0.85f)

                val spikeCount = (spanW / 0.7f).toInt().coerceIn(2, 6)
                for (i in 0 until spikeCount) {
                    val sx = leftX + 0.35f + (i + 0.5f) * ((spanW - 0.7f) / spikeCount)
                    drawSingleTexMesh(
                        coneMesh, goldTexId, x = sx, y = 1.68f, z = z,
                        sx = 0.28f, sy = 0.5f, sz = 0.28f, rotZ = 180f,
                        r = lerp(1.0f, 0.65f, blend), g = lerp(0.45f, 0.45f, blend), b = lerp(0.25f, 1.0f, blend),
                        emissive = 0.55f, spec = 0.9f, shininess = 42f
                    )
                }
            }
            ObstacleKind.SIDE_ROOT -> {
                for (lane in obs.lanes) {
                    val lx = lane * LANE_SPACING
                    drawSingleTexMesh(
                        mesh = twistedRootMesh, texId = barkTexId,
                        x = lx, y = 0.36f, z = z,
                        sx = 1.05f, sy = 1.05f, sz = 1.05f,
                        rotZ = 84f, rotY = (lane * 25f),
                        r = lerp(1.0f, 0.62f, blend), g = lerp(0.98f, 0.88f, blend), b = lerp(0.92f, 0.98f, blend),
                        spec = 0.18f, shininess = 12f, bump = 0.95f
                    )
                }
            }
        }
    }

    private fun draw3DCoin(coin: TrackCoin, blend: Float) {
        val cx = coin.laneX * LANE_SPACING
        val cy = 0.50f + coin.y * 1.45f
        val cz = -coin.z
        val spin = (animTime * 210f + coin.id * 35f) % 360f
        drawSingleTexMesh(
            mesh = medallionCoinMesh, texId = goldTexId,
            x = cx, y = cy, z = cz,
            sx = 1.0f, sy = 1.0f, sz = 1.0f,
            rotY = spin,
            r = lerp(1.08f, 0.35f, blend),
            g = lerp(0.98f, 0.96f, blend),
            b = lerp(0.72f, 1.15f, blend),
            emissive = 0.28f, spec = 0.95f, shininess = 56f, bump = 0.55f,
            rimStrength = 0.45f, rimR = 1.0f, rimG = 0.85f, rimB = 0.35f
        )
    }

    private fun draw3DPowerUp(p: TrackPowerUp) {
        val px = p.lane * LANE_SPACING
        val py = 1.15f + sin(animTime * 4f + p.id) * 0.24f
        val pz = -p.z
        val c = p.type.accent
        drawSingleTexMesh(
            mesh = sphereMesh, texId = goldTexId,
            x = px, y = py, z = pz,
            sx = 0.78f, sy = 0.78f, sz = 0.78f,
            rotY = animTime * 110f,
            r = c.red, g = c.green, b = c.blue,
            emissive = 0.75f, spec = 0.95f, shininess = 48f,
            rimStrength = 0.85f, rimR = c.red, rimG = c.green, rimB = c.blue
        )
        // Orbiting sacred gold ring
        drawSingleTexMesh(
            mesh = cylinderMesh, texId = goldTexId,
            x = px, y = py, z = pz,
            sx = 1.18f, sy = 0.06f, sz = 1.18f,
            rotX = 58f, rotY = animTime * 170f,
            r = 1.0f, g = 0.9f, b = 0.45f,
            emissive = 0.45f, spec = 0.95f, shininess = 54f
        )
    }

    /**
     * Renders an articulated, anatomically sculpted 15-part human runner using hierarchical joint matrices
     * and custom textures for skin, hair, warrior tunic, cargo trousers, boots, and flowing zari silk scarf.
     */
    private fun draw3DHumanRunner(px: Float, py: Float, blend: Float) {
        val isSliding = engine.slideTimer > 0f
        val isAirborne = engine.playerY > 0.08f
        val phase = engine.runPhase * 1.45f
        val stride = sin(phase)
        val bounceY = if (!isSliding && !isAirborne) abs(cos(phase)) * 0.085f else 0f

        val runner = engine.runner
        val pc = runner.primaryColor
        val sc = runner.scarfColor
        val rimR = lerp(1.0f, 0.28f, blend)
        val rimG = lerp(0.75f, 0.90f, blend)
        val rimB = lerp(0.32f, 1.0f, blend)

        // Dynamic Ground Contact Shadow
        val shadowScale = (1f - engine.playerY * 0.22f).coerceIn(0.35f, 1f)
        drawSolidMesh(
            mesh = cylinderMesh,
            x = px, y = 0.02f, z = 0f,
            sx = 0.92f * shadowScale, sy = 0.02f, sz = 0.92f * shadowScale,
            r = 0.02f, g = 0.02f, b = 0.04f, alpha = 0.62f * shadowScale
        )

        // Root (Pelvis) transform
        val hipHeight = if (isSliding) 0.42f else 0.94f + bounceY
        val bankZ = (engine.tiltLean * 8f - (engine.visualLane - engine.targetLane) * 14f).coerceIn(-18f, 18f)
        val pelvisPitch = if (isSliding) -52f else 10f
        val pelvisYaw = if (isSliding) -18f else stride * 7f

        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, px, py + hipHeight, 0f)
        Matrix.rotateM(rootMat, 0, bankZ, 0f, 0f, 1f)
        Matrix.rotateM(rootMat, 0, pelvisYaw, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, pelvisPitch, 1f, 0f, 0f)

        // 1. Pelvis / Shorts Bridge (Explorer Trousers texture)
        drawMatrixMesh(
            humanPelvisMesh, rootMat, trousersTexId,
            r = 0.95f, g = 0.95f, b = 1.0f, spec = 0.18f, shininess = 12f, bump = 0.55f,
            rimStrength = 0.25f, rimR = rimR, rimG = rimG, rimB = rimB
        )

        // 2. Left & Right Articulated Legs (Hip -> Thigh -> Knee -> Calf -> Boot)
        val leftHipPitch: Float
        val leftKneePitch: Float
        val rightHipPitch: Float
        val rightKneePitch: Float
        if (isSliding) {
            leftHipPitch = 82f; leftKneePitch = -10f
            rightHipPitch = 42f; rightKneePitch = -85f
        } else if (isAirborne) {
            leftHipPitch = 46f; leftKneePitch = -78f
            rightHipPitch = -24f; rightKneePitch = -32f
        } else {
            leftHipPitch = stride * 48f + 6f
            leftKneePitch = -(max(0f, -cos(phase)) * 68f + 16f)
            rightHipPitch = -stride * 48f + 6f
            rightKneePitch = -(max(0f, cos(phase)) * 68f + 16f)
        }

        drawHumanLeg(rootMat, -0.105f, leftHipPitch, leftKneePitch, rimR, rimG, rimB)
        drawHumanLeg(rootMat, 0.105f, rightHipPitch, rightKneePitch, rimR, rimG, rimB)

        // 3. Spine / Torso (Warrior Explorer Tunic texture blended with character accent)
        val spinePitch = if (isSliding) -12f else 12f
        val spineYaw = if (isSliding) 12f else -stride * 13f
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.42f, 0f)
        Matrix.rotateM(tempMat, 0, spineYaw, 0f, 1f, 0f)
        Matrix.rotateM(tempMat, 0, spinePitch, 1f, 0f, 0f)
        Matrix.multiplyMM(spineMat, 0, rootMat, 0, tempMat, 0)

        val tunicR = lerp(0.95f, pc.red, 0.36f)
        val tunicG = lerp(0.90f, pc.green, 0.36f)
        val tunicB = lerp(0.90f, pc.blue, 0.36f)
        drawMatrixMesh(
            humanTorsoMesh, spineMat, armorTexId,
            r = tunicR, g = tunicG, b = tunicB, spec = 0.28f, shininess = 18f, bump = 0.72f,
            rimStrength = 0.35f, rimR = rimR, rimG = rimG, rimB = rimB
        )

        // Leather Expedition Backpack on upper back
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.06f, 0.21f)
        Matrix.multiplyMM(endLimbMat, 0, spineMat, 0, tempMat, 0)
        drawMatrixMesh(
            backpackMesh, endLimbMat, armorTexId,
            r = 0.76f, g = 0.62f, b = 0.50f, spec = 0.22f, shininess = 14f, bump = 0.75f,
            rimStrength = 0.25f, rimR = rimR, rimG = rimG, rimB = rimB
        )
        // Brass Relic Medallion Buckle on Backpack
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.08f, 0.32f)
        Matrix.scaleM(tempMat, 0, 0.26f, 0.26f, 0.26f)
        Matrix.multiplyMM(endLimbMat, 0, spineMat, 0, tempMat, 0)
        drawMatrixMesh(
            medallionCoinMesh, endLimbMat, goldTexId,
            r = 1f, g = 0.94f, b = 0.76f, spec = 0.9f, shininess = 48f
        )

        // 4. Neck, Sculpted Head, Swept Hair & Headband
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.54f, -0.01f)
        Matrix.rotateM(tempMat, 0, if (isSliding) 38f else -10f, 1f, 0f, 0f)
        Matrix.rotateM(tempMat, 0, (engine.turnCameraYawDeg * 0.35f).coerceIn(-25f, 25f), 0f, 1f, 0f)
        Matrix.multiplyMM(headMat, 0, spineMat, 0, tempMat, 0)

        drawMatrixMesh(
            humanHeadMesh, headMat, skinTexId,
            r = 1.0f, g = 0.96f, b = 0.92f, spec = 0.16f, shininess = 12f, bump = 0.25f,
            skinWrap = 0.45f, rimStrength = 0.32f, rimR = rimR, rimG = rimG, rimB = rimB
        )
        drawMatrixMesh(
            humanHairMesh, headMat, hairTexId,
            r = 0.85f, g = 0.82f, b = 0.80f, spec = 0.34f, shininess = 28f, bump = 0.55f,
            rimStrength = 0.38f, rimR = rimR, rimG = rimG, rimB = rimB
        )
        // Explorer Headband around forehead
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.155f, 0.005f)
        Matrix.scaleM(tempMat, 0, 0.268f, 0.048f, 0.305f)
        Matrix.multiplyMM(endLimbMat, 0, headMat, 0, tempMat, 0)
        drawMatrixMesh(
            cylinderMesh, endLimbMat, scarfTexId,
            r = lerp(0.95f, sc.red, 0.45f), g = lerp(0.90f, sc.green, 0.45f), b = lerp(0.85f, sc.blue, 0.45f),
            spec = 0.2f, bump = 0.4f
        )

        // 5. Multi-Segment Flowing Silk Scarf (Zari embroidered silk)
        val scarfR = lerp(1.0f, sc.red, 0.38f)
        val scarfG = lerp(0.95f, sc.green, 0.38f)
        val scarfB = lerp(0.88f, sc.blue, 0.38f)
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.34f, 0.12f)
        Matrix.multiplyMM(scarfMat, 0, spineMat, 0, tempMat, 0)

        for (seg in 0..2) {
            val waveX = sin(animTime * 15f - seg * 1.15f) * (12f + seg * 7f)
            val waveY = cos(animTime * 11f - seg * 1.0f) * (7f + seg * 5f)
            Matrix.setIdentityM(tempMat, 0)
            Matrix.rotateM(tempMat, 0, waveY, 0f, 1f, 0f)
            Matrix.rotateM(tempMat, 0, waveX - 8f, 1f, 0f, 0f)
            Matrix.multiplyMM(endLimbMat, 0, scarfMat, 0, tempMat, 0)

            drawMatrixMesh(
                scarfSegMesh, endLimbMat, scarfTexId,
                r = scarfR, g = scarfG, b = scarfB, spec = 0.25f, bump = 0.45f,
                emissive = 0.12f, rimStrength = 0.35f, rimR = rimR, rimG = rimG, rimB = rimB
            )
            Matrix.setIdentityM(tempMat, 0)
            Matrix.translateM(tempMat, 0, 0f, 0f, 0.31f)
            Matrix.multiplyMM(scarfMat, 0, endLimbMat, 0, tempMat, 0)
        }

        // 6. Left & Right Articulated Arms (Shoulder -> Upper Arm -> Elbow -> Bare Skin Forearm + Gold Bracer -> Fist)
        val leftShoulderPitch = if (isSliding) -45f else if (isAirborne) -68f else -stride * 46f
        val leftElbowPitch = if (isSliding) 35f else (58f + max(0f, -stride) * 34f)
        val rightShoulderPitch = if (isSliding) 25f else if (isAirborne) 38f else stride * 46f
        val rightElbowPitch = if (isSliding) 45f else (58f + max(0f, stride) * 34f)

        drawHumanArm(spineMat, -0.255f, leftShoulderPitch, leftElbowPitch, tunicR, tunicG, tunicB, rimR, rimG, rimB)
        drawHumanArm(spineMat, 0.255f, rightShoulderPitch, rightElbowPitch, tunicR, tunicG, tunicB, rimR, rimG, rimB)

        // 7. Translucent 3D Surya Shield Dome
        if (engine.shieldActive) {
            drawSolidMesh(
                mesh = sphereMesh, x = px, y = py + 1.15f, z = 0f,
                sx = 1.95f, sy = 2.25f, sz = 1.95f, rotY = animTime * 60f,
                r = 0.15f, g = 0.92f, b = 1.0f, emissive = 0.85f, alpha = 0.22f
            )
        }
        // 8. Blazing Agni Boost Aura
        if (engine.boostTimer > 0f) {
            drawSingleTexMesh(
                mesh = coneMesh, texId = fireTexId,
                x = px, y = py + 1.15f, z = 0.7f,
                sx = 1.45f, sy = 2.1f, sz = 1.45f, rotX = 90f,
                uvOffsetY = -animTime * 2f,
                r = 1.0f, g = 0.85f, b = 0.45f, emissive = 1.0f, alpha = 0.42f, glowMask = 1.8f
            )
        }
    }

    private fun drawHumanLeg(
        parentRoot: FloatArray,
        hipX: Float,
        hipPitch: Float,
        kneePitch: Float,
        rimR: Float,
        rimG: Float,
        rimB: Float
    ) {
        // Thigh
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, hipX, -0.04f, 0f)
        Matrix.rotateM(tempMat, 0, hipPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(upperLimbMat, 0, parentRoot, 0, tempMat, 0)
        drawMatrixMesh(
            thighMesh, upperLimbMat, trousersTexId,
            r = 0.95f, g = 0.95f, b = 1.0f, spec = 0.18f, shininess = 12f, bump = 0.55f,
            rimStrength = 0.25f, rimR = rimR, rimG = rimG, rimB = rimB
        )

        // Knee -> Calf
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, -0.41f, 0f)
        Matrix.rotateM(tempMat, 0, kneePitch, 1f, 0f, 0f)
        Matrix.multiplyMM(lowerLimbMat, 0, upperLimbMat, 0, tempMat, 0)
        drawMatrixMesh(
            calfMesh, lowerLimbMat, trousersTexId,
            r = 0.90f, g = 0.90f, b = 0.96f, spec = 0.18f, shininess = 12f, bump = 0.55f,
            rimStrength = 0.22f, rimR = rimR, rimG = rimG, rimB = rimB
        )

        // Ankle -> Explorer Leather Boot
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, -0.40f, 0f)
        Matrix.multiplyMM(endLimbMat, 0, lowerLimbMat, 0, tempMat, 0)
        drawMatrixMesh(
            bootMesh, endLimbMat, armorTexId,
            r = 0.55f, g = 0.42f, b = 0.35f, spec = 0.38f, shininess = 24f, bump = 0.7f,
            rimStrength = 0.25f, rimR = rimR, rimG = rimG, rimB = rimB
        )
    }

    private fun drawHumanArm(
        parentSpine: FloatArray,
        shoulderX: Float,
        shoulderPitch: Float,
        elbowPitch: Float,
        tunicR: Float,
        tunicG: Float,
        tunicB: Float,
        rimR: Float,
        rimG: Float,
        rimB: Float
    ) {
        val flareZ = if (shoulderX < 0) -10f else 10f
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, shoulderX, 0.22f, 0f)
        Matrix.rotateM(tempMat, 0, flareZ, 0f, 0f, 1f)
        Matrix.rotateM(tempMat, 0, shoulderPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(upperLimbMat, 0, parentSpine, 0, tempMat, 0)
        drawMatrixMesh(
            upperArmMesh, upperLimbMat, armorTexId,
            r = tunicR, g = tunicG, b = tunicB, spec = 0.26f, shininess = 16f, bump = 0.65f,
            rimStrength = 0.30f, rimR = rimR, rimG = rimG, rimB = rimB
        )

        // Elbow -> Bare Forearm (Realistic Skin)
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, -0.28f, 0f)
        Matrix.rotateM(tempMat, 0, elbowPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(lowerLimbMat, 0, upperLimbMat, 0, tempMat, 0)
        drawMatrixMesh(
            forearmMesh, lowerLimbMat, skinTexId,
            r = 1.0f, g = 0.96f, b = 0.92f, spec = 0.16f, shininess = 12f, bump = 0.22f,
            skinWrap = 0.45f, rimStrength = 0.28f, rimR = rimR, rimG = rimG, rimB = rimB
        )

        // Gold Wrist Bracer
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, -0.20f, 0f)
        Matrix.scaleM(tempMat, 0, 0.095f, 0.08f, 0.095f)
        Matrix.multiplyMM(endLimbMat, 0, lowerLimbMat, 0, tempMat, 0)
        drawMatrixMesh(
            cylinderMesh, endLimbMat, goldTexId,
            r = 1f, g = 0.92f, b = 0.72f, spec = 0.9f, shininess = 48f
        )

        // Wrist -> Sculpted Fist/Hand
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, -0.26f, 0f)
        Matrix.multiplyMM(endLimbMat, 0, lowerLimbMat, 0, tempMat, 0)
        drawMatrixMesh(
            handFistMesh, endLimbMat, skinTexId,
            r = 1.0f, g = 0.96f, b = 0.92f, spec = 0.15f, skinWrap = 0.45f
        )
    }

    /**
     * Renders the chasing Kala Bhairava Shadow Guardian Beast using sculpted obsidian-lava anatomy.
     */
    private fun draw3DGuardianBeast(playerX: Float) {
        val factor = ((engine.beastProximity - 0.32f) / 0.68f).coerceIn(0f, 1f)
        val bz = 3.6f - factor * 2.05f
        val bx = playerX * 0.82f
        val gallop = abs(sin(engine.runPhase * 1.5f)) * 0.24f
        val by = 1.48f + gallop
        val armSwing = sin(engine.runPhase * 1.5f) * 38f

        // Muscular Hunched Torso with Glowing Magma Veins
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, bx, by, bz)
        Matrix.rotateM(rootMat, 0, 22f, 1f, 0f, 0f)
        drawMatrixMesh(
            beastTorsoMesh, rootMat, guardianTexId,
            r = 1.0f, g = 1.0f, b = 1.0f, spec = 0.48f, shininess = 28f, bump = 0.9f,
            glowMask = 1.85f, rimStrength = 0.65f, rimR = 1.0f, rimG = 0.28f, rimB = 0.08f
        )

        // Sculpted Horned Demon Head + Swept Horns + Blazing Eyes
        Matrix.setIdentityM(tempMat, 0)
        Matrix.translateM(tempMat, 0, 0f, 0.88f, -0.18f)
        Matrix.rotateM(tempMat, 0, -14f, 1f, 0f, 0f)
        Matrix.multiplyMM(headMat, 0, rootMat, 0, tempMat, 0)
        drawMatrixMesh(
            beastHeadMesh, headMat, guardianTexId,
            r = 1.0f, g = 1.0f, b = 1.0f, spec = 0.5f, bump = 0.85f, glowMask = 1.7f
        )

        // Left & Right Swept Curved Horns
        for (side in listOf(-1f, 1f)) {
            Matrix.setIdentityM(tempMat, 0)
            Matrix.translateM(tempMat, 0, side * 0.28f, 0.30f, 0.0f)
            Matrix.rotateM(tempMat, 0, -side * 28f, 0f, 0f, 1f)
            Matrix.multiplyMM(endLimbMat, 0, headMat, 0, tempMat, 0)
            drawMatrixMesh(
                curvedHornMesh, endLimbMat, guardianTexId,
                r = 0.9f, g = 0.65f, b = 0.5f, spec = 0.6f, shininess = 36f, glowMask = 0.9f
            )
        }

        // Blazing Crimson Eyes
        drawSolidMesh(sphereMesh, bx - 0.16f, by + 0.96f, bz - 0.62f, 0.16f, 0.12f, 0.12f, r = 1f, g = 0.14f, b = 0.06f, emissive = 1.8f)
        drawSolidMesh(sphereMesh, bx + 0.16f, by + 0.96f, bz - 0.62f, 0.16f, 0.12f, 0.12f, r = 1f, g = 0.14f, b = 0.06f, emissive = 1.8f)

        // Reaching Clawed Beast Arms
        for (side in listOf(-1f, 1f)) {
            val swing = if (side < 0) armSwing else -armSwing
            Matrix.setIdentityM(tempMat, 0)
            Matrix.translateM(tempMat, 0, side * 0.82f, 0.35f, -0.15f)
            Matrix.rotateM(tempMat, 0, 58f + swing, 1f, 0f, 0f)
            Matrix.scaleM(tempMat, 0, 2.2f, 2.3f, 2.2f)
            Matrix.multiplyMM(upperLimbMat, 0, rootMat, 0, tempMat, 0)
            drawMatrixMesh(
                upperArmMesh, upperLimbMat, guardianTexId,
                r = 1.0f, g = 1.0f, b = 1.0f, spec = 0.45f, bump = 0.85f, glowMask = 1.6f
            )
            Matrix.setIdentityM(tempMat, 0)
            Matrix.translateM(tempMat, 0, 0f, -0.28f, 0f)
            Matrix.rotateM(tempMat, 0, 32f, 1f, 0f, 0f)
            Matrix.multiplyMM(lowerLimbMat, 0, upperLimbMat, 0, tempMat, 0)
            drawMatrixMesh(
                forearmMesh, lowerLimbMat, guardianTexId,
                r = 1.0f, g = 1.0f, b = 1.0f, spec = 0.45f, bump = 0.85f, glowMask = 1.6f
            )
        }
    }

    private fun updateEmbers(dt: Float) {
        for (e in embers) {
            e.z += engine.speed * e.speedMult * dt
            e.y += sin(animTime * 2f + e.phase) * 0.4f * dt
            if (e.z > 6f) {
                e.z = -75f - Random.nextFloat() * 15f
                e.x = (Random.nextFloat() - 0.5f) * 14f
                e.y = 0.3f + Random.nextFloat() * 6.5f
            }
        }
    }

    private fun draw3DEmbers(blend: Float) {
        val er = lerp(1.0f, 0.25f, blend)
        val eg = lerp(0.65f, 0.92f, blend)
        val eb = lerp(0.15f, 1.0f, blend)
        for (e in embers) {
            drawSolidMesh(sphereMesh, e.x, e.y, e.z, e.size, e.size, e.size, r = er, g = eg, b = eb, emissive = 1.25f, alpha = 0.85f)
        }
    }

    private fun drawRealmStoneBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        uvScale: Float = 1f, uvOffsetY: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        spec: Float = 0.25f, shininess: Float = 18f, bump: Float = 0.55f
    ) {
        GLES20.glUniform1f(uTexMode, 2f)
        GLES20.glUniform2f(uUvOffset, 0f, uvOffsetY)
        GLES20.glUniform2f(uUvScale, uvScale, uvScale)
        GLES20.glUniform1f(uBumpStrength, bump)
        GLES20.glUniform1f(uRimStrength, 0f)
        GLES20.glUniform1f(uGlowMask, 0f)
        GLES20.glUniform1f(uSkinWrap, 0f)
        drawMesh(tileMesh, x, y, z, sx, sy, sz, r = r, g = g, b = b, spec = spec, shininess = shininess)
    }

    private fun drawSingleTexMesh(
        mesh: MeshBuffer,
        texId: Int,
        x: Float, y: Float, z: Float,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
        rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f,
        uvScale: Float = 1f, uvOffsetY: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        emissive: Float = 0f, alpha: Float = 1f,
        spec: Float = 0.25f, shininess: Float = 20f,
        bump: Float = 0.45f, glowMask: Float = 0f,
        rimStrength: Float = 0f, rimR: Float = 1f, rimG: Float = 0.85f, rimB: Float = 0.5f
    ) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTexPrimary, 2)
        GLES20.glUniform1f(uTexMode, 1f)
        GLES20.glUniform2f(uUvOffset, 0f, uvOffsetY)
        GLES20.glUniform2f(uUvScale, uvScale, uvScale)
        GLES20.glUniform1f(uBumpStrength, bump)
        GLES20.glUniform1f(uGlowMask, glowMask)
        GLES20.glUniform1f(uSkinWrap, 0f)
        GLES20.glUniform1f(uRimStrength, rimStrength)
        GLES20.glUniform3f(uRimColor, rimR, rimG, rimB)
        drawMesh(mesh, x, y, z, sx, sy, sz, rotX, rotY, rotZ, r, g, b, emissive, alpha, spec, shininess)
    }

    private fun drawSolidMesh(
        mesh: MeshBuffer,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f, alpha: Float = 1f, spec: Float = 0.25f
    ) {
        GLES20.glUniform1f(uTexMode, 0f)
        GLES20.glUniform1f(uBumpStrength, 0f)
        GLES20.glUniform1f(uGlowMask, 0f)
        GLES20.glUniform1f(uRimStrength, 0f)
        GLES20.glUniform1f(uSkinWrap, 0f)
        drawMesh(mesh, x, y, z, sx, sy, sz, rotX, rotY, rotZ, r, g, b, emissive, alpha, spec, 20f)
    }

    private fun drawMatrixMesh(
        mesh: MeshBuffer,
        matrix: FloatArray,
        texId: Int,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        emissive: Float = 0f, alpha: Float = 1f,
        spec: Float = 0.25f, shininess: Float = 20f,
        bump: Float = 0.45f, glowMask: Float = 0f, skinWrap: Float = 0f,
        rimStrength: Float = 0f, rimR: Float = 1f, rimG: Float = 0.85f, rimB: Float = 0.5f
    ) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTexPrimary, 2)
        GLES20.glUniform1f(uTexMode, 1f)
        GLES20.glUniform2f(uUvOffset, 0f, 0f)
        GLES20.glUniform2f(uUvScale, 1f, 1f)
        GLES20.glUniform1f(uBumpStrength, bump)
        GLES20.glUniform1f(uGlowMask, glowMask)
        GLES20.glUniform1f(uSkinWrap, skinWrap)
        GLES20.glUniform1f(uRimStrength, rimStrength)
        GLES20.glUniform3f(uRimColor, rimR, rimG, rimB)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, matrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, matrix, 0)
        GLES20.glUniform3f(uBaseColor, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glUniform1f(uAlpha, alpha)
        GLES20.glUniform1f(uSpecStrength, spec)
        GLES20.glUniform1f(uShininess, shininess)
        mesh.draw(aPos, aNorm, aUv)
    }

    private fun drawMesh(
        mesh: MeshBuffer,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        emissive: Float = 0f, alpha: Float = 1f,
        spec: Float = 0.25f, shininess: Float = 20f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uBaseColor, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glUniform1f(uAlpha, alpha)
        GLES20.glUniform1f(uSpecStrength, spec)
        GLES20.glUniform1f(uShininess, shininess)
        mesh.draw(aPos, aNorm, aUv)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        private const val LANE_SPACING = 1.95f
        private const val BRIDGE_WIDTH = 6.2f

        private const val SKY_VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vUv;
            void main() {
                vUv = aTexCoord;
                gl_Position = vec4(aPosition.xy, 0.999, 1.0);
            }
        """

        private const val SKY_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform float uRealmBlend;
            uniform float uTime;
            uniform vec2 uSunCenter;

            void main() {
                vec3 suryaTop = vec3(0.08, 0.03, 0.05);
                vec3 suryaMid = vec3(0.42, 0.15, 0.08);
                vec3 suryaHor = vec3(0.95, 0.56, 0.24);

                vec3 chandraTop = vec3(0.02, 0.02, 0.08);
                vec3 chandraMid = vec3(0.11, 0.06, 0.28);
                vec3 chandraHor = vec3(0.04, 0.62, 0.85);

                vec3 topCol = mix(suryaTop, chandraTop, uRealmBlend);
                vec3 midCol = mix(suryaMid, chandraMid, uRealmBlend);
                vec3 horCol = mix(suryaHor, chandraHor, uRealmBlend);

                float y = clamp(vUv.y, 0.0, 1.0);
                vec3 sky = y < 0.45
                    ? mix(topCol, midCol, y / 0.45)
                    : mix(midCol, horCol, (y - 0.45) / 0.55);

                vec2 d = (vUv - uSunCenter) * vec2(1.0, 1.7);
                float dist = length(d);
                float glow = exp(-dist * 4.5) * 0.75;
                float disc = smoothstep(0.095, 0.082, dist);
                vec3 sunCol = mix(vec3(1.0, 0.82, 0.42), vec3(0.55, 0.95, 1.0), uRealmBlend);
                sky += sunCol * glow + sunCol * disc * 0.9;

                float starNoise = fract(sin(dot(floor(vUv * vec2(160.0, 90.0)), vec2(12.9898, 78.233))) * 43758.5453);
                if (starNoise > 0.992 && y < 0.48) {
                    float tw = 0.5 + 0.5 * sin(uTime * 3.0 + starNoise * 40.0);
                    sky += vec3(0.8, 0.9, 1.0) * tw * (0.4 + 0.6 * uRealmBlend);
                }

                gl_FragColor = vec4(sky, 1.0);
            }
        """

        private const val LIT_VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;

            uniform mat4 uMVPMatrix;
            uniform mat4 uModelMatrix;
            uniform vec2 uUvOffset;
            uniform vec2 uUvScale;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vTexCoord;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                vTexCoord = aTexCoord * uUvScale + uUvOffset;
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val LIT_FRAGMENT_SHADER = """
            precision mediump float;

            uniform sampler2D uTexSurya;
            uniform sampler2D uTexChandra;
            uniform sampler2D uTexPrimary;
            uniform float uRealmBlend;
            uniform float uTexMode;
            uniform vec3 uBaseColor;
            uniform float uEmissive;
            uniform float uAlpha;
            uniform float uSpecStrength;
            uniform float uShininess;
            uniform float uBumpStrength;
            uniform float uRimStrength;
            uniform vec3 uRimColor;
            uniform float uGlowMask;
            uniform float uSkinWrap;

            uniform vec3 uCameraPos;
            uniform vec3 uTorchPos;
            uniform vec3 uTorchColor;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vTexCoord;

            float lum(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            void main() {
                vec3 texSample = vec3(1.0);
                vec3 N = normalize(vWorldNormal);

                if (uTexMode > 1.5) {
                    vec3 texS = texture2D(uTexSurya, vTexCoord).rgb;
                    vec3 texC = texture2D(uTexChandra, vTexCoord).rgb;
                    texSample = mix(texS, texC, uRealmBlend);
                    if (uBumpStrength > 0.01) {
                        float hC = lum(texSample);
                        float hU = lum(mix(texture2D(uTexSurya, vTexCoord + vec2(0.003, 0.0)).rgb,
                                           texture2D(uTexChandra, vTexCoord + vec2(0.003, 0.0)).rgb, uRealmBlend));
                        float hV = lum(mix(texture2D(uTexSurya, vTexCoord + vec2(0.0, 0.003)).rgb,
                                           texture2D(uTexChandra, vTexCoord + vec2(0.0, 0.003)).rgb, uRealmBlend));
                        vec3 tangentBump = vec3((hC - hU) * uBumpStrength, 0.0, (hC - hV) * uBumpStrength);
                        N = normalize(N + tangentBump);
                    }
                } else if (uTexMode > 0.5) {
                    texSample = texture2D(uTexPrimary, vTexCoord).rgb;
                    if (uBumpStrength > 0.01) {
                        float hC = lum(texSample);
                        float hU = lum(texture2D(uTexPrimary, vTexCoord + vec2(0.0035, 0.0)).rgb);
                        float hV = lum(texture2D(uTexPrimary, vTexCoord + vec2(0.0, 0.0035)).rgb);
                        vec3 right = normalize(cross(abs(N.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0), N));
                        vec3 up = cross(N, right);
                        N = normalize(N + right * (hC - hU) * uBumpStrength * 2.2 + up * (hC - hV) * uBumpStrength * 2.2);
                    }
                }

                vec3 albedo = uBaseColor * texSample;
                vec3 V = normalize(uCameraPos - vWorldPos);

                // Directional Sunlight / Moonlight with optional warm skin wrap shading
                vec3 Lsun = normalize(uSunDir);
                float rawSun = dot(N, Lsun);
                float sunDiff = max((rawSun + uSkinWrap) / (1.0 + uSkinWrap), 0.0);
                vec3 Hsun = normalize(Lsun + V);
                float sunSpec = pow(max(dot(N, Hsun), 0.0), uShininess) * uSpecStrength;

                // Dynamic Flickering Torch Point-Light
                vec3 toTorch = uTorchPos - vWorldPos;
                float tDist = length(toTorch);
                vec3 Ltorch = toTorch / max(tDist, 0.001);
                float atten = 1.0 / (1.0 + 0.045 * tDist + 0.012 * tDist * tDist);
                float torchDiff = max((dot(N, Ltorch) + uSkinWrap) / (1.0 + uSkinWrap), 0.0) * atten;
                vec3 Htorch = normalize(Ltorch + V);
                float torchSpec = pow(max(dot(N, Htorch), 0.0), uShininess) * uSpecStrength * atten;

                // Hemisphere Ambient
                vec3 hemiSky = mix(vec3(0.35, 0.22, 0.18), vec3(0.16, 0.19, 0.36), uRealmBlend);
                vec3 hemiGround = mix(vec3(0.18, 0.11, 0.07), vec3(0.07, 0.05, 0.14), uRealmBlend);
                vec3 ambient = mix(hemiGround, hemiSky, N.y * 0.5 + 0.5);

                // Rim Fresnel Backlight for cinematic silhouette pop
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * uRimStrength;

                // Self-illuminating magma/fire glow mask based on bright warm texels
                float hotFactor = clamp((texSample.r - texSample.b * 0.65) * 1.4, 0.0, 1.0);
                vec3 selfGlow = albedo * uEmissive + texSample * (hotFactor * uGlowMask);

                vec3 lit = albedo * (ambient + uSunColor * sunDiff + uTorchColor * torchDiff)
                         + uSunColor * sunSpec
                         + uTorchColor * torchSpec
                         + uRimColor * fresnel
                         + selfGlow;

                // Exponential Atmospheric Distance Fog
                float camDist = length(uCameraPos - vWorldPos);
                float fogFactor = exp(-pow(camDist * uFogDensity, 1.35));
                vec3 finalCol = mix(uFogColor, lit, clamp(fogFactor, 0.0, 1.0));

                gl_FragColor = vec4(finalCol, uAlpha);
            }
        """
    }
}
