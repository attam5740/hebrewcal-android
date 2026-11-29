package com.hebrewcal.ui.settings

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import android.content.Intent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hebrewcal.data.HebrewDay
import com.hebrewcal.ui.theme.HebrewCalendarTheme

class SettingsActivity : ComponentActivity() {

    private val viewModel: SettingsViewModel by viewModels()

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) viewModel.detectNearestCity() }

    private val exportSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportSettings) }

    private val importSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importSettings) }

    // Importing settings: a live QR scan (asks for the camera only now), a picture of a QR code, or a file.
    private val scanLauncher = registerForActivityResult(com.journeyapps.barcodescanner.ScanContract()) { result ->
        result.contents?.let(viewModel::loadShareText)
    }
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::loadShareImage)
    }
    private val openShareFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::loadShareUri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HebrewCalendarTheme {
                val navController = rememberNavController()
                // Opened from the day sheet with a Hebrew date: land on a new, pre-filled editor.
                var initialHebrew by remember { mutableStateOf(hebrewFromIntent(intent)) }
                var handedOff by rememberSaveable { mutableStateOf(false) }
                // Opened on a given screen (the share sheet's "Edit shul times").
                val startRoute = remember { intent?.getStringExtra(EXTRA_START_ROUTE) }
                LaunchedEffect(Unit) {
                    if (initialHebrew != null && !handedOff) {
                        handedOff = true
                        navController.navigate("personal_dates")
                        navController.navigate("personal_edit/new")
                    } else if (startRoute != null && !handedOff) {
                        handedOff = true
                        navController.navigate(startRoute)
                        // A settings file opened from another app arrives as the intent's data.
                        if (startRoute == "import_settings") intent?.data?.let(viewModel::loadShareUri)
                    }
                }
                NavHost(navController = navController, startDestination = "settings") {
                    composable("settings") {
                        MainSettingsScreen(
                            viewModel   = viewModel,
                            onNavigateToZmanimSelection = { navController.navigate("zmanim_selection") },
                            onNavigateToPersonalDates = { navController.navigate("personal_dates") },
                            onNavigateToShulTimes = { navController.navigate("shul_times") },
                            onNavigateToShare = { navController.navigate("share_settings") },
                            onNavigateToImport = { navController.navigate("import_settings") },
                            onRequestLocationPermission = {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            onSaveSettings = { exportSettingsLauncher.launch("hebrew-calendar-settings.json") },
                            // Some file managers label .json as octet-stream or text, so accept those too.
                            onRestoreSettings = {
                                importSettingsLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                            }
                        )
                    }
                    composable("share_settings") {
                        ShareSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                    }
                    composable("import_settings") {
                        ImportSettingsScreen(
                            viewModel = viewModel,
                            onScan = {
                                scanLauncher.launch(
                                    com.journeyapps.barcodescanner.ScanOptions()
                                        .setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE)
                                        .setBeepEnabled(false).setOrientationLocked(false)
                                        .setPrompt("Point at the Hebrew Calendar QR code")
                                )
                            },
                            onPickImage = { pickImageLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onPickFile = { openShareFileLauncher.launch(arrayOf("*/*")) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("personal_dates") {
                        PersonalDatesScreen(
                            viewModel = viewModel,
                            onAdd     = { navController.navigate("personal_edit/new") },
                            onEdit    = { navController.navigate("personal_edit/$it") },
                            onBack    = { navController.popBackStack() }
                        )
                    }
                    composable("personal_edit/{id}") { entry ->
                        val id = entry.arguments?.getString("id")?.takeIf { it != "new" }
                        // The day-sheet date pre-fills only the first new entry.
                        val prefill = remember { if (id == null) initialHebrew else null }
                        LaunchedEffect(Unit) { initialHebrew = null }
                        PersonalDateEditor(
                            viewModel     = viewModel,
                            entryId       = id,
                            initialHebrew = prefill,
                            onDone        = { navController.popBackStack() }
                        )
                    }
                    composable("shul_times") {
                        ShulTimesScreen(
                            viewModel = viewModel,
                            onAdd     = { navController.navigate("shul_edit/new") },
                            onEdit    = { navController.navigate("shul_edit/$it") },
                            onBack    = { navController.popBackStack() }
                        )
                    }
                    composable("shul_edit/{id}") { entry ->
                        ShulLineEditor(
                            viewModel = viewModel,
                            lineId    = entry.arguments?.getString("id")?.takeIf { it != "new" },
                            onDone    = { navController.popBackStack() }
                        )
                    }
                    composable("zmanim_selection") {
                        ZmanimSelectionScreen(
                            viewModel = viewModel,
                            onBack    = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_YEAR = "personal_hebrew_year"
        private const val EXTRA_MONTH = "personal_hebrew_month"
        private const val EXTRA_DAY = "personal_hebrew_day"
        private const val EXTRA_START_ROUTE = "start_route"

        /** An intent opening Settings on [route] (e.g. "shul_times"); Back returns to the main settings. */
        fun newRouteIntent(context: Context, route: String): Intent =
            Intent(context, SettingsActivity::class.java).putExtra(EXTRA_START_ROUTE, route)

        /** An intent opening the new-personal-date editor pre-filled with [day] (KosherJava month numbering). */
        fun newPersonalDateIntent(context: Context, day: HebrewDay): Intent =
            Intent(context, SettingsActivity::class.java)
                .putExtra(EXTRA_YEAR, day.year).putExtra(EXTRA_MONTH, day.month).putExtra(EXTRA_DAY, day.day)

        private fun hebrewFromIntent(intent: Intent?): HebrewDay? {
            if (intent == null || !intent.hasExtra(EXTRA_YEAR)) return null
            return HebrewDay(intent.getIntExtra(EXTRA_YEAR, 0), intent.getIntExtra(EXTRA_MONTH, 0), intent.getIntExtra(EXTRA_DAY, 0))
        }
    }
}
