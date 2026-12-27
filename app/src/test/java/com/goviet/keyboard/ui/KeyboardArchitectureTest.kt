package com.goviet.keyboard.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The navigation and catalog invariants that used to be spread across panel
 * `when` chains, header tab counts and duplicated symbol lists.
 */
class KeyboardArchitectureTest {

    @Test
    fun `all legacy symbol spellings open the same symbol page`() {
        val codes = listOf("SYMBOLS", "SYM", "?123", "#+", "!?#", "SWITCH_TO_SYMBOLS")
        for (code in codes) {
            assertEquals(code, KeyboardIntent.OpenPanel(PanelState.SymbolPage), KeyRouter.intentFor(code))
        }
    }

    @Test
    fun `navigation codes map to their panel and ordinary keys pass through`() {
        assertEquals(KeyboardIntent.OpenPanel(PanelState.Emoji), KeyRouter.intentFor("EMOJI"))
        assertEquals(
            KeyboardIntent.OpenPanel(PanelState.SymbolPicker),
            KeyRouter.intentFor("SYMBOL_PICKER")
        )
        assertEquals(KeyboardIntent.BackToLetters, KeyRouter.intentFor("ABC"))
        assertEquals(KeyboardIntent.BackToLetters, KeyRouter.intentFor("QWERTY"))
        assertEquals(KeyboardIntent.ToggleLanguage, KeyRouter.intentFor("LANGUAGE"))
        assertEquals(KeyboardIntent.SendKey("BACKSPACE"), KeyRouter.intentFor("BACKSPACE"))
        assertEquals(KeyboardIntent.SendKey("a"), KeyRouter.intentFor("a"))
    }

    @Test
    fun `panel slots are the single source of shortcut and drawer metadata`() {
        assertEquals(
            listOf("btn_clipboard", "btn_editpad", "btn_emoji", "btn_language", "btn_tpad", "btn_settings"),
            PanelSlot.shortcutButtons(isLandscape = false).map { it.shortcutId }
        )
        assertEquals(
            listOf("btn_clipboard", "btn_editpad", "btn_emoji", "btn_language", "btn_tpad", "btn_layout_mode", "btn_settings"),
            PanelSlot.shortcutButtons(isLandscape = true).map { it.shortcutId }
        )
        val panels = listOf(
            PanelState.Letters, PanelState.SymbolPage, PanelState.SymbolPicker,
            PanelState.Emoji, PanelState.Tpad, PanelState.Clipboard,
            PanelState.EditPad, PanelState.Settings
        )
        panels.forEach { panel ->
            assertSame(panel.slot, PanelSlot.entries.first { it.panel == panel })
        }
        assertTrue(PanelState.Settings.isDrawerPanel)
        assertFalse(PanelState.Emoji.isDrawerPanel)
    }

    @Test
    fun `the catalog defines tab counts and keeps recent tabs distinct`() {
        assertEquals(9, PickerCatalog.SYMBOL_TABS.size)
        assertEquals(10, PickerCatalog.EMOJI_TABS.size)
        assertEquals(27, PickerCatalog.SYMBOL_TABS[1].items.size)
        assertTrue(PickerCatalog.SYMBOL_TABS[0].items.isEmpty())
        assertTrue(PickerCatalog.EMOJI_TABS[0].items.isEmpty())
        assertEquals(
            listOf("recent", "🙂"),
            listOf(
                PickerCatalog.itemsFor(PickerCatalog.symbolTab(0), listOf("recent", "🙂")).first(),
                PickerCatalog.itemsFor(PickerCatalog.symbolTab(0), listOf("recent", "🙂")).last()
            )
        )
        assertEquals(
            PickerData.SYMBOLS_MAP[7],
            PickerCatalog.itemsFor(PickerCatalog.symbolTab(7), emptyList())
        )
    }

    @Test
    fun `dollar and dong are present in both compact pages and the picker`() {
        val compact = PickerCatalog.SYMBOL_PAGE_1_ROWS.flatten() + PickerCatalog.SYMBOL_PAGE_2_ROWS.flatten()
        val picker = PickerCatalog.SYMBOL_TABS.flatMap { it.items }

        assertTrue("$" in compact)
        assertTrue("₫" in compact)
        assertTrue("$" in picker)
        assertTrue("₫" in picker)
        assertEquals(
            PickerCatalog.SYMBOL_PAGE_1_ROWS.flatten().size,
            PickerCatalog.SYMBOL_PAGE_1_ROWS.flatten().toSet().size
        )
        assertEquals(
            PickerCatalog.SYMBOL_PAGE_2_ROWS.flatten().size,
            PickerCatalog.SYMBOL_PAGE_2_ROWS.flatten().toSet().size
        )
    }
}
