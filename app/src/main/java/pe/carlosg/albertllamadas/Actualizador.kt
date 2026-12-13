package pe.carlosg.albertllamadas

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Busca versiones nuevas en GitHub y las instala. */
object Actualizador {
    private const val API =
        "https://api.github.com/repos/carlosmguriarte-del/albert-llamadas/releases/latest"
    private const val ARCHIVO = "AlbertLlamadas.apk"

    data class Info(val version: String, val url: String)

    fun buscar(cb: (Info?) -> Unit) {
        thread {
            var res: Info? = null
            try {
                val con = URL(API).openConnection() as HttpURLConnection
                con.setRequestProperty("Accept", "application/vnd.github+json")
                con.setRequestProperty("User-Agent", "AlbertLlamadas")
                con.connectTimeout = 10000
                con.readTimeout = 10000
                if (con.responseCode == 200) {
                    val js = JSONObject(con.inputStream.bufferedReader().readText())
                    val tag = js.getString("tag_name").removePrefix("v")
                    val assets = js.getJSONArray("assets")
                    for (k in 0 until assets.length()) {
                        val a = assets.getJSONObject(k)
                        if (a.getString("name").endsWith(".apk")) {
                            if (esMayor(tag, BuildConfig.VERSION_NAME)) {
                                res = Info(tag, a.getString("browser_download_url"))
                            }
                            break
                        }
                    }
                }
                con.disconnect()
            } catch (_: Exception) {
            }
            val r = res
            Handler(Looper.getMainLooper()).post { cb(r) }
        }
    }

    fun esMayor(a: String, b: String): Boolean {
        val x = a.split(".").map { it.toIntOrNull() ?: 0 }
        val y = b.split(".").map { it.toIntOrNull() ?: 0 }
        for (k in 0 until maxOf(x.size, y.size)) {
            val p = x.getOrElse(k) { 0 }
            val q = y.getOrElse(k) { 0 }
            if (p != q) return p > q
        }
        return false
    }

    fun descargarEInstalar(act: Activity, info: Info, estado: (String) -> Unit) {
        if (!act.packageManager.canRequestPackageInstalls()) {
            estado("Permite \"Instalar apps desconocidas\" para Albert_Llamadas y vuelve a presionar.")
            act.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}"))
            )
            return
        }
        val dm = act.getSystemService(DownloadManager::class.java)
        File(act.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), ARCHIVO).delete()
        val req = DownloadManager.Request(Uri.parse(info.url))
            .setTitle("Albert_Llamadas ${info.version}")
            .setMimeType("application/vnd.android.package-archive")
            .setDestinationInExternalFilesDir(act, Environment.DIRECTORY_DOWNLOADS, ARCHIVO)
        val id = dm.enqueue(req)
        estado("Descargando la versión ${info.version}…")
        val h = Handler(Looper.getMainLooper())
        val revisar = object : Runnable {
            override fun run() {
                try {
                    dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                        if (c.moveToFirst()) {
                            when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                                DownloadManager.STATUS_SUCCESSFUL -> {
                                    estado("Listo. Presiona \"Instalar\" o \"Actualizar\".")
                                    val uri = dm.getUriForDownloadedFile(id)
                                    act.startActivity(
                                        Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(uri, "application/vnd.android.package-archive")
                                            .addFlags(
                                                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                                    Intent.FLAG_ACTIVITY_NEW_TASK
                                            )
                                    )
                                    return
                                }
                                DownloadManager.STATUS_FAILED -> {
                                    estado("La descarga falló. Revisa el internet e intenta de nuevo.")
                                    return
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    estado("No se pudo completar la actualización.")
                    return
                }
                h.postDelayed(this, 1000)
            }
        }
        h.post(revisar)
    }
}
