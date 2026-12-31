// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import helium314.keyboard.settings.TryKeyboardView
import helium314.keyboard.settings.TryKeyboardState
import androidx.compose.foundation.layout.height
import android.view.ViewOutlineProvider
import android.graphics.Outline
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.core.view.doOnLayout
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.settings.setFloatingKeyboardEnabled
import helium314.keyboard.latin.utils.FloatingKeyboardUtils
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.toolbarKeyStrings

/** the keyboard as it looks now, not wider than [maxWidth] */
internal fun createKeyboard(context: Context, maxWidth: Int, state: TryKeyboardState, paint: PaintState? = null): View {
    val sv = Settings.getValues()
    val themed = ContextThemeWrapper(context, KeyboardTheme.getKeyboardTheme(context).mStyleId)
    val frame = LinearLayout(themed)
    frame.orientation = LinearLayout.VERTICAL
    KeyboardLayoutSet.onKeyboardThemeChanged() // gaps are not part of the cache key
    KeyboardIconsSet.instance.loadIcons(themed)
    frame.addView(createToolbar(themed, sv, state, paint))

    val width = ResourceUtils.getKeyboardWidth(context, sv).coerceAtMost(maxWidth)
    val height = ResourceUtils.getKeyboardHeight(context.resources, sv)
    val layouts = KeyboardLayoutSet.Builder(themed, EditorInfo().apply { inputType = EditorInfo.TYPE_CLASS_TEXT })
        .setKeyboardGeometry(width, height)
        .setSubtype(RichInputMethodManager.getInstance().currentSubtype)
        .setVoiceInputKeyEnabled(true)
        .setNumberRowEnabled(sv.mShowsNumberRow)
        .setNumberRowInSymbolsEnabled(sv.mShowsNumberRowInSymbols)
        .setLanguageSwitchKeyEnabled(sv.isLanguageSwitchKeyEnabled)
        .setEmojiKeyEnabled(sv.mShowsEmojiKey)
        .setSplitLayoutEnabled(sv.mIsSplitKeyboardEnabled)
        .build()
    val keys = try {
        TryKeyboardView(themed, layouts, state, paint)
    } catch (e: KeyboardLayoutSet.Companion.KeyboardLayoutSetException) {
        // a broken custom layout or a window without a size. A crash here would take the keyboard down too.
        Log.e("PreviewKeyboard", "no preview for $width x $height, floating ${sv.mIsFloatingKeyboard}", e.cause)
        return frame
    }
    frame.addView(keys, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

    if (sv.mIsFloatingKeyboard) {
        LayoutInflater.from(themed).inflate(R.layout.floating_buttons, frame)
        FloatingKeyboardUtils.setLook(frame)
    } else {
        frame.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, 14 * view.resources.displayMetrics.density)
        }
        frame.clipToOutline = true
    }
    // colors of its own, as they keep a picture in the size of the first view, and the real keyboard has another size
    frame.doOnLayout { KeyboardTheme.getColorsForCurrentTheme(context).setBackground(it, ColorType.MAIN_BACKGROUND) }
    return frame
}

internal fun createToolbar(context: Context, sv: SettingsValues, state: TryKeyboardState, paint: PaintState?): View {
    val height = context.resources.getDimensionPixelSize(R.dimen.config_suggestions_strip_height)
    val toolbar = LinearLayout(context)
    toolbar.gravity = Gravity.END
    sv.mColors.setBackground(toolbar, ColorType.STRIP_BACKGROUND)
    if (paint != null) toolbar.setOnClickListener { paint.pickTopBar() }
    listOfNotNull(ToolbarKey.VOICE.takeIf { !sv.mVoiceKeyNextToSpace }, ToolbarKey.FLOATING).forEach { key ->
        val button = ImageView(context)
        button.scaleType = ImageView.ScaleType.CENTER
        button.setImageDrawable(KeyboardIconsSet.instance.getNewDrawable(toolbarKeyStrings[key], context))
        if (button.drawable != null) sv.mColors.setColor(button, ColorType.TOOL_BAR_KEY)
        button.contentDescription = toolbarKeyStrings[key]!!.getStringResourceOrName("", context)
        button.setOnClickListener {
            if (paint != null) paint.pickTopBar()
            else if (key == ToolbarKey.VOICE) state.onOther()
            else { setFloatingKeyboardEnabled(context, !sv.mIsFloatingKeyboard); updateKeyboard() }
        }
        toolbar.addView(button, height, height)
    }
    toolbar.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height)
    return toolbar
}
