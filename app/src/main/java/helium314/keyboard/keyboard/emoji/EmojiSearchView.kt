// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.keyboard_parser.EMOJI_HINT_LABEL
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.keyboard.internal.keyboard_parser.getCode
import helium314.keyboard.keyboard.internal.keyboard_parser.getEmojiDefaultVersion
import helium314.keyboard.keyboard.internal.keyboard_parser.getEmojiKeyDimensions
import helium314.keyboard.keyboard.internal.keyboard_parser.getEmojiNeutralVersion
import helium314.keyboard.keyboard.internal.keyboard_parser.getEmojiPopupSpec
import helium314.keyboard.keyboard.internal.keyboard_parser.loadEmojiDefaultVersionsAndPopupSpecs
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.SingleDictionaryFacilitator
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.splitOnWhitespace
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.DictionaryFactory
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.prefs
import java.text.BreakIterator

/**
 * Emoji search inside the keyboard: a row of emojis and a search box, shown above the keys instead of the suggestion strip.
 * What is typed comes from [helium314.keyboard.latin.LatinIME.onEvent], the text field of the app is not involved.
 */
class EmojiSearchView(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {
    interface Listener {
        fun onEmojiFound(emoji: String)
        fun onLeaveEmojiSearch()
    }

    private lateinit var results: HorizontalScrollView
    private lateinit var textView: TextView
    private lateinit var clearButton: View
    private lateinit var listener: Listener
    private lateinit var keyParams: KeyboardParams
    private lateinit var keySize: Pair<Float, Float>
    private var emojiView: EmojiPageKeyboardView? = null
    private var firstKey: Key? = null
    private var text = ""

    val isSearching get() = isVisible

    override fun onFinishInflate() {
        super.onFinishInflate()
        results = findViewById(R.id.emoji_search_results)
        textView = findViewById(R.id.emoji_search_text)
        clearButton = findViewById(R.id.emoji_search_clear)
        findViewById<View>(R.id.emoji_search_back).setOnClickListener { listener.onLeaveEmojiSearch() }
        clearButton.setOnClickListener { search("") }
    }

    fun start(listener: Listener) {
        this.listener = listener
        setLook()
        createEmojiRow()
        isVisible = true
        search("")
    }

    fun stop() {
        isVisible = false
        results.removeAllViews()
        emojiView = null
        firstKey = null
    }

    /** @return whether the key belongs to the search. Keys that do something else end it. */
    fun onKey(code: Int): Boolean {
        if (code == Constants.CODE_ENTER) firstKey?.let(::pick)
        else search(editSearchText(text, code) ?: return code in LAYOUT_KEYS)
        return true
    }

    fun onText(typed: String) = search(text + typed)

    private fun search(newText: String) {
        text = newText
        clearButton.visibility = if (text.isEmpty()) INVISIBLE else VISIBLE
        val dictionary = dictionaryFor(context)
        textView.text = text
        textView.setHint(if (dictionary == null) R.string.emoji_search_no_dictionary else R.string.emoji_search_title)
        val emojis = if (text.isBlank()) RecentEmojis.get()
            else dictionary?.getSuggestions(text.trim().splitOnWhitespace())?.filter { it.isEmoji }?.map { getEmojiDefaultVersion(it.word) }.orEmpty()
        show(emojis)
    }

    private fun show(emojis: List<String>) {
        val view = emojiView ?: return
        val keyboard = view.keyboard as DynamicGridKeyboard
        view.releaseCurrentKey(false) // it may be gone
        view.cancelLongPress()
        keyboard.removeAllKeys()
        val keys = emojis.map(::createKey)
        keys.forEach(keyboard::addKeyLast)
        firstKey = keys.firstOrNull()
        results.scrollTo(0, 0)
        view.invalidate()
    }

    private fun createKey(emoji: String): Key {
        val popupSpec = getEmojiPopupSpec(emoji)
        val params = Key.KeyParams(emoji, emoji.getCode(), if (popupSpec != null) EMOJI_HINT_LABEL else null, popupSpec,
            Key.LABEL_FLAGS_FONT_NORMAL, keyParams)
        params.mAbsoluteWidth = keySize.first
        params.mAbsoluteHeight = keySize.second
        return params.createKey()
    }

    private fun pick(key: Key) {
        KeyboardSwitcher.getInstance().emojiPalettesView.addRecentKey(key)
        listener.onEmojiFound(if (key.code == KeyCode.MULTIPLE_CODE_POINTS) key.outputText!! else Character.toString(key.code))
    }

    private fun createEmojiRow() {
        val sv = Settings.getValues()
        val width = ResourceUtils.getKeyboardWidth(context, sv)
        // twice as wide as the keyboard, to scroll sideways. A split keyboard has its gap in the middle, so there it has to fit.
        val rowWidth = if (sv.mIsSplitKeyboardEnabled) width else 2 * width
        val template = KeyboardLayoutSet.Builder(context, null).setSubtype(RichInputMethodSubtype.emojiSubtype)
            .setKeyboardGeometry(width, EmojiLayoutParams(resources).emojiKeyboardHeight).build().getKeyboard(KeyboardElement.EMOJI_RECENTS)
        val keyboard = DynamicGridKeyboard.ofRowCount(context.prefs(), template, 1, false, rowWidth)
        val builder = KeyboardBuilder(context, KeyboardParams())
        builder.load(keyboard.mId)
        keyParams = builder.mParams
        keySize = getEmojiKeyDimensions(keyParams, context)
        loadEmojiDefaultVersionsAndPopupSpecs(context)

        val view = EmojiPageKeyboardView(context, null)
        view.background = null
        view.setKeyboard(keyboard)
        view.setEmojiViewCallback(object : EmojiViewCallback {
            override fun onPressKey(key: Key) = Unit
            override fun onReleaseKey(key: Key) = pick(key)
            override fun getDescription(emoji: String): String? {
                if (!Settings.getValues().mShowEmojiDescriptions) return null
                return dictionaryFor(context)?.getWordProperty(getEmojiNeutralVersion(emoji))
                    ?.takeIf { it.mHasShortcuts }?.mShortcutTargets?.firstOrNull()?.mWord
            }
        })
        results.removeAllViews()
        results.addView(view)
        emojiView = view
    }

    private fun setLook() {
        val colors = Settings.getValues().mColors
        val textColor = colors.get(ColorType.EMOJI_SEARCH_TEXT)
        findViewById<View>(R.id.emoji_search_box).background = GradientDrawable().apply {
            setColor(colors.get(ColorType.EMOJI_SEARCH_BACKGROUND))
            cornerRadius = 100 * resources.displayMetrics.density // round ends
        }
        textView.setTextColor(textColor)
        textView.setHintTextColor(textColor and 0xFFFFFF or (0x99 shl 24))
        KeyboardTypeface.customTypeface()?.let { textView.typeface = it }
        findViewById<View>(R.id.emoji_search_cursor).setBackgroundColor(textColor)
        listOf(R.id.emoji_search_back, R.id.emoji_search_clear).forEach { findViewById<ImageButton>(it).setColorFilter(textColor) }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (oldw == 0 || w == oldw || !isSearching) return
        post { // the keyboard was resized
            if (!isSearching) return@post
            createEmojiRow()
            search(text)
        }
    }

    companion object {
        /** they change the keys, not the text */
        private val LAYOUT_KEYS = setOf(KeyCode.SHIFT, KeyCode.CAPS_LOCK, KeyCode.SYMBOL_ALPHA, KeyCode.SYMBOL, KeyCode.ALPHA,
            KeyCode.NUMPAD, KeyCode.NOT_SPECIFIED)

        private var dictionary: SingleDictionaryFacilitator? = null

        private fun dictionaryFor(context: Context): SingleDictionaryFacilitator? {
            val locale = RichInputMethodManager.getInstance().currentSubtype.locale
            if (dictionary?.isForLocale(locale) != true) {
                closeDictionaryFacilitator()
                dictionary = DictionaryInfoUtils.getCachedDictForLocaleAndType(locale, Dictionary.TYPE_EMOJI, context)
                    ?.let { DictionaryFactory.getDictionary(it, locale) }?.let { SingleDictionaryFacilitator(it) }
            }
            return dictionary
        }

        @JvmStatic
        fun closeDictionaryFacilitator() {
            dictionary?.closeDictionaries()
            dictionary = null
        }
    }
}

/** [text] after the key [code] was pressed, null if the key does not change text */
internal fun editSearchText(text: String, code: Int): String? = when {
    code == KeyCode.DELETE -> {
        val characters = BreakIterator.getCharacterInstance().apply { setText(text) }
        characters.last()
        text.substring(0, characters.previous().coerceAtLeast(0))
    }
    code == Constants.CODE_SPACE && (text.isEmpty() || text.endsWith(' ')) -> text
    code >= Constants.CODE_SPACE -> text + Character.toString(code)
    else -> null
}
