package com.kdvc.mobile.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import java.io.File

@Composable
fun DataUriImage(
    dataUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(dataUri) { decodeDataUriBitmap(dataUri) } ?: return
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentScale = ContentScale.Crop,
    )
}

internal fun decodeDataUriBitmap(dataUri: String?): ImageBitmap? {
    if (dataUri.isNullOrBlank()) return null
    val bytes = if (dataUri.startsWith("data:")) {
        val base64 = dataUri.substringAfter("base64,", missingDelimiterValue = "")
        if (base64.isEmpty()) return null
        try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            return null
        }
    } else {
        val file = File(dataUri)
        if (!file.exists()) return null
        file.readBytes()
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}
