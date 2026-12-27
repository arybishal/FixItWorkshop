package com.arybishal.fixitworkshop

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/**
 * True 3D renderer (OpenGL ES 2.0): the object, its overlapping parts and
 * screws are real cuboid/cylinder/sphere geometry with a perspective
 * camera, diffuse lighting and depth. Screws pop toward the camera and fly
 * to boxes/tray; parts fall with gravity + rotation; on win the parts fly
 * back restored with confetti.
 */

data class FlySpec(
    val screwId: Int, val color: ScrewColor,
    val from: FloatArray, val to: FloatArray,
    val delayMs: Long, val durMs: Long = 380
)

data class BoxSlide(val index: Int, val oldColor: ScrewColor, val newColor: ScrewColor?, val delayMs: Long)

data class AnimPlan(
    val flying: List<FlySpec>,
    val fallingParts: List<Pair<Int, Long>>, // partId to delayMs
    val boxSlides: List<BoxSlide>,
    val hiddenScrewIds: Set<Int>,
    val totalMs: Long,
    val onDone: () -> Unit
)

private class Mesh(positions: FloatArray, normals: FloatArray, indices: ShortArray) {
    val posBuf: FloatBuffer = ByteBuffer.allocateDirect(positions.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(positions); position(0) }
    val normBuf: FloatBuffer = ByteBuffer.allocateDirect(normals.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(normals); position(0) }
    val idxBuf: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(indices); position(0) }
    val count = indices.size
}

private fun boxMesh(): Mesh {
    // unit cube centred at origin, per-face normals
    val faces = arrayOf(
        // normal, 4 corners
        floatArrayOf(0f, 0f, 1f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f),
        floatArrayOf(0f, 0f, -1f, 0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f),
        floatArrayOf(1f, 0f, 0f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f),
        floatArrayOf(-1f, 0f, 0f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f),
        floatArrayOf(0f, 1f, 0f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f),
        floatArrayOf(0f, -1f, 0f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f)
    )
    val pos = mutableListOf<Float>(); val nor = mutableListOf<Float>(); val idx = mutableListOf<Short>()
    faces.forEachIndexed { fi, f ->
        for (v in 0 until 4) {
            pos.addAll(listOf(f[3 + v * 3], f[4 + v * 3], f[5 + v * 3]))
            nor.addAll(listOf(f[0], f[1], f[2]))
        }
        val b = (fi * 4).toShort()
        idx.addAll(listOf(b, (b + 1).toShort(), (b + 2).toShort(), b, (b + 2).toShort(), (b + 3).toShort()))
    }
    return Mesh(pos.toFloatArray(), nor.toFloatArray(), idx.toShortArray())
}

private fun cylinderMesh(segments: Int): Mesh {
    // radius 0.5, height 1, axis Y, capped
    val pos = mutableListOf<Float>(); val nor = mutableListOf<Float>(); val idx = mutableListOf<Short>()
    var base = 0
    for (i in 0 until segments) {
        val a0 = i * 2 * PI / segments; val a1 = (i + 1) * 2 * PI / segments
        val x0 = (cos(a0) * 0.5).toFloat(); val z0 = (sin(a0) * 0.5).toFloat()
        val x1 = (cos(a1) * 0.5).toFloat(); val z1 = (sin(a1) * 0.5).toFloat()
        // side quad
        pos.addAll(listOf(x0, -0.5f, z0, x1, -0.5f, z1, x1, 0.5f, z1, x0, 0.5f, z0))
        nor.addAll(listOf(x0 * 2, 0f, z0 * 2, x1 * 2, 0f, z1 * 2, x1 * 2, 0f, z1 * 2, x0 * 2, 0f, z0 * 2))
        idx.addAll(listOf(base.toShort(), (base + 1).toShort(), (base + 2).toShort(),
            base.toShort(), (base + 2).toShort(), (base + 3).toShort()))
        base += 4
        // top cap triangle
        pos.addAll(listOf(0f, 0.5f, 0f, x0, 0.5f, z0, x1, 0.5f, z1))
        nor.addAll(listOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f))
        idx.addAll(listOf(base.toShort(), (base + 2).toShort(), (base + 1).toShort()))
        base += 3
        // bottom cap
        pos.addAll(listOf(0f, -0.5f, 0f, x1, -0.5f, z1, x0, -0.5f, z0))
        nor.addAll(listOf(0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f))
        idx.addAll(listOf(base.toShort(), (base + 2).toShort(), (base + 1).toShort()))
        base += 3
    }
    return Mesh(pos.toFloatArray(), nor.toFloatArray(), idx.toShortArray())
}

private fun sphereMesh(lat: Int = 12, lon: Int = 16): Mesh {
    val pos = mutableListOf<Float>(); val nor = mutableListOf<Float>(); val idx = mutableListOf<Short>()
    for (i in 0..lat) {
        val theta = i * PI / lat
        for (j in 0..lon) {
            val phi = j * 2 * PI / lon
            val x = (sin(theta) * cos(phi) * 0.5).toFloat()
            val y = (cos(theta) * 0.5).toFloat()
            val z = (sin(theta) * sin(phi) * 0.5).toFloat()
            pos.addAll(listOf(x, y, z)); nor.addAll(listOf(x * 2, y * 2, z * 2))
        }
    }
    for (i in 0 until lat) for (j in 0 until lon) {
        val a = i * (lon + 1) + j; val b = a + lon + 1
        idx.addAll(listOf(a.toShort(), b.toShort(), (a + 1).toShort(),
            (a + 1).toShort(), b.toShort(), (b + 1).toShort()))
    }
    return Mesh(pos.toFloatArray(), nor.toFloatArray(), idx.toShortArray())
}

