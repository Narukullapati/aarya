package com.aarya.tvlauncher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.aarya.tvlauncher.overlay.CaptionService
import com.aarya.tvlauncher.ui.LauncherScreen

class MainActivity : ComponentActivity() {

    private var captionsWanted = false

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted && captionsWanted) requestProjectionConsent()
            captionsWanted = false
        }

    private val projectionConsent =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, CaptionService::class.java).apply {
                        putExtra(CaptionService.EXTRA_RESULT_CODE, result.resultCode)
                        putExtra(CaptionService.EXTRA_RESULT_DATA, result.data)
                    },
                )
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LauncherScreen()
        }
    }

    private fun setCaptionsPref(on: Boolean) {
        getSharedPreferences("launcher_state", Context.MODE_PRIVATE)
            .edit().putBoolean("captions_on", on).apply()
    }

    /** Start/stop live captions. Called from the "Captions" top-bar button. */
    fun toggleCaptions() {
        if (CaptionService.running) {
            setCaptionsPref(false)
            startService(
                Intent(this, CaptionService::class.java).setAction(CaptionService.ACTION_STOP)
            )
            Toast.makeText(this, "Captions off", Toast.LENGTH_SHORT).show()
            return
        }
        setCaptionsPref(true)
        startCaptionsFlow()
    }

    /** Kick off mic-permission + projection-consent flow to start captions. */
    fun startCaptionsFlow() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            requestProjectionConsent()
        } else {
            captionsWanted = true
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun requestProjectionConsent() {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionConsent.launch(mpm.createScreenCaptureIntent())
    }
}
