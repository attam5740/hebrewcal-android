package com.hebrewcal.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.hebrewcal.data.*
import com.hebrewcal.ui.share.ShareCard
import kotlinx.coroutines.launch

/** Plain-language names for what each [SharePart] holds. */
private fun partTitle(p: SharePart, he: Boolean) = when (p) {
    SharePart.SETTINGS -> if (he) "הגדרות" else "Settings"
    SharePart.SHUL -> if (he) "זמני בית הכנסת" else "Shul times"
    SharePart.CITY -> if (he) "העיר שלי" else "My city"
    SharePart.PERSONAL -> if (he) "תאריכים אישיים" else "Personal dates"
}

private fun partDetail(p: SharePart, he: Boolean) = when (p) {
    SharePart.SETTINGS -> if (he) "תצוגה, זמנים, שבת, סידור, קורא וידג׳ט" else "Display, zmanim, Shabbat, siddur, reader and widget options"
    SharePart.SHUL -> if (he) "תפילות ושיעורים" else "Your shul's prayers and lessons"
    SharePart.CITY -> if (he) "מקום החישוב של הזמנים" else "Where zmanim are calculated; this is a location"
    SharePart.PERSONAL -> if (he) "שמות ותאריכים: בקובץ בלבד" else "Names and dates; shared by file only"
}

