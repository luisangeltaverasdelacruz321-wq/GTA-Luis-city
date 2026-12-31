package com.louiscity.game

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

private const val VS = """
attribute vec3 p; attribute vec3 n; attribute vec4 a;
uniform mat4 vp; uniform mat4 m;
varying vec3 vw; varying vec3 vn; varying vec4 va;
void main(){
  vec4 w = m * vec4(p,1.0);
  vw = w.xyz; va = a;
  vn = mat3(m[0].xyz,m[1].xyz,m[2].xyz) * (n / vec3(dot(m[0].xyz,m[0].xyz), dot(m[1].xyz,m[1].xyz), dot(m[2].xyz,m[2].xyz)));
  gl_Position = vp * w;
}"""

private const val FS = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform vec3 eye; uniform float fd; uniform float q;
varying vec3 vw; varying vec3 vn; varying vec4 va;
float hash(vec2 p){ return fract(sin(dot(p, vec2(12.9898,78.233)))*43758.5453); }
float vnoise(vec2 p){ vec2 i=floor(p), f=fract(p); f=f*f*(3.0-2.0*f);
  return mix(mix(hash(i),hash(i+vec2(1,0)),f.x), mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x), f.y); }
vec3 sky(vec3 d){ return mix(vec3(0.80,0.83,0.86), vec3(0.24,0.45,0.80), clamp(d.y*2.2,0.0,1.0)); }
void main(){
  float k = va.a;
  vec3 sun = normalize(vec3(0.5,0.8,0.3));
  vec3 d = normalize(vw - eye);
  float fog = clamp((distance(eye,vw) - fd*0.45)/(fd*0.55), 0.0, 1.0);
  if (k > 8.5) { gl_FragColor = vec4(0.02,0.03,0.08,0.38*(1.0-fog)); return; }
  if (k > 7.5) { gl_FragColor = vec4(va.rgb,1.0); return; }
  if (k > 6.5) {
    vec3 s = sky(d) + vec3(1.0,0.85,0.55) * pow(max(dot(d,sun),0.0), 300.0);
    if (q > 0.5 && d.y > 0.02) {
      vec2 u = d.xz/(d.y+0.15);
      s = mix(s, vec3(1.0), smoothstep(0.52,0.85, vnoise(u*2.5)*0.7 + vnoise(u*7.0)*0.3) * clamp(d.y*6.0,0.0,1.0));
    }
    gl_FragColor = vec4(s,1.0); return;
  }
  vec3 n = normalize(vn);
  vec3 c = va.rgb;
  float shine = 0.0, refl = 0.0;
  if (k > 0.5 && k < 1.5 && abs(n.y) < 0.5) {
    float u = abs(n.x) > 0.5 ? vw.z : vw.x;
    if (vw.y < 3.0) {
      if (vw.y > 2.3) c = mix(vec3(0.55,0.12,0.10), vec3(0.08,0.30,0.35), step(0.5, hash(vec2(floor(u/4.0), floor(c.r*9.0)))));
      else if (fract(u/4.0) > 0.08 && fract(u/4.0) < 0.92 && vw.y > 0.5) { c = vec3(0.10,0.15,0.19); refl = 0.35; }
      else c *= 0.6;
    } else {
      float a = fract(u/2.0), b = fract(vw.y/2.5);
      if (a > 0.2 && a < 0.8 && b > 0.3 && b < 0.82) {
        c = vec3(0.10,0.15,0.22); refl = 0.55;
        if (q > 1.5 && hash(floor(vec2(u/2.0, vw.y/2.5))) > 0.85) { c = vec3(0.85,0.72,0.45); refl = 0.15; }
      } else if (a > 0.14 && a < 0.86 && b > 0.24 && b < 0.88) c *= 1.3;
      else if (b < 0.07) c *= 0.75;
      else if (q > 0.5) c *= 0.94 + 0.12*hash(floor(vec2(u*3.0, vw.y*5.0)));
    }
    c *= 0.72 + 0.28*clamp(vw.y/4.0, 0.0, 1.0);
  }
  if (k > 1.5 && k < 2.5) {
    vec2 r = mod(vw.xz, 24.0);
    if (q > 0.5) c *= 0.85 + 0.3*vnoise(vw.xz*2.5);
    if ((abs(r.x-4.0) < 0.14 && r.y > 10.0 && fract(vw.z/4.0) < 0.55) || (abs(r.y-4.0) < 0.14 && r.x > 10.0 && fract(vw.x/4.0) < 0.55)) c = vec3(0.9,0.72,0.18);
    if ((r.x < 8.0 && r.y > 8.2 && r.y < 9.8 && fract(r.x) < 0.5) || (r.y < 8.0 && r.x > 8.2 && r.x < 9.8 && fract(r.y) < 0.5)) c = vec3(0.82);
  }
  if (k > 2.5 && k < 3.5) {
    vec2 g = fract(vw.xz/2.0);
    if (g.x < 0.05 || g.y < 0.05) c *= 0.75;
  }
  if (k > 3.5 && k < 4.5) { shine = 0.7; refl = 0.2; }
  if (k > 4.5 && k < 5.5) { shine = 0.9; refl = 0.6; }
  if (k > 5.5 && k < 6.5) c *= 0.7 + 0.6*vnoise(vw.xz*4.0 + vw.y*3.0);
  vec3 lit = c * (mix(vec3(0.30,0.30,0.32), vec3(0.45,0.52,0.66), n.y*0.5+0.5) + vec3(1.0,0.90,0.72)*max(dot(n,sun),0.0)*0.75);
  if (q > 0.5 && refl > 0.0) {
    vec3 rd = reflect(d,n);
    lit = mix(lit, sky(rd) * (rd.y < 0.0 ? 0.35 : 1.0), refl * (0.35 + 0.65*pow(1.0 - clamp(dot(-d,n),0.0,1.0), 3.0)));
  }
  if (shine > 0.0) lit += shine * pow(max(dot(reflect(-sun,n), -d), 0.0), 32.0);
  gl_FragColor = vec4(mix(lit, sky(d), fog), 1.0);
}"""

class CityRenderer(private val q: Quality, private val w: World, private val hud: (String) -> Unit) : GLSurfaceView.Renderer {
    private val m = FloatArray(16)
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val vbo = IntArray(3)
    private val first = IntArray(4)
    private val count = IntArray(4)
    private val start = IntArray(N * N + 1)
    private var shadowCount = 0
    private var aP = 0
    private var aN = 0
    private var aA = 0
    private var uM = 0
    private var uVp = 0
    private var uEye = 0
    private var ex = 0f
    private var ez = 0f
    private var fx = 0f
    private var fz = 1f
    private var next = 0L
    private var last = 0L
    private var frames = 0
    private var timer = 0f
    private var error = ""
    private val walls = intArrayOf(0xB5654A, 0xC9B79C, 0x7D8A96, 0xA8A29A, 0x8C5A4A, 0x5F7F8C)
    private val paints = intArrayOf(0x1F5FBF, 0xE0E0E0, 0x20242A, 0xE09B1A, 0x2E8B57)

    private fun shader(type: Int, src: String) = glCreateShader(type).also { glShaderSource(it, src); glCompileShader(it) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val prog = glCreateProgram()
        val fs = shader(GL_FRAGMENT_SHADER, FS)
        glAttachShader(prog, shader(GL_VERTEX_SHADER, VS))
        glAttachShader(prog, fs)
        glLinkProgram(prog)
        val ok = IntArray(1)
        glGetProgramiv(prog, GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) error = "\nError: " + glGetShaderInfoLog(fs) + glGetProgramInfoLog(prog)
        glUseProgram(prog)
        aP = glGetAttribLocation(prog, "p")
        aN = glGetAttribLocation(prog, "n")
        aA = glGetAttribLocation(prog, "a")
        glEnableVertexAttribArray(aP)
        glEnableVertexAttribArray(aN)
        uM = glGetUniformLocation(prog, "m")
        uVp = glGetUniformLocation(prog, "vp")
        uEye = glGetUniformLocation(prog, "eye")
        glUniform1f(glGetUniformLocation(prog, "fd"), q.far)
        glUniform1f(glGetUniformLocation(prog, "q"), q.detail.toFloat())
        glGenBuffers(3, vbo, 0)
        build()
        glEnable(GL_DEPTH_TEST)
        glEnable(GL_CULL_FACE)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        glViewport(0, 0, width, height)
        Matrix.perspectiveM(proj, 0, 60f, width.toFloat() / height, 1f, 700f)
    }

    private fun tri(o: ArrayList<Float>, a: FloatArray, b: FloatArray, c: FloatArray) {
        val ux = b[0] - a[0]
        val uy = b[1] - a[1]
        val uz = b[2] - a[2]
        val vx = c[0] - a[0]
        val vy = c[1] - a[1]
        val vz = c[2] - a[2]
        val out = (uy * vz - uz * vy) * (a[0] + b[0] + c[0]) / 3f +
            (uz * vx - ux * vz) * ((a[1] + b[1] + c[1]) / 3f - 0.5f) +
            (ux * vy - uy * vx) * (a[2] + b[2] + c[2]) / 3f
        for (p in if (out < 0f) arrayOf(a, c, b) else arrayOf(a, b, c)) for (v in p) o.add(v)
    }

    private fun quad(o: ArrayList<Float>, a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray) {
        tri(o, a, b, c)
        tri(o, a, c, d)
    }

    private fun frustum(tx: Float, tz: Float): FloatArray {
        val o = ArrayList<Float>()
        fun v(i: Int): FloatArray {
            val top = i and 2 != 0
            return floatArrayOf((if (i and 1 == 0) -0.5f else 0.5f) * (if (top) tx else 1f), if (top) 1f else 0f,
                (if (i and 4 == 0) -0.5f else 0.5f) * (if (top) tz else 1f))
        }
        for (f in arrayOf(intArrayOf(0, 1, 5, 4), intArrayOf(2, 3, 7, 6), intArrayOf(0, 1, 3, 2),
            intArrayOf(4, 5, 7, 6), intArrayOf(0, 4, 6, 2), intArrayOf(1, 5, 7, 3)))
            quad(o, v(f[0]), v(f[1]), v(f[2]), v(f[3]))
        return o.toFloatArray()
    }

    private fun wheel(): FloatArray {
        val o = ArrayList<Float>()
        fun v(x: Float, i: Int): FloatArray {
            val t = i * 2f * PI.toFloat() / 12f
            return floatArrayOf(x, 0.5f + 0.5f * sin(t), 0.5f * cos(t))
        }
        for (i in 0 until 12) {
            quad(o, v(-0.5f, i), v(0.5f, i), v(0.5f, i + 1), v(-0.5f, i + 1))
            for (x in floatArrayOf(-0.5f, 0.5f)) tri(o, floatArrayOf(x, 0.5f, 0f), v(x, i), v(x, i + 1))
        }
        return o.toFloatArray()
    }

    private fun ball(): FloatArray {
        val o = ArrayList<Float>()
        fun v(i: Int, j: Int): FloatArray {
            val la = (i / 5f - 0.5f) * PI.toFloat()
            val lo = j * 2f * PI.toFloat() / 8f
            return floatArrayOf(0.5f * cos(la) * cos(lo), 0.5f + 0.5f * sin(la), 0.5f * cos(la) * sin(lo))
        }
        for (i in 0 until 5) for (j in 0 until 8) quad(o, v(i, j), v(i + 1, j), v(i + 1, j + 1), v(i, j + 1))
        return o.toFloatArray()
    }

    private fun emit(o: ArrayList<Float>, s: FloatArray, x: Float, y: Float, z: Float,
                     sx: Float, sy: Float, sz: Float, color: Int, mat: Float) {
        val t = FloatArray(9)
        for (i in s.indices step 9) {
            for (k in 0..8) t[k] = when (k % 3) {
                0 -> s[i + k] * sx + x
                1 -> s[i + k] * sy + y
                else -> s[i + k] * sz + z
            }
            val ux = t[3] - t[0]
            val uy = t[4] - t[1]
            val uz = t[5] - t[2]
            val vx = t[6] - t[0]
            val vy = t[7] - t[1]
            val vz = t[8] - t[2]
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) continue
            for (v in 0..2) {
                o.add(t[v * 3]); o.add(t[v * 3 + 1]); o.add(t[v * 3 + 2])
                o.add(nx / len); o.add(ny / len); o.add(nz / len)
                o.add((color shr 16 and 255) / 255f); o.add((color shr 8 and 255) / 255f); o.add((color and 255) / 255f)
                o.add(mat)
            }
        }
    }

    private fun upload(id: Int, data: List<Float>) {
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (v in data) buf.put(v)
        buf.position(0)
        glBindBuffer(GL_ARRAY_BUFFER, id)
        glBufferData(GL_ARRAY_BUFFER, data.size * 4, buf, GL_STATIC_DRAW)
    }

    private fun build() {
        val shapes = arrayOf(frustum(1f, 1f), frustum(0.8f, 0.55f), wheel(), ball())
        val unit = ArrayList<Float>()
        for (i in 0..3) {
            first[i] = unit.size / 10
            emit(unit, shapes[i], 0f, 0f, 0f, 1f, 1f, 1f, 0, 0f)
            count[i] = unit.size / 10 - first[i]
        }
        upload(vbo[0], unit)
        val city = ArrayList<Float>()
        val shade = ArrayList<Float>()
        for (i in 0 until N) for (j in 0 until N) {
            val k = i * N + j
            val x = i * S + 16f
            val z = j * S + 16f
            val h = w.heights[k]
            start[k] = city.size / 10
            fun add(s: Int, dx: Float, y: Float, dz: Float, sx: Float, sy: Float, sz: Float, c: Int, mat: Float = 0f) =
                emit(city, shapes[s], x + dx, y, z + dz, sx, sy, sz, c, mat)
            add(0, 0f, 0f, 0f, 16f, 0.15f, 16f, 0x9A9A94, 3f)
            add(0, 0f, 0f, 0f, 12f, h, 12f, walls[(i * 3 + j * 5) % walls.size], 1f)
            add(0, 0f, h, 0f, 12.6f, 0.5f, 12.6f, 0x55504A)
            add(0, 2f, h + 0.5f, -2f, 3f, 1.5f, 3f, 0x777A7D)
            if (k % 3 == 0) add(1, -3f, h + 0.5f, 3f, 3f, 2.8f, 3f, 0x6B4A36)
            for (o in floatArrayOf(-4f, 4f)) {
                add(0, 7.2f, 0f, o, 0.35f, 2f, 0.35f, 0x5A3D28)
                add(3, 7.2f, 1.5f, o, 2.2f, 1.9f, 2.2f, 0x2F7D3A, 6f)
                add(3, 7.2f, 2.7f, o + 0.3f, 1.4f, 1.4f, 1.4f, 0x45954A, 6f)
            }
            add(0, -7.6f, 0f, -7.6f, 0.18f, 4.5f, 0.18f, 0x2A2C2E)
            add(3, -7.6f, 4.4f, -7.6f, 0.6f, 0.4f, 0.6f, 0xFFE9A8, 8f)
            val ox = h * 0.62f
            val oz = h * 0.37f
            val pts = floatArrayOf(x - 6 - ox, z - 6 - oz, x + 6 - ox, z - 6 - oz, x + 6, z - 6,
                x + 6, z + 6, x - 6, z + 6, x - 6 - ox, z + 6 - oz)
            for (t in 1..4) for (p in intArrayOf(0, t, t + 1))
                for (v in floatArrayOf(pts[p * 2], 0.17f, pts[p * 2 + 1], 0f, 1f, 0f, 0f, 0f, 0f, 9f)) shade.add(v)
        }
        start[N * N] = city.size / 10
        shadowCount = shade.size / 10
        upload(vbo[1], city)
        upload(vbo[2], shade)
    }

    private fun bind(id: Int, colored: Boolean) {
        glBindBuffer(GL_ARRAY_BUFFER, id)
        glVertexAttribPointer(aP, 3, GL_FLOAT, false, 40, 0)
        glVertexAttribPointer(aN, 3, GL_FLOAT, false, 40, 12)
        glVertexAttribPointer(aA, 4, GL_FLOAT, false, 40, 24)
        if (colored) glEnableVertexAttribArray(aA) else glDisableVertexAttribArray(aA)
    }

    private fun draw(s: Int, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float,
                     color: Int, mat: Float = 0f, rot: Float = 0f) {
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x, y, z)
        if (rot != 0f) Matrix.rotateM(m, 0, Math.toDegrees(rot.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.scaleM(m, 0, sx, sy, sz)
        glUniformMatrix4fv(uM, 1, false, m, 0)
        glVertexAttrib4f(aA, (color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f, mat)
        glDrawArrays(GL_TRIANGLES, first[s], count[s])
    }

    private fun part(x: Float, z: Float, h: Float, r: Float, f: Float, y: Float, sx: Float, sy: Float, sz: Float,
                     c: Int, mat: Float = 0f, s: Int = 0) =
        draw(s, x - cos(h) * r + sin(h) * f, y, z + sin(h) * r + cos(h) * f, sx, sy, sz, c, mat, h)

    private fun car(x: Float, z: Float, h: Float, paint: Int) {
        part(x, z, h, 0f, 0f, 0f, 2.4f, 0.05f, 4.7f, 0x15171A)
        part(x, z, h, 0f, 0f, 0.4f, 2.2f, 0.8f, 4.4f, paint, 4f)
        part(x, z, h, 0f, -0.35f, 1.2f, 2.05f, 0.75f, 2.6f, 0x1B2733, 5f, 1)
        part(x, z, h, 0f, -0.35f, 1.93f, 1.66f, 0.1f, 1.45f, paint, 4f)
        for (r in floatArrayOf(-1.05f, 1.05f)) for (f in floatArrayOf(-1.45f, 1.45f)) {
            part(x, z, h, r, f, 0f, 0.42f, 0.9f, 0.9f, 0x0E0E10, 0f, 2)
            part(x, z, h, r * 1.03f, f, 0.22f, 0.45f, 0.46f, 0.46f, 0xC9CDD2, 4f, 2)
        }
        for (f in floatArrayOf(-2.22f, 2.22f)) part(x, z, h, 0f, f, 0.42f, 2.25f, 0.28f, 0.2f, 0x2A2D31)
        for (r in floatArrayOf(-0.7f, 0.7f)) {
            part(x, z, h, r, 2.22f, 0.82f, 0.45f, 0.22f, 0.06f, 0xFFF4C2, 8f)
            part(x, z, h, r, -2.22f, 0.82f, 0.45f, 0.22f, 0.06f, 0xFF2A20, 8f)
            part(x, z, h, r * 1.65f, 0.75f, 1.2f, 0.25f, 0.18f, 0.2f, paint, 4f)
        }
    }

    private fun person(x: Float, z: Float, h: Float, shirt: Int) {
        val s = sin((x + z) * 3f) * 0.25f
        for (side in floatArrayOf(-1f, 1f)) {
            part(x, z, h, side * 0.17f, -side * s, 0f, 0.25f, 0.8f, 0.3f, 0x2B2F3A)
            part(x, z, h, side * 0.45f, side * s, 0.85f, 0.18f, 0.7f, 0.22f, 0xC68E64)
        }
        part(x, z, h, 0f, 0f, 0.8f, 0.7f, 0.82f, 0.4f, shirt)
        part(x, z, h, 0f, 0f, 1.6f, 0.45f, 0.48f, 0.45f, 0xC68E64, 0f, 3)
        part(x, z, h, 0f, -0.04f, 1.86f, 0.5f, 0.28f, 0.5f, 0x1C1410, 0f, 3)
    }

    private fun seen(x: Float, z: Float, margin: Float): Boolean {
        val dx = x - ex
        val dz = z - ez
        val ahead = dx * fx + dz * fz
        return ahead > -margin && ahead < q.far + margin && abs(dz * fx - dx * fz) < ahead * 1.5f + margin * 2f
    }

    override fun onDrawFrame(gl: GL10?) {
        next += 1_000_000_000L / q.fps
        var now = System.nanoTime()
        val wait = next - now
        if (wait > 0) {
            Thread.sleep(wait / 1_000_000, (wait % 1_000_000).toInt())
            now = System.nanoTime()
        } else next = now
        val dt = min((now - last) / 1e9f, 0.1f)
        last = now
        w.update(dt)

        val x = if (w.inCar) w.cx else w.px
        val z = if (w.inCar) w.cz else w.pz
        val dist = if (w.inCar) 11f else 7f
        fx = sin(w.camYaw)
        fz = cos(w.camYaw)
        ex = x - fx * dist
        ez = z - fz * dist
        val ey = if (w.inCar) 5.5f else 4f
        Matrix.setLookAtM(view, 0, ex, ey, ez, x, 1.5f, z, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUniformMatrix4fv(uVp, 1, false, vp, 0)
        glUniform3f(uEye, ex, ey, ez)

        bind(vbo[0], false)
        glDepthMask(false)
        glDisable(GL_CULL_FACE)
        draw(3, ex, ey - 300f, ez, 600f, 600f, 600f, 0, 7f)
        glDepthMask(true)
        glEnable(GL_CULL_FACE)
        draw(0, SIZE / 2, -0.2f, SIZE / 2, SIZE, 0.2f, SIZE, 0x3A3D42, 2f)

        bind(vbo[1], true)
        Matrix.setIdentityM(m, 0)
        glUniformMatrix4fv(uM, 1, false, m, 0)
        for (i in 0 until N) for (j in 0 until N) {
            val k = i * N + j
            if (seen(i * S + 16f, j * S + 16f, 14f)) glDrawArrays(GL_TRIANGLES, start[k], start[k + 1] - start[k])
        }
        if (q.detail >= 1) {
            glEnable(GL_BLEND)
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
            glEnable(GL_POLYGON_OFFSET_FILL)
            glPolygonOffset(-1f, -4f)
            glDepthMask(false)
            glDisable(GL_CULL_FACE)
            bind(vbo[2], true)
            glDrawArrays(GL_TRIANGLES, 0, shadowCount)
            glDepthMask(true)
            glEnable(GL_CULL_FACE)
            glDisable(GL_BLEND)
            glDisable(GL_POLYGON_OFFSET_FILL)
        }

        bind(vbo[0], false)
        for ((i, p) in w.people.withIndex())
            if (seen(p.x, p.z, 4f)) person(p.x, p.z, if (p.dir > 0) 0f else PI.toFloat(), paints[i % paints.size])
        for ((i, t) in w.traffic.withIndex())
            if (seen(t.x, t.z, 5f)) car(t.x, t.z, if (t.dir > 0) 0f else PI.toFloat(), paints[i % paints.size])
        car(w.cx, w.cz, w.ch, 0xC0392B)
        if (!w.inCar) person(w.px, w.pz, w.ph, 0xF5F5F5)
        draw(0, w.tx, 0f, w.tz, 1f, 16f, 1f, 0xFFD400, 8f, (now % 6_283_000_000L) / 1e9f)

        frames++
        timer += dt
        if (timer >= 0.5f) {
            hud("FPS ${(frames / timer).roundToInt()}  |  ${w.status()}$error")
            frames = 0
            timer = 0f
        }
    }
}
