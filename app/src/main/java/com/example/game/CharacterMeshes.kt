package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates smooth, high-polygon anatomical 3D character and organic environment meshes
 * with averaged vertex normals and clean UV mapping for realistic PBR-style textures.
 */
object CharacterMeshes {

    data class RingProfile(
        val y: Float,
        val rx: Float,
        val rz: Float,
        val zOffset: Float = 0f,
        val xOffset: Float = 0f,
        val frontPinch: Float = 0f,
        val backPinch: Float = 0f
    )

    fun createLoftedMesh(
        rings: List<RingProfile>,
        slices: Int = 20,
        uvTileU: Float = 1f,
        uvTileV: Float = 1f,
        capTop: Boolean = true,
        capBottom: Boolean = true,
        deform: ((yNorm: Float, angle: Float, x: Float, y: Float, z: Float) -> Triple<Float, Float, Float>)? = null
    ): MeshBuffer {
        val ringCount = rings.size
        val strideCols = slices + 1
        val posX = FloatArray(ringCount * strideCols)
        val posY = FloatArray(ringCount * strideCols)
        val posZ = FloatArray(ringCount * strideCols)
        val uvU = FloatArray(ringCount * strideCols)
        val uvV = FloatArray(ringCount * strideCols)

        val minY = rings.first().y
        val maxY = rings.last().y
        val spanY = (maxY - minY).takeIf { abs(it) > 1e-4f } ?: 1f

        for (r in 0 until ringCount) {
            val p = rings[r]
            val vNorm = (p.y - minY) / spanY
            for (s in 0..slices) {
                val uNorm = s.toFloat() / slices
                val angle = uNorm * (2f * PI.toFloat())
                val ca = cos(angle)
                val sa = sin(angle) // -Z is forward when sa < 0

                var lx = ca * p.rx + p.xOffset
                var lz = sa * p.rz + p.zOffset
                var ly = p.y

                // Subtle anatomical front/back shaping
                if (sa < 0f && p.frontPinch != 0f) {
                    lz += sa * p.frontPinch
                }
                if (sa > 0f && p.backPinch != 0f) {
                    lz += sa * p.backPinch
                }

                if (deform != null) {
                    val d = deform(vNorm, angle, lx, ly, lz)
                    lx = d.first
                    ly = d.second
                    lz = d.third
                }

                val idx = r * strideCols + s
                posX[idx] = lx
                posY[idx] = ly
                posZ[idx] = lz
                uvU[idx] = uNorm * uvTileU
                uvV[idx] = (1f - vNorm) * uvTileV
            }
        }

        val indices = ArrayList<Short>((ringCount - 1) * slices * 6 + slices * 6)
        for (r in 0 until ringCount - 1) {
            for (s in 0 until slices) {
                val a = (r * strideCols + s).toShort()
                val b = (r * strideCols + s + 1).toShort()
                val c = ((r + 1) * strideCols + s).toShort()
                val d = ((r + 1) * strideCols + s + 1).toShort()
                // Outward-facing CCW winding
                indices.add(a); indices.add(c); indices.add(b)
                indices.add(b); indices.add(c); indices.add(d)
            }
        }

        // Accumulate smooth vertex normals
        val normX = FloatArray(ringCount * strideCols)
        val normY = FloatArray(ringCount * strideCols)
        val normZ = FloatArray(ringCount * strideCols)

        for (i in 0 until indices.size step 3) {
            val ia = indices[i].toInt()
            val ib = indices[i + 1].toInt()
            val ic = indices[i + 2].toInt()

            val ux = posX[ib] - posX[ia]
            val uy = posY[ib] - posY[ia]
            val uz = posZ[ib] - posZ[ia]
            val vx = posX[ic] - posX[ia]
            val vy = posY[ic] - posY[ia]
            val vz = posZ[ic] - posZ[ia]

            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx

            normX[ia] += nx; normY[ia] += ny; normZ[ia] += nz
            normX[ib] += nx; normY[ib] += ny; normZ[ib] += nz
            normX[ic] += nx; normY[ic] += ny; normZ[ic] += nz
        }

        // Stitch seam normals between s = 0 and s = slices
        for (r in 0 until ringCount) {
            val i0 = r * strideCols
            val iLast = r * strideCols + slices
            val sx = normX[i0] + normX[iLast]
            val sy = normY[i0] + normY[iLast]
            val sz = normZ[i0] + normZ[iLast]
            normX[i0] = sx; normY[i0] = sy; normZ[i0] = sz
            normX[iLast] = sx; normY[iLast] = sy; normZ[iLast] = sz
        }

        val verts = ArrayList<Float>((ringCount * strideCols + 2) * 8)
        for (i in 0 until ringCount * strideCols) {
            val len = sqrt(normX[i] * normX[i] + normY[i] * normY[i] + normZ[i] * normZ[i]).coerceAtLeast(1e-5f)
            verts.add(posX[i]); verts.add(posY[i]); verts.add(posZ[i])
            verts.add(normX[i] / len); verts.add(normY[i] / len); verts.add(normZ[i] / len)
            verts.add(uvU[i]); verts.add(uvV[i])
        }

        if (capBottom) {
            val centerIdx = (verts.size / 8).toShort()
            val p0 = rings.first()
            verts.add(p0.xOffset); verts.add(p0.y); verts.add(p0.zOffset)
            verts.add(0f); verts.add(-1f); verts.add(0f)
            verts.add(0.5f); verts.add(0.5f)
            for (s in 0 until slices) {
                indices.add(centerIdx)
                indices.add(s.toShort())
                indices.add((s + 1).toShort())
            }
        }

        if (capTop) {
            val centerIdx = (verts.size / 8).toShort()
            val pTop = rings.last()
            verts.add(pTop.xOffset); verts.add(pTop.y); verts.add(pTop.zOffset)
            verts.add(0f); verts.add(1f); verts.add(0f)
            verts.add(0.5f); verts.add(0.5f)
            val baseRow = (ringCount - 1) * strideCols
            for (s in 0 until slices) {
                indices.add(centerIdx)
                indices.add((baseRow + s + 1).toShort())
                indices.add((baseRow + s).toShort())
            }
        }

        return MeshBuffer(verts.toFloatArray(), indices.toShortArray())
    }

