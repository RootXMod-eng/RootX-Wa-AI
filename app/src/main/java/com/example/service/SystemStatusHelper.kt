package com.example.service

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.WhatsAppType

data class DeviceDiagnostics(
    val notificationAccessEnabled: Boolean = false,
    val listenerConnected: Boolean = false,
    val keepAliveRunning: Boolean = false,
    val whatsappInstalled: Boolean = false,
    val whatsappBusinessInstalled: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val ignoringBatteryOptimizations: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val contactsPermissionGranted: Boolean = false,
    val oemManufacturer: String = Build.MANUFACTURER.orEmpty(),
    val oemProtectionTip: String = ""
)

object SystemStatusHelper {

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val componentName = ComponentName(context, WhatsAppNotificationListenerService::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.split(":").any { entry ->
            ComponentName.unflattenFromString(entry) == componentName
        }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun isPostNotificationsGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun oemProtectionTip(): String {
        val m = Build.MANUFACTURER.orEmpty().lowercase()
        return when {
            "xiaomi" in m || "redmi" in m || "poco" in m ->
                "MIUI/HyperOS: App Info → Autostart ON karein, Battery Saver = 'No restrictions', aur Recents mein app ko Lock icon se lock karein."
            "realme" in m || "oppo" in m || "oneplus" in m ->
                "ColorOS/OxygenOS: App Info → Battery usage → 'Allow background activity' ON karein aur Recents se Lock karein."
            "vivo" in m || "iqoo" in m ->
                "FuntouchOS: App Info → Battery → 'High background power usage' allow karein aur Autostart ON karein."
            "samsung" in m ->
                "One UI: App Info → Battery → 'Unrestricted' chunein aur 'Sleeping apps' list se ROOTX WA AI hatayein."
            else ->
                "App Info → Battery → 'Unrestricted' set karein aur phone lock ke baad bhi active rakhne ke liye Shield ON rakhein."
        }
    }

    fun collectDiagnostics(
        context: Context,
        listenerConnected: Boolean,
        keepAliveRunning: Boolean = ServiceRuntimeState.isKeepAliveRunning.value
    ): DeviceDiagnostics = DeviceDiagnostics(
        notificationAccessEnabled = isNotificationListenerEnabled(context),
        listenerConnected = listenerConnected,
        keepAliveRunning = keepAliveRunning,
        whatsappInstalled = isPackageInstalled(context, WhatsAppType.WHATSAPP.packageName),
        whatsappBusinessInstalled = isPackageInstalled(context, WhatsAppType.WHATSAPP_BUSINESS.packageName),
        postNotificationsGranted = isPostNotificationsGranted(context),
        ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
        accessibilityEnabled = RootxAccessibilityService.isEnabled(context),
        contactsPermissionGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED,
        oemManufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
        oemProtectionTip = oemProtectionTip()
    )

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestListenerRebind(context: Context) {
        if (!isNotificationListenerEnabled(context)) return
        runCatching {
            val component = ComponentName(context, WhatsAppNotificationListenerService::class.java)
            android.service.notification.NotificationListenerService.requestRebind(component)
        }
    }

    fun openAppInPlayOrLaunch(context: Context, packageName: String) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launchIntent) }
        }
    }
}
