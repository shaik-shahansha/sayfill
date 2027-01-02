package com.sayfill.keyboard.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.sayfill.keyboard.data.LocaleSpec
import com.sayfill.keyboard.data.ModelCatalog
import com.sayfill.keyboard.data.ModelStorage
import com.sayfill.keyboard.data.PackSpec
import org.json.JSONArray
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * App-process singleton that owns microphone capture, the native model, and the active streaming
 * session. Both MainActivity's test pad and the IME use this same instance so a model is never
 * loaded twice in one process.
 *
 * All JNI work runs on one background executor. Listener callbacks are delivered on the main
 * thread. No audio or transcript is written to disk or sent over the network.
 */
object DictationManager {
    enum class State { IDLE, LOADING, LISTENING, PROCESSING, ERROR }

    interface Listener {
        fun onState(state: State, message: String?)
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onError(message: String)
        fun onCancelled()
    }

    private data class Word(val text: String, val join: Boolean)

    private class Accumulator {
        private val committed = ArrayList<Word>()
        private var open: List<Word> = emptyList()
        private var tail: List<Word> = emptyList()

        fun reset() {
            committed.clear()
            open = emptyList()
            tail = emptyList()
        }

        fun apply(json: String?) {
            if (json.isNullOrBlank()) return
            val events = JSONArray(json)
            for (i in 0 until events.length()) {
                val event = events.optJSONObject(i) ?: continue
                when (event.optString("type")) {
                    "commit" -> {
                        committed.addAll(readWords(event.optJSONArray("words")))
                        open = emptyList()
                        tail = emptyList()
                    }
                    "replace" -> {
                        committed.clear()
                        committed.addAll(readWords(event.optJSONArray("words")))
                        open = emptyList()
                        tail = emptyList()
                    }
                    "partial" -> {
                        open = readWords(event.optJSONArray("open"))
                        tail = readWords(event.optJSONArray("tail"))
                    }
                }
            }
        }

        private fun readWords(array: JSONArray?): List<Word> {
            if (array == null) return emptyList()
            val result = ArrayList<Word>(array.length())
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val text = item.optString("text")
                if (text.isNotEmpty()) result.add(Word(text, item.optBoolean("join", false)))
            }
            return result
        }