/** Rounded unit box: subdivided cube projected onto a rounded-box shape. */
private fun roundedBoxMesh(n: Int = 7, radius: Float = 0.20f): Mesh {
    val pos = mutableListOf<Float>(); val nor = mutableListOf<Float>(); val idx = mutableListOf<Short>()
    val inner = 0.5f - radius
    // six faces, each an (n+1)x(n+1) grid
    val faces = arrayOf(
        Triple(floatArrayOf(0f, 0f, 1f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 1f, 0f)),
        Triple(floatArrayOf(0f, 0f, -1f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f)),
        Triple(floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, -1f), floatArrayOf(0f, 1f, 0f)),
        Triple(floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 1f, 0f)),
        Triple(floatArrayOf(0f, 1f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, -1f)),
        Triple(floatArrayOf(0f, -1f, 0f), floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 0f, 1f))
    )
    for ((normal, u, v) in faces) {
        val base = pos.size / 3
        for (j in 0..n) for (i in 0..n) {
            val a = -0.5f + i.toFloat() / n
            val b = -0.5f + j.toFloat() / n
            val px = normal[0] * 0.5f + u[0] * a + v[0] * b
            val py = normal[1] * 0.5f + u[1] * a + v[1] * b
            val pz = normal[2] * 0.5f + u[2] * a + v[2] * b
            val cx = px.coerceIn(-inner, inner)
            val cy = py.coerceIn(-inner, inner)
            val cz = pz.coerceIn(-inner, inner)
            var dx = px - cx; var dy = py - cy; var dz = pz - cz
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-6f) { dx = normal[0]; dy = normal[1]; dz = normal[2] }
            else { dx /= len; dy /= len; dz /= len }
            pos.addAll(listOf(cx + dx * radius, cy + dy * radius, cz + dz * radius))
            nor.addAll(listOf(dx, dy, dz))
        }
        for (j in 0 until n) for (i in 0 until n) {
            val a = base + j * (n + 1) + i; val b2 = a + 1; val c = a + n + 1; val d = c + 1
            idx.addAll(listOf(a.toShort(), b2.toShort(), c.toShort(),
                b2.toShort(), d.toShort(), c.toShort()))
        }
    }
    return Mesh(pos.toFloatArray(), nor.toFloatArray(), idx.toShortArray())
}

class GameRenderer : GLSurfaceView.Renderer {
    enum class Mode { GAME, HOME }
    @Volatile var mode: Mode = Mode.HOME
    @Volatile var heroLevel: LevelDef? = null
    @Volatile var zoom: Float = 1f
    @Volatile var darkTheme: Boolean = false
    @Volatile var showSymbols: Boolean = true
    @Volatile var screwStyle: Int = 0 // 0 classic chunky, 1 threaded
    @Volatile var themeId: Int = 0 // 0 cozy, 1 night, 2 garden
    @Volatile var engine: Engine? = null
    @Volatile var tutorialScrewId: Int = -1
    @Volatile var hammerMode: Boolean = false
    @Volatile var celebrating: Boolean = false
    @Volatile var dimmed: Boolean = false
    @Volatile var projectedScrews: Map<Int, FloatArray> = emptyMap() // id -> [px, py]
    @Volatile var viewW = 1; @Volatile var viewH = 1

    private var anim: AnimPlan? = null
    private var animStart = 0L
    private var shakeId = -1; private var shakeStart = 0L
    private var pulseStart = 0L
    private var restored = 0f
    private var celebrateStart = 0L
    private var lastFrame = 0L

    private data class Confetti(var x: Float, var y: Float, var z: Float,
                                var vx: Float, var vy: Float, var rot: Float,
                                var vr: Float, val rgb: Int)
    private val confetti = mutableListOf<Confetti>()

    fun playAnim(plan: AnimPlan) { anim = plan; animStart = System.currentTimeMillis() }
    fun shake(screwId: Int) { shakeId = screwId; shakeStart = System.currentTimeMillis() }
    fun pulseScrews() { pulseStart = System.currentTimeMillis() }
    fun resetScene() {
        anim = null; celebrating = false; restored = 0f; confetti.clear(); dimmed = false
    }
    fun startCelebration() {
        celebrating = true; celebrateStart = System.currentTimeMillis()
        confetti.clear()
        val colors = ScrewColor.values().map { it.rgb } + listOf(0xFFD54F, 0xFFFFFF)
        val rnd = java.util.Random()
        repeat(130) {
            confetti.add(Confetti(
                (rnd.nextFloat() - 0.5f) * 5f, 3.5f + rnd.nextFloat() * 2f,
                0.6f + rnd.nextFloat() * 1.2f,
                (rnd.nextFloat() - 0.5f) * 0.7f, -0.6f - rnd.nextFloat() * 0.9f,
                rnd.nextFloat() * 360f, (rnd.nextFloat() - 0.5f) * 540f,
                colors[rnd.nextInt(colors.size)]))
        }
    }

