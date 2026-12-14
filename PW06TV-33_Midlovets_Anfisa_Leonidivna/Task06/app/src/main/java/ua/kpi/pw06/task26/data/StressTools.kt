package ua.kpi.pw06.task26.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin

/** Busy worker threads that raise the CPU load of the application on demand. */
class LoadGenerator {

    val maxThreads = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)

    private val workers = ArrayList<Thread>()

    @Volatile
    private var sink = 0.0

    @Synchronized
    fun setThreads(count: Int) {
        stopWorkers()
        repeat(count.coerceIn(0, maxThreads)) { n ->
            workers += thread(isDaemon = true, name = "load-$n") {
                var x = 0.5
                while (!Thread.currentThread().isInterrupted) {
                    x = sin(x) * cos(x) + 1.0001
                    sink = x
                }
            }.also { it.priority = Thread.MIN_PRIORITY }
        }
    }

    @Synchronized
    fun stop() = stopWorkers()

    private fun stopWorkers() {
        workers.forEach { it.interrupt() }
        workers.clear()
    }
}

/** Keeps blocks of memory in the heap so that the memory gauge can be seen reacting. */
class MemoryBallast {

    private val chunks = ArrayList<ByteArray>()

    @get:Synchronized
    val totalMb: Int get() = chunks.size * CHUNK_MB

    /** Returns false when the heap has no room for one more block. */
    @Synchronized
    fun add(): Boolean = try {
        chunks.add(ByteArray(CHUNK_MB * 1024 * 1024).also { it.fill(1) })
        true
    } catch (e: OutOfMemoryError) {
        false
    }

    @Synchronized
    fun clear() = chunks.clear()

    companion object {
        const val CHUNK_MB = 32
    }
}

/** Downloads a test file to produce real network traffic. Needs the INTERNET permission. */
object NetworkProbe {

    private const val URL_8MB = "https://speed.cloudflare.com/__down?bytes=8000000"

    /** Returns the number of downloaded bytes or the reason of the failure. */
    suspend fun download(): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val connection = URL(URL_8MB).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            try {
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                    }
                    Result.success(total)
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
