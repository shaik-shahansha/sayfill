package com.sayfill.keyboard.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

data class Note(
    val id: String,
    val text: String,
    val source: String,
    val createdAt: Long,
)

/**
 * Opt-in, on-device notes for Sayfill. Stores only transcript text in the app's private files
 * directory; it never stores audio and never uploads anything. Auto-save is off by default.
 */
object LocalNotes {
    private const val FILE_NAME = "notes.json"
    private const val MAX_NOTES = 200
    private const val MAX_TEXT_CHARS = 20_000

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "sayfill-notes").apply { isDaemon = true }
    }
    private val lock = Any()

    private fun notesFile(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    /** Fire-and-forget save used by the IME so dictation completion never blocks on disk I/O. */
    fun addAsync(context: Context, text: String, source: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val appContext = context.applicationContext
        executor.execute { addSync(appContext, clean, source) }
    }

    /** Synchronous save for user-initiated screen actions. */
    fun addNow(context: Context, text: String, source: String) {
        val clean = text.trim()
        if (clean.isNotEmpty()) addSync(context.applicationContext, clean, source)
    }

    private fun addSync(context: Context, cleanText: String, source: String) {
        synchronized(lock) {
            val notes = read(context)
            notes.add(
                0,
                Note(
                    id = UUID.randomUUID().toString(),
                    text = cleanText.take(MAX_TEXT_CHARS),
                    source = source,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            write(context, notes.take(MAX_NOTES))
        }
    }

    fun list(context: Context): List<Note> = synchronized(lock) { read(context.applicationContext) }

    fun delete(context: Context, id: String) {
        synchronized(lock) {
            val appContext = context.applicationContext
            write(appContext, read(appContext).filterNot { it.id == id })
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            val file = notesFile(context.applicationContext)
            if (file.exists()) file.delete()
        }
    }

    private fun read(context: Context): MutableList<Note> {
        val result = ArrayList<Note>()
        val file = notesFile(context)
        if (!file.isFile) return result
        try {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val text = obj.optString("text")
                if (text.isEmpty()) continue
                result.add(
                    Note(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        text = text,
                        source = obj.optString("source", "Sayfill"),
                        createdAt = obj.optLong("createdAt", 0L),
                    )
                )
            }
        } catch (_: Exception) {
            // A damaged local notes file must never break dictation or setup.
        }
        result.sortByDescending { it.createdAt }
        return result
    }

    private fun write(context: Context, notes: List<Note>) {
        val array = JSONArray()
        for (note in notes) {
            array.put(
                JSONObject()
                    .put("id", note.id)
                    .put("text", note.text)
                    .put("source", note.source)
                    .put("createdAt", note.createdAt)
            )
        }
        val file = notesFile(context)
        val temp = File(file.parentFile, "$FILE_NAME.tmp")
        try {
            temp.writeText(array.toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            if (!temp.renameTo(file)) {
                file.writeText(array.toString(), Charsets.UTF_8)
                temp.delete()
            }
        } catch (_: Exception) {
            temp.delete()
        }
    }
}
