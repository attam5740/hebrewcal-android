package com.hebrewcal.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hebrewcal.data.*
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

private val LEAD_OPTIONS: List<Int?> = listOf(null, 0, 1, 3, 7, 14, 30)

/**
 * Add or edit a personal date. [entryId] null adds; [initialHebrew] pre-fills a Hebrew date
 * (used when opened from the day sheet).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonalDateEditor(
    viewModel: SettingsViewModel,
    entryId: String?,
    initialHebrew: HebrewDay?,
    onDone: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsState()
    val hebrew = prefs.language == CalendarLanguage.HEBREW
    fun t(he: String, en: String) = if (hebrew) he else en

    val existing = remember(entryId, prefs.personalDates.isEmpty()) { prefs.personalDates.firstOrNull { it.id == entryId } }
    // The preferences flow starts empty; wait for it before seeding the form when editing.
    if (entryId != null && existing == null) {
        // The flow starts empty, so allow a moment to load; an id that never shows up was deleted.
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); onDone() }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    var form by rememberSaveable(stateSaver = PersonalDateFormSaver) {
        mutableStateOf(
            existing?.toForm() ?: PersonalDateForm(useHebrew = initialHebrew != null, hebrew = initialHebrew)
        )
    }
    val id = remember { entryId ?: UUID.randomUUID().toString() }
    var yearInvalid by rememberSaveable { mutableStateOf(false) }
    val entry = form.toEntry(id).takeIf { !(form.useHebrew && yearInvalid) }
    var showPicker by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (entryId == null) t("תאריך חדש", "New date") else t("עריכה", "Edit date")) },
                    navigationIcon = {
                        IconButton(onClick = onDone) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("חזרה", "Back"))
                        }
                    },
                    actions = {
                        TextButton(enabled = entry != null, onClick = { entry?.let(viewModel::savePersonalDate); onDone() }) {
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
                OutlinedTextField(
                    value = form.name, onValueChange = { form = form.copy(name = it) },
                    label = { Text(t("שם", "Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )

                Label(t("סוג", "Occasion"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Occasion.values().forEach { o ->
                        FilterChip(
                            selected = form.occasion == o, onClick = { form = form.copy(occasion = o) },
                            label = { Text("${o.emoji()} " + occasionName(o, hebrew)) }
                        )
                    }
                }

                if (form.occasion == Occasion.BIRTHDAY) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Sex.FEMALE to t("בת", "Girl"), Sex.MALE to t("בן", "Boy")).forEach { (s, label) ->
                            FilterChip(selected = form.sex == s, onClick = { form = form.copy(sex = if (form.sex == s) null else s) },
                                label = { Text(label) })
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("תאריך עברי", "Hebrew date"), Modifier.weight(1f))
                    Switch(checked = form.useHebrew, onCheckedChange = { on ->
                        form = form.withHebrewMode(on, defaultHebrew())
                        yearInvalid = false
                    })
                }

                if (form.useHebrew) {
                    HebrewPickers(form.hebrew ?: defaultHebrew(), hebrew, onYearInvalid = { yearInvalid = it }) { form = form.copy(hebrew = it) }
                } else {
                    OutlinedButton(onClick = { showPicker = true }, Modifier.fillMaxWidth()) {
                        Text(form.gregorian?.toString() ?: t("בחירת תאריך לועזי", "Pick a Gregorian date"))
                    }
                    Row(
                        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = form.afterSunset, onCheckedChange = { form = form.copy(afterSunset = it) })
                        Text(t("אחרי השקיעה", "After sunset"))
                    }
                }

                form.resolvedHebrew()?.let {
                    Text("→ " + formatHebrewDay(it, hebrew), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary)
                }

                Label(t("תזכורת", "Reminder"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LEAD_OPTIONS.forEach { lead ->
                        FilterChip(
                            selected = form.leadDays == lead, onClick = { form = form.copy(leadDays = lead) },
                            label = { Text(leadLabel(lead, hebrew)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = form.note, onValueChange = { form = form.copy(note = it) },
                    label = { Text(t("הערה", "Note")) }, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }

        if (showPicker) {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = (form.gregorian ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            )
            DatePickerDialog(
                onDismissRequest = { showPicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { ms ->
                            form = form.copy(gregorian = java.time.Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showPicker = false
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { showPicker = false }) { Text(t("ביטול", "Cancel")) } }
            ) { DatePicker(state) }
        }
    }
}

@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun defaultHebrew(): HebrewDay {
    val jd = JewishDate(LocalDate.now())
    return HebrewDay(jd.jewishYear, jd.jewishMonth, jd.jewishDayOfMonth)
}

private fun occasionName(o: Occasion, hebrew: Boolean) = when (o) {
    Occasion.YAHRZEIT -> if (hebrew) "יארצייט" else "Yahrzeit"
    Occasion.BIRTHDAY -> if (hebrew) "יום הולדת" else "Birthday"
    Occasion.WEDDING -> if (hebrew) "נישואין" else "Wedding"
}

private fun leadLabel(lead: Int?, hebrew: Boolean) = when (lead) {
    null -> if (hebrew) "ללא" else "None"
    0 -> if (hebrew) "באותו יום" else "Same day"
    else -> if (hebrew) "$lead ימים" else "$lead days"
}

/** Month numbers in Hebrew-year order from Tishrei, with Adar II only in leap years. */
internal fun monthsOfYear(year: Int): List<Int> {
    val leap = JewishDate(year, 7, 1).isJewishLeapYear
    return (listOf(7, 8, 9, 10, 11, 12) + (if (leap) listOf(13) else emptyList()) + listOf(1, 2, 3, 4, 5, 6))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HebrewPickers(value: HebrewDay, hebrew: Boolean, onYearInvalid: (Boolean) -> Unit, onChange: (HebrewDay) -> Unit) {
    val fmt = remember(hebrew) { HebrewDateFormatter().apply { isHebrewFormat = hebrew; isUseGershGershayim = true } }
    fun t(he: String, en: String) = if (hebrew) he else en
    val months = monthsOfYear(value.year)
    val month = if (value.month in months) value.month else 12
    val maxDay = JewishDate(value.year, month, 1).daysInJewishMonth
    fun monthName(m: Int) = fmt.formatMonth(JewishDate(value.year, m, 1))
    fun dayName(d: Int) = if (hebrew) fmt.formatHebrewNumber(d) else d.toString()

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Dropdown(t("יום", "Day"), dayName(minOf(value.day, maxDay)), (1..maxDay).toList(), ::dayName, Modifier.weight(1f)) {
            onChange(value.copy(day = it))
        }
        Dropdown(t("חודש", "Month"), monthName(month), months, ::monthName, Modifier.weight(2f)) {
            onChange(value.copy(month = it))
        }
    }
    var yearText by remember(value.year) { mutableStateOf(value.year.toString()) }
    OutlinedTextField(
        value = yearText,
        onValueChange = { s ->
            yearText = s.filter(Char::isDigit).take(4)
            val parsed = yearText.toIntOrNull()?.takeIf { it in 3000..9999 }
            onYearInvalid(parsed == null)
            parsed?.let { y ->
                // The month list changes with leap years; Adar II falls back to Adar in a plain year.
                val m = if (value.month == 13 && !JewishDate(y, 7, 1).isJewishLeapYear) 12 else value.month
                onChange(value.copy(year = y, month = m))
            }
        },
        isError = yearText.toIntOrNull()?.let { it !in 3000..9999 } ?: true,
        label = { Text(t("שנה", "Year") + (yearText.toIntOrNull()?.takeIf { hebrew && it in 3000..9999 }?.let { " · " + fmt.formatHebrewNumber(it) } ?: "")) },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Dropdown(label: String, shown: String, options: List<T>, name: (T) -> String, modifier: Modifier, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = shown, onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(name(o)) }, onClick = { onPick(o); open = false }) }
        }
    }
}
