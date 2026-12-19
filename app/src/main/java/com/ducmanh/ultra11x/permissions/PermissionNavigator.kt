package com.ducmanh.ultra11x.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.ducmanh.ultra11x.data.DevDebugStatus

object PermissionNavigator {

    const val XIAOMI_SUBSCREEN_PACKAGE = "com.xiaomi.misubscreenui"

    fun hasPostNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun hasNotificationAccess(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.split(':').any { it.startsWith("${context.packageName}/") }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isMiSubscreenInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(XIAOMI_SUBSCREEN_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppDetails(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchSafely(context, intent)
    }

    fun openShizukuAppDetails(context: Context): Boolean {
        val pkg = listOf("moe.shizuku.privileged.api", "moe.shizuku.manager").firstOrNull { p ->
            try {
                context.packageManager.getPackageInfo(p, 0)
                true
            } catch (_: Exception) {
                false
            }
        } ?: return false
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:$pkg".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(context, intent)
    }

    fun requestPinBankWidget(context: Context): Boolean =
        requestPinWidget(context, com.ducmanh.ultra11x.service.BankModeWidgetProvider::class.java)

    fun requestPinWakeRearWidget(context: Context): Boolean =
        requestPinWidget(context, com.ducmanh.ultra11x.service.WakeRearWidgetProvider::class.java)

    private fun requestPinWidget(context: Context, providerClass: Class<*>): Boolean {
        return try {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, providerClass)
            manager.requestPinAppWidget(provider, null, null)
        } catch (_: Exception) {
            false
        }
    }

    fun openUnknownAppSources(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri()
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    fun openNotificationAccess(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    fun openUsageAccess(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    fun openOverlayPermission(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri()
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimization(context: Context) {
        val directPrompt = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, directPrompt)) {
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (!launchSafely(context, listIntent)) {
                openAppDetails(context)
            }
        }
    }

    fun openXiaomiAutostart(context: Context) {
        val intent = Intent().apply {
            component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    fun openXiaomiOtherPermissions(context: Context) {
        val intent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            setClassName(
                "com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity"
            )
            putExtra("extra_pkgname", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    fun openMiSubscreenSettings(context: Context): Boolean {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(XIAOMI_SUBSCREEN_PACKAGE)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (launchIntent != null && launchSafely(context, launchIntent)) {
            return true
        }
        val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:$XIAOMI_SUBSCREEN_PACKAGE".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(context, detailsIntent)
    }

    fun readDevDebugStatus(context: Context): DevDebugStatus {
        val cr = context.contentResolver
        val devOn = try {
            Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        val usbOn = try {
            Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }
        val wifiOn = try {
            Settings.Global.getInt(cr, "adb_wifi_enabled", 0) == 1
        } catch (_: Exception) {
            false
        }
        return DevDebugStatus(
            devOptionsOn = devOn,
            usbDebugOn = usbOn,
            wifiDebugOn = wifiOn
        )
    }

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isWifiConnected(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (_: Exception) {
            false
        }
    }

    data class DirectWriteResult(
        val wrote: Boolean,
        val error: String? = null
    )

    fun setUsbDebuggingDirectResult(context: Context, enable: Boolean): DirectWriteResult {
        if (!hasWriteSecureSettings(context)) {
            return DirectWriteResult(false, "MISSING_WRITE_SECURE_SETTINGS")
        }
        return try {
            val wrote = Settings.Global.putInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                if (enable) 1 else 0
            )
            DirectWriteResult(wrote, if (wrote) null else "Hệ thống từ chối ghi adb_enabled")
        } catch (e: Exception) {
            DirectWriteResult(false, e.message ?: e.javaClass.simpleName)
        }
    }

    fun setWifiDebuggingDirectResult(context: Context, enable: Boolean): DirectWriteResult {
        if (!hasWriteSecureSettings(context)) {
            return DirectWriteResult(false, "MISSING_WRITE_SECURE_SETTINGS")
        }
        return try {
            val wrote = Settings.Global.putInt(
                context.contentResolver,
                "adb_wifi_enabled",
                if (enable) 1 else 0
            )
            DirectWriteResult(wrote, if (wrote) null else "Hệ thống từ chối ghi adb_wifi_enabled")
        } catch (e: Exception) {
            DirectWriteResult(false, e.message ?: e.javaClass.simpleName)
        }
    }

    fun setUsbDebuggingDirect(context: Context, enable: Boolean): Boolean {
        return setUsbDebuggingDirectResult(context, enable).wrote
    }

    fun setWifiDebuggingDirect(context: Context, enable: Boolean): Boolean {
        return setWifiDebuggingDirectResult(context, enable).wrote
    }

    fun setUsbWifiDebuggingDirect(context: Context, enable: Boolean): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        return try {
            val cr = context.contentResolver
            val v = if (enable) 1 else 0
            if (enable) {
                Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, v)
                Settings.Global.putInt(cr, "adb_wifi_enabled", v)
            } else {
                Settings.Global.putInt(cr, "adb_wifi_enabled", v)
                Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, v)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDeveloperOptions(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            launchSafely(
                context,
                Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }
    }

    fun openWifiSettings(context: Context) {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launchSafely(context, intent)) {
            launchSafely(
                context,
                Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
