package com.goviet.keyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * The single canvas View that draws and hit-tests every keyboard panel.
 *
 * There used to be seven `View`s stacked in a `FrameLayout`, each with its own
 * theme properties, measure/layout pass, animation and accessibility delegate,
 * while [KeyboardRootView] kept all seven in sync. Now the root owns this one
 * View; each panel is a [BaseKeyGridView] scene that knows how to draw itself
 * onto the shared canvas and answer touches in its own coordinates. Switching
 * panels changes [panel], so there is one `onDraw`, one `onTouchEvent`, one
 * `computeScroll` and one active accessibility delegate for the whole keyboard.
 */
class KeyboardCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var panelBgColor: Int = 0xFF1E2431.toInt()
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val letterScene = StandardLetterGridView(this)
    private val symbolsPickerScene = SymbolsPickerGridView(this)
    private val settingsScene = TraditionalSettingsView(this)
    private val clipboardScene = TraditionalClipboardView(this)
    private val emojiScene = TraditionalEmojiView(this)
    private val editPadScene = TraditionalEditPadView(this)
    private val tpadScene = TraditionalTpadView(this)

    /** Every panel state maps to its scene; letters and symbol pages share one scene. */
    private val scenes: Map<PanelState, BaseKeyGridView> = mapOf(
        PanelState.Letters to letterScene,
        PanelState.SymbolPage to letterScene,
        PanelState.SymbolPicker to symbolsPickerScene,
        PanelState.Settings to settingsScene,
        PanelState.Clipboard to clipboardScene,
        PanelState.Emoji to emojiScene,
        PanelState.EditPad to editPadScene,
        PanelState.Tpad to tpadScene
    )

    private val distinctScenes: List<BaseKeyGridView> = scenes.values.distinct()

    var panel: PanelState = PanelState.Letters
        set(value) {
            if (field != value) {
                field = value
                val next = scenes.getValue(value)
                next.attachAccessibility()
                next.invalidateAccessibility()
                invalidate()
            }
        }

    private val activeScene: BaseKeyGridView get() = scenes.getValue(panel)

    /** Access to a scene for wiring its callbacks from [KeyboardRootView]. */
    internal fun scene(state: PanelState): BaseKeyGridView = scenes.getValue(state)

    /** Keys and cells the screen reader sees on the active panel. */
    internal fun accessibilityCells(): List<KeyGridCell> = activeScene.accessibilityCells()

    fun updateTheme(theme: KeyboardTheme) {
        for (scene in distinctScenes) scene.updateTheme(theme)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        for (scene in distinctScenes) scene.resize(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(panelBgColor)
        activeScene.draw(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = activeScene.onTouch(event)

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        activeScene.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun computeScroll() {
        activeScene.computeScroll()
    }

    override fun onDetachedFromWindow() {
        for (scene in distinctScenes) scene.onDetached()
        super.onDetachedFromWindow()
    }
}
