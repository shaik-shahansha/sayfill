package com.sayfill.keyboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot

/**
 * Self-contained QWERTY key panel with tap typing, shift, symbols, hold-to-repeat
 * backspace and swipe (glide) word input. All drawing and gesture handling live here so
 * the keyboard needs no third-party UI library; swipe word matching runs locally via
 * SwipeDecoder. Swipe handling is enabled on the letter page.
 */
class QwertyView(context: Context) : View(context) {
    interface Listener {
        fun onChar(char: Char)
        fun onSwipeWord(word: String)
        fun onBackspace()
        fun onSpace()
        fun onEnter()
        fun onSelectAll()
    }

    private enum class KeyType { CHAR, SHIFT, BACKSPACE, SYMBOLS, SPACE, ENTER }

    private class KeySpec(
        val label: String,
        val type: KeyType,
        val char: Char? = null,
        val width: Float = 1f,
        val isLetter: Boolean = false,
    )

    private class Key(val spec: KeySpec, val rect: RectF)

    var listener: Listener? = null
    var swipeDecoder: SwipeDecoder? = null

    private var keys: List<Key> = emptyList()
    private var symbolsPage = false
    private var shiftOn = false
    private var keyUnit = 1f
    private var rowHeight = 1f
    private var gapX = 1f
    private var gapY = 1f

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = Color.parseColor("#D7E3DC")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val specialTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = dp(5.5f)
        color = Color.argb(155, 8, 108, 85)
    }
    private val trailDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#086C55")
    }

    private var downKey: Key? = null
    private var pressedKey: Key? = null
    private var downX = 0f
    private var downY = 0f
    private var swipeActive = false
    private var darkTheme = false
    private val trail = ArrayList<PointF>()
    private var lastHapticAt = 0L
    private var keyUnitDirty = true

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val repeatHandler = Handler(Looper.getMainLooper())
    private val backspaceRepeat = object : Runnable {
        override fun run() {
            listener?.onBackspace()
            repeatHandler.postDelayed(this, 55L)
        }
    }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "QWERTY keyboard. Swipe across letters or tap to type."
        setBackgroundColor(Color.TRANSPARENT)
    }

    fun resetState() {
        symbolsPage = false
        shiftOn = false
        repeatHandler.removeCallbacks(backspaceRepeat)
        downKey = null
        pressedKey = null
        swipeActive = false
        trail.clear()
        rebuildKeys()
    }

    /** Auto-capitalize the first letter of a field or sentence; manual Shift still overrides it. */
    fun setAutoCaps(enabled: Boolean) {
        if (shiftOn == enabled) return
        shiftOn = enabled
        rebuildKeys()
        invalidate()
    }

    fun setDarkTheme(enabled: Boolean) {
        if (darkTheme == enabled) return
        darkTheme = enabled
        invalidate()
    }

    override fun onDetachedFromWindow() {
        repeatHandler.removeCallbacks(backspaceRepeat)
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height: Int = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            MeasureSpec.getSize(heightMeasureSpec)
        } else {
            dp(208f).toInt()
        }
        setMeasuredDimension(width, height)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildKeys()
    }

    private fun letterRowSpecs(): List<List<KeySpec>> {
        fun letterKey(ch: Char) = KeySpec(
            label = if (shiftOn) ch.uppercaseChar().toString() else ch.toString(),
            type = KeyType.CHAR,
            char = ch,
            width = 1f,
            isLetter = true,
        )
        val row0 = "qwertyuiop".map { letterKey(it) }
        val row1 = "asdfghjkl".map { letterKey(it) }
        val row2 = ArrayList<KeySpec>()
        row2.add(KeySpec("⇧", KeyType.SHIFT, width = 1.5f))
        "zxcvbnm".forEach { row2.add(letterKey(it)) }
        row2.add(KeySpec("⌫", KeyType.BACKSPACE, width = 1.5f))
        val row3 = listOf(
            KeySpec("?123", KeyType.SYMBOLS, width = 1.5f),
            KeySpec(",", KeyType.CHAR, char = ',', width = 1f),
            KeySpec("space", KeyType.SPACE, width = 5f),
            KeySpec(".", KeyType.CHAR, char = '.', width = 1f),
            KeySpec("⏎", KeyType.ENTER, width = 1.5f),
        )
        return listOf(row0, row1, row2, row3)
    }

    private fun symbolRowSpecs(): List<List<KeySpec>> {
        val row0 = "1234567890".map { KeySpec(it.toString(), KeyType.CHAR, char = it, width = 1f) }
        val row1 = "@#$%&-+()/".map { KeySpec(it.toString(), KeyType.CHAR, char = it, width = 1f) }
        val row2 = ArrayList<KeySpec>()
        row2.add(KeySpec("=", KeyType.CHAR, char = '=', width = 1.5f))
        "*\"':;!?".forEach { row2.add(KeySpec(it.toString(), KeyType.CHAR, char = it, width = 1f)) }
        row2.add(KeySpec("⌫", KeyType.BACKSPACE, width = 1.5f))
        val row3 = listOf(
            KeySpec("ABC", KeyType.SYMBOLS, width = 1.5f),
            KeySpec(",", KeyType.CHAR, char = ',', width = 1f),
            KeySpec("space", KeyType.SPACE, width = 5f),
            KeySpec(".", KeyType.CHAR, char = '.', width = 1f),
            KeySpec("⏎", KeyType.ENTER, width = 1.5f),
        )
        return listOf(row0, row1, row2, row3)
    }

    private fun rebuildKeys() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) {
            keyUnitDirty = true
            return
        }
        keyUnitDirty = false
        val specs = if (symbolsPage) symbolRowSpecs() else letterRowSpecs()
        gapX = dp(5f)
        gapY = dp(6f)
        val padH = dp(4f)
        val padV = dp(5f)
        rowHeight = (h - 2f * padV - 3f * gapY) / 4f
        keyUnit = (w - 2f * padH - 9f * gapX) / 10f
        val laidOut = ArrayList<Key>()
        for ((rowIndex, row) in specs.withIndex()) {
            val totalUnits = row.sumOf { it.width.toDouble() }.toFloat()
            val rowWidth = totalUnits * keyUnit + gapX * (row.size - 1)
            var x = padH + (w - 2f * padH - rowWidth) / 2f
            val y = padV + rowIndex * (rowHeight + gapY)
            for (spec in row) {
                val keyWidth = spec.width * keyUnit
                val rect = RectF(x, y, x + keyWidth, y + rowHeight)
                laidOut.add(Key(spec, rect))
                x += keyWidth + gapX
            }
        }
        keys = laidOut
        if (!swipeActive) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (keyUnitDirty) rebuildKeys()
        val accent = Color.parseColor(if (darkTheme) "#2BB693" else "#086C55")
        val onAccent = Color.parseColor(if (darkTheme) "#04241B" else "#FFFFFF")
        val letterFill = Color.parseColor(if (darkTheme) "#1B2823" else "#FFFFFF")
        val specialFill = Color.parseColor(if (darkTheme) "#24342D" else "#DFEAE4")
        val pressedFill = Color.parseColor(if (darkTheme) "#1C5B49" else "#CFE6DB")
        val keyStroke = Color.parseColor(if (darkTheme) "#354C43" else "#D7E3DC")
        val letterColor = Color.parseColor(if (darkTheme) "#E4F0EB" else "#173F36")
        val pressedColor = Color.parseColor(if (darkTheme) "#FFFFFF" else "#086C55")
        strokePaint.color = keyStroke
        trailPaint.color = if (darkTheme) Color.argb(180, 92, 224, 181) else Color.argb(155, 8, 108, 85)
        trailDotPaint.color = Color.parseColor(if (darkTheme) "#5CE0B5" else "#086C55")
        val corner = dp(9f)
        for (key in keys) {
            val spec = key.spec
            val isPressed = key === pressedKey
            val isEnter = spec.type == KeyType.ENTER
            val isShiftActive = spec.type == KeyType.SHIFT && shiftOn
            val isSpecial = spec.type == KeyType.SHIFT ||
                spec.type == KeyType.BACKSPACE ||
                spec.type == KeyType.SYMBOLS
            val fill = when {
                isEnter || isShiftActive -> accent
                isPressed -> pressedFill
                isSpecial -> specialFill
                else -> letterFill
            }
            backgroundPaint.style = Paint.Style.FILL
            backgroundPaint.color = fill
            canvas.drawRoundRect(key.rect, corner, corner, backgroundPaint)
            if (!isEnter && !isShiftActive && !isSpecial) {
                canvas.drawRoundRect(key.rect, corner, corner, strokePaint)
            }
            val textColor = when {
                isEnter || isShiftActive -> onAccent
                isPressed -> pressedColor
                else -> letterColor
            }
            drawKeyLabel(canvas, key, textColor)
        }
        if (swipeActive && trail.size > 1) {
            val path = Path()
            path.moveTo(trail[0].x, trail[0].y)
            for (i in 1 until trail.size) path.lineTo(trail[i].x, trail[i].y)
            canvas.drawPath(path, trailPaint)
            val last = trail.last()
            canvas.drawCircle(last.x, last.y, dp(5f), trailDotPaint)
        }
    }

    private fun drawKeyLabel(canvas: Canvas, key: Key, color: Int) {
        val spec = key.spec
        val rect = key.rect
        val paint: Paint
        val textSizePx: Float
        val label = when (spec.type) {
            KeyType.SPACE -> "space"
            else -> spec.label
        }
        when (spec.type) {
            KeyType.SHIFT, KeyType.BACKSPACE, KeyType.ENTER -> {
                paint = specialTextPaint
                textSizePx = sp(19f)
            }
            KeyType.SYMBOLS -> {
                paint = specialTextPaint
                textSizePx = sp(11f)
            }
            KeyType.SPACE -> {
                paint = specialTextPaint
                textSizePx = sp(10f)
            }
            KeyType.CHAR -> {
                if (spec.isLetter) {
                    paint = textPaint
                    textSizePx = sp(19f)
                } else {
                    paint = specialTextPaint
                    textSizePx = sp(17f)
                }
            }
        }
        paint.color = if (spec.type == KeyType.SPACE) {
            Color.parseColor(if (darkTheme) "#9DB3AA" else "#7C9187")
        } else {
            color
        }
        paint.textSize = textSizePx
        val metrics = paint.fontMetrics
        val baseline = rect.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(label, rect.centerX(), baseline, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val key = findKey(event.x, event.y) ?: return false
                repeatHandler.removeCallbacks(backspaceRepeat)
                downKey = key
                pressedKey = key
                downX = event.x
                downY = event.y
                swipeActive = false
                trail.clear()
                trail.add(PointF(event.x, event.y))
                if (key.spec.type == KeyType.BACKSPACE) {
                    haptic()
                    listener?.onBackspace()
                    repeatHandler.postDelayed(backspaceRepeat, 380L)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val key = downKey ?: return true
                if (key.spec.type == KeyType.BACKSPACE) return true
                val dx = event.x - downX
                val dy = event.y - downY
                if (!swipeActive && key.spec.isLetter && hypot(dx, dy) > touchSlop) {
                    swipeActive = true
                    pressedKey = null
                    trail.clear()
                    trail.add(PointF(downX, downY))
                    appendHistorical(event)
                    trail.add(PointF(event.x, event.y))
                    invalidate()
                    return true
                }
                if (swipeActive) {
                    appendHistorical(event)
                    val last = trail.last()
                    if (hypot(event.x - last.x, event.y - last.y) >= 2f) {
                        trail.add(PointF(event.x, event.y))
                    }
                    invalidate()
                    return true
                }
                if (pressedKey != null && !key.rect.contains(event.x, event.y)) {
                    pressedKey = null
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                repeatHandler.removeCallbacks(backspaceRepeat)
                val key = downKey
                downKey = null
                if (swipeActive) {
                    val last = trail.last()
                    if (hypot(event.x - last.x, event.y - last.y) >= 1f) {
                        trail.add(PointF(event.x, event.y))
                    }
                    finishSwipe(key)
                    swipeActive = false
                    trail.clear()
                    pressedKey = null
                    invalidate()
                    return true
                }
                val tapped = pressedKey
                pressedKey = null
                if (tapped != null && tapped.spec.type != KeyType.BACKSPACE) {
                    haptic()
                    performTap(tapped)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                repeatHandler.removeCallbacks(backspaceRepeat)
                downKey = null
                pressedKey = null
                swipeActive = false
                trail.clear()
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun appendHistorical(event: MotionEvent) {
        val count = event.historySize
        if (count <= 0) return
        for (i in 0 until count) {
            val x = event.getHistoricalX(i)
            val y = event.getHistoricalY(i)
            val last = trail.lastOrNull()
            if (last == null || hypot(x - last.x, y - last.y) >= 2f) trail.add(PointF(x, y))
        }
    }

    private fun finishSwipe(key: Key?) {
        val points = trail
        if (points.size < 2) return
        val pathLength = polylineLength(points)
        if (pathLength < dp(16f)) {
            if (key != null && key.spec.isLetter) {
                haptic()
                performTap(key)
            }
            return
        }
        val decoder = swipeDecoder ?: return
        val pitchX = keyUnit + gapX
        val pitchY = rowHeight + gapY
        if (pitchX <= 0f || pitchY <= 0f) return
        val centers = HashMap<Char, PointF>()
        for (k in keys) {
            if (k.spec.isLetter && k.spec.char != null) {
                centers[k.spec.char] = PointF(k.rect.centerX() / pitchX, k.rect.centerY() / pitchY)
            }
        }
        val normalized = points.map { PointF(it.x / pitchX, it.y / pitchY) }
        val word = decoder.decode(normalized, centers)
        if (word != null) {
            haptic()
            var out = word
            if (shiftOn && out.isNotEmpty()) {
                out = out.substring(0, 1).uppercase() + out.substring(1)
                shiftOn = false
                rebuildKeys()
                invalidate()
            }
            listener?.onSwipeWord(out)
        }
    }

    private fun performTap(key: Key) {
        when (key.spec.type) {
            KeyType.CHAR -> {
                val ch = key.spec.char ?: return
                val out = if (key.spec.isLetter && shiftOn) ch.uppercaseChar() else ch
                listener?.onChar(out)
                if (key.spec.isLetter && shiftOn) {
                    shiftOn = false
                    rebuildKeys()
                }
            }
            KeyType.SHIFT -> {
                shiftOn = !shiftOn
                rebuildKeys()
            }
            KeyType.SYMBOLS -> {
                symbolsPage = !symbolsPage
                shiftOn = false
                rebuildKeys()
            }
            KeyType.SPACE -> listener?.onSpace()
            KeyType.ENTER -> listener?.onEnter()
            KeyType.BACKSPACE -> listener?.onBackspace()
        }
        invalidate()
    }

    private fun findKey(x: Float, y: Float): Key? {
        for (key in keys) if (key.rect.contains(x, y)) return key
        // Taps in a row's side gutters (for example before 'a' or after 'l' on the
        // indented row) and in small gaps between keys go to the nearest key in that row.
        val row = keys.filter { y >= it.rect.top && y <= it.rect.bottom }
        if (row.isEmpty()) return null
        return row.minByOrNull { key ->
            when {
                x < key.rect.left -> key.rect.left - x
                x > key.rect.right -> x - key.rect.right
                else -> 0f
            }
        }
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

    private fun haptic() {
        val now = System.currentTimeMillis()
        if (now - lastHapticAt < 35L) return
        lastHapticAt = now
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun dp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    )

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        value,
        resources.displayMetrics,
    )
}
