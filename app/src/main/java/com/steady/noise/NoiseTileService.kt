package com.steady.noise

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Quick Settings tile: starts the noise with the app's saved settings, or stops it. */
class NoiseTileService : TileService() {
    private var watcher: Job? = null

    override fun onStartListening() {
        watcher?.cancel()
        watcher = CoroutineScope(Dispatchers.Main).launch {
            PlaybackState.snapshot.collect { state ->
                qsTile?.apply {
                    this.state = if (state.playing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                    label = getString(R.string.app_name)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        subtitle = if (state.playing) state.detail.ifEmpty { state.noiseType.label() } else "Off"
                    }
                    updateTile()
                }
            }
        }
    }

    override fun onStopListening() {
        watcher?.cancel()
    }

    override fun onClick() {
        val intent = Intent(this, NoiseService::class.java)
        if (PlaybackState.snapshot.value.playing) {
            startService(intent.setAction(NoiseService.ACTION_STOP))
            return
        }
        try {
            startForegroundService(intent.setAction(NoiseService.ACTION_START_SAVED))
        } catch (_: IllegalStateException) {
            openApp() // Android refused a background start, so let the user press Play.
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(open)
        }
    }
}
