package com.kraftplay.openiptv.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatchupUrlBuilderTest {

    @Test
    fun build_expandsTemplatePlaceholders() {
        val now = System.currentTimeMillis()
        val start = now - 3_600_000L
        val end = now - 1_800_000L

        val url = CatchupUrlBuilder.build(
            liveUrl = "http://cdn.example/live/stream.m3u8",
            sourceTemplate = "http://cdn.example/archive/stream.m3u8?utc=\${start}&lutc=\${end}&dur=\${duration}",
            mode = "default",
            startTimeMs = start,
            endTimeMs = end
        )

        val expectedStart = start / 1000L
        val expectedEnd = end / 1000L
        val expectedDuration = (end - start) / 1000L
        assertEquals(
            "http://cdn.example/archive/stream.m3u8?utc=$expectedStart&lutc=$expectedEnd&dur=$expectedDuration",
            url
        )
    }

    @Test
    fun build_returnsNullForInvalidOrFutureRange() {
        val now = System.currentTimeMillis()
        assertNull(CatchupUrlBuilder.build("", null, "Auto", now - 10_000L, now - 5_000L))
        assertNull(CatchupUrlBuilder.build("http://cdn.example/live", null, "Auto", now - 5_000L, now - 10_000L))
        assertNull(CatchupUrlBuilder.build("http://cdn.example/live", null, "Auto", now + 60_000L, now + 120_000L))
    }
}
