package com.steady.noise

import kotlinx.coroutines.flow.MutableStateFlow

data class PlaybackSnapshot(
    val playing: Boolean = false,
    val noiseType: NoiseType = NoiseType.WHITE,
    val endElapsedRealtime: Long = 0L,
    val detail: String = "",
)

object PlaybackState {
    val snapshot = MutableStateFlow(PlaybackSnapshot())

    /** Read by the audio thread for every buffer, so changes are heard while playing. */
    @Volatile
    var tone = UserPrefs.DEFAULT_TONE

    @Volatile
    var fadeSeconds = UserPrefs.DEFAULT_FADE_SECONDS
}
