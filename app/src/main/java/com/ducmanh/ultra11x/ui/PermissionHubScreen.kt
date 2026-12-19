package com.ducmanh.ultra11x.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.ui.components.HyperOsColors
import com.ducmanh.ultra11x.ui.components.HyperOsDivider
import com.ducmanh.ultra11x.ui.components.HyperOsHeader
import com.ducmanh.ultra11x.ui.components.HyperOsInlineNotice
import com.ducmanh.ultra11x.ui.components.HyperOsNavRow
import com.ducmanh.ultra11x.ui.components.HyperOsToggleRow

@Composable
fun PermissionHubScreen(
    onManualCheckUpdate: () -> Unit,
    updateStatusMessage: String?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config by RearHubRepository.config.collectAsState()

    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
                ShizukuBridge.refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val hasPostNotif = remember(refreshTick) {
        PermissionNavigator.hasPostNotificationPermission(context)
    }
    val hasUsageAccess = remember(refreshTick) {
        PermissionNavigator.hasUsageAccess(context)
    }
    val canInstallUnknown = remember(refreshTick) {
        PermissionNavigator.canRequestPackageInstalls(context)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HyperOsColors.Background)
    ) {
        item {
            HyperOsHeader(title = "Cấp quyền")
        }

        item {
            HyperOsToggleRow(
                title = "Thông báo",
                checked = hasPostNotif,
                dimmed = !hasPostNotif,
                onCheckedChange = { enable ->
                    RearDisplayEngine.toggleSystemPermissionAsync(
                        key = "notif",
                        enable = enable,
                        onDone = { refreshTick++ },
                        onNeedManualFallback = {
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionNavigator.openAppDetails(context)
                            }
                        }
                    )
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Truy cập sử dụng",
                checked = hasUsageAccess,
                dimmed = !hasUsageAccess,
                onCheckedChange = { enable ->
                    RearDisplayEngine.toggleSystemPermissionAsync(
                        key = "usage",
                        enable = enable,
                        onDone = { refreshTick++ },
                        onNeedManualFallback = {
                            PermissionNavigator.openUsageAccess(context)
                        }
                    )
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Cài đặt APK (OTA)",
                checked = canInstallUnknown,
                dimmed = !canInstallUnknown,
                onCheckedChange = { enable ->
                    RearDisplayEngine.toggleSystemPermissionAsync(
                        key = "install",
                        enable = enable,
                        onDone = { refreshTick++ },
                        onNeedManualFallback = {
                            PermissionNavigator.openUnknownAppSources(context)
                        }
                    )
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Cài đặt bị hạn chế",
                checked = config.manualRestrictedAck,
                dimmed = !config.manualRestrictedAck,
                onCheckedChange = { enable ->
                    RearDisplayEngine.toggleSystemPermissionAsync(
                        key = "restricted",
                        enable = enable,
                        onDone = {
                            RearHubRepository.updateConfig { it.copy(manualRestrictedAck = enable) }
                            refreshTick++
                        },
                        onNeedManualFallback = {
                            RearHubRepository.updateConfig { it.copy(manualRestrictedAck = enable) }
                            if (enable) PermissionNavigator.openAppDetails(context)
                        }
                    )
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Tự khởi chạy",
                checked = config.manualAutostartAck,
                dimmed = !config.manualAutostartAck,
                onCheckedChange = { enable ->
                    RearHubRepository.updateConfig { it.copy(manualAutostartAck = enable) }
                    if (enable) PermissionNavigator.openXiaomiAutostart(context)
                }
            )
        }

        item {
            HyperOsToggleRow(
                title = "Pop-up & Màn hình khóa",
                checked = config.manualOtherPermAck,
                dimmed = !config.manualOtherPermAck,
                onCheckedChange = { enable ->
                    RearHubRepository.updateConfig { it.copy(manualOtherPermAck = enable) }
                    if (enable) PermissionNavigator.openXiaomiOtherPermissions(context)
                }
            )
        }

        item { HyperOsDivider() }

        item {
            HyperOsNavRow(
                title = "Cập nhật",
                value = "v${BuildConfig.VERSION_NAME}",
                onClick = onManualCheckUpdate
            )
        }

        if (!updateStatusMessage.isNullOrBlank()) {
            item {
                HyperOsInlineNotice(text = updateStatusMessage)
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
