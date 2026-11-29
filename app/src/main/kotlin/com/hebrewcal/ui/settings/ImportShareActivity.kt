package com.hebrewcal.ui.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

/**
 * Where a settings file opened or shared from another app lands: it hands the file to Settings' import
 * screen (which then asks what to apply) and finishes. A separate, tiny activity so SettingsActivity
 * itself stays private to the app.
 */
class ImportShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        val uri = intent?.data ?: intent?.getParcelableExtra(Intent.EXTRA_STREAM)
        val next = SettingsActivity.newRouteIntent(this, "import_settings")
        if (uri != null) next.setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(next)
        finish()
    }
}
