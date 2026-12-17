package com.nr.imagelauncher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private val defaultBackendUrl = "https://nr-image-launcher-android.vercel.app"
    // Set your one-time Vercel RELAY_PAIRING_CODE here before building the APK.
    private val pairingCode = "Qwertyuiop1@"
    private lateinit var status: TextView
    private lateinit var backend: EditText
    private lateinit var preview: ImageView
    private val prefs by lazy { getSharedPreferences("nr_connection", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private var selectedUri: Uri? = null
    private var polling = false
    private var lastKnownCoordinates: Pair<Double, Double>? = null

    private var pendingLocationRequestId: String? = null
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val requestId = pendingLocationRequestId
        pendingLocationRequestId = null
        if (requestId != null) {
            if (grants.values.any { it }) {
                thread {
                    val result = try { getForegroundLocation() } catch (e: Exception) { "Unavailable: " + e.message }
                    sendResult(requestId, if (result.startsWith("Unavailable:")) "denied" else "approved", result)
                }
            } else sendResult(requestId, "denied", "Foreground location permission was denied.")
        }
    }

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            preview.setImageURI(uri)
            status.text = "Image selected. Only its filename can be shared after approval."
        }
    }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        status.text = "Permission results received. Location is still requested only after phone approval."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        backend.setText(defaultBackendUrl)
        backend.isEnabled = false
        backend.isFocusable = false
        backend.isClickable = false
        if (!prefs.getString("device", "").isNullOrBlank() && !prefs.getString("token", "").isNullOrBlank()) startPolling() else pairDevice()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22,22,22,22); setBackgroundColor(0xFF101827.toInt()) }
        val scroll = ScrollView(this)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        fun label(s: String, size: Float = 15f) = TextView(this).apply { text=s; textSize=size; setTextColor(0xFFF2F5FA.toInt()); setPadding(0,9,0,9) }
        fun field(hintText: String, secret: Boolean = false) = EditText(this).apply {
            hint=hintText; setSingleLine(true); setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFF9CA3AF.toInt())
            if(secret) inputType= android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        fun button(s: String, f: () -> Unit) = Button(this).apply { text=s; setOnClickListener { f() } }
        panel.addView(label("NR ANDROID CONNECTION", 23f))
        panel.addView(label("Foreground-only · explicit approval · HTTPS"))
        backend=field("Backend URL (automatically configured)")
        backend.isEnabled = false
        backend.isFocusable = false
        backend.isClickable = false
        panel.addView(backend)
        panel.addView(label("Pairing code is configured in the app source."))
        panel.addView(button("SELECT IMAGE") { picker.launch(arrayOf("image/*")) })
        preview=ImageView(this).apply { adjustViewBounds=true; scaleType=ImageView.ScaleType.FIT_CENTER; setBackgroundColor(0xFF263449.toInt()) }
        panel.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,300))
        status=label("Not connected.")
        panel.addView(status)
        panel.addView(button("RUN LOCATION SECURITY TEST") { runLocationSecurityTest() })
        panel.addView(button("OPEN LAST LOCATION IN GOOGLE MAPS") { openLastLocationInMaps() })
        panel.addView(label("Security test checks Android's permission enforcement. It does not bypass permissions or collect location without consent."))
        panel.addView(label("Only PING, DEVICE_STATUS, foreground location and selected-image filename requests are supported. Every remote request needs approval here."))
        scroll.addView(panel); root.addView(scroll); setContentView(root)
    }

    private fun requestJson(path: String, body: JSONObject, auth: String? = null): JSONObject {
        val conn = (URL(backend.text.toString().trim().trimEnd('/') + path).openConnection() as HttpURLConnection)
        conn.requestMethod="POST"; conn.connectTimeout=10000; conn.readTimeout=15000
        conn.setRequestProperty("Content-Type","application/json")
        if(auth != null) conn.setRequestProperty("Authorization","Bearer $auth")
        conn.doOutput=true
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val stream=if(conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text=stream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val json=JSONObject(text)
        if(json.has("error")) throw IllegalStateException(json.getString("error"))
        return json
    }

    private fun pairDevice() {
        val base=defaultBackendUrl
        val code=pairingCode
        if(!base.startsWith("https://") || code.isBlank() || code == "PASTE_YOUR_RELAY_PAIRING_CODE_HERE") { status.text="Set pairingCode in MainActivity.kt before building."; return }
        status.text="Pairing…"
        thread {
            try {
                val conn=(URL(base.trimEnd('/')+"/api/relay").openConnection() as HttpURLConnection)
                conn.requestMethod="POST"; conn.connectTimeout=10000; conn.readTimeout=15000
                conn.setRequestProperty("Content-Type","application/json"); conn.doOutput=true
                conn.outputStream.use { it.write(JSONObject().put("mode","pair").put("pairCode",code).toString().toByteArray()) }
                val stream=if(conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val data=JSONObject(stream.bufferedReader().use { it.readText() }); conn.disconnect()
                if(data.has("error")) throw IllegalStateException(data.getString("error"))
                prefs.edit().putString("backend", defaultBackendUrl)
                    .putString("device", data.getString("deviceId"))
                    .putString("token", data.getString("token")).apply()
                runOnUiThread { startPolling() }
            } catch(e: Exception) { runOnUiThread { status.text="Pairing failed: "+e.message } }
        }
    }

    private fun startPolling() {
        if(polling) return
        polling=true
        status.text="Connected client starting. Keep this app open."
        pollOnce()
    }

    private fun pollOnce() {
        if(!polling || isFinishing) return
        thread {
            try {
                val id=prefs.getString("device","") ?: ""
                val secret=prefs.getString("token","") ?: ""
                val body=JSONObject().put("mode","poll").put("deviceId",id)
                val response=api(body,secret)
                val request=response.optJSONObject("request")
                if(request != null) runOnUiThread { askApproval(request) }
                else runOnUiThread { status.text="Connected · waiting for approved requests" }
            } catch(e: Exception) { runOnUiThread { status.text="Connection: "+e.message } }
            handler.postDelayed({ pollOnce() },3000)
        }
    }

    private fun api(body: JSONObject, secret: String): JSONObject {
        val base=defaultBackendUrl.trimEnd('/')
        val conn=(URL(base+"/api/relay").openConnection() as HttpURLConnection)
        conn.requestMethod="POST"; conn.connectTimeout=10000; conn.readTimeout=15000
        conn.setRequestProperty("Content-Type","application/json"); conn.setRequestProperty("Authorization","Bearer $secret"); conn.doOutput=true
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val stream=if(conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val data=JSONObject(stream.bufferedReader().use { it.readText() }); conn.disconnect()
        if(data.has("error")) throw IllegalStateException(data.getString("error"))
        return data
    }

    private fun askApproval(request: JSONObject) {
        val action=request.optString("action")
        val requestId=request.optString("requestId")
        val message=when(action) {
            "PING" -> "Windows is checking whether this phone is reachable."
            "DEVICE_STATUS" -> "Windows requests basic app/device status."
            "REQUEST_LOCATION" -> "Windows requests your current foreground location."
            "LIST_PICKED_FILES" -> "Windows requests the filename of the image you selected in this app."
            else -> "Unsupported request."
        }
        AlertDialog.Builder(this).setTitle("NR request approval").setMessage(message)
            .setPositiveButton("Approve") { _, _ -> performApproved(action,requestId) }
            .setNegativeButton("Deny") { _, _ -> sendResult(requestId,"denied","User denied request.") }
            .setOnCancelListener { sendResult(requestId,"denied","Approval dismissed.") }.show()
    }

    private fun performApproved(action: String, requestId: String) {
        if (action == "REQUEST_LOCATION" &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            pendingLocationRequestId = requestId
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            return
        }
        thread {
            val result=try {
                when(action) {
                    "PING" -> "PONG"
                    "DEVICE_STATUS" -> "NR Android app is open in foreground."
                    "REQUEST_LOCATION" -> getForegroundLocation()
                    "LIST_PICKED_FILES" -> getSelectedFilename()
                    else -> throw IllegalArgumentException("Unsupported action")
                }
            } catch(e: Exception) { "Unavailable: "+e.message }
            sendResult(requestId, if(result.startsWith("Unavailable:")) "denied" else "approved", result)
        }
    }

    private fun runLocationSecurityTest() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val result = if (!fine && !coarse) {
            "PASS: Android reports Location permission denied. No GPS request was made."
        } else {
            "INFO: Location permission is already granted. The app will only read foreground location after an explicit user action."
        }
        prefs.edit().putString("last_security_test", result).putLong("last_security_test_at", System.currentTimeMillis()).apply()
        status.text = result
    }

    private fun openLastLocationInMaps() {
        val point = lastKnownCoordinates
        if (point == null) {
            status.text = "No permitted location is available yet. Run an approved foreground location request first."
            return
        }
        val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${point.first},${point.second}")
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    }

    private fun getSelectedFilename(): String {
        val uri=selectedUri ?: throw IllegalStateException("Select an image in the app first.")
        var name="selected-image"
        contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { c ->
            if(c.moveToFirst()) name=c.getString(0) ?: name
        }
        return "Selected image: "+name.take(200)
    }

    private fun getForegroundLocation(): String {
        val fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine && !coarse) throw SecurityException("Grant foreground location permission in Android Settings.")
        val manager=getSystemService(LOCATION_SERVICE) as LocationManager
        val providers=manager.getProviders(true)
        var best: Location?=null
        for(provider in providers) {
            try {
                val candidate=manager.getLastKnownLocation(provider)
                if(candidate!=null && (best==null || candidate.time>best!!.time)) best=candidate
            } catch(_: SecurityException) {}
        }
        val loc=best ?: throw IllegalStateException("No recent location available. Enable device location and retry.")
        lastKnownCoordinates = Pair(loc.latitude, loc.longitude)
        return "Latitude=${loc.latitude}, Longitude=${loc.longitude}, AccuracyMeters=${loc.accuracy}"
    }

    private fun sendResult(requestId: String, resultStatus: String, result: String) {
        try {
            val id=prefs.getString("device","") ?: ""
            val secret=prefs.getString("token","") ?: ""
            api(JSONObject().put("mode","result").put("deviceId",id).put("requestId",requestId)
                .put("status",resultStatus).put("result",result),secret)
            runOnUiThread { status.text="Request completed: "+resultStatus }
        } catch(e: Exception) { runOnUiThread { status.text="Could not send result: "+e.message } }
    }

    override fun onDestroy() {
        polling=false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
