package pe.carlosg.albertllamadas

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.view.View
import android.widget.RemoteViews

/** Widget de la pantalla de inicio: 4 o 6 fotos grandes. */
class CallsWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        actualizarTodos(c)
    }

    override fun onDeleted(c: Context, ids: IntArray) {
        for (id in ids) Store.olvidarWidget(c, id)
    }

    companion object {
        private val CELDAS = intArrayOf(R.id.cell0, R.id.cell1, R.id.cell2, R.id.cell3, R.id.cell4, R.id.cell5)
        private val IMGS = intArrayOf(R.id.img0, R.id.img1, R.id.img2, R.id.img3, R.id.img4, R.id.img5)
        private val BADGES = intArrayOf(R.id.badge0, R.id.badge1, R.id.badge2, R.id.badge3, R.id.badge4, R.id.badge5)

        fun actualizarTodos(c: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(c)
                val ids = idsWidgets(c)
                for (id in ids.sorted()) {
                    val g = Store.grupoWidget(c, id, ids)
                    mgr.updateAppWidget(id, construir(c, g))
                }
            } catch (_: Exception) {
            }
        }

        fun idsWidgets(c: Context): IntArray =
            AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, CallsWidget::class.java))

        private fun construir(c: Context, grupo: Int): RemoteViews {
            val rv = RemoteViews(c.packageName, R.layout.widget_grid)
            val n = Store.cuadros(c)
            rv.setViewVisibility(R.id.row3, if (n == 6) View.VISIBLE else View.GONE)
            val resaltarEmergencia = Store.bool(c, Store.K_EMERGENCIA)

            for (k in 0 until Store.MAX) {
                val i = Store.slotGlobal(grupo, k)
                val s = Store.slot(c, i)
                val img = IMGS[k]
                val celda = CELDAS[k]
                if (s.vacio) {
                    rv.setImageViewResource(img, R.drawable.ic_add)
                    rv.setInt(img, "setBackgroundColor", 0xFFEEEEEE.toInt())
                    rv.setInt(celda, "setBackgroundResource", R.drawable.cell_normal)
                    rv.setViewVisibility(BADGES[k], View.GONE)
                    val abrir = Intent(c, SlotEditActivity::class.java)
                        .putExtra(SlotEditActivity.EXTRA_SLOT, i)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    rv.setOnClickPendingIntent(
                        celda,
                        PendingIntent.getActivity(
                            c, 200 + i, abrir,
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                    )
                    continue
                }
                val foto = Imagenes.leer(Store.fotoFile(c, i), 300)
                if (foto != null) rv.setImageViewBitmap(img, foto)
                else rv.setImageViewResource(img, R.drawable.ic_person)
                rv.setInt(img, "setBackgroundColor", s.color)
                rv.setInt(
                    celda, "setBackgroundResource",
                    if (resaltarEmergencia && s.emergencia) R.drawable.cell_emergencia else R.drawable.cell_normal
                )
                rv.setViewVisibility(BADGES[k], if (Llamadas.tienePerdida(c, s)) View.VISIBLE else View.GONE)
                val confirmar = Intent(c, ConfirmActivity::class.java)
                    .putExtra(ConfirmActivity.EXTRA_SLOT, i)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                rv.setOnClickPendingIntent(
                    celda,
                    PendingIntent.getActivity(
                        c, 100 + i, confirmar,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            }
            return rv
        }
    }
}

/** Cuando termina una llamada, refresca el widget para marcar las perdidas. */
class EstadoLlamada : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_IDLE) return
        val pendiente = goAsync()
        val app = c.applicationContext
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                CallsWidget.actualizarTodos(app)
            } finally {
                pendiente.finish()
            }
        }, 4000)
    }
}
