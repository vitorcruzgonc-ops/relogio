
package com.bricka.clock

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType

class MainActivity : Activity() {

    private val client = OkHttpClient()

    private lateinit var ipInput: EditText
    private lateinit var formatSwitch: Switch
    private lateinit var secondsSwitch: Switch
    private lateinit var dateSwitch: Switch
    private lateinit var sizeSeek: SeekBar
    private lateinit var sizeLabel: TextView
    private lateinit var fontSpinner: Spinner
    private lateinit var textColorInput: EditText
    private lateinit var dateColorInput: EditText
    private lateinit var statusLabel: TextView

    private val fonts = listOf(
        "Clássica",
        "Compacta",
        "Digital",
        "Moderna"
    )

    private val fontValues = listOf(
        "classic",
        "compact",
        "digital",
        "modern"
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

        addLabel(root, "TAMANHO DO TEXTO")

        sizeLabel = TextView(this).apply {
            text = "Tamanho: 36"
            setTextColor(Color.WHITE)
        }

        root.addView(sizeLabel)

        sizeSeek = SeekBar(this).apply {
            max = 48
            progress = 20
        }

        root.addView(sizeSeek)

        sizeSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    sizeLabel.text = "Tamanho: ${progress + 16}"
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

        addLabel(root, "FONTE")

        fontSpinner = Spinner(this)

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            fonts
        )

        fontSpinner.adapter = adapter
        root.addView(fontSpinner)

        addSpace(root)

        addLabel(root, "COR DO HORÁRIO (HEX)")

        textColorInput = createInput(
            root,
            "#FFFFFF"
        )

        addLabel(root, "COR DA DATA (HEX)")

        dateColorInput = createInput(
            root,
            "#AAAAAA"
        )

        addSpace(root)

        val saveButton = createButton(
            root,
            "SALVAR CONFIGURAÇÕES"
        ) {
            sendConfiguration()
        }

        val wallpaperButton = createButton(
            root,
            "ESCOLHER PAPEL DE PAREDE"
        ) {
            chooseWallpaper()
        }

        val statusButton = createButton(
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
        val space = TextView(this)
        space.height = 18
        parent.addView(space)
    }

    private fun createSwitch(
        parent: LinearLayout,
        text: String,
        checked: Boolean
    ): Switch {

        val control = Switch(this).apply {
            this.text = text
            this.isChecked = checked
            setTextColor(Color.WHITE)
        }

        parent.addView(control)

        return control
    }

    private fun createInput(
        parent: LinearLayout,
        defaultValue: String
    ): EditText {

        val input = EditText(this).apply {
            setText(defaultValue)
            setTextColor(Color.WHITE)
            setSingleLine(true)
        }

        parent.addView(input)

        return input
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
            )
        )

        return button
    }

    private fun getBaseUrl(): String {

        var address = ipInput.text.toString().trim()

        address = address.removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')

        return "http://$address"
    }

    private fun sendConfiguration() {

        val address = ipInput.text.toString().trim()

        if (address.isEmpty()) {
            showStatus("Informe o IP do ESP32.")
            return
        }

        val fontIndex = fontSpinner.selectedItemPosition

        val json = JSONObject().apply {
            put("format24", formatSwitch.isChecked)
            put("showSeconds", secondsSwitch.isChecked)
            put("showDate", dateSwitch.isChecked)
            put("textSize", sizeSeek.progress + 16)
            put("textColor", textColorInput.text.toString())
            put("dateColor", dateColorInput.text.toString())
            put("font", fontValues[fontIndex])
        }

        val body = RequestBody.create(
          "application/json".toMediaType(),
            json.toString()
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
                    runOnUiThread {
                        showStatus(
                            "Erro de conexão: ${e.message}"
                        )
                    }
                }

                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    val success = response.isSuccessful
                    response.close()

                    runOnUiThread {
                        showStatus(
                            if (success)
                                "Configurações enviadas!"
                            else
                                "Erro ao salvar configurações."
                        )
                    }
                }
            }
        )
    }

    private fun checkConnection() {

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
                    runOnUiThread {
                        showStatus(
                            "ESP32 não encontrado: ${e.message}"
                        )
                    }
                }

                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    val success = response.isSuccessful
                    response.close()

                    runOnUiThread {
                        showStatus(
                            if (success)
                                "ESP32 conectado!"
                            else
                                "ESP32 respondeu com erro."
                        )
                    }
                }
            }
        )
    }

    private fun chooseWallpaper() {

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "image/jpeg"
            addCategory(Intent.CATEGORY_OPENABLE)
        }

        startActivityForResult(intent, PICK_IMAGE)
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
                ?: throw IOException("Não foi possível ler a imagem.")

            val imageBody = RequestBody.create(
               "image/jpeg".toMediaType(),
                bytes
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
                        runOnUiThread {
                            showStatus(
                                "Erro ao enviar imagem: ${e.message}"
                            )
                        }
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response
                    ) {
                        val success = response.isSuccessful
                        response.close()

                        runOnUiThread {
                            showStatus(
                                if (success)
                                    "Papel de parede enviado!"
                                else
                                    "Erro ao enviar papel de parede."
                            )
                        }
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
            statusLabel.text = message
        }
    }
}
