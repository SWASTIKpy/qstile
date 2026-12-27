package com.qstile.coloros.tiles

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.qstile.coloros.R
import com.qstile.coloros.core.TileHaptics
import com.qstile.coloros.core.TileIntents

/**
 * Shortcut tile that opens the system Dolby Atmos / OReality Audio equalizer panel.
 * Falls back safely to Sound Settings if no audio effect control panel is present.
 */
class SoundEqTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        refreshTile()
        TileHaptics.playActionTap(this)
        TileIntents.launchFromTile(
            service = this,
            requestCode = REQ_SOUND_EQ,
            candidates = TileIntents.soundEqCandidates(this)
        )
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val label = getString(R.string.tile_sound_eq_label)
        val subtitle = getString(R.string.tile_sound_eq_subtitle)

        tile.icon = Icon.createWithResource(this, R.drawable.ic_sound_eq)
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.contentDescription = "$label, $subtitle"
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    private companion object {
        const val REQ_SOUND_EQ = 204
    }
}
