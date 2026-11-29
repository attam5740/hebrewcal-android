package com.hebrewcal.ui.share

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import com.hebrewcal.data.CardOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** What the share sheet's controls are set to. */
data class ShareOptions(
    val hebrew: Boolean,
    val sendAs: SendAs = SendAs.BOTH,
    val print: Boolean = false,
    val morningZmanim: Boolean = true,
    val rabbeinuTam: Boolean = true,
    val shulTimes: Boolean = true,
    val credit: Boolean = true
) {
    enum class SendAs { IMAGE, TEXT, BOTH }

    val includesImage get() = sendAs != SendAs.TEXT
    val includesText get() = sendAs != SendAs.IMAGE

    /** [rabbeinuTamAvailable]: Rabbeinu Tam is among the user's chosen zmanim. */
    fun toCardOptions(rabbeinuTamAvailable: Boolean) = CardOptions(
        hebrew = hebrew,
        print = print,
        morningZmanim = morningZmanim,
        rabbeinuTam = rabbeinuTam && rabbeinuTamAvailable,
        shulTimes = shulTimes,
        credit = credit
    )

    /** The options as saveable values (booleans and the send-as name), for surviving rotation. */
    fun toSaveList(): List<Any> = listOf(hebrew, sendAs.name, print, morningZmanim, rabbeinuTam, shulTimes, credit)

    companion object {
        /** The options [toSaveList] wrote. */
        fun fromSaveList(saved: List<Any>) = ShareOptions(
            hebrew = saved[0] as Boolean,
            sendAs = SendAs.valueOf(saved[1] as String),
            print = saved[2] as Boolean,
            morningZmanim = saved[3] as Boolean,
            rabbeinuTam = saved[4] as Boolean,
            shulTimes = saved[5] as Boolean,
            credit = saved[6] as Boolean
        )
    }
}

/** Writing, sending and printing the rendered Shabbat card. */
object ShareCard {

    const val AUTHORITY = "com.hebrewcal.share"
    private const val DIR = "share"
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    fun fileName(date: LocalDate, print: Boolean, hebrew: Boolean): String =
        "shabbat-${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}-${if (print) "print" else "night"}-${if (hebrew) "he" else "en"}.png"

    /** Writes [bitmap] as cacheDir/share/[name], overwriting it, and clears cards older than a week. */
    suspend fun writePng(context: Context, bitmap: Bitmap, name: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        dir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
        val file = File(dir, name)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }

    /** A chooser for an image, a text, or both together. */
    fun shareIntent(context: Context, file: File?, text: String?): Intent {
        val send = Intent(Intent.ACTION_SEND)
        if (file != null) {
            val uri = FileProvider.getUriForFile(context, AUTHORITY, file)
            send.type = "image/png"
            send.putExtra(Intent.EXTRA_STREAM, uri)
            // ClipData carries the grant through the chooser to the target app.
            send.clipData = ClipData.newRawUri(file.name, uri)
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            send.type = "text/plain"
        }
        if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
        return Intent.createChooser(send, null).apply {
            if (file != null) addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun print(activity: Activity, bitmap: Bitmap, jobName: String) {
        PrintHelper(activity).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap(jobName, bitmap)
    }
}
