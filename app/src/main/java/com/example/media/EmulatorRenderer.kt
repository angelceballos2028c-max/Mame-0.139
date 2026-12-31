package com.example.media

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.example.core.MameCore
import com.example.data.AspectMode
import com.example.data.EmulatorSettingsState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real OpenGL ES 2.0 renderer for MAME 0.139 RGBA8888 framebuffers.
 * Supports original 4:3 / proportional / fullscreen scaling, nearest vs linear filtering,
 * rotation, brightness, CRT curvature, and scanline shaders without distorting artwork.
 */
class EmulatorRenderer(
    private val mameCore: MameCore,
) : GLSurfaceView.Renderer {

    @Volatile
    private var settings: EmulatorSettingsState = EmulatorSettingsState()

    private var programId = 0
    private var textureId = 0
    private var posHandle = 0
    private var texHandle = 0
    private var samplerHandle = 0
    private var brightnessHandle = 0
    private var crtEnabledHandle = 0
    private var scanlineEnabledHandle = 0
    private var scanlineStrengthHandle = 0
    private var resolutionHandle = 0

    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var frameWidth = 320
    private var frameHeight = 240
    private var hasRealFrame = false

    private val frameMeta = IntArray(4)
    private val rgbaBuffer: ByteBuffer = ByteBuffer.allocateDirect(1024 * 1024 * 4)
        .order(ByteOrder.nativeOrder())

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private val uvBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f))
            position(0)
        }

    fun updateSettings(newSettings: EmulatorSettingsState) {
        settings = newSettings
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.043f, 0.051f, 0.071f, 1f) // #0B0D12 ArcadeVoid
        programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        posHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        texHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
        samplerHandle = GLES20.glGetUniformLocation(programId, "uTexture")
        brightnessHandle = GLES20.glGetUniformLocation(programId, "uBrightness")
        crtEnabledHandle = GLES20.glGetUniformLocation(programId, "uCrtEnabled")
        scanlineEnabledHandle = GLES20.glGetUniformLocation(programId, "uScanlinesEnabled")
        scanlineStrengthHandle = GLES20.glGetUniformLocation(programId, "uScanlineStrength")
        resolutionHandle = GLES20.glGetUniformLocation(programId, "uResolution")

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val current = settings
        rgbaBuffer.clear()
        val copied = mameCore.copyVideoFrame(rgbaBuffer, frameMeta)
        if (copied && frameMeta[0] > 0 && frameMeta[1] > 0) {
            frameWidth = frameMeta[0]
            frameHeight = frameMeta[1]
            hasRealFrame = true

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            val filter = if (current.linearSmoothing) GLES20.GL_LINEAR else GLES20.GL_NEAREST
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, filter)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, filter)
            rgbaBuffer.position(0)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D,
                0,
                GLES20.GL_RGBA,
                frameWidth,
                frameHeight,
                0,
                GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE,
                rgbaBuffer,
            )
        }

        // Only draw framebuffer texture when real pixels have been delivered by MAME 0.139.
        if (!hasRealFrame) return

        updateQuadGeometry(current.aspectMode, current.rotationDeg)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(samplerHandle, 0)
        GLES20.glUniform1f(brightnessHandle, current.brightness)
        GLES20.glUniform1f(crtEnabledHandle, if (current.crtFilter) 1f else 0f)
        GLES20.glUniform1f(scanlineEnabledHandle, if (current.scanlines) 1f else 0f)
        GLES20.glUniform1f(scanlineStrengthHandle, current.scanlineStrength)
        GLES20.glUniform2f(resolutionHandle, frameWidth.toFloat(), frameHeight.toFloat())

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        uvBuffer.position(0)
        GLES20.glEnableVertexAttribArray(texHandle)
        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, uvBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(texHandle)
    }

    private fun updateQuadGeometry(aspectMode: AspectMode, rotationDeg: Int) {
        val viewAspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        val rotated = rotationDeg == 90 || rotationDeg == 270
        val contentAspect = when (aspectMode) {
            AspectMode.ORIGINAL -> if (rotated) 3f / 4f else 4f / 3f
            AspectMode.PROPORTIONAL -> {
                val base = frameWidth.toFloat() / frameHeight.toFloat().coerceAtLeast(1f)
                if (rotated) 1f / base else base
            }
            AspectMode.FULLSCREEN -> viewAspect
        }

        val scaleX: Float
        val scaleY: Float
        if (aspectMode == AspectMode.FULLSCREEN) {
            scaleX = 1f
            scaleY = 1f
        } else if (viewAspect > contentAspect) {
            scaleX = contentAspect / viewAspect
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewAspect / contentAspect
        }

        val rad = Math.toRadians(rotationDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()

        val rawCorners = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )
        val out = FloatArray(8)
        for (i in 0 until 4) {
            val rx = rawCorners[i * 2] * c - rawCorners[i * 2 + 1] * s
            val ry = rawCorners[i * 2] * s + rawCorners[i * 2 + 1] * c
            out[i * 2] = rx * scaleX
            out[i * 2 + 1] = ry * scaleY
        }
        vertexBuffer.clear()
        vertexBuffer.put(out)
        vertexBuffer.position(0)
    }

    private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = vec4(aPosition, 0.0, 1.0);
                vTexCoord = aTexCoord;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            uniform float uBrightness;
            uniform float uCrtEnabled;
            uniform float uScanlinesEnabled;
            uniform float uScanlineStrength;
            uniform vec2 uResolution;

            vec2 crtCurve(vec2 uv) {
                vec2 cc = uv * 2.0 - 1.0;
                cc *= 1.0 + vec2(cc.y * cc.y, cc.x * cc.x) * 0.06;
                return cc * 0.5 + 0.5;
            }

            void main() {
                vec2 uv = vTexCoord;
                if (uCrtEnabled > 0.5) {
                    uv = crtCurve(uv);
                    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
                        gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                        return;
                    }
                }
                vec3 color = texture2D(uTexture, uv).rgb;
                if (uScanlinesEnabled > 0.5) {
                    float line = sin(uv.y * uResolution.y * 3.14159265 * 2.0);
                    float mask = 1.0 - (uScanlineStrength * (0.5 - 0.5 * line));
                    color *= mask;
                }
                color = clamp(color * uBrightness, 0.0, 1.0);
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
