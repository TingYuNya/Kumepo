package app.kumepo.mobile.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Client-Side Screenshot Compressor & EXIF Stripper for Cloudflare Free-Tier (Section 9.3)
 *
 * Re-encodes selected/shared screenshots via Android Bitmap into WebP/JPEG <= 512 KiB,
 * automatically stripping EXIF GPS/device/camera metadata before upload.
 */
data class SanitizedScreenshot(
    val mimeType: String,
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
)

object ImageSanitizer {
    const val FREE_TIER_MAX_BYTES = 512 * 1024

    fun computeTargetDimensions(origW: Int, origH: Int, maxDimension: Int = 1280): Pair<Int, Int> {
        if (origW <= 0 || origH <= 0) return 1 to 1
        val longest = max(origW, origH)
        if (longest <= maxDimension) return origW to origH
        val ratio = maxDimension.toFloat() / longest.toFloat()
        return max(1, (origW * ratio).roundToInt()) to max(1, (origH * ratio).roundToInt())
    }

    fun compressAndStripExif(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280,
        maxBytes: Int = FREE_TIER_MAX_BYTES,
    ): SanitizedScreenshot? {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
        val (targetW, targetH) = computeTargetDimensions(decoded.width, decoded.height, maxDimension)
        val scaled = if (targetW != decoded.width || targetH != decoded.height) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also { decoded.recycle() }
        } else {
            decoded
        }

        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }

        var quality = 85
        var outBytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            scaled.compress(format, quality, baos)
            outBytes = baos.toByteArray()
            quality -= 12
        } while (outBytes.size > maxBytes && quality >= 35)

        val w = scaled.width
        val h = scaled.height
        scaled.recycle()

        return if (outBytes.size <= maxBytes) {
            SanitizedScreenshot(mimeType = "image/webp", bytes = outBytes, width = w, height = h)
        } else {
            null
        }
    }
}
