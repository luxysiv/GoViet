package com.goviet.keyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import com.goviet.core.AppPreferences
import com.goviet.core.density

/**
 * Base of every panel drawn on [KeyboardCanvasView].
 *
 * A panel used to be its own `View`, so the keyboard carried seven Views whose
 * theme setters, layout passes, animations and accessibility delegates all had
 * to be kept in sync by [KeyboardRootView]. Now there is exactly one canvas
 * View; each panel is a scene that draws and hit-tests itself on that canvas,
 * and the host supplies [context], [density], size and invalidation.
 */
abstract class BaseKeyGridView(val host: View) {

    // Theme and style properties
    open var isDark: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var textColor: Int = 0xFFFFFFFF.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var subTextColor: Int = 0x80FFFFFF.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var panelBgColor: Int = 0xFF1E2431.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var keyBgColor: Int = 0xFF2E3544.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var keyPressedBgColor: Int = 0xFF454E63.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var functionalKeyBgColor: Int = 0xFF1E2431.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var functionalKeyPressedBgColor: Int = 0xFF283144.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }
    open var activeAccentColor: Int = 0xFF1E2431.toInt()
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }

    open var currentTheme: KeyboardTheme = KeyboardTheme(
        textColor = textColor,
        subTextColor = subTextColor,
        keyBgColor = keyBgColor,
        keyPressedBgColor = keyPressedBgColor,
        functionalKeyBgColor = functionalKeyBgColor,
        functionalKeyPressedBgColor = functionalKeyPressedBgColor,
        activeAccentColor = activeAccentColor,
        isDark = isDark
    )
    open var keyStyle: Int = 0
        set(value) {
            if (field != value) {
                field = value
                showKeyBorders = (value == 0)
                if (!suppressThemeInvalidate) invalidate()
            }
        }

    open var showKeyBorders: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                if (!suppressThemeInvalidate) invalidate()
            }
        }

    // When true, per-property setters skip their own invalidate(); used by
    // updateTheme() so a theme switch costs exactly one redraw, not one per
    // changed color. Property logic (e.g. keyStyle -> showKeyBorders) still runs.
    private var suppressThemeInvalidate = false

    val context: Context get() = host.context
    protected val density get() = context.density
    protected val keyCornerRadius get() = 10f * density

    /** Current size of the host canvas, in pixels. */
    var width: Int = 0
        private set
    var height: Int = 0
        private set

    protected val boldTypeface: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    protected val normalTypeface: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    protected val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val textPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = boldTypeface
    }

    protected val drawRect: RectF = RectF()
    protected val shadowDrawRect: RectF = RectF()

    init {
        keyStyle = AppPreferences.getKeyStyle()
        showKeyBorders = (keyStyle == 0)
    }

    fun invalidate() = host.invalidate()
    fun postInvalidateOnAnimation() = host.postInvalidateOnAnimation()

    /** Notifies the host canvas that its size changed. */
    fun resize(w: Int, h: Int) {
        if (width == w && height == h) return
        width = w
        height = h
        onSizeChanged(w, h)
    }

    open fun onSizeChanged(w: Int, h: Int) {}
    open fun draw(canvas: Canvas) {}
    open fun onTouch(event: MotionEvent): Boolean = false
    open fun computeScroll() {}
    open fun onDetached() {}
    open fun dispatchHoverEvent(event: MotionEvent): Boolean = false
    internal open fun accessibilityCells(): List<KeyGridCell> = emptyList()

    /** Attaches this scene's accessibility delegate when the panel becomes active. */
    open fun attachAccessibility() {}
    open fun invalidateAccessibility() {}

    open fun updateTheme(theme: KeyboardTheme) {
        val latestStyle = AppPreferences.getKeyStyle()
        var changed = false
        if (keyStyle != latestStyle) {
            keyStyle = latestStyle
            showKeyBorders = (keyStyle == 0)
            changed = true
        }
        if (this.currentTheme == theme && !changed) return
        suppressThemeInvalidate = true
        try {
            this.textColor = theme.textColor
            this.subTextColor = theme.subTextColor
            this.keyBgColor = theme.keyBgColor
            this.keyPressedBgColor = theme.keyPressedBgColor
            this.functionalKeyBgColor = theme.functionalKeyBgColor
            this.functionalKeyPressedBgColor = theme.functionalKeyPressedBgColor
            this.activeAccentColor = theme.activeAccentColor
            this.isDark = theme.isDark
            this.currentTheme = theme
        } finally {
            suppressThemeInvalidate = false
        }
        invalidate()
    }

    protected fun computeScaledRect(
        cx: Float, cy: Float, w: Float, h: Float, scale: Float
    ) {
        drawRect.set(
            cx - w * scale / 2f,
            cy - h * scale / 2f,
            cx + w * scale / 2f,
            cy + h * scale / 2f
        )
    }

    protected fun drawKeyBackgroundScaled(
        canvas: Canvas,
        key: Key,
        scale: Float = if (key.isPressed) 0.96f else 1.0f,
        cornerRadius: Float = keyCornerRadius
    ) {
        val bgColor = if (key.isFunctional || key.isSpecialEnter) functionalKeyBgColor else keyBgColor
        val pressedBg = if (key.isFunctional || key.isSpecialEnter) functionalKeyPressedBgColor else keyPressedBgColor

        KeyRenderer.drawStandardKey(
            canvas = canvas,
            drawRect = drawRect,
            shadowRect = key.shadowRect,
            cornerRadius = cornerRadius,
            density = density,
            isDark = isDark,
            keyStyle = keyStyle,
            isPressed = key.isPressed,
            isFunctional = key.isFunctional,
            isSpecialEnter = key.isSpecialEnter,
            bgColor = bgColor,
            pressedBgColor = pressedBg
        )
    }
}
