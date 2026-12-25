package com.github.damontecres.wholphin.homeflix

import org.jellyfin.sdk.model.api.LyricLine
import org.jellyfin.sdk.model.api.LyricLineCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KaraokeTimingTest {
    private fun ms(value: Long) = value * 10_000L

    private fun KaraokeTiming?.at(positionMs: Long) = this!!.charactersSungAt(positionMs)

    @Test
    fun `Unsynced line has no timing`() {
        assertNull(KaraokeTiming.of(LyricLine(text = "hello"), nextStartMs = null))
    }

    @Test
    fun `Line without cues fills until the next line`() {
        val timing = KaraokeTiming.of(LyricLine(text = "0123456789", start = ms(1_000)), nextStartMs = 1_500)
        assertEquals(0f, timing.at(0), 0f)
        assertEquals(0f, timing.at(1_000), 0f)
        assertEquals(5f, timing.at(1_250), .01f)
        assertEquals(10f, timing.at(1_500), 0f)
        assertEquals(10f, timing.at(9_000), 0f)
    }

    @Test
    fun `Line before a long break is not stretched`() {
        val timing = KaraokeTiming.of(LyricLine(text = "0123456789", start = 0), nextStartMs = 60_000)
        assertEquals(10f, timing.at(1_100), .01f)
    }

    @Test
    fun `Last line fills`() {
        val timing = KaraokeTiming.of(LyricLine(text = "0123456789", start = 0), nextStartMs = null)
        assertEquals(10f, timing.at(5_000), 0f)
    }

    @Test
    fun `Lines starting at the same time do not fail`() {
        val timing = KaraokeTiming.of(LyricLine(text = "abc", start = ms(100)), nextStartMs = 100)
        assertEquals(0f, timing.at(99), 0f)
        assertEquals(3f, timing.at(101), 0f)
    }

    @Test
    fun `Word timings are followed and pauses hold`() {
        val timing =
            KaraokeTiming.of(
                LyricLine(
                    text = "ab cd",
                    start = 0,
                    cues =
                        listOf(
                            LyricLineCue(position = 0, endPosition = 2, start = 0, end = ms(200)),
                            LyricLineCue(position = 3, endPosition = 5, start = ms(1_000)),
                        ),
                ),
                nextStartMs = 1_400,
            )
        assertEquals(1f, timing.at(100), .01f)
        assertEquals(2f, timing.at(200), .01f)
        assertEquals(4f, timing.at(1_050), 1f)
        assertEquals(5f, timing.at(1_400), 0f)
    }
}
