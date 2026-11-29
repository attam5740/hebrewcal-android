package com.hebrewcal.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hebrewcal.data.*
import com.hebrewcal.data.Anchor
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun dayName(day: ShulDay, hebrew: Boolean) = when (day) {
    ShulDay.EVE -> if (hebrew) "ערב" else "Eve"
    ShulDay.DAY -> if (hebrew) "יום" else "Day"
}

/** The coming Shabbat's time for [line], or a dash. */
private fun previewText(line: ShulLine, prefs: UserPreferences, today: LocalDate): String =
    ShulTimePreview.coming(line, prefs, today)?.let { ShulTimePreview.format(it, prefs) } ?: "—"

@Composable
private fun SmallChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** The shul's Shabbat schedule, in the order the Shabbat card prints it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShulTimesScreen(
    viewModel: SettingsViewModel,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsState()
    val hebrew = prefs.language == CalendarLanguage.HEBREW
    fun t(he: String, en: String) = if (hebrew) he else en
    val today = remember { LocalDate.now() }
    var toDelete by remember { mutableStateOf<ShulLine?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(t("זמני בית הכנסת", "Shul times")) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("חזרה", "Back"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(t("הוספה", "Add")) }
                )
            }
        ) { padding ->
            if (prefs.shulTimes.isEmpty()) {
                Box(Modifier.padding(padding).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        t("אין זמנים עדיין. הוסף תפילות של ליל שבת ושל יום שבת; הן יופיעו בכרטיס השבת.",
                            "Nothing yet. Add your shul's Friday-night and Shabbat-day prayers; they appear on the Shabbat card."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.padding(padding).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp, top = 8.dp)
                ) {
                    items(prefs.shulTimes, key = { it.id }) { line ->
                        Card(onClick = { onEdit(line.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(line.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SmallChip(dayName(line.day, hebrew))
                                        if (line.lesson) SmallChip(t("שיעור", "Lesson"))
                                        SmallChip(ShulTimePreview.chip(line, hebrew))
                                    }
                                }
                                Text(previewText(line, prefs, today), style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = { toDelete = line }) {
                                    Icon(Icons.Default.Delete, contentDescription = t("מחיקה", "Delete"))
                                }
                            }
                        }
                    }
                }
            }
        }

        toDelete?.let { line ->
            AlertDialog(
                onDismissRequest = { toDelete = null },
                title = { Text(t("למחוק את ${line.label}?", "Delete ${line.label}?")) },
                confirmButton = {
                    TextButton(onClick = { viewModel.deleteShulLine(line.id); toDelete = null }) { Text(t("מחיקה", "Delete")) }
                },
                dismissButton = { TextButton(onClick = { toDelete = null }) { Text(t("ביטול", "Cancel")) } }
            )
        }
    }
}

