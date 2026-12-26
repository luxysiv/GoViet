package com.goviet.keyboard.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KeyboardLayoutCurrencyTest {

    private fun keyCodes(page: LetterPage): List<String> =
        KeyboardLayout.buildKeyRows(
            page = page,
            shiftState = 0,
            languageMode = "VIE",
            imeOptions = 0,
            inputType = 0
        ).first.map { it.code }

    @Test
    fun `dollar and dong are both visible on the symbol pages`() {
        val page1 = keyCodes(LetterPage.SYMBOLS_1)
        val page2 = keyCodes(LetterPage.SYMBOLS_2)

        assertTrue("page 1 should show \$ directly", "$" in page1)
        assertTrue("page 2 should show ₫ directly", "₫" in page2)
    }

    @Test
    fun `symbol key count keeps the shared row geometry`() {
        val (keys, rows) = KeyboardLayout.buildKeyRows(
            page = LetterPage.SYMBOLS_1,
            shiftState = 0,
            languageMode = "VIE",
            imeOptions = 0,
            inputType = 0
        )
        assertEquals(5, rows.size)
        assertEquals(keys.size, rows.sumOf { it.size })
        assertEquals(listOf(10, 10, 9, 9, 5), rows.map { it.size })
    }
}
