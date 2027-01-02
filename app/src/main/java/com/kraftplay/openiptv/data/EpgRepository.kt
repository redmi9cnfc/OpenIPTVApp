package com.kraftplay.openiptv.data

import android.content.Context
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.parser.XmlTvParser
import com.kraftplay.openiptv.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

class EpgRepository(
    private val context: Context,
    private val epgDao: EpgDao,
    private val client: OkHttpClient,
    private val database: EpgDatabase? = null
) {

    private val compressedStore = CompressedEpgStore(context)

    private val cacheDir: File by lazy {
        File(context.cacheDir, "epg_cache").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun cacheFileForUrl(url: String): File {
        val normalized = normalizeUrl(url).lowercase(Locale.ROOT)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val hash = digest.joinToString("") { "%02x".format(it) }
        return File(cacheDir, "$hash.epg")
    }

    private fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return if (trimmed.isNotBlank() &&
            !trimmed.startsWith("http://", true) &&
            !trimmed.startsWith("https://", true)
        ) {
            "http://$trimmed"
        } else {
            trimmed
        }
    }

    private fun deleteCacheFile(url: String) {
        runCatching {
            val file = cacheFileForUrl(url)
            if (file.exists()) file.delete()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            if (tmp.exists()) tmp.delete()
        }
    }

    suspend fun getCachedPrograms(
        windowPastMs: Long = 6L * 3600L * 1000L,
        windowFutureMs: Long = 24L * 3600L * 1000L
    ): List<EpgProgram> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val compressed = compressedStore.getProgramsInWindow(now, windowPastMs, windowFutureMs)
            if (compressed.isNotEmpty()) return@withContext compressed
            epgDao.getProgramsInWindow(now, windowPastMs, windowFutureMs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to load cached EPG programs", e)
            emptyList()
        }
    }

    suspend fun getProgramsForChannelIds(
        channelIdsLower: Set<String>,
        windowPastMs: Long = 14L * 24L * 3600L * 1000L,
        windowFutureMs: Long = 7L * 24L * 3600L * 1000L
    ): List<EpgProgram> = withContext(Dispatchers.IO) {
        if (channelIdsLower.isEmpty()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        try {
            val compressed = compressedStore.getProgramsForChannelIds(channelIdsLower, now, windowPastMs, windowFutureMs)
            if (compressed.isNotEmpty()) return@withContext compressed
            epgDao.getProgramsForChannelIdsInWindow(channelIdsLower.toList(), now, windowPastMs, windowFutureMs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to load extended EPG for channel", e)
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
        compressedStore.deleteSource(sourceUrl)
        runCatching { epgDao.deleteBySourceUrlLower(sourceUrl.lowercase(Locale.ROOT)) }
        runCatching { epgDao.deleteBySourceUrl(sourceUrl) }
        deleteCacheFile(sourceUrl)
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
                compressedStore.clearAll()
                epgDao.deleteAll()
                cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
            } else {
                compressedStore.deleteOrphanedSources(normalized)
                epgDao.deleteOrphanedSources(normalized)
                val activeNames = activeSourceUrls.map { cacheFileForUrl(it).name }.toSet()
                cacheDir.listFiles()?.forEach { file ->
                    if (file.name !in activeNames) {
                        runCatching { file.delete() }
                    }
                }
            }
        }.onFailure { AppLogger.e("EpgRepository", "Failed to delete orphaned EPG sources", it) }
    }

    suspend fun searchPrograms(query: String): List<EpgProgram> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            val q = query.trim().lowercase(Locale.ROOT)
            val now = System.currentTimeMillis()
            val compressed = compressedStore.searchPrograms(q, now)
            if (compressed.isNotEmpty()) return@withContext compressed
            epgDao.searchPrograms(q, now)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to search EPG programs", e)
            emptyList()
        }
    }

    suspend fun getDatabaseSizeMb(): Double = withContext(Dispatchers.IO) {
        try {
            val storeBytes = compressedStore.getTotalSizeBytes()
            if (storeBytes > 0L) {
                return@withContext storeBytes / (1024.0 * 1024.0)
            }
            val dbFile = context.getDatabasePath("epg_database")
            val walFile = context.getDatabasePath("epg_database-wal")
            var totalBytes = if (dbFile.exists()) dbFile.length() else 0L
            if (walFile.exists()) totalBytes += walFile.length()
            totalBytes / (1024.0 * 1024.0)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to compute EPG DB size", e)
            0.0
        }
    }

    suspend fun getCacheSizeMb(): Double = withContext(Dispatchers.IO) {
        try {
            val totalBytes = cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
            totalBytes / (1024.0 * 1024.0)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to compute EPG cache size", e)
            0.0
        }
    }

    private suspend fun parseAndStoreFromFile(
        cacheFile: File,
        source: EpgSource,
        finalUrl: String,
        rawUrl: String,
        cutoffTime: Long,
        futureLimit: Long,
        allowedChannelKeys: Set<String>?,
        onChannelNamesParsed: (suspend (Map<String, List<String>>) -> Unit)?,
        onChannelIconsParsed: (suspend (Map<String, String>) -> Unit)?,
        onBatchStored: ((Int) -> Unit)?
    ): Boolean {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return false
        var parsedCount = 0
        val writer = compressedStore.openWriter(finalUrl)
        try {
            BufferedInputStream(FileInputStream(cacheFile), 64 * 1024).use { bis ->
                bis.mark(64 * 1024)
                val b1 = bis.read()
                val b2 = bis.read()
                bis.reset()

                val isGzipped = (b1 == 0x1f && b2 == 0x8b) || finalUrl.endsWith(".gz", true)
                XmlTvParser.parseStreaming(
                    inputStream = bis,
                    isGzipped = isGzipped,
                    cutoffTime = cutoffTime,
                    futureLimit = futureLimit,
                    sourceUrl = source.url,
                    allowedChannelKeys = allowedChannelKeys,
                    onChannelNamesParsed = onChannelNamesParsed,
                    onChannelIconsParsed = onChannelIconsParsed
                ) { batch ->
                    try {
                        writer.writeBatch(batch)
                        parsedCount += batch.size
                        onBatchStored?.invoke(parsedCount)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        AppLogger.e("EpgRepository", "Failed to store EPG batch for ${source.name}", e)
                    }
                }
            }
            writer.commit()
            coroutineContext.ensureActive()
            // Remove legacy uncompressed SQLite rows for this source once compressed store is written
            runCatching {
                epgDao.deleteBySourceUrlLower(source.url.lowercase(Locale.ROOT))
                epgDao.deleteBySourceUrlLower(finalUrl.lowercase(Locale.ROOT))
                epgDao.deleteBySourceUrlLower(rawUrl.lowercase(Locale.ROOT))
            }
        } finally {
            writer.close()
        }
        return true
    }

    suspend fun fetchAndStoreEpg(
        source: EpgSource,
        cutoffTime: Long = 0L,
        futureLimit: Long = Long.MAX_VALUE,
        allowedChannelKeys: Set<String>? = null,
        onHttpError: (suspend (Int) -> Unit)? = null,
        onChannelNamesParsed: (suspend (Map<String, List<String>>) -> Unit)? = null,
        onChannelIconsParsed: (suspend (Map<String, String>) -> Unit)? = null,
        onBatchStored: ((Int) -> Unit)? = null,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        val rawUrl = source.url.trim()
        if (rawUrl.isBlank()) return@withContext false
        val finalUrl = normalizeUrl(rawUrl)
        val cacheFile = cacheFileForUrl(finalUrl)
        val tempFile = File(cacheDir, "${cacheFile.name}.tmp")
        try {
            val request = Request.Builder()
                .url(finalUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) OpenIPTV/5.2")
                .build()

            var downloadOk = false
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    onHttpError?.invoke(response.code)
                    return@use
                }
                val body = response.body ?: return@use
                val contentLength = body.contentLength()
                val rawStream = body.byteStream()

                if (!cacheDir.exists()) cacheDir.mkdirs()
                val buffer = ByteArray(64 * 1024)
                var bytesReadTotal = 0L
                FileOutputStream(tempFile).use { fos ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = rawStream.read(buffer)
                        if (read == -1) break
                        fos.write(buffer, 0, read)
                        bytesReadTotal += read
                        onProgress(bytesReadTotal, contentLength)
                    }
                    fos.flush()
                }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    if (cacheFile.exists()) cacheFile.delete()
                    downloadOk = tempFile.renameTo(cacheFile) || run {
                        tempFile.copyTo(cacheFile, overwrite = true)
                        tempFile.delete()
                        true
                    }
                }
            }

            if (downloadOk) {
                val stored = parseAndStoreFromFile(
                    cacheFile = cacheFile,
                    source = source,
                    finalUrl = finalUrl,
                    rawUrl = rawUrl,
                    cutoffTime = cutoffTime,
                    futureLimit = futureLimit,
                    allowedChannelKeys = allowedChannelKeys,
                    onChannelNamesParsed = onChannelNamesParsed,
                    onChannelIconsParsed = onChannelIconsParsed,
                    onBatchStored = onBatchStored
                )
                // Remove raw downloaded archive after importing filtered programs into SQLite
                if (stored) {
                    runCatching { if (cacheFile.exists()) cacheFile.delete() }
                }
                stored
            } else {
                if (tempFile.exists()) tempFile.delete()
                if (cacheFile.exists() && cacheFile.length() > 0L) {
                    AppLogger.w("EpgRepository", "EPG download failed for ${source.url}; using cached file")
                    parseAndStoreFromFile(
                        cacheFile = cacheFile,
                        source = source,
                        finalUrl = finalUrl,
                        rawUrl = rawUrl,
                        cutoffTime = cutoffTime,
                        futureLimit = futureLimit,
                        allowedChannelKeys = allowedChannelKeys,
                        onChannelNamesParsed = onChannelNamesParsed,
                        onChannelIconsParsed = onChannelIconsParsed,
                        onBatchStored = onBatchStored
                    )
                } else {
                    false
                }
            }
        } catch (ce: CancellationException) {
            runCatching { if (tempFile.exists()) tempFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { if (tempFile.exists()) tempFile.delete() }
            AppLogger.e("EpgRepository", "Failed to fetch EPG from ${source.url}", e)
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                AppLogger.w("EpgRepository", "Falling back to cached EPG file for ${source.url}")
                runCatching {
                    parseAndStoreFromFile(
                        cacheFile = cacheFile,
                        source = source,
                        finalUrl = finalUrl,
                        rawUrl = rawUrl,
                        cutoffTime = cutoffTime,
                        futureLimit = futureLimit,
                        allowedChannelKeys = allowedChannelKeys,
                        onChannelNamesParsed = onChannelNamesParsed,
                        onChannelIconsParsed = onChannelIconsParsed,
                        onBatchStored = onBatchStored
                    )
                }.getOrDefault(false)
            } else {
                false
            }
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        try {
            compressedStore.clearAll()
            epgDao.deleteAll()
            cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
            runCatching {
                (database ?: EpgDatabase.getDatabase(context)).compactStorage()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to clear EPG database", e)
        }
    }
}