        fun text(): String = joinWords(committed + open + tail)
    }

    private fun joinWords(words: List<Word>): String {
        val out = StringBuilder()
        for (word in words) {
            val text = word.text
            if (text == "\n" || text == "\n\n" || text == "\r\n") {
                out.append(text)
                continue
            }
            if (!word.join && out.isNotEmpty() && !out.last().isWhitespace()) out.append(' ')
            out.append(text)
        }
        return out.toString()
    }

    private class Run(
        val context: Context,
        val catalog: ModelCatalog,
        val locale: LocaleSpec,
        val listener: Listener,
        val autoStopPauseMs: Long,
    ) {
        val stopRequested = AtomicBoolean(false)
        val cancelled = AtomicBoolean(false)

        @Volatile
        var audioRecord: AudioRecord? = null
    }

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "sayfill-dictation").apply { isDaemon = true }
    }
    private val accumulator = Accumulator()

    @Volatile
    private var currentRun: Run? = null

    @Volatile
    private var visibleRun: Run? = null

    @Volatile
    private var activeFlag = false

    private var idleUnload: Runnable? = null

    // Accessed only on the executor thread.
    private var modelHandle = 0L
    private var loadedPackId: String? = null

    fun isActive(): Boolean = activeFlag

    fun start(
        context: Context,
        catalog: ModelCatalog,
        locale: LocaleSpec,
        listener: Listener,
        autoStopPauseMs: Long = 0L,
    ) {
        val appContext = context.applicationContext
        clearIdleUnload()

        currentRun?.let { old ->
            old.cancelled.set(true)
            old.stopRequested.set(true)
            runCatching { old.audioRecord?.stop() }
        }

        val run = Run(appContext, catalog, locale, listener, autoStopPauseMs.coerceAtLeast(0L))
        currentRun = run
        visibleRun = run
        activeFlag = true
        listener.onState(State.LOADING, "Preparing offline model…")
        executor.execute { runJob(run) }
    }

    fun stop() {
        val run = currentRun ?: return
        run.stopRequested.set(true)
        runCatching { run.audioRecord?.stop() }
    }

    fun cancel() {
        val run = currentRun ?: return
        run.cancelled.set(true)
        run.stopRequested.set(true)
        runCatching { run.audioRecord?.stop() }
    }

    fun releaseModel() {
        clearIdleUnload()
        executor.execute {
            if (currentRun == null) freeModel()
        }
    }

    private fun runJob(run: Run) {
        var localSession = 0L
        var record: AudioRecord? = null
        try {
            if (run.cancelled.get() || run.stopRequested.get()) {
                finishCancelled(run)
                return
            }
            if (run.context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                finishError(run, "Microphone permission is not granted. Open Sayfill and allow microphone access.")
                return
            }

            val storage = ModelStorage(run.context)
            val pack = run.catalog.packFor(run.locale)
            val packFile = storage.packPath(pack)
            val vadFile = storage.vadPath()
            val paraFile = storage.paraPath()
            if (!packFile.isFile || packFile.length() <= 0L || !vadFile.isFile || vadFile.length() <= 0L) {
                finishError(run, "Download the ${run.locale.englishName} language pack in Sayfill first.")
                return
            }

            ensureModel(run, pack, packFile, vadFile, paraFile)
            if (run.cancelled.get() || run.stopRequested.get()) {
                finishCancelled(run)
                return
            }

            postState(run, State.LOADING, "Starting offline engine…")
            localSession = try {
                TinyAsrNative.nativeCreateSession(modelHandle, run.locale.modelLang)
            } catch (e: Throwable) {
                finishError(run, e.message ?: "Could not start recognition.")
                return
            }
            if (localSession == 0L) {
                finishError(run, "Could not start recognition for ${run.locale.englishName}.")
                return
            }

            accumulator.reset()
            record = createAudioRecord()
            if (record == null) {
                finishError(run, "Could not open the microphone on this device.")
                return
            }
            run.audioRecord = record
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                finishError(run, "The microphone is busy. Close other recording apps and try again.")
                return
            }

            postState(run, State.LISTENING, null)
            val shortBuffer = ShortArray(1600)
            val pcm = FloatArray(1600)
            var lastPreview = ""
            var readError = 0
            var sawSpeech = false
            var silenceMs = 0L

            while (!run.stopRequested.get() && !run.cancelled.get()) {
                val read = try {
                    record.read(shortBuffer, 0, shortBuffer.size)
                } catch (e: Exception) {
                    if (!run.stopRequested.get() && !run.cancelled.get()) readError = -2
                    break
                }
                if (read > 0) {
                    var sumSquares = 0.0
                    for (i in 0 until read) {
                        val sample = shortBuffer[i] / 32768f
                        pcm[i] = sample
                        sumSquares += sample * sample
                    }
                    val samples = if (read == pcm.size) pcm else pcm.copyOf(read)
                    val json = try {
                        TinyAsrNative.nativePush(localSession, samples)
                    } catch (e: Throwable) {
                        finishError(run, e.message ?: "Recognition failed.")
                        break
                    }
                    accumulator.apply(json)
                    val preview = accumulator.text()
                    if (preview != lastPreview) {
                        lastPreview = preview
                        postPartial(run, preview)
                    }
                    if (run.autoStopPauseMs > 0L) {
                        val rms = sqrt(sumSquares / read)
                        val chunkMs = read * 1000L / SAMPLE_RATE
                        if (rms >= SPEECH_RMS_THRESHOLD) {
                            sawSpeech = true
                            silenceMs = 0L
                        } else {
                            silenceMs += chunkMs
                            val limit = if (sawSpeech) run.autoStopPauseMs else maxOf(run.autoStopPauseMs * 2L, 6000L)
                            if (silenceMs >= limit) run.stopRequested.set(true)
                        }
                    }
                } else if (read < 0) {
                    if (!run.stopRequested.get() && !run.cancelled.get()) readError = read
                    break
                }
            }

            runCatching { record.stop() }
            if (run.cancelled.get()) {
                finishCancelled(run)
                return
            }
            if (readError != 0) {
                finishError(run, "Microphone read failed ($readError).")
                return
            }
            if (localSession == 0L) return

            postState(run, State.PROCESSING, "Finishing…")
            val finalJson = try {
                TinyAsrNative.nativeFinish(localSession)
            } catch (e: Throwable) {
                finishError(run, e.message ?: "Could not finish recognition.")
                return
            }
            if (run.cancelled.get()) {
                finishCancelled(run)
                return
            }
            accumulator.apply(finalJson)
            postFinal(run, accumulator.text())
        } catch (e: Throwable) {
            if (!run.cancelled.get()) finishError(run, e.message ?: "Dictation failed.")
        } finally {
            run.audioRecord = null
            runCatching { record?.release() }
            if (localSession != 0L) {
                // TinyASR sessions borrow their model; free the session before the model can be freed.
                runCatching { TinyAsrNative.nativeFreeSession(localSession) }
            }
            // A newer run may have replaced currentRun while this one was unwinding.
            if (currentRun === run) currentRun = null
            scheduleIdleUnload()
        }
    }

    private fun ensureModel(run: Run, pack: PackSpec, packFile: java.io.File, vadFile: java.io.File, paraFile: java.io.File) {
        if (modelHandle != 0L && loadedPackId == pack.id) return
        freeModel()
        postState(run, State.LOADING, "Loading ${pack.id} offline model…")
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        val handle = try {
            TinyAsrNative.nativeLoadModel(
                packFile.absolutePath,
                vadFile.absolutePath,
                if (paraFile.isFile && paraFile.length() > 0L) paraFile.absolutePath else "",
                threads,
            )
        } catch (e: Throwable) {
            throw IllegalStateException(e.message ?: "Could not load the ${pack.id} language pack.")
        }
        if (handle == 0L) throw IllegalStateException("Could not load the ${pack.id} language pack.")
        modelHandle = handle
        loadedPackId = pack.id
    }

    private fun freeModel() {
        if (modelHandle != 0L) {
            runCatching { TinyAsrNative.nativeFreeModel(modelHandle) }
            modelHandle = 0L
        }
        loadedPackId = null
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(): AudioRecord? {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) return null
        val bufferSize = maxOf(minBuffer * 2, 1600 * 2 * 4)
        val sources = intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        for (source in sources) {
            val record = try {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            } catch (_: Exception) {
                null
            } ?: continue
            if (record.state == AudioRecord.STATE_INITIALIZED) return record
            runCatching { record.release() }
        }
        return null
    }

    private fun postState(run: Run, state: State, message: String?) {
        main.post {
            if (visibleRun === run) {
                if (state == State.LISTENING || state == State.PROCESSING) activeFlag = true
                run.listener.onState(state, message)
            }
        }
    }

    private fun postPartial(run: Run, text: String) {
        main.post { if (visibleRun === run) run.listener.onPartial(text) }
    }

    private fun finishError(run: Run, message: String) {
        main.post {
            if (visibleRun === run) {
                activeFlag = false
                run.listener.onError(message)
            }
        }
    }

    private fun finishCancelled(run: Run) {
        main.post {
            if (visibleRun === run) {
                activeFlag = false
                run.listener.onCancelled()
            }
        }
    }

    private fun postFinal(run: Run, text: String) {
        main.post {
            if (visibleRun === run) {
                activeFlag = false
                run.listener.onFinal(text)
            }
        }
    }

    private fun clearIdleUnload() {
        idleUnload?.let { main.removeCallbacks(it) }
        idleUnload = null
    }

    private fun scheduleIdleUnload() {
        main.post {
            clearIdleUnload()
            val runnable = Runnable {
                idleUnload = null
                executor.execute {
                    if (currentRun == null) freeModel()
                }
            }
            idleUnload = runnable
            main.postDelayed(runnable, IDLE_UNLOAD_MS)
        }
    }

    private const val SAMPLE_RATE = 16_000
    private const val IDLE_UNLOAD_MS = 90_000L
    private const val SPEECH_RMS_THRESHOLD = 0.012f
}
