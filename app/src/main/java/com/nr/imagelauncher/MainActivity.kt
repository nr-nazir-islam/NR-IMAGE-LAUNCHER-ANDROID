package com.nr.imagelauncher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.net.Socket
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var imageView: ImageView
    private lateinit var status: TextView
    private lateinit var hostInput: EditText
    private lateinit var portInput: EditText
    private lateinit var tokenInput: EditText

    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            imageView.setImageURI(uri)
            status.text = "Image selected. Preview only — images never execute programs."
        } else status.text = "No image selected. You can choose one later."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        window.decorView.post { imagePicker.launch(arrayOf("image/*")) }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xFF101827.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        fun label(value: String, size: Float = 16f) = TextView(this).apply {
            text = value; textSize = size; setTextColor(0xFFF2F5FA.toInt()); setPadding(0, 10, 0, 10)
        }
        fun field(hintText: String, value: String = "") = EditText(this).apply {
            hint = hintText; setSingleLine(true); setText(value)
            setTextColor(-1); setHintTextColor(0xFF9AA8BA.toInt()); setPadding(16, 8, 16, 8)
            setBackgroundColor(0xFF263449.toInt())
        }
        fun action(text: String, onTap: () -> Unit) = Button(this).apply {
            this.text = text; setOnClickListener { onTap() }
        }
        content.addView(label("NR IMAGE LAUNCHER", 24f))
        content.addView(label("Choose an image. It is displayed only; it cannot run code."))
        imageView = ImageView(this).apply {
            adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xFF263449.toInt())
        }
        content.addView(imageView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 420))
        content.addView(action("SELECT IMAGE") { imagePicker.launch(arrayOf("image/*")) })
        content.addView(label("WINDOWS TERMINAL BRIDGE", 20f))
        content.addView(label("Start the included PowerShell bridge on your PC. Enter its LAN IP and pairing token."))
        hostInput = field("PC IPv4 address (example: 192.168.0.10)")
        portInput = field("Port", "47821")
        tokenInput = field("6-digit pairing token")
        content.addView(hostInput); content.addView(portInput); content.addView(tokenInput)
        content.addView(action("CONNECT / TEST") { sendBridgeCommand("PING") })
        content.addView(label("Read-only commands"))
        listOf(
            "HOSTNAME" to "PC NAME", "WHOAMI" to "WINDOWS USER",
            "IPCONFIG" to "NETWORK INFO", "LIST_DOWNLOADS" to "DOWNLOADS LOCATION",
            "LIST_DESKTOP" to "DESKTOP LOCATION", "LIST_DOCUMENTS" to "DOCUMENTS LOCATION"
        ).forEach { (cmd, title) -> content.addView(action(title) { sendBridgeCommand(cmd) }) }
        status = label("Not connected. Connection is optional and starts only when you tap a button.")
        content.addView(status)
        content.addView(label("Safety: no administrator access, no arbitrary command entry, no hidden execution."))
        scroll.addView(content); root.addView(scroll); setContentView(root)
    }

    private fun sendBridgeCommand(command: String) {
        val host = hostInput.text.toString().trim()
        val port = portInput.text.toString().trim().toIntOrNull()
        val token = tokenInput.text.toString().trim()
        if (host.isBlank() || port == null || port !in 1..65535 || token.length != 6) {
            status.text = "Enter PC IPv4, valid port, and the 6-digit token shown in Windows Terminal."
            return
        }
        status.text = "Connecting…"
        thread {
            val result = try {
                Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress(host, port), 4000)
                    socket.soTimeout = 5000
                    socket.getOutputStream().bufferedWriter().use { out ->
                        out.write("$token|$command\n"); out.flush()
                        socket.getInputStream().bufferedReader().readText().ifBlank { "Empty response." }
                    }
                }
            } catch (e: Exception) {
                "Connection failed: ${e.message ?: "check IP, port, token, and Windows Firewall"}"
            }
            runOnUiThread { status.text = result.take(3000) }
        }
    }
}
