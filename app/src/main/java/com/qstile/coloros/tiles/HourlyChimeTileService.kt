package com.qstile.coloros.tiles

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.qstile.coloros.R
import com.qstile.coloros.chime.HourlyChimeManager
import com.qstile.coloros.core.TileHaptics

/**
 * Event-driven Hourly Chime Quick Settings tile with zero idle battery drain.
 * Registered without ACTIVE_TILE metadata so ColorOS binds it immediately when the shade opens.
 */
class HourlyChimeTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        syncAndRefresh()
    }

    override fun onStartListening() {
        super.onStartListening()
        syncAndRefresh()
    }

    override fun onClick() {
        super.onClick()
        val nextEnabled = !HourlyChimeManager.isEnabled(this)
        if (nextEnabled) {
            TileHaptics.playToggleOn(this)
        } else {
            TileHaptics.playToggleOff(this)
        }
        HourlyChimeManager.setEnabled(this, nextEnabled)
        updateTileUi(nextEnabled)
    }

    private fun syncAndRefresh() {
        val enabled = HourlyChimeManager.isEnabled(this)
        if (enabled) {
            // Only re-arm if missing/expired so opening the shade never cancels a valid pending alarm.
            HourlyChimeManager.ensureScheduled(this)
        }
        updateTileUi(enabled)
    }

    private fun updateTileUi(enabled: Boolean) {
        val tile = qsTile ?: return
        val label = getString(R.string.tile_hourly_chime_label)
        val subtitle = if (enabled) {
            getString(R.string.chime_subtitle_on, HourlyChimeManager.getNextHourLabel())
        } else {
            getString(R.string.chime_subtitle_off)
        }

        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_chime)
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.contentDescription = "$label, $subtitle"
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
