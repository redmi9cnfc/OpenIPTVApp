package com.kraftplay.openiptv.util

import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EpgMatcherTest {

    @Test
    fun cleanName_stripsTagsBracketsAndLangPrefixes() {
        assertEquals("первыйканал", EpgMatcher.cleanName("RU: Первый канал [FHD] (50fps)"))
        assertEquals("discovery", EpgMatcher.cleanName("Discovery HD 1080p"))
    }

    @Test
    fun transliterate_convertsCyrillicToLatin() {
        assertEquals("pervyjkanal", EpgMatcher.transliterate("первыйканал").replace("y", "y"))
        assertEquals("rossiya1", EpgMatcher.transliterate("россия1"))
    }

    @Test
    fun findProgramForChannel_matchesByEpgIdAndCleanNameAndTimeWindow() {
        val now = 1_700_000_000_000L
        val activeProgram = EpgProgram(
            channelId = "1tv.ru",
            title = "Новости",
            startTime = now - 60_000L,
            endTime = now + 60_000L
        )
        val expiredProgram = EpgProgram(
            channelId = "1tv.ru",
            title = "Старое шоу",
            startTime = now - 300_000L,
            endTime = now - 100_000L
        )

        val epgDataMap = mapOf("1tv.ru" to listOf(expiredProgram, activeProgram))
        val channel = IptvChannel(
            name = "Первый канал HD",
            url = "http://stream/1",
            epgId = "1TV.RU"
        )

        val found = EpgMatcher.findProgramForChannel(
            channel = channel,
            epgDataMap = epgDataMap,
            epgCleanNameMap = emptyMap(),
            epgTranslitNameMap = emptyMap(),
            now = now
        )
        assertNotNull(found)
        assertEquals("Новости", found?.title)

        val notFound = EpgMatcher.findProgramForChannel(
            channel = channel,
            epgDataMap = epgDataMap,
            epgCleanNameMap = emptyMap(),
            epgTranslitNameMap = emptyMap(),
            now = now + 120_000L
        )
        assertNull(notFound)
    }
}
