package com.example.ui.opengl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.TextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "DioramaGL"
private const val PARTICLE_COUNT = 520

/**
 * Hardware-accelerated OpenGL ES 2.0 TextureView that renders:
 * 1. An interactive floating stone pedestal with textured terrain.
 * 2. A true 3D miniature cluster of landmarks and buildings rising from the pedestal in full 3D geometry.
 * 3. Directional wind-driven particle shaders (rain, snow, fog) that physically drift around the 3D buildings.
 * 4. Smooth touch rotation and animated landmark spotlight focusing.
 */
class DioramaGLSurfaceView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {

    val renderer = DioramaRenderer()
    private var renderThread: GLRenderThread? = null

    private var previousX: Float = 0f
    private var previousY: Float = 0f

    // Cached initial values in case Compose updates state before SurfaceTexture is ready
    private var initialBitmap: Bitmap? = null
    private var initialWeatherCode: Int = 1
    private var initialIsDay: Boolean = true
    private var initialWindSpeed: Double = 0.0
    private var initialWindDeg: Double = 0.0
    private var initialCityName: String = "Tokyo"
    private var initialLandmarks: List<String> = emptyList()

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun updateDioramaBitmap(bitmap: Bitmap?) {
        initialBitmap = bitmap
        val thread = renderThread
        if (thread != null) {
            thread.queueEvent {
                renderer.setTextureBitmap(bitmap)
            }
        } else {
            renderer.setTextureBitmap(bitmap)
        }
    }

    fun setWeatherCondition(weatherCode: Int, isDay: Boolean, windSpeed: Double, windDeg: Double) {
        initialWeatherCode = weatherCode
        initialIsDay = isDay
        initialWindSpeed = windSpeed
        initialWindDeg = windDeg

        val thread = renderThread
        if (thread != null) {
            thread.queueEvent {
                renderer.updateWeatherCondition(weatherCode, isDay, windSpeed, windDeg)
            }
        } else {
            renderer.updateWeatherCondition(weatherCode, isDay, windSpeed, windDeg)
        }
    }

    fun setCityAndLandmarks(cityName: String, landmarks: List<String>) {
        initialCityName = cityName
        initialLandmarks = landmarks

        val thread = renderThread
        if (thread != null) {
            thread.queueEvent {
                renderer.setCityAndLandmarks(cityName, landmarks)
            }
        } else {
            renderer.setCityAndLandmarks(cityName, landmarks)
        }
    }

    fun rotateToAngle(targetYaw: Float) {
        renderThread?.queueEvent {
            renderer.targetAngleY = targetYaw
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderer.setCityAndLandmarks(initialCityName, initialLandmarks)
        if (initialBitmap != null) {
            renderer.setTextureBitmap(initialBitmap)
        }
        renderer.updateWeatherCondition(
            initialWeatherCode,
            initialIsDay,
            initialWindSpeed,
            initialWindDeg
        )

        renderThread = GLRenderThread(surface, width, height, renderer).apply {
            start()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.queueEvent {
            renderer.onSurfaceChanged(width, height)
        }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.let { thread ->
            thread.requestStop()
            try {
                thread.join(1000)
            } catch (e: InterruptedException) {
                Log.w(TAG, "Render thread join interrupted", e)
            }
        }
        renderThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        // Frame rendered
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x
        val y = e.y

        when (e.action) {
            MotionEvent.ACTION_MOVE -> {
                val dx = x - previousX
                val dy = y - previousY

                renderer.angleY += dx * 0.45f
                renderer.targetAngleY = renderer.angleY
                renderer.angleX = (renderer.angleX + dy * 0.45f).coerceIn(-45f, 45f)
            }
        }

        previousX = x
        previousY = y
        return true
    }
}

/**
 * Dedicated OpenGL ES 2.0 Render Thread running on EGL14.
 */
class GLRenderThread(
    private val surfaceTexture: SurfaceTexture,
    private var width: Int,
    private var height: Int,
    private val renderer: DioramaRenderer
) : Thread("DioramaGLRenderThread") {

    @Volatile
    private var isRunning = true
    private val eventQueue = ArrayDeque<Runnable>()
    private val queueLock = Object()

    fun queueEvent(action: Runnable) {
        synchronized(queueLock) {
            eventQueue.add(action)
            queueLock.notifyAll()
        }
    }

    fun requestStop() {
        isRunning = false
        synchronized(queueLock) {
            queueLock.notifyAll()
        }
    }

    override fun run() {
        val eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            Log.e(TAG, "Failed to get EGL display")
            return
        }

        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            Log.e(TAG, "Failed to initialize EGL")
            return
        }

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_NONE
        )

        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
            Log.e(TAG, "Failed to choose EGL config")
            EGL14.eglTerminate(eglDisplay)
            return
        }
        val eglConfig = configs[0]

        val contextAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
            EGL14.EGL_NONE
        )
        val eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            Log.e(TAG, "Failed to create EGL context")
            EGL14.eglTerminate(eglDisplay)
            return
        }

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        val eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surfaceTexture, surfaceAttribs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            Log.e(TAG, "Failed to create EGL window surface")
            EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
            return
        }

        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            Log.e(TAG, "Failed to make EGL current")
            EGL14.eglDestroySurface(eglDisplay, eglSurface)
            EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
            return
        }

        renderer.onSurfaceCreated()
        renderer.onSurfaceChanged(width, height)

        var lastFrameTime = SystemClock.uptimeMillis()

        while (isRunning) {
            val pendingEvents = mutableListOf<Runnable>()
            synchronized(queueLock) {
                while (eventQueue.isNotEmpty()) {
                    pendingEvents.add(eventQueue.removeFirst())
                }
            }
            for (action in pendingEvents) {
                action.run()
            }

            renderer.onDrawFrame()

            if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                val error = EGL14.eglGetError()
                if (error == EGL14.EGL_CONTEXT_LOST) {
                    Log.w(TAG, "EGL Context lost, exiting render thread")
                    break
                }
            }

            val now = SystemClock.uptimeMillis()
            val elapsed = now - lastFrameTime
            val sleepTime = 16L - elapsed
            if (sleepTime > 0) {
                try {
                    sleep(sleepTime)
                } catch (_: InterruptedException) {
                    break
                }
            }
            lastFrameTime = SystemClock.uptimeMillis()
        }

        EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(eglDisplay, eglSurface)
        EGL14.eglDestroyContext(eglDisplay, eglContext)
        EGL14.eglTerminate(eglDisplay)
    }
}

