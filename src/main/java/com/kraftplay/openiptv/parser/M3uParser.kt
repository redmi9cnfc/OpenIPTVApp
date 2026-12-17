package com.kraftplay.openiptv.parser

import com.kraftplay.openiptv.model.IptvChannel
import java.io.InputStream

object M3uParser {
    data class ParseResult(
        val channels: List<IptvChannel>,
        val epgUrls: List<String>
    )

    fun parseWithEpg(inputStream: InputStream): ParseResult {
        val channels = ArrayList<IptvChannel>()
        val epgUrls = parseStreaming(inputStream, batchSize = 512) { batch ->
            channels.addAll(batch)
        }
        return ParseResult(channels, epgUrls)
    }

    /**
     * Streams M3U channels in bounded batches to avoid allocating intermediate per-attribute substrings
     * across 7 separate scans per `#EXTINF` line. Returns discovered EPG URLs.
     */
    fun parseStreaming(
        inputStream: InputStream,
        batchSize: Int = 500,
        onBatch: (List<IptvChannel>) -> Unit
    ): List<String> {
        val batch = ArrayList<IptvChannel>(batchSize.coerceAtLeast(1))
        val epgUrls = LinkedHashSet<String>()
        val reader = inputStream.bufferedReader()
        var totalChannels = 0

        var defaultCatchup: String? = null
        var defaultCatchupSource: String? = null
        var defaultCatchupDays: Int? = null

        var currentName = ""
        var currentLogo = ""
        var currentCategory = ""
        var currentEpgId = ""
        var currentTvgName = ""
        var currentCatchup: String? = null
        var currentCatchupSource: String? = null
        var currentCatchupDays: Int? = null

        reader.useLines { lines ->
            lines.forEach { line ->
                val trimmedLine = line.trim().replace("\uFEFF", "")
                if (trimmedLine.isEmpty()) return@forEach

                val lowerLine = trimmedLine.lowercase()
                when {
                    lowerLine.startsWith("#extm3u") -> {
                        scanAttributes(trimmedLine) { key, value ->
                            when {
                                key.equals("url-tvg", ignoreCase = true) || key.equals("x-tvg-url", ignoreCase = true) ->
                                    addEpgUrls(value, epgUrls)
                                key.equals("catchup", ignoreCase = true) || key.equals("catchup-type", ignoreCase = true) ->
                                    defaultCatchup = value
                                key.equals("catchup-source", ignoreCase = true) ->
                                    defaultCatchupSource = value
                                key.equals("catchup-days", ignoreCase = true) ||
                                    key.equals("tvg-rec", ignoreCase = true) ||
                                    key.equals("timeshift", ignoreCase = true) ->
                                    value.toIntOrNull()?.takeIf { it > 0 }?.let { defaultCatchupDays = it }
                            }
                        }
                    }
                    lowerLine.startsWith("#extinf:") || lowerLine.startsWith("#extinf ") -> {
                        val commaIdx = findExtInfTitleComma(trimmedLine)
                        currentName = if (commaIdx != -1) trimmedLine.substring(commaIdx + 1).trim() else ""
                        val headerPart = if (commaIdx != -1) trimmedLine.substring(0, commaIdx) else trimmedLine
                        scanAttributes(headerPart) { key, value ->
                            when {
                                key.equals("tvg-logo", ignoreCase = true) -> currentLogo = value
                                key.equals("group-title", ignoreCase = true) -> currentCategory = value
                                key.equals("tvg-id", ignoreCase = true) -> currentEpgId = value
                                key.equals("tvg-name", ignoreCase = true) -> currentTvgName = value
                                key.equals("catchup", ignoreCase = true) || key.equals("catchup-type", ignoreCase = true) ->
                                    currentCatchup = value
                                key.equals("catchup-source", ignoreCase = true) ->
                                    currentCatchupSource = value
                                key.equals("catchup-days", ignoreCase = true) ||
                                    key.equals("tvg-rec", ignoreCase = true) ||
                                    key.equals("timeshift", ignoreCase = true) -> {
                                    val days = value.toIntOrNull()
                                    if (days != null) currentCatchupDays = days
                                }
                            }
                        }
                    }
                    lowerLine.startsWith("#extgrp:") -> {
                        val grp = trimmedLine.substringAfter(":").trim()
                        if (grp.isNotBlank()) currentCategory = grp
                    }
                    !trimmedLine.startsWith("#") -> {
                        val streamUrl = trimmedLine
                        if (streamUrl.isNotBlank()) {
                            totalChannels++
                            val name = if (currentName.isNotBlank()) currentName else "Channel $totalChannels"
                            val resolvedDays = currentCatchupDays ?: defaultCatchupDays
                            val resolvedSource = currentCatchupSource ?: defaultCatchupSource
                            val resolvedCatchup = currentCatchup
                                ?: defaultCatchup
                                ?: if ((resolvedDays != null && resolvedDays > 0) || !resolvedSource.isNullOrBlank()) "default" else null
                            batch.add(
                                IptvChannel(
                                    name = name,
                                    url = streamUrl,
                                    logoUrl = if (currentLogo.isBlank()) null else currentLogo,
                                    category = if (currentCategory.isBlank()) "Other" else currentCategory,
                                    epgId = if (currentEpgId.isBlank()) null else currentEpgId,
                                    tvgName = if (currentTvgName.isBlank()) null else currentTvgName,
                                    catchup = resolvedCatchup,
                                    catchupSource = resolvedSource,
                                    catchupDays = resolvedDays
                                )
                            )
                            if (batch.size >= batchSize) {
                                onBatch(batch.toList())
                                batch.clear()
                            }
                        }
                        currentName = ""
                        currentLogo = ""
                        currentCategory = ""
                        currentEpgId = ""
                        currentTvgName = ""
                        currentCatchup = null
                        currentCatchupSource = null
                        currentCatchupDays = null
                    }
                }
            }
        }
        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }
        return epgUrls.toList()
    }

    /** Finds the last comma outside quoted attribute values so channel titles with commas or quoted commas in attributes work reliably. */
    private fun findExtInfTitleComma(line: String): Int {
        var activeQuote: Char? = null
        var lastComma = -1
        for (i in line.indices) {
            val ch = line[i]
            if (activeQuote != null) {
                if (ch == activeQuote) activeQuote = null
            } else {
                when (ch) {
                    '"', '\'' -> activeQuote = ch
                    ',' -> lastComma = i
                }
            }
        }
        return lastComma
    }

    /** Single-pass scanner for `key="value"` / `key='value'` / `key=value` attributes. */
    private inline fun scanAttributes(line: String, onAttr: (key: String, value: String) -> Unit) {
        var i = 0
        val len = line.length
        while (i < len) {
            val eq = line.indexOf('=', i)
            if (eq == -1) break

            var keyStart = eq - 1
            while (keyStart >= i && !line[keyStart].isWhitespace() && line[keyStart] != ',') {
                keyStart--
            }
            val key = line.substring(keyStart + 1, eq).trim()
            val valStart = eq + 1
            if (valStart >= len || key.isEmpty()) {
                i = eq + 1
                continue
            }

            val firstChar = line[valStart]
            if (firstChar == '"' || firstChar == '\'') {
                val valEnd = line.indexOf(firstChar, valStart + 1)
                if (valEnd != -1) {
                    onAttr(key, line.substring(valStart + 1, valEnd))
                    i = valEnd + 1
                } else {
                    break
                }
            } else {
                val valEnd = line.indexOfAny(charArrayOf(' ', ',', '>'), valStart)
                if (valEnd != -1) {
                    onAttr(key, line.substring(valStart, valEnd))
                    i = valEnd + 1
                } else {
                    onAttr(key, line.substring(valStart))
                    break
                }
            }
        }
    }

    private fun addEpgUrls(rawUrls: String, destination: MutableSet<String>) {
        rawUrls.split(",", ";").forEach { u ->
            val cleanUrl = u.trim()
            if (cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) {
                destination.add(cleanUrl)
            }
        }
    }

    fun parse(inputStream: InputStream): List<IptvChannel> {
        return parseWithEpg(inputStream).channels
    }
}
