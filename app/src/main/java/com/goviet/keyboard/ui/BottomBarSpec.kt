package com.goviet.keyboard.ui

/**
 * The bottom row of the full-width panels.
 *
 * Emoji uses a 5-key row; the symbol picker keeps its 6-key row with a comma.
 * Both are described by one ordered slot list so their weights and key codes
 * cannot drift apart.
 */
data class BottomBarSpec(
    val switchKeyCode: String,
    val switchKeyLabel: String,
    val enterLabel: String,
    val hasComma: Boolean = false
) {
    private data class Slot(
        val code: String,
        val label: String,
        val weight: Float,
        val isFunctional: Boolean = false,
        val isSpecialEnter: Boolean = false
    )

    fun buildKeys(): List<Key> = buildList {
        fun addSlot(slot: Slot) = add(
            Key(
                code = slot.code,
                label = slot.label,
                weight = slot.weight,
                isFunctional = slot.isFunctional,
                isSpecialEnter = slot.isSpecialEnter
            )
        )

        addSlot(Slot("ABC", "ABC", if (hasComma) 1.3f else 1.4f, isFunctional = true))
        if (hasComma) addSlot(Slot(COMMA_CODE, ",", 1.0f))
        addSlot(Slot(switchKeyCode, switchKeyLabel, if (hasComma) 1.1f else 1.2f, isFunctional = true))
        addSlot(Slot("SPACE", "", if (hasComma) 3.4f else 5.5f))
        addSlot(Slot("BACKSPACE", BACKSPACE_GLYPH, 1.2f, isFunctional = true))
        addSlot(Slot("ENTER", enterLabel, if (hasComma) 1.3f else 1.4f, isSpecialEnter = true))
    }

    /**
     * Lays [keys] (from [buildKeys]) into the bottom of a panel [widthPx] wide
     * and [heightPx] tall, and returns the top edge of the row.
     */
    fun layOut(
        keys: List<Key>,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        rowCount: Int,
        verticalSpacingPx: Float
    ): Float {
        if (widthPx <= 0 || heightPx <= 0) return heightPx.toFloat()
        val rowHeight = KeyGeometry.standardRowHeight(
            totalHeightPx = heightPx.toFloat(),
            density = density,
            rowCount = rowCount,
            verticalSpacingPx = verticalSpacingPx
        )
        val rowTop = heightPx - KeyGeometry.panelPaddingPx(density) - rowHeight
        val unitWidth = KeyGeometry.unitWidthForWeights(
            totalWidthPx = widthPx.toFloat(),
            density = density,
            keyCount = keys.size,
            weights = keys.map { it.weight }
        )
        KeyGeometry.layOutWeightedRow(
            keys = keys,
            rowTopPx = rowTop,
            rowHeightPx = rowHeight,
            unitWidthPx = unitWidth,
            spacingPx = KeyGeometry.rowSpacingPx(density),
            paddingPx = KeyGeometry.panelPaddingPx(density),
            density = density
        )
        return rowTop
    }

    companion object {
        const val COMMA_CODE = ","
        const val ROW_COUNT = 5
        const val BACKSPACE_GLYPH = "⌫"

        /** Emoji panel: [ABC] [?123] [Space] [⌫] [↵] */
        fun forEmoji(enterLabel: String) = BottomBarSpec(
            switchKeyCode = "SYM",
            switchKeyLabel = "?123",
            enterLabel = enterLabel,
            hasComma = false
        )

        /** Symbol picker: [ABC] [ , ] [🙂] [Space] [⌫] [↵] */
        fun forSymbols(enterLabel: String) = BottomBarSpec(
            switchKeyCode = "EMOJI",
            switchKeyLabel = "🙂",
            enterLabel = enterLabel,
            hasComma = true
        )
    }
}
