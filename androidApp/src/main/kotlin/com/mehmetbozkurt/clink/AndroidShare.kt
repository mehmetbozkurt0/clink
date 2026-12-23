package com.mehmetbozkurt.clink

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Opens Android's share sheet with [text] (the lobby's invite message). */
fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, null))
}

/** Opens Android's share sheet with [image] as a PNG (the night summary). The file is replaced by the next one. */
suspend fun shareImage(context: Context, image: ImageBitmap) {
    val uri = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "share").apply { mkdirs() }.resolve("clink-night.png")
        val saved = file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!saved) throw IOException("Could not save the picture")
        FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        // The share sheet's own preview needs the read grant too, and takes it from the clip.
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}
