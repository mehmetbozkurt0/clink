package com.mehmetbozkurt.clink

import com.mehmetbozkurt.clink.content.ContentCache
import com.mehmetbozkurt.clink.prefs.LocalStore
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToURL

/**
 * A text file in the app's private Application Support folder, replaced whole on every write, so a crash never leaves
 * half a file. Without [backedUp] it sits in a folder of its own that iCloud backup skips: every write makes a new file,
 * which would lose the mark if the file carried it.
 */
@OptIn(ExperimentalForeignApi::class)
class AppFile(private val name: String, private val backedUp: Boolean) : ContentCache, LocalStore {
    override suspend fun read(): String? = withContext(Dispatchers.IO) {
        NSString.stringWithContentsOfURL(url(), NSUTF8StringEncoding, null)
    }

    override suspend fun write(text: String) = withContext(Dispatchers.IO) {
        @Suppress("CAST_NEVER_SUCCEEDS")
        val saved = (text as NSString).writeToURL(url(), atomically = true, encoding = NSUTF8StringEncoding, error = null)
        check(saved) { "Could not save $name" }
    }

    private fun url(): NSURL {
        val files = NSFileManager.defaultManager
        val support = files.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
        val folder = if (backedUp) support else support.URLByAppendingPathComponent("no-backup", isDirectory = true)!!
        files.createDirectoryAtURL(folder, withIntermediateDirectories = true, attributes = null, error = null)
        if (!backedUp) folder.setResourceValue(true, NSURLIsExcludedFromBackupKey, null)
        return folder.URLByAppendingPathComponent(name)!!
    }
}
