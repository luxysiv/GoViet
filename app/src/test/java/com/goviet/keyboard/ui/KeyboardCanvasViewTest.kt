package com.goviet.keyboard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import com.goviet.core.density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The seven panels are now scenes on one canvas View.
 *
 * What is worth pinning is that the host really is a single View and that
 * switching [PanelState] routes draw, touch and accessibility to the matching
 * scene instead of leaving a hidden View or a stale delegate behind.
 */
@RunWith(RobolectricTestRunner::class)
class KeyboardCanvasViewTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun canvas(): KeyboardCanvasView {
        val view = KeyboardCanvasView(context)
        val widthPx = (360f * context.density).toInt()
        val heightPx = (255f * context.density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        return view
    }

    @Test
    fun `every panel state resolves to one of the seven scenes`() {
        val view = canvas()
        val scenes = listOf(
            PanelState.Letters, PanelState.SymbolPage, PanelState.SymbolPicker,
            PanelState.Emoji, PanelState.Tpad, PanelState.Clipboard,
            PanelState.EditPad, PanelState.Settings
        ).map { view.scene(it) }.distinct()

        assertEquals(7, scenes.size)
        assertTrue(scenes.all { it.host === view })
    }

    @Test
    fun `switching panel swaps the accessibility cells of the canvas`() {
        val view = canvas()
        val tpad = view.scene(PanelState.Tpad) as TraditionalTpadView
        val picker = view.scene(PanelState.SymbolPicker) as SymbolsPickerGridView
        picker.symbolsList = listOf("!", "?")

        view.panel = PanelState.Tpad
        val padCells = view.accessibilityCells()
        assertEquals(16, padCells.size)
        assertEquals(tpad.accessibilityCells().map { it.description }, padCells.map { it.description })

        view.panel = PanelState.SymbolPicker
        val pickerCells = view.accessibilityCells()
        assertEquals(picker.accessibilityCells().map { it.description }, pickerCells.map { it.description })
        assertEquals("!", pickerCells.first().description.toString())
    }

    @Test
    fun `drawing and touching the canvas go to the active scene`() {
        val view = canvas()
        val tpad = view.scene(PanelState.Tpad) as TraditionalTpadView
        val typed = mutableListOf<String>()
        tpad.onKey = { typed.add(it) }
        view.panel = PanelState.Tpad

        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val key = tpad.laidOutKeys().first { it.code == "7" }
        val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, key.visualRect.centerX(), key.visualRect.centerY(), 0)
        val up = MotionEvent.obtain(0L, 1L, MotionEvent.ACTION_UP, key.visualRect.centerX(), key.visualRect.centerY(), 0)
        view.onTouchEvent(down)
        view.onTouchEvent(up)
        down.recycle()
        up.recycle()

        assertEquals(listOf("7"), typed)
    }
}
