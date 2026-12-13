package pe.carlosg.albertllamadas

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Ajustes (para la persona que ayuda). */
class SettingsActivity : Activity() {

    private lateinit var cuerpo: LinearLayout
    private lateinit var listaContactos: LinearLayout
    private lateinit var estadoPermisos: TextView
    private lateinit var estadoUpd: TextView
    private var voz: Voz? = null
    private var nueva: Actualizador.Info? = null

    private val PERMISOS = arrayOf(
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.RECORD_AUDIO
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voz = Voz(this)
        cuerpo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(40))
        }
        val scroll = ScrollView(this)
        scroll.addView(cuerpo)
        setContentView(scroll)

        titulo("Ajustes de Albert_Llamadas", 24f)

        // --- Pantalla
        seccion("Pantalla")
        val grupo = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val r4 = RadioButton(this).apply { text = "4 cuadros"; textSize = 18f; id = View.generateViewId() }
        val r6 = RadioButton(this).apply { text = "6 cuadros"; textSize = 18f; id = View.generateViewId() }
        grupo.addView(r4); grupo.addView(r6)
        grupo.check(if (Store.cuadros(this) == 6) r6.id else r4.id)
        grupo.setOnCheckedChangeListener { _, id ->
            Store.setInt(this, Store.K_CUADROS, if (id == r6.id) 6 else 4)
            cambio()
            dibujarContactos()
        }
        cuerpo.addView(grupo)
        boton("Poner el widget en la pantalla de inicio") { ponerWidget() }

        // --- Contactos
        seccion("Contactos (toca uno para editarlo)")
        listaContactos = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cuerpo.addView(listaContactos)

        // --- Voz
        seccion("Voz")
        texto("Frase de confirmación. Escribe {nombre} donde debe ir el nombre:")
        val frase = EditText(this).apply {
            setText(Store.frase(this@SettingsActivity))
            textSize = 18f
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    Store.setFrase(this@SettingsActivity, s?.toString() ?: "")
                }
            })
        }
        cuerpo.addView(frase)
        interruptor("Usar la voz grabada por un familiar (si el contacto la tiene)", Store.K_VOZ_GRABADA)
        deslizador("Velocidad de la voz", Store.K_VELOCIDAD, 5, 20) { v -> "x" + "%.1f".format(v / 10f) }
        deslizador("Volumen de la voz", Store.K_VOLUMEN, 10, 100) { v -> "$v%" }
        boton("Probar la voz") {
            voz?.hablar(Store.frase(this).replace("{nombre}", "Rosa"))
        }

        // --- Ventana de confirmación
        seccion("Ventana de confirmación")
        interruptor("Repetir el nombre al tocar la foto", Store.K_REPETIR)
        interruptor("Cerrar sola si nadie presiona nada", Store.K_AUTOCERRAR)
        deslizador("Segundos antes de cerrarse", Store.K_SEGUNDOS, 5, 60) { v -> "$v s" }
        interruptor("Vibrar al tocar los botones", Store.K_VIBRAR)

        // --- Llamadas
        seccion("Llamadas")
        interruptor("Marcar llamadas perdidas en las fotos y avisar \"te llamó\"", Store.K_PERDIDAS)
        interruptor("Poner el altavoz al llamar", Store.K_ALTAVOZ)
        interruptor("Resaltar el cuadro de emergencia con borde rojo", Store.K_EMERGENCIA)

        // --- Permisos
        seccion("Permisos")
        estadoPermisos = texto("")
        boton("Dar permisos") { requestPermissions(faltantes(), 10) }

        // --- Actualizaciones
        seccion("Actualizaciones")
        texto("Versión instalada: ${BuildConfig.VERSION_NAME}")
        interruptor("Buscar actualizaciones automáticamente", Store.K_AUTO_UPD)
        estadoUpd = texto("")
        boton("Buscar actualización") { buscarActualizacion() }
    }

    override fun onResume() {
        super.onResume()
        dibujarContactos()
        mostrarPermisos()
    }

    override fun onDestroy() {
        voz?.cerrar()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        mostrarPermisos()
        cambio()
    }

    // ---------- piezas de la pantalla

    private fun titulo(t: String, tam: Float) = TextView(this).apply {
        text = t; textSize = tam; setTypeface(typeface, Typeface.BOLD)
        setTextColor(0xFF1B5E20.toInt())
        cuerpo.addView(this)
    }

    private fun seccion(t: String) {
        val v = TextView(this).apply {
            text = t; textSize = 19f; setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFF2E7D32.toInt())
            setPadding(0, dp(22), 0, dp(6))
        }
        cuerpo.addView(v)
    }

    private fun texto(t: String): TextView = TextView(this).apply {
        text = t; textSize = 16f; setTextColor(0xFF424242.toInt())
        setPadding(0, dp(4), 0, dp(4))
        cuerpo.addView(this)
    }

    private fun boton(t: String, accion: () -> Unit): Button = Button(this).apply {
        text = t; textSize = 16f; isAllCaps = false
        setOnClickListener { accion() }
        cuerpo.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    }

    private fun interruptor(t: String, clave: String) {
        val s = Switch(this).apply {
            text = t; textSize = 17f
            isChecked = Store.bool(this@SettingsActivity, clave)
            setPadding(0, dp(8), 0, dp(8))
            setOnCheckedChangeListener { _, v ->
                Store.setBool(this@SettingsActivity, clave, v)
                cambio()
            }
        }
        cuerpo.addView(s, LinearLayout.LayoutParams(-1, -2))
    }

    private fun deslizador(t: String, clave: String, min: Int, max: Int, fmt: (Int) -> String) {
        val etiqueta = texto("")
        val actual = Store.int(this, clave).coerceIn(min, max)
        etiqueta.text = "$t: ${fmt(actual)}"
        val sb = SeekBar(this).apply {
            this.min = min
            this.max = max
            progress = actual
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, user: Boolean) {
                    etiqueta.text = "$t: ${fmt(v)}"
                    if (user) Store.setInt(this@SettingsActivity, clave, v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        cuerpo.addView(sb, LinearLayout.LayoutParams(-1, dp(40)))
    }

    private fun dibujarContactos() {
        listaContactos.removeAllViews()
        for (i in 0 until Store.cuadros(this)) {
            val s = Store.slot(this, i)
            val fila = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                isClickable = true
                setOnClickListener {
                    startActivity(
                        Intent(this@SettingsActivity, SlotEditActivity::class.java)
                            .putExtra(SlotEditActivity.EXTRA_SLOT, i)
                    )
                }
            }
            val mini = ImageView(this).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(if (s.vacio) 0xFFEEEEEE.toInt() else s.color)
                }
                clipToOutline = true
                scaleType = ImageView.ScaleType.CENTER_CROP
                val bmp = if (s.vacio) null else Imagenes.leer(Store.fotoFile(this@SettingsActivity, i), 150)
                when {
                    bmp != null -> setImageBitmap(bmp)
                    s.vacio -> setImageResource(R.drawable.ic_add)
                    else -> setImageResource(R.drawable.ic_person)
                }
            }
            fila.addView(mini, LinearLayout.LayoutParams(dp(60), dp(60)))
            val nombre = TextView(this).apply {
                textSize = 18f
                setPadding(dp(14), 0, 0, 0)
                text = if (s.vacio) "Cuadro ${i + 1}: vacío (toca para agregar)"
                else {
                    val extras = mutableListOf<String>()
                    if (s.emergencia) extras.add("emergencia")
                    if (Store.vozFile(this@SettingsActivity, i).exists()) extras.add("voz grabada")
                    "Cuadro ${i + 1}: ${s.nombre}\n${s.numero}" +
                        if (extras.isEmpty()) "" else "  (" + extras.joinToString(", ") + ")"
                }
            }
            fila.addView(nombre, LinearLayout.LayoutParams(0, -2, 1f))
            listaContactos.addView(fila)
        }
    }

    private fun faltantes(): Array<String> =
        PERMISOS.filter { !Llamadas.permiso(this, it) }.toTypedArray()

    private fun mostrarPermisos() {
        val f = faltantes()
        estadoPermisos.text = if (f.isEmpty()) "✅ Todos los permisos están dados."
        else "⚠️ Faltan ${f.size} permiso(s). Sin ellos algunas funciones no trabajarán."
    }

    private fun ponerWidget() {
        val mgr = getSystemService(AppWidgetManager::class.java)
        if (mgr != null && mgr.isRequestPinAppWidgetSupported) {
            mgr.requestPinAppWidget(ComponentName(this, CallsWidget::class.java), null, null)
        } else {
            Toast.makeText(
                this,
                "Mantén presionada la pantalla de inicio > Widgets > Albert_Llamadas",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun buscarActualizacion() {
        val info = nueva
        if (info != null) {
            Actualizador.descargarEInstalar(this, info) { estadoUpd.text = it }
            return
        }
        estadoUpd.text = "Buscando…"
        Actualizador.buscar { r ->
            Store.prefs(this).edit().putBoolean("hay_nueva", r != null).apply()
            nueva = r
            if (r == null) {
                estadoUpd.text = "Ya tienes la última versión (o no hay internet)."
            } else {
                estadoUpd.text = "Hay una versión nueva: ${r.version}. Presiona otra vez \"Buscar actualización\" para instalarla."
            }
        }
    }

    private fun cambio() = CallsWidget.actualizarTodos(this)
}
