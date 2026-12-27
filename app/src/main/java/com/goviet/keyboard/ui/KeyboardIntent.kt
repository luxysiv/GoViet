package com.goviet.keyboard.ui

/**
 * Every state change the UI can ask for, as a type instead of a scattered
 * `service._panelState.value = ...` assignment.
 *
 * Panels, bottom bars and the header only emit intents; [KeyboardController] is
 * the single place that decides what they mean.
 */
sealed interface KeyboardIntent {
    data class OpenPanel(val panel: PanelState) : KeyboardIntent
    data class TogglePanel(val panel: PanelState) : KeyboardIntent
    data object BackToLetters : KeyboardIntent
    data object ToggleToolbar : KeyboardIntent
    data object HideKeyboard : KeyboardIntent
    data object ToggleLanguage : KeyboardIntent
    data object CycleLandscapeMode : KeyboardIntent
    data object ResetSettingsMenu : KeyboardIntent
    data class SelectSymbolTab(val index: Int) : KeyboardIntent
    data class SelectEmojiTab(val index: Int) : KeyboardIntent
    data class SendKey(val code: String) : KeyboardIntent
}

/** What a key press means, independent of which panel sent it. */
sealed interface KeyAction {
    data class OpenPanel(val panel: PanelState) : KeyAction
    data object BackToLetters : KeyAction
    data object ToggleLanguage : KeyAction
    data class SendKey(val code: String) : KeyAction
}

/**
 * The one place that translates legacy key codes into navigation.
 *
 * Several panels emitted overlapping spellings for the same destination
 * ("SYM", "?123", "#+", "SWITCH_TO_SYMBOLS", ...), and each panel had its own
 * incomplete `when`/`if` chain. Codes that are not navigation go to the engine
 * unchanged.
 */
object KeyRouter {
    fun actionFor(code: String): KeyAction = when (code) {
        "ABC", "QWERTY", "CLOSE" -> KeyAction.BackToLetters
        "EMOJI" -> KeyAction.OpenPanel(PanelState.Emoji)
        "SYMBOL_PICKER" -> KeyAction.OpenPanel(PanelState.SymbolPicker)
        "SYMBOLS", "SYM", "?123", "#+", "!?#", "SWITCH_TO_SYMBOLS" ->
            KeyAction.OpenPanel(PanelState.SymbolPage)
        "TPAD" -> KeyAction.OpenPanel(PanelState.Tpad)
        "LANGUAGE" -> KeyAction.ToggleLanguage
        else -> KeyAction.SendKey(code)
    }

    fun intentFor(code: String): KeyboardIntent = when (val action = actionFor(code)) {
        is KeyAction.OpenPanel -> KeyboardIntent.OpenPanel(action.panel)
        KeyAction.BackToLetters -> KeyboardIntent.BackToLetters
        KeyAction.ToggleLanguage -> KeyboardIntent.ToggleLanguage
        is KeyAction.SendKey -> KeyboardIntent.SendKey(action.code)
    }
}
