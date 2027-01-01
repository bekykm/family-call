package com.familycall.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Copies chosen photos into the app's private folder, so they keep working if the original is
 * deleted from the gallery. Photos are shrunk, which keeps scrolling smooth with many children.
 */
class PhotoStore(private val context: Context) {
    private val folder: File get() = File(context.filesDir, "photos").apply { mkdirs() }

    /** Returns the new file name, or null if the picture could not be read. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return@withContext null
            var sample = 1
            while (longest / (sample * 2) >= MAX_SIZE) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@withContext null

            val degrees = resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
            val scale = minOf(1f, MAX_SIZE.toFloat() / maxOf(decoded.width, decoded.height))
            val matrix = Matrix().apply {
                postScale(scale, scale)
                postRotate(degrees.toFloat())
            }
            val finished = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

            val name = "${UUID.randomUUID()}.jpg"
            val saved = File(folder, name).outputStream().use { finished.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            name.takeIf { saved }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    suspend fun load(name: String): Bitmap? = withContext(Dispatchers.IO) {
        BitmapFactory.decodeFile(File(folder, name).path)
    }

    /** Deletes every photo that no child uses any more. */
    suspend fun deleteUnused(used: Set<String>) {
        withContext(Dispatchers.IO) {
            folder.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
        }
    }

    private companion object {
        const val MAX_SIZE = 1080
    }
}
