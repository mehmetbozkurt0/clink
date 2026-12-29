package com.mehmetbozkurt.clink

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIViewController

/** Opens the iOS share sheet over [screen] with [text] (the lobby's invite message). */
fun shareText(screen: UIViewController, text: String) = share(screen, text)

/** Opens the iOS share sheet with [image] as a PNG (the night summary). The file is replaced by the next one. */
suspend fun shareImage(screen: UIViewController, image: ImageBitmap) {
    val file = withContext(Dispatchers.IO) {
        val png = checkNotNull(Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)) { "Could not make the picture" }
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + "clink-night.png")
        check(png.bytes.toNSData().writeToURL(url, atomically = true)) { "Could not save the picture" }
        url
    }
    withContext(Dispatchers.Main) { share(screen, file) }
}

private fun share(screen: UIViewController, item: Any) {
    screen.presentViewController(UIActivityViewController(listOf(item), null), animated = true, completion = null)
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData = usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
