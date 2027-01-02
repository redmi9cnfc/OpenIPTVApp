package com.kraftplay.openiptv.data

import android.content.Context
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.util.AppLogger
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * OTT Navigator-style ultra-compact streaming EPG store.
 * Stores programs per EPG source in a single binary GZIP file (`epg_store/<hash>.bin.gz`),
 * avoiding SQLite bloat from repeated sourceUrl strings, duplicate lowercase columns,
 * and B-tree indexes. Streams directly to/from disk with small buffers so it stays
 * fast and memory-safe on weak TV boxes and phones.
 */
class CompressedEpgStore(context: Context) {

    private val storeDir: File = File(context.filesDir, "epg_store").apply {
        if (!exists()) mkdirs()
    }

    private fun hashForUrl(url: String): String {
        val normalized = url.trim().lowercase(Locale.ROOT)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun fileForSource(sourceUrl: String): File {
        if (!storeDir.exists()) storeDir.mkdirs()
        return File(storeDir, "${hashForUrl(sourceUrl)}.bin.gz")
    }

    fun openWriter(sourceUrl: String): Writer {
        val target = fileForSource(sourceUrl)
        val temp = File(storeDir, "${target.name}.tmp")
        return Writer(target, temp)
    }

    class Writer internal constructor(
        private val target: File,
        private val temp: File
    ) : Closeable {
        private val out = DataOutputStream(
            GZIPOutputStream(
                BufferedOutputStream(FileOutputStream(temp), 64 * 1024),
                32 * 1024
            )
        )
        private var closed = false
        private var committed = false
        var writtenCount: Int = 0
            private set

        init {
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
        }

        fun writeBatch(batch: List<EpgProgram>) {
            for (p in batch) {
                out.writeByte(1)
                writeSafeString(out, p.channelId)
                writeSafeString(out, p.title)
                out.writeLong(p.startTime)
                out.writeLong(p.endTime)
                var flags = 0
                val desc = p.description
                val cat = p.category
                val icon = p.iconUrl
                if (!desc.isNullOrEmpty()) flags = flags or FLAG_DESC
                if (!cat.isNullOrEmpty()) flags = flags or FLAG_CAT
                if (!icon.isNullOrEmpty()) flags = flags or FLAG_ICON
                out.writeByte(flags)
                if ((flags and FLAG_DESC) != 0) writeSafeString(out, desc!!)
                if ((flags and FLAG_CAT) != 0) writeSafeString(out, cat!!)
                if ((flags and FLAG_ICON) != 0) writeSafeString(out, icon!!)
                writtenCount++
            }
        }

        fun commit() {
            if (closed) return
            closed = true
            out.writeByte(0) // EOF sentinel
            out.flush()
            out.close()
            if (temp.exists() && temp.length() > 0L) {
                if (target.exists()) target.delete()
                committed = temp.renameTo(target) || run {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                    true
                }
            }
        }

        override fun close() {
            if (!closed) {
                closed = true
                runCatching { out.close() }
            }
            if (!committed) {
                runCatching { if (temp.exists()) temp.delete() }
            }
        }
    }

    private fun readFileStreaming(
        file: File,
        onProgram: (EpgProgram) -> Boolean
    ) {
        if (!file.exists() || file.length() == 0L) return
        try {
            DataInputStream(
                GZIPInputStream(
                    BufferedInputStream(FileInputStream(file), 64 * 1024),
                    32 * 1024
                )
            ).use { input ->
                val magic = input.readInt()
                val version = input.readInt()
                if (magic != MAGIC || version != VERSION) return
                while (true) {
                    val marker = input.read()
                    if (marker <= 0) break
                    val channelId = readSafeString(input)
                    val title = readSafeString(input)
                    val startTime = input.readLong()
                    val endTime = input.readLong()
                    val flags = input.readUnsignedByte()
                    val desc = if ((flags and FLAG_DESC) != 0) readSafeString(input) else null
                    val cat = if ((flags and FLAG_CAT) != 0) readSafeString(input) else null
                    val icon = if ((flags and FLAG_ICON) != 0) readSafeString(input) else null
                    val keepGoing = onProgram(
                        EpgProgram(
                            channelId = channelId,
                            title = title,
                            startTime = startTime,
                            endTime = endTime,
                            description = desc,
                            category = cat,
                            iconUrl = icon,
                            sourceUrl = null
                        )
                    )
                    if (!keepGoing) break
                }
            }
        } catch (e: Exception) {
            AppLogger.w("CompressedEpgStore", "Failed to read ${file.name}", e)
        }
    }

    fun getProgramsInWindow(now: Long, pastMs: Long, futureMs: Long): List<EpgProgram> {
        val minEnd = now - pastMs
        val maxStart = now + futureMs
        val result = ArrayList<EpgProgram>(4096)
        val files = storeDir.listFiles { f -> f.isFile && f.name.endsWith(".bin.gz") } ?: return emptyList()
        for (file in files) {
            readFileStreaming(file) { p ->
                if (p.endTime > minEnd && p.startTime < maxStart) {
                    result.add(p)
                }
                true
            }
        }
        result.sortBy { it.startTime }
        return result
    }

    fun getProgramsForChannelIds(
        channelIdsLower: Set<String>,
        now: Long,
        pastMs: Long,
        futureMs: Long
    ): List<EpgProgram> {
        if (channelIdsLower.isEmpty()) return emptyList()
        val minEnd = now - pastMs
        val maxStart = now + futureMs
        val result = ArrayList<EpgProgram>(256)
        val files = storeDir.listFiles { f -> f.isFile && f.name.endsWith(".bin.gz") } ?: return emptyList()
        for (file in files) {
            readFileStreaming(file) { p ->
                if (p.endTime > minEnd && p.startTime < maxStart) {
                    val pId = p.channelIdLower.ifEmpty { p.channelId.lowercase(Locale.ROOT).trim() }
                    if (pId in channelIdsLower) {
                        result.add(p)
                    }
                }
                true
            }
        }
        result.sortBy { it.startTime }
        return result
    }

    fun searchPrograms(queryLower: String, now: Long, limit: Int = 300): List<EpgProgram> {
        val minEnd = now - 2592000000L // 30 days
        val result = ArrayList<EpgProgram>(minOf(limit, 64))
        val files = storeDir.listFiles { f -> f.isFile && f.name.endsWith(".bin.gz") } ?: return emptyList()
        for (file in files) {
            if (result.size >= limit) break
            readFileStreaming(file) { p ->
                if (p.endTime > minEnd) {
                    val matchesTitle = p.title.lowercase(Locale.ROOT).contains(queryLower)
                    val matchesDesc = !matchesTitle && p.description?.lowercase(Locale.ROOT)?.contains(queryLower) == true
                    if (matchesTitle || matchesDesc) {
                        result.add(p)
                    }
                }
                result.size < limit
            }
        }
        result.sortBy { it.startTime }
        return result
    }

    fun deleteSource(sourceUrl: String) {
        runCatching {
            val f = fileForSource(sourceUrl)
            if (f.exists()) f.delete()
            val tmp = File(storeDir, "${f.name}.tmp")
            if (tmp.exists()) tmp.delete()
        }
    }

    fun deleteOrphanedSources(activeUrls: List<String>) {
        val activeNames = activeUrls.map { "${hashForUrl(it)}.bin.gz" }.toSet()
        storeDir.listFiles()?.forEach { file ->
            if (file.name !in activeNames) {
                runCatching { file.delete() }
            }
        }
    }

    fun clearAll() {
        storeDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun getTotalSizeBytes(): Long {
        return storeDir.listFiles { f -> f.isFile && f.name.endsWith(".bin.gz") }
            ?.sumOf { it.length() } ?: 0L
    }

    companion object {
        private const val MAGIC = 0x4F455047 // "OEPG"
        private const val VERSION = 1
        private const val FLAG_DESC = 1
        private const val FLAG_CAT = 2
        private const val FLAG_ICON = 4

        private fun writeSafeString(out: DataOutputStream, value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            out.writeInt(bytes.size)
            if (bytes.isNotEmpty()) out.write(bytes)
        }

        private fun readSafeString(input: DataInputStream): String {
            val len = input.readInt()
            if (len <= 0) return ""
            val bytes = ByteArray(len)
            input.readFully(bytes)
            return String(bytes, Charsets.UTF_8)
        }
    }
}
