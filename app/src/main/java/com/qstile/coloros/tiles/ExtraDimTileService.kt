package com.qstile.coloros.tiles

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.qstile.coloros.R
import com.qstile.coloros.core.TileHaptics
import com.qstile.coloros.core.TileIntents

/**
 * Shortcut tile that launches ColorOS's hidden AOSP Extra Dim (Reduce Bright Colors) page.
 * Falls back safely to Accessibility Settings if an OEM build modifies the intent action.
 */
class ExtraDimTileService : TileService() {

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
            requestCode = REQ_EXTRA_DIM,
            primary = TileIntents.extraDimIntent(),
            fallback = TileIntents.accessibilityFallbackIntent()
        )
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val label = getString(R.string.tile_extra_dim_label)
        val subtitle = getString(R.string.tile_extra_dim_subtitle)

        tile.icon = Icon.createWithResource(this, R.drawable.ic_extra_dim)
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.contentDescription = "$label, $subtitle"
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    private companion object {
        const val REQ_EXTRA_DIM = 202
    }
}
