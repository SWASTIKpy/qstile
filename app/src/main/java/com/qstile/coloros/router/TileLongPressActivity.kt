package com.qstile.coloros.router

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.content.IntentCompat
import com.qstile.coloros.core.TileIntents
import com.qstile.coloros.tiles.AlertSliderTileService
import com.qstile.coloros.tiles.CaffeineTileService
import com.qstile.coloros.tiles.ExtraDimTileService
import com.qstile.coloros.tiles.HourlyChimeTileService
import com.qstile.coloros.tiles.SoundEqTileService
import com.qstile.coloros.ui.MainActivity

/**
 * Zero-UI translucent, no-history router intercepting Quick Settings tile long-presses
 * (android.service.quicksettings.action.QS_TILE_PREFERENCES).
 */
class TileLongPressActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        disableTransitions(isClosing = false)
        super.onCreate(savedInstanceState)

        val componentName = IntentCompat.getParcelableExtra(
            intent,
            Intent.EXTRA_COMPONENT_NAME,
            ComponentName::class.java
        )

        routeByComponent(componentName?.className)

        finish()
        disableTransitions(isClosing = true)
    }

    private fun routeByComponent(className: String?) {
        when (className) {
            AlertSliderTileService::class.java.name,
            SoundEqTileService::class.java.name -> {
                TileIntents.launchSafely(this, TileIntents.soundSettingsIntent())
            }

            ExtraDimTileService::class.java.name,
            CaffeineTileService::class.java.name -> {
                TileIntents.launchSafely(this, TileIntents.displaySettingsIntent())
            }

            HourlyChimeTileService::class.java.name -> {
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OPEN_SCREEN, MainActivity.SCREEN_QS_TILES)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                }
                startActivity(intent)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun disableTransitions(isClosing: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (isClosing) OVERRIDE_TRANSITION_CLOSE else OVERRIDE_TRANSITION_OPEN
            overrideActivityTransition(type, 0, 0)
        } else {
            overridePendingTransition(0, 0)
        }
    }
}
