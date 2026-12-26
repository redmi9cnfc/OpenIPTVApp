package com.kraftplay.openiptv.domain.usecase

import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.util.EpgMatcher
import java.util.Locale

/**
 * Pure domain helper that builds in-memory lookup indices for EPG programs and
 * resolves current, next, and archive schedules for channels.
 */
class EpgIndexUseCase {

    data class EpgIndex(
        val exactMap: Map<String, List<EpgProgram>> = emptyMap(),
        val cleanNameMap: Map<String, List<EpgProgram>> = emptyMap(),
        val translitNameMap: Map<String, List<EpgProgram>> = emptyMap()
    )

    data class CurrentAndNext(
        val current: Map<String, EpgProgram>,
        val next: Map<String, EpgProgram>
    )

    fun buildIndex(
        programs: List<EpgProgram>,
        xmlTvChannelNamesMap: Map<String, List<String>>,
        allowedChannelKeys: Set<String>? = null
    ): EpgIndex {
        val exactMap = HashMap<String, MutableList<EpgProgram>>()
        val cleanMap = HashMap<String, MutableList<EpgProgram>>()
        val translitMap = HashMap<String, MutableList<EpgProgram>>()

        val cleanCache = HashMap<String, String>(512)
        val translitCache = HashMap<String, String>(512)

        fun getClean(s: String): String = cleanCache.getOrPut(s) { EpgMatcher.cleanName(s) }
        fun getTranslit(s: String): String = translitCache.getOrPut(s) { EpgMatcher.transliterate(s) }

        val precomputedDisplayKeys = HashMap<String, List<Pair<String, Pair<String, String>>>>(xmlTvChannelNamesMap.size)
        xmlTvChannelNamesMap.forEach { (exactId, names) ->
            val keyPairs = names.mapNotNull { name ->
                val exactNameKey = name.lowercase(Locale.ROOT).trim()
                val cKey = getClean(name)
                val tKey = if (cKey.isNotEmpty()) getTranslit(cKey) else ""
                if (exactNameKey.isNotEmpty() || cKey.isNotEmpty()) {
                    exactNameKey to (cKey to tKey)
                } else null
            }.distinct()
            if (keyPairs.isNotEmpty()) {
                precomputedDisplayKeys[exactId] = keyPairs
            }
        }

        // Group programs once per unique channelIdLower to avoid allocating/duplicating
        // thousands of ArrayLists for every alias key.
        val groupedByChannel = HashMap<String, MutableList<EpgProgram>>(1024)
        for (i in programs.indices) {
            val prog = programs[i]
            val exactKey = prog.channelIdLower.ifEmpty { prog.channelId.lowercase(Locale.ROOT).trim() }
            if (exactKey.isEmpty()) continue
            groupedByChannel.getOrPut(exactKey) { ArrayList(16) }.add(prog)
        }

        val hasFilter = !allowedChannelKeys.isNullOrEmpty()
        groupedByChannel.forEach { (exactKey, channelPrograms) ->
            val cleanKey = getClean(exactKey)
            val translitKey = if (cleanKey.isNotEmpty()) getTranslit(cleanKey) else ""
            val displayKeys = precomputedDisplayKeys[exactKey]

            if (hasFilter) {
                val filter = allowedChannelKeys!!
                val matches = exactKey in filter ||
                    (cleanKey.isNotEmpty() && cleanKey in filter) ||
                    (translitKey.isNotEmpty() && translitKey in filter) ||
                    (displayKeys != null && displayKeys.any { (eName, ct) ->
                        eName in filter ||
                            (ct.first.isNotEmpty() && ct.first in filter) ||
                            (ct.second.isNotEmpty() && ct.second in filter)
                    })
                if (!matches) return@forEach
            }

            fun register(map: HashMap<String, MutableList<EpgProgram>>, key: String) {
                val existing = map[key]
                if (existing == null) {
                    // Reuse the same list reference when this is the first channel claiming the key.
                    map[key] = channelPrograms
                } else if (existing !== channelPrograms) {
                    if (existing is ArrayList<EpgProgram> && existing === groupedByChannel[existing.firstOrNull()?.channelIdLower]) {
                        // Copy on write so we don't mutate another channel's primary list.
                        val merged = ArrayList<EpgProgram>(existing.size + channelPrograms.size)
                        merged.addAll(existing)
                        merged.addAll(channelPrograms)
                        map[key] = merged
                    } else {
                        existing.addAll(channelPrograms)
                    }
                }
            }

            register(exactMap, exactKey)
            if (cleanKey.isNotEmpty()) {
                register(cleanMap, cleanKey)
                if (translitKey.isNotEmpty()) {
                    register(translitMap, translitKey)
                }
            }

            displayKeys?.forEach { (exactNameKey, cleanTranslitPair) ->
                if (exactNameKey.isNotEmpty() && exactNameKey != exactKey) {
                    register(exactMap, exactNameKey)
                }
                val (cKey, tKey) = cleanTranslitPair
                if (cKey.isNotEmpty() && cKey != cleanKey) {
                    register(cleanMap, cKey)
                }
                if (tKey.isNotEmpty() && tKey != translitKey) {
                    register(translitMap, tKey)
                }
            }
        }

        return EpgIndex(exactMap, cleanMap, translitMap)
    }

