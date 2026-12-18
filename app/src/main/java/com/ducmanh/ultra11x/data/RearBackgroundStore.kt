package com.ducmanh.ultra11x.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object RearBackgroundStore {

    private const val FILE_NAME = "rear_wallpaper.jpg"

    suspend fun importFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val targetW = 294
            val targetH = 588
            val scaled = centerCropScale(raw, targetW, targetH)
            if (scaled !== raw) raw.recycle()

            val outFile = File(context.filesDir, FILE_NAME)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun clear(context: Context) {
        val outFile = File(context.filesDir, FILE_NAME)
        if (outFile.exists()) {
            outFile.delete()
        }
    }

    private fun centerCropScale(src: Bitmap, dstW: Int, dstH: Int): Bitmap {
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val dstRatio = dstW.toFloat() / dstH.toFloat()
        val (cropW, cropH) = if (srcRatio > dstRatio) {
            (src.height * dstRatio).toInt().coerceAtLeast(1) to src.height
        } else {
            src.width to (src.width / dstRatio).toInt().coerceAtLeast(1)
        }
        val x = ((src.width - cropW) / 2).coerceAtLeast(0)
        val y = ((src.height - cropH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(src, x, y, cropW, cropH)
        val scaled = Bitmap.createScaledBitmap(cropped, dstW, dstH, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }
}
