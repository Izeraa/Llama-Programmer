package org.wayland.llamaprogrammer

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import org.wayland.commoncore.ModelCatalog
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Interface inicial independente; o Grifo Agent permanece no PC, fora deste APK. */
class LlamaProgrammerActivity : AppCompatActivity() {
    private lateinit var selectedFileText: TextView
    private lateinit var statusText: TextView
    private lateinit var portInput: EditText
    private lateinit var lanCheck: CheckBox
    private var selectedModel: File? = null

    private val openModel = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) importModel(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LlamaProgrammerService.ensureRunning(this)
        setContentView(buildUi())
        refreshStatus()
    }

    private fun buildUi(): android.view.View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 32)
        }
        fun label(text: String, size: Float = 16f) = TextView(this).apply {
            this.text = text
            textSize = size
            setPadding(0, 10, 0, 10)
        }
        fun button(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }

        root.addView(label("🦙 Llama Programmer", 24f))
        root.addView(label("llamafile • modelos locais • servidor de inferência"))
        root.addView(label("Presets compartilhados: ${ModelCatalog.qwenPresets.size}", 13f))
        selectedFileText = label("Nenhum arquivo .llamafile selecionado")
        root.addView(selectedFileText)
        root.addView(button("Selecionar arquivo .llamafile") {
            openModel.launch(arrayOf("*/*"))
        })

        portInput = EditText(this).apply {
            hint = "Porta do servidor"
            setText("8080")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        root.addView(portInput)
        lanCheck = CheckBox(this).apply {
            text = "Permitir acesso pela rede local (LAN)"
            isChecked = false
        }
        root.addView(lanCheck)
        root.addView(button("Iniciar servidor llamafile") { startLlamafile() })
        root.addView(button("Parar servidor") {
            LlamaProgrammerService.stopServerOnly(this)
            refreshStatus()
        })
        root.addView(button("Verificar servidor") { checkServer() })

        statusText = label("Servidor parado.")
        root.addView(statusText)
        root.addView(label("API: GET /health · GET /v1/models · POST /v1/chat/completions", 13f))
        root.addView(label(
            "Grifo Agent é um projeto Rust/Linux independente no PC. Ele se conecta a este servidor; não é executado no aplicativo.",
            13f
        ))
        return ScrollView(this).apply { addView(root) }
    }

    private fun importModel(uri: Uri) {
        try {
            val dir = File(getExternalFilesDir(null), "models").apply { mkdirs() }
            val cursor = contentResolver.query(uri, null, null, null, null)
            val displayName = cursor?.use {
                val index = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (it.moveToFirst() && index >= 0) it.getString(index) else null
            }
            val name = (displayName ?: "model-${System.currentTimeMillis()}.llamafile")
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
            if (!name.endsWith(".llamafile", true)) {
                statusText.text = "Selecione um arquivo .llamafile. GGUF isolado ainda não é executável nesta versão."
                return
            }
            val dest = File(dir, name)
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Não foi possível abrir o arquivo." }
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            selectedModel = dest
            selectedFileText.text = "Modelo: ${dest.name}\n${dest.absolutePath}"
            statusText.text = "Arquivo importado. Pronto para iniciar."
        } catch (e: Exception) {
            statusText.text = "Falha ao importar: ${e.message}"
        }
    }

    private fun startLlamafile() {
        val model = selectedModel?.takeIf { it.isFile }
        if (model == null) {
            statusText.text = "Selecione primeiro um arquivo .llamafile."
            return
        }
        val port = portInput.text.toString().toIntOrNull()?.takeIf { it in 1024..65535 }
        if (port == null) {
            statusText.text = "Informe uma porta entre 1024 e 65535."
            return
        }
        val host = if (lanCheck.isChecked) "0.0.0.0" else "127.0.0.1"
        val command = listOf(
            "sh", model.absolutePath, "--server", "--nobrowser",
            "--host", host, "--port", port.toString()
        )
        LlamaProgrammerService.startServer(
            this, command, model.parentFile?.absolutePath ?: filesDir.absolutePath, model.name, port
        )
        statusText.text = "Solicitado início do servidor em http://$host:$port"
        Toast.makeText(this, "Comando enviado ao serviço llamafile", Toast.LENGTH_SHORT).show()
    }

    private fun checkServer() {
        val port = portInput.text.toString().toIntOrNull() ?: 8080
        Thread {
            val result = try {
                val conn = URL("http://127.0.0.1:$port/health").openConnection() as HttpURLConnection
                conn.connectTimeout = 1800
                conn.readTimeout = 1800
                val code = conn.responseCode
                conn.disconnect()
                "Resposta HTTP $code em http://127.0.0.1:$port"
            } catch (e: Exception) {
                "Servidor ainda não respondeu: ${e.message}"
            }
            runOnUiThread { statusText.text = result }
        }.start()
    }

    private fun refreshStatus() {
        statusText.text = if (LlamaProgrammerService.isServerRunning) {
            "Servidor ativo: ${LlamaProgrammerService.activeServerLabel} (:${LlamaProgrammerService.serverPort})"
        } else "Servidor parado."
    }
}