    /** Anatomically sculpted human torso: hips -> tapered waist -> ribcage -> broad chest/shoulders -> neck base. */
    fun createHumanTorsoMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.34f, rx = 0.19f, rz = 0.13f, zOffset = 0.01f),
            RingProfile(y = -0.26f, rx = 0.21f, rz = 0.145f, zOffset = 0.005f),
            RingProfile(y = -0.14f, rx = 0.185f, rz = 0.132f, zOffset = 0f), // Waist taper
            RingProfile(y = -0.02f, rx = 0.205f, rz = 0.148f, frontPinch = 0.015f),
            RingProfile(y = 0.10f, rx = 0.238f, rz = 0.165f, frontPinch = 0.032f, backPinch = 0.01f), // Pectoral / lats
            RingProfile(y = 0.22f, rx = 0.268f, rz = 0.162f, frontPinch = 0.024f, backPinch = 0.015f), // Broad shoulders
            RingProfile(y = 0.30f, rx = 0.215f, rz = 0.135f, zOffset = -0.01f), // Collarbone / traps
            RingProfile(y = 0.36f, rx = 0.095f, rz = 0.095f, zOffset = -0.015f)  // Neck base
        )
        return createLoftedMesh(rings, slices = 24, uvTileU = 1.5f, uvTileV = 1.2f)
    }

    /** Anatomically sculpted human pelvis / hip shorts bridge. */
    fun createHumanPelvisMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.14f, rx = 0.165f, rz = 0.13f),
            RingProfile(y = -0.04f, rx = 0.205f, rz = 0.15f, backPinch = 0.02f),
            RingProfile(y = 0.08f, rx = 0.215f, rz = 0.152f, backPinch = 0.015f),
            RingProfile(y = 0.15f, rx = 0.19f, rz = 0.138f)
        )
        return createLoftedMesh(rings, slices = 20, uvTileU = 1.4f, uvTileV = 0.8f)
    }

    /** Anatomically contoured human head with neck, jawline, chin, cheekbones, nose bridge, and cranium. */
    fun createHumanHeadMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.22f, rx = 0.082f, rz = 0.082f, zOffset = 0.01f), // Neck bottom
            RingProfile(y = -0.14f, rx = 0.078f, rz = 0.080f, zOffset = 0.005f), // Upper neck
            RingProfile(y = -0.07f, rx = 0.095f, rz = 0.115f, zOffset = -0.02f, frontPinch = 0.025f), // Chin & jaw
            RingProfile(y = 0.00f, rx = 0.115f, rz = 0.130f, zOffset = -0.015f, frontPinch = 0.018f), // Mouth / jaw
            RingProfile(y = 0.06f, rx = 0.122f, rz = 0.138f, zOffset = -0.01f, frontPinch = 0.028f), // Cheekbones + nose
            RingProfile(y = 0.12f, rx = 0.124f, rz = 0.142f, zOffset = 0f, frontPinch = 0.018f), // Eye / brow ridge
            RingProfile(y = 0.18f, rx = 0.120f, rz = 0.138f, zOffset = 0.008f), // Forehead
            RingProfile(y = 0.24f, rx = 0.096f, rz = 0.114f, zOffset = 0.012f), // Upper cranium
            RingProfile(y = 0.28f, rx = 0.050f, rz = 0.060f, zOffset = 0.010f)  // Crown
        )
        return createLoftedMesh(rings, slices = 24, uvTileU = 1f, uvTileV = 1f) { vNorm, angle, x, y, z ->
            // Subtle nose ridge protrusion facing forward (-Z = sin(angle) near -1)
            val forwardness = (-sin(angle)).coerceAtLeast(0f).pow(6f)
            val noseHeight = expBump(vNorm, center = 0.56f, width = 0.09f)
            val browRidge = expBump(vNorm, center = 0.68f, width = 0.06f) * (-sin(angle)).coerceAtLeast(0f).pow(2f)
            // Subtle ear bumps on +/-X sides
            val sideEar = abs(cos(angle)).pow(10f) * expBump(vNorm, center = 0.56f, width = 0.08f)
            val nx = x + (if (x > 0) sideEar else -sideEar) * 0.022f
            val nz = z - (noseHeight * forwardness * 0.036f) - (browRidge * 0.012f)
            Triple(nx, y, nz)
        }
    }

    /** Sculpted swept-back explorer hair cap + back bun/tuft silhouette. */
    fun createHumanHairMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = 0.03f, rx = 0.122f, rz = 0.122f, zOffset = 0.038f),
            RingProfile(y = 0.10f, rx = 0.134f, rz = 0.145f, zOffset = 0.024f),
            RingProfile(y = 0.17f, rx = 0.136f, rz = 0.152f, zOffset = 0.014f),
            RingProfile(y = 0.23f, rx = 0.122f, rz = 0.142f, zOffset = 0.014f),
            RingProfile(y = 0.28f, rx = 0.088f, rz = 0.105f, zOffset = 0.016f),
            RingProfile(y = 0.31f, rx = 0.036f, rz = 0.045f, zOffset = 0.020f)
        )
        return createLoftedMesh(rings, slices = 22, uvTileU = 2f, uvTileV = 2f) { vNorm, angle, x, y, z ->
            // Sweep hair backward (+Z) and slightly wave strands
            val backMask = (sin(angle) + 0.55f).coerceIn(0f, 1.2f)
            val strandWave = sin(angle * 7f + vNorm * 5f) * 0.008f
            val lift = if (sin(angle) < -0.35f && vNorm < 0.35f) 0.0f else 1.0f
            val nz = z + backMask * (1f - vNorm) * 0.028f + strandWave
            val nx = x + strandWave * 0.6f
            val ny = y + (1f - lift) * 0.04f
            Triple(nx, ny, nz)
        }
    }

    /** Muscular limb segment with pivot at top (y = 0) extending down to y = -length. */
    fun createLimbMesh(
        length: Float,
        topR: Float,
        midR: Float,
        botR: Float,
        midPos: Float = 0.45f,
        slices: Int = 16
    ): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -length, rx = botR, rz = botR),
            RingProfile(y = -length * (1f - (1f - midPos) * 0.55f), rx = (botR + midR) * 0.52f, rz = (botR + midR) * 0.52f),
            RingProfile(y = -length * midPos, rx = midR, rz = midR * 1.06f, backPinch = midR * 0.08f),
            RingProfile(y = -length * (midPos * 0.45f), rx = (topR + midR) * 0.52f, rz = (topR + midR) * 0.52f),
            RingProfile(y = 0f, rx = topR, rz = topR)
        )
        return createLoftedMesh(rings, slices = slices, uvTileU = 1f, uvTileV = 1f)
    }

    /** Sculpted human hand/fist extending downward from wrist pivot (y = 0). */
    fun createHandFistMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.14f, rx = 0.036f, rz = 0.042f, zOffset = -0.01f),
            RingProfile(y = -0.10f, rx = 0.052f, rz = 0.056f, zOffset = -0.015f),
            RingProfile(y = -0.04f, rx = 0.050f, rz = 0.052f),
            RingProfile(y = 0.0f, rx = 0.042f, rz = 0.040f)
        )
        return createLoftedMesh(rings, slices = 14, uvTileU = 1f, uvTileV = 1f)
    }

    /** Sculpted explorer leather boot extending from ankle (y = 0) down to sole (-0.16) with forward toe (-Z). */
    fun createExplorerBootMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.15f, rx = 0.068f, rz = 0.135f, zOffset = -0.055f), // Sole
            RingProfile(y = -0.11f, rx = 0.072f, rz = 0.140f, zOffset = -0.058f), // Toe box
            RingProfile(y = -0.05f, rx = 0.066f, rz = 0.095f, zOffset = -0.025f), // Instep
            RingProfile(y = 0.04f, rx = 0.068f, rz = 0.070f, zOffset = 0f)        // Ankle cuff
        )
        return createLoftedMesh(rings, slices = 16, uvTileU = 1.2f, uvTileV = 1f)
    }

    /** Flowing silk scarf segment extending backward along +Z from y=0, z=0. */
    fun createScarfSegmentMesh(width: Float = 0.26f, length: Float = 0.34f, thickness: Float = 0.03f): MeshBuffer {
        val rings = listOf(
            RingProfile(y = 0f, rx = width * 0.5f, rz = thickness * 0.5f),
            RingProfile(y = length * 0.35f, rx = width * 0.54f, rz = thickness * 0.45f),
            RingProfile(y = length * 0.72f, rx = width * 0.48f, rz = thickness * 0.4f),
            RingProfile(y = length, rx = width * 0.40f, rz = thickness * 0.35f)
        )
        // Rotate by constructing along +Z instead of +Y: use deform to swap Y -> Z
        return createLoftedMesh(rings, slices = 12, uvTileU = 1f, uvTileV = 1f) { _, _, x, y, z ->
            Triple(x, z, y)
        }
    }

    /** Rounded leather expedition backpack with top rolled strap. */
    fun createBackpackMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.22f, rx = 0.16f, rz = 0.09f),
            RingProfile(y = -0.12f, rx = 0.19f, rz = 0.115f),
            RingProfile(y = 0.08f, rx = 0.185f, rz = 0.11f),
            RingProfile(y = 0.20f, rx = 0.15f, rz = 0.095f),
            RingProfile(y = 0.25f, rx = 0.09f, rz = 0.06f)
        )
        return createLoftedMesh(rings, slices = 16, uvTileU = 1f, uvTileV = 1f)
    }

    /** Hulking muscular beast torso for Kala Bhairava Guardian. */
    fun createBeastTorsoMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.58f, rx = 0.42f, rz = 0.34f),
            RingProfile(y = -0.30f, rx = 0.46f, rz = 0.38f),
            RingProfile(y = 0.05f, rx = 0.64f, rz = 0.48f, frontPinch = 0.08f),
            RingProfile(y = 0.35f, rx = 0.78f, rz = 0.54f, frontPinch = 0.10f, backPinch = 0.12f),
            RingProfile(y = 0.58f, rx = 0.68f, rz = 0.46f, zOffset = -0.06f),
            RingProfile(y = 0.72f, rx = 0.34f, rz = 0.32f, zOffset = -0.12f)
        )
        return createLoftedMesh(rings, slices = 22, uvTileU = 2f, uvTileV = 2f)
    }

    /** Sculpted horned demon skull with protruding snout for Guardian Beast. */
    fun createBeastHeadMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = -0.28f, rx = 0.26f, rz = 0.30f, zOffset = -0.05f),
            RingProfile(y = -0.10f, rx = 0.34f, rz = 0.42f, zOffset = -0.10f, frontPinch = 0.12f), // Snout/Jaw
            RingProfile(y = 0.10f, rx = 0.38f, rz = 0.40f, zOffset = -0.04f, frontPinch = 0.08f), // Brow
            RingProfile(y = 0.28f, rx = 0.33f, rz = 0.34f, zOffset = 0.02f),
            RingProfile(y = 0.40f, rx = 0.18f, rz = 0.20f, zOffset = 0.04f)
        )
        return createLoftedMesh(rings, slices = 20, uvTileU = 1.5f, uvTileV = 1.5f)
    }

    /** Curved demon horn tapering to a sharp tip and sweeping back. */
    fun createCurvedHornMesh(length: Float = 0.75f): MeshBuffer {
        val rings = listOf(
            RingProfile(y = 0f, rx = 0.13f, rz = 0.13f, zOffset = 0f),
            RingProfile(y = length * 0.32f, rx = 0.105f, rz = 0.105f, zOffset = 0.08f),
            RingProfile(y = length * 0.65f, rx = 0.07f, rz = 0.07f, zOffset = 0.22f),
            RingProfile(y = length * 0.90f, rx = 0.032f, rz = 0.032f, zOffset = 0.36f),
            RingProfile(y = length, rx = 0.008f, rz = 0.008f, zOffset = 0.42f)
        )
        return createLoftedMesh(rings, slices = 14, uvTileU = 1f, uvTileV = 1.5f)
    }

    /** Gnarled organic twisted banyan tree root obstacle mesh extending along X. */
    fun createTwistedRootMesh(length: Float = 1.75f): MeshBuffer {
        val rings = (0..12).map { i ->
            val t = i / 12f
            val y = (t - 0.5f) * length
            val taper = 1f - 0.22f * abs(t - 0.5f) * 2f
            val knot = 1f + 0.12f * sin(t * 14f)
            RingProfile(
                y = y,
                rx = 0.28f * taper * knot,
                rz = 0.30f * taper * knot,
                xOffset = sin(t * 6.5f) * 0.08f,
                zOffset = cos(t * 5.2f) * 0.07f
            )
        }
        return createLoftedMesh(rings, slices = 16, uvTileU = 1.5f, uvTileV = 2.5f) { vNorm, angle, x, y, z ->
            // Bark furrow ridges along length
            val ridge = 1f + 0.08f * sin(angle * 6f + vNorm * 4f)
            Triple(x * ridge, y, z * ridge)
        }
    }

    /** Carved stepped temple pillar mesh with plinth, ornate shaft, necking & lotus capital. */
    fun createTemplePillarMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = 0.00f, rx = 0.62f, rz = 0.62f), // Plinth base
            RingProfile(y = 0.45f, rx = 0.60f, rz = 0.60f),
            RingProfile(y = 0.60f, rx = 0.46f, rz = 0.46f), // Shaft start
            RingProfile(y = 2.40f, rx = 0.43f, rz = 0.43f), // Subtle entasis
            RingProfile(y = 4.50f, rx = 0.40f, rz = 0.40f),
            RingProfile(y = 4.72f, rx = 0.48f, rz = 0.48f), // Capital collar
            RingProfile(y = 5.05f, rx = 0.66f, rz = 0.66f), // Lotus capital flare
            RingProfile(y = 5.35f, rx = 0.68f, rz = 0.68f)
        )
        return createLoftedMesh(rings, slices = 12, uvTileU = 2f, uvTileV = 3f)
    }

    /** High-detail Surya Medallion coin with UV-centered front & back faces for the engraved sun symbol! */
    fun createMedallionCoinMesh(segments: Int = 24): MeshBuffer {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val radius = 0.35f
        val halfThick = 0.055f

        // Rim edge
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val y = sin(a)
            val u = i.toFloat() / segments
            verts.addAll(listOf(x * radius, y * radius, -halfThick, x, y, 0f, u, 0.1f))
            verts.addAll(listOf(x * radius, y * radius, halfThick, x, y, 0f, u, 0.9f))
        }
        for (i in 0 until segments) {
            val b = (i * 2).toShort()
            idx.addAll(listOf(b, (b + 2).toShort(), (b + 1).toShort(), (b + 1).toShort(), (b + 2).toShort(), (b + 3).toShort()))
        }

        // Front face (+Z) centered on medallion UV (0.5, 0.5), radius 0.36 so sun & lotus fit cleanly
        val frontCenter = (verts.size / 8).toShort()
        verts.addAll(listOf(0f, 0f, halfThick, 0f, 0f, 1f, 0.5f, 0.5f))
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val y = sin(a)
            verts.addAll(listOf(x * radius, y * radius, halfThick, 0f, 0f, 1f, 0.5f + x * 0.34f, 0.5f - y * 0.34f))
        }
        for (i in 0 until segments) {
            idx.addAll(listOf(frontCenter, (frontCenter + 1 + i).toShort(), (frontCenter + 1 + i + 1).toShort()))
        }

        // Back face (-Z)
        val backCenter = (verts.size / 8).toShort()
        verts.addAll(listOf(0f, 0f, -halfThick, 0f, 0f, -1f, 0.5f, 0.5f))
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val y = sin(a)
            verts.addAll(listOf(x * radius, y * radius, -halfThick, 0f, 0f, -1f, 0.5f - x * 0.34f, 0.5f - y * 0.34f))
        }
        for (i in 0 until segments) {
            idx.addAll(listOf(backCenter, (backCenter + 1 + i + 1).toShort(), (backCenter + 1 + i).toShort()))
        }

        return MeshBuffer(verts.toFloatArray(), idx.toShortArray())
    }

    /** Organic flickering flame / crystal crest mesh. */
    fun createFlameMesh(): MeshBuffer {
        val rings = listOf(
            RingProfile(y = 0.0f, rx = 0.22f, rz = 0.22f),
            RingProfile(y = 0.25f, rx = 0.28f, rz = 0.26f),
            RingProfile(y = 0.55f, rx = 0.20f, rz = 0.18f, xOffset = 0.04f),
            RingProfile(y = 0.85f, rx = 0.09f, rz = 0.09f, xOffset = -0.02f),
            RingProfile(y = 1.05f, rx = 0.01f, rz = 0.01f)
        )
        return createLoftedMesh(rings, slices = 14, uvTileU = 1f, uvTileV = 1f)
    }

    private fun expBump(v: Float, center: Float, width: Float): Float {
        val d = (v - center) / width
        return kotlin.math.exp(-d * d)
    }
}
