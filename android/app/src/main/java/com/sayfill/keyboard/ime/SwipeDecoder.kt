package com.sayfill.keyboard.ime

import android.content.Context
import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln

/**
 * On-device glide/swipe decoder for Sayfill's built-in QWERTY keyboard.
 *
 * The compact English frequency list in assets/glide/qwerty_en.tsv is adapted from Voice
 * Keyboard's English glide dictionary (MIT project; word counts from FrequencyWords,
 * CC BY-SA 4.0 — see assets/glide/VOICE_KEYBOARD_NOTICE.txt and CC-BY-SA-4.0.txt).
 * Decoding itself is performed locally on the device with a simple ordered shape matcher:
 * swipe points are resampled, then each dictionary word's letter order is aligned to the
 * trail while rewarding common words. No network or cloud service is involved.
 */
class SwipeDecoder private constructor(
    private val entries: List<Entry>,
    private val maxLogCount: Float,
) {
    private class Entry(val word: String, val count: Int, val logCount: Float)

    fun decode(trail: List<PointF>, centers: Map<Char, PointF>): String? {
        if (trail.size < 3 || centers.size < 26) return null
        val samples = resample(trail, SAMPLE_COUNT)
        if (samples.size < 3) return null
        val trailLength = polylineLength(samples)
        if (trailLength < 0.9f) return null

        val start = samples.first()
        val end = samples.last()
        val startLetters = centers.entries
            .filter { hypot(it.value.x - start.x, it.value.y - start.y) <= 1.2f }
            .mapTo(HashSet()) { it.key }
        val endLetters = centers.entries
            .filter { hypot(it.value.x - end.x, it.value.y - end.y) <= 1.3f }
            .mapTo(HashSet()) { it.key }
        if (startLetters.isEmpty()) centers.minByOrNull {
            hypot(it.value.x - start.x, it.value.y - start.y)
        }?.let { startLetters.add(it.key) }
        if (endLetters.isEmpty()) centers.minByOrNull {
            hypot(it.value.x - end.x, it.value.y - end.y)
        }?.let { endLetters.add(it.key) }

        val candidates = entries.asSequence().filter { entry ->
            entry.word.first() in startLetters && entry.word.last() in endLetters
        }
        return bestMatch(candidates, samples, centers, trailLength)
    }

    private fun bestMatch(
        candidates: Sequence<Entry>,
        samples: List<PointF>,
        centers: Map<Char, PointF>,
        trailLength: Float,
    ): String? {
        val m = samples.size
        val distanceCache = HashMap<Char, FloatArray>()
        fun distancesFor(ch: Char): FloatArray = distanceCache.getOrPut(ch) {
            val center = centers[ch] ?: return@getOrPut FloatArray(m) { 9f }
            FloatArray(m) { i ->
                val p = samples[i]
                hypot(p.x - center.x, p.y - center.y)
            }
        }

        var bestScore = Float.MAX_VALUE
        var bestWord: String? = null
        for (entry in candidates) {
            val word = entry.word
            val n = word.length
            if (n > 20 || word.first() !in centers || word.last() !in centers) continue
            val wordLength = wordPathLength(word, centers)
            if (wordLength < 0f) continue

            val firstCenter = centers[word[0]]!!
            val lastCenter = centers[word[n - 1]]!!
            val prev = FloatArray(m)
            val cur = FloatArray(m)
            var row = distancesFor(word[0])
            for (j in 0 until m) prev[j] = row[j] * 1.1f + j * 0.03f
            for (i in 1 until n) {
                row = distancesFor(word[i])
                var bestPrev = Float.MAX_VALUE
                for (j in 0 until m) {
                    if (prev[j] < bestPrev) bestPrev = prev[j]
                    cur[j] = if (bestPrev >= Float.MAX_VALUE / 2f) Float.MAX_VALUE else bestPrev + row[j]
                }
                for (j in 0 until m) prev[j] = cur[j]
            }
            var tailCost = Float.MAX_VALUE
            for (j in 0 until m) {
                val value = prev[j] + (m - 1 - j) * 0.03f
                if (value < tailCost) tailCost = value
            }
            if (tailCost >= Float.MAX_VALUE / 2f) continue

            val startError = hypot(samples.first().x - firstCenter.x, samples.first().y - firstCenter.y)
            val endError = hypot(samples.last().x - lastCenter.x, samples.last().y - lastCenter.y)
            val lengthError = abs(wordLength - trailLength)
            val frequencyBonus = 0.22f * (entry.logCount / maxLogCount)
            val score = tailCost * 0.55f +
                startError * 0.9f +
                endError * 0.9f +
                lengthError * 0.22f -
                frequencyBonus
            if (score < bestScore) {
                bestScore = score
                bestWord = word
            }
        }
        return bestWord
    }

    private fun wordPathLength(word: String, centers: Map<Char, PointF>): Float {
        var total = 0f
        for (i in 1 until word.length) {
            val a = centers[word[i - 1]] ?: return -1f
            val b = centers[word[i]] ?: return -1f
            total += hypot(b.x - a.x, b.y - a.y)
        }
        return total
    }

    private fun resample(trail: List<PointF>, count: Int): List<PointF> {
        val cleaned = ArrayList<PointF>(trail.size)
        for (p in trail) {
            if (cleaned.isEmpty()) {
                cleaned.add(PointF(p.x, p.y))
            } else {
                val last = cleaned.last()
                if (hypot(p.x - last.x, p.y - last.y) >= 0.04f) cleaned.add(PointF(p.x, p.y))
            }
        }
        if (cleaned.size < 2) return cleaned
        val cumulative = FloatArray(cleaned.size)
        for (i in 1 until cleaned.size) {
            val a = cleaned[i - 1]
            val b = cleaned[i]
            cumulative[i] = cumulative[i - 1] + hypot(b.x - a.x, b.y - a.y)
        }
        val total = cumulative.last()
        if (total <= 0.001f || !total.isFinite()) return emptyList()
        val result = ArrayList<PointF>(count)
        var segment = 1
        for (i in 0 until count) {
            val target = total * i / (count - 1)
            while (segment < cleaned.size - 1 && cumulative[segment] < target) segment++
            val a = cleaned[segment - 1]
            val b = cleaned[segment]
            val span = cumulative[segment] - cumulative[segment - 1]
            val t = if (span <= 0.0001f) 0f else ((target - cumulative[segment - 1]) / span).coerceIn(0f, 1f)
            result.add(PointF(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
        }
        return result
    }

    private fun polylineLength(points: List<PointF>): Float {
        var total = 0f
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            total += hypot(b.x - a.x, b.y - a.y)
        }
        return total
    }

    companion object {
        private const val SAMPLE_COUNT = 28
        private const val DICTIONARY_ASSET = "glide/qwerty_en.tsv"

        @Volatile
        private var cached: SwipeDecoder? = null

        fun load(context: Context): SwipeDecoder {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val entries = ArrayList<Entry>(12000)
                var maxLog = 1f
                try {
                    context.applicationContext.assets.open(DICTIONARY_ASSET)
                        .bufferedReader(Charsets.UTF_8)
                        .useLines { lines ->
                            for (line in lines) {
                                val separator = line.indexOf('\t')
                                if (separator <= 0) continue
                                val word = line.substring(0, separator)
                                val count = line.substring(separator + 1).toIntOrNull() ?: continue
                                if (word.length < 2 || word.length > 20 || count <= 0) continue
                                val logCount = ln(count.toFloat())
                                entries.add(Entry(word, count, logCount))
                                if (logCount > maxLog) maxLog = logCount
                            }
                        }
                } catch (_: Exception) {
                    // A missing or unreadable dictionary simply disables swipe word matching.
                }
                val decoder = SwipeDecoder(entries, maxLog)
                cached = decoder
                return decoder
            }
        }
    }
}
