package com.louiscity.game

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

enum class Quality(val label: String, val fps: Int, val scale: Float, val far: Float, val detail: Int, val people: Int) {
    BAJO("Bajos", 30, 0.6f, 75f, 0, 6),
    MEDIO("Medios", 45, 0.8f, 110f, 1, 14),
    ALTO("Altos", 60, 1f, 160f, 2, 24),
    ULTRA("Ultra", 60, 1f, 240f, 3, 40)
}

class MainActivity : Activity() {
    private var game: GameView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF101820.toInt())
        }
        menu.addView(TextView(this).apply { text = "LOUIS CITY"; textSize = 34f; setTextColor(-1); gravity = Gravity.CENTER })
        for (q in Quality.values()) menu.addView(Button(this).apply {
            text = "Gráficos ${q.label}"
            setOnClickListener { play(q) }
        })
        setContentView(menu)
    }

    private fun play(q: Quality) {
        val hud = TextView(this).apply { textSize = 15f; setTextColor(-1); setShadowLayer(4f, 0f, 0f, -16777216); setPadding(32, 24, 32, 0) }
        val view = GameView(this, q) { s -> runOnUiThread { hud.text = s } }
        val car = Button(this).apply { text = "Subir / Bajar"; setOnClickListener { view.queueEvent { view.world.toggleCar() } } }
        setContentView(FrameLayout(this).apply {
            addView(view)
            addView(hud)
            addView(car, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.BOTTOM))
        })
        game = view
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onResume() { super.onResume(); game?.onResume() }
    override fun onPause() { game?.onPause(); super.onPause() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (game != null) recreate() else super.onBackPressed() }
}
