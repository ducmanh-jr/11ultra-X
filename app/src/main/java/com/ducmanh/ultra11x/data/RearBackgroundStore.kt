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

    private const val WALLPAPER_FILE_NAME = "rear_wallpaper.jpg"
    private const val QR_FILE_NAME = "rear_qr.png"

    suspend fun importFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val scaled = centerCropScale(raw, 294, 588)
            if (scaled !== raw) raw.recycle()

            val outFile = File(context.filesDir, WALLPAPER_FILE_NAME)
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
        val outFile = File(context.filesDir, WALLPAPER_FILE_NAME)
        if (outFile.exists()) {
            outFile.delete()
        }
    }

    suspend fun importQr(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val maxSide = 294
            val ratio = minOf(
                maxSide.toFloat() / raw.width.coerceAtLeast(1),
                maxSide.toFloat() / raw.height.coerceAtLeast(1),
                1f
            )
            val dstW = (raw.width * ratio).toInt().coerceAtLeast(1)
            val dstH = (raw.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (dstW != raw.width || dstH != raw.height) {
                Bitmap.createScaledBitmap(raw, dstW, dstH, true).also { raw.recycle() }
            } else {
                raw
            }

            val outFile = File(context.filesDir, QR_FILE_NAME)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun clearQr(context: Context) {
        val outFile = File(context.filesDir, QR_FILE_NAME)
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
