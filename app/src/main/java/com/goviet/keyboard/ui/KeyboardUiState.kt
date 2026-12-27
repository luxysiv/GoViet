package com.goviet.keyboard.ui

import android.content.Context
import android.view.inputmethod.EditorInfo
import com.goviet.core.AppPreferences
import com.goviet.core.EngineConfig
import com.goviet.keyboard.EditorFieldIntent
import com.goviet.keyboard.clipboard.ClipboardEntity

/**
 * One immutable snapshot of everything the keyboard UI renders.
 *
 * The service owns the domain flows (language, shift, clipboard, recent items,
 * editor context, settings); [KeyboardController] combines them with navigation
 * state into this single value. Views never hold a second copy of any of it.
 */
data class KeyboardUiState(
    val panel: PanelState = PanelState.Letters,
    val shiftState: Int = 0,
    val languageMode: String = "VIE",
    val clipboardItems: List<ClipboardEntity> = emptyList(),
    val navigationBarHeightRaw: Int = 0,
    val activeSymbolsTab: Int = 1,
    val activeEmojiTab: Int = 0,
    val isToolbarOpen: Boolean = true,
    val recentEmojis: List<String> = emptyList(),
    val recentSymbols: List<String> = emptyList(),
    val editor: EditorContext = EditorContext.Empty,
    val settings: SettingsState = SettingsState.Default
)

/**
 * What the focused editor declares, computed once when the field changes.
 *
 * Both the service (choosing the initial panel) and the UI (configuring the
 * Tpad and every bottom bar) read from this one snapshot, so they cannot
 * disagree about whether a field is numeric or a one-time code.
 */
data class EditorContext(
    val imeOptions: Int = 0,
    val inputType: Int = 0,
    val isOtp: Boolean = false,
    val isNumeric: Boolean = false,
    val isTerminal: Boolean = false
) {
    val preferredPanel: PanelState
        get() = if (isNumeric || isOtp) PanelState.Tpad else PanelState.Letters

    companion object {
        val Empty = EditorContext()

        fun from(info: EditorInfo?, isTerminal: Boolean): EditorContext {
            val inputType = info?.inputType ?: 0
            return EditorContext(
                imeOptions = info?.imeOptions ?: 0,
                inputType = inputType,
                isOtp = EditorFieldIntent.isOneTimeCode(info?.hintText, info?.fieldName) ||
                    EditorFieldIntent.isNumericPassword(inputType),
                isNumeric = EditorFieldIntent.isNumericInput(inputType),
                isTerminal = isTerminal
            )
        }
    }
}

/** Typed view of the preferences the UI reads, refreshed whenever they change. */
data class SettingsState(
    val themeMode: String = "system",
    val keyStyle: Int = 0,
    val landscapeMode: String = AppPreferences.LANDSCAPE_SPLIT,
    val bottomPaddingLevel: Int = 0,
    val engine: EngineConfig = EngineConfig(macroEnabled = true)
) {
    fun isDark(context: Context): Boolean = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> {
            val uiMode = context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
            uiMode == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
    }

    companion object {
        val Default = SettingsState()

        fun fromPreferences(): SettingsState = SettingsState(
            themeMode = AppPreferences.getThemeMode(),
            keyStyle = AppPreferences.getKeyStyle(),
            landscapeMode = AppPreferences.getLandscapeMode(),
            bottomPaddingLevel = AppPreferences.getBottomPaddingLevel(),
            engine = AppPreferences.getEngineConfig()
        )
    }
}
