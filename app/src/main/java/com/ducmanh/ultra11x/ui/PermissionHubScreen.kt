package com.ducmanh.ultra11x.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ducmanh.ultra11x.BuildConfig
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.root.RootManager
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.shizuku.ShizukuState
import kotlinx.coroutines.launch

@Composable
fun PermissionHubScreen(
    onManualCheckUpdate: () -> Unit,
    updateStatusMessage: String?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val config by RearHubRepository.config.collectAsState()
    val shizukuState by ShizukuBridge.state.collectAsState()

    var refreshTick by remember { mutableIntStateOf(0) }
    var shizukuBusy by remember { mutableStateOf(false) }
    var shizukuResults by remember { mutableStateOf<List<Pair<String, Boolean>>>(emptyList()) }
    var shizukuActionMessage by remember { mutableStateOf<String?>(null) }
    var suPresent by remember { mutableStateOf(false) }
    var rootGranted by remember { mutableStateOf(false) }
    var rootBusy by remember { mutableStateOf(false) }
    var rootResults by remember { mutableStateOf<List<Pair<String, Boolean>>>(emptyList()) }
    var rootActionMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshTick) {
        ShizukuBridge.refreshState()
        suPresent = RootManager.isSuBinaryPresent()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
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
    val hasMiSubscreen = remember(refreshTick) {
        PermissionNavigator.isMiSubscreenInstalled(context)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Trung tâm Cấp quyền",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Khuyên dùng Shizuku (không cần Root) để điều khiển màn hình phụ, hoặc dùng Root nếu máy đã root.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF64748B)
            )
        }

        // 0. SHIZUKU CARD (RECOMMENDED – NO ROOT)
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(
                    1.5.dp,
                    if (shizukuState == ShizukuState.READY) Color(0xFF86EFAC) else Color(0xFF0284C7)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SHIZUKU (Không cần Root)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = when (shizukuState) {
                                ShizukuState.READY -> "✓ Đã sẵn sàng"
                                ShizukuState.PERMISSION_REQUIRED -> "Chờ cấp quyền"
                                ShizukuState.NOT_RUNNING -> "Chưa bật dịch vụ"
                                ShizukuState.NOT_INSTALLED -> "Chưa cài đặt"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (shizukuState) {
                                ShizukuState.READY -> Color(0xFF16A34A)
                                ShizukuState.PERMISSION_REQUIRED,
                                ShizukuState.NOT_RUNNING -> Color(0xFFD97706)
                                ShizukuState.NOT_INSTALLED -> Color(0xFF64748B)
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (shizukuState != ShizukuState.READY) {
                        Text(
                            text = "1. Cài ứng dụng Shizuku (Google Play / shizuku.rikka.app)\n" +
                                "2. Mở Shizuku → Ghép nối bằng Gỡ lỗi không dây → bấm Bắt đầu\n" +
                                "3. Quay lại 11ultra-X bấm \"Cấp quyền Shizuku\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF475569)
                        )
                        Spacer(Modifier.height(10.dp))
                    } else {
                        Text(
                            text = "Shizuku đã kết nối. Bạn có thể đổi thời gian sáng màn phụ, tự bật sáng khi mở app, và cấp nhanh toàn bộ quyền bên dưới.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF475569)
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    when (shizukuState) {
                        ShizukuState.NOT_INSTALLED -> {
                            Button(
                                onClick = { ShizukuBridge.openOrInstallShizuku(context) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Cài Shizuku")
                            }
                        }
                        ShizukuState.NOT_RUNNING -> {
                            Button(
                                onClick = { ShizukuBridge.openOrInstallShizuku(context) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Mở Shizuku")
                            }
                        }
                        ShizukuState.PERMISSION_REQUIRED -> {
                            Button(
                                onClick = {
                                    ShizukuBridge.requestPermission()
                                    refreshTick++
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Cấp quyền Shizuku")
                            }
                        }
                        ShizukuState.READY -> {
                            Button(
                                enabled = !shizukuBusy,
                                onClick = {
                                    scope.launch {
                                        shizukuBusy = true
                                        shizukuResults = RootManager.grantAll(context)
                                        val okCount = shizukuResults.count { it.second }
                                        shizukuActionMessage = "Đã cấp $okCount/${shizukuResults.size} quyền qua Shizuku."
                                        shizukuBusy = false
                                        refreshTick++
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Cấp TẤT CẢ quyền qua Shizuku")
                            }
                        }
                    }

                    if (shizukuActionMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = shizukuActionMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF0284C7),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (shizukuResults.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        shizukuResults.forEach { (label, ok) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF334155)
                                )
                                Text(
                                    text = if (ok) "✓" else "✗",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ok) Color(0xFF16A34A) else Color(0xFFDC2626)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. ROOT PERMISSION CARD
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(
                    1.5.dp,
                    if (rootGranted) Color(0xFF86EFAC) else Color(0xFFBAE6FD)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "QUYỀN ROOT (Magisk / KernelSU)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = when {
                                rootGranted -> "✓ Đã cấp root"
                                suPresent -> "Có su – chưa cấp"
                                else -> "Không phát hiện root"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                rootGranted -> Color(0xFF16A34A)
                                suPresent -> Color(0xFFD97706)
                                else -> Color(0xFF64748B)
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (!suPresent && !rootGranted) {
                        Text(
                            text = "Máy chưa phát hiện tệp nhị phân su (Magisk/KernelSU/APatch). Bạn vẫn có thể cấp quyền thủ công ở các thẻ bên dưới.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            enabled = !rootBusy,
                            onClick = {
                                scope.launch {
                                    rootBusy = true
                                    suPresent = RootManager.isSuBinaryPresent()
                                    if (suPresent) {
                                        rootGranted = RootManager.requestRoot()
                                        if (rootGranted) {
                                            RearHubRepository.setRootReady(true)
                                        }
                                    }
                                    rootBusy = false
                                    refreshTick++
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kiểm tra lại")
                        }
                    } else {
                        Text(
                            text = "Dùng quyền Root để tự động cấp tất cả quyền cho 11ultra-X chỉ bằng 1 chạm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF475569)
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = !rootBusy,
                                onClick = {
                                    scope.launch {
                                        rootBusy = true
                                        rootGranted = RootManager.requestRoot()
                                        RearHubRepository.setRootReady(rootGranted)
                                        rootActionMessage = if (rootGranted) {
                                            "Đã được cấp quyền Root (uid=0)."
                                        } else {
                                            "Yêu cầu quyền Root bị từ chối hoặc chưa có su."
                                        }
                                        rootBusy = false
                                        refreshTick++
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Yêu cầu quyền Root")
                            }
                            Button(
                                enabled = rootGranted && !rootBusy,
                                onClick = {
                                    scope.launch {
                                        rootBusy = true
                                        rootResults = RootManager.grantAll(context)
                                        val okCount = rootResults.count { it.second }
                                        rootActionMessage = "Đã cấp $okCount/${rootResults.size} quyền qua Root."
                                        rootBusy = false
                                        refreshTick++
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Cấp TẤT CẢ bằng Root")
                            }
                        }

                        if (rootActionMessage != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = rootActionMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF0284C7),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (rootResults.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            rootResults.forEach { (label, ok) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF334155)
                                    )
                                    Text(
                                        text = if (ok) "✓" else "✗",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (ok) Color(0xFF16A34A) else Color(0xFFDC2626)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. MANUAL PERMISSION CARDS
        item {
            ManualCheckCard(
                title = "Bước 0: Mở khóa 'Cài đặt bị hạn chế' (Android 14)",
                description = "Mở Thông tin ứng dụng → menu (⋮) → 'Cho phép cài đặt bị hạn chế' để mở khóa các quyền đặc biệt.",
                buttonLabel = "Mở Thông tin ứng dụng",
                checked = config.manualRestrictedAck,
                onCheckedChange = { ack ->
                    RearHubRepository.updateConfig { it.copy(manualRestrictedAck = ack) }
                },
                onActionClick = { PermissionNavigator.openAppDetails(context) }
            )
        }

        item {
            AutoStatusCard(
                title = "1. Quyền hiện thông báo",
                description = "Cho phép ứng dụng hiển thị thông báo và trạng thái cập nhật.",
                granted = hasPostNotif,
                buttonLabel = "Cấp quyền ngay",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
        }

        item {
            AutoStatusCard(
                title = "2. Truy cập dữ liệu sử dụng (Usage Access)",
                description = "Nhận biết khi bạn mở bất kỳ ứng dụng nào để tự bật sáng màn hình phụ.",
                granted = hasUsageAccess,
                buttonLabel = "Mở Truy cập sử dụng",
                onClick = { PermissionNavigator.openUsageAccess(context) }
            )
        }

        item {
            AutoStatusCard(
                title = "3. Cài đặt bản cập nhật từ GitHub (OTA)",
                description = "Cho phép 11ultra-X tự mở trình cài đặt APK khi có phiên bản mới.",
                granted = canInstallUnknown,
                buttonLabel = "Cho phép nguồn không xác định",
                onClick = { PermissionNavigator.openUnknownAppSources(context) }
            )
        }

        item {
            ManualCheckCard(
                title = "4. HyperOS: Tự khởi chạy (Autostart)",
                description = "Mở trình bảo mật Xiaomi để cho phép 11ultra-X tự khởi chạy.",
                buttonLabel = "Mở Autostart Xiaomi",
                checked = config.manualAutostartAck,
                onCheckedChange = { ack ->
                    RearHubRepository.updateConfig { it.copy(manualAutostartAck = ack) }
                },
                onActionClick = { PermissionNavigator.openXiaomiAutostart(context) }
            )
        }

        item {
            ManualCheckCard(
                title = "5. HyperOS: Quyền khác (Pop-up & Màn hình khóa)",
                description = "Cho phép hiển thị pop-up chạy nền và trên màn hình khóa.",
                buttonLabel = "Mở Quyền khác Xiaomi",
                checked = config.manualOtherPermAck,
                onCheckedChange = { ack ->
                    RearHubRepository.updateConfig { it.copy(manualOtherPermAck = ack) }
                },
                onActionClick = { PermissionNavigator.openXiaomiOtherPermissions(context) }
            )
        }

        // Shortcut to Xiaomi stock subscreen settings for parallel usage
        item {
            OutlinedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF0F9FF)),
                border = BorderStroke(1.dp, Color(0xFFBAE6FD))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Màn hình phụ gốc (com.xiaomi.misubscreenui)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0369A1)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (hasMiSubscreen) {
                            "11ultra-X chạy song song với màn hình phụ mặc định Xiaomi. Bấm để mở nhanh cài đặt đồng hồ/ảnh gốc."
                        } else {
                            "Không phát hiện com.xiaomi.misubscreenui."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF334155)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { PermissionNavigator.openMiSubscreenSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Mở cài đặt Màn hình phụ Xiaomi")
                    }
                }
            }
        }

        // 3. GITHUB OTA UPDATER CARD
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cập nhật qua GitHub",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF0284C7),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "github.com/ducmanh-jr/11ultra-X",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B)
                    )
                    if (updateStatusMessage != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = updateStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF0284C7)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onManualCheckUpdate,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Kiểm tra cập nhật ngay")
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoStatusCard(
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (granted) "✓ Đã bật" else "Chưa bật",
                    color = if (granted) Color(0xFF16A34A) else Color(0xFFDC2626),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
            Spacer(Modifier.height(10.dp))
            if (granted) {
                OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                    Text("Mở lại cài đặt")
                }
            } else {
                Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun ManualCheckCard(
    title: String,
    description: String,
    buttonLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onActionClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Spacer(Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onActionClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(buttonLabel)
                }
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                Text("Xong", style = MaterialTheme.typography.labelMedium, color = Color(0xFF334155))
            }
        }
    }
}
