package helium314.keyboard.latin.utils

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.Outline
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.core.content.edit
import androidx.core.view.isGone
import androidx.core.view.isVisible
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.KeyboardWrapperView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.define.DebugFlags
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.setFloatingSize

// todo: add a frame around the keyboard (because other people care more about optics than I do)
object FloatingKeyboardUtils {
    private val TAG = this::class.java.simpleName
    private val windowFrame = Rect()
    private var extraHeight = 0f

    @JvmStatic
    fun setFloating(view: View?) {
        val lp = view?.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        view.getWindowVisibleDisplayFrame(windowFrame)
        extraHeight = getSuggestionStripHeight(view.resources) + getFloatingHandleHeight(view.resources)
        val (x, savedY) = readPosition(
            view.context,
            windowFrame.right - windowFrame.left - Settings.getValues().mFloatingWidth,
            windowFrame.bottom - windowFrame.top - extraHeight.toInt() - Settings.getValues().mFloatingHeight
        )
        // the emoji search is higher than the strip it covers. The saved position stays, to return to it afterwards.
        val searchHeight = getEmojiSearchHeight(view) - getSuggestionStripHeight(view.resources)
        extraHeight += searchHeight.coerceAtLeast(0)
        val y = savedY.coerceAtMost(windowFrame.bottom - windowFrame.top - extraHeight.toInt() - Settings.getValues().mFloatingHeight)
            .coerceAtLeast(0)
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "place floating view at $x, $y, width ${Settings.getValues().mFloatingWidth}, height ${Settings.getValues().mFloatingHeight}")
        ViewLayoutUtils.placeViewAt(view, x, y, Settings.getValues().mFloatingWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        if (view.findViewById<View>(R.id.float_handle_container)?.isVisible == true)
            return
        view.findViewById<View>(R.id.float_handle_container)?.isVisible = true
        view.findViewById<View>(R.id.main_keyboard_frame)?.let { setLook(it) }
        view.findViewById<ImageView>(R.id.drag_handle)?.setDragListener(view)
        view.findViewById<ImageView>(R.id.resize_handle)?.setResizeListener(lp)
        view.findViewById<ImageView>(R.id.close_handle)?.setOnClickListener {
            (KeyboardSwitcher.getInstance().wrapperView as? KeyboardWrapperView)?.keyboardActionListener
                ?.onCodeInput(KeyCode.IME_HIDE_UI, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        }
    }

    /** round corners and colored buttons for the [frame] around the keys and the floating buttons */
    fun setLook(frame: View) {
        frame.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, Settings.getValues().mFloatingCorners)
        }
        frame.clipToOutline = true
        listOf(R.id.close_handle, R.id.drag_handle, R.id.resize_handle).forEach {
            Settings.getValues().mColors.setColor(frame.findViewById<ImageView>(it), ColorType.ONE_HANDED_MODE_BUTTON)
        }
    }

    @JvmStatic
    fun disableFloating(view: View?) {
        val lp = view?.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.width == ViewGroup.LayoutParams.MATCH_PARENT) return // not floating
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "disable floating view")
        lp.width = ViewGroup.LayoutParams.MATCH_PARENT
        lp.height = ViewGroup.LayoutParams.MATCH_PARENT
        lp.leftMargin = 0
        lp.topMargin = 0
        view.findViewById<View>(R.id.float_handle_container)?.isGone = true
        view.findViewById<View>(R.id.main_keyboard_frame)?.clipToOutline = false
    }

    @JvmStatic
    fun getFloatingHandleHeight(resources: Resources) = resources.getDimension(R.dimen.config_floating_handle_height)

    @JvmStatic
    fun readPosition(context: Context, maxX: Int, maxY: Int): Pair<Int, Int> {
        // got a crash report where max was < 0 -> probably some crap like visibleDisplayFrame size 0
        val maxX = maxX.coerceAtLeast(0)
        val maxY = maxY.coerceAtLeast(0)
        val width = context.resources.displayMetrics.widthPixels
        val x = context.prefs().getInt(Settings.PREF_FLOATING_POS_X_PREFIX + width, width / 2)
        val y = context.prefs().getInt(Settings.PREF_FLOATING_POS_Y_PREFIX + width, context.resources.displayMetrics.heightPixels / 2)
        if (x > maxX || y > maxY)
            savePosition(context, maxX, maxY)
        return x.coerceIn(0, maxX) to y.coerceIn(0, maxY)
    }

    private fun savePosition(context: Context, x: Int, y: Int) {
        val width = context.resources.displayMetrics.widthPixels
        context.prefs().edit {
            putInt(Settings.PREF_FLOATING_POS_X_PREFIX + width, x)
            putInt(Settings.PREF_FLOATING_POS_Y_PREFIX + width, y)
        }
    }

    private fun getEmojiSearchHeight(view: View): Int {
        val search = view.findViewById<View>(R.id.emoji_search_view)?.takeIf { it.isVisible } ?: return 0
        search.measure(View.MeasureSpec.makeMeasureSpec(Settings.getValues().mFloatingWidth, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        return search.measuredHeight
    }

    private fun getSuggestionStripHeight(resources: Resources) =
        if (Settings.getValues().mToolbarMode == ToolbarMode.HIDDEN) 0
        else resources.getDimension(R.dimen.config_suggestions_strip_height).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun View.setDragListener(view: View) {
        var startX = 0f
        var startY = 0f
        val lp = view.layoutParams as ViewGroup.MarginLayoutParams
        var positionX = 0f
        var positionY = 0f
        setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    // resizing and turning the screen may have moved it since the last drag
                    positionX = lp.leftMargin.toFloat()
                    positionY = lp.topMargin.toFloat()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    startX = event.rawX
                    startY = event.rawY
                    val availableWidth = windowFrame.right - windowFrame.left
                    val availableHeight = windowFrame.bottom - windowFrame.top
                    positionX = (positionX + dx).coerceIn(0f, (availableWidth - view.width).coerceAtLeast(0).toFloat())
                    positionY = (positionY + dy).coerceIn(0f, (availableHeight - view.height).coerceAtLeast(0).toFloat())
                    lp.leftMargin = positionX.toInt()
                    lp.topMargin = positionY.toInt()
                    savePosition(context, lp.leftMargin, lp.topMargin)
                    view.layoutParams = lp // to update immediately
                    true
                }
                else -> false
            }
        }
    }

    /** moves the bottom right corner with the finger */
    @SuppressLint("ClickableViewAccessibility")
    private fun View.setResizeListener(lp: ViewGroup.MarginLayoutParams) {
        var startX = 0f
        var startY = 0f
        var startWidth = 0
        var startHeight = 0
        val density = context.resources.displayMetrics.density
        setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    startWidth = Settings.getValues().mFloatingWidth
                    startHeight = Settings.getValues().mFloatingHeight
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    // avoid setting window outside windowFrame, view behaves strange otherwise
                    val maxWidth = windowFrame.right - windowFrame.left - lp.leftMargin
                    val maxHeight = windowFrame.bottom - windowFrame.top - extraHeight.toInt() - lp.topMargin
                    val newWidth = (startWidth + event.rawX - startX).toInt()
                        .coerceAtLeast((MIN_WIDTH * density).toInt()).coerceAtMost(maxWidth)
                    val newHeight = (startHeight + event.rawY - startY).toInt()
                        .coerceAtLeast((MIN_HEIGHT * density).toInt()).coerceAtMost(maxHeight)
                    if (newWidth != Settings.getValues().mFloatingWidth || newHeight != Settings.getValues().mFloatingHeight) {
                        setFloatingSize(context, newWidth, newHeight)
                        KeyboardSwitcher.getInstance().reloadKeyboard()
                        // updating window is done in updateFloating, called by reloadKeyboard
                    }
                    true
                }
                else -> false
            }
        }
    }

    // smallest size of the keys in dp, still usable and with room for the three buttons
    private const val MIN_WIDTH = 240
    private const val MIN_HEIGHT = 120
}