@Composable
private fun PartRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Choose what to share, then show a QR code, copy a code, or send a file. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val prefs by viewModel.preferences.collectAsState()
    val he = prefs.language == CalendarLanguage.HEBREW
    fun t(h: String, e: String) = if (he) h else e
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // Settings are shared by default; everything else only when ticked (personal dates and the city never by default).
    var parts by rememberSaveable { mutableStateOf(setOf(SharePart.SETTINGS.name, SharePart.SHUL.name)) }
    var showQr by rememberSaveable { mutableStateOf(false) }
    val chosen = parts.map { SharePart.valueOf(it) }.toSet()
    fun set(p: SharePart, on: Boolean) { parts = if (on) parts + p.name else parts - p.name; showQr = false }

    val hasShul = prefs.shulTimes.isNotEmpty()
    val hasCity = !(prefs.zmanimManualLat == 0.0 && prefs.zmanimManualLng == 0.0)
    val personalCount = prefs.personalDates.size
    val codeAllowed = chosen.isNotEmpty() && SharePart.PERSONAL !in chosen

    // The code for the current choice, or null (personal dates ticked, too long, or nothing chosen).
    val code by produceState<String?>(null, parts, prefs) {
        value = if (!codeAllowed) null else runCatching { SettingsShare.toCode(viewModel.shareSelection(chosen)) }.getOrNull()
    }
    val tooLong = code != null && code!!.length > SettingsShare.QR_LIMIT

    CompositionLocalProvider(LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(t("שיתוף הגדרות", "Share settings")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("חזרה", "Back")) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }) { padding ->
            Column(
                Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    t("בחרו מה לשתף. תאריכים אישיים לא נכללים אלא אם סימנתם אותם.",
                        "Choose what to share. Personal dates are never included unless you tick them."),
                    style = MaterialTheme.typography.bodyMedium
                )
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        PartRow(partTitle(SharePart.SETTINGS, he), partDetail(SharePart.SETTINGS, he), SharePart.SETTINGS in chosen) { set(SharePart.SETTINGS, it) }
                        PartRow(partTitle(SharePart.SHUL, he),
                            if (hasShul) t("${prefs.shulTimes.size} שורות", "${prefs.shulTimes.size} lines") else t("אין עדיין", "None yet"),
                            SharePart.SHUL in chosen && hasShul, enabled = hasShul) { set(SharePart.SHUL, it) }
                        PartRow(partTitle(SharePart.CITY, he),
                            if (hasCity) prefs.zmanimManualCity.replace('_', ' ') + " · " + partDetail(SharePart.CITY, he) else t("לא נבחרה עיר", "No city chosen"),
                            SharePart.CITY in chosen && hasCity, enabled = hasCity) { set(SharePart.CITY, it) }
                        PartRow(partTitle(SharePart.PERSONAL, he),
                            if (personalCount > 0) "$personalCount · " + partDetail(SharePart.PERSONAL, he) else t("אין תאריכים", "None yet"),
                            SharePart.PERSONAL in chosen && personalCount > 0, enabled = personalCount > 0) { set(SharePart.PERSONAL, it) }
                    }
                }

                if (SharePart.PERSONAL in chosen) {
                    Text(
                        t("תאריכים אישיים נשלחים בקובץ בלבד, לא בקוד QR.", "Personal dates can only be sent as a file, not as a QR code."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showQr = !showQr }, enabled = code != null && !tooLong, modifier = Modifier.weight(1f)) {
                        Text(if (showQr) t("הסתר QR", "Hide QR") else t("קוד QR", "QR code"))
                    }
                    OutlinedButton(
                        onClick = {
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                .setPrimaryClip(ClipData.newPlainText("Hebrew Calendar settings", code))
                            android.widget.Toast.makeText(ctx, t("הקוד הועתק", "Code copied"), android.widget.Toast.LENGTH_SHORT).show()
                        },
                        enabled = code != null && !tooLong, modifier = Modifier.weight(1f)
                    ) { Text(t("העתק קוד", "Copy code")) }
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val file = viewModel.writeShareFile(viewModel.shareSelection(chosen))
                            val uri = FileProvider.getUriForFile(ctx, ShareCard.AUTHORITY, file)
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/vnd.hebrewcal.settings"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, t("הגדרות לוח שנה עברי", "Hebrew Calendar settings"))
                                clipData = ClipData.newRawUri("", uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            ctx.startActivity(Intent.createChooser(send, t("שיתוף הגדרות", "Share settings")))
                        }
                    },
                    enabled = chosen.isNotEmpty(), modifier = Modifier.fillMaxWidth()
                ) { Text(t("שלח כקובץ", "Send as a file")) }

                if (tooLong) {
                    Text(t("יותר מדי נתונים לקוד QR; שלחו קובץ, או הסירו את זמני בית הכנסת.",
                        "Too much for a QR code; send a file, or leave out the shul times."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                if (showQr && code != null && !tooLong) {
                    val bitmap = remember(code) { QrCodes.encode(code!!, 900) }
                    Card(colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White)) {
                        Image(bitmap.asImageBitmap(), contentDescription = t("קוד QR של ההגדרות", "QR code of the settings"),
                            modifier = Modifier.fillMaxWidth().padding(8.dp).aspectRatio(1f))
                    }
                    Text(
                        t("בטלפון השני: הגדרות ← שיתוף וייבוא ← סרוק קוד QR.", "On the other phone: Settings → Share & import → Scan QR code."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Bring settings in: scan a QR code, pick a picture of one, open a file, or paste a code; then choose what to apply. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportSettingsScreen(
    viewModel: SettingsViewModel,
    onScan: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onBack: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsState()
    val he = prefs.language == CalendarLanguage.HEBREW
    fun t(h: String, e: String) = if (he) h else e
    val ctx = LocalContext.current
    val incoming by viewModel.incoming.collectAsState()
    val message by viewModel.shareMessage.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.clearShareMessage() } }

    CompositionLocalProvider(LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = { Text(t("ייבוא הגדרות", "Import settings")) },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearIncoming(); onBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, t("חזרה", "Back"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        ) { padding ->
            Column(
                Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val shared = incoming
                if (shared == null) {
                    Text(t("קבלו הגדרות מטלפון אחר. הן יוחלפו רק אחרי שתאשרו.", "Get settings from another phone. Nothing changes until you confirm."),
                        style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) { Text(t("סרוק קוד QR", "Scan QR code")) }
                    OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) { Text(t("קוד QR מתמונה", "QR code from a picture")) }
                    OutlinedButton(onClick = onPickFile, modifier = Modifier.fillMaxWidth()) { Text(t("פתח קובץ הגדרות", "Open a settings file")) }
                    OutlinedButton(
                        onClick = {
                            val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                            val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                            if (text.isBlank()) viewModel.showShareMessage(t("אין מה להדביק: העתיקו קודם את הקוד", "Nothing to paste: copy the code first, then tap Paste"))
                            else viewModel.loadShareText(text)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(t("הדבק קוד", "Paste a code")) }
                } else {
                    var chosen by rememberSaveable(shared) { mutableStateOf(shared.parts.map { it.name }.toSet()) }
                    var replace by rememberSaveable(shared) { mutableStateOf(false) }
                    Text(t("נמצא בקובץ:", "Found:"), style = MaterialTheme.typography.titleMedium)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            SharePart.values().filter { it in shared.parts }.forEach { p ->
                                val detail = when (p) {
                                    SharePart.SETTINGS -> t("${shared.values.count { SettingsShare.partOf(it.key) == p }} הגדרות ששונו מברירת המחדל",
                                        "${shared.values.count { SettingsShare.partOf(it.key) == p }} options changed from the defaults; replaces yours")
                                    SharePart.SHUL -> ShulTimes.decode(shared.values["shul_times"] as? String).size.let { t("$it שורות", "$it lines; replaces yours") }
                                    SharePart.CITY -> ((shared.values["zmanim_manual_city"] as? String)?.replace('_', ' ') ?: t("עיר", "A city")) +
                                        t(" · מחליף את שלכם", " · replaces yours")
                                    SharePart.PERSONAL -> PersonalDates.decode(shared.values["personal_dates"] as? String).size.let { t("$it תאריכים", "$it dates") }
                                }
                                PartRow(partTitle(p, he), detail, p.name in chosen) { on -> chosen = if (on) chosen + p.name else chosen - p.name }
                            }
                        }
                    }
                    if (SharePart.PERSONAL.name in chosen && SharePart.PERSONAL in shared.parts) {
                        Text(t("התאריכים האישיים:", "The personal dates:"), style = MaterialTheme.typography.titleSmall)
                        listOf(false to t("הוסף לשלי (בלי כפילויות)", "Add to mine (skipping ones I already have)"),
                            true to t("החלף את כל שלי", "Replace all of mine")).forEach { (r, label) ->
                            Row(
                                Modifier.fillMaxWidth().selectable(selected = replace == r, role = Role.RadioButton) { replace = r },
                                verticalAlignment = Alignment.CenterVertically
                            ) { RadioButton(selected = replace == r, onClick = null); Spacer(Modifier.width(8.dp)); Text(label) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.clearIncoming() }, modifier = Modifier.weight(1f)) { Text(t("ביטול", "Cancel")) }
                        Button(
                            onClick = {
                                viewModel.applyIncoming(chosen.map { SharePart.valueOf(it) }.toSet(), if (replace) PersonalMode.REPLACE else PersonalMode.ADD)
                            },
                            enabled = chosen.isNotEmpty(), modifier = Modifier.weight(1f)
                        ) { Text(t("ייבוא", "Import")) }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