    // GL handles
    private var program = 0
    private var aPos = 0; private var aNorm = 0
    private var uMvp = 0; private var uModel = 0; private var uColor = 0
    private var uAlpha = 0; private var uEmissive = 0; private var uStripe = 0
    private var uPattern = 0; private var uScale = 0; private var uGloss = 0
    private lateinit var box: Mesh
    private lateinit var cyl: Mesh
    private lateinit var cyl3: Mesh
    private lateinit var sphere: Mesh
    private lateinit var rbox: Mesh

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val scene = FloatArray(16)
    private var sceneScale = 0.75f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vs = """
            attribute vec3 aPos; attribute vec3 aNorm;
            uniform mat4 uMvp; uniform mat4 uModel; uniform vec3 uScale;
            varying vec3 vNorm; varying vec3 vLocal;
            void main(){
              gl_Position = uMvp * vec4(aPos,1.0);
              vNorm = normalize(mat3(uModel) * aNorm);
              vLocal = aPos * uScale;
            }""".trimIndent()
        val fs = """
            precision mediump float;
            uniform vec4 uColor; uniform float uEmissive;
            uniform float uStripe; uniform float uPattern; uniform float uGloss;
            varying vec3 vNorm; varying vec3 vLocal;
            void main(){
              vec3 n = normalize(vNorm);
              vec3 lightDir = normalize(vec3(-0.35, 0.75, 0.85));
              float diff = max(dot(n, lightDir), 0.0);
              float shade = 0.50 + 0.58 * diff;
              vec3 col = uColor.rgb * shade;
              // saturation boost for juicy casual-game colours
              float lum = dot(col, vec3(0.299, 0.587, 0.114));
              col = mix(vec3(lum), col, 1.18);
              // glossy specular highlight (view approx = +Z)
              vec3 hv = normalize(lightDir + vec3(0.0, 0.0, 1.0));
              float spec = pow(max(dot(n, hv), 0.0), 42.0) * uGloss;
              col += spec * vec3(1.0);
              // soft top rim light
              col += pow(max(n.y, 0.0), 3.0) * 0.10;
              if (uStripe > 0.001) {
                float s = sin(vLocal.y * 34.0 + sin(vLocal.x * 5.0) * 1.6);
                col *= 1.0 + uStripe * s;
              }
              if (uPattern > 0.5) {
                vec2 g = abs(fract(vLocal.xy * 1.7) - 0.5);
                float dot_ = smoothstep(0.10, 0.07, length(g));
                col *= 1.0 - 0.35 * dot_;
              }
              col = mix(col, uColor.rgb, uEmissive);
              gl_FragColor = vec4(col, uColor.a);
            }""".trimIndent()
        fun shader(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src); GLES20.glCompileShader(s)
            return s
        }
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(program)
        GLES20.glUseProgram(program)
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")
        uStripe = GLES20.glGetUniformLocation(program, "uStripe")
        uPattern = GLES20.glGetUniformLocation(program, "uPattern")
        uScale = GLES20.glGetUniformLocation(program, "uScale")
        uGloss = GLES20.glGetUniformLocation(program, "uGloss")
        box = boxMesh(); cyl = cylinderMesh(24); cyl3 = cylinderMesh(3); sphere = sphereMesh()
        rbox = roundedBoxMesh()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width; viewH = height
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height
        Matrix.perspectiveM(proj, 0, 40f, aspect, 1f, 40f)
        Matrix.setLookAtM(view, 0, 1.15f, 0.85f, 10.9f, 0f, 0.05f, 0f, 0f, 1f, 0f)
        val visH = 2f * tan(Math.toRadians(20.0)).toFloat() * 11f
        val visW = visH * aspect
        sceneScale = min(visW / 5.9f, visH / 9.6f)
    }

    private fun rgb(c: Int, alpha: Float = 1f): FloatArray = floatArrayOf(
        ((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, alpha)

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        fun ch(c: Int, s: Int) = ((c shr s) and 0xFF)
        val r = (ch(a, 16) + (ch(b, 16) - ch(a, 16)) * t).toInt()
        val g = (ch(a, 8) + (ch(b, 8) - ch(a, 8)) * t).toInt()
        val bl = (ch(a, 0) + (ch(b, 0) - ch(a, 0)) * t).toInt()
        return (r shl 16) or (g shl 8) or bl
    }

    private fun darken(c: Int, f: Float): Int {
        val r = (((c shr 16) and 0xFF) * f).toInt()
        val g = (((c shr 8) and 0xFF) * f).toInt()
        val b = ((c and 0xFF) * f).toInt()
        return (r shl 16) or (g shl 8) or b
    }

    /** Draw a mesh with model transform. All angles degrees. */
    private fun draw(mesh: Mesh, x: Float, y: Float, z: Float,
                     sx: Float, sy: Float, sz: Float,
                     rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f,
                     color: Int, alpha: Float = 1f, emissive: Float = 0f,
                     stripe: Float = 0f, pattern: Float = 0f, gloss: Float = 0.25f) {
        val model = FloatArray(16)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(model, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(model, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(model, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, sx, sy, sz)
        val mvp = FloatArray(16)
        val tmp = FloatArray(16)
        Matrix.multiplyMM(tmp, 0, scene, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, view, 0, tmp, 0)
        Matrix.multiplyMM(tmp, 0, proj, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, tmp, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        val c = rgb(color, alpha)
        if (dimmed) { c[0] *= 0.55f; c[1] *= 0.55f; c[2] *= 0.55f }
        GLES20.glUniform4fv(uColor, 1, c, 0)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glUniform1f(uStripe, stripe)
        GLES20.glUniform1f(uPattern, pattern)
        GLES20.glUniform3f(uScale, sx, sy, sz)
        GLES20.glUniform1f(uGloss, gloss)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, mesh.posBuf)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, 0, mesh.normBuf)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.count, GLES20.GL_UNSIGNED_SHORT, mesh.idxBuf)
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
    }

    private fun project(x: Float, y: Float, z: Float): FloatArray {
        val m = FloatArray(16); val tmp = FloatArray(16)
        Matrix.multiplyMM(tmp, 0, view, 0, scene, 0)
        Matrix.multiplyMM(m, 0, proj, 0, tmp, 0)
        val v = floatArrayOf(x, y, z, 1f); val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, m, 0, v, 0)
        val ndcX = out[0] / out[3]; val ndcY = out[1] / out[3]
        return floatArrayOf((ndcX + 1f) / 2f * viewW, (1f - ndcY) / 2f * viewH)
    }

    fun boxCenter(index: Int, total: Int): FloatArray {
        val spacing = 1.5f
        return floatArrayOf((index - (total - 1) / 2f) * spacing, 3.42f, 0.55f)
    }
    fun boxSlotPos(index: Int, total: Int, slot: Int): FloatArray {
        val c = boxCenter(index, total)
        return floatArrayOf(c[0] + (slot - 1) * 0.37f, c[1] + 0.08f, c[2] + 0.38f)
    }
    fun traySlotPos(index: Int, capacity: Int): FloatArray {
        val spacing = min(0.74f, 4.9f / capacity)
        return floatArrayOf((index - (capacity - 1) / 2f) * spacing, -3.42f, 0.85f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.currentTimeMillis()
        val dt = if (lastFrame == 0L) 0.016f else min(0.05f, (now - lastFrame) / 1000f)
        lastFrame = now
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // scene transform: scale to fit, user zoom, HUD offset
        Matrix.setIdentityM(scene, 0)
        if (mode == Mode.HOME) {
            // hero object sits on the podium of the home artwork
            Matrix.translateM(scene, 0, 0f, -sceneScale * 0.15f, 0f)
            Matrix.scaleM(scene, 0, sceneScale * 0.92f, sceneScale * 0.92f, sceneScale * 0.92f)
            drawHomeHero(now)
            return
        }
        Matrix.translateM(scene, 0, 0f, sceneScale * 0.62f, 0f)
        Matrix.scaleM(scene, 0, sceneScale * zoom, sceneScale * zoom, sceneScale * zoom)
        if (celebrating) {
            val t = (now - celebrateStart) / 1000f
            restored = min(1f, t / 0.9f)
            Matrix.rotateM(scene, 0, sin(t * 1.6f) * 7f, 0f, 1f, 0f)
        }

        drawGameBackground(now)
        val e = engine ?: return
        val level = e.level
        val plan = anim
        val animT = if (plan != null) now - animStart else 0L

        // ---- parts ----
        val fallingNow = plan?.fallingParts?.toMap() ?: emptyMap()
        for (p in level.parts.sortedBy { it.z }) {
            val isFallen = p.id in e.fallenParts
            val fallDelay = fallingNow[p.id]
            var x = p.x; var y = p.y; var z = p.z
            var rotX = 0f; var rotZ = p.rotZ; var alpha = 1f
            when {
                celebrating && isFallen -> {
                    // fly back restored
                    val t = easeOut(min(1f, restored * 1.15f))
                    y = p.y - (1f - t) * 4.5f
                    z = p.z + (1f - t) * 1.5f
                    rotX = (1f - t) * 160f
                    rotZ = p.rotZ + (1f - t) * 40f
                    alpha = 0.25f + 0.75f * t
                }
                fallDelay != null -> {
                    val t = max(0f, (animT - fallDelay) / 1000f)
                    y = p.y - 4.6f * t * t - 0.4f * t
                    z = p.z + 1.1f * t
                    rotX = t * 210f
                    rotZ = p.rotZ + t * 55f
                    alpha = max(0f, 1f - t * 1.15f)
                    if (alpha <= 0.01f) continue
                }
                isFallen -> continue
            }
            val color = lerpColor(p.wornRgb, p.restoredRgb, if (celebrating) restored else 0f)
            val mesh = when (p.shape) {
                PartDef.Shape.BOX -> rbox
                PartDef.Shape.CYLINDER_Y -> cyl
                PartDef.Shape.SPHERE -> sphere
            }
            val depth = max(p.d * 1.45f, 0.34f)
            draw(mesh, x, y, z, p.w, p.h, depth, rotX = rotX, rotZ = rotZ,
                color = color, alpha = alpha, stripe = 0.035f, gloss = 0.38f)
            // glossy front inset panel (chunky toy look) on flat parts
            if (p.shape == PartDef.Shape.BOX && p.w > 0.55f && p.h > 0.42f && alpha > 0.5f) {
                draw(rbox, x, y, z + depth / 2f - 0.015f,
                    p.w * 0.90f, p.h * 0.82f, 0.07f, rotX = rotX, rotZ = rotZ,
                    color = lerpColor(color, 0xFFFFFF, 0.13f), alpha = alpha, gloss = 0.55f)
            }
        }

        // ---- screws on object ----
        // Covered screws are drawn in a second pass with depth test off,
        // dimmed with a dark ring, so players can see what is blocked
        // (and the hammer can target them) instead of them vanishing
        // behind the covering panel.
        val projected = HashMap<Int, FloatArray>()
        val pulseAge = now - pulseStart
        val coveredToDraw = mutableListOf<Triple<ScrewDef, FloatArray, Float>>()
        for (s in level.screws) {
            if (s.id !in e.remaining) continue
            if (plan != null && s.id in plan.hiddenScrewIds) continue
            val pos = level.screwPos(s)
            var sx = pos[0]; val sy = pos[1]; var sz = pos[2]
            if (s.id == shakeId) {
                val t = (now - shakeStart) / 1000f
                if (t < 0.45f) sx += sin(t * 55f) * 0.045f * (1f - t / 0.45f)
            }
            var scale = 1f
            if (pulseAge in 0..600) scale = 1f + 0.18f * sin(pulseAge / 600f * PI).toFloat()
            val covered = e.isCovered(s.id)
            if (covered && !celebrating) {
                coveredToDraw.add(Triple(s, floatArrayOf(sx, sy, sz), scale))
            } else {
                drawScrew(sx, sy, sz, e.colorOf(s.id), scale, covered,
                    highlight = (s.id == tutorialScrewId) || hammerMode, now = now)
            }
            projected[s.id] = project(sx, sy, sz)
        }
        if (coveredToDraw.isNotEmpty()) {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            for ((s, pos, scale) in coveredToDraw) {
                drawScrew(pos[0], pos[1], pos[2], e.colorOf(s.id), scale * 0.92f, true,
                    highlight = hammerMode, now = now)
            }
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        }
        projectedScrews = projected

        // ---- boxes + tray (visual state reconciled with animation) ----
        drawBoxesAndTray(e, plan, animT, now)

        // ---- flying screws ----
        if (plan != null) {
            for (f in plan.flying) {
                val t = (animT - f.delayMs).toFloat() / f.durMs
                if (t < 0f) continue
                if (t >= 1f) {
                    drawScrew(f.to[0], f.to[1], f.to[2], f.color, 0.92f, false, false, now)
                } else {
                    val e1 = easeInOut(t)
                    // pop toward camera first, then arc to target
                    val pop = sin(min(1f, t * 1.6f) * PI).toFloat()
                    val x = f.from[0] + (f.to[0] - f.from[0]) * e1
                    val y = f.from[1] + (f.to[1] - f.from[1]) * e1 + sin(t * PI).toFloat() * 0.55f
                    val z = f.from[2] + (f.to[2] - f.from[2]) * e1 + pop * 1.15f
                    drawScrew(x, y, z, f.color, 1f + pop * 0.35f, false, false, now,
                        spin = t * 540f)
                }
            }
            if (animT >= plan.totalMs) {
                val done = plan.onDone
                anim = null
                done()
            }
        }

        // ---- confetti ----
        if (celebrating && confetti.isNotEmpty()) {
            val iter = confetti.iterator()
            while (iter.hasNext()) {
                val c = iter.next()
                c.x += c.vx * dt; c.y += c.vy * dt; c.rot += c.vr * dt
                c.vy -= 0.35f * dt
                if (c.y < -4.4f) { iter.remove(); continue }
                draw(box, c.x, c.y, c.z, 0.13f, 0.2f, 0.02f,
                    rotX = c.rot, rotZ = c.rot * 0.7f, color = c.rgb, emissive = 0.35f)
            }
        }
    }

    private fun drawBoxesAndTray(e: Engine, plan: AnimPlan?, animT: Long, now: Long) {
        // Visual boxes: start from engine; apply slides in progress.
        data class VBox(val color: ScrewColor, val count: Int, val dx: Float, val dy: Float, val alpha: Float)
        val vboxes = e.openBoxes.map { VBox(it.color, it.count, 0f, 0f, 1f) }.toMutableList()
        if (plan != null) {
            for (slide in plan.boxSlides) {
                val t = (animT - slide.delayMs).toFloat() / 420f
                if (t < 0f || slide.index >= vboxes.size) continue
                if (t < 0.5f) {
                    // old box slides down-left and fades
                    val k = t * 2f
                    vboxes[slide.index] = VBox(slide.oldColor, 3, -k * 1.6f, -k * 0.9f, 1f - k * 0.7f)
                } else if (slide.newColor != null) {
                    val k = (t - 0.5f) * 2f
                    vboxes[slide.index] = VBox(slide.newColor, 0, (1f - k) * 1.6f, (1f - k) * 0.5f, k)
                } else {
                    vboxes[slide.index] = VBox(slide.oldColor, 3, -2f, -1f, 0f)
                }
            }
        }
        val total = max(2, vboxes.size)
        vboxes.forEachIndexed { i, vb ->
            if (vb.alpha <= 0.02f) return@forEachIndexed
            val c = boxCenter(i, total)
            drawOpenBox(c[0] + vb.dx, c[1] + vb.dy, c[2], vb.color, vb.alpha)
            for (slot in 0 until min(3, vb.count)) {
                val sp = boxSlotPos(i, total, slot)
                // skip slot if a flying screw is landing there (drawn by fly anim)
                val landing = plan?.flying?.any {
                    abs(it.to[0] - sp[0]) < 0.01f && abs(it.to[1] - sp[1]) < 0.01f
                } ?: false
                if (!landing) drawScrew(sp[0] + vb.dx, sp[1] + vb.dy, sp[2], vb.color, 0.92f, false, false, now)
            }
        }

        // Tray: chunky pill with ring slots
        val cap = e.trayCapacity
        val spacing = min(0.74f, 4.9f / cap)
        val trayW = cap * spacing + 0.55f
        draw(rbox, 0f, -3.50f, 0.38f, trayW, 0.72f, 0.55f, color = 0x2E6BD8, gloss = 0.5f)
        draw(rbox, 0f, -3.44f, 0.58f, trayW - 0.16f, 0.54f, 0.30f, color = 0x4A90F0, gloss = 0.55f)
        for (i in 0 until cap) {
            val x = (i - (cap - 1) / 2f) * spacing
            val filled = i < e.tray.size
            draw(cyl, x, -3.42f, 0.72f, 0.46f, 0.06f, 0.46f, rotX = 90f,
                color = if (filled) 0xBFD9F5 else 0xDCEBFC, gloss = 0.5f)
            draw(cyl, x, -3.42f, 0.75f, 0.34f, 0.06f, 0.34f, rotX = 90f,
                color = 0x24406E, gloss = 0.1f)
        }
        e.tray.forEachIndexed { i, item ->
            if (plan != null && item.screwId in plan.hiddenScrewIds) return@forEachIndexed
            val sp = traySlotPos(i, cap)
            drawScrew(sp[0], sp[1], sp[2], item.color, 0.95f, false, false, now)
        }
    }

    private fun drawOpenBox(x: Float, y: Float, z: Float, color: ScrewColor, alpha: Float) {
        val c = color.rgb; val dark = darken(c, 0.72f)
        // chunky white container with coloured rim, handle and 3 dark holes
        draw(rbox, x, y - 0.06f, z - 0.10f, 1.34f, 1.02f, 0.62f,
            color = 0xF4F7FC, alpha = alpha, gloss = 0.5f)
        draw(rbox, x, y - 0.52f, z - 0.06f, 1.38f, 0.20f, 0.66f,
            color = 0xC9D4E4, alpha = alpha, gloss = 0.4f) // base shadow band
        draw(rbox, x, y + 0.02f, z + 0.24f, 1.16f, 0.84f, 0.10f,
            color = 0xFFFFFF, alpha = alpha, gloss = 0.6f) // front face
        // coloured rim frame
        draw(rbox, x, y + 0.47f, z + 0.20f, 1.30f, 0.15f, 0.30f, color = c, alpha = alpha, gloss = 0.6f)
        draw(rbox, x - 0.62f, y + 0.02f, z + 0.20f, 0.13f, 0.92f, 0.30f, color = c, alpha = alpha, gloss = 0.6f)
        draw(rbox, x + 0.62f, y + 0.02f, z + 0.20f, 0.13f, 0.92f, 0.30f, color = c, alpha = alpha, gloss = 0.6f)
        draw(rbox, x, y - 0.43f, z + 0.20f, 1.30f, 0.15f, 0.30f, color = dark, alpha = alpha, gloss = 0.5f)
        // handle on top
        draw(cyl, x, y + 0.62f, z, 0.55f, 0.10f, 0.16f, rotZ = 90f, color = 0x8FA3BC, alpha = alpha, gloss = 0.6f)
        // 3 dark holes (slots) — screws land on these
        for (slot in 0 until 3) {
            val hx = x + (slot - 1) * 0.37f
            draw(cyl, hx, y + 0.08f, z + 0.30f, 0.30f, 0.05f, 0.30f, rotX = 90f,
                color = 0x2A3444, alpha = alpha, gloss = 0.1f)
            draw(cyl, hx, y + 0.08f, z + 0.315f, 0.22f, 0.05f, 0.22f, rotX = 90f,
                color = 0x141C28, alpha = alpha, gloss = 0f)
        }
        // symbol badge bottom centre
        draw(cyl, x, y - 0.30f, z + 0.31f, 0.30f, 0.05f, 0.30f, rotX = 90f,
            color = c, alpha = alpha, gloss = 0.6f)
        if (showSymbols) drawSymbol(x, y - 0.30f, z + 0.35f, color, 0.085f, alpha)
    }

    private fun drawScrew(x: Float, y: Float, z: Float, color: ScrewColor,
                          scale: Float, covered: Boolean, highlight: Boolean,
                          now: Long, spin: Float = 0f) {
        val r = 0.205f * scale
        if (highlight) {
            val pulse = 1f + 0.16f * sin(now / 160.0).toFloat()
            draw(cyl, x, y, z - 0.05f, r * 2.8f * pulse, 0.03f, r * 2.8f * pulse,
                rotX = 90f, color = 0xFFD54F, alpha = 0.55f, emissive = 0.7f, gloss = 0f)
        }
        if (covered) {
            draw(cyl, x, y, z - 0.04f, r * 2.5f, 0.025f, r * 2.5f,
                rotX = 90f, color = 0x1E1E1E, alpha = 0.5f, gloss = 0f)
        }
        val headColor = if (covered) darken(color.rgb, 0.5f) else color.rgb
        // threaded shaft behind head (stacked rings)
        val shaftC = if (covered) darken(color.rgb, 0.42f) else darken(color.rgb, 0.80f)
        val rings = if (screwStyle == 1) 5 else 3
        for (i in 0 until rings) {
            val rr = r * (1.05f - i * (if (screwStyle == 1) 0.11f else 0.16f))
            draw(cyl, x, y, z - (0.10f + i * 0.085f) * scale,
                rr, 0.075f * scale, rr,
                rotX = 90f, color = shaftC, gloss = 0.45f)
        }
        // rim + domed glossy head
        draw(cyl, x, y, z - 0.02f * scale, r * 2.08f, 0.10f * scale, r * 2.08f,
            rotX = 90f, rotZ = spin, color = darken(headColor, 0.78f), gloss = 0.6f)
        draw(sphere, x, y, z + 0.015f * scale, r * 2.0f, r * 2.0f, r * 0.95f,
            rotZ = spin, color = headColor, gloss = 0.85f,
            emissive = if (covered) 0f else 0.05f)
        // cross slot (dark, inset look)
        val slotC = if (covered) 0x2E2E2E else darken(color.rgb, 0.48f)
        draw(rbox, x, y, z + r * 0.46f, r * 1.30f, r * 0.36f, 0.03f,
            rotZ = spin, color = slotC, gloss = 0.15f)
        draw(rbox, x, y, z + r * 0.46f, r * 0.36f, r * 1.30f, 0.03f,
            rotZ = spin, color = slotC, gloss = 0.15f)
        // colour-blind symbol in white at centre
        if (showSymbols) drawSymbol(x, y, z + r * 0.52f, color, r * 0.40f,
            if (covered) 0.55f else 0.95f, spin)
        // specular dot
        if (!covered) {
            draw(sphere, x - r * 0.42f, y + r * 0.48f, z + r * 0.42f,
                r * 0.55f, r * 0.34f, r * 0.18f, rotZ = -30f,
                color = 0xFFFFFF, alpha = 0.55f, emissive = 0.9f, gloss = 0f)
        }
    }

    private fun drawSymbol(x: Float, y: Float, z: Float, color: ScrewColor,
                           size: Float, alpha: Float, spin: Float = 0f) {
        val white = 0xFFFFFF
        when (color) {
            ScrewColor.RED -> { // star: two crossed bars + vertical
                draw(box, x, y, z, size * 1.7f, size * 0.42f, 0.02f, rotZ = spin, color = white, alpha = alpha, emissive = 0.8f)
                draw(box, x, y, z, size * 1.7f, size * 0.42f, 0.02f, rotZ = spin + 60f, color = white, alpha = alpha, emissive = 0.8f)
                draw(box, x, y, z, size * 1.7f, size * 0.42f, 0.02f, rotZ = spin + 120f, color = white, alpha = alpha, emissive = 0.8f)
            }
            ScrewColor.BLUE -> // circle
                draw(cyl, x, y, z, size * 1.5f, 0.025f, size * 1.5f, rotX = 90f, color = white, alpha = alpha, emissive = 0.8f)
            ScrewColor.GREEN -> // triangle
                draw(cyl3, x, y, z, size * 1.9f, 0.025f, size * 1.9f, rotX = 90f, rotZ = spin + 90f, color = white, alpha = alpha, emissive = 0.8f)
            ScrewColor.AMBER -> // square
                draw(box, x, y, z, size * 1.35f, size * 1.35f, 0.025f, rotZ = spin, color = white, alpha = alpha, emissive = 0.8f)
            ScrewColor.PURPLE -> // diamond
                draw(box, x, y, z, size * 1.35f, size * 1.35f, 0.025f, rotZ = spin + 45f, color = white, alpha = alpha, emissive = 0.8f)
            ScrewColor.TEAL -> { // heart: two lobes + point
                draw(sphere, x - size * 0.38f, y + size * 0.3f, z, size * 0.85f, size * 0.85f, 0.04f, color = white, alpha = alpha, emissive = 0.8f)
                draw(sphere, x + size * 0.38f, y + size * 0.3f, z, size * 0.85f, size * 0.85f, 0.04f, color = white, alpha = alpha, emissive = 0.8f)
                draw(box, x, y - size * 0.25f, z, size * 1.05f, size * 1.05f, 0.025f, rotZ = spin + 45f, color = white, alpha = alpha, emissive = 0.8f)
            }
        }
    }

    /** Soft light-blue gameplay backdrop with faint screw pattern + floor. */
    private fun drawGameBackground(now: Long) {
        // big backdrop (unzoomed feel: drawn in scene space, oversized)
        val bgMain = when {
            darkTheme -> 0x1B2A5E
            themeId == 1 -> 0x24366E
            themeId == 2 -> 0xB8E6B0
            else -> 0xA8D6FA
        }
        val bgTop = when {
            darkTheme -> 0x2A3E7E
            themeId == 1 -> 0x32488C
            themeId == 2 -> 0xD8F5C8
            else -> 0xBFE3FC
        }
        draw(box, 0f, 0.4f, -2.6f, 22f, 18f, 0.2f, color = bgMain, gloss = 0f)
        draw(box, 0f, 3.4f, -2.45f, 22f, 7f, 0.2f, color = bgTop, gloss = 0f)
        // faint giant screw silhouettes
        val faint = listOf(
            Triple(-3.4f, 2.2f, if (darkTheme) 0x2E4488 else 0x8FC6F2), Triple(3.5f, 1.2f, if (darkTheme) 0x354E96 else 0x9CCDF5),
            Triple(-3.6f, -1.6f, if (darkTheme) 0x354E96 else 0x9CCDF5), Triple(3.4f, -2.4f, if (darkTheme) 0x2E4488 else 0x8FC6F2),
            Triple(0f, 4.6f, if (darkTheme) 0x354E96 else 0x9CCDF5))
        for ((x, y, c) in faint) {
            draw(cyl, x, y, -2.3f, 1.15f, 0.06f, 1.15f, rotX = 90f, color = c, alpha = 0.55f, gloss = 0f)
            draw(box, x, y, -2.24f, 0.72f, 0.2f, 0.04f, color = 0x7FB6EA, alpha = 0.55f, gloss = 0f)
            draw(box, x, y, -2.24f, 0.2f, 0.72f, 0.04f, color = 0x7FB6EA, alpha = 0.55f, gloss = 0f)
        }
        // soft floor ellipse + shadow under object
        draw(cyl, 0f, -2.78f, 0.1f, 6.4f, 0.05f, 2.2f, color = if (darkTheme) 0x2E4488 else 0x8FC6F2, alpha = 0.65f, gloss = 0f)
        draw(cyl, 0f, -2.72f, 0.35f, 4.1f, 0.04f, 1.55f, color = 0x2A5A96, alpha = 0.20f, gloss = 0f)
        // sparkles
        val t = now / 1000f
        for (i in 0 until 7) {
            val x = -3.2f + i * 1.05f
            val y = 1.9f + sin(t * 1.7f + i * 1.9f) * 0.55f + (i % 3) * 0.9f
            val sc = 0.10f + 0.05f * sin(t * 3f + i * 2.4f)
            draw(box, x, y, -1.6f, sc * 2.4f, sc * 0.55f, 0.02f, color = 0xFFFFFF,
                alpha = 0.75f, emissive = 0.8f, gloss = 0f)
            draw(box, x, y, -1.6f, sc * 0.55f, sc * 2.4f, 0.02f, color = 0xFFFFFF,
                alpha = 0.75f, emissive = 0.8f, gloss = 0f)
        }
    }

    /** Home hero: next object (worn) rotating on the artwork podium,
     *  floating glossy screws + coins, glowing ring. Transparent clear. */
    private fun drawHomeHero(now: Long) {
        val level = heroLevel ?: return
        val t = now / 1000f
        val sway = sin(t * 0.85f) * 16f
        val bob = sin(t * 1.7f) * 0.09f
        // glowing ring on podium
        val pulse = 0.75f + 0.25f * sin(t * 2.6f)
        draw(cyl, 0f, -2.62f, 0.2f, 4.6f, 0.05f, 1.7f, color = 0x35E0E8,
            alpha = 0.35f * pulse, emissive = 0.8f, gloss = 0f)
        draw(cyl, 0f, -2.60f, 0.2f, 3.9f, 0.05f, 1.35f, color = 0x0A2A5A,
            alpha = 0.28f, gloss = 0f)
        // object parts, worn colours, gentle rotation
        for (part in level.parts.sortedBy { it.z }) {
            val mesh = when (part.shape) {
                PartDef.Shape.BOX -> rbox
                PartDef.Shape.CYLINDER_Y -> cyl
                PartDef.Shape.SPHERE -> sphere
            }
            val depth = max(part.d * 1.45f, 0.34f)
            // rotate around object centre (0,0) for sway
            val a = Math.toRadians(sway.toDouble())
            val rx = (part.x * cos(a) + part.z * sin(a)).toFloat()
            val rz = (-part.x * sin(a) + part.z * cos(a)).toFloat()
            draw(mesh, rx, part.y + bob, rz, part.w, part.h, depth,
                rotY = sway, rotZ = part.rotZ, color = part.wornRgb,
                stripe = 0.035f, gloss = 0.42f)
        }
        for (screw in level.screws) {
            val pos = level.screwPos(screw)
            val a = Math.toRadians(sway.toDouble())
            val rx = (pos[0] * cos(a) + pos[2] * sin(a)).toFloat()
            val rz = (-pos[0] * sin(a) + pos[2] * cos(a)).toFloat()
            drawScrew(rx, pos[1] + bob, rz + 0.06f, screw.color, 1.05f, false, false, now)
        }
        // floating glossy screws + coins around hero
        val floats = listOf(
            Triple(-2.55f, 1.55f, ScrewColor.RED), Triple(2.6f, 1.15f, ScrewColor.BLUE),
            Triple(-2.75f, -0.55f, ScrewColor.PURPLE), Triple(2.8f, -0.95f, ScrewColor.GREEN))
        floats.forEachIndexed { i, (x, y, c) ->
            val fy = y + sin(t * 1.9f + i * 1.7f) * 0.16f
            drawScrew(x, fy, 0.9f, c, 1.55f, false, false, now, spin = sin(t * 1.3f + i) * 24f)
        }
        for (i in 0 until 4) {
            val x = -1.9f + i * 1.28f
            val y = 2.75f + sin(t * 2.1f + i * 2.2f) * 0.14f
            draw(cyl, x, y, 0.8f, 0.52f, 0.09f, 0.52f, rotX = 90f,
                rotY = sin(t * 2.4f + i) * 55f, color = 0xFFC420, gloss = 0.8f, emissive = 0.15f)
            draw(cyl, x, y, 0.86f, 0.34f, 0.1f, 0.34f, rotX = 90f,
                rotY = sin(t * 2.4f + i) * 55f, color = 0xFFE27A, gloss = 0.8f)
        }
        // sparkles
        for (i in 0 until 8) {
            val x = -3.1f + i * 0.9f
            val y = 0.4f + (i % 4) * 0.85f + sin(t * 2.2f + i * 2.6f) * 0.12f
            val sc = 0.09f + 0.045f * sin(t * 3.4f + i * 1.8f)
            draw(box, x, y, 1.1f, sc * 2.6f, sc * 0.55f, 0.02f, color = 0xFFF2B0,
                alpha = 0.9f, emissive = 0.9f, gloss = 0f)
            draw(box, x, y, 1.1f, sc * 0.55f, sc * 2.6f, 0.02f, color = 0xFFF2B0,
                alpha = 0.9f, emissive = 0.9f, gloss = 0f)
        }
    }

    private fun easeInOut(t: Float): Float = t * t * (3 - 2 * t)
    private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t)
}
