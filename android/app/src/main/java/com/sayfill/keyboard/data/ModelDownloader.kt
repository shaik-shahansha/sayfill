package com.sayfill.keyboard.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.zip.GZIPInputStream

class ModelDownloadException(message: String) : Exception(message)

/**
 * Downloads and unpacks TinyASR helper files and language packs from the pinned HTTPS manifest.
 * Synchronous by design: call from a background thread. Existing installed files are left untouched.
 */
object ModelDownloader {
    private data class DownloadItem(
        val file: String,
        val url: String,
        val mirrorUrl: String,
        val sizeBytes: Long,
        val label: String,
    )

    fun downloadSizeBytes(catalog: ModelCatalog, storage: ModelStorage, pack: PackSpec): Long {
        var total = 0L
        if (!storage.isVadInstalled()) total += catalog.helpers["vad"]?.sizeBytes ?: 0L
        if (!storage.isParaInstalled()) total += catalog.helpers["para"]?.sizeBytes ?: 0L
        if (!storage.isPackInstalled(pack)) total += pack.sizeBytes
        return total
    }

    fun formatMegabytes(bytes: Long): String {
        if (bytes <= 0L) return "30–38 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 10.0) String.format(Locale.US, "%.0f MB", mb) else String.format(Locale.US, "%.1f MB", mb)
    }

    /**
     * @param onProgress percent 0..99 (or -1 when indeterminate) and a human-readable label.
     * @throws ModelDownloadException when every URL fails.
     */
    fun downloadPack(
        context: android.content.Context,
        catalog: ModelCatalog,
        pack: PackSpec,
        onProgress: (percent: Int, label: String) -> Unit,
    ) {
        val storage = ModelStorage(context)
        val items = buildList {
            if (!storage.isVadInstalled()) {
                catalog.helpers["vad"]?.let {
                    add(DownloadItem(it.file, it.url, it.mirrorUrl, it.sizeBytes, "voice activity model"))
                } ?: throw ModelDownloadException("Manifest is missing the VAD helper")
            }
            if (!storage.isParaInstalled()) {
                catalog.helpers["para"]?.let {
                    add(DownloadItem(it.file, it.url, it.mirrorUrl, it.sizeBytes, "paragraph helper"))
                }
            }
            if (!storage.isPackInstalled(pack)) {
                add(DownloadItem(pack.file, pack.url, pack.mirrorUrl, pack.sizeBytes, "${pack.id} language pack"))
            }
        }
        if (items.isEmpty()) {
            onProgress(100, "${pack.id} ready")
            return
        }

        val totalExpected = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        var completed = 0L
        var lastPercent = -2
        var lastLabel = ""
        var lastEmitNanos = 0L
        fun emitProgress(percent: Int, label: String, force: Boolean) {
            val now = System.nanoTime()
            if (!force && label == lastLabel && percent == lastPercent) return
            // Throttle UI callbacks (at most ~8/sec) so a 30-40 MB download never floods the main thread.
            if (!force && label == lastLabel && lastPercent >= 0 && now - lastEmitNanos < 125_000_000L) return
            lastPercent = percent
            lastLabel = label
            lastEmitNanos = now
            onProgress(percent, label)
        }
        for (item in items) {
            val destination = storage.pathForFile(item.file)
            val size = item.sizeBytes.coerceAtLeast(0L)
            val baseDone = completed
            emitProgress(
                if (totalExpected > 0L) ((baseDone * 100L) / totalExpected).toInt().coerceIn(0, 99) else -1,
                item.label,
                true,
            )
            downloadAndUnpack(item, destination) { currentFileBytes ->
                if (totalExpected > 0L) {
                    val done = baseDone + currentFileBytes.coerceIn(0L, size)
                    val pct = ((done * 100L) / totalExpected).toInt().coerceIn(0, 99)
                    emitProgress(pct, item.label, false)
                } else {
                    emitProgress(-1, item.label, false)
                }
            }
            completed += size
        }
        onProgress(100, "${pack.id} ready")
    }

    private fun downloadAndUnpack(item: DownloadItem, destination: File, onBytes: (Long) -> Unit) {
        val parent = destination.parentFile ?: throw ModelDownloadException("No model directory")
        if (!parent.exists()) parent.mkdirs()
        val gzTemp = File(parent, destination.name + ".gz.part")
        val outTemp = File(parent, destination.name + ".part")
        try {
            downloadToTemp(listOf(item.url, item.mirrorUrl), gzTemp, item.sizeBytes, onBytes)
            GZIPInputStream(gzTemp.inputStream().buffered()).use { input ->
                FileOutputStream(outTemp).buffered().use { output ->
                    input.copyTo(output, 64 * 1024)
                }
            }
            if (outTemp.length() <= 0L) throw IOException("Unpacked file is empty")
            if (destination.exists()) destination.delete()
            if (!outTemp.renameTo(destination)) throw IOException("Could not finalize ${destination.name}")
        } catch (e: ModelDownloadException) {
            throw e
        } catch (e: Exception) {
            throw ModelDownloadException(e.message ?: "Could not extract ${item.file}")
        } finally {
            gzTemp.delete()
            outTemp.delete()
        }
    }

    private fun downloadToTemp(urls: List<String>, temp: File, expectedSize: Long, onBytes: (Long) -> Unit) {
        var lastError: Exception? = null
        for (raw in urls.filter { it.isNotBlank() }.distinct()) {
            temp.delete()
            var connection: HttpURLConnection? = null
            try {
                val url = URL(raw)
                if (!url.protocol.equals("https", ignoreCase = true)) {
                    throw IOException("Only HTTPS downloads are allowed")
                }
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Sayfill-Android/1.0")
                    setRequestProperty("Accept-Encoding", "identity")
                }
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                val contentLength = connection.contentLengthLong
                val buffer = ByteArray(128 * 1024)
                var got = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(temp).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            got += read
                            onBytes(got)
                        }
                    }
                }
                if (got <= 0L) throw IOException("Empty download")
                if (contentLength > 0L && got != contentLength) throw IOException("Incomplete download")
                if (expectedSize > 0L && got != expectedSize) throw IOException("Unexpected file size")
                return
            } catch (e: Exception) {
                lastError = e
                temp.delete()
            } finally {
                connection?.disconnect()
            }
        }
        throw ModelDownloadException(lastError?.message ?: "Network error")
    }
}
