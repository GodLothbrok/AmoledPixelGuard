package com.hafid.pixelguard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val areaSpinner = findViewById<Spinner>(R.id.areaSpinner)
        val intervalInput = findViewById<EditText>(R.id.intervalInput)
        val blockSizeSpinner = findViewById<Spinner>(R.id.blockSizeSpinner)
        val alphaSeekBar = findViewById<SeekBar>(R.id.alphaSeekBar)
        val alphaLabel = findViewById<TextView>(R.id.alphaLabel)
        val startBtn = findViewById<Button>(R.id.startBtn)
        val stopBtn = findViewById<Button>(R.id.stopBtn)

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
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Aktifkan izin 'Muncul di atas' untuk AMOLED Pixel Guard", Toast.LENGTH_LONG).show()
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                return@setOnClickListener
            }

            val barsOnly = areaSpinner.selectedItemPosition == 1
            val interval = intervalInput.text.toString().toLongOrNull() ?: 2000L
            val blockSize = when (blockSizeSpinner.selectedItemPosition) {
                0 -> 1
                1 -> 2
                else -> 4
            }
            val alpha = alphaSeekBar.progress

            val serviceIntent = Intent(this, PixelOverlayService::class.java).apply {
                putExtra("BARS_ONLY", barsOnly)
                putExtra("INTERVAL_MS", interval)
                putExtra("BLOCK_SIZE", blockSize)
                putExtra("ALPHA_LEVEL", alpha)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            val labelMode = if (barsOnly) "Status Bar & Nav Bar" else "Seluruh Layar"
            Toast.makeText(this, "Pixel Guard aktif ($labelMode)", Toast.LENGTH_SHORT).show()
        }

        stopBtn.setOnClickListener {
            stopService(Intent(this, PixelOverlayService::class.java))
            Toast.makeText(this, "Pixel Guard dihentikan", Toast.LENGTH_SHORT).show()
        }
    }
}