/**
 * OpenGL ES 2.0 Renderer featuring full 3D Landmark Cluster geometry,
 * illuminated building facades, pedestal base, and wind-driven particle shaders.
 */
class DioramaRenderer {

    var angleX: Float = 18f
    var angleY: Float = 0f
    var targetAngleY: Float = 0f

    private val vPMatrix = FloatArray(16)
    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // 1. Pedestal Ground Shader Program
    private var groundProgramId: Int = 0
    private var groundPosHandle: Int = 0
    private var groundTexCoordHandle: Int = 0
    private var groundMvpHandle: Int = 0
    private var groundTextureHandle: Int = 0
    private var groundTintHandle: Int = 0

    // 2. 3D Landmark & Building Cluster Shader Program
    private var buildingProgramId: Int = 0
    private var bldgPosHandle: Int = 0
    private var bldgNormalHandle: Int = 0
    private var bldgColorHandle: Int = 0
    private var bldgMvpHandle: Int = 0
    private var bldgTintHandle: Int = 0
    private var bldgLightDirHandle: Int = 0

    // 3. Weather Particle System Shaders with Wind Physics
    private var particleProgramId: Int = 0
    private var particlePosHandle: Int = 0
    private var particleParamHandle: Int = 0
    private var particleMvpHandle: Int = 0
    private var particleTimeHandle: Int = 0
    private var particleTypeHandle: Int = 0
    private var particleWindHandle: Int = 0
    private var particleWindSlantHandle: Int = 0
    private var particleColorHandle: Int = 0

    private var textureId: Int = 0
    private var pendingBitmap: Bitmap? = null
    private var isTextureLoaded = false

    private var tintR: Float = 1.0f
    private var tintG: Float = 1.0f
    private var tintB: Float = 1.0f
    private var tintA: Float = 1.0f
    private var isDayTime: Boolean = true

    // Weather Type: 0 = Clear, 1 = Rain, 2 = Snow, 3 = Fog
    private var weatherType: Int = 1
    private var windVectorX: Float = 0.08f
    private var windVectorZ: Float = 0.04f
    private var windSlantAngle: Float = 0.15f
    private var particleColorR: Float = 0.8f
    private var particleColorG: Float = 0.9f
    private var particleColorB: Float = 1.0f
    private var particleColorA: Float = 0.85f

    private val startTime = SystemClock.uptimeMillis()

    // 3D Pedestal Top Face
    private val topVertices = floatArrayOf(
        -1.35f,  0.1f, -1.35f,
         1.35f,  0.1f, -1.35f,
         1.35f,  0.1f,  1.35f,
        -1.35f,  0.1f,  1.35f
    )

    private val topTexCoords = floatArrayOf(
        0.0f, 0.0f,
        1.0f, 0.0f,
        1.0f, 1.0f,
        0.0f, 1.0f
    )

    private val topIndices = shortArrayOf(0, 1, 2, 0, 2, 3)

    // 3D Pedestal Base Slab Vertices (Chamfered hexagonal/square base)
    private val baseVertices = floatArrayOf(
        -1.40f, -0.30f,  1.40f,
         1.40f, -0.30f,  1.40f,
         1.35f,  0.10f,  1.35f,
        -1.35f,  0.10f,  1.35f,

         1.40f, -0.30f,  1.40f,
         1.40f, -0.30f, -1.40f,
         1.35f,  0.10f, -1.35f,
         1.35f,  0.10f,  1.35f,

         1.40f, -0.30f, -1.40f,
        -1.40f, -0.30f, -1.40f,
        -1.35f,  0.10f, -1.35f,
         1.35f,  0.10f, -1.35f,

        -1.40f, -0.30f, -1.40f,
        -1.40f, -0.30f,  1.40f,
        -1.35f,  0.10f,  1.35f,
        -1.35f,  0.10f, -1.35f
    )

    private val baseIndices = shortArrayOf(
        0, 1, 2, 0, 2, 3,
        4, 5, 6, 4, 6, 7,
        8, 9, 10, 8, 10, 11,
        12, 13, 14, 12, 14, 15
    )

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(topVertices.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(topVertices); position(0) }

