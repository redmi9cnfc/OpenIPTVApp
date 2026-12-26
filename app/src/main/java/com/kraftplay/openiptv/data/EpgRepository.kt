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
            epgDao.getProgramsInWindow(now, windowPastMs, windowFutureMs)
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
                epgDao.deleteAll()
                cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
            } else {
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

    suspend fun getCacheSizeMb(): Double = withContext(Dispatchers.IO) {
        try {
            val totalBytes = cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
            totalBytes / (1024.0 * 1024.0)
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
        onChannelNamesParsed: (suspend (Map<String, List<String>>) -> Unit)?,
        onChannelIconsParsed: (suspend (Map<String, String>) -> Unit)?,
        onBatchStored: ((Int) -> Unit)?
    ): Boolean {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return false
        var parsedCount = 0
        var sourceCleared = false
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
        return true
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
                parseAndStoreFromFile(
                    cacheFile = cacheFile,
                    source = source,
                    finalUrl = finalUrl,
                    rawUrl = rawUrl,
                    cutoffTime = cutoffTime,
                    futureLimit = futureLimit,
                    onChannelNamesParsed = onChannelNamesParsed,
                    onChannelIconsParsed = onChannelIconsParsed,
                    onBatchStored = onBatchStored
                )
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
                        onChannelNamesParsed = onChannelNamesParsed,
                        onChannelIconsParsed = onChannelIconsParsed,
                        onBatchStored = onBatchStored
                    )
                } else {
                    false
                }
            }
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
            epgDao.deleteAll()
            cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
            runCatching {
                val db = (database ?: EpgDatabase.getDatabase(context)).openHelper.writableDatabase
                db.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
            }
        } catch (e: Exception) {
            AppLogger.e("EpgRepository", "Failed to clear EPG database", e)
        }
    }
}
