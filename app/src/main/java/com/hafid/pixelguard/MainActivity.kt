package com.hafid.pixelguard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate

class MainActivity : AppCompatActivity() {

    private lateinit var accessibilityBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val areaSpinner = findViewById<Spinner>(R.id.areaSpinner)
        val intervalInput = findViewById<EditText>(R.id.intervalInput)
        val blockSizeSpinner = findViewById<Spinner>(R.id.blockSizeSpinner)
        val alphaSeekBar = findViewById<SeekBar>(R.id.alphaSeekBar)
        val alphaLabel = findViewById<TextView>(R.id.alphaLabel)
        val startBtn = findViewById<Button>(R.id.startBtn)
        val stopBtn = findViewById<Button>(R.id.stopBtn)
        accessibilityBtn = findViewById(R.id.accessibilityBtn)

        val areaOptions = arrayOf(
            "Seluruh Layar (Full Screen)",
            "Hanya Status Bar & Navigation Bar"
        )
        areaSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, areaOptions)
        areaSpinner.setSelection(1)

        val blockOptions = arrayOf(
            "1x1 Piksel (Ultra Halus)",
            "2x2 Piksel (Optimal PenTile Note20U)",
            "4x4 Piksel (Terlihat)"
        )
        blockSizeSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, blockOptions)
        blockSizeSpinner.setSelection(1)

        alphaSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = Math.round((progress / 255f) * 100)
                alphaLabel.text = "Intensitas Pemadaman Piksel: $pct% ($progress/255)"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        startBtn.setOnClickListener {
            PixelAccessibilityService.barsOnlyMode = (areaSpinner.selectedItemPosition == 1)
            PixelAccessibilityService.intervalMs = (intervalInput.text.toString().toLongOrNull() ?: 2000L).coerceAtLeast(250L)
            PixelAccessibilityService.blockSize = when (blockSizeSpinner.selectedItemPosition) {
                0 -> 1
                1 -> 2
                else -> 4
            }
            PixelAccessibilityService.alphaLevel = alphaSeekBar.progress.coerceIn(50, 255)
            PixelAccessibilityService.isRunning = true

            if (!isAccessibilityServiceEnabled(this, PixelAccessibilityService::class.java)) {
                Toast.makeText(
                    this,
                    "Aktifkan 'AMOLED Pixel Guard' di menu Aplikasi Terinstal",
                    Toast.LENGTH_LONG
                ).show()
                openAccessibilitySettings()
                return@setOnClickListener
            }

            PixelAccessibilityService.instance?.applyOverlayConfig()
            val labelMode = if (PixelAccessibilityService.barsOnlyMode) "Status Bar & Nav Bar" else "Seluruh Layar"
            Toast.makeText(this, "Pixel Guard aktif permanen ($labelMode)", Toast.LENGTH_SHORT).show()
        }

        stopBtn.setOnClickListener {
            PixelAccessibilityService.isRunning = false
            PixelAccessibilityService.instance?.applyOverlayConfig()
            Toast.makeText(this, "Pixel Guard dihentikan", Toast.LENGTH_SHORT).show()
        }

        accessibilityBtn.setOnClickListener {
            openAccessibilitySettings()
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = isAccessibilityServiceEnabled(this, PixelAccessibilityService::class.java)
        accessibilityBtn.text = if (enabled) {
            "Izin Aksesibilitas: AKTIF (Buka Menu)"
        } else {
            "Izin Aksesibilitas: BELUM AKTIF (Buka Menu)"
        }
    }

    private fun openAccessibilitySettings() {
        val componentName = ComponentName(this, PixelAccessibilityService::class.java).flattenToString()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            // Hint untuk menyorot langsung entry AMOLED Pixel Guard di One UI / Android 13
            val bundle = Bundle().apply {
                putString(":settings:fragment_args_key", componentName)
            }
            putExtra(":settings:fragment_args_key", componentName)
            putExtra(":settings:show_fragment_args", bundle)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun isAccessibilityServiceEnabled(context: Context, service: Class<*>): Boolean {
        val expectedComponent = ComponentName(context, service)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentName = ComponentName.unflattenFromString(splitter.next())
            if (componentName != null && componentName == expectedComponent) {
                return true
            }
        }
        return false
    }
}
