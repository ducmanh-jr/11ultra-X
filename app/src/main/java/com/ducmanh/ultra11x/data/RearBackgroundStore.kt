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

    private const val QR_FILE_NAME = "rear_qr.png"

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
}
