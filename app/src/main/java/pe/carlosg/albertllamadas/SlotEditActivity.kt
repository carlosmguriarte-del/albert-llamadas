package pe.carlosg.albertllamadas

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Editar un cuadro: contacto, foto, color, emergencia y voz grabada. */
class SlotEditActivity : Activity() {

    companion object {
        const val EXTRA_SLOT = "slot"
        private const val REQ_CONTACTO = 1
        private const val REQ_GALERIA = 2
        private const val PERM_CONTACTOS = 10
        private const val PERM_MICRO = 11
    }

    private var i = 0
    private lateinit var cuerpo: LinearLayout
    private lateinit var vista: ImageView
    private lateinit var nombre: EditText
    private lateinit var numero: EditText
    private lateinit var emergencia: Switch
    private lateinit var btnGrabar: Button
    private lateinit var estadoVoz: TextView
    private val colores = mutableListOf<View>()

    private var colorElegido = 0
    private var fotoNueva: Bitmap? = null
    private var quitarFoto = false
    private var grabadora: MediaRecorder? = null
    private var voz: Voz? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        i = intent.getIntExtra(EXTRA_SLOT, 0).coerceIn(0, Store.TOTAL - 1)
        val s = Store.slot(this, i)
        colorElegido = s.color
        voz = Voz(this)

