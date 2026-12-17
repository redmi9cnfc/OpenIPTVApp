package com.kraftplay.openiptv.data

import android.content.Context
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.parser.XmlTvParser
import com.kraftplay.openiptv.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.util.Locale

class EpgRepository(
    private val context: Context,
    private val epgDao: EpgDao,
    private val client: OkHttpClient,
    private val database: EpgDatabase? = null
) {

    suspend fun getCachedPrograms(
        windowPastMs: Long = 2L * 24L * 3600L * 1000L,
        windowFutureMs: Long = 7L * 24L * 3600L * 1000L
    ): List<EpgProgram> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            epgDao.pruneWindow(now - windowPastMs, now + windowFutureMs)
            epgDao.getAllValidPrograms(now)
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to load cached EPG programs", e)
            emptyList()
        }
    }

    suspend fun pruneAndCompact(cutoffTime: Long, futureLimit: Long, compact: Boolean = false) = withContext(Dispatchers.IO) {
        runCatching { epgDao.pruneWindow(cutoffTime, futureLimit) }
            .onFailure { AppLogger.e("EpgRepository", "Failed to prune EPG window", it) }
        if (compact) {
            runCatching { (database ?: EpgDatabase.getDatabase(context)).compactStorage() }
                .onFailure { AppLogger.w("EpgRepository", "Failed to compact EPG database", it) }
        }
    }

    suspend fun deleteBySourceUrl(sourceUrl: String) = withContext(Dispatchers.IO) {
        runCatching { epgDao.deleteBySourceUrlLower(sourceUrl.lowercase(Locale.ROOT)) }
        runCatching { epgDao.deleteBySourceUrl(sourceUrl) }
    }

    suspend fun deleteOrphanedSources(activeSourceUrls: List<String>) = withContext(Dispatchers.IO) {
        val normalized = activeSourceUrls
            .flatMap { raw ->
                val trimmed = raw.trim()
                val withScheme = if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
                    "http://$trimmed"
                } else {
                    trimmed
                }
                listOf(trimmed.lowercase(Locale.ROOT), withScheme.lowercase(Locale.ROOT))
            }
            .filter { it.isNotBlank() }
            .distinct()
        runCatching {
            if (normalized.isEmpty()) {
                epgDao.deleteAll()
            } else {
                epgDao.deleteOrphanedSources(normalized)
            }
        }.onFailure { AppLogger.e("EpgRepository", "Failed to delete orphaned EPG sources", it) }
    }

    suspend fun searchPrograms(query: String): List<EpgProgram> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            epgDao.searchPrograms(query.trim().lowercase(Locale.ROOT), System.currentTimeMillis())
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to search EPG programs", e)
            emptyList()
        }
    }

    suspend fun getDatabaseSizeMb(): Double = withContext(Dispatchers.IO) {
        try {
            val dbFile = context.getDatabasePath("epg_database")
            val walFile = context.getDatabasePath("epg_database-wal")
            var totalBytes = if (dbFile.exists()) dbFile.length() else 0L
            if (walFile.exists()) totalBytes += walFile.length()
            totalBytes / (1024.0 * 1024.0)
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to compute EPG DB size", e)
            0.0
        }
    }

    suspend fun fetchAndStoreEpg(
        source: EpgSource,
        cutoffTime: Long = 0L,
        futureLimit: Long = Long.MAX_VALUE,
        onHttpError: (suspend (Int) -> Unit)? = null,
        onChannelNamesParsed: (suspend (Map<String, List<String>>) -> Unit)? = null,
        onChannelIconsParsed: (suspend (Map<String, String>) -> Unit)? = null,
        onBatchStored: ((Int) -> Unit)? = null,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        val rawUrl = source.url.trim()
        if (rawUrl.isBlank()) return@withContext false
        val finalUrl = if (!rawUrl.startsWith("http://", true) && !rawUrl.startsWith("https://", true)) {
            "http://$rawUrl"
        } else {
            rawUrl
        }
        try {
            val request = Request.Builder()
                .url(finalUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) OpenIPTV/5.2")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    onHttpError?.invoke(response.code)
                    return@withContext false
                }
                val body = response.body ?: return@withContext false
                val contentLength = body.contentLength()
                val rawStream = body.byteStream()

                var bytesReadTotal = 0L
                val countingStream = object : java.io.FilterInputStream(rawStream) {
                    override fun read(): Int {
                        val b = super.read()
                        if (b != -1) {
                            bytesReadTotal++
                            onProgress(bytesReadTotal, contentLength)
                        }
                        return b
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        val r = super.read(b, off, len)
                        if (r > 0) {
                            bytesReadTotal += r
                            onProgress(bytesReadTotal, contentLength)
                        }
                        return r
                    }
                }

                val bis = BufferedInputStream(countingStream, 64 * 1024)
                bis.mark(64 * 1024)
                val b1 = bis.read()
                val b2 = bis.read()
                bis.reset()

                val isGzipped = (b1 == 0x1f && b2 == 0x8b) || finalUrl.endsWith(".gz", true)
                var parsedCount = 0
                var sourceCleared = false

                XmlTvParser.parseStreaming(
                    inputStream = bis,
                    isGzipped = isGzipped,
                    cutoffTime = cutoffTime,
                    futureLimit = futureLimit,
                    sourceUrl = source.url,
                    onChannelNamesParsed = onChannelNamesParsed,
                    onChannelIconsParsed = onChannelIconsParsed
                ) { batch ->
                    try {
                        if (!sourceCleared) {
                            sourceCleared = true
                            runCatching {
                                epgDao.deleteBySourceUrlLower(source.url.lowercase(Locale.ROOT))
                                epgDao.deleteBySourceUrlLower(finalUrl.lowercase(Locale.ROOT))
                                epgDao.deleteBySourceUrlLower(rawUrl.lowercase(Locale.ROOT))
                            }
                        }
                        batch.chunked(300).forEach { chunk ->
                            epgDao.insertAll(chunk)
                        }
                        parsedCount += batch.size
                        onBatchStored?.invoke(parsedCount)
                    } catch (e: Exception) {
                        AppLogger.e("EpgRepository", "Failed to store EPG batch for ${source.name}", e)
                    }
                }
            }
            true
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to fetch EPG from ${source.url}", e)
            false
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        try {
            epgDao.deleteAll()
            runCatching { (database ?: EpgDatabase.getDatabase(context)).compactStorage() }
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to clear EPG database", e)
        }
    }
}
