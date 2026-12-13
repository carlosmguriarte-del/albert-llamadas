package pe.carlosg.albertllamadas

import android.app.Activity
import android.content.Intent
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/** Pantalla principal: las mismas fotos del widget, en grande. */
class MainActivity : Activity() {

    private lateinit var grilla: LinearLayout
    private lateinit var engranaje: ImageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(10))
        }
        engranaje = ImageView(this).apply {
            setImageResource(R.drawable.ic_gear)
            alpha = 0.6f
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { abrirAjustes() }
        }
        raiz.addView(engranaje, LinearLayout.LayoutParams(dp(44), dp(44)).apply { gravity = Gravity.START })
        grilla = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        raiz.addView(grilla, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(raiz)
    }

    override fun onResume() {
        super.onResume()
        dibujar()
        CallsWidget.actualizarTodos(this)
        revisarActualizacionDiaria()
    }

    private fun abrirAjustes() = startActivity(Intent(this, SettingsActivity::class.java))

    private fun dibujar() {
        grilla.removeAllViews()
        val n = Store.cuadros(this)
        val resaltar = Store.bool(this, Store.K_EMERGENCIA)
        for (fila in 0 until n / 2) {
            val f = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in 0 until 2) {
                val i = fila * 2 + col
                f.addView(celda(i, resaltar), LinearLayout.LayoutParams(0, -1, 1f).apply {
                    setMargins(dp(6), dp(6), dp(6), dp(6))
                })
            }
            grilla.addView(f, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    private fun celda(i: Int, resaltar: Boolean): View {
        val s = Store.slot(this, i)
        val marco = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(if (s.vacio) 0xFFEEEEEE.toInt() else s.color)
                if (!s.vacio && resaltar && s.emergencia) setStroke(dp(8), 0xFFD50000.toInt())
                else setStroke(dp(2), 0xFFBDBDBD.toInt())
            }
            val pad = if (!s.vacio && resaltar && s.emergencia) dp(8) else dp(3)
            setPadding(pad, pad, pad, pad)
            clipToOutline = true
        }
        val img = ImageView(this)
        if (s.vacio) {
            img.setImageResource(R.drawable.ic_add)
            img.scaleType = ImageView.ScaleType.CENTER_INSIDE
        } else {
            val bmp = Imagenes.leer(Store.fotoFile(this, i), 500)
            if (bmp != null) {
                img.setImageBitmap(bmp)
                img.scaleType = ImageView.ScaleType.CENTER_CROP
            } else {
                img.setImageResource(R.drawable.ic_person)
                img.scaleType = ImageView.ScaleType.FIT_CENTER
            }
        }
        marco.addView(img, FrameLayout.LayoutParams(-1, -1))

        if (!s.vacio && Llamadas.tienePerdida(this, s)) {
            val badge = ImageView(this).apply {
                setImageResource(R.drawable.ic_phone)
                setBackgroundResource(R.drawable.badge_bg)
                setPadding(dp(9), dp(9), dp(9), dp(9))
            }
            marco.addView(badge, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.TOP or Gravity.END).apply {
                setMargins(dp(6), dp(6), dp(6), dp(6))
            })
        }

        marco.tocarOMantener(
            alTocar = {
                if (s.vacio) {
                    startActivity(Intent(this, SlotEditActivity::class.java).putExtra(SlotEditActivity.EXTRA_SLOT, i))
                } else {
                    startActivity(Intent(this, ConfirmActivity::class.java).putExtra(ConfirmActivity.EXTRA_SLOT, i))
                }
            },
            alMantener = {
                vibrarCorto(this)
                abrirAjustes()
            }
        )
        return marco
    }

    private fun revisarActualizacionDiaria() {
        engranaje.clearColorFilter()
        if (!Store.bool(this, Store.K_AUTO_UPD)) return
        val p = Store.prefs(this)
        val ahora = System.currentTimeMillis()
        if (ahora - p.getLong(Store.K_ULT_CHEQUEO, 0L) < 24L * 3600 * 1000) {
            if (p.getBoolean("hay_nueva", false)) marcarNueva()
            return
        }
        p.edit().putLong(Store.K_ULT_CHEQUEO, ahora).apply()
        Actualizador.buscar { info ->
            p.edit().putBoolean("hay_nueva", info != null).apply()
            if (info != null && !isFinishing) marcarNueva()
        }
    }

    /** La rueda dentada se pinta de naranja cuando hay una versión nueva. */
    private fun marcarNueva() {
        engranaje.alpha = 1f
        engranaje.setColorFilter(0xFFFF6F00.toInt(), PorterDuff.Mode.SRC_IN)
    }
}
