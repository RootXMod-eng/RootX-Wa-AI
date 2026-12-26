package com.example.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Real Android Quick Settings Tile allowing users to toggle ROOTX WA AI auto-reply
 * directly from the notification shade without opening the app.
 */
class RootxQuickTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        tileScope.launch {
            val settings = SettingsRepository(applicationContext).settingsFlow.first()
            applyTileState(settings.masterEnabled, settings.botName)
        }
    }

    override fun onClick() {
        super.onClick()
        tileScope.launch {
            val repo = SettingsRepository(applicationContext)
            val current = repo.settingsFlow.first()
            val nextEnabled = !current.masterEnabled
            repo.setMasterEnabled(nextEnabled)

            if (nextEnabled) {
                if (current.keepAliveEnabled) {
                    KeepAliveForegroundService.start(applicationContext)
                }
                SystemStatusHelper.requestListenerRebind(applicationContext)
                ServiceRuntimeState.setLastEvent("Turned ON via Quick Tile")
            } else {
                KeepAliveForegroundService.stop(applicationContext)
                ServiceRuntimeState.setLastEvent("Paused via Quick Tile")
            }
            applyTileState(nextEnabled, current.botName)
        }
    }

    private fun applyTileState(enabled: Boolean, botName: String) {
        val tile = qsTile ?: return
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = botName.ifBlank { "ROOTX WA AI" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (enabled) "WA & WA Biz LIVE" else "Paused"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }
}
