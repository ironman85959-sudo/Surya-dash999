package com.example.game

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MeshBuffer(
    vertices: FloatArray, // interleaved: x, y, z, nx, ny, nz, u, v (8 floats = 32 bytes)
    indices: ShortArray
) {
    val indexCount: Int = indices.size
    val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(vertices); position(0) }

    val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()
        .apply { put(indices); position(0) }

    fun draw(aPos: Int, aNorm: Int, aUv: Int) {
        val stride = 8 * 4
        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        if (aNorm >= 0) {
            vertexBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aNorm)
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)
        }
        if (aUv >= 0) {
            vertexBuffer.position(6)
            GLES20.glEnableVertexAttribArray(aUv)
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)
        }

        indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
    }
}

object MeshFactory {
    fun createBox(uvScaleX: Float = 1f, uvScaleY: Float = 1f): MeshBuffer {
        val h = 0.5f
        val v = floatArrayOf(
            // Front (+Z)
            -h, -h,  h,  0f,  0f,  1f, 0f, uvScaleY,
             h, -h,  h,  0f,  0f,  1f, uvScaleX, uvScaleY,
             h,  h,  h,  0f,  0f,  1f, uvScaleX, 0f,
            -h,  h,  h,  0f,  0f,  1f, 0f, 0f,
            // Back (-Z)
             h, -h, -h,  0f,  0f, -1f, 0f, uvScaleY,
            -h, -h, -h,  0f,  0f, -1f, uvScaleX, uvScaleY,
            -h,  h, -h,  0f,  0f, -1f, uvScaleX, 0f,
             h,  h, -h,  0f,  0f, -1f, 0f, 0f,
            // Top (+Y)
            -h,  h,  h,  0f,  1f,  0f, 0f, uvScaleY,
             h,  h,  h,  0f,  1f,  0f, uvScaleX, uvScaleY,
             h,  h, -h,  0f,  1f,  0f, uvScaleX, 0f,
            -h,  h, -h,  0f,  1f,  0f, 0f, 0f,
            // Bottom (-Y)
            -h, -h, -h,  0f, -1f,  0f, 0f, uvScaleY,
             h, -h, -h,  0f, -1f,  0f, uvScaleX, uvScaleY,
             h, -h,  h,  0f, -1f,  0f, uvScaleX, 0f,
            -h, -h,  h,  0f, -1f,  0f, 0f, 0f,
            // Right (+X)
             h, -h,  h,  1f,  0f,  0f, 0f, uvScaleY,
             h, -h, -h,  1f,  0f,  0f, uvScaleX, uvScaleY,
             h,  h, -h,  1f,  0f,  0f, uvScaleX, 0f,
             h,  h,  h,  1f,  0f,  0f, 0f, 0f,
            // Left (-X)
            -h, -h, -h, -1f,  0f,  0f, 0f, uvScaleY,
            -h, -h,  h, -1f,  0f,  0f, uvScaleX, uvScaleY,
            -h,  h,  h, -1f,  0f,  0f, uvScaleX, 0f,
            -h,  h, -h, -1f,  0f,  0f, 0f, 0f
        )
        val idx = ShortArray(36)
        for (face in 0 until 6) {
            val base = (face * 4).toShort()
            val o = face * 6
            idx[o] = base
            idx[o + 1] = (base + 1).toShort()
            idx[o + 2] = (base + 2).toShort()
            idx[o + 3] = base
            idx[o + 4] = (base + 2).toShort()
            idx[o + 5] = (base + 3).toShort()
        }
        return MeshBuffer(v, idx)
    }

    fun createCylinder(segments: Int = 18): MeshBuffer {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val half = 0.5f

        // Side wall
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val z = sin(a)
            val u = i.toFloat() / segments
            verts.addAll(listOf(x * 0.5f, -half, z * 0.5f, x, 0f, z, u, 1f))
            verts.addAll(listOf(x * 0.5f, half, z * 0.5f, x, 0f, z, u, 0f))
        }
        for (i in 0 until segments) {
            val b = (i * 2).toShort()
            idx.addAll(listOf(b, (b + 1).toShort(), (b + 2).toShort(), (b + 1).toShort(), (b + 3).toShort(), (b + 2).toShort()))
        }

