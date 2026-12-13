package pe.carlosg.albertllamadas

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale

/** Voz automática del teléfono y reproducción de voces grabadas. */
class Voz(ctx: Context) : TextToSpeech.OnInitListener {
    private val app = ctx.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val avisos = HashMap<String, () -> Unit>()
    private var lista = false
    private var pendiente: (() -> Unit)? = null
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = TextToSpeech(app, this)

    override fun onInit(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) return
        val r = t.setLanguage(Locale("es", "PE"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            t.setLanguage(Locale("es"))
        }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                val cb = synchronized(avisos) { avisos.remove(utteranceId) }
                if (cb != null) main.post(cb)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onDone(utteranceId)
            }
        })
        lista = true
        pendiente?.let { main.post(it) }
        pendiente = null
    }

    private fun volumen(): Float = Store.int(app, Store.K_VOLUMEN).coerceIn(10, 100) / 100f

    fun hablar(texto: String, luego: (() -> Unit)? = null) {
        val t = tts ?: return
        if (!lista) {
            pendiente = { hablar(texto, luego) }
            return
        }
        detenerPlayer()
        t.setSpeechRate(Store.int(app, Store.K_VELOCIDAD).coerceIn(5, 20) / 10f)
        val id = "u" + System.nanoTime()
        if (luego != null) synchronized(avisos) { avisos[id] = luego }
        val b = Bundle()
        b.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volumen())
        t.speak(texto, TextToSpeech.QUEUE_FLUSH, b, id)
    }

    fun reproducir(f: File, luego: (() -> Unit)? = null) {
        tts?.stop()
        detenerPlayer()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener {
                it.release()
                if (player === it) player = null
                luego?.invoke()
            }
            mp.prepare()
            val v = volumen()
            mp.setVolume(v, v)
            mp.start()
            player = mp
        } catch (_: Exception) {
            luego?.invoke()
        }
    }

    private fun detenerPlayer() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        player?.release()
        player = null
    }

    fun detener() {
        tts?.stop()
        detenerPlayer()
        synchronized(avisos) { avisos.clear() }
    }

    fun cerrar() {
        detener()
        tts?.shutdown()
        tts = null
    }
}
