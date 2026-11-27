package com.hebrewcal.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hebrewcal.data.*
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Emoji for an occasion in the list. */
internal fun Occasion.emoji(): String = when (this) {
    Occasion.YAHRZEIT -> "🕯️"
    Occasion.BIRTHDAY -> "🎂"
    Occasion.WEDDING -> "💍"
}

/** [day] spelled out: gematria in the Hebrew UI ("ט״ו אדר תשמ״ה"), digits in English. */
internal fun formatHebrewDay(day: HebrewDay, hebrew: Boolean): String {
    val f = HebrewDateFormatter().apply { isHebrewFormat = hebrew; isUseGershGershayim = true }
    return f.format(JewishDate(day.year, day.month, day.day))
}

/** The list of saved personal dates, soonest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalDatesScreen(
    viewModel: SettingsViewModel,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsState()
    val hebrew = prefs.language == CalendarLanguage.HEBREW
    val today = remember { LocalDate.now() }
    val rows = remember(prefs.personalDates, today) {
        prefs.personalDates.map { it to PersonalCalendar.next(it, today).second }.sortedBy { it.second }
    }
    var toDelete by remember { mutableStateOf<PersonalDate?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides if (hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (hebrew) "תאריכים אישיים" else "Personal dates") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (hebrew) "חזרה" else "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(if (hebrew) "הוספה" else "Add") }
                )
            }
        ) { padding ->
            if (rows.isEmpty()) {
                Box(Modifier.padding(padding).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (hebrew) "אין תאריכים עדיין. הוסף יארצייט, יום הולדת או יום נישואין."
                        else "Nothing yet. Add a yahrzeit, birthday or wedding anniversary.",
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
                    items(rows, key = { it.first.id }) { (entry, date) ->
                        PersonalDateRow(entry, date, today, hebrew, onClick = { onEdit(entry.id) }, onDelete = { toDelete = entry })
                    }
                }
            }
        }

        toDelete?.let { entry ->
            AlertDialog(
                onDismissRequest = { toDelete = null },
                title = { Text(if (hebrew) "למחוק את ${entry.name}?" else "Delete ${entry.name}?") },
                confirmButton = {
                    TextButton(onClick = { viewModel.deletePersonalDate(entry.id); toDelete = null }) {
                        Text(if (hebrew) "מחיקה" else "Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { toDelete = null }) { Text(if (hebrew) "ביטול" else "Cancel") }
                }
            )
        }
    }
}

@Composable
private fun PersonalDateRow(
    entry: PersonalDate, next: LocalDate, today: LocalDate, hebrew: Boolean,
    onClick: () -> Unit, onDelete: () -> Unit
) {
    val days = ChronoUnit.DAYS.between(today, next).toInt()
    val inDays = when {
        days == 0 -> if (hebrew) "היום" else "today"
        days == 1 -> if (hebrew) "מחר" else "tomorrow"
        else -> if (hebrew) "בעוד $days ימים" else "in $days days"
    }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(entry.occasion.emoji(), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(formatHebrewDay(entry.hebrew, hebrew), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(inDays, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = if (hebrew) "מחיקה" else "Delete")
            }
        }
    }
}
