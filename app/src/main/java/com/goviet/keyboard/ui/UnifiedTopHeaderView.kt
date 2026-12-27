package com.goviet.keyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.goviet.core.density
import com.goviet.keyboard.util.IconDrawer

/**
 * Programmatic top header: back/toggle/hide buttons, picker tabs and the
 * shortcut toolbar.
 *
 * All tab and shortcut definitions come from [PickerCatalog] and [PanelSlot],
 * and every click is dispatched as a [KeyboardIntent] — the header owns only
 * animation and scroll state.
 */
class UnifiedTopHeaderView(context: Context, private val rootView: KeyboardRootView) : View(context) {

    private val controller: KeyboardController get() = rootView.service.keyboardController

    enum class HeaderMode { SYMBOL_PICKER, EMOJI, STANDARD }

    private val currentHeaderMode: HeaderMode
        get() = when (rootView.state.panel) {
            PanelState.SymbolPicker -> HeaderMode.SYMBOL_PICKER
            PanelState.Emoji -> HeaderMode.EMOJI
            else -> HeaderMode.STANDARD
        }

    private val density get() = context.density

    private var toolbarProgress: Float = 1f  // 0f = fully collapsed to divider, 1f = fully expanded
    private var lastToolbarOpen: Boolean = true
    private var toolbarAnimator: android.animation.ValueAnimator? = null

    private var toggleFlipProgress: Float = 1f
    private var toggleFlipAnimator: android.animation.ValueAnimator? = null

    private var wasBackMode = false
    private var backArrowAlpha: Int = 255
    private var backArrowAnimator: android.animation.ValueAnimator? = null