        cuerpo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(40))
        }
        val scroll = ScrollView(this)
        scroll.addView(cuerpo)
        setContentView(scroll)

        TextView(this).apply {
            text = "Grupo ${i / Store.MAX + 1} · Cuadro ${i % Store.MAX + 1}"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFF1B5E20.toInt())
            cuerpo.addView(this)
        }

        vista = ImageView(this).apply {
            clipToOutline = true
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val contVista = LinearLayout(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        contVista.addView(vista, LinearLayout.LayoutParams(dp(170), dp(170)))
        cuerpo.addView(contVista, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        boton("Elegir de mis contactos") { elegirContacto() }

        etiqueta("Nombre que dirá la voz (puede ser un apodo, ej. \"mamá Rosa\")")
        nombre = EditText(this).apply {
            setText(s.nombre); textSize = 18f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        cuerpo.addView(nombre)

        etiqueta("Número de teléfono")
        numero = EditText(this).apply {
            setText(s.numero); textSize = 18f
            inputType = InputType.TYPE_CLASS_PHONE
        }
        cuerpo.addView(numero)

        etiqueta("Foto")
        boton("Elegir foto de la galería") {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_GALERIA)
        }
        boton("Quitar foto") {
            fotoNueva = null
            quitarFoto = true
            refrescarVista()
        }

        etiqueta("Color de fondo (ayuda a reconocer a la persona)")
        val filaColores = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (c in Store.PALETA) {
            val v = View(this)
            v.setOnClickListener {
                colorElegido = c
                pintarColores()
                refrescarVista()
            }
            v.tag = c
            colores.add(v)
            filaColores.addView(v, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }
        cuerpo.addView(filaColores)

        emergencia = Switch(this).apply {
            text = "Cuadro de emergencia (borde rojo)"
            textSize = 17f
            isChecked = s.emergencia
            setPadding(0, dp(14), 0, dp(8))
        }
        cuerpo.addView(emergencia, LinearLayout.LayoutParams(-1, -2))

        etiqueta("Voz grabada (opcional)")
        TextView(this).apply {
            text = "Graba la frase completa con tu voz, por ejemplo: \"¿Quieres llamar a tu hija Rosa?\". " +
                "Se usa si en Ajustes está activada la voz grabada."
            textSize = 15f
            setTextColor(0xFF616161.toInt())
            cuerpo.addView(this)
        }
        estadoVoz = TextView(this).apply { textSize = 16f; setPadding(0, dp(6), 0, 0) }
        cuerpo.addView(estadoVoz)
        btnGrabar = boton("🎙  Grabar") { alternarGrabacion() }
        boton("▶  Escuchar la voz grabada") {
            val f = Store.vozFile(this, i)
            if (f.exists()) voz?.reproducir(f) else aviso("Todavía no hay voz grabada.")
        }
        boton("Borrar la voz grabada") {
            Store.vozFile(this, i).delete()
            mostrarEstadoVoz()
        }

        val guardar = boton("GUARDAR") { guardar() }
        guardar.background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(0xFF2E7D32.toInt()) }
        guardar.setTextColor(0xFFFFFFFF.toInt())
        (guardar.layoutParams as LinearLayout.LayoutParams).topMargin = dp(24)

        val vaciar = boton("Vaciar este cuadro") { confirmarVaciar() }
        vaciar.setTextColor(0xFFC62828.toInt())

        pintarColores()
        refrescarVista()
        mostrarEstadoVoz()
    }

    override fun onDestroy() {
        detenerGrabacion()
        voz?.cerrar()
        super.onDestroy()
    }

    // ---------- piezas

    private fun etiqueta(t: String) {
        TextView(this).apply {
            text = t; textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(0xFF2E7D32.toInt())
            setPadding(0, dp(18), 0, dp(4))
            cuerpo.addView(this)
        }
    }

    private fun boton(t: String, accion: () -> Unit): Button = Button(this).apply {
        text = t; textSize = 16f; isAllCaps = false
        setOnClickListener { accion() }
        cuerpo.addView(this, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    }

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun pintarColores() {
        for (v in colores) {
            val c = v.tag as Int
            v.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(c)
                if (c == colorElegido) setStroke(dp(5), 0xFF212121.toInt())
            }
        }
    }

    private fun refrescarVista() {
        vista.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(colorElegido)
        }
        val bmp = fotoNueva ?: if (quitarFoto) null else Imagenes.leer(Store.fotoFile(this, i), 500)
        if (bmp != null) {
            vista.setImageBitmap(bmp)
            vista.scaleType = ImageView.ScaleType.CENTER_CROP
        } else {
            vista.setImageResource(R.drawable.ic_person)
            vista.scaleType = ImageView.ScaleType.FIT_CENTER
        }
    }

    private fun mostrarEstadoVoz() {
        estadoVoz.text = if (Store.vozFile(this, i).exists()) "✅ Este contacto tiene voz grabada."
        else "Sin voz grabada (se usará la voz automática)."
    }

    // ---------- contacto

    private fun elegirContacto() {
        if (!Llamadas.permiso(this, Manifest.permission.READ_CONTACTS)) {
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), PERM_CONTACTOS)
            return
        }
        abrirSelectorContactos()
    }

    private fun abrirSelectorContactos() {
        try {
            startActivityForResult(
                Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI),
                REQ_CONTACTO
            )
        } catch (_: Exception) {
            aviso("No se pudo abrir la lista de contactos.")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res != RESULT_OK) return
        val uri = data?.data ?: return
        when (req) {
            REQ_CONTACTO -> leerContacto(uri)
            REQ_GALERIA -> {
                val bmp = Imagenes.cargarCuadrada(this, uri)
                if (bmp != null) {
                    fotoNueva = bmp
                    quitarFoto = false
                    refrescarVista()
                } else aviso("No se pudo abrir esa foto.")
            }
        }
    }

    private fun leerContacto(uri: Uri) {
        try {
            contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI
                ),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    nombre.setText(c.getString(0) ?: "")
                    numero.setText(c.getString(1) ?: "")
                    val foto = c.getString(2)
                    if (!foto.isNullOrBlank()) {
                        val bmp = Imagenes.cargarCuadrada(this, Uri.parse(foto))
                        if (bmp != null) {
                            fotoNueva = bmp
                            quitarFoto = false
                        }
                    }
                    refrescarVista()
                }
            }
        } catch (_: Exception) {
            aviso("No se pudo leer el contacto.")
        }
    }

    // ---------- voz grabada

    private fun alternarGrabacion() {
        if (grabadora != null) {
            detenerGrabacion()
            aviso("Voz guardada.")
            mostrarEstadoVoz()
            return
        }
        if (!Llamadas.permiso(this, Manifest.permission.RECORD_AUDIO)) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), PERM_MICRO)
            return
        }
        try {
            voz?.detener()
            val f = Store.vozFile(this, i)
            f.delete()
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96000)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            grabadora = r
            btnGrabar.text = "⏹  Detener y guardar"
            estadoVoz.text = "🔴 Grabando… habla ahora."
        } catch (_: Exception) {
            grabadora = null
            aviso("No se pudo grabar.")
        }
    }

    private fun detenerGrabacion() {
        val r = grabadora ?: return
        try {
            r.stop()
        } catch (_: Exception) {
            Store.vozFile(this, i).delete()
        }
        r.release()
        grabadora = null
        if (::btnGrabar.isInitialized) btnGrabar.text = "🎙  Grabar"
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        when (code) {
            // Aunque niegue el permiso, el selector igual funciona (sin la foto del contacto).
            PERM_CONTACTOS -> abrirSelectorContactos()
            PERM_MICRO -> if (Llamadas.permiso(this, Manifest.permission.RECORD_AUDIO)) alternarGrabacion()
        }
    }

    // ---------- guardar / vaciar

    private fun guardar() {
        if (grabadora != null) detenerGrabacion()
        val nom = nombre.text.toString().trim()
        val num = numero.text.toString().trim()
        if (num.isBlank()) { aviso("Falta el número de teléfono."); return }
        if (nom.isBlank()) { aviso("Falta el nombre."); return }
        Store.guardarSlot(this, i, nom, num, colorElegido, emergencia.isChecked)
        val f = Store.fotoFile(this, i)
        val nueva = fotoNueva
        if (nueva != null) Imagenes.guardar(nueva, f) else if (quitarFoto) f.delete()
        CallsWidget.actualizarTodos(this)
        aviso("Guardado.")
        finish()
    }

    private fun confirmarVaciar() {
        AlertDialog.Builder(this)
            .setMessage("¿Vaciar el cuadro ${i % Store.MAX + 1} del grupo ${i / Store.MAX + 1}? Se borran el contacto, la foto y la voz grabada.")
            .setPositiveButton("Vaciar") { _, _ ->
                detenerGrabacion()
                Store.vaciarSlot(this, i)
                CallsWidget.actualizarTodos(this)
                finish()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
