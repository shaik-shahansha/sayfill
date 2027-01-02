package com.sayfill.keyboard

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.sayfill.keyboard.core.DictationManager
import com.sayfill.keyboard.data.LocalNotes
import com.sayfill.keyboard.data.LocaleSpec
import com.sayfill.keyboard.data.ModelCatalog
import com.sayfill.keyboard.data.ModelDownloader
import com.sayfill.keyboard.data.ModelStorage
import com.sayfill.keyboard.data.Note
import com.sayfill.keyboard.data.PackSpec
import com.sayfill.keyboard.data.Prefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private enum class Tab { GENERAL, DICTATE, LANGUAGES, NOTES }

    private enum class ButtonStyle { PRIMARY, OUTLINE, SOFT }

    private class LocaleRow(
        val locale: LocaleSpec,
        val pack: PackSpec,
        val root: View,
        val button: TextView,
        val progress: ProgressBar,
    )

    private class SetupRow(
        val root: LinearLayout,
        val iconWrap: FrameLayout,
        val icon: ImageView,
        val subtitle: TextView,
        val action: TextView,
        val badge: TextView,
    )

    private class TabNavItem(
        val tab: Tab,
        val root: LinearLayout,
        val iconWrap: FrameLayout,
        val icon: ImageView,
        val label: TextView,
    )

    private lateinit var catalog: ModelCatalog
    private lateinit var storage: ModelStorage
    private lateinit var prefs: Prefs

    private lateinit var topBar: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var contentHost: FrameLayout
    private val tabViews = HashMap<Tab, View>()
    private val tabNav = ArrayList<TabNavItem>()
    private var currentTab = Tab.GENERAL

    // General tab
    private var micRow: SetupRow? = null
    private var enableRow: SetupRow? = null
    private var defaultRow: SetupRow? = null
    private var keyboardHint: TextView? = null
    private var setupPackStatus: TextView? = null
    private var testLanguageChip: TextView? = null
    private var testEdit: EditText? = null
    private var testToggle: TextView? = null
    private var testStatus: TextView? = null
    private var testShareButton: TextView? = null
    private var testSaveButton: TextView? = null
    private var testClearButton: TextView? = null
    private var savedTestText: String = ""
    private var modeVoiceButton: TextView? = null
    private var modeQwertyButton: TextView? = null
    private var themeSystemButton: TextView? = null
    private var themeLightButton: TextView? = null
    private var themeDarkButton: TextView? = null
    private var autoStopSwitch: Switch? = null
    private var autoStop2Button: TextView? = null
    private var autoStop3Button: TextView? = null
    private var autoStop5Button: TextView? = null
    private var isDark = false

    // Languages tab
    private var languageSearch: EditText? = null
    private var searchClearButton: ImageView? = null
    private var languageListContainer: LinearLayout? = null
    private var languageEmptyText: TextView? = null
    private var storageInfo: TextView? = null
    private var removeAllButton: TextView? = null
    private val localeRows = ArrayList<LocaleRow>()
    private val localeRowsById = HashMap<String, LocaleRow>()
    private val rowsByPack = HashMap<String, MutableList<LocaleRow>>()
    private val packReady = HashMap<String, Boolean>()
    private var storageBaseSummary = ""

    // Notes tab
    private var autoSaveSwitch: Switch? = null
    private var saveLastNoteButton: TextView? = null
    private var notesTitle: TextView? = null
    private var shareAllNotesButton: TextView? = null
    private var clearNotesButton: TextView? = null
    private var notesList: LinearLayout? = null

    private val refreshHandler = Handler(Looper.getMainLooper())
    private val delayedSetupRefresh = Runnable { refreshSetupStatus() }

    private var testOwnsDictation = false
    private var pendingStartAfterPermission = false
    private var pendingStartAfterDownload = false
    private var downloadingPackId: String? = null
    private var downloadingPercent = -1
    private var downloadingLabel = ""

    private val bgSelected by lazy { rounded(COLOR_BRAND, 11f) }
    private val bgReady by lazy { rippleBg(COLOR_SOFT, 11f, COLOR_BORDER_STRONG) }
    private val bgDownloading by lazy { rounded(COLOR_SOFT, 11f, COLOR_LINE) }
    private val bgNotInstalled by lazy { rippleBg(COLOR_SURFACE, 11f, COLOR_LINE) }

    private val testListener = object : DictationManager.Listener {
        override fun onState(state: DictationManager.State, message: String?) {
            if (!testOwnsDictation) return
            updateTestButton(state)
            when (state) {
                DictationManager.State.LOADING -> testStatus?.text = message ?: "Preparing offline engine…"
                DictationManager.State.LISTENING -> testStatus?.text = "Listening — tap Stop when done."
                DictationManager.State.PROCESSING -> testStatus?.text = "Finishing…"
                else -> Unit
            }
        }

        override fun onPartial(text: String) {
            if (!testOwnsDictation) return
            testEdit?.setText(text)
            testEdit?.setSelection(text.length)
        }

        override fun onFinal(text: String) {
            if (!testOwnsDictation) return
            testOwnsDictation = false
            testEdit?.setText(text)
            testEdit?.setSelection(text.length)
            val clean = text.trim()
            if (clean.isNotEmpty() && prefs.saveDictations) {
                LocalNotes.addNow(applicationContext, clean, "Test pad")
                savedTestText = clean
                testStatus?.text = "Done · saved in local Notes on this device."
            } else {
                savedTestText = ""
                testStatus?.text = when {
                    text.isBlank() -> "No speech detected. Try again."
                    else -> "Done · on-device · nothing uploaded."
                }
            }
            updateTestButton(DictationManager.State.IDLE)
            refreshTestActionButtons()
            refreshNotes()
        }

        override fun onError(message: String) {
            if (!testOwnsDictation) return
            testOwnsDictation = false
            testStatus?.text = message
            updateTestButton(DictationManager.State.IDLE)
            refreshTestActionButtons()
        }

        override fun onCancelled() {
            if (!testOwnsDictation) return
            testOwnsDictation = false
            testStatus?.text = "Cancelled."
            updateTestButton(DictationManager.State.IDLE)
            refreshTestActionButtons()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = ModelCatalog.get(this)
        storage = ModelStorage(this)
        prefs = Prefs(this)
        isDark = Prefs.resolveDark(this, prefs.themeMode)
        buildUi()
        applySystemBars()
        refreshAll()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (Prefs.resolveDark(this, prefs.themeMode) != isDark) {
            recreate()
            return
        }
        refreshAll()
        refreshHandler.removeCallbacks(delayedSetupRefresh)
        refreshHandler.postDelayed(delayedSetupRefresh, 600)
    }

    override fun onPause() {
        refreshHandler.removeCallbacks(delayedSetupRefresh)
        if (testOwnsDictation) {
            DictationManager.cancel()
            testOwnsDictation = false
            updateTestButton(DictationManager.State.IDLE)
        }
        super.onPause()
    }

    override fun onDestroy() {
        refreshHandler.removeCallbacks(delayedSetupRefresh)
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_REQUEST_MIC, false)) {
            intent.removeExtra(EXTRA_REQUEST_MIC)
            if (!hasMicPermission()) requestMicPermission()
        }
        val packId = intent.getStringExtra(EXTRA_DOWNLOAD_PACK)
        if (!packId.isNullOrBlank()) {
            val localeId = intent.getStringExtra(EXTRA_DOWNLOAD_LOCALE)
            intent.removeExtra(EXTRA_DOWNLOAD_PACK)
            intent.removeExtra(EXTRA_DOWNLOAD_LOCALE)
            val pack = catalog.packs[packId]
            val locale = localeId?.let { catalog.locale(it) } ?: catalog.localesForPack(packId).firstOrNull()
            if (pack != null && locale != null) {
                selectTab(Tab.LANGUAGES)
                if (storage.isPackReady(pack)) {
                    prefs.selectedLocaleId = locale.id
                    DictationManager.releaseModel()
                    Toast.makeText(this, "${locale.englishName} is ready offline.", Toast.LENGTH_SHORT).show()
                    refreshAll()
                } else {
                    startDownload(pack, locale, autoStartTest = false)
                }
            }
        }
    }

    // ---------------------------------------------------------------- root / navigation

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
        }
        topBar = buildTopBar()
        val topDivider = View(this).apply { setBackgroundColor(COLOR_LINE) }
        contentHost = FrameLayout(this).apply { setBackgroundColor(COLOR_BG) }
        val bottomDivider = View(this).apply { setBackgroundColor(COLOR_LINE) }
        bottomBar = buildBottomBar()

        root.addView(topBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(topDivider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
        root.addView(contentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(bottomDivider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
        root.addView(bottomBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val general = buildGeneralTab()
        val dictate = buildDictateTab()
        val languages = buildLanguagesTab()
        val notes = buildNotesTab()
        tabViews[Tab.GENERAL] = general
        tabViews[Tab.DICTATE] = dictate
        tabViews[Tab.LANGUAGES] = languages
        tabViews[Tab.NOTES] = notes
        contentHost.addView(general, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        contentHost.addView(dictate, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        contentHost.addView(languages, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        contentHost.addView(notes, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        root.setOnApplyWindowInsetsListener { _, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                top = insets.getInsets(WindowInsets.Type.statusBars()).top
                bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                bottom = insets.systemWindowInsetBottom
            }
            topBar.setPadding(dp(16), dp(8) + top, dp(6), dp(8))
            bottomBar.setPadding(dp(6), dp(6), dp(6), dp(6) + bottom)
            insets
        }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.requestApplyInsets()
            }
            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        setContentView(root)
        selectTab(Tab.GENERAL)
        root.requestApplyInsets()
        root.post { root.requestApplyInsets() }
    }

    private fun buildTopBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(16), dp(8), dp(6), dp(8))
        }
        val logo = FrameLayout(this).apply {
            background = rounded(COLOR_BRAND, 12f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        }
        logo.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_mic)
            imageTintList = ColorStateList.valueOf(COLOR_ON_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        })
        bar.addView(logo)
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleBox.addView(TextView(this).apply {
            text = "Sayfill Keyboard"
            setTextColor(COLOR_DARK)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
        })
        titleBox.addView(TextView(this).apply {
            text = "Voice typing, on-device"
            setTextColor(COLOR_MUTED)
            textSize = 11.5f
            setPadding(0, dp(1), 0, 0)
            includeFontPadding = false
        })
        bar.addView(titleBox)
        bar.addView(iconButton(R.drawable.ic_shield, COLOR_BRAND, "Privacy and about", 40) { showPrivacyDialog() })
        return bar
    }

    private fun buildBottomBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            elevation = dp(8).toFloat()
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        bar.addView(buildTabNavItem(Tab.GENERAL, R.drawable.ic_tune, "General"))
        bar.addView(buildTabNavItem(Tab.DICTATE, R.drawable.ic_mic, "Dictate"))
        bar.addView(buildTabNavItem(Tab.LANGUAGES, R.drawable.ic_globe, "Languages"))
        bar.addView(buildTabNavItem(Tab.NOTES, R.drawable.ic_notes, "Notes"))
        return bar
    }

    private fun buildTabNavItem(tab: Tab, iconRes: Int, text: String): LinearLayout {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(60), 1f)
            isClickable = true
            isFocusable = true
            contentDescription = "$text tab"
            background = rippleBg(Color.TRANSPARENT, 16f)
            setOnClickListener { selectTab(tab) }
        }
        val iconWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(28))
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        iconWrap.addView(icon)
        val label = TextView(this).apply {
            this.text = text
            textSize = 11.5f
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(0, dp(3), 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        item.addView(iconWrap)
        item.addView(label)
        tabNav.add(TabNavItem(tab, item, iconWrap, icon, label))
        return item
    }

    private fun selectTab(tab: Tab) {
        currentTab = tab
        for ((t, view) in tabViews) view.visibility = if (t == tab) View.VISIBLE else View.GONE
        for (item in tabNav) {
            val selected = item.tab == tab
            item.root.isSelected = selected
            item.iconWrap.background = if (selected) rounded(COLOR_SOFT, 14f) else null
            item.icon.imageTintList = ColorStateList.valueOf(if (selected) COLOR_BRAND else COLOR_MUTED)
            item.label.setTextColor(if (selected) COLOR_BRAND else COLOR_MUTED)
            item.label.setTypeface(item.label.typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
        }
        if (tab == Tab.NOTES) refreshNotes()
        if (tab == Tab.DICTATE) refreshTestActionButtons()
        if (tab != Tab.DICTATE) {
            currentFocus?.let { view ->
                (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.hideSoftInputFromWindow(view.windowToken, 0)
            }
        }
    }

    private fun screenHeader(title: String, subtitle: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, dp(12))
        addView(TextView(this@MainActivity).apply {
            text = title
            setTextColor(COLOR_DARK)
            textSize = 25f
            setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
        })
        addView(TextView(this@MainActivity).apply {
            text = subtitle
            setTextColor(COLOR_MUTED)
            textSize = 13.5f
            setLineSpacing(0f, 1.15f)
            setPadding(0, dp(4), 0, 0)
        })
    }

    // ---------------------------------------------------------------- General tab

    private fun buildGeneralTab(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(COLOR_BG)
            isFillViewport = true
            clipToPadding = false
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(28))
        }
        scroll.addView(col, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        col.addView(screenHeader("General", "Set Sayfill as your default keyboard, then speak or type in any app."))
        col.addView(buildSetupCard())
        col.addView(buildKeyboardModeCard())
        col.addView(buildThemeCard())
        col.addView(buildAutoStopCard())
        col.addView(buildPrivacyMiniCard())
        return scroll
    }

    // ---------------------------------------------------------------- Dictate tab

    private fun buildDictateTab(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(COLOR_BG)
            isFillViewport = true
            clipToPadding = false
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(28))
        }
        scroll.addView(col, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        col.addView(screenHeader("Dictate", "Try dictation here first. Nothing is uploaded or stored."))
        col.addView(buildTestCard())
        return scroll
    }

    private fun buildKeyboardModeCard(): View {
        val card = card()
        card.addView(TextView(this).apply {
            text = "Keyboard layout"
            setTextColor(COLOR_DARK)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = "Choose how Sayfill opens. You can still switch layouts inside the keyboard."
            setTextColor(COLOR_MUTED)
            textSize = 12.5f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(3), 0, 0)
        })
        val segment = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(COLOR_SEGMENT_TRACK, 13f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val voice = TextView(this).apply {
            text = "Voice"
            gravity = Gravity.CENTER
            textSize = 13.5f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            setOnClickListener { setKeyboardMode(Prefs.KEYBOARD_MODE_VOICE) }
        }
        val qwerty = TextView(this).apply {
            text = "QWERTY + swipe"
            gravity = Gravity.CENTER
            textSize = 13.5f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            setOnClickListener { setKeyboardMode(Prefs.KEYBOARD_MODE_QWERTY) }
        }
        modeVoiceButton = voice
        modeQwertyButton = qwerty
        segment.addView(voice, LinearLayout.LayoutParams(0, dp(38), 1f))
        segment.addView(qwerty, LinearLayout.LayoutParams(0, dp(38), 1f))
        card.addView(segment, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(10) })
        card.addView(TextView(this).apply {
            text = "Voice opens the big microphone panel. QWERTY opens full keys with swipe typing and a small voice button. Takes effect next time the keyboard opens."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(8), 0, 0)
        })
        return card
    }

    private fun buildThemeCard(): View {
        val card = card()
        card.addView(TextView(this).apply {
            text = "Theme"
            setTextColor(COLOR_DARK)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = "Choose how Sayfill and the keyboard look. System follows your phone's light or dark mode."
            setTextColor(COLOR_MUTED)
            textSize = 12.5f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(3), 0, 0)
        })
        val segment = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(COLOR_SEGMENT_TRACK, 13f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        fun segmentButton(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 13.5f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            setOnClickListener { onClick() }
        }
        val system = segmentButton("System") { setThemeMode(Prefs.THEME_SYSTEM) }
        val light = segmentButton("Light") { setThemeMode(Prefs.THEME_LIGHT) }
        val dark = segmentButton("Dark") { setThemeMode(Prefs.THEME_DARK) }
        themeSystemButton = system
        themeLightButton = light
        themeDarkButton = dark
        segment.addView(system, LinearLayout.LayoutParams(0, dp(38), 1f))
        segment.addView(light, LinearLayout.LayoutParams(0, dp(38), 1f))
        segment.addView(dark, LinearLayout.LayoutParams(0, dp(38), 1f))
        card.addView(segment, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(10) })
        card.addView(TextView(this).apply {
            text = "The keyboard header has a quick theme toggle. Picking Light or Dark there overrides System until you choose System again."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(8), 0, 0)
        })
        return card
    }

    private fun buildAutoStopCard(): View {
        val card = card()
        card.addView(TextView(this).apply {
            text = "Auto-stop after pause"
            setTextColor(COLOR_DARK)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = "Finish dictation automatically when you stop speaking and pause. Your text is kept and inserted just like tapping Stop."
            setTextColor(COLOR_MUTED)
            textSize = 12.5f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(3), 0, 0)
        })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labelCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        labelCol.addView(TextView(this).apply {
            text = "Auto-stop after a long pause"
            setTextColor(COLOR_INK)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
        })
        labelCol.addView(TextView(this).apply {
            text = "Applies to the keyboard voice panel and the Dictate test pad."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.1f)
            setPadding(0, dp(2), dp(8), 0)
        })
        row.addView(labelCol)
        val toggle = Switch(this).apply {
            showText = false
            isChecked = prefs.autoStopEnabled
            thumbTintList = ColorStateList.valueOf(if (isChecked) COLOR_BRAND else COLOR_SWITCH_THUMB_OFF)
            trackTintList = ColorStateList.valueOf(if (isChecked) COLOR_SWITCH_TRACK_ON else COLOR_SWITCH_TRACK_OFF)
            setOnCheckedChangeListener { _, checked ->
                prefs.autoStopEnabled = checked
                thumbTintList = ColorStateList.valueOf(if (checked) COLOR_BRAND else COLOR_SWITCH_THUMB_OFF)
                trackTintList = ColorStateList.valueOf(if (checked) COLOR_SWITCH_TRACK_ON else COLOR_SWITCH_TRACK_OFF)
                refreshAutoStopButtons()
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Auto-stop on: dictation finishes after ${prefs.autoStopSeconds} seconds of silence." else "Auto-stop off: tap Stop to finish dictation.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        autoStopSwitch = toggle
        row.addView(toggle)
        card.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

        val segment = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(COLOR_SEGMENT_TRACK, 13f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        fun durationButton(seconds: Int): TextView = TextView(this).apply {
            text = "${seconds}s"
            gravity = Gravity.CENTER
            textSize = 13.5f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            isClickable = true
            isFocusable = true
            includeFontPadding = false
            setOnClickListener {
                prefs.autoStopSeconds = seconds
                prefs.autoStopEnabled = true
                autoStopSwitch?.isChecked = true
                refreshAutoStopButtons()
                Toast.makeText(this@MainActivity, "Auto-stop after $seconds seconds of silence.", Toast.LENGTH_SHORT).show()
            }
        }
        val two = durationButton(2)
        val three = durationButton(3)
        val five = durationButton(5)
        autoStop2Button = two
        autoStop3Button = three
        autoStop5Button = five
        segment.addView(two, LinearLayout.LayoutParams(0, dp(38), 1f))
        segment.addView(three, LinearLayout.LayoutParams(0, dp(38), 1f))
        segment.addView(five, LinearLayout.LayoutParams(0, dp(38), 1f))
        card.addView(segment, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(10) })
        card.addView(TextView(this).apply {
            text = "Choose how long Sayfill waits after your last spoken words before finishing automatically."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(8), 0, 0)
        })
        return card
    }

    private fun refreshAutoStopButtons() {
        val enabled = prefs.autoStopEnabled
        val seconds = prefs.autoStopSeconds
        fun style(button: TextView?, sec: Int) {
            button ?: return
            val selected = enabled && seconds == sec
            button.background = if (selected) rippleBg(COLOR_BRAND, 11f, rippleColor = Color.argb(70, 255, 255, 255)) else rippleBg(Color.TRANSPARENT, 11f)
            button.setTextColor(if (selected) COLOR_ON_BRAND else COLOR_INK)
            button.alpha = if (enabled) 1f else 0.45f
            button.isEnabled = enabled
        }
        style(autoStop2Button, 2)
        style(autoStop3Button, 3)
        style(autoStop5Button, 5)
    }

    private fun setThemeMode(mode: String) {
        if (prefs.themeMode == mode) return
        prefs.themeMode = mode
        recreate()
    }

    private fun refreshThemeButtons() {
        val mode = prefs.themeMode
        fun style(button: TextView?, selected: Boolean) {
            button ?: return
            button.background = if (selected) rippleBg(COLOR_BRAND, 11f, rippleColor = Color.argb(70, 255, 255, 255)) else rippleBg(Color.TRANSPARENT, 11f)
            button.setTextColor(if (selected) COLOR_ON_BRAND else COLOR_INK)
        }
        style(themeSystemButton, mode == Prefs.THEME_SYSTEM)
        style(themeLightButton, mode == Prefs.THEME_LIGHT)
        style(themeDarkButton, mode == Prefs.THEME_DARK)
    }

    private fun applySystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val appearance = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (isDark) 0 else appearance, appearance)
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = Color.TRANSPARENT
                window.navigationBarColor = Color.TRANSPARENT
            }
        } else {
            @Suppress("DEPRECATION")
            val flags = window.decorView.systemUiVisibility
            @Suppress("DEPRECATION")
            val lightFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (isDark) flags and lightFlags.inv() else flags or lightFlags
        }
        window.setBackgroundDrawable(ColorDrawable(COLOR_SURFACE))
    }

    private fun setKeyboardMode(mode: String) {
        prefs.keyboardMode = mode
        refreshKeyboardModeButtons()
        Toast.makeText(
            this,
            if (mode == Prefs.KEYBOARD_MODE_QWERTY) {
                "QWERTY is the default keyboard layout next time it opens."
            } else {
                "Voice is the default keyboard layout next time it opens."
            },
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun refreshKeyboardModeButtons() {
        val qwerty = prefs.keyboardMode == Prefs.KEYBOARD_MODE_QWERTY
        modeVoiceButton?.let { button ->
            val selected = !qwerty
            button.background = if (selected) rippleBg(COLOR_BRAND, 11f, rippleColor = Color.argb(70, 255, 255, 255)) else rippleBg(Color.TRANSPARENT, 11f)
            button.setTextColor(if (selected) COLOR_ON_BRAND else COLOR_INK)
        }
        modeQwertyButton?.let { button ->
            button.background = if (qwerty) rippleBg(COLOR_BRAND, 11f, rippleColor = Color.argb(70, 255, 255, 255)) else rippleBg(Color.TRANSPARENT, 11f)
            button.setTextColor(if (qwerty) COLOR_ON_BRAND else COLOR_INK)
        }
    }

    private fun buildSetupCard(): View {
        val card = card()
        card.addView(TextView(this).apply {
            text = "Get started"
            setTextColor(COLOR_DARK)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(2))
        })
        card.addView(TextView(this).apply {
            text = "Sayfill needs to be your default keyboard to replace your keyboard in other apps."
            setTextColor(COLOR_MUTED)
            textSize = 12.5f
            setLineSpacing(0f, 1.12f)
            setPadding(0, 0, 0, dp(2))
        })

        val mic = setupRow(
            R.drawable.ic_mic,
            "Microphone",
            "Used only while you dictate",
            "Allow",
            "Allowed ✓",
        ) { if (!hasMicPermission()) requestMicPermission() }
        micRow = mic
        card.addView(mic.root)
        card.addView(insetDivider())

        val enable = setupRow(
            R.drawable.ic_keyboard,
            "Enable Sayfill Keyboard",
            "Turn it on in Android keyboard settings",
            "Enable",
            "Enabled ✓",
        ) { openKeyboardSettings() }
        enableRow = enable
        card.addView(enable.root)
        card.addView(insetDivider())

        val default = setupRow(
            R.drawable.ic_check,
            "Set Sayfill as default keyboard",
            "Required to type with your voice in other apps",
            "Choose",
            "Default ✓",
        ) { showKeyboardPicker() }
        defaultRow = default
        card.addView(default.root)

        keyboardHint = TextView(this).apply {
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.12f)
            setPadding(dp(50), 0, 0, dp(8))
        }
        card.addView(keyboardHint)
        card.addView(insetDivider())

        val packRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(11), 0, dp(2))
        }
        packRow.addView(iconTile(R.drawable.ic_globe))
        val packTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        packTexts.addView(TextView(this).apply {
            text = "Language pack"
            setTextColor(COLOR_INK)
            textSize = 14.5f
            setTypeface(typeface, Typeface.BOLD)
        })
        val packStatus = TextView(this).apply {
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.1f)
            setPadding(0, dp(2), 0, 0)
        }
        setupPackStatus = packStatus
        packTexts.addView(packStatus)
        packRow.addView(packTexts)
        packRow.addView(
            compactButton("Manage", R.drawable.ic_arrow_right, COLOR_BRAND) { selectTab(Tab.LANGUAGES) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)),
        )
        card.addView(packRow)
        return card
    }

    private fun setupRow(
        iconRes: Int,
        titleText: String,
        subtitleText: String,
        actionText: String,
        badgeText: String,
        onClick: () -> Unit,
    ): SetupRow {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(11), 0, dp(11))
        }
        val iconWrap = FrameLayout(this).apply {
            background = circle(COLOR_SOFT)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) }
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(COLOR_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(9), dp(9), dp(9), dp(9))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        iconWrap.addView(icon)
        root.addView(iconWrap)
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = titleText
            setTextColor(COLOR_INK)
            textSize = 14.5f
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 2
        })
        val subtitle = TextView(this).apply {
            text = subtitleText
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.1f)
            maxLines = 3
            setPadding(0, dp(2), 0, 0)
        }
        texts.addView(subtitle)
        root.addView(texts)
        val action = compactButton(actionText, null, COLOR_BRAND) { onClick() }
        val badge = TextView(this).apply {
            text = badgeText
            setTextColor(COLOR_BRAND)
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(COLOR_SOFT, 15f, COLOR_BORDER_STRONG, 1f)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            maxLines = 1
            includeFontPadding = false
        }
        root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)).apply { marginStart = dp(8) })
        root.addView(badge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) })
        return SetupRow(root, iconWrap, icon, subtitle, action, badge)
    }

    private fun applySetupRowState(row: SetupRow, done: Boolean, actionEnabled: Boolean = true) {
        row.action.visibility = if (done) View.GONE else View.VISIBLE
        row.badge.visibility = if (done) View.VISIBLE else View.GONE
        row.iconWrap.background = circle(if (done) COLOR_BRAND else COLOR_SOFT)
        row.icon.imageTintList = ColorStateList.valueOf(if (done) COLOR_ON_BRAND else COLOR_BRAND)
        setButtonEnabled(row.action, actionEnabled)
    }

    private fun buildTestCard(): View {
        val card = card()
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = "Try dictation"
            setTextColor(COLOR_DARK)
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val chip = TextView(this).apply {
            text = "English ▾"
            setTextColor(COLOR_BRAND)
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            background = rippleBg(COLOR_SOFT, 16f, COLOR_BORDER_STRONG)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(160)
            includeFontPadding = false
            setOnClickListener { selectTab(Tab.LANGUAGES) }
        }
        testLanguageChip = chip
        head.addView(chip)
        card.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val edit = EditText(this).apply {
            hint = "Tap Start speaking and your words will appear here…"
            setHintTextColor(COLOR_MUTED)
            setTextColor(COLOR_INK)
            textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity = Gravity.TOP or Gravity.START
            setMinLines(3)
            maxLines = 6
            setHorizontallyScrolling(false)
            isVerticalScrollBarEnabled = true
            background = rounded(COLOR_SURFACE_ALT, 14f, COLOR_LINE, 1f)
            setPadding(dp(13), dp(11), dp(13), dp(11))
        }
        testEdit = edit
        edit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                refreshTestActionButtons()
            }
        })
        card.addView(edit, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

        val toggle = makeButton("Start speaking", R.drawable.ic_mic, ButtonStyle.PRIMARY, iconTint = COLOR_ON_BRAND, textSizeSp = 15f)
        testToggle = toggle
        toggle.setOnClickListener { onTestToggle() }
        card.addView(toggle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(12) })

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val share = makeButton("Share", R.drawable.ic_share, ButtonStyle.OUTLINE, iconTint = COLOR_BRAND)
        val save = makeButton("Save note", R.drawable.ic_save, ButtonStyle.OUTLINE, iconTint = COLOR_BRAND)
        val clear = makeButton("Clear", R.drawable.ic_close, ButtonStyle.OUTLINE, iconTint = COLOR_MUTED)
        testShareButton = share
        testSaveButton = save
        testClearButton = clear
        share.setOnClickListener { shareText("Sayfill dictation", currentTestText()) }
        save.setOnClickListener { saveTestResultToNotes() }
        clear.setOnClickListener {
            testEdit?.setText("")
            savedTestText = ""
            testStatus?.text = "Tap Start and speak. Nothing is uploaded or stored."
            refreshTestActionButtons()
        }
        actions.addView(share, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(4) })
        actions.addView(save, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        actions.addView(clear, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(4) })
        card.addView(actions, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

        testStatus = TextView(this).apply {
            text = "Tap Start and speak. Nothing is uploaded or stored."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(9), 0, 0)
        }
        testStatus?.let { card.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
        return card
    }

    private fun buildPrivacyMiniCard(): View {
        val card = card()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(iconTile(R.drawable.ic_shield))
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = "Private by design"
            setTextColor(COLOR_INK)
            textSize = 14.5f
            setTypeface(typeface, Typeface.BOLD)
        })
        texts.addView(TextView(this).apply {
            text = "Audio stays on this device. No recordings, no uploads."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.1f)
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(texts)
        row.addView(
            compactButton("Details", null, COLOR_BRAND) { showPrivacyDialog() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)),
        )
        card.addView(row)
        return card
    }

    private fun currentTestText(): String = testEdit?.text?.toString()?.trim().orEmpty()

    private fun refreshTestActionButtons() {
        val text = currentTestText()
        val busy = testOwnsDictation
        testShareButton?.let { setButtonEnabled(it, !busy && text.isNotEmpty()) }
        testSaveButton?.let { setButtonEnabled(it, !busy && text.isNotEmpty() && text != savedTestText) }
        testClearButton?.let { setButtonEnabled(it, !busy && text.isNotEmpty()) }
        saveLastNoteButton?.let { setButtonEnabled(it, !busy && text.isNotEmpty()) }
    }

    private fun onTestToggle() {
        if (testOwnsDictation) {
            DictationManager.stop()
            testStatus?.text = "Stopping…"
            return
        }
        startTest()
    }

    private fun startTest() {
        if (DictationManager.isActive()) return
        if (!hasMicPermission()) {
            pendingStartAfterPermission = true
            requestMicPermission()
            return
        }
        val locale = prefs.selectedLocale(catalog)
        val pack = catalog.packFor(locale)
        if (downloadingPackId != null) {
            testStatus?.text = "Downloading ${downloadingLabel}… try again when it finishes."
            return
        }
        if (!storage.isPackReady(pack)) {
            pendingStartAfterDownload = true
            testStatus?.text = "Downloading ${locale.englishName} pack for the first test…"
            startDownload(pack, locale, autoStartTest = true)
            return
        }
        testOwnsDictation = true
        savedTestText = ""
        testEdit?.setText("")
        testStatus?.text = "Preparing offline engine…"
        updateTestButton(DictationManager.State.LOADING)
        DictationManager.start(this, catalog, locale, testListener, prefs.autoStopPauseMs())
    }

    private fun updateTestButton(state: DictationManager.State) {
        val toggle = testToggle ?: return
        val busy = state == DictationManager.State.LOADING || state == DictationManager.State.LISTENING
        toggle.isEnabled = state != DictationManager.State.PROCESSING
        toggle.alpha = if (state == DictationManager.State.PROCESSING) 0.65f else 1f
        toggle.text = when (state) {
            DictationManager.State.LOADING, DictationManager.State.LISTENING -> "Stop"
            DictationManager.State.PROCESSING -> "Finishing…"
            else -> "Start speaking"
        }
        toggle.background = if (busy) {
            rippleBg(COLOR_RED, 13f, rippleColor = Color.argb(70, 255, 255, 255))
        } else {
            rippleBg(COLOR_BRAND, 13f, rippleColor = Color.argb(70, 255, 255, 255))
        }
        toggle.setTextColor(COLOR_ON_BRAND)
        setCompoundDrawables(toggle, iconDrawable(if (busy) R.drawable.ic_close else R.drawable.ic_mic, COLOR_ON_BRAND, 18))
        refreshTestActionButtons()
    }

    private fun saveTestResultToNotes() {
        val text = currentTestText()
        if (text.isEmpty()) {
            Toast.makeText(this, "Nothing to save yet.", Toast.LENGTH_SHORT).show()
            return
        }
        LocalNotes.addNow(applicationContext, text, "Test pad")
        savedTestText = text
        testStatus?.text = "Saved to local Notes on this device."
        refreshTestActionButtons()
        refreshNotes()
        Toast.makeText(this, "Saved to Notes.", Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------- Languages tab

    private fun buildLanguagesTab(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(8))
        }
        header.addView(screenHeader("Languages", "75+ languages in 37 shared packs. Download once, then dictate offline."))
        val searchBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(COLOR_SURFACE, 14f, COLOR_LINE, 1f)
            setPadding(dp(12), 0, dp(6), 0)
        }
        searchBox.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_search)
            imageTintList = ColorStateList.valueOf(COLOR_MUTED)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) }
        })
        val search = EditText(this).apply {
            hint = "Search languages or pack ID"
            setHintTextColor(COLOR_MUTED)
            setTextColor(COLOR_INK)
            textSize = 15f
            background = null
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        languageSearch = search
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = filterLanguages()
        })
        searchBox.addView(search)
        val clearSearch = ImageView(this).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = ColorStateList.valueOf(COLOR_MUTED)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = rippleBg(Color.TRANSPARENT, 50f)
            contentDescription = "Clear search"
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            setOnClickListener { languageSearch?.setText("") }
        }
        searchClearButton = clearSearch
        searchBox.addView(clearSearch)
        header.addView(searchBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { topMargin = dp(2) })
        root.addView(header)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(COLOR_BG)
            clipToPadding = false
            isFillViewport = true
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(28))
        }
        scroll.addView(col, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        languageListContainer = list
        col.addView(list)
        val empty = TextView(this).apply {
            text = "No languages match your search."
            setTextColor(COLOR_MUTED)
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(28), dp(12), dp(28))
            visibility = View.GONE
        }
        languageEmptyText = empty
        col.addView(empty)
        col.addView(buildStorageCard())
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        buildLanguageRows()
        return root
    }

    private fun buildStorageCard(): View {
        val card = card()
        card.addView(TextView(this).apply {
            text = "On-device storage"
            setTextColor(COLOR_DARK)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        val info = TextView(this).apply {
            setTextColor(COLOR_MUTED)
            textSize = 12.5f
            setLineSpacing(0f, 1.12f)
            setPadding(0, dp(4), 0, 0)
        }
        storageInfo = info
        card.addView(info)
        val remove = makeButton("Remove downloaded packs", R.drawable.ic_delete, ButtonStyle.OUTLINE, iconTint = COLOR_RED)
        removeAllButton = remove
        remove.setOnClickListener { confirmRemoveAllPacks() }
        card.addView(remove, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(10) })
        return card
    }

    private fun buildLanguageRows() {
        val container = languageListContainer ?: return
        val ordered = catalog.locales.sortedByDescending { storage.isPackReady(catalog.packFor(it)) }
        for (locale in ordered) {
            val pack = catalog.packFor(locale)
            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(COLOR_SURFACE, 14f, COLOR_LINE, 1f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            }
            val main = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val avatar = FrameLayout(this).apply {
                background = rounded(COLOR_SOFT, 12f)
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) }
            }
            avatar.addView(TextView(this).apply {
                text = locale.id.substringBefore('-').take(3).uppercase(Locale.ROOT)
                setTextColor(COLOR_BRAND)
                textSize = 11f
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            })
            main.addView(avatar)
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val displayName = if (locale.englishName.equals(locale.name, ignoreCase = true)) {
                locale.name
            } else {
                "${locale.name} · ${locale.englishName}"
            }
            texts.addView(TextView(this).apply {
                text = displayName
                setTextColor(COLOR_INK)
                textSize = 14.5f
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })
            val localesInPack = catalog.localesForPack(pack.id).size
            texts.addView(TextView(this).apply {
                text = "Pack ${pack.id} · $localesInPack language${if (localesInPack == 1) "" else "s"}"
                setTextColor(COLOR_MUTED)
                textSize = 11.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            })
            main.addView(texts)
            val button = TextView(this).apply {
                gravity = Gravity.CENTER
                textSize = 12f
                setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                isClickable = true
                isFocusable = true
                includeFontPadding = false
                setPadding(dp(6), 0, dp(6), 0)
                layoutParams = LinearLayout.LayoutParams(dp(112), dp(36)).apply { marginStart = dp(8) }
                setOnClickListener { onLocaleAction(locale) }
            }
            main.addView(button)
            rowCard.addView(main)
            val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                visibility = View.GONE
                progressTintList = ColorStateList.valueOf(COLOR_BRAND)
                progressBackgroundTintList = ColorStateList.valueOf(COLOR_LINE)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4)).apply { topMargin = dp(8) }
            }
            rowCard.addView(progress)
            container.addView(rowCard)
            val row = LocaleRow(locale, pack, rowCard, button, progress)
            localeRows.add(row)
            localeRowsById[locale.id] = row
            rowsByPack.getOrPut(pack.id) { ArrayList() }.add(row)
        }
    }

    private fun filterLanguages() {
        val query = languageSearch?.text?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
        searchClearButton?.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
        var visible = 0
        for (row in localeRows) {
            val matches = query.isEmpty() ||
                row.locale.name.lowercase(Locale.ROOT).contains(query) ||
                row.locale.englishName.lowercase(Locale.ROOT).contains(query) ||
                row.locale.id.lowercase(Locale.ROOT).contains(query) ||
                row.pack.id.lowercase(Locale.ROOT).contains(query)
            row.root.visibility = if (matches) View.VISIBLE else View.GONE
            if (matches) visible++
        }
        languageEmptyText?.visibility = if (visible == 0) View.VISIBLE else View.GONE
    }

    private fun packIsReady(pack: PackSpec): Boolean = packReady[pack.id] == true

    private fun reorderLanguageRows() {
        val container = languageListContainer ?: return
        val ordered = localeRows.sortedByDescending { packIsReady(it.pack) }
        if (ordered == localeRows) return
        localeRows.clear()
        localeRows.addAll(ordered)
        container.removeAllViews()
        for (row in localeRows) container.addView(row.root)
        filterLanguages()
    }

    private fun refreshLanguageRows() {
        reorderLanguageRows()
        val selected = prefs.selectedLocale(catalog)
        val activeDownload = downloadingPackId
        for (row in localeRows) {
            val ready = packIsReady(row.pack)
            val isSelected = selected.id == row.locale.id
            val isDownloading = activeDownload == row.pack.id
            val otherDownload = activeDownload != null && !isDownloading
            val label: String
            val enabled: Boolean
            when {
                isDownloading -> {
                    label = if (downloadingPercent in 0..99) "$downloadingPercent%" else "…"
                    enabled = false
                }
                ready && isSelected -> {
                    label = "Selected"
                    enabled = false
                }
                ready -> {
                    label = "Use"
                    enabled = !otherDownload
                }
                else -> {
                    label = "Download ${ModelDownloader.formatMegabytes(ModelDownloader.downloadSizeBytes(catalog, storage, row.pack))}"
                    enabled = !otherDownload
                }
            }
            row.button.text = label
            row.button.isEnabled = enabled
            row.button.alpha = when {
                isDownloading || (ready && isSelected) -> 1f
                enabled -> 1f
                else -> 0.45f
            }
            when {
                isDownloading -> {
                    row.button.background = bgDownloading
                    row.button.setTextColor(COLOR_BRAND)
                }
                ready && isSelected -> {
                    row.button.background = bgSelected
                    row.button.setTextColor(COLOR_ON_BRAND)
                }
                ready -> {
                    row.button.background = bgReady
                    row.button.setTextColor(COLOR_BRAND)
                }
                else -> {
                    row.button.background = bgNotInstalled
                    row.button.setTextColor(COLOR_INK)
                }
            }
            row.progress.visibility = if (isDownloading) View.VISIBLE else View.GONE
            if (isDownloading) {
                if (downloadingPercent in 0..99) {
                    row.progress.isIndeterminate = false
                    row.progress.progress = downloadingPercent
                } else {
                    row.progress.isIndeterminate = true
                }
            }
        }
    }

    private fun updateActiveDownloadUi() {
        val active = downloadingPackId ?: return
        val rows = rowsByPack[active] ?: return
        for (row in rows) {
            row.button.text = if (downloadingPercent in 0..99) "$downloadingPercent%" else "…"
            row.progress.visibility = View.VISIBLE
            if (downloadingPercent in 0..99) {
                row.progress.isIndeterminate = false
                row.progress.progress = downloadingPercent
            } else {
                row.progress.isIndeterminate = true
            }
        }
        refreshPackStatusLine()
        updateStorageInfoText()
        if (pendingStartAfterDownload) {
            val locale = prefs.selectedLocale(catalog)
            val pct = if (downloadingPercent in 0..99) " $downloadingPercent%" else ""
            testStatus?.text = "Downloading ${locale.englishName} pack$pct…"
        }
    }

    private fun onLocaleAction(locale: LocaleSpec) {
        val pack = catalog.packFor(locale)
        if (packIsReady(pack)) {
            if (downloadingPackId != null) return
            if (testOwnsDictation) {
                DictationManager.cancel()
                testOwnsDictation = false
                updateTestButton(DictationManager.State.IDLE)
            }
            prefs.selectedLocaleId = locale.id
            DictationManager.releaseModel()
            Toast.makeText(this, "${locale.englishName} selected for dictation.", Toast.LENGTH_SHORT).show()
            if (testStatus?.text?.startsWith("Language set") == true || currentTestText().isEmpty()) {
                testStatus?.text = "Language set to ${locale.englishName}. Tap Start speaking to test it."
            }
            refreshAll()
        } else {
            if (downloadingPackId != null) {
                Toast.makeText(this, "Wait for the current download to finish.", Toast.LENGTH_SHORT).show()
                return
            }
            startDownload(pack, locale, autoStartTest = false)
        }
    }

    private fun refreshStorageInfo() {
        val installed = storage.installedPacks(catalog)
        val bytes = installed.sumOf { storage.packPath(it).length() }
        storageBaseSummary = if (installed.isEmpty()) {
            "No language packs downloaded yet. Packs are stored only on this device."
        } else {
            "${installed.size} pack${if (installed.size == 1) "" else "s"} downloaded · ${ModelDownloader.formatMegabytes(bytes)} used on this device."
        }
        updateStorageInfoText()
        removeAllButton?.visibility = if (installed.isEmpty() || downloadingPackId != null) View.GONE else View.VISIBLE
    }

    private fun updateStorageInfoText() {
        storageInfo?.text = if (downloadingPackId != null) {
            val pct = if (downloadingPercent in 0..99) " ${downloadingPercent}%" else "…"
            "$storageBaseSummary Downloading$pct"
        } else {
            storageBaseSummary
        }
    }

    private fun confirmRemoveAllPacks() {
        themedDialog()
            .setTitle("Remove downloaded packs?")
            .setMessage("Your selected language stays selected. You can download it again later.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ ->
                if (downloadingPackId != null) {
                    Toast.makeText(this, "Wait for the current download to finish.", Toast.LENGTH_SHORT).show()
                } else {
                    if (testOwnsDictation) {
                        DictationManager.cancel()
                        testOwnsDictation = false
                        updateTestButton(DictationManager.State.IDLE)
                    }
                    storage.deleteAllPacks(catalog)
                    DictationManager.releaseModel()
                    Toast.makeText(this, "Downloaded packs removed.", Toast.LENGTH_SHORT).show()
                    refreshAll()
                }
            }
            .show()
    }

    // ---------------------------------------------------------------- Notes tab

    private fun buildNotesTab(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(COLOR_BG)
            isFillViewport = true
            clipToPadding = false
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(28))
        }
        scroll.addView(col, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        col.addView(screenHeader("Notes", "Optional text-only transcripts saved on this device. No recordings, no cloud."))

        val autoCard = card()
        val autoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val autoTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        autoTexts.addView(TextView(this).apply {
            text = "Auto-save keyboard dictations"
            setTextColor(COLOR_INK)
            textSize = 14.5f
            setTypeface(typeface, Typeface.BOLD)
        })
        autoTexts.addView(TextView(this).apply {
            text = "Keeps text only from non-password fields typed with the Sayfill keyboard."
            setTextColor(COLOR_MUTED)
            textSize = 12f
            setLineSpacing(0f, 1.1f)
            setPadding(0, dp(2), dp(8), 0)
        })
        autoRow.addView(autoTexts)
        val toggle = Switch(this).apply {
            showText = false
            isChecked = prefs.saveDictations
            thumbTintList = ColorStateList.valueOf(if (isChecked) COLOR_BRAND else COLOR_SWITCH_THUMB_OFF)
            trackTintList = ColorStateList.valueOf(if (isChecked) COLOR_SWITCH_TRACK_ON else COLOR_SWITCH_TRACK_OFF)
            setOnCheckedChangeListener { _, checked ->
                prefs.saveDictations = checked
                thumbTintList = ColorStateList.valueOf(if (checked) COLOR_BRAND else COLOR_SWITCH_THUMB_OFF)
                trackTintList = ColorStateList.valueOf(if (checked) COLOR_SWITCH_TRACK_ON else COLOR_SWITCH_TRACK_OFF)
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Auto-save on. New dictations will be saved as text notes." else "Auto-save off. Existing notes stay until you delete them.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        autoSaveSwitch = toggle
        autoRow.addView(toggle)
        autoCard.addView(autoRow)
        col.addView(autoCard)

        val saveLast = makeButton("Save last test result", R.drawable.ic_save, ButtonStyle.SOFT, iconTint = COLOR_BRAND)
        saveLastNoteButton = saveLast
        saveLast.setOnClickListener { saveTestResultToNotes() }
        col.addView(saveLast, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { bottomMargin = dp(16) })

        val notesHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        val title = TextView(this).apply {
            text = "Saved notes"
            setTextColor(COLOR_DARK)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        }
        notesTitle = title
        notesHeader.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val shareAll = compactButton("Share all", R.drawable.ic_share, COLOR_BRAND) { shareAllNotes() }
        val clearAll = compactButton("Clear all", R.drawable.ic_delete, COLOR_RED) { confirmClearNotes() }
        shareAllNotesButton = shareAll
        clearNotesButton = clearAll
        notesHeader.addView(shareAll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginStart = dp(4) })
        notesHeader.addView(clearAll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginStart = dp(2) })
        col.addView(notesHeader)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        notesList = list
        col.addView(list)
        return scroll
    }

    private fun refreshNotes() {
        val notes = LocalNotes.list(this)
        val container = notesList ?: return
        container.removeAllViews()
        notesTitle?.text = if (notes.isEmpty()) "Saved notes" else "Saved notes (${notes.size})"
        shareAllNotesButton?.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
        clearNotesButton?.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
        if (notes.isEmpty()) {
            container.addView(buildEmptyNotesView())
            return
        }
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        for (note in notes) container.addView(buildNoteCard(note, fmt))
    }

    private fun buildEmptyNotesView(): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(16), dp(22), dp(16), dp(22))
        val iconWrap = FrameLayout(this@MainActivity).apply {
            background = circle(COLOR_SOFT)
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
        }
        iconWrap.addView(ImageView(this@MainActivity).apply {
            setImageResource(R.drawable.ic_empty_notes)
            imageTintList = ColorStateList.valueOf(COLOR_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        })
        addView(iconWrap)
        addView(TextView(this@MainActivity).apply {
            text = "No notes yet"
            setTextColor(COLOR_DARK)
            textSize = 16f
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        addView(TextView(this@MainActivity).apply {
            text = "Turn on auto-save, or save a result from the test pad. Notes are text-only and never uploaded."
            setTextColor(COLOR_MUTED)
            textSize = 12.5f
            setLineSpacing(0f, 1.15f)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(5), dp(12), 0)
        })
    }

    private fun buildNoteCard(note: Note, fmt: SimpleDateFormat): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(COLOR_SURFACE, 15f, COLOR_LINE, 1f)
            setPadding(dp(14), dp(12), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        card.addView(TextView(this).apply {
            text = note.text
            setTextColor(COLOR_INK)
            textSize = 15f
            setLineSpacing(0f, 1.12f)
            maxLines = 6
            ellipsize = TextUtils.TruncateAt.END
        })
        card.addView(TextView(this).apply {
            text = "${note.source} · ${fmt.format(Date(note.createdAt))}"
            setTextColor(COLOR_MUTED)
            textSize = 11.5f
            setPadding(0, dp(8), 0, 0)
        })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        actions.addView(
            compactButton("Share", R.drawable.ic_share, COLOR_BRAND) { shareText("Sayfill note", note.text) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)),
        )
        actions.addView(
            compactButton("Copy", R.drawable.ic_copy, COLOR_MUTED) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Sayfill note", note.text))
                Toast.makeText(this@MainActivity, "Note copied to clipboard.", Toast.LENGTH_SHORT).show()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginStart = dp(2) },
        )
        actions.addView(
            compactButton("Delete", R.drawable.ic_delete, COLOR_RED) {
                LocalNotes.delete(applicationContext, note.id)
                Toast.makeText(this@MainActivity, "Note deleted.", Toast.LENGTH_SHORT).show()
                refreshNotes()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginStart = dp(2) },
        )
        card.addView(actions)
        return card
    }

    private fun shareAllNotes() {
        val notes = LocalNotes.list(this)
        if (notes.isEmpty()) return
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        val body = notes.joinToString("\n\n") { note ->
            "${note.text}\n— ${note.source}, ${fmt.format(Date(note.createdAt))}"
        }
        shareText("Sayfill notes", body)
    }

    private fun confirmClearNotes() {
        themedDialog()
            .setTitle("Clear all local notes?")
            .setMessage("This deletes every note saved in the Sayfill app on this device. Language packs are not affected.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear all") { _, _ ->
                LocalNotes.clear(applicationContext)
                savedTestText = ""
                Toast.makeText(this, "Local notes cleared.", Toast.LENGTH_SHORT).show()
                refreshTestActionButtons()
                refreshNotes()
            }
            .show()
    }

    // ---------------------------------------------------------------- state refresh

    private fun refreshAll() {
        packReady.clear()
        for (pack in catalog.packs.values) packReady[pack.id] = storage.isPackReady(pack)
        refreshSetupStatus()
        refreshKeyboardModeButtons()
        refreshThemeButtons()
        refreshAutoStopButtons()
        refreshLanguageRows()
        refreshStorageInfo()
        refreshNotes()
        refreshTestActionButtons()
        val locale = prefs.selectedLocale(catalog)
        testLanguageChip?.text = "${locale.name} ▾"
        testLanguageChip?.contentDescription = "Dictation language: ${locale.englishName}. Tap to manage languages."
    }

    private fun refreshSetupStatus() {
        val mic = hasMicPermission()
        micRow?.let { row ->
            row.subtitle.text = if (mic) "Allowed · used only while you dictate" else "Allow Sayfill to hear your voice"
            applySetupRowState(row, done = mic)
        }

        val enabled = isImeEnabled()
        val selected = isImeSelected()

        enableRow?.let { row ->
            row.subtitle.text = if (enabled) "Enabled in Android keyboard settings" else "Turn it on in Android keyboard settings"
            applySetupRowState(row, done = enabled)
        }
        defaultRow?.let { row ->
            row.subtitle.text = if (selected) {
                "Sayfill is your default keyboard"
            } else {
                "Required to type with your voice in other apps"
            }
            applySetupRowState(row, done = selected, actionEnabled = enabled && !selected)
        }
        keyboardHint?.text = when {
            selected -> "Sayfill is your default keyboard and ready in every app."
            enabled -> "Sayfill is enabled, but it is not your default keyboard yet. Tap Choose and select Sayfill Keyboard."
            else -> "Step 1: tap Enable and turn on Sayfill. Step 2: tap Choose and set Sayfill as your default keyboard."
        }
        refreshPackStatusLine()
    }

    private fun refreshPackStatusLine() {
        val locale = prefs.selectedLocale(catalog)
        val pack = catalog.packFor(locale)
        val pct = if (downloadingPercent in 0..99) " $downloadingPercent%" else ""
        setupPackStatus?.text = when {
            downloadingPackId == pack.id -> "Downloading ${locale.englishName} pack$pct…"
            downloadingPackId != null -> "Downloading $downloadingLabel…"
            packIsReady(pack) -> "${locale.englishName} ready offline ✓"
            else -> "${locale.englishName} pack not downloaded"
        }
    }

    private fun startDownload(pack: PackSpec, locale: LocaleSpec, autoStartTest: Boolean) {
        if (downloadingPackId != null) {
            if (autoStartTest) pendingStartAfterDownload = false
            return
        }
        downloadingPackId = pack.id
        downloadingPercent = 0
        downloadingLabel = pack.id
        pendingStartAfterDownload = autoStartTest
        refreshAll()

        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            var failure: String? = null
            try {
                ModelDownloader.downloadPack(applicationContext, catalog, pack) { percent, label ->
                    runOnUiThread {
                        if (downloadingPackId == pack.id && !isFinishing && !isDestroyed) {
                            downloadingPercent = percent
                            downloadingLabel = label
                            updateActiveDownloadUi()
                        }
                    }
                }
            } catch (e: Exception) {
                failure = e.message ?: "Download failed"
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                downloadingPackId = null
                downloadingPercent = -1
                if (failure == null) {
                    prefs.selectedLocaleId = locale.id
                    DictationManager.releaseModel()
                    Toast.makeText(this, "${locale.englishName} pack ready offline.", Toast.LENGTH_SHORT).show()
                    val startNow = pendingStartAfterDownload
                    pendingStartAfterDownload = false
                    refreshAll()
                    if (startNow) startTest()
                } else {
                    pendingStartAfterDownload = false
                    testStatus?.text = "Download failed: $failure. Check your connection and try again."
                    Toast.makeText(this, "Download failed: $failure", Toast.LENGTH_LONG).show()
                    refreshAll()
                }
            }
        }, "sayfill-download").start()
    }

    // ---------------------------------------------------------------- permissions / IME

    private fun hasMicPermission(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun requestMicPermission() {
        if (!hasMicPermission()) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_MIC) return
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        if (granted) {
            refreshAll()
            if (pendingStartAfterPermission) {
                pendingStartAfterPermission = false
                startTest()
            }
        } else {
            pendingStartAfterPermission = false
            testStatus?.text = "Microphone permission denied. Allow it in Android settings to dictate."
            Toast.makeText(this, "Microphone permission is needed for voice dictation.", Toast.LENGTH_SHORT).show()
            refreshAll()
        }
    }

    private fun inputMethodManager(): InputMethodManager? =
        getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

    private fun isImeEnabled(): Boolean {
        val imm = inputMethodManager() ?: return false
        return runCatching {
            imm.enabledInputMethodList.any {
                it.packageName == packageName && it.serviceName.contains("SayfillImeService")
            }
        }.getOrDefault(false)
    }

    private fun isImeSelected(): Boolean {
        val imm = inputMethodManager() ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val current = runCatching { imm.currentInputMethodInfo }.getOrNull()
            if (current != null && current.packageName == packageName &&
                current.serviceName.contains("SayfillImeService")
            ) {
                return true
            }
        }
        val selected = runCatching {
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull() ?: return false
        return selected.contains(packageName) && selected.contains("SayfillImeService")
    }

    private fun openKeyboardSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            .onFailure { Toast.makeText(this, "Open Android Settings → System → Keyboards → On-screen keyboard.", Toast.LENGTH_LONG).show() }
    }

    private fun showKeyboardPicker() {
        val imm = inputMethodManager()
        if (imm != null) runCatching { imm.showInputMethodPicker() }
    }

    // ---------------------------------------------------------------- dialogs / sharing

    private fun showPrivacyDialog() {
        val message = buildString {
            appendLine("Audio is processed on your phone by TinyASR and never saved or uploaded.")
            appendLine()
            appendLine("• No account, ads, analytics or tracking.")
            appendLine("• Notes are off by default, text-only and stored in this app's private storage.")
            appendLine("• Password / no-learning fields are blocked.")
            appendLine("• Internet is used only to download language packs over HTTPS from Hugging Face or GitHub.")
            appendLine()
            append("Sayfill Keyboard 1.0.0 · TinyASR (Apache-2.0) · Sayfill code (MIT)")
        }
        themedDialog()
            .setTitle("Private by design")
            .setMessage(message)
            .setPositiveButton("Privacy policy") { _, _ -> openUrl("https://sayfill.com/privacy.html") }
            .setNeutralButton("Source") { _, _ -> openUrl("https://github.com/shaik-shahansha/sayfill") }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun themedDialog(): AlertDialog.Builder = AlertDialog.Builder(
        this,
        if (isDark) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert,
    )

    private fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { Toast.makeText(this, url, Toast.LENGTH_LONG).show() }
    }

    private fun shareText(subject: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            Toast.makeText(this, "Nothing to share yet.", Toast.LENGTH_SHORT).show()
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, clean)
        }
        runCatching { startActivity(Intent.createChooser(send, "Share with")) }
            .onFailure { Toast.makeText(this, "No app available to share with.", Toast.LENGTH_SHORT).show() }
    }

    // ---------------------------------------------------------------- UI helpers

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(COLOR_SURFACE, 18f, COLOR_LINE, 1f)
        setPadding(dp(16), dp(15), dp(16), dp(15))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = dp(14) }
    }

    private fun insetDivider(): View = View(this).apply {
        setBackgroundColor(COLOR_DIVIDER)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
            marginStart = dp(50)
        }
    }

    private fun iconTile(iconRes: Int): FrameLayout {
        val wrap = FrameLayout(this).apply {
            background = circle(COLOR_SOFT)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        }
        wrap.addView(ImageView(this).apply {
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(COLOR_BRAND)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(9), dp(9), dp(9), dp(9))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        })
        return wrap
    }

    private fun iconButton(resId: Int, tint: Int, description: String, sizeDp: Int = 40, onClick: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageResource(resId)
            imageTintList = ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(9), dp(9), dp(9), dp(9))
            contentDescription = description
            isClickable = true
            isFocusable = true
            background = rippleBg(Color.TRANSPARENT, 50f)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            setOnClickListener { onClick() }
        }

    private fun makeButton(
        label: String,
        iconRes: Int? = null,
        style: ButtonStyle = ButtonStyle.OUTLINE,
        iconTint: Int? = null,
        textSizeSp: Float = 13.5f,
    ): TextView {
        val bg = when (style) {
            ButtonStyle.PRIMARY -> rippleBg(COLOR_BRAND, 13f, rippleColor = Color.argb(70, 255, 255, 255))
            ButtonStyle.SOFT -> rippleBg(COLOR_SOFT, 13f, COLOR_BORDER_STRONG)
            ButtonStyle.OUTLINE -> rippleBg(COLOR_SURFACE, 13f, COLOR_LINE)
        }
        val textColor = when (style) {
            ButtonStyle.PRIMARY -> COLOR_ON_BRAND
            ButtonStyle.SOFT -> COLOR_BRAND
            ButtonStyle.OUTLINE -> COLOR_INK
        }
        val resolvedIconTint = when {
            iconTint != null -> iconTint
            style == ButtonStyle.PRIMARY -> COLOR_ON_BRAND
            style == ButtonStyle.SOFT -> COLOR_BRAND
            else -> COLOR_INK
        }
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(textColor)
            textSize = textSizeSp
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            isClickable = true
            isFocusable = true
            background = bg
            setPadding(dp(10), 0, dp(10), 0)
            if (iconRes != null) {
                setCompoundDrawables(iconDrawable(iconRes, resolvedIconTint, 17), null, null, null)
                compoundDrawablePadding = dp(6)
            }
        }
    }

    private fun compactButton(label: String, iconRes: Int?, tint: Int, textSizeSp: Float = 12.5f, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(tint)
            textSize = textSizeSp
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            includeFontPadding = false
            isClickable = true
            isFocusable = true
            background = rippleBg(Color.TRANSPARENT, 12f)
            setPadding(dp(8), 0, dp(8), 0)
            if (iconRes != null) {
                setCompoundDrawables(iconDrawable(iconRes, tint, 16), null, null, null)
                compoundDrawablePadding = dp(4)
            }
            setOnClickListener { onClick() }
        }

    private fun setButtonEnabled(button: TextView, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else 0.42f
    }

    private fun setCompoundDrawables(view: TextView, icon: Drawable) {
        view.setCompoundDrawables(icon, null, null, null)
        view.compoundDrawablePadding = dp(6)
    }

    private fun iconDrawable(resId: Int, tint: Int, sizeDp: Int): Drawable {
        val drawable = checkNotNull(getDrawable(resId)) { "Missing drawable resource $resId" }
        val mutated = drawable.mutate()
        mutated.setTint(tint)
        val size = dp(sizeDp)
        mutated.setBounds(0, 0, size, size)
        return mutated
    }

    private fun rounded(color: Int, radiusDp: Float, strokeColor: Int? = null, strokeDp: Float = 1f): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * resources.displayMetrics.density
            setColor(color)
            if (strokeColor != null) setStroke((strokeDp * resources.displayMetrics.density).toInt().coerceAtLeast(1), strokeColor)
        }

    private fun circle(color: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun rippleBg(
        color: Int,
        radiusDp: Float,
        strokeColor: Int? = null,
        rippleColor: Int = Color.argb(26, 8, 108, 85),
    ): Drawable = RippleDrawable(
        ColorStateList.valueOf(rippleColor),
        rounded(color, radiusDp, strokeColor),
        rounded(Color.WHITE, radiusDp),
    )

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    companion object {
        const val EXTRA_REQUEST_MIC = "request_mic"
        const val EXTRA_DOWNLOAD_PACK = "download_pack"
        const val EXTRA_DOWNLOAD_LOCALE = "download_locale"

        private const val REQ_MIC = 1001
    }

    private val COLOR_BRAND: Int get() = if (isDark) Color.parseColor("#2BB693") else Color.parseColor("#086C55")
    private val COLOR_ON_BRAND: Int get() = if (isDark) Color.parseColor("#04241B") else Color.WHITE
    private val COLOR_DARK: Int get() = if (isDark) Color.parseColor("#E8F4EF") else Color.parseColor("#103C33")
    private val COLOR_BG: Int get() = if (isDark) Color.parseColor("#0E1512") else Color.parseColor("#F4F7F4")
    private val COLOR_INK: Int get() = if (isDark) Color.parseColor("#E4F0EB") else Color.parseColor("#173F36")
    private val COLOR_MUTED: Int get() = if (isDark) Color.parseColor("#9DB3AA") else Color.parseColor("#63786F")
    private val COLOR_LINE: Int get() = if (isDark) Color.parseColor("#2A3A34") else Color.parseColor("#DCE7DF")
    private val COLOR_SOFT: Int get() = if (isDark) Color.parseColor("#17251F") else Color.parseColor("#EAF3EC")
    private val COLOR_RED: Int get() = if (isDark) Color.parseColor("#FF8A8A") else Color.parseColor("#B83B3B")
    private val COLOR_SURFACE: Int get() = if (isDark) Color.parseColor("#151F1B") else Color.WHITE
    private val COLOR_SURFACE_ALT: Int get() = if (isDark) Color.parseColor("#101815") else Color.parseColor("#F8FAF8")
    private val COLOR_DIVIDER: Int get() = if (isDark) Color.parseColor("#22312B") else Color.parseColor("#EDF2EE")
    private val COLOR_BORDER_STRONG: Int get() = if (isDark) Color.parseColor("#355247") else Color.parseColor("#C9DFD0")
    private val COLOR_SEGMENT_TRACK: Int get() = if (isDark) Color.parseColor("#1B2924") else Color.parseColor("#EDF3EE")
    private val COLOR_SWITCH_THUMB_OFF: Int get() = if (isDark) Color.parseColor("#52665E") else Color.parseColor("#B9C7BF")
    private val COLOR_SWITCH_TRACK_ON: Int get() = if (isDark) Color.parseColor("#1E5C49") else Color.parseColor("#A8D5C2")
    private val COLOR_SWITCH_TRACK_OFF: Int get() = if (isDark) Color.parseColor("#24332D") else Color.parseColor("#DCE5DF")
}
