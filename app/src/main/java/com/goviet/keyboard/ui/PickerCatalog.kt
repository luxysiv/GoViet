package com.goviet.keyboard.ui

/**
 * One tab definition shared by the header (labels, icons, count, hit testing)
 * and the picker grid (items). Tab count and content can no longer drift apart.
 *
 * An empty [items] list marks the "recent" tab, whose contents come from the
 * user's history instead of a fixed list.
 */
data class PickerTabSpec(
    val id: String,
    val label: String,
    val isIcon: Boolean,
    val items: List<String> = emptyList()
)

object PickerCatalog {

    val SYMBOL_TABS: List<PickerTabSpec> = listOf(
        "recent", "!", "()", "→", "±", "①", "◇", "₫", "©"
    ).mapIndexed { index, label ->
        PickerTabSpec(
            id = "symbol_tab_$index",
            label = label,
            isIcon = label == "recent",
            items = PickerData.SYMBOLS_MAP[index] ?: emptyList()
        )
    }

    val EMOJI_TABS: List<PickerTabSpec> = listOf(
        "recent", "smileys", "gestures", "animals", "food",
        "places", "activities", "objects", "symbols", "flags"
    ).mapIndexed { index, icon ->
        PickerTabSpec(
            id = "emoji_tab_$index",
            label = icon,
            isIcon = true,
            items = PickerData.EMOJI_GROUPS.getOrNull(index - 1)?.second ?: emptyList()
        )
    }

    /** The compact two-page symbol layout, from the same catalog as the picker. */
    val SYMBOL_PAGE_1_ROWS: List<List<String>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/"),
        listOf("*", "\"", "'", ":", ";", "!", "?", "\\", "~"),
        listOf("_", "=", "<", ">", "[", "]", "^")
    )

    val SYMBOL_PAGE_2_ROWS: List<List<String>> = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("₫", "`", "|", "^", "°", "{", "}", "€", "£", "¥"),
        listOf("±", "−", "×", "÷", "=", "≠", "≈", "≤", "≥"),
        listOf("∞", "√", "π", "•", "…", "©", "®")
    )

    fun symbolTab(index: Int): PickerTabSpec? = SYMBOL_TABS.getOrNull(index)

    fun emojiTab(index: Int): PickerTabSpec? = EMOJI_TABS.getOrNull(index)

    fun itemsFor(tab: PickerTabSpec?, recent: List<String>): List<String> =
        if (tab == null || tab.items.isEmpty()) recent else tab.items
}
