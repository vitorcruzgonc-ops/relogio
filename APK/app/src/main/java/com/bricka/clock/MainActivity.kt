package com.bricka.clock

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.*
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class MainActivity : Activity() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private lateinit var ipInput: EditText
    private lateinit var formatSwitch: Switch
    private lateinit var secondsSwitch: Switch
    private lateinit var dateSwitch: Switch
    private lateinit var sizeSeek: SeekBar
    private lateinit var sizeLabel: TextView
    private lateinit var fontSpinner: Spinner
    private lateinit var timeColorPreview: View
    private lateinit var dateColorPreview: View
    private lateinit var statusLabel: TextView

    private var timeColor: Int = Color.WHITE
    private var dateColor: Int = Color.rgb(170, 170, 170)

    private val fonts = listOf(
        "Clássica",
        "Sans",
        "Sans em negrito"
    )

    private val fontValues = listOf(
        "classic",
        "sans",
        "sans_bold"
    )

    private val PICK_IMAGE = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(18, 20, 28))
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        val title = TextView(this).apply {
            text = "BRICKA CLOCK"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Painel de configuração do relógio"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        root.addView(subtitle)

        addSpace(root)

        addLabel(root, "ENDEREÇO DO ESP32")

        ipInput = EditText(this).apply {
            hint = "Exemplo: 192.168.1.100"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }

        root.addView(ipInput)

        addSpace(root)

        formatSwitch = createSwitch(
            root,
            "Formato de 24 horas",
            true
        )

        secondsSwitch = createSwitch(
            root,
            "Mostrar segundos",
            true
        )

        dateSwitch = createSwitch(
            root,
            "Mostrar data",
            true
        )

        addSpace(root)

        addLabel(root, "TAMANHO DA FONTE")

        sizeLabel = TextView(this).apply {
            text = "Nível: 2"
            setTextColor(Color.WHITE)
        }

        root.addView(sizeLabel)

        sizeSeek = SeekBar(this).apply {
            max = 3
            progress = 1
        }

        root.addView(sizeSeek)

        sizeSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    sizeLabel.text = "Nível: ${progress + 1}"
                }

                override fun onStartTrackingTouch(
                    seekBar: SeekBar?
                ) {}

                override fun onStopTrackingTouch(
                    seekBar: SeekBar?
                ) {}
            }
        )

        addSpace(root)

        addLabel(root, "TIPO DE FONTE")

        fontSpinner = Spinner(this)

        fontSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            fonts
        )

        root.addView(fontSpinner)

        addSpace(root)

        addLabel(root, "COR DO HORÁRIO")

        timeColorPreview = createColorPreview(
            root,
            timeColor
        )

        addSpectrumPicker(root, timeColor) { selected ->
            timeColor = selected
            timeColorPreview.setBackgroundColor(selected)
        }

        addSpace(root)

        addLabel(root, "COR DA DATA")

        dateColorPreview = createColorPreview(
            root,
            dateColor
        )

        addSpectrumPicker(root, dateColor) { selected ->
            dateColor = selected
            dateColorPreview.setBackgroundColor(selected)
        }

        addSpace(root)

        createButton(
            root,
            "SALVAR CONFIGURAÇÕES"
        ) {
            sendConfiguration()
        }

        createButton(
            root,
            "REINICIAR BRICKA CLOCK"
        ) {
            confirmReset()
        }

        createButton(
            root,
            "ESCOLHER PAPEL DE PAREDE"
        ) {
            chooseWallpaper()
        }

        createButton(
            root,
            "TESTAR CONEXÃO"
        ) {
            checkConnection()
        }

        statusLabel = TextView(this).apply {
            text = "Aguardando conexão..."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 12)
        }

        root.addView(statusLabel)

        setContentView(scroll)
    }

    private fun addLabel(
        parent: LinearLayout,
        text: String
    ) {
        val label = TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 12, 0, 4)
        }

        parent.addView(label)
    }

    private fun addSpace(parent: LinearLayout) {
        val space = View(this)

        space.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            16
        )

        parent.addView(space)
    }

    private fun createSwitch(
        parent: LinearLayout,
        text: String,
        checked: Boolean
    ): Switch {

        val control = Switch(this).apply {
            this.text = text
            isChecked = checked
            setTextColor(Color.WHITE)
        }

        parent.addView(control)

        return control
    }

    private fun createButton(
        parent: LinearLayout,
        text: String,
        action: () -> Unit
    ): Button {

        val button = Button(this).apply {
            this.text = text
            setOnClickListener {
                action()
            }
        }

        parent.addView(
            button,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        return button
    }

    private fun createColorPreview(
        parent: LinearLayout,
        color: Int
    ): View {

        val preview = View(this).apply {
            setBackgroundColor(color)
        }

        parent.addView(
            preview,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                34
            ).apply {
                topMargin = 6
                bottomMargin = 8
            }
        )

        return preview
    }

    private fun addSpectrumPicker(
        parent: LinearLayout,
        initialColor: Int,
        onColorChanged: (Int) -> Unit
    ) {

        val spectrum = HueSpectrumView(this).apply {
            setInitialColor(initialColor)
            onColorSelected = onColorChanged
        }

        parent.addView(
            spectrum,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                54
            )
        )

        val hint = TextView(this).apply {
            text = "Toque ou arraste no espectro para escolher a cor"
            textSize = 11f
            setTextColor(Color.LTGRAY)
        }

        parent.addView(hint)
    }

    private fun getBaseUrl(): String {

        var address = ipInput.text.toString().trim()

        address = address.removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')

        return "http://$address"
    }

    private fun validAddress(): Boolean {

        if (ipInput.text.toString().trim().isEmpty()) {
            showStatus("Informe o IP do ESP32.")
            return false
        }

        return true
    }

    private fun rgbObject(color: Int): JSONObject {

        return JSONObject().apply {
            put("r", Color.red(color))
            put("g", Color.green(color))
            put("b", Color.blue(color))
        }
    }

    private fun sendConfiguration() {

        if (!validAddress()) return

        val fontIndex = fontSpinner.selectedItemPosition
            .coerceIn(fontValues.indices)

        val json = JSONObject().apply {

            put("format24", formatSwitch.isChecked)
            put("showSeconds", secondsSwitch.isChecked)
            put("showDate", dateSwitch.isChecked)

            put("textSize", sizeSeek.progress + 1)

            put("textColor", rgbObject(timeColor))
            put("dateColor", rgbObject(dateColor))

            put("font", fontValues[fontIndex])
        }

        val body = json.toString().toRequestBody(
            "application/json".toMediaType()
        )

        val request = Request.Builder()
            .url("${getBaseUrl()}/api/config")
            .post(body)
            .build()

        showStatus("Enviando configurações...")

        client.newCall(request).enqueue(
            object : Callback {

                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    showStatus(
                        "Erro de conexão: ${e.message}"
                    )
                }

                override fun onResponse(
                    call: Call,
                    response: Response
                ) {

                    val success = response.isSuccessful
                    val responseText = response.body?.string().orEmpty()

                    response.close()

                    showStatus(
                        if (success)
                            "Configurações enviadas!"
                        else
                            "Erro ao salvar (${response.code}): $responseText"
                    )
                }
            }
        )
    }

    private fun checkConnection() {

        if (!validAddress()) return

        val request = Request.Builder()
            .url("${getBaseUrl()}/api/status")
            .get()
            .build()

        showStatus("Verificando ESP32...")

        client.newCall(request).enqueue(
            object : Callback {

                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    showStatus(
                        "ESP32 não encontrado: ${e.message}"
                    )
                }

                override fun onResponse(
                    call: Call,
                    response: Response
                ) {

                    val success = response.isSuccessful
                    val details = response.body?.string().orEmpty()

                    response.close()

                    showStatus(
                        if (success)
                            "ESP32 conectado! $details"
                        else
                            "ESP32 respondeu com erro (${response.code})."
                    )
                }
            }
        )
    }

    private fun confirmReset() {

        if (!validAddress()) return

        android.app.AlertDialog.Builder(this)
            .setTitle("Reiniciar BRICKA CLOCK?")
            .setMessage(
                "O ESP32 será reiniciado. Deseja continuar?"
            )
            .setNegativeButton("CANCELAR", null)
            .setPositiveButton("REINICIAR") { _, _ ->
                resetDevice()
            }
            .show()
    }

    private fun resetDevice() {

        val request = Request.Builder()
            .url("${getBaseUrl()}/api/reset")
            .post(
                "{}".toRequestBody(
                    "application/json".toMediaType()
                )
            )
            .build()

        showStatus("Solicitando reinicialização...")

        client.newCall(request).enqueue(
            object : Callback {

                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    showStatus(
                        "Comando enviado ou conexão interrompida: ${e.message}"
                    )
                }

                override fun onResponse(
                    call: Call,
                    response: Response
                ) {

                    val success = response.isSuccessful

                    response.close()

                    showStatus(
                        if (success)
                            "Reinicialização solicitada."
                        else
                            "Não foi possível reiniciar (${response.code})."
                    )
                }
            }
        )
    }

    private fun chooseWallpaper() {

        val intent = Intent(
            Intent.ACTION_OPEN_DOCUMENT
        ).apply {

            type = "image/jpeg"

            addCategory(
                Intent.CATEGORY_OPENABLE
            )
        }

        startActivityForResult(
            intent,
            PICK_IMAGE
        )
    }

    @Deprecated("Usado para compatibilidade com Android")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {

        super.onActivityResult(
            requestCode,
            resultCode,
            data
        )

        if (
            requestCode == PICK_IMAGE &&
            resultCode == RESULT_OK &&
            data?.data != null
        ) {
            uploadWallpaper(data.data!!)
        }
    }

    private fun uploadWallpaper(uri: Uri) {

        try {

            val bytes = contentResolver
                .openInputStream(uri)
                ?.use { it.readBytes() }
                ?: throw IOException(
                    "Não foi possível ler a imagem."
                )

            val imageBody = bytes.toRequestBody(
                "image/jpeg".toMediaType()
            )

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    "wallpaper.jpg",
                    imageBody
                )
                .build()

            val request = Request.Builder()
                .url("${getBaseUrl()}/api/wallpaper")
                .post(multipart)
                .build()

            showStatus("Enviando papel de parede...")

            client.newCall(request).enqueue(
                object : Callback {

                    override fun onFailure(
                        call: Call,
                        e: IOException
                    ) {
                        showStatus(
                            "Erro ao enviar imagem: ${e.message}"
                        )
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response
                    ) {

                        val success = response.isSuccessful

                        response.close()

                        showStatus(
                            if (success)
                                "Papel de parede enviado!"
                            else
                                "Erro ao enviar papel de parede."
                        )
                    }
                }
            )

        } catch (e: Exception) {

            showStatus(
                "Erro ao abrir imagem: ${e.message}"
            )
        }
    }

    private fun showStatus(message: String) {

        runOnUiThread {
            if (::statusLabel.isInitialized) {
                statusLabel.text = message
            }
        }
    }

    private class HueSpectrumView(
        context: android.content.Context
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val markerPaint = Paint(
            Paint.ANTI_ALIAS_FLAG
        ).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.WHITE
        }

        private var hue = 0f

        var onColorSelected: ((Int) -> Unit)? = null

        fun setInitialColor(color: Int) {

            val hsv = FloatArray(3)

            Color.colorToHSV(color, hsv)

            hue = hsv[0]

            invalidate()
        }

        override fun onDraw(canvas: Canvas) {

            super.onDraw(canvas)

            val left = 2f
            val top = 5f
            val right = width - 2f
            val bottom = height - 5f

            val colors = intArrayOf(
                Color.RED,
                Color.YELLOW,
                Color.GREEN,
                Color.CYAN,
                Color.BLUE,
                Color.MAGENTA,
                Color.RED
            )

            paint.shader = LinearGradient(
                left,
                0f,
                right,
                0f,
                colors,
                null,
                Shader.TileMode.CLAMP
            )

            val radius = 12f

            canvas.drawRoundRect(
                left,
                top,
                right,
                bottom,
                radius,
                radius,
                paint
            )

            paint.shader = null

            val x = left + (hue / 360f) * (right - left)

            canvas.drawCircle(
                x,
                (top + bottom) / 2f,
                13f,
                markerPaint
            )
        }

        override fun onTouchEvent(
            event: MotionEvent
        ): Boolean {

            when (event.action) {

                MotionEvent.ACTION_DOWN,
                MotionEvent.ACTION_MOVE,
                MotionEvent.ACTION_UP -> {

                    val usableWidth = (
                        width - 4f
                    ).coerceAtLeast(1f)

                    val fraction = (
                        (event.x - 2f) / usableWidth
                    ).coerceIn(0f, 1f)

                    hue = fraction * 360f

                    val color = Color.HSVToColor(
                        floatArrayOf(
                            hue,
                            1f,
                            1f
                        )
                    )

                    onColorSelected?.invoke(color)

                    invalidate()

                    return true
                }
            }

            return true
        }
    }
}
