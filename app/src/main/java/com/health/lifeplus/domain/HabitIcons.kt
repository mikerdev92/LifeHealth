package com.health.lifeplus.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

/** Custom habit icons stored under app files as `file:<name>`. */
object HabitIcons {
    const val FILE_PREFIX = "file:"
    private const val ICON_SIDE = 256

    fun isCustomFileIcon(key: String): Boolean = key.startsWith(FILE_PREFIX)

    fun resolveFile(context: Context, key: String): File? {
        if (!isCustomFileIcon(key)) return null
        val name = key.removePrefix(FILE_PREFIX)
        if (name.isEmpty() || name.contains('/') || name.contains('\\') || name.contains("..")) {
            return null
        }
        return File(File(context.filesDir, "habit_icons"), name)
    }

    fun decodeBitmap(context: Context, key: String, maxSide: Int = ICON_SIDE): Bitmap? {
        val file = resolveFile(context, key) ?: return null
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = sampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    fun importFromUri(context: Context, uri: Uri): String? {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        return try {
            saveSquareIcon(context, raw)
        } finally {
            raw.recycle()
        }
    }

    fun importFromFile(context: Context, file: File): String? {
        if (!file.exists()) return null
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        return try {
            saveSquareIcon(context, raw)
        } finally {
            raw.recycle()
        }
    }

    /** Temp file for camera capture via FileProvider. */
    fun createCaptureFile(context: Context): File {
        val dir = File(context.cacheDir, "habit_icon_capture").also { it.mkdirs() }
        return File(dir, "capture_${UUID.randomUUID()}.jpg")
    }

    private fun saveSquareIcon(context: Context, raw: Bitmap): String? {
        val dir = File(context.filesDir, "habit_icons").also { it.mkdirs() }
        val name = "icon_${UUID.randomUUID()}.jpg"
        val out = File(dir, name)
        val square = centerCropSquare(raw, ICON_SIDE)
        return try {
            FileOutputStream(out).use { fos ->
                square.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            "$FILE_PREFIX$name"
        } catch (_: Exception) {
            out.delete()
            null
        } finally {
            if (square !== raw) square.recycle()
        }
    }

    private fun centerCropSquare(bitmap: Bitmap, side: Int): Bitmap {
        val size = min(bitmap.width, bitmap.height)
        val x = (bitmap.width - size) / 2
        val y = (bitmap.height - size) / 2
        val cropped = Bitmap.createBitmap(bitmap, x, y, size, size)
        if (cropped.width == side && cropped.height == side) return cropped
        val scaled = Bitmap.createScaledBitmap(cropped, side, side, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    private fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= maxSide && h / 2 >= maxSide) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
