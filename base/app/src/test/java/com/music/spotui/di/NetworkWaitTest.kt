package com.music.spotui.di

import com.music.spotui.di.StreamErrors.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NetworkWaitTest {
    private var now = 0L
    private val wait = NetworkWait { now }

    @Test fun `offline, the song is waited for and not skipped`() {
        assertEquals(NetworkWait.OFFLINE_LOOK_MS, wait.next(false, Step.SKIP, 0))
        now = NetworkWait.OFFLINE_MAX_MS - 1
        assertNotNull(wait.next(false, Step.STOP, 0))
    }

    @Test fun `offline for too long, it gives up`() {
        wait.next(false, Step.STOP, 0)
        now = NetworkWait.OFFLINE_MAX_MS
        assertNull(wait.next(false, Step.STOP, 0))
    }

    @Test fun `offline with a downloaded song ahead, the wait is short`() {
        assertNotNull(wait.next(false, Step.STOP, 0, fileAhead = true))
        now = NetworkWait.OFFLINE_FILE_AHEAD_MS
        assertNull(wait.next(false, Step.STOP, 0, fileAhead = true))
    }

    @Test fun `online, a song that never started is skipped as before`() {
        assertNull(wait.next(true, Step.SKIP, 0))
    }

    @Test fun `a song cut in its middle is tried twice more, then skipped`() {
        assertNotNull(wait.next(true, Step.SKIP, 60_000))
        assertNotNull(wait.next(true, Step.SKIP, 60_000))
        assertNull(wait.next(true, Step.SKIP, 60_000))
    }

    @Test fun `online, the stop is put off a bounded number of times`() {
        val delays = generateSequence { wait.next(true, Step.STOP, 0) }.toList()
        assertEquals(NetworkWait.DELAYS_MS.toList(), delays)
    }

    @Test fun `a song that plays gives the tries back`() {
        while (wait.next(true, Step.STOP, 0) != null) Unit
        wait.reset()
        assertEquals(NetworkWait.DELAYS_MS.first(), wait.next(true, Step.STOP, 0))
    }
}