        // Top cap
        val topCenter = (verts.size / 8).toShort()
        verts.addAll(listOf(0f, half, 0f, 0f, 1f, 0f, 0.5f, 0.5f))
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val z = sin(a)
            verts.addAll(listOf(x * 0.5f, half, z * 0.5f, 0f, 1f, 0f, 0.5f + x * 0.5f, 0.5f + z * 0.5f))
        }
        for (i in 0 until segments) {
            idx.addAll(listOf(topCenter, (topCenter + 1 + i + 1).toShort(), (topCenter + 1 + i).toShort()))
        }

        // Bottom cap
        val botCenter = (verts.size / 8).toShort()
        verts.addAll(listOf(0f, -half, 0f, 0f, -1f, 0f, 0.5f, 0.5f))
        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val z = sin(a)
            verts.addAll(listOf(x * 0.5f, -half, z * 0.5f, 0f, -1f, 0f, 0.5f + x * 0.5f, 0.5f + z * 0.5f))
        }
        for (i in 0 until segments) {
            idx.addAll(listOf(botCenter, (botCenter + 1 + i).toShort(), (botCenter + 1 + i + 1).toShort()))
        }

        return MeshBuffer(verts.toFloatArray(), idx.toShortArray())
    }

    fun createCone(segments: Int = 12): MeshBuffer {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val tipIdx: Short = 0
        verts.addAll(listOf(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0f))

        for (i in 0..segments) {
            val a = (i.toFloat() / segments) * (2f * PI.toFloat())
            val x = cos(a)
            val z = sin(a)
            verts.addAll(listOf(x * 0.5f, -0.5f, z * 0.5f, x * 0.89f, 0.45f, z * 0.89f, i.toFloat() / segments, 1f))
        }
        for (i in 0 until segments) {
            idx.addAll(listOf(tipIdx, (1 + i + 1).toShort(), (1 + i).toShort()))
        }
        return MeshBuffer(verts.toFloatArray(), idx.toShortArray())
    }

    fun createSphere(stacks: Int = 10, slices: Int = 14): MeshBuffer {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = v * PI.toFloat()
            val y = cos(phi)
            val r = sin(phi)
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * (2f * PI.toFloat())
                val x = r * cos(theta)
                val z = r * sin(theta)
                verts.addAll(listOf(x * 0.5f, y * 0.5f, z * 0.5f, x, y, z, u, v))
            }
        }
        val row = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * row + j).toShort()
                val b = ((i + 1) * row + j).toShort()
                val c = ((i + 1) * row + j + 1).toShort()
                val d = (i * row + j + 1).toShort()
                idx.addAll(listOf(a, b, d, b, c, d))
            }
        }
        return MeshBuffer(verts.toFloatArray(), idx.toShortArray())
    }

    fun createQuad(): MeshBuffer {
        val v = floatArrayOf(
            -1f, -1f, 0f, 0f, 0f, 1f, 0f, 1f,
             1f, -1f, 0f, 0f, 0f, 1f, 1f, 1f,
             1f,  1f, 0f, 0f, 0f, 1f, 1f, 0f,
            -1f,  1f, 0f, 0f, 0f, 1f, 0f, 0f
        )
        val idx = shortArrayOf(0, 1, 2, 0, 2, 3)
        return MeshBuffer(v, idx)
    }
}

object GLUtilsHelper {
    fun compileProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = loadShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw RuntimeException("GL Program link failed: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }

    private fun loadShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("GL Shader compile failed: $log")
        }
        return shader
    }

    fun loadTextureFromDrawable(context: Context, resId: Int): Int {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val bitmap = BitmapFactory.decodeResource(context.resources, resId, opts)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        if (bitmap != null) {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            bitmap.recycle()
        }
        return texId
    }
}
