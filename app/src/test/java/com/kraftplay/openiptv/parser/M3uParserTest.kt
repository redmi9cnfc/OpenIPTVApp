package com.kraftplay.openiptv.parser

import com.kraftplay.openiptv.model.IptvChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class M3uParserTest {

    @Test
    fun parseWithEpg_extractsHeaderEpgUrlsAndChannelAttributes() {
        val m3u = """
            #EXTM3U url-tvg="https://example.com/epg1.xml.gz,https://example.com/epg2.xml" x-tvg-url="http://epg.local/guide.xml"
            #EXTINF:-1 tvg-id="ch1" tvg-name="Channel One" tvg-logo="https://img.example/1.png" group-title="News, World" catchup="default" catchup-source="http://cdn.example/archive?start=${'$'}{start}" catchup-days="7",Channel One HD
            http://stream.example/ch1.m3u8
            #EXTGRP:Sports
            #EXTINF:0,Match TV
            http://stream.example/match.ts
        """.trimIndent()

        val result = M3uParser.parseWithEpg(ByteArrayInputStream(m3u.toByteArray(Charsets.UTF_8)))

        assertEquals(
            listOf(
                "https://example.com/epg1.xml.gz",
                "https://example.com/epg2.xml",
                "http://epg.local/guide.xml"
            ),
            result.epgUrls
        )
        assertEquals(2, result.channels.size)

        val ch1 = result.channels[0]
        assertEquals("Channel One HD", ch1.name)
        assertEquals("http://stream.example/ch1.m3u8", ch1.url)
        assertEquals("ch1", ch1.epgId)
        assertEquals("Channel One", ch1.tvgName)
        assertEquals("https://img.example/1.png", ch1.logoUrl)
        assertEquals("News, World", ch1.category)
        assertEquals("default", ch1.catchup)
        assertEquals("http://cdn.example/archive?start=\${start}", ch1.catchupSource)
        assertEquals(7, ch1.catchupDays)

        val ch2 = result.channels[1]
        assertEquals("Match TV", ch2.name)
        assertEquals("Sports", ch2.category)
        assertNull(ch2.epgId)
    }

    @Test
    fun parseStreaming_emitsBatchesAndHandlesBomAndDefaults() {
        val m3u = "\uFEFF#EXTM3U\n" +
            "#EXTINF:-1,First\nhttp://a/1\n" +
            "http://a/2\n" +
            "#EXTINF:-1,Third\nhttp://a/3\n"

        val batches = mutableListOf<List<IptvChannel>>()
        M3uParser.parseStreaming(
            inputStream = ByteArrayInputStream(m3u.toByteArray(Charsets.UTF_8)),
            batchSize = 2
        ) { batch ->
            batches.add(batch)
        }

        assertEquals(2, batches.size)
        assertEquals(2, batches[0].size)
        assertEquals(1, batches[1].size)
        assertEquals("Channel 2", batches[0][1].name)
        assertTrue(batches.flatten().all { it.category == "Other" })
    }
}
