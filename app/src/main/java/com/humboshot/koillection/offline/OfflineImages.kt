package com.humboshot.koillection.offline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * The image files of the offline copy, in the app's private storage. The file name comes from the image path.
 *
 * - An exact file has the same content as the server file. The app uses it also when it is online,
 *   because the server gives a changed image a new path.
 * - A reduced file is a smaller version of the server file. The app uses it only while it is offline,
 *   so that online it still shows the full quality.
 */
object OfflineImages {
    internal const val DIRECTORY = "offline_images"
    private const val REDUCED_SUFFIX = ".r"
    private const val TEMP_SUFFIX = ".tmp"

    private lateinit var directory: File
    private val exact: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val reduced: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var ready = false

    /** Reads the list of files. Call it from a background thread at the start of the app. */
    @Synchronized
    fun init(context: Context) {
        if (ready) return
        directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
        directory.listFiles()?.forEach { file ->
            when {
                file.name.endsWith(TEMP_SUFFIX) -> file.delete()
                file.name.endsWith(REDUCED_SUFFIX) -> reduced += file.name.removeSuffix(REDUCED_SUFFIX)
                else -> exact += file.name
            }
        }
        ready = true
    }

    /** The file for the image [path], or null when there is none, or when the file is reduced and [offline] is false. */
    fun localFile(path: String, offline: Boolean): File? {
        if (!ready) return null
        val key = keyOf(path)
        return when {
            key in exact -> File(directory, key)
            offline && key in reduced -> File(directory, key + REDUCED_SUFFIX)
            else -> null
        }
    }

    fun has(job: ImageJob): Boolean {
        val key = keyOf(job.path)
        return if (job.maxSize == null) key in exact else key in reduced
    }

    /** Writes the image of [job]. A reduced image gets smaller first, if it is larger than the job allows. */
    fun write(job: ImageJob, bytes: ByteArray) {
        val key = keyOf(job.path)
        val maxSize = job.maxSize
        val name = if (maxSize == null) key else key + REDUCED_SUFFIX
        val content = if (maxSize == null) bytes else reduce(bytes, maxSize) ?: bytes

        val temp = File(directory, name + TEMP_SUFFIX)
        temp.writeBytes(content)
        check(temp.renameTo(File(directory, name))) { "Cannot save the image" }
        if (maxSize == null) exact += key else reduced += key
    }

    /** Deletes the files that are not for one of [jobs]. */
    fun keepOnly(jobs: Collection<ImageJob>) {
        if (!ready) return
        val keepExact = jobs.filter { it.maxSize == null }.mapTo(HashSet()) { keyOf(it.path) }
        val keepReduced = jobs.filter { it.maxSize != null }.mapTo(HashSet()) { keyOf(it.path) }
        exact.filterNot { it in keepExact }.forEach { key ->
            exact -= key
            File(directory, key).delete()
        }
        reduced.filterNot { it in keepReduced }.forEach { key ->
            reduced -= key
            File(directory, key + REDUCED_SUFFIX).delete()
        }
    }

    fun clear() = keepOnly(emptyList())

    /** The size of all files in bytes. */
    fun totalSize(): Long = if (ready) directory.listFiles()?.sumOf { it.length() } ?: 0 else 0

    private fun keyOf(path: String): String =
        MessageDigest.getInstance("SHA-256").digest(path.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(40)

    /** Returns a WebP image that is at most [maxSize] pixels wide and high, or null when it is small enough or not a bitmap (for example SVG). */
    private fun reduce(bytes: ByteArray, maxSize: Int): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        if (largest <= 0 || largest <= maxSize) return null

        var sampleSize = 1
        while (largest / (sampleSize * 2) >= maxSize) sampleSize *= 2
        val sampled = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sampleSize })
            ?: return null

        val scale = maxSize.toFloat() / maxOf(sampled.width, sampled.height)
        val bitmap = if (scale < 1f) {
            sampled.scale((sampled.width * scale).toInt().coerceAtLeast(1), (sampled.height * scale).toInt().coerceAtLeast(1))
        } else {
            sampled
        }

        val format = if (Build.VERSION.SDK_INT >= 30) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(format, 85, out)
            out.toByteArray()
        }
    }
}
