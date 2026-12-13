package pe.carlosg.albertllamadas

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/** Datos y ajustes guardados en el teléfono. */
object Store {
    const val MAX = 6          // cuadros por grupo (por widget)
    const val GRUPOS = 5       // grupos posibles (5 x 6 = 30 contactos)
    const val TOTAL = MAX * GRUPOS

    const val K_CUADROS = "cuadros"
    const val K_FRASE = "frase"
    const val K_VOZ_GRABADA = "voz_grabada"
    const val K_REPETIR = "repetir"
    const val K_AUTOCERRAR = "autocerrar"
    const val K_SEGUNDOS = "segundos"
    const val K_VIBRAR = "vibrar"
    const val K_PERDIDAS = "perdidas"
    const val K_ALTAVOZ = "altavoz"
    const val K_EMERGENCIA = "emergencia"
    const val K_VELOCIDAD = "velocidad"
    const val K_VOLUMEN = "volumen"
    const val K_AUTO_UPD = "auto_upd"
    const val K_ULT_CHEQUEO = "ult_chequeo"

    const val FRASE_DEFECTO = "¿Deseas llamar a {nombre}?"

    val PALETA = intArrayOf(
        0xFF7E57C2.toInt(), // morado
        0xFFFF8F00.toInt(), // naranja
        0xFF1E88E5.toInt(), // azul
        0xFF43A047.toInt(), // verde
        0xFFE91E63.toInt(), // rosado
        0xFF00897B.toInt(), // turquesa
        0xFF6D4C41.toInt(), // marrón
        0xFF546E7A.toInt()  // gris
    )

    /** Valores por defecto de los interruptores. */
    private val DEF_BOOL = mapOf(
        K_VOZ_GRABADA to false,
        K_REPETIR to true,
        K_AUTOCERRAR to true,
        K_VIBRAR to true,
        K_PERDIDAS to true,
        K_ALTAVOZ to true,
        K_EMERGENCIA to true,
        K_AUTO_UPD to true
    )
    private val DEF_INT = mapOf(
        K_CUADROS to 4,
        K_SEGUNDOS to 15,
        K_VELOCIDAD to 9,
        K_VOLUMEN to 100
    )

    fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("albert", Context.MODE_PRIVATE)

    fun bool(c: Context, k: String): Boolean = prefs(c).getBoolean(k, DEF_BOOL[k] ?: false)
    fun setBool(c: Context, k: String, v: Boolean) = prefs(c).edit().putBoolean(k, v).apply()
    fun int(c: Context, k: String): Int = prefs(c).getInt(k, DEF_INT[k] ?: 0)
    fun setInt(c: Context, k: String, v: Int) = prefs(c).edit().putInt(k, v).apply()

    fun frase(c: Context): String {
        val f = prefs(c).getString(K_FRASE, null)
        return if (f.isNullOrBlank()) FRASE_DEFECTO else f
    }
    fun setFrase(c: Context, f: String) = prefs(c).edit().putString(K_FRASE, f).apply()

    fun cuadros(c: Context): Int = if (int(c, K_CUADROS) == 6) 6 else 4

    fun fotoFile(c: Context, i: Int) = File(c.filesDir, "foto_$i.jpg")
    fun vozFile(c: Context, i: Int) = File(c.filesDir, "voz_$i.m4a")

    data class Slot(
        val i: Int,
        val nombre: String,
        val numero: String,
        val color: Int,
        val emergencia: Boolean,
        val visto: Long
    ) {
        val vacio: Boolean get() = numero.isBlank()
    }

    fun slot(c: Context, i: Int): Slot {
        val p = prefs(c)
        return Slot(
            i = i,
            nombre = p.getString("s${i}_nombre", "") ?: "",
            numero = p.getString("s${i}_numero", "") ?: "",
            color = p.getInt("s${i}_color", PALETA[i % PALETA.size]),
            emergencia = p.getBoolean("s${i}_emerg", false),
            visto = p.getLong("s${i}_visto", 0L)
        )
    }

    fun guardarSlot(c: Context, i: Int, nombre: String, numero: String, color: Int, emergencia: Boolean) {
        val anterior = slot(c, i)
        val e = prefs(c).edit()
            .putString("s${i}_nombre", nombre.trim())
            .putString("s${i}_numero", numero.trim())
            .putInt("s${i}_color", color)
            .putBoolean("s${i}_emerg", emergencia)
        if (anterior.numero != numero.trim()) e.putLong("s${i}_visto", System.currentTimeMillis())
        e.apply()
    }

    fun vaciarSlot(c: Context, i: Int) {
        prefs(c).edit()
            .remove("s${i}_nombre").remove("s${i}_numero").remove("s${i}_color")
            .remove("s${i}_emerg").remove("s${i}_visto")
            .apply()
        fotoFile(c, i).delete()
        vozFile(c, i).delete()
    }

    // ---------- grupos: cada widget muestra un grupo de 6 cuadros

    fun slotGlobal(grupo: Int, k: Int) = grupo * MAX + k

    /** Grupo del widget; si es nuevo, le da el primer grupo libre. */
    fun grupoWidget(c: Context, id: Int, todos: IntArray): Int {
        val p = prefs(c)
        val g = p.getInt("w_$id", -1)
        if (g in 0 until GRUPOS) return g
        val usados = todos.filter { it != id }.map { p.getInt("w_$it", -1) }.filter { it >= 0 }
        val libre = (0 until GRUPOS).firstOrNull { it !in usados } ?: 0
        p.edit().putInt("w_$id", libre).apply()
        return libre
    }

    fun setGrupoWidget(c: Context, id: Int, g: Int) = prefs(c).edit().putInt("w_$id", g).apply()

    fun olvidarWidget(c: Context, id: Int) = prefs(c).edit().remove("w_$id").apply()

    fun grupoTieneContactos(c: Context, g: Int): Boolean =
        (0 until MAX).any { !slot(c, slotGlobal(g, it)).vacio }

    fun marcarVisto(c: Context, i: Int) =
        prefs(c).edit().putLong("s${i}_visto", System.currentTimeMillis()).apply()
}
