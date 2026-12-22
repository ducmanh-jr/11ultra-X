package com.ducmanh.ultra11x

import android.Manifest
import android.app.ActivityOptions
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.RearDisplayEngine
import com.ducmanh.ultra11x.permissions.PermissionNavigator
import com.ducmanh.ultra11x.ui.FeaturesScreen
import com.ducmanh.ultra11x.ui.GifHubScreen
import com.ducmanh.ultra11x.ui.PermissionHubScreen
import com.ducmanh.ultra11x.ui.ShizukuScreen
import com.ducmanh.ultra11x.ui.UpdateDialog
import com.ducmanh.ultra11x.ui.components.HyperOsActionBanner
import com.ducmanh.ultra11x.ui.components.HyperOsColors
import com.ducmanh.ultra11x.updater.GitHubReleaseInfo
import com.ducmanh.ultra11x.updater.GitHubUpdater
import com.ducmanh.ultra11x.updater.UpdateCheckResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HyperOsColorScheme = lightColorScheme(
    primary = HyperOsColors.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF4FF),
    onPrimaryContainer = HyperOsColors.Accent,
    secondary = HyperOsColors.Accent,
    onSecondary = Color.White,
    background = HyperOsColors.Background,
    onBackground = HyperOsColors.TextPrimary,
    surface = HyperOsColors.Background,
    onSurface = HyperOsColors.TextPrimary,
    surfaceVariant = HyperOsColors.SoftFill,
    onSurfaceVariant = HyperOsColors.TextSecondary,
    outline = HyperOsColors.Divider
)

class MainActivity : ComponentActivity() {

    private val postNotificationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Guard: MainActivity must never occupy Display #2 (rear subscreen)
        val launchedDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (launchedDisplayId != Display.DEFAULT_DISPLAY) {
            try {
                val opts = ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY)
                val relaunch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                startActivity(relaunch, opts.toBundle())
            } catch (_: Exception) {
            }
            finish()
            return
        }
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
            MaterialTheme(colorScheme = HyperOsColorScheme) {
                var tabIndex by remember { mutableIntStateOf(0) }
                var availableRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
                var updateStatusMessage by remember { mutableStateOf<String?>(null) }
                val actionNotice by RearHubRepository.actionNotice.collectAsState()
                val scope = rememberCoroutineScope()

                LaunchedEffect(actionNotice?.id) {
                    val current = actionNotice ?: return@LaunchedEffect
                    delay(if (current.isError) 9_000L else 3_200L)
                    if (RearHubRepository.actionNotice.value?.id == current.id) {
                        RearHubRepository.clearNotice()
                    }
                }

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
                    containerColor = HyperOsColors.Background,
                    bottomBar = {
                        HyperOsBottomBar(
                            selectedIndex = tabIndex,
                            onSelect = { tabIndex = it }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (tabIndex) {
                            0 -> FeaturesScreen(
                                onWakeRearNow = {
                                    RearDisplayEngine.restoreStockSubscreenAsync()
                                },
                                onSelectTimeout = { sec ->
                                    RearDisplayEngine.applyTimeoutSeconds(sec)
                                },
                                onRefresh = {
                                    RearDisplayEngine.refreshStatus(probeRoot = true)
                                },
                                onTestAppIcon = {
                                    RearDisplayEngine.testAppIconPreview()
                                },
                                onScanSubscreenKeys = {
                                    RearDisplayEngine.scanSubscreenSettingsAsync()
                                },
                                onOpenShizukuTab = { tabIndex = 2 },
                                onOpenPermissionsTab = { tabIndex = 3 }
                            )
                            1 -> GifHubScreen(
                                onRefresh = {
                                    RearDisplayEngine.refreshStatus(probeRoot = true)
                                }
                            )
                            2 -> ShizukuScreen(
                                onRefresh = {
                                    RearDisplayEngine.refreshStatus(probeRoot = true)
                                },
                                onGrantOneTapPermission = {
                                    RearDisplayEngine.grantOneTapPermissionAsync()
                                },
                                onActivateBankMode = {
                                    // Never force-jump to Settings on toggle
                                    RearDisplayEngine.activateBankModeAsync {}
                                },
                                onEnableDebugBack = {
                                    // Toggle silently in-place without jumping away
                                    RearDisplayEngine.enableDebuggingAsync()
                                }
                            )
                            else -> PermissionHubScreen(
                                onManualCheckUpdate = {
                                    updateStatusMessage = "Đang kiểm tra..."
                                    scope.launch {
                                        when (val res = GitHubUpdater.checkForUpdate()) {
                                            is UpdateCheckResult.UpdateAvailable -> {
                                                updateStatusMessage = "Có bản mới: ${res.release.tagName}"
                                                availableRelease = res.release
                                            }
                                            UpdateCheckResult.UpToDate -> {
                                                updateStatusMessage = "Đang ở bản mới nhất (${BuildConfig.VERSION_NAME})"
                                            }
                                            UpdateCheckResult.NoReleaseYet -> {
                                                updateStatusMessage = "Chưa có bản phát hành"
                                            }
                                            is UpdateCheckResult.Error -> {
                                                updateStatusMessage = "Lỗi kiểm tra: ${res.message}"
                                                RearHubRepository.showNotice(
                                                    message = "Lỗi kiểm tra cập nhật: ${res.message}",
                                                    isError = true,
                                                    copyText = res.message
                                                )
                                            }
                                        }
                                    }
                                },
                                updateStatusMessage = updateStatusMessage
                            )
                        }

                        actionNotice?.let { notice ->
                            HyperOsActionBanner(
                                message = notice.message,
                                isError = notice.isError,
                                copyText = notice.copyText,
                                onCopy = {
                                    val textToCopy = notice.copyText ?: notice.message
                                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ultra11x_notice", textToCopy))
                                    Toast.makeText(this@MainActivity, "Đã sao chép", Toast.LENGTH_SHORT).show()
                                },
                                onDismiss = { RearHubRepository.clearNotice() },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            RearDisplayEngine.onMainUiFinishing()
        }
        super.onDestroy()
    }
}

@Composable
private fun HyperOsBottomBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val items = listOf(
        Triple(0, "Chức năng", Icons.Rounded.WbSunny),
        Triple(1, "Kho GIF", Icons.Rounded.Collections),
        Triple(2, "Shizuku", Icons.Rounded.Link),
        Triple(3, "Cấp quyền", Icons.Rounded.Shield)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = HyperOsColors.Divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (idx, label, icon) ->
                HyperOsBottomBarItem(
                    label = label,
                    icon = icon,
                    selected = selectedIndex == idx,
                    onClick = { onSelect(idx) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HyperOsBottomBarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (selected) HyperOsColors.Accent else HyperOsColors.NavInactive
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = color
        )
    }
}
