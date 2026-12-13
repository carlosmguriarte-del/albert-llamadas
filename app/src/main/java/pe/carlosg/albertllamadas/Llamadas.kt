package pe.carlosg.albertllamadas

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.telecom.TelecomManager

object Llamadas {
    /** Últimos 9 dígitos (celulares del Perú), para comparar números con o sin +51. */
    fun normalizar(n: String): String = n.filter { it.isDigit() }.takeLast(9)

    fun permiso(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** ¿Hay una llamada perdida de este número después de "desde"? */
    fun perdidaDesde(c: Context, numero: String, desde: Long): Boolean {
        if (!permiso(c, Manifest.permission.READ_CALL_LOG)) return false
        val buscado = normalizar(numero)
        if (buscado.length < 6) return false
        try {
            c.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER),
                "${CallLog.Calls.TYPE}=? AND ${CallLog.Calls.DATE}>?",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString(), desde.toString()),
                null
            )?.use { cur ->
                while (cur.moveToNext()) {
                    if (normalizar(cur.getString(0) ?: "") == buscado) return true
                }
            }
        } catch (_: Exception) {
        }
        return false
    }

    fun tienePerdida(c: Context, s: Store.Slot): Boolean =
        Store.bool(c, Store.K_PERDIDAS) && !s.vacio && perdidaDesde(c, s.numero, s.visto)

    /** Hace la llamada con la app normal del teléfono. */
    @SuppressLint("MissingPermission")
    fun llamar(act: Activity, numero: String) {
        val uri = Uri.fromParts("tel", numero, null)
        val altavoz = Store.bool(act, Store.K_ALTAVOZ)
        try {
            val tm = act.getSystemService(TelecomManager::class.java)
            val extras = Bundle()
            if (altavoz) extras.putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
            tm.placeCall(uri, extras)
        } catch (_: Exception) {
            try {
                act.startActivity(Intent(Intent.ACTION_CALL, uri))
            } catch (_: Exception) {
                act.startActivity(Intent(Intent.ACTION_DIAL, uri))
            }
        }
        if (altavoz) {
            // Respaldo: algunos teléfonos ignoran la opción anterior.
            val app = act.applicationContext
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val am = app.getSystemService(AudioManager::class.java)
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = true
                } catch (_: Exception) {
                }
            }, 3000)
        }
    }
}
