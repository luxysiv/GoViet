package com.goviet.keyboard.ui

import android.view.inputmethod.EditorInfo
import com.goviet.core.AppPreferences
import com.goviet.keyboard.VietnameseInputMethodService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * Single owner of keyboard navigation and the snapshot the UI renders.
 *
 * Views and panels dispatch [KeyboardIntent]s here instead of writing into
 * service state flows or each other's fields. All state arrives at the UI as
 * one [KeyboardUiState], so there are no mirrors to keep in sync.
 */
class KeyboardController(
    private val service: VietnameseInputMethodService,
    private val onLiteralKey: (String) -> Unit
) {
    private data class NavigationState(
        val panel: PanelState = PanelState.Letters,
        val activeSymbolsTab: Int = 1,
        val activeEmojiTab: Int = 0,
        val isToolbarOpen: Boolean = true
    )

    private val _navigation = MutableStateFlow(NavigationState())
    private val _editor = MutableStateFlow(EditorContext.Empty)
    private val _settings = MutableStateFlow(SettingsState.Default)

    private data class CoreState(
        val navigation: NavigationState,
        val shiftState: Int,
        val languageMode: String,
        val clipboardItems: List<com.goviet.keyboard.clipboard.ClipboardEntity>,
        val navigationBarHeightRaw: Int
    )

    private data class ExtraState(
        val recentEmojis: List<String>,
        val recentSymbols: List<String>,
        val editor: EditorContext,
        val settings: SettingsState
    )

    val uiState: StateFlow<KeyboardUiState> = combine(
        combine(
            _navigation,
            service._shiftState,
            service._languageMode,
            service._clipboardItems,
            service._navigationBarHeight
        ) { nav, shift, language, clipboard, navBarHeight ->
            CoreState(nav, shift, language, clipboard, navBarHeight)
        },
        combine(_editor, _settings, service._recentEmojis, service._recentSymbols) { editor, settings, emojis, symbols ->
            ExtraState(emojis, symbols, editor, settings)
        }
    ) { core, extra ->
        KeyboardUiState(
            panel = core.navigation.panel,
            shiftState = core.shiftState,
            languageMode = core.languageMode,
            clipboardItems = core.clipboardItems,
            navigationBarHeightRaw = core.navigationBarHeightRaw,
            activeSymbolsTab = core.navigation.activeSymbolsTab,
            activeEmojiTab = core.navigation.activeEmojiTab,
            isToolbarOpen = core.navigation.isToolbarOpen,
            recentEmojis = extra.recentEmojis,
            recentSymbols = extra.recentSymbols,
            editor = extra.editor,
            settings = extra.settings
        )
    }.stateIn(service.serviceScope, SharingStarted.Eagerly, KeyboardUiState())

    fun refreshSettings() {
        _settings.value = SettingsState.fromPreferences()
    }

    /** Called once per editor focus; derives the editor snapshot and initial panel. */
    fun onEditorInfoChanged(info: EditorInfo?) {
        val editor = EditorContext.from(info, isTerminal = service.isTerminalOrBrowserInput(info))
        _editor.value = editor
        _navigation.update { it.copy(panel = editor.preferredPanel) }
    }

    fun dispatch(intent: KeyboardIntent) {
        when (intent) {
            is KeyboardIntent.OpenPanel -> _navigation.update { it.copy(panel = intent.panel) }
            is KeyboardIntent.TogglePanel -> _navigation.update {
                it.copy(panel = if (it.panel == intent.panel) PanelState.Letters else intent.panel)
            }
            KeyboardIntent.BackToLetters -> _navigation.update { it.copy(panel = PanelState.Letters) }
            KeyboardIntent.ToggleToolbar -> _navigation.update { it.copy(isToolbarOpen = !it.isToolbarOpen) }
            KeyboardIntent.HideKeyboard -> service.requestHideSelf(0)
            KeyboardIntent.ToggleLanguage -> service.toggleLanguage()
            KeyboardIntent.CycleLandscapeMode -> cycleLandscapeMode()
            KeyboardIntent.ResetSettingsMenu -> Unit // the settings submenu lives inside the view
            is KeyboardIntent.SelectSymbolTab -> _navigation.update { it.copy(activeSymbolsTab = intent.index) }
            is KeyboardIntent.SelectEmojiTab -> _navigation.update { it.copy(activeEmojiTab = intent.index) }
            is KeyboardIntent.SendKey -> onLiteralKey(intent.code)
        }
    }

    fun onKey(code: String) = dispatch(KeyRouter.intentFor(code))

    fun onShortcut(slot: PanelSlot) {
        if (slot == PanelSlot.LANGUAGE) {
            dispatch(KeyboardIntent.ToggleLanguage)
        } else {
            slot.panel?.let { dispatch(KeyboardIntent.TogglePanel(it)) }
        }
    }

    private fun cycleLandscapeMode() {
        val next = when (AppPreferences.getLandscapeMode()) {
            AppPreferences.LANDSCAPE_SPLIT -> AppPreferences.LANDSCAPE_COMPACT
            AppPreferences.LANDSCAPE_COMPACT -> AppPreferences.LANDSCAPE_FULL
            else -> AppPreferences.LANDSCAPE_SPLIT
        }
        AppPreferences.setLandscapeMode(next)
        refreshSettings()
        val message = when (next) {
            AppPreferences.LANDSCAPE_SPLIT -> com.goviet.R.string.toast_landscape_split
            AppPreferences.LANDSCAPE_COMPACT -> com.goviet.R.string.toast_landscape_compact
            else -> com.goviet.R.string.toast_landscape_full
        }
        android.widget.Toast.makeText(service, service.getString(message), android.widget.Toast.LENGTH_SHORT).show()
    }
}
