package com.sayfill.keyboard.ime

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.sayfill.keyboard.MainActivity
import com.sayfill.keyboard.R
import com.sayfill.keyboard.core.DictationManager
import com.sayfill.keyboard.data.LocalNotes
import com.sayfill.keyboard.data.LocaleSpec
import com.sayfill.keyboard.data.ModelCatalog
import com.sayfill.keyboard.data.ModelDownloader
import com.sayfill.keyboard.data.ModelStorage
import com.sayfill.keyboard.data.Prefs

class SayfillImeService : InputMethodService(), DictationManager.Listener {
    private lateinit var catalog: ModelCatalog
    private lateinit var storage: ModelStorage
    private lateinit var prefs: Prefs

    private enum class Panel { VOICE, QWERTY }

    private var container: FrameLayout? = null
    private var keyboardPanel: LinearLayout? = null
    private var qwertyPanel: LinearLayout? = null
    private var languagePanel: LinearLayout? = null
    private var languageButton: Button? = null
    private var shareButton: ImageButton? = null
    private var statusTitle: TextView? = null
    private var statusSubtitle: TextView? = null
    private var micButton: ImageButton? = null
    private var undoButton: Button? = null
    private var enterButton: Button? = null
    private var qwertyView: QwertyView? = null
    private var qwertyMicButton: ImageButton? = null
    private var qwertyStatus: TextView? = null
    private var qwertyVoiceButton: Button? = null
    private var voiceThemeButton: ImageButton? = null
    private var qwertyThemeButton: ImageButton? = null
    private var bottomInset = 0
    private var currentPanel = Panel.VOICE
    private var languageReturnPanel = Panel.VOICE
    private var qwertyIdleHint: String? = null
    private var darkTheme = false

    private val backspaceRepeatHandler = Handler(Looper.getMainLooper())
    private var backspaceRepeatRunnable: Runnable? = null

    private var imeOwnsDictation = false
    private var hasComposing = false
    private var lastShown = ""
    private var lastCommitted = ""
    private var lastShareable = ""
    private var lastState = DictationManager.State.IDLE

    override fun onCreate() {
        super.onCreate()
        catalog = ModelCatalog.get(this)
        storage = ModelStorage(this)
        prefs = Prefs(this)
    }

    override fun onCreateInputView(): View {
        darkTheme = Prefs.resolveDark(this, prefs.themeMode)
        val root = buildInputView()
        showPreferredPanel()
        refreshReadyState()
        return root
    }