    private val texBuffer: FloatBuffer = ByteBuffer.allocateDirect(topTexCoords.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(topTexCoords); position(0) }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(topIndices.size * 2)
        .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(topIndices); position(0) }

    private val baseVertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(baseVertices.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(baseVertices); position(0) }

    private val baseIndexBuffer: ShortBuffer = ByteBuffer.allocateDirect(baseIndices.size * 2)
        .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(baseIndices); position(0) }

    // 3D Landmark & Buildings Buffers
    private var buildingVertexBuffer: FloatBuffer? = null
    private var buildingNormalBuffer: FloatBuffer? = null
    private var buildingColorBuffer: FloatBuffer? = null
    private var buildingVertexCount: Int = 0

    // Particle Buffers
    private val particlePositionBuffer: FloatBuffer
    private val particleParamBuffer: FloatBuffer

    init {
        val posArray = FloatArray(PARTICLE_COUNT * 3)
        val paramArray = FloatArray(PARTICLE_COUNT * 3)

        for (i in 0 until PARTICLE_COUNT) {
            val idx = i * 3
            posArray[idx] = (Random.nextFloat() * 4.6f) - 2.3f
            posArray[idx + 1] = (Random.nextFloat() * 3.6f) - 0.2f
            posArray[idx + 2] = (Random.nextFloat() * 4.6f) - 2.3f

            paramArray[idx] = 0.6f + Random.nextFloat() * 1.4f
            paramArray[idx + 1] = Random.nextFloat() * 6.28f
            paramArray[idx + 2] = 0.9f + Random.nextFloat() * 2.2f
        }

        particlePositionBuffer = ByteBuffer.allocateDirect(posArray.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(posArray); position(0) }

        particleParamBuffer = ByteBuffer.allocateDirect(paramArray.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(paramArray); position(0) }

        // Default initial cluster (Tokyo)
        build3DLandmarkCluster("Tokyo", listOf("Tokyo Tower", "Senso-ji Pagoda", "Shibuya Crossing", "Modern High-rises"))
    }

    fun setTextureBitmap(bitmap: Bitmap?) {
        pendingBitmap = bitmap
    }

    fun setCityAndLandmarks(cityName: String, landmarks: List<String>) {
        build3DLandmarkCluster(cityName, landmarks)
    }

    fun updateWeatherCondition(code: Int, isDay: Boolean, windSpeed: Double, windDeg: Double) {
        isDayTime = isDay
        val rad = Math.toRadians(windDeg)
        val normalizedWind = (windSpeed / 12.0).coerceIn(0.1, 4.5)
        windVectorX = (-sin(rad) * normalizedWind).toFloat()
        windVectorZ = (-cos(rad) * normalizedWind).toFloat()
        windSlantAngle = atan2(windVectorX, 4.0f)

        when (code) {
            // Rain / Storm
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99 -> {
                weatherType = 1
                tintR = 0.82f; tintG = 0.88f; tintB = 1.0f; tintA = 1.0f
                particleColorR = 0.70f; particleColorG = 0.88f; particleColorB = 1.0f; particleColorA = 0.82f
            }
            // Snow
            71, 73, 75, 77, 85, 86 -> {
                weatherType = 2
                tintR = 0.94f; tintG = 0.97f; tintB = 1.0f; tintA = 1.0f
                particleColorR = 0.96f; particleColorG = 0.98f; particleColorB = 1.0f; particleColorA = 0.92f
            }
            // Fog / Mist
            45, 48 -> {
                weatherType = 3
                tintR = 0.85f; tintG = 0.88f; tintB = 0.92f; tintA = 1.0f
                particleColorR = 0.88f; particleColorG = 0.90f; particleColorB = 0.95f; particleColorA = 0.38f
            }
            // Clear / Fair
            else -> {
                weatherType = 0
                if (!isDay) {
                    tintR = 0.68f; tintG = 0.72f; tintB = 0.92f; tintA = 1.0f
                    particleColorR = 0.70f; particleColorG = 0.85f; particleColorB = 1.0f; particleColorA = 0.40f
                } else {
                    tintR = 1.0f; tintG = 0.98f; tintB = 0.92f; tintA = 1.0f
                    particleColorR = 1.0f; particleColorG = 0.94f; particleColorB = 0.70f; particleColorA = 0.45f
                }
            }
        }
    }

    /**
     * Builds customized 3D building meshes and signature landmark structures (spires, towers,
     * domes, pyramids, bridges) rising in full 3D from the diorama pedestal.
     */
    private fun build3DLandmarkCluster(cityName: String, landmarks: List<String>) {
        val lower = cityName.lowercase(Locale.ROOT)
        val vertexList = ArrayList<Float>()
        val normalList = ArrayList<Float>()
        val colorList = ArrayList<Float>()

        val baseY = 0.10f

        // Helper: Add 3D Box (Building cuboid with roofs and walls)
        fun addBuildingBox(
            cx: Float, cz: Float,
            w: Float, d: Float, h: Float,
            wallR: Float, wallG: Float, wallB: Float,
            roofR: Float = wallR * 1.15f, roofG: Float = wallG * 1.15f, roofB: Float = wallB * 1.15f
        ) {
            val x1 = cx - w / 2f
            val x2 = cx + w / 2f
            val z1 = cz - d / 2f
            val z2 = cz + d / 2f
            val y1 = baseY
            val y2 = baseY + h

            // Helper to append a quad (2 triangles)
            fun appendQuad(
                p1x: Float, p1y: Float, p1z: Float,
                p2x: Float, p2y: Float, p2z: Float,
                p3x: Float, p3y: Float, p3z: Float,
                p4x: Float, p4y: Float, p4z: Float,
                nx: Float, ny: Float, nz: Float,
                r: Float, g: Float, b: Float
            ) {
                // Triangle 1: p1, p2, p3
                vertexList.add(p1x); vertexList.add(p1y); vertexList.add(p1z)
                vertexList.add(p2x); vertexList.add(p2y); vertexList.add(p2z)
                vertexList.add(p3x); vertexList.add(p3y); vertexList.add(p3z)

                // Triangle 2: p1, p3, p4
                vertexList.add(p1x); vertexList.add(p1y); vertexList.add(p1z)
                vertexList.add(p3x); vertexList.add(p3y); vertexList.add(p3z)
                vertexList.add(p4x); vertexList.add(p4y); vertexList.add(p4z)

                for (i in 0 until 6) {
                    normalList.add(nx); normalList.add(ny); normalList.add(nz)
                    colorList.add(r); colorList.add(g); colorList.add(b); colorList.add(1.0f)
                }
            }

            // Top Roof (+Y)
            appendQuad(x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, 0f, 1f, 0f, roofR, roofG, roofB)
            // Front (+Z)
            appendQuad(x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0f, 0f, 1f, wallR * 0.95f, wallG * 0.95f, wallB * 0.95f)
            // Back (-Z)
            appendQuad(x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0f, 0f, -1f, wallR * 0.75f, wallG * 0.75f, wallB * 0.75f)
            // Right (+X)
            appendQuad(x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1f, 0f, 0f, wallR * 0.88f, wallG * 0.88f, wallB * 0.88f)
            // Left (-X)
            appendQuad(x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1f, 0f, 0f, wallR * 0.80f, wallG * 0.80f, wallB * 0.80f)
        }

        // Helper: Add 3D Pyramid / Spire (e.g. Louvre, Transamerica, Pyramids, Tower tops)
        fun addPyramid(
            cx: Float, cz: Float,
            baseW: Float, baseD: Float, startH: Float, apexH: Float,
            r: Float, g: Float, b: Float
        ) {
            val x1 = cx - baseW / 2f
            val x2 = cx + baseW / 2f
            val z1 = cz - baseD / 2f
            val z2 = cz + baseD / 2f
            val yBase = baseY + startH
            val yApex = baseY + apexH

            fun addTri(
                p1x: Float, p1y: Float, p1z: Float,
                p2x: Float, p2y: Float, p2z: Float,
                p3x: Float, p3y: Float, p3z: Float,
                nx: Float, ny: Float, nz: Float,
                cr: Float, cg: Float, cb: Float
            ) {
                vertexList.add(p1x); vertexList.add(p1y); vertexList.add(p1z)
                vertexList.add(p2x); vertexList.add(p2y); vertexList.add(p2z)
                vertexList.add(p3x); vertexList.add(p3y); vertexList.add(p3z)
                for (i in 0 until 3) {
                    normalList.add(nx); normalList.add(ny); normalList.add(nz)
                    colorList.add(cr); colorList.add(cg); colorList.add(cb); colorList.add(1.0f)
                }
            }

            // 4 triangular sides
            addTri(x1, yBase, z2, x2, yBase, z2, cx, yApex, cz, 0f, 0.7f, 0.7f, r, g, b)
            addTri(x2, yBase, z2, x2, yBase, z1, cx, yApex, cz, 0.7f, 0.7f, 0f, r * 0.9f, g * 0.9f, b * 0.9f)
            addTri(x2, yBase, z1, x1, yBase, z1, cx, yApex, cz, 0f, 0.7f, -0.7f, r * 0.8f, g * 0.8f, b * 0.8f)
            addTri(x1, yBase, z1, x1, yBase, z2, cx, yApex, cz, -0.7f, 0.7f, 0f, r * 0.85f, g * 0.85f, b * 0.85f)
        }

        // --- CITY SPECIFIC 3D LANDMARK ARCHITECTURES ---
        when {
            lower.contains("tokyo") -> {
                // 1. Signature Tokyo Tower (Red & White Lattice Spire Tower)
                addBuildingBox(0.0f, 0.0f, 0.36f, 0.36f, 0.45f, 0.92f, 0.24f, 0.20f) // Base tier
                addBuildingBox(0.0f, 0.0f, 0.24f, 0.24f, 0.85f, 0.96f, 0.96f, 0.98f) // Middle tier
                addBuildingBox(0.0f, 0.0f, 0.14f, 0.14f, 1.25f, 0.92f, 0.24f, 0.20f) // Upper deck
                addPyramid(0.0f, 0.0f, 0.12f, 0.12f, 1.25f, 1.65f, 0.96f, 0.96f, 0.98f) // Spire mast

                // 2. Senso-ji 5-tier Pagoda
                addBuildingBox(-0.65f, -0.55f, 0.32f, 0.32f, 0.20f, 0.85f, 0.30f, 0.25f, 0.28f, 0.32f, 0.30f)
                addBuildingBox(-0.65f, -0.55f, 0.26f, 0.26f, 0.40f, 0.85f, 0.30f, 0.25f, 0.28f, 0.32f, 0.30f)
                addBuildingBox(-0.65f, -0.55f, 0.20f, 0.20f, 0.58f, 0.85f, 0.30f, 0.25f, 0.28f, 0.32f, 0.30f)
                addPyramid(-0.65f, -0.55f, 0.22f, 0.22f, 0.58f, 0.78f, 0.95f, 0.75f, 0.25f) // Gold finial

                // 3. Shibuya Glass Skyscrapers
                addBuildingBox(0.55f, -0.45f, 0.30f, 0.32f, 0.95f, 0.32f, 0.62f, 0.85f, 0.22f, 0.45f, 0.65f)
                addBuildingBox(0.70f, 0.25f, 0.26f, 0.28f, 0.75f, 0.28f, 0.52f, 0.78f, 0.20f, 0.38f, 0.58f)
                addBuildingBox(-0.55f, 0.45f, 0.28f, 0.26f, 0.65f, 0.45f, 0.52f, 0.60f, 0.35f, 0.42f, 0.50f)
            }

            lower.contains("paris") -> {
                // 1. Eiffel Tower (Arch base, observation decks, tapering pyramid spire)
                addBuildingBox(0.0f, 0.0f, 0.45f, 0.45f, 0.25f, 0.65f, 0.58f, 0.50f)
                addBuildingBox(0.0f, 0.0f, 0.30f, 0.30f, 0.65f, 0.68f, 0.60f, 0.52f)
                addBuildingBox(0.0f, 0.0f, 0.18f, 0.18f, 1.05f, 0.72f, 0.64f, 0.55f)
                addPyramid(0.0f, 0.0f, 0.16f, 0.16f, 1.05f, 1.60f, 0.75f, 0.68f, 0.58f)

                // 2. Arc de Triomphe (Monumental vaulted arch)
                addBuildingBox(-0.65f, -0.45f, 0.38f, 0.26f, 0.38f, 0.85f, 0.82f, 0.76f, 0.88f, 0.85f, 0.80f)

                // 3. Louvre Glass Pyramid
                addPyramid(0.55f, 0.45f, 0.42f, 0.42f, 0.0f, 0.32f, 0.45f, 0.78f, 0.92f)

                // 4. Parisian Haussmann Mansions
                addBuildingBox(-0.55f, 0.45f, 0.34f, 0.30f, 0.35f, 0.88f, 0.84f, 0.78f, 0.35f, 0.40f, 0.48f)
                addBuildingBox(0.55f, -0.45f, 0.32f, 0.35f, 0.36f, 0.88f, 0.84f, 0.78f, 0.35f, 0.40f, 0.48f)
            }

            lower.contains("new york") || lower.contains("nyc") -> {
                // 1. Empire State Building (Stepped Art-Deco Skyscraper + Mast Spire)
                addBuildingBox(0.0f, 0.0f, 0.40f, 0.40f, 0.55f, 0.78f, 0.75f, 0.70f)
                addBuildingBox(0.0f, 0.0f, 0.28f, 0.28f, 1.05f, 0.82f, 0.78f, 0.72f)
                addBuildingBox(0.0f, 0.0f, 0.16f, 0.16f, 1.35f, 0.85f, 0.82f, 0.76f)
                addPyramid(0.0f, 0.0f, 0.10f, 0.10f, 1.35f, 1.70f, 0.95f, 0.95f, 0.98f) // Lightning antenna

                // 2. Chrysler Building (Crown & Sunburst Spire)
                addBuildingBox(-0.55f, -0.45f, 0.30f, 0.30f, 0.90f, 0.65f, 0.72f, 0.80f)
                addPyramid(-0.55f, -0.45f, 0.24f, 0.24f, 0.90f, 1.45f, 0.92f, 0.95f, 1.0f)

                // 3. Statue of Liberty Monument
                addBuildingBox(0.65f, 0.55f, 0.28f, 0.28f, 0.25f, 0.75f, 0.68f, 0.60f) // Star pedestal
                addBuildingBox(0.65f, 0.55f, 0.16f, 0.16f, 0.50f, 0.35f, 0.65f, 0.55f) // Copper patina statue

                // 4. Manhattan Financial High-rises
                addBuildingBox(0.55f, -0.45f, 0.34f, 0.32f, 0.85f, 0.30f, 0.55f, 0.75f)
                addBuildingBox(-0.55f, 0.45f, 0.30f, 0.28f, 0.70f, 0.45f, 0.48f, 0.55f)
            }

            lower.contains("london") -> {
                // 1. Big Ben (Elizabeth Tower + 4-face Clock + Gothic Spire)
                addBuildingBox(-0.35f, -0.35f, 0.24f, 0.24f, 0.95f, 0.84f, 0.72f, 0.55f)
                addBuildingBox(-0.35f, -0.35f, 0.26f, 0.26f, 1.15f, 0.95f, 0.88f, 0.70f) // Clock face
                addPyramid(-0.35f, -0.35f, 0.24f, 0.24f, 1.15f, 1.55f, 0.28f, 0.40f, 0.45f) // Spire

                // 2. The Shard (Tall faceted glass pyramid)
                addPyramid(0.45f, -0.30f, 0.42f, 0.42f, 0.0f, 1.40f, 0.35f, 0.65f, 0.85f)

                // 3. Tower Bridge (Twin Gothic towers + high span)
                addBuildingBox(0.30f, 0.45f, 0.18f, 0.18f, 0.55f, 0.80f, 0.76f, 0.68f)
                addPyramid(0.30f, 0.45f, 0.18f, 0.18f, 0.55f, 0.75f, 0.32f, 0.45f, 0.62f)
                addBuildingBox(-0.15f, 0.45f, 0.18f, 0.18f, 0.55f, 0.80f, 0.76f, 0.68f)
                addPyramid(-0.15f, 0.45f, 0.18f, 0.18f, 0.55f, 0.75f, 0.32f, 0.45f, 0.62f)
                addBuildingBox(0.08f, 0.45f, 0.35f, 0.06f, 0.48f, 0.35f, 0.48f, 0.68f) // Walkway span

                // 4. London Townhouses
                addBuildingBox(-0.65f, 0.25f, 0.28f, 0.32f, 0.35f, 0.72f, 0.35f, 0.30f, 0.25f, 0.28f, 0.32f)
            }

            lower.contains("cairo") -> {
                // 1. Great Pyramid of Giza (Khufu)
                addPyramid(-0.35f, -0.25f, 0.75f, 0.75f, 0.0f, 0.65f, 0.88f, 0.75f, 0.52f)

                // 2. Pyramid of Khafre with capstone
                addPyramid(0.40f, 0.30f, 0.65f, 0.65f, 0.0f, 0.58f, 0.85f, 0.72f, 0.50f)

                // 3. Cairo Tower (Tall fluted cylindrical tower)
                addBuildingBox(0.45f, -0.45f, 0.18f, 0.18f, 1.20f, 0.90f, 0.85f, 0.75f)
                addBuildingBox(0.45f, -0.45f, 0.24f, 0.24f, 1.30f, 0.95f, 0.90f, 0.80f) // Observation deck

                // 4. Saladin Citadel Fortress & Minarets
                addBuildingBox(-0.55f, 0.45f, 0.35f, 0.30f, 0.32f, 0.82f, 0.70f, 0.50f)
                addPyramid(-0.55f, 0.45f, 0.12f, 0.12f, 0.32f, 0.65f, 0.88f, 0.75f, 0.52f)
            }

            lower.contains("sydney") -> {
                // 1. Sydney Opera House (Concentric white shell vaults)
                addPyramid(0.35f, 0.35f, 0.36f, 0.28f, 0.0f, 0.42f, 0.98f, 0.98f, 0.98f)
                addPyramid(0.55f, 0.25f, 0.30f, 0.24f, 0.0f, 0.35f, 0.95f, 0.95f, 0.95f)
                addBuildingBox(0.42f, 0.30f, 0.52f, 0.35f, 0.12f, 0.65f, 0.45f, 0.35f) // Granite podium

                // 2. Sydney Harbour Bridge (Arch truss)
                addBuildingBox(-0.35f, 0.45f, 0.55f, 0.12f, 0.25f, 0.52f, 0.58f, 0.62f)
                addBuildingBox(-0.35f, 0.45f, 0.42f, 0.10f, 0.42f, 0.42f, 0.48f, 0.52f)

                // 3. Sydney Tower Eye
                addBuildingBox(-0.35f, -0.35f, 0.14f, 0.14f, 1.25f, 0.82f, 0.75f, 0.40f)
                addBuildingBox(-0.35f, -0.35f, 0.26f, 0.26f, 1.35f, 0.95f, 0.85f, 0.35f) // Golden turret

                // 4. CBD Waterfront Skyscrapers
                addBuildingBox(0.20f, -0.40f, 0.32f, 0.30f, 0.85f, 0.28f, 0.55f, 0.75f)
                addBuildingBox(-0.65f, -0.15f, 0.28f, 0.28f, 0.65f, 0.45f, 0.52f, 0.58f)
            }

            else -> {
                // PROCEDURAL 3D ARCHITECTURAL CLUSTER FOR ANY CITY:
                // Signature Landmark Spire
                addBuildingBox(0.0f, 0.0f, 0.32f, 0.32f, 0.85f, 0.35f, 0.55f, 0.75f)
                addPyramid(0.0f, 0.0f, 0.28f, 0.28f, 0.85f, 1.35f, 0.95f, 0.85f, 0.40f)

                // Cathedral / Civic Dome
                addBuildingBox(-0.55f, -0.40f, 0.38f, 0.35f, 0.35f, 0.85f, 0.78f, 0.68f, 0.75f, 0.35f, 0.28f)
                addPyramid(-0.55f, -0.40f, 0.24f, 0.24f, 0.35f, 0.65f, 0.45f, 0.65f, 0.55f)

                // Clock Tower / Campanile
                addBuildingBox(0.55f, -0.35f, 0.22f, 0.22f, 0.80f, 0.82f, 0.45f, 0.35f)
                addPyramid(0.55f, -0.35f, 0.20f, 0.20f, 0.80f, 1.05f, 0.25f, 0.30f, 0.35f)

                // Urban Skyline Blocks
                addBuildingBox(-0.50f, 0.40f, 0.32f, 0.30f, 0.65f, 0.45f, 0.55f, 0.65f)
                addBuildingBox(0.50f, 0.45f, 0.30f, 0.32f, 0.55f, 0.32f, 0.48f, 0.60f)
            }
        }

        // Surrounding miniature urban filler blocks and plazas to complete the dense cluster
        addBuildingBox(-0.85f, -0.85f, 0.22f, 0.22f, 0.28f, 0.75f, 0.72f, 0.68f, 0.65f, 0.35f, 0.30f)
        addBuildingBox(0.85f, -0.85f, 0.22f, 0.22f, 0.32f, 0.70f, 0.75f, 0.78f, 0.30f, 0.42f, 0.50f)
        addBuildingBox(-0.85f, 0.85f, 0.22f, 0.22f, 0.26f, 0.78f, 0.75f, 0.72f, 0.60f, 0.35f, 0.28f)
        addBuildingBox(0.85f, 0.85f, 0.22f, 0.22f, 0.30f, 0.72f, 0.74f, 0.76f, 0.32f, 0.40f, 0.48f)

        buildingVertexCount = vertexList.size / 3

        val vArr = FloatArray(vertexList.size) { vertexList[it] }
        val nArr = FloatArray(normalList.size) { normalList[it] }
        val cArr = FloatArray(colorList.size) { colorList[it] }

        buildingVertexBuffer = ByteBuffer.allocateDirect(vArr.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vArr); position(0) }

        buildingNormalBuffer = ByteBuffer.allocateDirect(nArr.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(nArr); position(0) }

        buildingColorBuffer = ByteBuffer.allocateDirect(cArr.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(cArr); position(0) }

        Log.d(TAG, "Built 3D landmark cluster for $cityName ($buildingVertexCount vertices)")
    }

    fun onSurfaceCreated() {
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 0.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        // 1. Pedestal Ground Shaders
        val groundVertexShaderCode = """
            uniform mat4 uMVPMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTexCoordinate;
            varying vec2 vTexCoordinate;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                vTexCoordinate = aTexCoordinate;
            }
        """.trimIndent()

        val groundFragmentShaderCode = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform vec4 uTint;
            varying vec2 vTexCoordinate;
            void main() {
                vec4 texColor = texture2D(uTexture, vTexCoordinate);
                gl_FragColor = texColor * uTint;
            }
        """.trimIndent()

        val gVertexShader = loadShader(GLES20.GL_VERTEX_SHADER, groundVertexShaderCode)
        val gFragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, groundFragmentShaderCode)

        groundProgramId = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, gVertexShader)
            GLES20.glAttachShader(it, gFragmentShader)
            GLES20.glLinkProgram(it)
        }

        groundPosHandle = GLES20.glGetAttribLocation(groundProgramId, "aPosition")
        groundTexCoordHandle = GLES20.glGetAttribLocation(groundProgramId, "aTexCoordinate")
        groundMvpHandle = GLES20.glGetUniformLocation(groundProgramId, "uMVPMatrix")
        groundTextureHandle = GLES20.glGetUniformLocation(groundProgramId, "uTexture")
        groundTintHandle = GLES20.glGetUniformLocation(groundProgramId, "uTint")

        // 2. 3D Landmark Buildings Shaders with Directional Lighting
        val buildingVertexShaderCode = """
            uniform mat4 uMVPMatrix;
            uniform vec3 uLightDir;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying vec4 vColor;
            varying float vLight;

            void main() {
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
                vec3 norm = normalize(aNormal);
                float diff = max(dot(norm, uLightDir), 0.28);
                vLight = diff;
                vColor = aColor;
            }
        """.trimIndent()

        val buildingFragmentShaderCode = """
            precision mediump float;
            uniform vec4 uWeatherTint;
            varying vec4 vColor;
            varying float vLight;

            void main() {
                vec3 litRgb = vColor.rgb * (0.35 + 0.65 * vLight);
                gl_FragColor = vec4(litRgb, vColor.a) * uWeatherTint;
            }
        """.trimIndent()

        val bVertexShader = loadShader(GLES20.GL_VERTEX_SHADER, buildingVertexShaderCode)
        val bFragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, buildingFragmentShaderCode)

        buildingProgramId = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, bVertexShader)
            GLES20.glAttachShader(it, bFragmentShader)
            GLES20.glLinkProgram(it)
        }

        bldgPosHandle = GLES20.glGetAttribLocation(buildingProgramId, "aPosition")
        bldgNormalHandle = GLES20.glGetAttribLocation(buildingProgramId, "aNormal")
        bldgColorHandle = GLES20.glGetAttribLocation(buildingProgramId, "aColor")
        bldgMvpHandle = GLES20.glGetUniformLocation(buildingProgramId, "uMVPMatrix")
        bldgTintHandle = GLES20.glGetUniformLocation(buildingProgramId, "uWeatherTint")
        bldgLightDirHandle = GLES20.glGetUniformLocation(buildingProgramId, "uLightDir")

        // 3. Weather Particle Shaders with Real-Time Wind Physics
        val particleVertexShaderCode = """
            uniform mat4 uMVPMatrix;
            uniform float uTime;
            uniform int uParticleType;
            uniform vec2 uWind;

            attribute vec3 aParticlePos;
            attribute vec3 aParticleParam;

            varying float vAlpha;

            void main() {
                vec3 pos = aParticlePos;
                float speed = aParticleParam.x;
                float phase = aParticleParam.y;
                float pSize = aParticleParam.z;

                float boxHeight = 3.6;
                float minY = -0.1;
                float boxWidth = 5.0;

                if (uParticleType == 1) {
                    float dropOffset = uTime * speed * 4.8;
                    pos.y = minY + mod(pos.y - minY - dropOffset, boxHeight);
                    pos.x = mod(pos.x + 2.5 + uWind.x * uTime * 1.8, boxWidth) - 2.5;
                    pos.z = mod(pos.z + 2.5 + uWind.y * uTime * 1.8, boxWidth) - 2.5;
                    vAlpha = 0.55 + 0.35 * sin(phase * 10.0);
                } else if (uParticleType == 2) {
                    float dropOffset = uTime * speed * 0.85;
                    pos.y = minY + mod(pos.y - minY - dropOffset, boxHeight);
                    float wobbleX = sin(uTime * 2.2 + phase * 6.28) * 0.22;
                    float wobbleZ = cos(uTime * 1.8 + phase * 6.28) * 0.22;
                    pos.x = mod(pos.x + 2.5 + uWind.x * uTime * 1.1 + wobbleX, boxWidth) - 2.5;
                    pos.z = mod(pos.z + 2.5 + uWind.y * uTime * 1.1 + wobbleZ, boxWidth) - 2.5;
                    vAlpha = 0.70 + 0.25 * sin(uTime * 3.0 + phase);
                } else if (uParticleType == 3) {
                    pos.x = mod(pos.x + 2.5 + uWind.x * uTime * 0.4 + sin(uTime * 0.4 + phase * 6.28) * 0.5, boxWidth) - 2.5;
                    pos.z = mod(pos.z + 2.5 + uWind.y * uTime * 0.4 + cos(uTime * 0.35 + phase * 3.14) * 0.5, boxWidth) - 2.5;
                    pos.y += sin(uTime * 0.5 + phase) * 0.15;
                    pos.y = clamp(pos.y, 0.0, 1.8);
                    vAlpha = 0.30 + 0.15 * sin(uTime * 1.2 + phase);
                } else {
                    pos.y = minY + mod(pos.y - minY - uTime * speed * 0.3, boxHeight);
                    pos.x = mod(pos.x + 2.5 + sin(uTime + phase) * 0.15, boxWidth) - 2.5;
                    vAlpha = 0.35 + 0.35 * sin(uTime * 2.0 + phase);
                }

                vec4 eyePos = uMVPMatrix * vec4(pos, 1.0);
                gl_Position = eyePos;

                float dist = max(gl_Position.w, 0.5);
                if (uParticleType == 1) {
                    gl_PointSize = clamp((pSize * 45.0) / dist, 4.0, 32.0);
                } else if (uParticleType == 2) {
                    gl_PointSize = clamp((pSize * 65.0) / dist, 6.0, 48.0);
                } else if (uParticleType == 3) {
                    gl_PointSize = clamp((pSize * 150.0) / dist, 30.0, 160.0);
                } else {
                    gl_PointSize = clamp((pSize * 30.0) / dist, 3.0, 20.0);
                }
            }
        """.trimIndent()

        val particleFragmentShaderCode = """
            precision mediump float;
            uniform int uParticleType;
            uniform float uWindSlant;
            uniform vec4 uParticleColor;
            varying float vAlpha;

            void main() {
                vec2 coord = gl_PointCoord - vec2(0.5);

                if (uParticleType == 1) {
                    float cosA = cos(uWindSlant);
                    float sinA = sin(uWindSlant);
                    mat2 rot = mat2(cosA, -sinA, sinA, cosA);
                    vec2 rainCoord = rot * coord * vec2(3.8, 1.0);
                    float dist = length(rainCoord);
                    if (dist > 0.5) discard;
                    float streak = (0.5 - dist) * 2.0;
                    gl_FragColor = uParticleColor * vec4(1.0, 1.0, 1.0, vAlpha * streak);
                } else if (uParticleType == 2) {
                    float dist = length(coord);
                    if (dist > 0.5) discard;
                    float edge = smoothstep(0.5, 0.1, dist);
                    gl_FragColor = uParticleColor * vec4(1.0, 1.0, 1.0, vAlpha * edge);
                } else if (uParticleType == 3) {
                    float dist = length(coord);
                    if (dist > 0.5) discard;
                    float gaussian = exp(-dist * dist * 10.0);
                    gl_FragColor = uParticleColor * vec4(1.0, 1.0, 1.0, vAlpha * gaussian);
                } else {
                    float dist = length(coord);
                    if (dist > 0.5) discard;
                    float glow = (0.5 - dist) * 2.0;
                    gl_FragColor = uParticleColor * vec4(1.0, 1.0, 1.0, vAlpha * glow);
                }
            }
        """.trimIndent()

        val pVertexShader = loadShader(GLES20.GL_VERTEX_SHADER, particleVertexShaderCode)
        val pFragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, particleFragmentShaderCode)

        particleProgramId = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, pVertexShader)
            GLES20.glAttachShader(it, pFragmentShader)
            GLES20.glLinkProgram(it)
        }

        particlePosHandle = GLES20.glGetAttribLocation(particleProgramId, "aParticlePos")
        particleParamHandle = GLES20.glGetAttribLocation(particleProgramId, "aParticleParam")
        particleMvpHandle = GLES20.glGetUniformLocation(particleProgramId, "uMVPMatrix")
        particleTimeHandle = GLES20.glGetUniformLocation(particleProgramId, "uTime")
        particleTypeHandle = GLES20.glGetUniformLocation(particleProgramId, "uParticleType")
        particleWindHandle = GLES20.glGetUniformLocation(particleProgramId, "uWind")
        particleWindSlantHandle = GLES20.glGetUniformLocation(particleProgramId, "uWindSlant")
        particleColorHandle = GLES20.glGetUniformLocation(particleProgramId, "uParticleColor")

        // 4. Texture Setup
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.toFloat().coerceAtLeast(1.0f)
        Matrix.perspectiveM(projectionMatrix, 0, 42f, ratio, 1f, 20f)
    }

    fun onDrawFrame() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Smoothly interpolate angleY towards targetAngleY if set
        if (kotlin.math.abs(targetAngleY - angleY) > 0.1f) {
            angleY += (targetAngleY - angleY) * 0.10f
        }

        // Upload any pending bitmap
        pendingBitmap?.let { bmp ->
            if (!bmp.isRecycled) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                isTextureLoaded = true
                pendingBitmap = null
            }
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            0.0f, 2.7f, 3.9f,
            0.0f, 0.35f, 0.0f,
            0.0f, 1.0f, 0.0f
        )

        Matrix.multiplyMM(vPMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, angleX, 1.0f, 0.0f, 0.0f)
        Matrix.rotateM(modelMatrix, 0, angleY, 0.0f, 1.0f, 0.0f)

        Matrix.multiplyMM(mvpMatrix, 0, vPMatrix, 0, modelMatrix, 0)

        // --- STAGE 1: Render Pedestal Base & Surface ---
        GLES20.glUseProgram(groundProgramId)
        GLES20.glUniformMatrix4fv(groundMvpHandle, 1, false, mvpMatrix, 0)

        // 1A. Draw Pedestal Chamfered Base
        GLES20.glEnableVertexAttribArray(groundPosHandle)
        GLES20.glVertexAttribPointer(groundPosHandle, 3, GLES20.GL_FLOAT, false, 0, baseVertexBuffer)
        GLES20.glDisableVertexAttribArray(groundTexCoordHandle)
        GLES20.glUniform4f(groundTintHandle, tintR * 0.22f, tintG * 0.26f, tintB * 0.34f, 0.98f)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, baseIndices.size, GLES20.GL_UNSIGNED_SHORT, baseIndexBuffer)

        // 1B. Draw Textured Diorama Top Ground Face
        if (isTextureLoaded) {
            GLES20.glUniform4f(groundTintHandle, tintR, tintG, tintB, tintA)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1i(groundTextureHandle, 0)

            GLES20.glVertexAttribPointer(groundPosHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(groundPosHandle)

            GLES20.glEnableVertexAttribArray(groundTexCoordHandle)
            GLES20.glVertexAttribPointer(groundTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texBuffer)

            GLES20.glDrawElements(GLES20.GL_TRIANGLES, topIndices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

            GLES20.glDisableVertexAttribArray(groundPosHandle)
            GLES20.glDisableVertexAttribArray(groundTexCoordHandle)
        } else {
            // Draw clean stone plaza top if texture hasn't been uploaded yet
            val plazaTint = if (isDayTime) {
                floatArrayOf(0.78f, 0.82f, 0.88f, 1.0f)
            } else {
                floatArrayOf(0.24f, 0.30f, 0.42f, 1.0f)
            }
            GLES20.glUniform4f(groundTintHandle, plazaTint[0], plazaTint[1], plazaTint[2], plazaTint[3])
            GLES20.glVertexAttribPointer(groundPosHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(groundPosHandle)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, topIndices.size, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
            GLES20.glDisableVertexAttribArray(groundPosHandle)
        }

        // --- STAGE 2: Render True 3D Landmark & Building Cluster in Full 3D Geometry ---
        val vBuf = buildingVertexBuffer
        val nBuf = buildingNormalBuffer
        val cBuf = buildingColorBuffer
        if (vBuf != null && nBuf != null && cBuf != null && buildingVertexCount > 0) {
            GLES20.glUseProgram(buildingProgramId)
            GLES20.glUniformMatrix4fv(bldgMvpHandle, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(bldgTintHandle, tintR, tintG, tintB, tintA)

            // Directional light vector pointing down and across
            GLES20.glUniform3f(bldgLightDirHandle, 0.55f, 0.80f, 0.35f)

            GLES20.glEnableVertexAttribArray(bldgPosHandle)
            GLES20.glVertexAttribPointer(bldgPosHandle, 3, GLES20.GL_FLOAT, false, 0, vBuf)

            GLES20.glEnableVertexAttribArray(bldgNormalHandle)
            GLES20.glVertexAttribPointer(bldgNormalHandle, 3, GLES20.GL_FLOAT, false, 0, nBuf)

            GLES20.glEnableVertexAttribArray(bldgColorHandle)
            GLES20.glVertexAttribPointer(bldgColorHandle, 4, GLES20.GL_FLOAT, false, 0, cBuf)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, buildingVertexCount)

            GLES20.glDisableVertexAttribArray(bldgPosHandle)
            GLES20.glDisableVertexAttribArray(bldgNormalHandle)
            GLES20.glDisableVertexAttribArray(bldgColorHandle)
        }

        // --- STAGE 3: Render 3D Weather Particles with Real-Time Wind Physics ---
        val currentTimeSec = (SystemClock.uptimeMillis() - startTime) / 1000.0f

        GLES20.glUseProgram(particleProgramId)
        GLES20.glUniformMatrix4fv(particleMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(particleTimeHandle, currentTimeSec)
        GLES20.glUniform1i(particleTypeHandle, weatherType)
        GLES20.glUniform2f(particleWindHandle, windVectorX, windVectorZ)
        GLES20.glUniform1f(particleWindSlantHandle, windSlantAngle)
        GLES20.glUniform4f(particleColorHandle, particleColorR, particleColorG, particleColorB, particleColorA)

        GLES20.glDepthMask(false)

        GLES20.glEnableVertexAttribArray(particlePosHandle)
        GLES20.glVertexAttribPointer(particlePosHandle, 3, GLES20.GL_FLOAT, false, 0, particlePositionBuffer)

        GLES20.glEnableVertexAttribArray(particleParamHandle)
        GLES20.glVertexAttribPointer(particleParamHandle, 3, GLES20.GL_FLOAT, false, 0, particleParamBuffer)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, PARTICLE_COUNT)

        GLES20.glDisableVertexAttribArray(particlePosHandle)
        GLES20.glDisableVertexAttribArray(particleParamHandle)

        GLES20.glDepthMask(true)
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
        }
    }
}
