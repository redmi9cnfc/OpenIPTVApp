package com.kraftplay.openiptv.service

import com.kraftplay.openiptv.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/** One-shot local-network receiver. The random path prevents accidental uploads from other clients. */
class WifiTransferReceiverServer(private val onPayload: (String) -> Boolean) {
    private val running = AtomicBoolean(false)
    private var socket: ServerSocket? = null
    private var scope: CoroutineScope? = null
    private var acceptJob: Job? = null
    private val token = ByteArray(18).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    val path: String get() = "/receive/$token"
    @Volatile var port: Int = 0
        private set

    @Synchronized fun start(): Int {
        if (running.get()) return port
        val ss = ServerSocket(0, 8, InetAddress.getByName("0.0.0.0"))
        socket = ss
        port = ss.localPort
        running.set(true)
        val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = serverScope
        acceptJob = serverScope.launch { serve(ss) }
        serverScope.launch {
            delay(SESSION_TIMEOUT_MS)
            if (running.get()) {
                AppLogger.i("WifiTransferReceiverServer", "Auto-stopping receiver server after idle timeout")
                stop()
            }
        }
        return port
    }

    companion object {
        private const val SESSION_TIMEOUT_MS = 5 * 60 * 1000L
    }

    @Synchronized fun stop() {
        running.set(false)
        runCatching { socket?.close() }
        socket = null
        acceptJob?.cancel()
        acceptJob = null
        scope?.cancel()
        scope = null
        port = 0
    }

    private suspend fun serve(ss: ServerSocket) {
        while (running.get() && !ss.isClosed) {
            try {
                ss.accept().use { handle(it) }
            } catch (e: SocketException) {
                if (!running.get() || ss.isClosed) break
                AppLogger.w("WifiTransferReceiverServer", "Socket error while accepting upload", e)
                break
            } catch (e: Exception) {
                if (!running.get() || ss.isClosed) break
                AppLogger.e("WifiTransferReceiverServer", "Unexpected receiver error", e)
            }
        }
    }

    private fun handle(client: Socket) {
        client.soTimeout = 15_000
        val input = client.getInputStream()
        fun line(): String {
            val b = StringBuilder()
            while (b.length < 8192) {
                val c = input.read()
                if (c < 0 || c == 10) break
                if (c != 13) b.append(c.toChar())
            }
            return b.toString()
        }
        val request = line().split(' ')
        var length = 0
        while (true) {
            val h = line()
            if (h.isEmpty()) break
            if (h.substringBefore(':').equals("Content-Length", true)) {
                length = h.substringAfter(':').trim().toIntOrNull() ?: 0
            }
        }
        if (request.size < 2 || request[0] != "POST" || request[1].substringBefore('?') != path || length !in 1..10_000_000) {
            respond(client, 400, "Invalid request")
            return
        }
        val baos = ByteArrayOutputStream(length)
        val buffer = ByteArray(8192)
        var remaining = length
        while (remaining > 0) {
            val toRead = minOf(buffer.size, remaining)
            val n = input.read(buffer, 0, toRead)
            if (n < 0) break
            baos.write(buffer, 0, n)
            remaining -= n
        }
        if (baos.size() != length) {
            respond(client, 400, "Incomplete payload")
            return
        }
        val ok = runCatching { onPayload(baos.toString("UTF-8")) }.getOrDefault(false)
        respond(client, if (ok) 200 else 422, if (ok) "OK" else "Import failed")
    }

    private fun respond(client: Socket, status: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = when (status) {
            200 -> "OK"
            422 -> "Unprocessable Entity"
            else -> "Bad Request"
        }
        val header = "HTTP/1.1 $status $reason\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        client.getOutputStream().apply { write(header.toByteArray(Charsets.US_ASCII)); write(bytes); flush() }
    }
}
