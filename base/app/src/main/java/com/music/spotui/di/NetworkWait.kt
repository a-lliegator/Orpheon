package com.music.spotui.di

/**
 * Whether a streamed song that failed is waited for, rather than skipped or left stopped: a car
 * going through a dead zone failed three songs in seconds, and the queue then stayed stopped for
 * good, the network back or not. Kept pure so it is tested off-device ([LocalPlayer] does the waiting).
 *
 * Every wait is counted until a song plays steadily ([steady]) or another one starts ([reset]), so
 * a song that never plays ends as it did before: nothing here retries for ever.
 */
class NetworkWait(private val clock: () -> Long) {
    private var offlineSince = NONE
    private var tries = 0
    private var midSong = 0

    /**
     * How long to wait before the song is tried again (ms), or null: [step] applies as it is.
     * [online]: the phone has a network; [positionMs]: where in the song it failed. [fileAhead]: a song
     * further on plays from its file, so a long wait for the network is not worth its silence.
     */
    fun next(online: Boolean, step: StreamErrors.Step, positionMs: Long, fileAhead: Boolean = false): Long? {
        if (!online) {
            val now = clock()
            if (offlineSince == NONE) offlineSince = now
            return if (now - offlineSince < if (fileAhead) OFFLINE_FILE_AHEAD_MS else OFFLINE_MAX_MS) OFFLINE_LOOK_MS else null
        }
        offlineSince = NONE
        return when {
            // It was playing: its audio exists, the network is what gave up.
            step == StreamErrors.Step.SKIP && positionMs >= MID_SONG_MS && midSong < MID_SONG_TRIES -> DELAYS_MS[midSong++]
            step == StreamErrors.Step.STOP && tries < DELAYS_MS.size -> DELAYS_MS[tries++]
            else -> null
        }
    }

    /** Another song starts, or one played long enough to say the network is back. */
    fun reset() { offlineSince = NONE; tries = 0; midSong = 0 }

    companion object {
        private const val NONE = -1L
        /** While offline, the network is looked at this often, for [OFFLINE_MAX_MS] at most. */
        const val OFFLINE_LOOK_MS = 3_000L
        const val OFFLINE_MAX_MS = 15 * 60_000L
        /** Long enough for a tunnel, when a downloaded song can play next. */
        const val OFFLINE_FILE_AHEAD_MS = 30_000L
        /** A failure from here on is in the middle of a song that played. */
        const val MID_SONG_MS = 5_000L
        const val MID_SONG_TRIES = 2
        /** A song that plays this long did start again (a few buffered seconds do not say so). */
        const val STEADY_MS = 15_000L
        /** Online, but nothing loads: about six minutes in all. */
        val DELAYS_MS = longArrayOf(10_000, 20_000, 40_000, 60_000, 60_000, 60_000, 60_000, 60_000)
    }
}
