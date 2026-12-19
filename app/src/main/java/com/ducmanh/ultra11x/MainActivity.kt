package com.ducmanh.ultra11x

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.shizuku.ShizukuBridge
import com.ducmanh.ultra11x.ui.AdvancedScreen
import com.ducmanh.ultra11x.ui.BasicScreen
import com.ducmanh.ultra11x.ui.PermissionHubScreen
import com.ducmanh.ultra11x.ui.UpdateDialog
import com.ducmanh.ultra11x.updater.GitHubReleaseInfo
import com.ducmanh.ultra11x.updater.GitHubUpdater
import com.ducmanh.ultra11x.updater.UpdateCheckResult
import kotlinx.coroutines.launch

private val UltraLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0369A1),
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF0F172A),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

class MainActivity : ComponentActivity() {

    private val postNotificationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            )
        )
        RearHubRepository.init(applicationContext)
        RearDisplayEngine.init(applicationContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionNavigator.hasPostNotificationPermission(this)
        ) {
            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MaterialTheme(colorScheme = UltraLightColorScheme) {
                var tabIndex by remember { mutableIntStateOf(0) }
                var availableRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
                var updateStatusMessage by remember { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    val res = GitHubUpdater.checkForUpdate()
                    if (res is UpdateCheckResult.UpdateAvailable) {
                        availableRelease = res.release
                    }
                }

                availableRelease?.let { rel ->
                    UpdateDialog(
                        release = rel,
                        onDismiss = { availableRelease = null }
                    )
                }

                Scaffold(
                    containerColor = Color(0xFFF8FAFC),
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "11ultra-X",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.White,
                                titleContentColor = Color(0xFF0F172A)
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar(containerColor = Color.White) {
                            NavigationBarItem(
                                selected = tabIndex == 0,
                                onClick = { tabIndex = 0 },
                                icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                                label = { Text("Cơ bản") }
                            )
                            NavigationBarItem(
                                selected = tabIndex == 1,
                                onClick = { tabIndex = 1 },
                                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                                label = { Text("Nâng cao") }
                            )
                            NavigationBarItem(
                                selected = tabIndex == 2,
                                onClick = { tabIndex = 2 },
                                icon = { Icon(Icons.Default.Security, contentDescription = null) },
                                label = { Text("Cấp quyền") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (tabIndex) {
                            0 -> BasicScreen(
                                onWakeRearNow = {
                                    RearDisplayEngine.wakeRearScreenAsync("Bật thủ công")
                                },
                                onSelectTimeout = { sec ->
                                    RearDisplayEngine.applyTimeoutSeconds(sec)
                                },
                                onRefresh = {
                                    RearDisplayEngine.refreshStatus(probeRoot = true)
                                }
                            )
                            1 -> AdvancedScreen(
                                onRefresh = {
                                    RearDisplayEngine.refreshStatus(probeRoot = true)
                                },
                                onTestAppIcon = {
                                    RearDisplayEngine.testAppIconPreview()
                                },
                                onActivateBankMode = {
                                    RearDisplayEngine.activateBankModeAsync {
                                        PermissionNavigator.openDeveloperOptions(this@MainActivity)
                                    }
                                },
                                onEnableDebugBack = {
                                    RearDisplayEngine.enableDebuggingAsync(
                                        onSuccessOpenShizuku = {
                                            ShizukuBridge.openOrInstallShizuku(this@MainActivity)
                                        },
                                        onFallbackOpenDevOptions = {
                                            PermissionNavigator.openDeveloperOptions(this@MainActivity)
                                        }
                                    )
                                },
                                onGrantOneTapPermission = {
                                    RearDisplayEngine.grantOneTapPermissionAsync()
                                },
                                onScanSubscreenKeys = {
                                    RearDisplayEngine.scanSubscreenSettingsAsync()
                                }
                            )
                            else -> PermissionHubScreen(
                                onManualCheckUpdate = {
                                    updateStatusMessage = "Đang kiểm tra GitHub Releases..."
                                    scope.launch {
                                        when (val res = GitHubUpdater.checkForUpdate()) {
                                            is UpdateCheckResult.UpdateAvailable -> {
                                                updateStatusMessage = "Có bản mới: ${res.release.tagName}"
                                                availableRelease = res.release
                                            }
                                            UpdateCheckResult.UpToDate -> {
                                                updateStatusMessage = "Bạn đang dùng bản mới nhất (${BuildConfig.VERSION_NAME})."
                                            }
                                            UpdateCheckResult.NoReleaseYet -> {
                                                updateStatusMessage = "Repo chưa có Release nào trên GitHub."
                                            }
                                            is UpdateCheckResult.Error -> {
                                                updateStatusMessage = "Lỗi kiểm tra: ${res.message}"
                                            }
                                        }
                                    }
                                },
                                updateStatusMessage = updateStatusMessage
                            )
                        }
                    }
                }
            }
        }
    }
}