    private fun buildInputView(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(COLOR_BG) }
        val keyboard = buildKeyboardPanel()
        val qwerty = buildQwertyPanel()
        val languages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
            visibility = View.GONE
        }
        root.addView(keyboard, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(qwerty, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(languages, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        container = root
        keyboardPanel = keyboard
        qwertyPanel = qwerty
        languagePanel = languages
        if (swipeDecoder == null) swipeDecoder = SwipeDecoder.load(this)
        qwertyView?.swipeDecoder = swipeDecoder
        qwertyView?.setDarkTheme(darkTheme)
        // Android 15+ draws the IME edge-to-edge behind the navigation bar. Pad the content by the
        // navigation-bar inset so the action row stays tappable on gesture and 3-button devices.
        // IME windows do not always receive a non-zero navigationBars inset, so fall back to the
        // framework's navigation_bar_height resource.
        bottomInset = navigationBarHeight()
        root.setOnApplyWindowInsetsListener { _, insets ->
            val windowInset = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            val resolved = maxOf(windowInset, navigationBarHeight())
            if (resolved != bottomInset) {
                bottomInset = resolved
                applyBottomInset()
            }
            insets
        }
        root.requestApplyInsets()
        applyBottomInset()
        updateThemeButtonDescription()
        return root
    }

    private fun updateThemeButtonDescription() {
        val description = if (darkTheme) "Switch to light theme" else "Switch to dark theme"
        voiceThemeButton?.contentDescription = description
        qwertyThemeButton?.contentDescription = description
    }

    private fun toggleTheme() {
        if (imeOwnsDictation) return
        prefs.themeMode = if (darkTheme) Prefs.THEME_LIGHT else Prefs.THEME_DARK
        rebuildForTheme()
    }

    private fun rebuildForTheme() {
        val previousPanel = currentPanel
        val expected = Prefs.resolveDark(this, prefs.themeMode)
        darkTheme = expected
        val newRoot = buildInputView()
        setInputView(newRoot)
        qwertyIdleHint = null
        showPanel(previousPanel)
        refreshReadyState()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (imeOwnsDictation) return
        val expected = Prefs.resolveDark(this, prefs.themeMode)
        if (expected != darkTheme && container != null) {
            val previousPanel = currentPanel
            darkTheme = expected
            val newRoot = buildInputView()
            setInputView(newRoot)
            qwertyIdleHint = null
            showPanel(previousPanel)
            refreshReadyState()
        }
    }

    private fun navigationBarHeight(): Int {
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(48)
    }

    private var swipeDecoder: SwipeDecoder? = null

    private fun applyBottomInset() {
        keyboardPanel?.setPadding(dp(10), dp(6), dp(10), dp(8) + bottomInset)
        qwertyPanel?.setPadding(dp(8), dp(6), dp(8), dp(8) + bottomInset)
        languagePanel?.setPadding(dp(10), dp(8), dp(10), dp(8) + bottomInset)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (imeOwnsDictation) {
            DictationManager.cancel()
            imeOwnsDictation = false
        }
        lastCommitted = ""
        lastShareable = ""
        hasComposing = false
        lastShown = ""
        qwertyIdleHint = null
        lastState = DictationManager.State.IDLE
        val expectedDark = Prefs.resolveDark(this, prefs.themeMode)
        if (expectedDark != darkTheme) {
            darkTheme = expectedDark
            val newRoot = buildInputView()
            setInputView(newRoot)
        }
        showPreferredPanel()
        enterButton?.text = enterLabel(info)
        refreshReadyState()
        updateThemeButtonDescription()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        cancelBackspaceRepeat()
        if (imeOwnsDictation) {
            DictationManager.cancel()
            imeOwnsDictation = false
        }
        lastCommitted = ""
        lastShareable = ""
        hasComposing = false
        lastShown = ""
        updateShareButton()
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        if (imeOwnsDictation) {
            DictationManager.cancel()
            imeOwnsDictation = false
        }
        super.onWindowHidden()
    }

    override fun onWindowShown() {
        super.onWindowShown()
        if (!imeOwnsDictation) {
            showPreferredPanel()
            refreshReadyState()
        }
    }

    override fun onDestroy() {
        cancelBackspaceRepeat()
        if (imeOwnsDictation) {
            DictationManager.cancel()
            imeOwnsDictation = false
        }
        DictationManager.releaseModel()
        super.onDestroy()
    }

    private fun buildKeyboardPanel(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
            setPadding(dp(10), dp(6), dp(10), dp(8))
            clipToPadding = false
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Sayfill"
            setTextColor(COLOR_BRAND)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        })
        header.addView(TextView(this).apply {
            text = "VOICE"
            setTextColor(COLOR_MUTED)
            textSize = 10f
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.12f
            setPadding(dp(6), 0, 0, 0)
        })
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val language = makeChipButton("English ▾").apply {
            contentDescription = "Choose dictation language"
            setOnClickListener { showLanguagePicker() }
            maxWidth = dp(84)
        }
        languageButton = language
        header.addView(language, LinearLayout.LayoutParams(WRAP_CONTENT, dp(34)).apply { marginEnd = dp(4) })
        header.addView(makeIconChipButton(R.drawable.ic_share, "Share last dictation") { shareLastDictation() }.also {
            shareButton = it
        }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) })
        header.addView(makeIconChipButton(R.drawable.ic_keyboard, "Open QWERTY keyboard") { showQwertyPanel() }.apply {
            setOnLongClickListener {
                switchToNextKeyboard()
                true
            }
        }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) })
        header.addView(makeIconChipButton(R.drawable.ic_theme, "Toggle dark theme") { toggleTheme() }.also {
            voiceThemeButton = it
        }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(4) })
        header.addView(makeIconChipButton(R.drawable.ic_tune, "Open Sayfill app") { openMainActivity() },
            LinearLayout.LayoutParams(dp(34), dp(34)))
        root.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val mic = ImageButton(this).apply {
            setImageResource(R.drawable.ic_mic)
            imageTintList = ColorStateList.valueOf(COLOR_ON_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = circle(COLOR_BRAND)
            contentDescription = "Start voice dictation"
            setOnClickListener { handleMicClick() }
        }
        micButton = mic
        val micSize = dp(72)
        mainRow.addView(mic, LinearLayout.LayoutParams(micSize, micSize).apply { marginEnd = dp(14) })

        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "Tap to speak"
            setTextColor(COLOR_DARK)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val subtitle = TextView(this).apply {
            text = "Offline · no upload"
            setTextColor(COLOR_MUTED)
            textSize = 12f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        statusTitle = title
        statusSubtitle = subtitle
        textColumn.addView(title)
        textColumn.addView(subtitle, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) })
        mainRow.addView(textColumn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        root.addView(mainRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val undo = makeActionButton("Undo") { undoLast() }
        undoButton = undo
        actions.addView(undo, weighted(0.9f, 48))
        actions.addView(makeActionButton("Select all") { selectAllText() }, weighted(1.4f, 48))
        actions.addView(makeActionButton("Space") { commitLiteral(" ") }, weighted(1.15f, 48))
        val backspace = makeActionButton("⌫") { }.also {
            it.contentDescription = "Backspace. Hold to delete repeatedly."
            attachRepeatAction(it) { deleteBackward() }
        }
        actions.addView(backspace, weighted(0.75f, 48))
        val enter = makeActionButton(enterLabel(currentInputEditorInfo), primary = true) { performEnter() }
        enterButton = enter
        actions.addView(enter, weighted(1.2f, 48))
        root.addView(actions, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return root
    }

    private fun attachRepeatAction(view: View, action: () -> Unit) {
        // Buttons in this row are simple single-click views; handle press/repeat directly so a
        // single tap deletes once immediately and holding repeats quickly without waiting for UP.
        view.setOnClickListener(null)
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    cancelBackspaceRepeat()
                    action()
                    val runnable = object : Runnable {
                        override fun run() {
                            action()
                            backspaceRepeatHandler.postDelayed(this, 55L)
                        }
                    }
                    backspaceRepeatRunnable = runnable
                    backspaceRepeatHandler.postDelayed(runnable, 380L)
                    true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    cancelBackspaceRepeat()
                    true
                }
                else -> true
            }
        }
    }

    private fun cancelBackspaceRepeat() {
        backspaceRepeatRunnable?.let { backspaceRepeatHandler.removeCallbacks(it) }
        backspaceRepeatRunnable = null
    }

    private fun buildQwertyPanel(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
            setPadding(dp(8), dp(6), dp(8), dp(8))
            clipToPadding = false
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mic = ImageButton(this).apply {
            setImageResource(R.drawable.ic_mic)
            imageTintList = ColorStateList.valueOf(COLOR_ON_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = circle(COLOR_BRAND)
            contentDescription = "Start voice dictation"
            setOnClickListener { handleMicClick() }
        }
        qwertyMicButton = mic
        toolbar.addView(mic, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(6) })
        val status = TextView(this).apply {
            text = "English · swipe or tap"
            setTextColor(COLOR_INK)
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dp(4), 0, dp(4), 0)
            contentDescription = "Dictation language. Tap to change language."
            setOnClickListener { if (!imeOwnsDictation) showLanguagePicker() }
        }
        qwertyStatus = status
        toolbar.addView(status, LinearLayout.LayoutParams(0, dp(38), 1f))
        toolbar.addView(makeChipButton("Select all").apply {
            contentDescription = "Select all text"
            textSize = 11.5f
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { selectAllText() }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, dp(34)).apply { marginStart = dp(4) })
        val voiceButton = makeChipButton("Voice").apply {
            contentDescription = "Switch to voice-only keyboard"
            textSize = 11.5f
            maxWidth = dp(70)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { showVoicePanel() }
        }
        qwertyVoiceButton = voiceButton
        toolbar.addView(voiceButton, LinearLayout.LayoutParams(WRAP_CONTENT, dp(34)).apply { marginStart = dp(4) })
        toolbar.addView(makeIconChipButton(R.drawable.ic_theme, "Toggle dark theme") { toggleTheme() }.also {
            qwertyThemeButton = it
        }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(4) })
        root.addView(toolbar, LinearLayout.LayoutParams(MATCH_PARENT, dp(42)))

        val keys = QwertyView(this).apply {
            listener = object : QwertyView.Listener {
                override fun onChar(char: Char) {
                    currentInputConnection?.commitText(char.toString(), 1)
                    clearUndo()
                    qwertyIdleHint = null
                    refreshAutoCaps()
                    updateQwertyDictationUi()
                }
                override fun onSwipeWord(word: String) {
                    currentInputConnection?.commitText("$word ", 1)
                    clearUndo()
                    qwertyIdleHint = "Swipe typed"
                    refreshAutoCaps()
                    updateQwertyDictationUi()
                }
                override fun onBackspace() {
                    deleteBackward()
                    refreshAutoCaps()
                }
                override fun onSpace() {
                    commitLiteral(" ")
                    qwertyIdleHint = null
                    refreshAutoCaps()
                    updateQwertyDictationUi()
                }
                override fun onEnter() {
                    performEnter()
                    qwertyIdleHint = null
                    refreshAutoCaps()
                    updateQwertyDictationUi()
                }
                override fun onSelectAll() = selectAllText()
            }
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(208)).apply { topMargin = dp(4) }
        }
        qwertyView = keys
        root.addView(keys, LinearLayout.LayoutParams(MATCH_PARENT, dp(208)).apply { topMargin = dp(4) })
        return root
    }

    private fun showPreferredPanel() {
        showPanel(if (prefs.keyboardMode == Prefs.KEYBOARD_MODE_QWERTY) Panel.QWERTY else Panel.VOICE)
    }

    private fun showQwertyPanel() {
        if (prefs.keyboardMode != Prefs.KEYBOARD_MODE_QWERTY) {
            prefs.keyboardMode = Prefs.KEYBOARD_MODE_QWERTY
        }
        showPanel(Panel.QWERTY)
    }

    private fun showVoicePanel() {
        if (prefs.keyboardMode != Prefs.KEYBOARD_MODE_VOICE) {
            prefs.keyboardMode = Prefs.KEYBOARD_MODE_VOICE
        }
        showPanel(Panel.VOICE)
    }

    private fun showPanel(panel: Panel) {
        currentPanel = panel
        keyboardPanel?.visibility = if (panel == Panel.VOICE) View.VISIBLE else View.GONE
        qwertyPanel?.visibility = if (panel == Panel.QWERTY) View.VISIBLE else View.GONE
        languagePanel?.visibility = View.GONE
        if (panel == Panel.QWERTY) {
            qwertyView?.resetState()
            qwertyView?.setAutoCaps(shouldAutoCapitalize())
        }
        if (panel == Panel.VOICE && !imeOwnsDictation && qwertyIdleHint != null) {
            qwertyIdleHint = null
            refreshReadyState()
        } else {
            updateQwertyDictationUi()
        }
    }

    private fun refreshAutoCaps() {
        if (currentPanel == Panel.QWERTY) {
            qwertyView?.setAutoCaps(shouldAutoCapitalize())
        }
    }

    private fun shouldAutoCapitalize(): Boolean {
        val info = currentInputEditorInfo
        val type = info?.inputType ?: 0
        val cls = type and InputType.TYPE_MASK_CLASS
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME) return false
        if (cls == InputType.TYPE_CLASS_TEXT) {
            val variation = type and InputType.TYPE_MASK_VARIATION
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_URI
            ) return false
        }
        val ic = currentInputConnection ?: return true
        val before = ic.getTextBeforeCursor(8, 0)?.toString() ?: return true
        val trimmed = before.trimEnd(' ')
        if (trimmed.isEmpty()) return true
        val last = trimmed.last()
        return last == '.' || last == '!' || last == '?' || last == '\n' || last == '\r'
    }

    private fun showLanguagePicker() {
        if (imeOwnsDictation) {
            showInlineMessage("Stop dictation first", "Tap the microphone to stop, then change language.")
            return
        }
        val panel = languagePanel ?: return
        panel.removeAllViews()
        panel.setPadding(dp(10), dp(8), dp(10), dp(8) + bottomInset)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Choose language"
            setTextColor(COLOR_DARK)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        })
        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(makeChipButton("Close").apply {
            setOnClickListener { showPanel(languageReturnPanel) }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, dp(36)))
        panel.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        panel.addView(TextView(this).apply {
            text = "75+ languages. Downloaded packs work offline; others open Sayfill to download."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setPadding(0, dp(6), 0, dp(8))
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val selectedId = prefs.selectedLocale(catalog).id
        val ordered = catalog.locales.sortedByDescending { storage.isPackReady(catalog.packFor(it)) }
        for (locale in ordered) {
            val pack = catalog.packFor(locale)
            val installed = storage.isPackReady(pack)
            val suffix = when {
                installed && locale.id == selectedId -> "  ✓"
                installed -> ""
                else -> "  · download"
            }
            val label = if (locale.englishName.equals(locale.name, ignoreCase = true)) {
                "${locale.name}$suffix"
            } else {
                "${locale.name} — ${locale.englishName}$suffix"
            }
            val row = Button(this).apply {
                text = label
                isAllCaps = false
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                textSize = 15f
                setTextColor(if (locale.id == selectedId) COLOR_BRAND else COLOR_INK)
                typeface = Typeface.create(Typeface.DEFAULT, if (locale.id == selectedId) Typeface.BOLD else Typeface.NORMAL)
                background = rounded(
                    if (locale.id == selectedId) COLOR_SOFT else COLOR_SURFACE,
                    10f,
                    COLOR_LINE,
                    1f,
                )
                minHeight = 0
                minimumHeight = 0
                setPadding(dp(12), 0, dp(12), 0)
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(46)).apply { bottomMargin = dp(5) }
                setOnClickListener { onLocaleChosen(locale) }
            }
            list.addView(row)
        }
        scroll.addView(list, ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        panel.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, dp(250)))

        languageReturnPanel = currentPanel
        keyboardPanel?.visibility = View.GONE
        qwertyPanel?.visibility = View.GONE
        panel.visibility = View.VISIBLE
    }

    private fun onLocaleChosen(locale: LocaleSpec) {
        prefs.selectedLocaleId = locale.id
        DictationManager.releaseModel()
        showPanel(languageReturnPanel)
        lastCommitted = ""
        lastShareable = ""
        hasComposing = false
        lastShown = ""
        updateShareButton()
        val pack = catalog.packFor(locale)
        if (storage.isPackReady(pack)) {
            refreshReadyState()
        } else {
            statusTitle?.text = "Download ${locale.englishName}"
            statusSubtitle?.text = "Opening Sayfill to download this language pack…"
            openMainActivity(packId = pack.id, localeId = locale.id)
        }
    }

    private fun handleMicClick() {
        if (imeOwnsDictation) {
            if (lastState == DictationManager.State.PROCESSING) return
            DictationManager.stop()
            statusTitle?.text = "Stopping…"
            statusSubtitle?.text = "Finishing your sentence."
            return
        }
        val locale = prefs.selectedLocale(catalog)
        val pack = catalog.packFor(locale)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            showInlineMessage("Allow microphone in Sayfill", "Sayfill needs microphone access to dictate.")
            openMainActivity(requestMic = true)
            return
        }
        if (!storage.isPackReady(pack)) {
            showInlineMessage("Download ${locale.englishName}", "Open Sayfill to get the ${pack.id} language pack once.")
            openMainActivity(packId = pack.id, localeId = locale.id)
            return
        }

        lastCommitted = ""
        lastShareable = ""
        hasComposing = false
        lastShown = ""
        updateShareButton()
        imeOwnsDictation = true
        lastState = DictationManager.State.LOADING
        updateMicForState(lastState, "Starting…")
        DictationManager.start(this, catalog, locale, this, prefs.autoStopPauseMs())
    }

    private fun updateMicForState(state: DictationManager.State, message: String?) {
        when (state) {
            DictationManager.State.LOADING -> {
                setMicVisual(COLOR_BRAND, 0.75f, "Cancel loading")
                statusTitle?.text = "Loading offline engine…"
                statusSubtitle?.text = message ?: "First use loads the language model into memory."
                languageButton?.isEnabled = false
            }
            DictationManager.State.LISTENING -> {
                setMicVisual(COLOR_RECORDING, 1f, "Stop voice dictation")
                statusTitle?.text = "Listening…"
                statusSubtitle?.text = "Speak now. Tap stop when done."
                languageButton?.isEnabled = false
            }
            DictationManager.State.PROCESSING -> {
                setMicVisual(COLOR_BRAND, 0.55f, "Finishing dictation")
                micButton?.isEnabled = false
                statusTitle?.text = "Finishing…"
                statusSubtitle?.text = "Adding punctuation and final words."
                languageButton?.isEnabled = false
            }
            else -> Unit
        }
        updateQwertyDictationUi()
    }

    private fun refreshReadyState(note: String? = null) {
        val locale = prefs.selectedLocale(catalog)
        val pack = catalog.packFor(locale)
        languageButton?.text = "${locale.name} ▾"
        languageButton?.contentDescription = "Language: ${locale.englishName}. Tap to change."
        languageButton?.isEnabled = true
        lastState = DictationManager.State.IDLE
        imeOwnsDictation = false
        qwertyIdleHint = note
        if (!storage.isPackReady(pack)) {
            statusTitle?.text = "Download ${locale.englishName}"
            val size = ModelDownloader.formatMegabytes(ModelDownloader.downloadSizeBytes(catalog, storage, pack))
            val base = "Open Sayfill to get the ${pack.id} pack ($size, once)."
            statusSubtitle?.text = if (note != null) "$note · $base" else base
            setMicVisual(COLOR_BRAND, 0.55f, "Download ${locale.englishName} language pack")
        } else {
            statusTitle?.text = note ?: "Tap to speak"
            statusSubtitle?.text = if (note != null) {
                "$note · Offline · no upload"
            } else {
                "Offline · ${locale.englishName} · no upload"
            }
            setMicVisual(COLOR_BRAND, 1f, "Start voice dictation")
        }
        setUndoEnabled(lastCommitted.isNotEmpty())
        updateShareButton()
        updateQwertyDictationUi()
    }

    private fun updateQwertyDictationUi() {
        val mic = qwertyMicButton ?: return
        val status = qwertyStatus
        val keys = qwertyView
        val locale = prefs.selectedLocale(catalog)
        if (imeOwnsDictation) {
            val busy = lastState == DictationManager.State.LOADING || lastState == DictationManager.State.LISTENING
            mic.setImageResource(if (busy) R.drawable.ic_close else R.drawable.ic_mic)
            mic.imageTintList = ColorStateList.valueOf(COLOR_ON_BRAND)
            mic.background = circle(if (busy) COLOR_RECORDING else COLOR_BRAND)
            mic.alpha = if (lastState == DictationManager.State.PROCESSING) 0.6f else 1f
            mic.isEnabled = lastState != DictationManager.State.PROCESSING
            mic.contentDescription = if (busy) "Stop voice dictation" else "Start voice dictation"
            status?.text = when (lastState) {
                DictationManager.State.LOADING -> "Loading offline engine…"
                DictationManager.State.LISTENING -> "Listening… tap mic to stop"
                DictationManager.State.PROCESSING -> "Finishing…"
                else -> "Tap to speak"
            }
            status?.isClickable = false
            keys?.isEnabled = false
            keys?.alpha = 0.55f
        } else {
            mic.setImageResource(R.drawable.ic_mic)
            mic.imageTintList = ColorStateList.valueOf(COLOR_ON_BRAND)
            mic.background = circle(COLOR_BRAND)
            mic.alpha = 1f
            mic.isEnabled = true
            mic.contentDescription = "Start voice dictation"
            val hint = qwertyIdleHint
            status?.text = if (!hint.isNullOrBlank()) {
                "$hint · ${locale.englishName} ▾"
            } else {
                "${locale.englishName} · swipe or tap ▾"
            }
            status?.isClickable = true
            keys?.isEnabled = true
            keys?.alpha = 1f
        }
    }

    private fun updateShareButton() {
        val button = shareButton ?: return
        val enabled = lastShareable.isNotEmpty()
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else 0.4f
    }

    private fun shareLastDictation() {
        val text = lastShareable.trim()
        if (text.isEmpty()) {
            showInlineMessage("Nothing to share", "Dictate text first, then tap Share.")
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, "Share dictation").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(chooser) }.onFailure {
            showInlineMessage("Share unavailable", "No app found to share text.")
        }
    }

    private fun showInlineMessage(title: String, subtitle: String) {
        statusTitle?.text = title
        statusSubtitle?.text = subtitle
        qwertyIdleHint = title
        setMicVisual(COLOR_BRAND, 0.55f, title)
        languageButton?.isEnabled = true
        updateQwertyDictationUi()
    }

    private fun setMicVisual(color: Int, alpha: Float, description: String) {
        micButton?.background = circle(color)
        micButton?.imageTintList = ColorStateList.valueOf(COLOR_ON_BRAND)
        micButton?.alpha = alpha
        micButton?.isEnabled = true
        micButton?.contentDescription = description
    }

    private fun setUndoEnabled(enabled: Boolean) {
        undoButton?.isEnabled = enabled
        undoButton?.alpha = if (enabled) 1f else 0.45f
    }

    private fun clearUndo() {
        lastCommitted = ""
        setUndoEnabled(false)
    }

    private fun clearComposing() {
        val ic = currentInputConnection ?: return
        if (hasComposing) {
            ic.setComposingText("", 1)
            ic.finishComposingText()
        }
        hasComposing = false
    }

    override fun onState(state: DictationManager.State, message: String?) {
        if (!imeOwnsDictation) return
        lastState = state
        updateMicForState(state, message)
    }

    override fun onPartial(text: String) {
        if (!imeOwnsDictation) return
        val ic = currentInputConnection ?: return
        if (text == lastShown) return
        ic.setComposingText(text, 1)
        lastShown = text
        hasComposing = true
    }

    override fun onFinal(text: String) {
        if (!imeOwnsDictation) return
        val editorInfo = currentInputEditorInfo
        val sensitive = editorInfo == null || isSensitiveEditor(editorInfo)
        val saveToNotes = text.isNotBlank() && prefs.saveDictations && !sensitive
        lastShareable = if (text.isNotBlank() && !sensitive) text else ""
        val ic = currentInputConnection
        if (ic != null && text.isNotEmpty()) {
            // commitText replaces any composing text with the final, formatted transcript.
            ic.commitText(text, 1)
            lastCommitted = text
            refreshAutoCaps()
        } else if (ic != null) {
            clearComposing()
            lastCommitted = ""
        }
        if (saveToNotes) {
            // Notes are opt-in, text-only, local, and saved asynchronously. Audio is never written.
            LocalNotes.addAsync(applicationContext, text, "Keyboard")
        }
        hasComposing = false
        lastShown = ""
        imeOwnsDictation = false
        lastState = DictationManager.State.IDLE
        setUndoEnabled(lastCommitted.isNotEmpty())
        val note = when {
            text.isBlank() -> "No speech detected"
            saveToNotes -> "Inserted · saved in local Notes"
            else -> "Inserted"
        }
        refreshReadyState(note)
    }

    private fun isSensitiveEditor(info: EditorInfo): Boolean {
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) return true
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        if (inputClass == InputType.TYPE_CLASS_TEXT) {
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            ) return true
        }
        if (inputClass == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return true
        }
        return false
    }

    override fun onError(message: String) {
        if (!imeOwnsDictation) return
        clearComposing()
        lastShown = ""
        hasComposing = false
        imeOwnsDictation = false
        lastState = DictationManager.State.IDLE
        languageButton?.isEnabled = true
        micButton?.isEnabled = true
        qwertyIdleHint = "Couldn't dictate"
        setMicVisual(COLOR_BRAND, 1f, "Start voice dictation")
        setUndoEnabled(lastCommitted.isNotEmpty())
        updateShareButton()
        statusTitle?.text = "Couldn't dictate"
        statusSubtitle?.text = message
        updateQwertyDictationUi()
    }

    override fun onCancelled() {
        if (!imeOwnsDictation) return
        clearComposing()
        lastShown = ""
        hasComposing = false
        imeOwnsDictation = false
        lastState = DictationManager.State.IDLE
        setUndoEnabled(lastCommitted.isNotEmpty())
        refreshReadyState("Cancelled")
    }

    private fun undoLast() {
        val ic = currentInputConnection
        val text = lastCommitted
        if (ic == null || text.isEmpty()) {
            clearUndo()
            return
        }
        val before = ic.getTextBeforeCursor(text.length, 0)?.toString()
        if (before == text) {
            ic.deleteSurroundingText(text.length, 0)
            lastCommitted = ""
            lastShareable = ""
            setUndoEnabled(false)
            updateShareButton()
            qwertyIdleHint = "Undone"
            statusTitle?.text = "Undone"
            statusSubtitle?.text = "Offline · no upload"
        } else {
            clearUndo()
            qwertyIdleHint = "Nothing to undo"
            statusTitle?.text = "Nothing to undo"
            statusSubtitle?.text = "The text or cursor changed since the last dictation."
        }
        updateQwertyDictationUi()
    }

    private fun commitLiteral(value: String) {
        currentInputConnection?.commitText(value, 1)
        clearUndo()
    }

    private fun deleteBackward() {
        val ic = currentInputConnection ?: return
        if (hasComposing) {
            ic.finishComposingText()
            hasComposing = false
            lastShown = ""
        }
        val selected = runCatching { ic.getSelectedText(0) }.getOrNull()
        if (!selected.isNullOrEmpty()) {
            // Replace the selected range with empty text; this also handles Select all + Backspace.
            val replaced = runCatching { ic.commitText("", 1) }.getOrDefault(false)
            if (!replaced) sendDeleteKey(ic)
        } else {
            sendDeleteKey(ic)
        }
        clearUndo()
        val hadHint = qwertyIdleHint != null
        qwertyIdleHint = null
        if (hadHint && !imeOwnsDictation && currentPanel == Panel.VOICE) {
            refreshReadyState()
        } else {
            updateQwertyDictationUi()
        }
    }

    private fun sendDeleteKey(ic: InputConnection) {
        val downTime = android.os.SystemClock.uptimeMillis()
        val down = KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL, 0)
        val up = KeyEvent(downTime, downTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL, 0)
        val handled = runCatching { ic.sendKeyEvent(down) }.getOrDefault(false)
        runCatching { ic.sendKeyEvent(up) }
        if (!handled) {
            // Fallback for editors that reject injected key events.
            runCatching { ic.deleteSurroundingText(1, 0) }
        }
    }

    private fun selectAllText() {
        val ic = currentInputConnection ?: return
        if (hasComposing) {
            ic.finishComposingText()
            hasComposing = false
            lastShown = ""
        }
        val before = ic.getTextBeforeCursor(1_000_000, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(1_000_000, 0)?.toString().orEmpty()
        val totalLength = before.length + after.length
        if (totalLength == 0) {
            showInlineMessage("Nothing to select", "The text field is empty.")
            return
        }
        val handled = runCatching { ic.performContextMenuAction(android.R.id.selectAll) }.getOrDefault(false)
        if (!handled) {
            val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
            val now = android.os.SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, 0, meta)
            val up = KeyEvent(now, now + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, 0, meta)
            runCatching { ic.sendKeyEvent(down) }
            runCatching { ic.sendKeyEvent(up) }
            runCatching { ic.setSelection(0, totalLength) }
        }
        lastShown = ""
        qwertyIdleHint = "All text selected"
        statusTitle?.text = "All text selected"
        statusSubtitle?.text = "Tap Backspace to delete, or type to replace."
        updateQwertyDictationUi()
    }

    private fun performEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (info != null && !noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
        }
        clearUndo()
    }

    private fun enterLabel(info: EditorInfo?): String {
        if (info == null) return "Enter"
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "Enter"
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_DONE -> "Done"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_PREVIOUS -> "Prev"
            else -> "Enter"
        }
    }

    private fun switchToNextKeyboard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchToNextInputMethod(false)
        } else {
            getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
        }
    }

    private fun openMainActivity(requestMic: Boolean = false, packId: String? = null, localeId: String? = null) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (requestMic) putExtra(MainActivity.EXTRA_REQUEST_MIC, true)
            if (packId != null) {
                putExtra(MainActivity.EXTRA_DOWNLOAD_PACK, packId)
                if (localeId != null) putExtra(MainActivity.EXTRA_DOWNLOAD_LOCALE, localeId)
            }
        }
        runCatching { startActivity(intent) }.onFailure {
            showInlineMessage("Open Sayfill", "Tap the Sayfill app to grant access or download the language pack.")
        }
    }

    private fun makeChipButton(label: String): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 12f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(COLOR_BRAND)
        background = rounded(COLOR_SOFT, 18f, COLOR_BORDER_STRONG, 1f)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        setPadding(dp(10), 0, dp(10), 0)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        maxWidth = dp(150)
    }

    private fun makeIconChipButton(iconRes: Int, description: String, onClick: () -> Unit): ImageButton =
        ImageButton(this).apply {
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(COLOR_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = rounded(COLOR_SOFT, 18f, COLOR_BORDER_STRONG, 1f)
            contentDescription = description
            setOnClickListener { onClick() }
        }

    private fun makeActionButton(label: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (primary) COLOR_ON_BRAND else COLOR_INK)
            background = if (primary) {
                rounded(COLOR_BRAND, 12f)
            } else {
                rounded(COLOR_SURFACE, 12f, COLOR_LINE, 1f)
            }
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(4), 0, dp(4), 0)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setOnClickListener { onClick() }
        }

    private fun weighted(weight: Float, heightDp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, dp(heightDp), weight).apply {
            marginStart = dp(2)
            marginEnd = dp(2)
        }

    private fun rounded(color: Int, radiusDp: Float, strokeColor: Int? = null, strokeDp: Float = 1f): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * resources.displayMetrics.density
            setColor(color)
            if (strokeColor != null) setStroke((strokeDp * resources.displayMetrics.density).toInt().coerceAtLeast(1), strokeColor)
        }

    private fun circle(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    companion object {
        private const val MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT
    }

    private val COLOR_BRAND: Int get() = if (darkTheme) Color.parseColor("#2BB693") else Color.parseColor("#086C55")
    private val COLOR_ON_BRAND: Int get() = if (darkTheme) Color.parseColor("#04241B") else Color.WHITE
    private val COLOR_DARK: Int get() = if (darkTheme) Color.parseColor("#E8F4EF") else Color.parseColor("#103C33")
    private val COLOR_BG: Int get() = if (darkTheme) Color.parseColor("#0E1512") else Color.parseColor("#F7F8F4")
    private val COLOR_INK: Int get() = if (darkTheme) Color.parseColor("#E4F0EB") else Color.parseColor("#153E35")
    private val COLOR_MUTED: Int get() = if (darkTheme) Color.parseColor("#9DB3AA") else Color.parseColor("#63786F")
    private val COLOR_LINE: Int get() = if (darkTheme) Color.parseColor("#2E4038") else Color.parseColor("#DCE7DF")
    private val COLOR_SOFT: Int get() = if (darkTheme) Color.parseColor("#17251F") else Color.parseColor("#EAF3EC")
    private val COLOR_RECORDING: Int get() = if (darkTheme) Color.parseColor("#FF8A8A") else Color.parseColor("#B83B3B")
    private val COLOR_SURFACE: Int get() = if (darkTheme) Color.parseColor("#151F1B") else Color.WHITE
    private val COLOR_BORDER_STRONG: Int get() = if (darkTheme) Color.parseColor("#355247") else Color.parseColor("#C9DFD0")
}
