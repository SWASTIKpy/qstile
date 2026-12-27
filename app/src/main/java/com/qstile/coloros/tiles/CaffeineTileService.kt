package com.qstile.coloros.tiles

import android.app.ForegroundServiceStartNotAllowedException
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.qstile.coloros.R
import com.qstile.coloros.core.TileHaptics
import com.qstile.coloros.service.CaffeineWakeService

/**
 * Simple, rock-solid binary On/Off Caffeine Quick Settings tile with tactile haptic feedback.
 * Syncs directly from [CaffeineWakeService.isActive] with immediate shade binding (no ACTIVE_TILE).
 */
class CaffeineTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        updateTileUi(CaffeineWakeService.isActive)
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileUi(CaffeineWakeService.isActive)
    }

    override fun onClick() {
        super.onClick()
        val nextState = !CaffeineWakeService.isActive
        if (nextState) {
            TileHaptics.playToggleOn(this)
        } else {
            TileHaptics.playToggleOff(this)
        }
        updateTileUi(nextState)

        val serviceIntent = Intent(this, CaffeineWakeService::class.java)
        if (nextState) {
            serviceIntent.action = CaffeineWakeService.ACTION_START
            try {
                ContextCompat.startForegroundService(this, serviceIntent)
            } catch (e: RuntimeException) {
                val fgsDenied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    e is ForegroundServiceStartNotAllowedException
                if (fgsDenied || e is IllegalStateException || e is SecurityException) {
                    updateTileUi(false)
                } else {
                    throw e
                }
            }
        } else {
            stopService(serviceIntent)
        }
    }

    private fun updateTileUi(active: Boolean) {
        val tile = qsTile ?: return
        val label = getString(R.string.tile_caffeine_label)
        val subtitle = getString(if (active) R.string.caffeine_on else R.string.caffeine_off)
        val iconRes = if (active) R.drawable.ic_caffeine_active else R.drawable.ic_caffeine

        tile.icon = Icon.createWithResource(this, iconRes)
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.contentDescription = "$label, $subtitle"
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