    private fun setToolbarOpen(open: Boolean) {
        toolbarAnimator?.cancel()
        val target = if (open) 1f else 0f
        toolbarAnimator = android.animation.ValueAnimator.ofFloat(toolbarProgress, target).apply {
            duration = 200
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { anim ->
                toolbarProgress = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
        startToggleFlipAnimation()
    }

    private fun startToggleFlipAnimation() {
        toggleFlipAnimator?.cancel()
        toggleFlipAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { anim ->
                toggleFlipProgress = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    // Touch and Scroll State
    private var scrollOffsetX = 0f
    private var maxScrollX = 0
    private var isScrolling = false
    private var startX = 0f
    private var startScrollX = 0f
    private val touchSlop = 8f * density
    private var pressedButtonId: String? = null

    private val tabScroller = android.widget.OverScroller(context)
    private var tabVelocityTracker: android.view.VelocityTracker? = null

    // Theme state
    private var isDark: Boolean = false
    private var textColor: Int = Color.WHITE
    private var accentColor: Int = Color.BLUE
    private var headerBg: Int = Color.BLACK

    // Paints
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    // Caches to avoid per-frame allocations in onDraw
    private val tmpRect = RectF()
    private val headerBold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val headerNormal = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

    private data class ShortcutSpec(val slot: PanelSlot, val isActive: Boolean) {
        val id: String get() = slot.shortcutId ?: ""
    }

    private var cachedShortcuts: List<ShortcutSpec> = emptyList()
    private var cachedShortcutsPanelState: PanelState? = null
    private var cachedShortcutsLandscape: Boolean? = null

    private fun shortcutSpecs(isLandscape: Boolean): List<ShortcutSpec> {
        val panelState = rootView.state.panel
        if (cachedShortcutsLandscape == isLandscape && cachedShortcutsPanelState == panelState) {
            return cachedShortcuts
        }
        cachedShortcuts = PanelSlot.shortcutButtons(isLandscape).map { slot ->
            ShortcutSpec(slot, slot.panel == panelState)
        }
        cachedShortcutsLandscape = isLandscape
        cachedShortcutsPanelState = panelState
        return cachedShortcuts
    }

    private fun activeTabs(): List<PickerTabSpec> =
        if (currentHeaderMode == HeaderMode.SYMBOL_PICKER) PickerCatalog.SYMBOL_TABS else PickerCatalog.EMOJI_TABS

    init {
        layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, (38 * density).toInt())
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val totalWidth = MeasureSpec.getSize(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)
        val totalHeight = if (heightMode == MeasureSpec.EXACTLY) heightSize else (38 * density).toInt()
        setMeasuredDimension(totalWidth, totalHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        scrollToActiveTab()
    }

    override fun computeScroll() {
        if (tabScroller.computeScrollOffset()) {
            scrollOffsetX = tabScroller.currX.toFloat()
            scrollOffsetX = scrollOffsetX.coerceIn(0f, maxScrollX.toFloat())
            postInvalidateOnAnimation()
        }
    }

    fun updateUI() {
        val isBackMode = rootView.state.panel.isDrawerPanel
        val toolbarOpen = rootView.state.isToolbarOpen
        val toolbarChanged = toolbarOpen != lastToolbarOpen
        lastToolbarOpen = toolbarOpen

        if (isBackMode) {
            toolbarAnimator?.cancel()
            toolbarProgress = 0f
        } else if (toolbarChanged) {
            setToolbarOpen(toolbarOpen)
        } else if (toolbarAnimator == null || !toolbarAnimator!!.isRunning) {
            toolbarProgress = if (toolbarOpen) 1f else 0f
        }

        if (isBackMode && !wasBackMode) {
            backArrowAnimator?.cancel()
            backArrowAnimator = android.animation.ValueAnimator.ofInt(0, 255).apply {
                duration = 150
                addUpdateListener { anim ->
                    backArrowAlpha = anim.animatedValue as Int
                    invalidate()
                }
                start()
            }
        }
        wasBackMode = isBackMode
        scrollToActiveTab()
        invalidate()
    }

    fun updateTheme(isDark: Boolean, textColor: Int, subTextColor: Int, accentColor: Int, headerBg: Int) {
        this.isDark = isDark
        this.textColor = textColor
        this.accentColor = accentColor
        this.headerBg = headerBg
        invalidate()
    }

    private fun scrollToActiveTab() {
        val w = width
        if (w == 0) return
        val backBtnWidth = (44 * density).toInt()
        val availableWidth = w - backBtnWidth
        val tabs = activeTabs()
        val activeTab = if (currentHeaderMode == HeaderMode.SYMBOL_PICKER) {
            rootView.state.activeSymbolsTab
        } else {
            rootView.state.activeEmojiTab
        }
        val tabWidth = (56 * density).toInt()
        val totalTabsWidth = tabs.size * tabWidth
        maxScrollX = Math.max(0, totalTabsWidth - availableWidth)

        if (currentHeaderMode == HeaderMode.SYMBOL_PICKER || currentHeaderMode == HeaderMode.EMOJI) {
            val tabLeft = activeTab * tabWidth
            val tabRight = tabLeft + tabWidth
            if (tabLeft < scrollOffsetX) {
                scrollOffsetX = tabLeft.toFloat()
            } else if (tabRight > scrollOffsetX + availableWidth) {
                scrollOffsetX = (tabRight - availableWidth).toFloat()
            }
        } else {
            scrollOffsetX = 0f
        }
        scrollOffsetX = scrollOffsetX.coerceIn(0f, maxScrollX.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        canvas.drawColor(headerBg)

        paint.color = if (isDark) 0x1AFFFFFF.toInt() else 0x1A000000
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, h - 1f * density, w, h, paint)

        val backBtnWidth = (44 * density).toInt()

        when (currentHeaderMode) {
            HeaderMode.SYMBOL_PICKER, HeaderMode.EMOJI -> {
                val isSymbolMode = currentHeaderMode == HeaderMode.SYMBOL_PICKER
                val tabs = activeTabs()
                val activeTab = if (isSymbolMode) rootView.state.activeSymbolsTab else rootView.state.activeEmojiTab

                // Back Button
                if (pressedButtonId == "back") {
                    paint.color = (textColor and 0x00FFFFFF) or (0x14 shl 24)
                    paint.style = Paint.Style.FILL
                    tmpRect.set(4f * density, 4f * density, 40f * density, h - 4f * density)
                    canvas.drawRoundRect(tmpRect, 8f * density, 8f * density, paint)
                }
                IconDrawer.draw(canvas, context, "arrow_back", 22.5f * density, h / 2f, 18f * density, textColor)

                // Tabs area
                val tabWidth = (56 * density).toInt()
                val inactiveColor = Color.argb(178, Color.red(textColor), Color.green(textColor), Color.blue(textColor))

                canvas.save()
                canvas.clipRect(backBtnWidth.toFloat(), 0f, w, h)
                canvas.translate(-scrollOffsetX, 0f)

                for (i in tabs.indices) {
                    val tab = tabs[i]
                    val isActive = (activeTab == i)
                    val tabLeft = backBtnWidth + i * tabWidth
                    val tabRight = tabLeft + tabWidth
                    val tabCx = (tabLeft + tabRight) / 2f
                    val tabCy = h / 2f

                    val pressedId = "${tab.id}"
                    if (pressedButtonId == pressedId) {
                        paint.color = (textColor and 0x00FFFFFF) or (0x14 shl 24)
                        paint.style = Paint.Style.FILL
                        tmpRect.set(tabLeft + 2f * density, 4f * density, tabRight - 2f * density, h - 4f * density)
                        canvas.drawRoundRect(tmpRect, 6f * density, 6f * density, paint)
                    }

                    if (isActive) {
                        paint.color = accentColor
                        paint.style = Paint.Style.FILL
                        val barW = 18f * density
                        val barH = 2f * density
                        tmpRect.set(tabCx - barW / 2f, h - barH - 2f * density, tabCx + barW / 2f, h - 2f * density)
                        canvas.drawRoundRect(tmpRect, 1f * density, 1f * density, paint)
                    }

                    val baseColor = if (isActive) accentColor else inactiveColor
                    if (tab.isIcon) {
                        IconDrawer.draw(canvas, context, tab.label, tabCx, tabCy, 23f * density, baseColor)
                    } else {
                        textPaint.color = baseColor
                        textPaint.textSize = 14f * density
                        textPaint.typeface = if (isActive) headerBold else headerNormal
                        val baseline = KeyboardUtils.centerBaselineY(tabCy, textPaint)
                        canvas.drawText(tab.label, tabCx, baseline, textPaint)
                    }
                }
                canvas.restore()
            }
            HeaderMode.STANDARD -> {
                val isBackMode = rootView.state.panel.isDrawerPanel
                val toggleCx = 22f * density
                val toggleCy = h / 2f

                if (pressedButtonId == "toggle") {
                    paint.color = (textColor and 0x00FFFFFF) or (0x14 shl 24)
                    paint.style = Paint.Style.FILL
                    tmpRect.set(4f * density, 4f * density, 40f * density, h - 4f * density)
                    canvas.drawRoundRect(tmpRect, 8f * density, 8f * density, paint)
                }

                if (isBackMode) {
                    val tintColor = Color.argb(backArrowAlpha, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
                    IconDrawer.draw(canvas, context, "arrow_back", toggleCx, toggleCy, 16f * density, tintColor)
                } else {
                    canvas.save()
                    val scaleXValue = if (toggleFlipProgress < 0.5f) {
                        1f - toggleFlipProgress * 2f
                    } else {
                        (toggleFlipProgress - 0.5f) * 2f
                    }
                    canvas.scale(scaleXValue, 1f, toggleCx, toggleCy)

                    val pointingRight = if (toggleFlipProgress < 0.5f) {
                        rootView.state.isToolbarOpen
                    } else {
                        !rootView.state.isToolbarOpen
                    }

                    val chevronId = if (pointingRight) "chevron_right" else "chevron_left"
                    IconDrawer.draw(canvas, context, chevronId, toggleCx, toggleCy, 16f * density, textColor)
                    canvas.restore()
                }

                // Right Hide Button
                val hideLeft = w - backBtnWidth
                val hideCx = hideLeft + 22f * density
                val hideCy = h / 2f

                if (pressedButtonId == "hide") {
                    paint.color = (textColor and 0x00FFFFFF) or (0x14 shl 24)
                    paint.style = Paint.Style.FILL
                    tmpRect.set(hideLeft + 4f * density, 4f * density, w - 4f * density, h - 4f * density)
                    canvas.drawRoundRect(tmpRect, 8f * density, 8f * density, paint)
                }

                val hideScale = if (pressedButtonId == "hide") 0.92f else 1.0f
                canvas.save()
                canvas.scale(hideScale, hideScale, hideCx, hideCy)
                IconDrawer.draw(canvas, context, "expand_more", hideCx, hideCy, 16f * density, textColor)
                canvas.restore()

                val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

                // Shortcuts Area & Divider
                if (toolbarProgress > 0f && !isBackMode) {
                    val dividerLeft = 44f * density + 2f * density

                    val dividerW = 1.5f * density
                    paint.color = textColor
                    paint.alpha = (toolbarProgress * 255).toInt().coerceIn(0, 255)
                    paint.style = Paint.Style.FILL
                    val dividerPadding = 10f * density

                    val fullTop = dividerPadding
                    val fullBottom = h - dividerPadding
                    val midY = h / 2f
                    val top = midY - (midY - fullTop) * toolbarProgress
                    val bottom = midY + (fullBottom - midY) * toolbarProgress

                    tmpRect.set(dividerLeft, top, dividerLeft + dividerW, bottom)
                    canvas.drawRoundRect(tmpRect, dividerW / 2f, dividerW / 2f, paint)

                    val shortcutsLeft = 48f * density
                    val shortcutsRight = w - backBtnWidth
                    val availableWidth = shortcutsRight - shortcutsLeft

                    val shortcuts = shortcutSpecs(isLandscape)
                    val itemWidth = availableWidth / shortcuts.size.toFloat()

                    val activeColor = accentColor
                    val inactiveColor = Color.argb(178, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
                    val landscapeMode = rootView.state.settings.landscapeMode

                    for (i in shortcuts.indices) {
                        val spec = shortcuts[i]
                        val specLeft = shortcutsLeft + i * itemWidth
                        val specRight = specLeft + itemWidth
                        val specCx = (specLeft + specRight) / 2f
                        val specCy = h / 2f

                        val collapsedCx = dividerLeft
                        val expandedCx = specCx
                        val animatedCx = collapsedCx + (expandedCx - collapsedCx) * toolbarProgress

                        if (pressedButtonId == spec.id) {
                            paint.color = (textColor and 0x00FFFFFF) or (0x14 shl 24)
                            paint.style = Paint.Style.FILL
                            tmpRect.set(specLeft + 2f * density, 4f * density, specRight - 2f * density, h - 4f * density)
                            canvas.drawRoundRect(tmpRect, 6f * density, 6f * density, paint)
                        }

                        val baseColor = if (spec.isActive) activeColor else inactiveColor
                        val animatedColor = Color.argb(
                            (toolbarProgress * Color.alpha(baseColor)).toInt().coerceIn(0, 255),
                            Color.red(baseColor),
                            Color.green(baseColor),
                            Color.blue(baseColor)
                        )

                        val iconId = PanelSlot.iconId(spec.slot, landscapeMode)
                        IconDrawer.draw(canvas, context, iconId, animatedCx, specCy, 23f * density, animatedColor)
                    }
                }
            }
        }
    }

    private fun findTouchedButtonId(x: Float, y: Float): String? {
        val h = height.toFloat()
        val w = width.toFloat()
        val backBtnWidth = (44 * density).toInt()

        when (currentHeaderMode) {
            HeaderMode.SYMBOL_PICKER, HeaderMode.EMOJI -> {
                if (x < backBtnWidth) {
                    return "back"
                }
                val tabWidth = (56 * density).toInt()
                val scrollX = x + scrollOffsetX - backBtnWidth
                val index = (scrollX / tabWidth).toInt()
                val tabs = activeTabs()
                if (index in tabs.indices) {
                    return tabs[index].id
                }
            }
            HeaderMode.STANDARD -> {
                if (x < backBtnWidth) {
                    return "toggle"
                }
                if (x > w - backBtnWidth) {
                    return "hide"
                }

                val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                val isBackMode = rootView.state.panel.isDrawerPanel

                val shouldShowToolbar = toolbarProgress >= 0.99f && !isBackMode
                if (shouldShowToolbar) {
                    val shortcutsLeft = 48f * density
                    val shortcutsRight = w - backBtnWidth
                    if (x >= shortcutsLeft && x <= shortcutsRight) {
                        val availableWidth = shortcutsRight - shortcutsLeft
                        val shortcuts = shortcutSpecs(isLandscape)
                        val itemWidth = availableWidth / shortcuts.size.toFloat()
                        val index = ((x - shortcutsLeft) / itemWidth).toInt()
                        if (index in shortcuts.indices) {
                            return shortcuts[index].id
                        }
                    }
                }
            }
        }
        return null
    }

    private fun handleButtonClick(id: String) {
        when (id) {
            "back" -> controller.dispatch(KeyboardIntent.BackToLetters)
            "toggle" -> {
                val panel = rootView.state.panel
                if (panel == PanelState.Settings) {
                    if (!rootView.handleSettingsBack()) {
                        controller.dispatch(KeyboardIntent.BackToLetters)
                    }
                } else if (panel.isDrawerPanel) {
                    controller.dispatch(KeyboardIntent.BackToLetters)
                } else {
                    controller.dispatch(KeyboardIntent.ToggleToolbar)
                }
            }
            "hide" -> controller.dispatch(KeyboardIntent.HideKeyboard)
            "layout_mode", "btn_layout_mode" -> controller.dispatch(KeyboardIntent.CycleLandscapeMode)
            else -> {
                val tabPrefix = when {
                    id.startsWith("symbol_tab_") -> "symbol_tab_"
                    id.startsWith("emoji_tab_") -> "emoji_tab_"
                    else -> null
                }
                if (tabPrefix != null) {
                    val index = id.removePrefix(tabPrefix).toIntOrNull() ?: return
                    if (tabPrefix == "symbol_tab_") {
                        controller.dispatch(KeyboardIntent.SelectSymbolTab(index))
                    } else {
                        controller.dispatch(KeyboardIntent.SelectEmojiTab(index))
                    }
                } else {
                    PanelSlot.byShortcutId(id)?.let { controller.onShortcut(it) }
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        val backBtnWidth = (44 * density).toInt()

        val isTabScrollMode = (currentHeaderMode == HeaderMode.SYMBOL_PICKER || currentHeaderMode == HeaderMode.EMOJI)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = x
                startScrollX = scrollOffsetX
                isScrolling = false

                tabScroller.forceFinished(true)
                if (isTabScrollMode) {
                    val w = width
                    val availableWidth = w - backBtnWidth
                    val tabCount = activeTabs().size
                    val tabWidth = (56 * density).toInt()
                    val totalTabsWidth = tabCount * tabWidth
                    maxScrollX = Math.max(0, totalTabsWidth - availableWidth)

                    if (tabVelocityTracker == null) {
                        tabVelocityTracker = android.view.VelocityTracker.obtain()
                    } else {
                        tabVelocityTracker?.clear()
                    }
                    tabVelocityTracker?.addMovement(event)
                }

                pressedButtonId = findTouchedButtonId(x, y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isTabScrollMode && x >= backBtnWidth) {
                    tabVelocityTracker?.addMovement(event)
                    val dx = startX - x
                    if (!isScrolling && Math.abs(dx) > touchSlop) {
                        isScrolling = true
                        pressedButtonId = null
                    }
                    if (isScrolling) {
                        scrollOffsetX = (startScrollX + dx).coerceIn(0f, maxScrollX.toFloat())
                        invalidate()
                    } else {
                        val touchedId = findTouchedButtonId(x, y)
                        if (pressedButtonId != touchedId) {
                            pressedButtonId = touchedId
                            invalidate()
                        }
                    }
                } else {
                    val touchedId = findTouchedButtonId(x, y)
                    if (pressedButtonId != touchedId) {
                        pressedButtonId = touchedId
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (isTabScrollMode) {
                    tabVelocityTracker?.addMovement(event)
                    if (isScrolling) {
                        tabVelocityTracker?.computeCurrentVelocity(1000)
                        val xVelocity = tabVelocityTracker?.xVelocity ?: 0f
                        tabScroller.fling(
                            scrollOffsetX.toInt(), 0,
                            -xVelocity.toInt(), 0,
                            0, maxScrollX,
                            0, 0
                        )
                        postInvalidateOnAnimation()
                        isScrolling = false
                    } else {
                        val touchedId = findTouchedButtonId(x, y)
                        if (touchedId != null && touchedId == pressedButtonId) {
                            handleButtonClick(touchedId)
                        }
                    }
                    tabVelocityTracker?.recycle()
                    tabVelocityTracker = null
                } else {
                    if (isScrolling) {
                        isScrolling = false
                    } else {
                        val touchedId = findTouchedButtonId(x, y)
                        if (touchedId != null && touchedId == pressedButtonId) {
                            handleButtonClick(touchedId)
                        }
                    }
                }
                pressedButtonId = null
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                isScrolling = false
                pressedButtonId = null
                tabVelocityTracker?.recycle()
                tabVelocityTracker = null
                invalidate()
            }
        }
        return true
    }
}
