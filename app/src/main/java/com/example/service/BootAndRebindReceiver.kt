package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts the Keep-Alive Shield and requests NotificationListener rebind
 * after device boot or app update.
 */
class BootAndRebindReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settingsFlow.first()
                if (settings.autoStartOnBoot && settings.masterEnabled) {
                    if (SystemStatusHelper.isNotificationListenerEnabled(appContext)) {
                        SystemStatusHelper.requestListenerRebind(appContext)
                    }
                    if (settings.keepAliveEnabled) {
                        KeepAliveForegroundService.start(appContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Non-exported internal receiver triggered when the app is swiped away from recents
 * to keep auto-reply active without dropping into disconnected state.
 */
class KeepAliveRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_RESTART_KEEP_ALIVE) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settingsFlow.first()
                if (settings.masterEnabled) {
                    if (SystemStatusHelper.isNotificationListenerEnabled(appContext)) {
                        SystemStatusHelper.requestListenerRebind(appContext)
                    }
                    if (settings.keepAliveEnabled) {
                        KeepAliveForegroundService.start(appContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
