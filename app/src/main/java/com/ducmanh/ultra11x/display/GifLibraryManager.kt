package com.ducmanh.ultra11x.display

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.ducmanh.ultra11x.data.RearGifItem
import com.ducmanh.ultra11x.data.RearHubRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object GifLibraryManager {

    internal data class RemoteGifSpec(
        val id: String,
        val displayName: String,
        val remoteFile: String
    )

    private const val RAW_BASE =
        "https://raw.githubusercontent.com/ducmanh-jr/11ultra-X/main/11ultra-X-GIFs/"

    private val defaultRemotePack = listOf(
        RemoteGifSpec("doraemon_main", "Doraemon Toàn Cảnh", "doraemon_126x294_full_canh.gif"),
        RemoteGifSpec("doraemon_bread", "Bánh Mì Giúp Trí Nhớ", "banh_mi_giup_tri_nho_126x294_full_canh.gif"),
        RemoteGifSpec("doraemon_scene_1", "Doraemon Cảnh 1", "doraemon_scene_1_126x294.gif"),
        RemoteGifSpec("doraemon_scene_2", "Doraemon Cảnh 2", "doraemon_scene_2_126x294.gif"),
        RemoteGifSpec("doraemon_scene_3", "Doraemon Cảnh 3", "doraemon_scene_3_126x294.gif"),
        RemoteGifSpec("doraemon_scene_4", "Doraemon Cảnh 4", "doraemon_scene_4_126x294.gif"),
        RemoteGifSpec("doraemon_scene_5", "Doraemon Cảnh 5", "doraemon_scene_5_126x294.gif")
    )

    private fun gifDir(context: Context): File {
        return File(context.applicationContext.filesDir, "gifs").apply { mkdirs() }
    }

    private fun isValidGifFile(file: File): Boolean {
        if (!file.exists() || file.length() < 32L) return false
        return try {
            file.inputStream().use { ins ->
                val hdr = ByteArray(6)
                val read = ins.read(hdr)
                if (read < 4) return false
                hdr[0] == 'G'.code.toByte() &&
                    hdr[1] == 'I'.code.toByte() &&
                    hdr[2] == 'F'.code.toByte() &&
                    hdr[3] == '8'.code.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun importGifFromUri(context: Context, uri: Uri): RearGifItem? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        RearHubRepository.init(appCtx)
        val rawName = resolveDisplayName(appCtx, uri) ?: "GIF_${System.currentTimeMillis()}.gif"
        val cleanName = rawName.removeSuffix(".gif").removeSuffix(".GIF").trim().take(36)
            .ifBlank { "GIF tùy chỉnh" }
        val id = "custom_${System.currentTimeMillis()}"
        val dest = File(gifDir(appCtx), "$id.gif")

        val copied = try {
            appCtx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            isValidGifFile(dest)
        } catch (_: Exception) {
            false
        }

        if (!copied) {
            dest.delete()
            RearHubRepository.showNotice("File không phải GIF hợp lệ", isError = true)
            return@withContext null
        }

        val item = RearGifItem(
            id = id,
            name = cleanName,
            filePath = dest.absolutePath,
            enabled = true
        )
        RearHubRepository.updateGifItems { it + item }
        val sizeMb = dest.length() / (1024f * 1024f)
        if (sizeMb > 10f) {
            RearHubRepository.showNotice(
                "✓ Đã thêm $cleanName (lưu ý: ${"%.1f".format(sizeMb)} MB hơi nặng, nên dùng <10 MB)"
            )
        } else {
            RearHubRepository.showNotice("✓ Đã thêm GIF: $cleanName")
        }
        item
    }

    suspend fun downloadResourcePack(context: Context): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        RearHubRepository.init(appCtx)
        if (RearHubRepository.gifDownloadBusy.value) return@withContext 0

        RearHubRepository.setGifDownloadState(true, "Đang kết nối kho GIF...")
        var addedCount = 0
        try {
            val pack = fetchRemoteManifest() ?: defaultRemotePack
            val dir = gifDir(appCtx)
            pack.forEachIndexed { idx, spec ->
                val url = "${RAW_BASE}${spec.remoteFile}"
                val dest = File(dir, "${spec.id}.gif")
                val existingItem = RearHubRepository.gifItems.value.firstOrNull { it.id == spec.id }
                val remoteSize = fetchRemoteSize(url)
                val upToDate = existingItem != null &&
                    isValidGifFile(dest) &&
                    (remoteSize < 0L || dest.length() == remoteSize)
                if (upToDate) {
                    addedCount++
                    return@forEachIndexed
                }
                RearHubRepository.setGifDownloadState(
                    true,
                    "Đang tải (${idx + 1}/${pack.size}): ${spec.displayName}"
                )
                val tmp = File(dir, "${spec.id}.tmp")
                val ok = downloadFile(url, tmp) && isValidGifFile(tmp)
                if (ok) {
                    if (dest.exists()) dest.delete()
                    tmp.renameTo(dest)
                    val item = RearGifItem(
                        id = spec.id,
                        name = spec.displayName,
                        filePath = dest.absolutePath,
                        enabled = existingItem?.enabled ?: true
                    )
                    RearHubRepository.updateGifItems { list ->
                        if (list.any { it.id == item.id }) {
                            list.map { if (it.id == item.id) item else it }
                        } else {
                            list + item
                        }
                    }
                    addedCount++
                } else {
                    tmp.delete()
                }
            }
            if (addedCount > 0) {
                RearHubRepository.showNotice("✓ Đã sẵn sàng $addedCount GIF trong kho")
            } else {
                RearHubRepository.showNotice("Chưa tải được GIF — kiểm tra mạng Wi-Fi/4G", isError = true)
            }
        } finally {
            RearHubRepository.setGifDownloadState(false, null)
        }
        addedCount
    }

    fun toggleGifEnabled(id: String, enabled: Boolean) {
        RearHubRepository.updateGifItems { list ->
            list.map { if (it.id == id) it.copy(enabled = enabled) else it }
        }
    }

    fun setAllGifsEnabled(enabled: Boolean) {
        RearHubRepository.updateGifItems { list ->
            list.map { it.copy(enabled = enabled) }
        }
    }

    private fun fetchRemoteManifest(): List<RemoteGifSpec>? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("${RAW_BASE}manifest.json").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return null
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            parseRemoteManifest(raw)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    internal fun parseRemoteManifest(raw: String): List<RemoteGifSpec>? {
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<RemoteGifSpec>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("displayName").trim()
                val file = obj.optString("remoteFile").trim()
                if (id.isNotEmpty() && name.isNotEmpty() && file.isNotEmpty()) {
                    result.add(RemoteGifSpec(id, name, file))
                }
            }
            result.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    fun deleteGif(id: String) {
        val target = RearHubRepository.gifItems.value.firstOrNull { it.id == id }
        RearHubRepository.updateGifItems { list -> list.filterNot { it.id == id } }
        if (target != null) {
            try {
                File(target.filePath).delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun fetchRemoteSize(urlStr: String): Long {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode in 200..299) conn.contentLengthLong else -1L
        } catch (_: Exception) {
            -1L
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadFile(urlStr: String, dest: File): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return false
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }
}
