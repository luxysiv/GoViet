package com.goviet.keyboard.ui

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.goviet.core.AppPreferences
import com.goviet.core.density
import com.goviet.core.dpPx
import com.goviet.keyboard.VietnameseInputMethodService
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Hosts the header and the single keyboard canvas.
 *
 * This view contains no navigation logic and no state of its own: it renders
 * [KeyboardUiState] emitted by [KeyboardController], and forwards user actions
 * back to that controller as [KeyboardIntent]s. All seven panels draw on
 * [KeyboardCanvasView], whose [PanelState] follows the snapshot.
 */
class KeyboardRootView @JvmOverloads constructor(
    context: Context,
    val service: VietnameseInputMethodService,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val controller: KeyboardController get() = service.keyboardController

    var state: KeyboardUiState = controller.uiState.value
        private set

    private val canvasView = KeyboardCanvasView(context)
    private val mainContainer: LinearLayout
    private val headerView: UnifiedTopHeaderView
    private val panelContainer: FrameLayout

    private val standardLetterGrid = canvasView.scene(PanelState.Letters) as StandardLetterGridView
    private val symbolsPickerGrid = canvasView.scene(PanelState.SymbolPicker) as SymbolsPickerGridView
    private val settingsScene = canvasView.scene(PanelState.Settings) as TraditionalSettingsView
    private val clipboardScene = canvasView.scene(PanelState.Clipboard) as TraditionalClipboardView
    private val emojiScene = canvasView.scene(PanelState.Emoji) as TraditionalEmojiView
    private val editPadScene = canvasView.scene(PanelState.EditPad) as TraditionalEditPadView
    private val tpadScene = canvasView.scene(PanelState.Tpad) as TraditionalTpadView

    private var keyboardHeightAnimator: ValueAnimator? = null
    private var currentAnimatedHeight: Int = -1
    private var collectionJob: Job? = null

    private var lastRenderedState: KeyboardUiState? = null
    private var lastResolvedTheme: ResolvedTheme? = null

    init {
        mainContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        headerView = UnifiedTopHeaderView(context, this)

        panelContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(
                canvasView,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            )
        }

        mainContainer.addView(headerView)
        mainContainer.addView(panelContainer)
        addView(mainContainer)

        setupCallbacks()
        render()
    }

    private fun setupCallbacks() {
        settingsScene.onUpdateSettings = { macro, autoCap, dirW, oldTone ->
            service.inputEngine.savePreferences(
                context = context,
                macro = macro,
                autoCap = autoCap,
                dirW = dirW,
                oldTone = oldTone
            )
            controller.refreshSettings()
            render()
        }
        settingsScene.onKeyStyleChange = { style ->
            AppPreferences.setKeyStyle(style)
            controller.refreshSettings()
            render()
        }
        settingsScene.onThemeChange = {
            controller.refreshSettings()
            render()
        }
        settingsScene.onBottomPaddingChange = {
            controller.refreshSettings()
            render()
        }
        settingsScene.onOpenFullSettings = {
            service.openSettings()
        }

        clipboardScene.onSelect = { text ->
            service.selectClipboard(text)
            controller.dispatch(KeyboardIntent.BackToLetters)
        }
        clipboardScene.onDeleteItem = { item ->
            service.deleteClipboardItem(item)
        }

        emojiScene.onSelectEmoji = { emoji ->
            service.addRecentEmoji(emoji)
            service.insertLiteral(emoji)
        }
        emojiScene.onBackToLetters = {
            controller.dispatch(KeyboardIntent.BackToLetters)
        }
        emojiScene.onSwitchToSymbols = {
            controller.dispatch(KeyboardIntent.OpenPanel(PanelState.SymbolPage))
        }
        emojiScene.onKeyPress = { key -> controller.onKey(key) }

        editPadScene.onAction = { code ->
            when (code) {
                "CLOSE" -> controller.dispatch(KeyboardIntent.BackToLetters)
                "BACKSPACE" -> controller.dispatch(KeyboardIntent.SendKey("BACKSPACE"))
                else -> service.handleEditAction(code)
            }
        }

        tpadScene.onKey = { key -> controller.onKey(key) }
        tpadScene.onSwitchToABC = {
            controller.dispatch(KeyboardIntent.BackToLetters)
        }
        tpadScene.onSwitchToSymbols = {
            controller.dispatch(KeyboardIntent.OpenPanel(PanelState.SymbolPage))
        }

        standardLetterGrid.onKey = { key -> controller.onKey(key) }
        standardLetterGrid.onSwitchToSymbols = {
            // KeyTouchHandler also calls this on the symbol page's long press.
            if (state.panel == PanelState.Letters) {
                controller.dispatch(KeyboardIntent.OpenPanel(PanelState.SymbolPage))
            }
        }

        symbolsPickerGrid.service = service
        symbolsPickerGrid.onTabChange = { tab ->
            controller.dispatch(KeyboardIntent.SelectSymbolTab(tab))
        }
        symbolsPickerGrid.onKey = { key -> controller.onKey(key) }
    }

    fun handleSettingsBack(): Boolean {
        if (state.panel == PanelState.Settings &&
            settingsScene.activeSubMenu != TraditionalSettingsView.SubMenu.NONE
        ) {
            settingsScene.goBackToMainMenu()
            return true
        }
        return false
    }

    fun handleSettingsReset() {
        settingsScene.activeSubMenu = TraditionalSettingsView.SubMenu.NONE
    }

    private val prefChangeListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (AppPreferences.isThemeKey(key) || key == AppPreferences.PREF_LANDSCAPE_MODE) {
            controller.refreshSettings()
            render()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        AppPreferences.registerGlobalPrefsListener(prefChangeListener)

        collectionJob = service.serviceScope.launch {
            controller.uiState.collect { next ->
                val previous = state
                state = next
                if (next.panel != previous.panel && next.panel == PanelState.Letters) {
                    settingsScene.activeSubMenu = TraditionalSettingsView.SubMenu.NONE
                }
                render()
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        AppPreferences.unregisterGlobalPrefsListener(prefChangeListener)
        collectionJob?.cancel()
        keyboardHeightAnimator?.cancel()
    }

    private fun applyThemeAndHeight(snapshot: KeyboardUiState): ResolvedTheme {
        mainContainer.setPadding(0, 0, 0, getNavigationBarPaddingPx(context, snapshot))

        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val isTablet = resources.configuration.screenWidthDp >= 600
        val baseKeyboardHeightDp = if (isTablet) {
            if (isLandscape) 190f else 280f
        } else {
            if (isLandscape) 160f else 255f
        }
        animateHeightTo(baseKeyboardHeightDp.dpPx(context))

        val isDark = snapshot.settings.isDark(context)
        val resolved = KeyboardTheme.resolve(context, isDark, snapshot.settings.themeMode)

        mainContainer.setBackgroundColor(resolved.backgroundColor)
        canvasView.panelBgColor = if (snapshot.panel == PanelState.EditPad) {
            resolved.theme.editPadBgColor
        } else {
            resolved.backgroundColor
        }
        canvasView.updateTheme(resolved.theme)
        headerView.updateTheme(
            isDark,
            resolved.theme.textColor,
            resolved.theme.subTextColor,
            resolved.theme.activeAccentColor,
            resolved.headerBg
        )
        headerView.updateUI()
        service.updateNavigationBarColor(resolved.backgroundColor, isDark)

        return resolved
    }

    private fun updatePanels(snapshot: KeyboardUiState, resolved: ResolvedTheme, previous: KeyboardUiState?) {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val isLetterPanel = snapshot.panel == PanelState.Letters || snapshot.panel == PanelState.SymbolPage

        standardLetterGrid.isLandscape = isLandscape
        standardLetterGrid.landscapeMode = snapshot.settings.landscapeMode

        val sideInset = if (isLandscape && !isLetterPanel) (resources.displayMetrics.widthPixels * 0.15f).toInt() else 0
        if (panelContainer.paddingLeft != sideInset) {
            panelContainer.setPadding(sideInset, 0, sideInset, 0)
        }

        when (snapshot.panel) {
            PanelState.Settings -> {
                if (canvasView.panel != PanelState.Settings) {
                    settingsScene.activeSubMenu = TraditionalSettingsView.SubMenu.NONE
                }
                val settings = snapshot.settings
                if (previous == null || previous.settings != settings) {
                    settingsScene.macroEnabled = settings.engine.macroEnabled
                    settingsScene.autoCapitalize = settings.engine.autoCapitalize
                    settingsScene.directW = settings.engine.directW
                    settingsScene.oldTonePlacement = settings.engine.oldTonePlacement
                    settingsScene.keyStyle = settings.keyStyle
                    settingsScene.themeMode = settings.themeMode
                    settingsScene.bottomPaddingLevel = settings.bottomPaddingLevel
                }
            }
            PanelState.Clipboard -> {
                if (previous?.clipboardItems !== snapshot.clipboardItems || previous.panel != snapshot.panel) {
                    clipboardScene.items = snapshot.clipboardItems
                }
            }
            PanelState.Emoji -> {
                emojiScene.currentImeOptions = snapshot.editor.imeOptions
                emojiScene.currentInputType = snapshot.editor.inputType
                emojiScene.currentLanguageMode = snapshot.languageMode
                if (previous?.activeEmojiTab != snapshot.activeEmojiTab ||
                    previous.recentEmojis !== snapshot.recentEmojis ||
                    previous.panel != snapshot.panel
                ) {
                    emojiScene.emojisList = PickerCatalog.itemsFor(
                        PickerCatalog.emojiTab(snapshot.activeEmojiTab),
                        snapshot.recentEmojis
                    )
                }
            }
            PanelState.EditPad -> {
                editPadScene.isSelecting = service.inputProcessor.isSelecting
                editPadScene.errorColor = resolved.theme.errorColor
                editPadScene.keyStyle = snapshot.settings.keyStyle
            }
            PanelState.Tpad -> {
                tpadScene.keyStyle = snapshot.settings.keyStyle
                tpadScene.currentEditorInputType = snapshot.editor.inputType
                tpadScene.isOtpField = snapshot.editor.isOtp
                tpadScene.currentImeOptions = snapshot.editor.imeOptions
                tpadScene.currentInputType = snapshot.editor.inputType
            }
            PanelState.SymbolPage -> {
                standardLetterGrid.page = LetterPage.SYMBOLS_1
                standardLetterGrid.shiftState = snapshot.shiftState
                standardLetterGrid.languageMode = snapshot.languageMode
                standardLetterGrid.imeOptions = snapshot.editor.imeOptions
                standardLetterGrid.inputType = snapshot.editor.inputType
            }
            PanelState.SymbolPicker -> {
                symbolsPickerGrid.activeTab = snapshot.activeSymbolsTab
                if (previous?.activeSymbolsTab != snapshot.activeSymbolsTab ||
                    previous.recentSymbols !== snapshot.recentSymbols ||
                    previous.panel != snapshot.panel
                ) {
                    symbolsPickerGrid.symbolsList = PickerCatalog.itemsFor(
                        PickerCatalog.symbolTab(snapshot.activeSymbolsTab),
                        snapshot.recentSymbols
                    )
                }
                symbolsPickerGrid.currentImeOptions = snapshot.editor.imeOptions
                symbolsPickerGrid.currentInputType = snapshot.editor.inputType
                symbolsPickerGrid.currentLanguageMode = snapshot.languageMode
            }
            PanelState.Letters -> {
                standardLetterGrid.page = LetterPage.LETTERS
                standardLetterGrid.shiftState = snapshot.shiftState
                standardLetterGrid.languageMode = snapshot.languageMode
                standardLetterGrid.imeOptions = snapshot.editor.imeOptions
                standardLetterGrid.inputType = snapshot.editor.inputType
            }
        }

        switchPanel(snapshot.panel)
    }

    private fun switchPanel(newPanel: PanelState) {
        if (canvasView.panel == newPanel) return
        canvasView.panel = newPanel
        canvasView.alpha = 1f
        canvasView.translationY = 0f
    }

    fun render() {
        val snapshot = state
        val previous = lastRenderedState
        val settingsChanged = previous == null || previous.settings != snapshot.settings || previous.navigationBarHeightRaw != snapshot.navigationBarHeightRaw

        val resolved = if (settingsChanged || lastResolvedTheme == null) {
            val next = applyThemeAndHeight(snapshot)
            lastResolvedTheme = next
            next
        } else {
            // Editor/shift/language updates are frequent during typing; avoid
            // recomputing theme and nav-bar padding on every keystroke.
            lastResolvedTheme!!
        }

        updatePanels(snapshot, resolved, previous)
        lastRenderedState = snapshot
    }

    private fun animateHeightTo(targetHeight: Int) {
        if (currentAnimatedHeight == -1) {
            currentAnimatedHeight = targetHeight
            updateHeightLayoutParams(targetHeight)
            return
        }
        if (currentAnimatedHeight == targetHeight) return

        keyboardHeightAnimator?.cancel()
        keyboardHeightAnimator = ValueAnimator.ofInt(currentAnimatedHeight, targetHeight).apply {
            duration = 150
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val value = animator.animatedValue as Int
                currentAnimatedHeight = value
                updateHeightLayoutParams(value)
            }
            start()
        }
    }

    private fun updateHeightLayoutParams(height: Int) {
        val lp = panelContainer.layoutParams
        if (lp != null) {
            lp.height = height
            panelContainer.layoutParams = lp
        }
    }

    private fun getNavigationBarPaddingPx(context: Context, snapshot: KeyboardUiState): Int {
        val isLandscape = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        if (isLandscape) {
            return 2f.dpPx(context)
        }

        val densityValue = context.density
        val navigationBarHeightRawDp = snapshot.navigationBarHeightRaw / densityValue
        val isGestureMode = isGestureNavigationEnabled(context) || (navigationBarHeightRawDp < 20f)

        val extraPadding = when (snapshot.settings.bottomPaddingLevel) {
            1 -> 12f
            2 -> 24f
            3 -> 36f
            else -> 0f
        }

        val paddingDp = if (isGestureMode) {
            20f + extraPadding
        } else {
            (navigationBarHeightRawDp - 4f).coerceIn(24f, 48f) + extraPadding
        }
        return paddingDp.dpPx(context)
    }

    private fun isGestureNavigationEnabled(context: Context): Boolean {
        try {
            val mode = android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode")
            if (mode == 2) return true
        } catch (e: Exception) {}

        try {
            val xiaomiMode = android.provider.Settings.Global.getInt(context.contentResolver, "force_fsg_nav_bar")
            if (xiaomiMode == 1) return true
        } catch (e: Exception) {}

        try {
            val vivoMode = android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_gesture_on")
            if (vivoMode != 0) return true
        } catch (e: Exception) {}

        return false
    }
}
