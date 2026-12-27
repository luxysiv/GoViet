package com.goviet.keyboard.ui

import com.goviet.core.AppPreferences

/**
 * Declarative metadata for every panel, in draw/hit-test order.
 *
 * Panel switching, drawer behaviour and shortcut buttons all read this one
 * enum. Adding a panel means adding one entry here and one scene to
 * [KeyboardCanvasView].
 */
enum class PanelSlot(
    val panel: PanelState?,
    val shortcutId: String?,
    val isDrawer: Boolean,
    val isLandscapeOnly: Boolean = false
) {
    LETTERS(PanelState.Letters, null, false),
    SYMBOL_PAGE(PanelState.SymbolPage, null, false),
    SYMBOL_PICKER(PanelState.SymbolPicker, null, false),

    // Shortcut buttons, in the exact order they are drawn and hit-tested.
    CLIPBOARD(PanelState.Clipboard, "btn_clipboard", true),
    EDIT_PAD(PanelState.EditPad, "btn_editpad", true),
    EMOJI(PanelState.Emoji, "btn_emoji", false),
    LANGUAGE(null, "btn_language", false),
    TPAD(PanelState.Tpad, "btn_tpad", true),
    LAYOUT_MODE(null, "btn_layout_mode", false, isLandscapeOnly = true),
    SETTINGS(PanelState.Settings, "btn_settings", true);

    companion object {
        fun shortcutButtons(isLandscape: Boolean): List<PanelSlot> =
            entries.filter { it.shortcutId != null && (!it.isLandscapeOnly || isLandscape) }

        fun byShortcutId(id: String): PanelSlot? =
            entries.firstOrNull { it.shortcutId == id }

        fun iconId(slot: PanelSlot, landscapeMode: String): String =
            if (slot == LAYOUT_MODE) {
                when (landscapeMode) {
                    AppPreferences.LANDSCAPE_SPLIT -> "keyboard_split"
                    AppPreferences.LANDSCAPE_COMPACT -> "keyboard_compact"
                    else -> "keyboard_full"
                }
            } else {
                slot.shortcutId?.removePrefix("btn_") ?: ""
            }
    }
}

val PanelState.slot: PanelSlot
    get() = when (this) {
        PanelState.Letters -> PanelSlot.LETTERS
        PanelState.SymbolPage -> PanelSlot.SYMBOL_PAGE
        PanelState.SymbolPicker -> PanelSlot.SYMBOL_PICKER
        PanelState.Emoji -> PanelSlot.EMOJI
        PanelState.Tpad -> PanelSlot.TPAD
        PanelState.Clipboard -> PanelSlot.CLIPBOARD
        PanelState.EditPad -> PanelSlot.EDIT_PAD
        PanelState.Settings -> PanelSlot.SETTINGS
    }
