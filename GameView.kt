package com.louiscity.game

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

class GameView(context: Context, private val q: Quality, hud: (String) -> Unit) : GLSurfaceView(context) {
    val world = World(q)
    private var joyId = -1
    private var camId = -1
    private var ox = 0f
    private var oy = 0f
    private var lx = 0f

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(CityRenderer(q, world, hud))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) holder.setFixedSize((w * q.scale).toInt(), (h * q.scale).toInt())
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        val radius = 60f * resources.displayMetrics.density
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                if (e.getX(i) < width / 2f) { joyId = id; ox = e.getX(i); oy = e.getY(i) }
                else { camId = id; lx = e.getX(i) }
            MotionEvent.ACTION_MOVE -> for (k in 0 until e.pointerCount) {
                val p = e.getPointerId(k)
                if (p == joyId) {
                    world.jx = ((e.getX(k) - ox) / radius).coerceIn(-1f, 1f)
                    world.jy = ((oy - e.getY(k)) / radius).coerceIn(-1f, 1f)
                }
                if (p == camId) {
                    world.camYaw -= (e.getX(k) - lx) * 0.006f
                    world.dragTime = 2f
                    lx = e.getX(k)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (id == joyId || e.actionMasked == MotionEvent.ACTION_CANCEL) { joyId = -1; world.jx = 0f; world.jy = 0f }
                if (id == camId) camId = -1
            }
        }
        return true
    }
}
