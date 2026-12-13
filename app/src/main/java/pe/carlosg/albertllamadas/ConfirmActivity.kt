package pe.carlosg.albertllamadas

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/** Ventana "¿Deseas llamar a …?" con la foto grande y dos botones. */
class ConfirmActivity : Activity() {

    companion object {
        const val EXTRA_SLOT = "slot"
        private const val REQ_LLAMAR = 1
    }

    private lateinit var voz: Voz
    private lateinit var slot: Store.Slot
    private val h = Handler(Looper.getMainLooper())
    private val cerrar = Runnable { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent.getIntExtra(EXTRA_SLOT, -1)
        if (i !in 0 until Store.TOTAL) { finish(); return }
        slot = Store.slot(this, i)
        if (slot.vacio) { finish(); return }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        voz = Voz(this)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFFFFFFF.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        // Foto grande (con borde rojo si es el cuadro de emergencia)
        val marco = FrameLayout(this).apply {
            val fondo = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(slot.color)
                if (slot.emergencia && Store.bool(this@ConfirmActivity, Store.K_EMERGENCIA)) {
                    setStroke(dp(10), 0xFFD50000.toInt())
                }
            }
            background = fondo
            setPadding(dp(10), dp(10), dp(10), dp(10))
            clipToOutline = true
        }
        val foto = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            val bmp = Imagenes.leer(Store.fotoFile(this@ConfirmActivity, slot.i), 900)
            if (bmp != null) setImageBitmap(bmp) else {
                setImageResource(R.drawable.ic_person)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            setOnClickListener {
                if (Store.bool(this@ConfirmActivity, Store.K_REPETIR)) hablarFrase(false)
            }
        }
        marco.addView(foto, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(marco, LinearLayout.LayoutParams(-1, 0, 1f))

        val alto = (resources.displayMetrics.heightPixels * 0.17f).toInt()
        raiz.addView(boton(0xFF2E7D32.toInt(), R.drawable.ic_phone) { alPresionarVerde() },
            LinearLayout.LayoutParams(-1, alto).apply { topMargin = dp(18) })
        raiz.addView(boton(0xFFC62828.toInt(), R.drawable.ic_close) {
            vibrarCorto(this)
            finish()
        }, LinearLayout.LayoutParams(-1, alto).apply { topMargin = dp(14) })

        setContentView(raiz)

        val perdida = Llamadas.tienePerdida(this, slot)
        Store.marcarVisto(this, slot.i)
        CallsWidget.actualizarTodos(this)
        hablarFrase(perdida)
        reiniciarTemporizador()
    }

    private fun boton(color: Int, icono: Int, accion: () -> Unit): ImageView =
        ImageView(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(color)
            }
            setImageResource(icono)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(20), dp(20), dp(20), dp(20))
            setOnClickListener { accion() }
        }

    private fun hablarFrase(perdida: Boolean) {
        val frase = Store.frase(this).replace("{nombre}", slot.nombre)
        val archivo = Store.vozFile(this, slot.i)
        val usarGrabada = Store.bool(this, Store.K_VOZ_GRABADA) && archivo.exists()
        val decir = {
            if (usarGrabada) voz.reproducir(archivo) else voz.hablar(frase)
        }
        if (perdida) voz.hablar("${slot.nombre} te llamó.") { decir() } else decir()
    }

    private fun reiniciarTemporizador() {
        h.removeCallbacks(cerrar)
        if (Store.bool(this, Store.K_AUTOCERRAR)) {
            h.postDelayed(cerrar, Store.int(this, Store.K_SEGUNDOS).coerceIn(5, 120) * 1000L)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ev?.actionMasked == MotionEvent.ACTION_DOWN) reiniciarTemporizador()
        return super.dispatchTouchEvent(ev)
    }

    private fun alPresionarVerde() {
        vibrarCorto(this)
        voz.detener()
        h.removeCallbacks(cerrar)
        if (Llamadas.permiso(this, Manifest.permission.CALL_PHONE)) {
            Llamadas.llamar(this, slot.numero)
            finish()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_LLAMAR)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (code == REQ_LLAMAR) {
            if (res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED) {
                Llamadas.llamar(this, slot.numero)
            }
            finish()
        }
    }

    override fun onDestroy() {
        h.removeCallbacks(cerrar)
        if (::voz.isInitialized) voz.cerrar()
        super.onDestroy()
    }
}