    fun matchCurrentAndNext(
        channels: List<IptvChannel>,
        index: EpgIndex,
        now: Long = System.currentTimeMillis()
    ): CurrentAndNext {
        val currentMap = mutableMapOf<String, EpgProgram>()
        val nextMap = mutableMapOf<String, EpgProgram>()

        channels.forEach { channel ->
            val match = EpgMatcher.findProgramForChannel(
                channel = channel,
                epgDataMap = index.exactMap,
                epgCleanNameMap = index.cleanNameMap,
                epgTranslitNameMap = index.translitNameMap,
                now = now
            )
            if (match != null) {
                currentMap[channel.url] = match
                val next = EpgMatcher.findNextProgramForChannel(
                    channel = channel,
                    currentMatch = match,
                    epgDataMap = index.exactMap,
                    epgCleanNameMap = index.cleanNameMap,
                    epgTranslitNameMap = index.translitNameMap,
                    now = now
                )
                if (next != null) nextMap[channel.url] = next
            }
        }

        return CurrentAndNext(currentMap, nextMap)
    }

    fun getArchivePrograms(
        channel: IptvChannel?,
        index: EpgIndex,
        now: Long = System.currentTimeMillis()
    ): List<EpgProgram> {
        if (channel == null) return emptyList()
        val earliest = now - 14L * 24L * 60L * 60L * 1000L

        val keysToTry = listOfNotNull(
            channel.epgId?.lowercase(Locale.ROOT)?.trim(),
            channel.tvgName?.lowercase(Locale.ROOT)?.trim(),
            channel.name.lowercase(Locale.ROOT).trim()
        ).filter { it.isNotBlank() }

        val result = mutableListOf<EpgProgram>()
        val visitedProgramKeys = HashSet<String>()

        fun collect(list: List<EpgProgram>?) {
            list?.forEach { p ->
                if (p.endTime <= now && p.startTime >= earliest) {
                    val uniqueKey = "${p.title}_${p.startTime}_${p.endTime}"
                    if (visitedProgramKeys.add(uniqueKey)) {
                        result.add(p)
                    }
                }
            }
        }

        for (rawKey in keysToTry) {
            collect(index.exactMap[rawKey])
            val cleanKey = EpgMatcher.cleanName(rawKey)
            if (cleanKey.isNotEmpty()) {
                collect(index.cleanNameMap[cleanKey])
                val translitKey = EpgMatcher.transliterate(cleanKey)
                if (translitKey.isNotEmpty()) {
                    collect(index.translitNameMap[translitKey])
                }
            }
        }

        return result.sortedByDescending { it.startTime }
    }

    fun getUpcomingSchedule(
        channel: IptvChannel?,
        index: EpgIndex,
        now: Long = System.currentTimeMillis()
    ): List<EpgProgram> {
        if (channel == null) return emptyList()
        val idsToTry = listOfNotNull(channel.epgId, channel.tvgName, channel.name)
        for (id in idsToTry) {
            val progs = (index.exactMap[id.lowercase(Locale.ROOT).trim()] ?: emptyList())
                .filter { it.endTime > now }
            if (progs.isNotEmpty()) return progs
        }
        return emptyList()
    }
}
