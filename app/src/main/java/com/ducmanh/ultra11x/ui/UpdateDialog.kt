package com.ducmanh.ultra11x.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.ui.components.HyperOsColors
import com.ducmanh.ultra11x.updater.GitHubReleaseInfo
import com.ducmanh.ultra11x.updater.GitHubUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun UpdateDialog(
    release: GitHubReleaseInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val sizeMb = if (release.apkSizeBytes > 0) {
        String.format(Locale.US, " (%.1f MB)", release.apkSizeBytes / (1024f * 1024f))
    } else {
        ""
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        titleContentColor = HyperOsColors.TextPrimary,
        textContentColor = HyperOsColors.TextSecondary,
        title = {
            Text(
                text = "Bản mới ${release.tagName}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME} → ${release.tagName}$sizeMb",
                    style = MaterialTheme.typography.bodySmall,
                    color = HyperOsColors.Accent,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodySmall
                )
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = HyperOsColors.Accent,
                        trackColor = HyperOsColors.TrackOff,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Đang tải APK: $progress%",
                        style = MaterialTheme.typography.labelSmall,
                        color = HyperOsColors.TextSecondary
                    )
                }
                if (errorText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = HyperOsColors.Error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HyperOsColors.Accent,
                    contentColor = Color.White
                ),
                onClick = {
                    if (!release.apkDownloadUrl.startsWith("https://")) {
                        errorText = "Đường dẫn tải APK không hợp lệ."
                        return@Button
                    }
                    if (!PermissionNavigator.canRequestPackageInstalls(context)) {
                        PermissionNavigator.openUnknownAppSources(context)
                        errorText = "Bật 'Cho phép từ nguồn này' rồi bấm lại."
                        return@Button
                    }
                    downloading = true
                    errorText = null
                    scope.launch {
                        val res = GitHubUpdater.downloadApk(context, release.apkDownloadUrl) { pct ->
                            scope.launch(Dispatchers.Main) {
                                progress = pct
                            }
                        }
                        downloading = false
                        res.onSuccess { file ->
                            val installRes = GitHubUpdater.installDownloadedApk(context, file)
                            installRes.onSuccess {
                                onDismiss()
                            }.onFailure { err ->
                                errorText = err.message ?: "Không mở được trình cài đặt APK"
                            }
                        }.onFailure { err ->
                            errorText = err.message ?: "Lỗi tải APK"
                        }
                    }
                }
            ) {
                Text(if (downloading) "Đang tải..." else "Cập nhật")
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) {
                    Text("Để sau", color = HyperOsColors.TextSecondary)
                }
            }
        }
    )
}
