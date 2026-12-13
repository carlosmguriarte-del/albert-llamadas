package pe.carlosg.albertllamadas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

/** Vibración corta, si está activada en Ajustes. */
fun vibrarCorto(c: Context) {
    if (!Store.bool(c, Store.K_VIBRAR)) return
    try {
        val v = c.getSystemService(Vibrator::class.java) ?: return
        v.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) {
    }
}

/** Toque normal o mantener presionado 5 segundos (para abrir Ajustes). */
@SuppressLint("ClickableViewAccessibility")
fun View.tocarOMantener(alTocar: () -> Unit, alMantener: () -> Unit) {
    val h = Handler(Looper.getMainLooper())
    var disparado = false
    val largo = Runnable {
        disparado = true
        alMantener()
    }
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                disparado = false
                h.postDelayed(largo, 5000)
            }
            MotionEvent.ACTION_UP -> {
                h.removeCallbacks(largo)
                val dentro = e.x >= 0 && e.y >= 0 && e.x <= v.width && e.y <= v.height
                if (!disparado && dentro) alTocar()
            }
            MotionEvent.ACTION_CANCEL -> h.removeCallbacks(largo)
        }
        true
    }
}

object Imagenes {
    /** Abre una imagen, la recorta en cuadrado y la reduce. */
    fun cargarCuadrada(c: Context, uri: Uri, lado: Int = 600): Bitmap? {
        return try {
            val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= 28) {
                val src = ImageDecoder.createSource(c.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val m = min(info.size.width, info.size.height)
                    if (m > lado * 2) dec.setTargetSampleSize(m / (lado * 2).coerceAtLeast(1))
                }
            } else {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                var s = 1
                while (min(o.outWidth, o.outHeight) / (s * 2) >= lado) s *= 2
                val o2 = BitmapFactory.Options().apply { inSampleSize = s }
                c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
            }
            bmp?.let { recortar(it, lado) }
        } catch (_: Exception) {
            null
        }
    }

    fun recortar(src: Bitmap, lado: Int): Bitmap {
        val m = min(src.width, src.height)
        val x = (src.width - m) / 2
        val y = (src.height - m) / 2
        val cuadrada = Bitmap.createBitmap(src, x, y, m, m)
        return if (m > lado) Bitmap.createScaledBitmap(cuadrada, lado, lado, true) else cuadrada
    }

    fun guardar(bmp: Bitmap, f: File) {
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    /** Lee una foto guardada, reducida al tamaño pedido. */
    fun leer(f: File, lado: Int): Bitmap? {
        if (!f.exists()) return null
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, o)
            var s = 1
            while (max(o.outWidth, o.outHeight) / (s * 2) >= lado) s *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
        } catch (_: Exception) {
            null
        }
    }
}
