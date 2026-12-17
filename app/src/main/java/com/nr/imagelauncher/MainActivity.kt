package com.nr.imagelauncher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var imageView: ImageView
    private lateinit var status: TextView

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.filterValues { it }.keys
        status.text = "Permissions granted: " + if (granted.isEmpty()) "none" else granted.joinToString()
        if (hasImagePermission()) openPicker()
    }

    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            imageView.setImageURI(uri)
            status.text = "Image selected. Preview only; image files never execute programs."
        } else {
            status.text = "No image selected."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        requestOnlyChosenPermissions()
    }

    private fun requestOnlyChosenPermissions() {
        val wanted = mutableListOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= 34) {
            wanted.add(Manifest.permission.READ_MEDIA_IMAGES)
            wanted.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        } else if (Build.VERSION.SDK_INT >= 33) {
            wanted.add(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            wanted.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = wanted.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            status.text = "Selected permissions already granted."
            openPicker()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun hasImagePermission(): Boolean {
        val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
                else Manifest.permission.READ_EXTERNAL_STORAGE
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= 34 &&
             checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED)
    }

    private fun openPicker() {
        imagePicker.launch(arrayOf("image/*"))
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
            text = value
            textSize = size
            setTextColor(0xFFF2F5FA.toInt())
            setPadding(0, 10, 0, 10)
        }
        fun action(text: String, onTap: () -> Unit) = Button(this).apply {
            this.text = text
            setOnClickListener { onTap() }
        }

        content.addView(label("NR IMAGE LAUNCHER", 24f))
        content.addView(label("Permission test: Photos/Files and foreground Location only."))
        imageView = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xFF263449.toInt())
        }
        content.addView(imageView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 420
        ))
        content.addView(action("SELECT IMAGE") { openPicker() })
        status = label("Waiting for permission selection.")
        content.addView(status)
        content.addView(label("No camera, microphone, contacts, SMS, phone, background location, or internet permission."))
        content.addView(label("Termux launch: am start -n com.nr.imagelauncher/.MainActivity"))
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
    }
}
