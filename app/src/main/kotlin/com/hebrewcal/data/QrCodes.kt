package com.hebrewcal.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Drawing and reading QR codes (zxing core); the share codes are QR alphanumeric text, so they draw densest. */
object QrCodes {
    /** [text] as a black-on-white bitmap of [size] px with a four-module quiet zone, at error-correction level M. */
    fun encode(text: String, size: Int): Bitmap {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4)
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size) { i -> if (m.get(i % size, i / size)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    /** The text of the QR code in [bitmap] (a photo or screenshot), or null if none can be read. */
    fun decode(bitmap: Bitmap): String? {
        val w = bitmap.width; val h = bitmap.height
        val pixels = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
        val source = RGBLuminanceSource(w, h, pixels)
        val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
        for (s in listOf(source, source.invert())) {
            try { return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(s)), hints).text } catch (e: NotFoundException) {
            } catch (e: com.google.zxing.ChecksumException) {
            } catch (e: com.google.zxing.FormatException) {}
        }
        return null
    }
}