/** Add ([lineId] null) or edit one line of the shul schedule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShulLineEditor(viewModel: SettingsViewModel, lineId: String?, onDone: () -> Unit) {
    val prefs by viewModel.preferences.collectAsState()
    val hebrew = prefs.language == CalendarLanguage.HEBREW
    fun t(he: String, en: String) = if (hebrew) he else en

    val existing = remember(lineId, prefs.shulTimes.isEmpty()) { prefs.shulTimes.firstOrNull { it.id == lineId } }
    if (lineId != null && existing == null) {
        // The preferences flow starts empty; an id that never shows up was deleted.
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); onDone() }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val id = remember { lineId ?: UUID.randomUUID().toString() }
    var label by rememberSaveable { mutableStateOf(existing?.label ?: "") }
    var lesson by rememberSaveable { mutableStateOf(existing?.lesson ?: false) }
    var day by rememberSaveable { mutableStateOf(existing?.day ?: ShulDay.EVE) }
    var fixed by rememberSaveable { mutableStateOf(existing?.time != null) }
    var hour by rememberSaveable { mutableStateOf(existing?.time?.substringBefore(':') ?: "") }
    var minute by rememberSaveable { mutableStateOf(existing?.time?.substringAfter(':') ?: "") }
    var anchor by rememberSaveable { mutableStateOf(existing?.anchor ?: Anchor.SUNSET) }
    var offset by rememberSaveable { mutableStateOf((existing?.takeIf { it.time == null }?.minutes ?: 0).toString()) }

    val h = hour.toIntOrNull()?.takeIf { it in 0..23 }
    val m = minute.toIntOrNull()?.takeIf { it in 0..59 }
    val minutes = offset.toIntOrNull()
    val draft: ShulLine? = when {
        fixed -> if (h != null && m != null) ShulLine(id, label.trim(), day, time = String.format(Locale.US, "%02d:%02d", h, m), lesson = lesson) else null
        else -> minutes?.let { ShulLine(id, label.trim(), day, anchor = anchor, minutes = it, lesson = lesson) }
    }
    val today = remember { LocalDate.now() }
    val canSave = draft != null && label.isNotBlank()

    CompositionLocalProvider(LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (lineId == null) t("זמן חדש", "New time") else t("עריכה", "Edit time")) },
                    navigationIcon = {
                        IconButton(onClick = onDone) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("ביטול", "Cancel"))
                        }
                    },
                    actions = {
                        TextButton(enabled = canSave, onClick = { draft?.let(viewModel::addOrReplaceShulLine); onDone() }) {
                            Text(t("שמירה", "Save"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        ) { padding ->
            Column(
                Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (lesson) t("שיעור", "Lesson") else t("תפילה", "Prayer"), Modifier.weight(1f))
                    Switch(checked = lesson, onCheckedChange = { lesson = it })
                }
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text(if (lesson) t("נושא השיעור", "Lesson topic") else t("שם", "Label")) },
                    placeholder = { Text(if (lesson) t("פרשת השבוע", "Parsha shiur") else t("מנחה וקבלת שבת", "Mincha & Kabbalat Shabbat")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )

                // Eve lines also print on Yom Tov cards, so the labels name both.
                val days = listOf(
                    ShulDay.EVE to t("ערב (שישי / ערב יום טוב)", "Eve (Friday / Erev Yom Tov)"),
                    ShulDay.DAY to t("יום (שבת / יום טוב)", "Day (Shabbat / Yom Tov)")
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    days.forEachIndexed { i, (d, name) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = days.size),
                            onClick = { day = d; anchor = ShulTimePreview.anchorFor(d, anchor) }, selected = day == d, icon = {}
                        ) { Text(name) }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (fixed) t("שעה קבועה", "Fixed time") else t("לפי זמן היום", "Relative to a zman"), Modifier.weight(1f))
                    Switch(checked = fixed, onCheckedChange = { fixed = it })
                }

                val number = KeyboardOptions(keyboardType = KeyboardType.Number)
                if (fixed) {
                    // Clock digits read left to right in both languages.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hour, onValueChange = { hour = it.filter(Char::isDigit).take(2) },
                                label = { Text(t("שעה (0–23)", "Hour (0–23)")) }, isError = hour.isNotEmpty() && h == null,
                                keyboardOptions = number, singleLine = true, modifier = Modifier.weight(1f)
                            )
                            Text(":", style = MaterialTheme.typography.titleLarge)
                            OutlinedTextField(
                                value = minute, onValueChange = { minute = it.filter(Char::isDigit).take(2) },
                                label = { Text(t("דקות", "Minute")) }, isError = minute.isNotEmpty() && m == null,
                                keyboardOptions = number, singleLine = true, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    var open by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                        OutlinedTextField(
                            value = ShulTimePreview.anchorName(anchor, hebrew).replaceFirstChar { it.uppercase() },
                            onValueChange = {}, readOnly = true, label = { Text(t("מתוך", "From")) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            for (a in ShulTimePreview.allowedAnchors(day)) {
                                DropdownMenuItem(
                                    text = { Text(ShulTimePreview.anchorName(a, hebrew).replaceFirstChar { it.uppercase() }) },
                                    onClick = { anchor = a; open = false }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { offset = ((minutes ?: 0) - 5).toString() }) { Text("−5") }
                        OutlinedTextField(
                            value = offset,
                            onValueChange = { s -> offset = s.filterIndexed { i, c -> c.isDigit() || (i == 0 && c == '-') }.take(4) },
                            label = { Text(t("דקות (שלילי = לפני)", "Minutes (negative = before)")) },
                            isError = minutes == null, keyboardOptions = number, singleLine = true,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        OutlinedButton(onClick = { offset = ((minutes ?: 0) + 5).toString() }) { Text("+5") }
                    }
                }

                val preview = draft?.let { previewText(it, prefs, today) } ?: "—"
                Text(t("השבת הקרובה: ", "Coming Shabbat: ") + preview,
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDone) { Text(t("ביטול", "Cancel")) }
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = canSave, onClick = { draft?.let(viewModel::addOrReplaceShulLine); onDone() }) {
                        Text(t("שמירה", "Save"))
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
