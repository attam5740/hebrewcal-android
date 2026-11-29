package com.hebrewcal.ui.share

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hebrewcal.data.CalendarLanguage
import com.hebrewcal.data.CalendarLocation
import com.hebrewcal.data.Card
import com.hebrewcal.data.ShabbatCard
import com.hebrewcal.data.ShabbatCardText
import com.hebrewcal.data.UserPreferences
import com.hebrewcal.data.ZmanimKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val GOLD = Color(0xFFFFD255)
private val SHEET_BG = Color(0xFF242424)
private val MUTED = Color(0xB3FFFFFF)

private val OPTIONS_SAVER = listSaver<ShareOptions, Any>(
    save = { it.toSaveList() },
    restore = { ShareOptions.fromSaveList(it) }
)

/** A card built and rendered for one set of [options]. */
private class Rendered(val options: ShareOptions, val card: Card, val bitmap: Bitmap)

/**
 * Share sheet for the Shabbat / Yom Tov run that contains (or follows) [from]: choose
 * image / text, language, look and contents, preview the card, then share or print it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCardSheet(
    from: LocalDate,
    prefs: UserPreferences,
    onOpenShulTimes: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val appHebrew = prefs.language == CalendarLanguage.HEBREW
    fun t(he: String, en: String) = if (appHebrew) he else en
    val israel = prefs.location == CalendarLocation.ISRAEL
    val hasCity = !(prefs.zmanimManualLat == 0.0 && prefs.zmanimManualLng == 0.0)
    val rtAvailable = ZmanimKeys.HAVDALAH_RT in prefs.selectedZmanim ||
        ZmanimKeys.TZET_RABBEINU_TAM in prefs.selectedZmanim
    val runStart = remember(from, israel) { ShabbatCard.run(from, israel).first() }

    var options by rememberSaveable(stateSaver = OPTIONS_SAVER) { mutableStateOf(ShareOptions(hebrew = appHebrew)) }
    // A print is always drawn in the Print look; true while that render is being made.
    var printing by remember { mutableStateOf(false) }

    // The latest finished render; kept on screen while the next one is drawn.
    val rendered by produceState<Rendered?>(null, options, prefs, from) {
        if (!hasCity) return@produceState
        val o = options
        value = withContext(Dispatchers.Default) {
            ShabbatCard.build(from, prefs, o.toCardOptions(rtAvailable))?.let { card ->
                Rendered(o, card, ShabbatCardRenderer.render(card, o.print, rtl = o.hebrew))
            }
        }
    }
    val current = rendered?.takeIf { it.options == options }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SHEET_BG,
        contentColor = Color.White
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (appHebrew) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding()
            ) {
                Text(t("שיתוף זמני שבת", "Share Shabbat times"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (!hasCity) {
                    Text(
                        t("הגדר עיר בהגדרות", "Set a city in Settings"), color = MUTED, fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
                    )
                    return@Column
                }
                rendered?.card?.let { c ->
                    Text(
                        listOf(c.title, c.dayDates, c.city).joinToString(" · "),
                        color = MUTED, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Heading(t("שליחה בתור", "Send as"))
                Segmented(
                    listOf(
                        ShareOptions.SendAs.IMAGE to t("תמונה", "Image"),
                        ShareOptions.SendAs.TEXT to t("טקסט", "Text"),
                        ShareOptions.SendAs.BOTH to t("תמונה + טקסט", "Image + text")
                    ),
                    options.sendAs
                ) { options = options.copy(sendAs = it) }

                Heading(t("שפה", "Language"))
                Segmented(listOf(false to "English", true to "עברית"), options.hebrew) {
                    options = options.copy(hebrew = it)
                }

                Heading(t("מראה", "Look"))
                Segmented(listOf(false to t("לילה", "Night"), true to t("הדפסה", "Print")), options.print) {
                    options = options.copy(print = it)
                }

                Heading(t("לכלול", "Include"))
                Row {
                    Toggle(t("זמני הבוקר", "Morning zmanim"), options.morningZmanim, true, Modifier.weight(1f)) {
                        options = options.copy(morningZmanim = it)
                    }
                    Toggle(t("רבנו תם", "Rabbeinu Tam"), options.rabbeinuTam && rtAvailable, rtAvailable, Modifier.weight(1f)) {
                        options = options.copy(rabbeinuTam = it)
                    }
                }
                Row {
                    Toggle(t("זמני בית הכנסת", "Shul times"), options.shulTimes, true, Modifier.weight(1f)) {
                        options = options.copy(shulTimes = it)
                    }
                    Toggle(t("קרדיט לאפליקציה", "App credit"), options.credit, true, Modifier.weight(1f)) {
                        options = options.copy(credit = it)
                    }
                }
                TextButton(onClick = onOpenShulTimes, contentPadding = ButtonDefaults.TextButtonContentPadding) {
                    Text(t("עריכת זמני בית הכנסת", "Edit shul times") + "  ›", color = GOLD)
                }

                // Preview
                Box(
                    Modifier.padding(top = 4.dp).fillMaxWidth(0.72f).aspectRatio(1080f / 1350f)
                        .align(Alignment.CenterHorizontally).clip(RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    rendered?.let { r ->
                        Image(
                            r.bitmap.asImageBitmap(),
                            contentDescription = t("תצוגה מקדימה של הכרטיס", "Card preview"),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (current == null || printing) CircularProgressIndicator(Modifier.size(28.dp), color = GOLD, strokeWidth = 3.dp)
                }

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            val r = current ?: return@OutlinedButton
                            val a = ctx.findActivity() ?: return@OutlinedButton
                            printing = true
                            scope.launch {
                                try {
                                    val bitmap = if (r.options.print) r.bitmap else withContext(Dispatchers.Default) {
                                        ShabbatCardRenderer.render(r.card, print = true, rtl = r.options.hebrew)
                                    }
                                    ShareCard.print(a, bitmap, ShareCard.fileName(runStart, print = true, hebrew = r.options.hebrew).removeSuffix(".png"))
                                } finally {
                                    printing = false
                                }
                            }
                        },
                        enabled = current != null && !printing,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(t("הדפסה", "Print"), color = Color.White, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            val r = current ?: return@Button
                            scope.launch {
                                val o = r.options
                                val file = if (o.includesImage)
                                    ShareCard.writePng(ctx, r.bitmap, ShareCard.fileName(runStart, o.print, o.hebrew)) else null
                                val text = if (o.includesText) ShabbatCardText.format(r.card) else null
                                ctx.startActivity(ShareCard.shareIntent(ctx, file, text))
                            }
                        },
                        enabled = current != null,
                        colors = ButtonDefaults.buttonColors(containerColor = GOLD, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(t("שיתוף", "Share"), fontWeight = FontWeight.Bold) }
                }
                Text(
                    t("נוצר במכשיר שלך. שום דבר לא נשלח.", "Made on your phone. Nothing is uploaded."),
                    color = MUTED, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text.uppercase(), color = MUTED, fontSize = 12.sp, letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(choices: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        choices.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = choices.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = GOLD, activeContentColor = Color.Black,
                    inactiveContainerColor = Color(0xFF2E2E2E), inactiveContentColor = Color.White,
                    activeBorderColor = GOLD, inactiveBorderColor = Color(0xFF444444)
                ),
                icon = {}
            ) { Text(label, maxLines = 1, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, enabled: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = GOLD, checkedThumbColor = Color.Black),
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(label, fontSize = 14.sp, color = if (enabled) Color.White else MUTED.copy(alpha = 0.4f))
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
