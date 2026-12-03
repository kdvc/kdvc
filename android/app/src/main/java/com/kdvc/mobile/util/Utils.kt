package com.kdvc.mobile.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MAX_IMAGE_DIMENSION = 512
private const val IMAGE_JPEG_QUALITY = 85

fun uriToBase64DataUri(context: Context, uri: Uri): String? {
    return try {
        val bitmap = decodeDownsampled(context, uri) ?: return null
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, IMAGE_JPEG_QUALITY, output)
        val base64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$base64"
    } catch (_: Exception) {
        null
    }
}

private fun sampleSizeFor(width: Int, height: Int): Int {
    val maxDim = maxOf(width, height)
    return ((maxDim + MAX_IMAGE_DIMENSION - 1) / MAX_IMAGE_DIMENSION).coerceAtLeast(1)
}

private fun decodeDownsampled(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.setTargetSampleSize(sampleSizeFor(info.size.width, info.size.height))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    // Android 8.x: read the size first, then decode only as many pixels as needed.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
    }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}

fun parseEmailsFromText(text: String): List<String> {
    val regex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    return regex.findAll(text).map { it.value.lowercase() }.distinct().toList()
}

val DAY_NAMES_PT = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")

private val CLASS_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm").withZone(ZoneId.systemDefault())

/** "21/10/2026 · 14:00" from an ISO instant; falls back to the raw string. */
fun formatClassDate(iso: String): String = try {
    CLASS_DATE_FORMAT.format(Instant.parse(iso))
} catch (_: Exception) {
    iso
}
