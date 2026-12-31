// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import java.io.IOException
import android.os.Build
import android.graphics.ImageDecoder
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.scale
import helium314.keyboard.keyboard.ColorSetting
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.FileUtils
import helium314.keyboard.latin.settings.Settings
import java.io.File
import kotlin.collections.sumOf // not the one for floats from this package
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Themes made from a picture: the picture is a file, and the colors to go with it are stored like those of any user theme with the same name. */
object ThemePictures {
    const val FILE_PREFIX = "theme_picture_"
    private const val MAX_SIZE = 1800 // px, more is not visible behind keys
    private const val SAMPLE = 48
    private val cache = HashMap<String, Bitmap>()

    private fun file(context: Context, name: String) = File(DeviceProtectedUtils.getFilesDir(context), FILE_PREFIX + name)

    fun names(context: Context): List<String> = DeviceProtectedUtils.getFilesDir(context)?.list().orEmpty()
        .filter { it.startsWith(FILE_PREFIX) }.map { it.removePrefix(FILE_PREFIX) }.sortedWith(compareBy({ it.length }, { it }))

    fun bitmap(context: Context, name: String): Bitmap? = synchronized(cache) {
        cache[name] ?: file(context, name).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }?.also { cache[name] = it }
    }

    fun drawable(context: Context, name: String): Drawable? = bitmap(context, name)?.let { picture ->
        val background = KeyboardTheme.readUserColors(context.prefs(), name).firstOrNull { it.name == KeyboardTheme.COLOR_BACKGROUND }?.color
        PictureDrawable(picture, fit(context, name), background ?: Color.BLACK)
    }

    fun fit(context: Context, name: String) = PictureFit.parse(context.prefs().getString(Settings.PREF_PICTURE_FIT_PREFIX + name, null))

    fun setFit(context: Context, name: String, fit: PictureFit) = context.prefs().edit { putString(Settings.PREF_PICTURE_FIT_PREFIX + name, fit.toString()) }

    /** Copies the picture and stores its colors, not to be called on the main thread. Returns the name of the new theme, or null if it is not a picture. */
    fun add(context: Context, uri: Uri): String? {
        val temp = File(context.cacheDir, "theme_picture")
        val number = generateSequence(1) { it + 1 }.first { !file(context, "Picture $it").exists() }
        val name = "Picture $number"
        try {
            FileUtils.copyContentUriToNewFile(uri, context, temp)
            val picture = decode(temp) ?: return null
            if (!file(context, name).outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }) throw IOException("not written")
            KeyboardTheme.storeUserColors(context.prefs(), name, colorsFor(pixels(picture)))
            return name
        } catch (e: Exception) {
            Log.w("ThemePictures", "could not use picture", e)
            file(context, name).delete()
            return null
        } finally {
            temp.delete()
        }
    }

    private fun decode(file: File): Bitmap? {
        fun sampleSize(width: Int, height: Int) = max(1, max(width, height) / MAX_SIZE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) // turns photos the right way up
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
            }
        // shortcut: photos taken upright lie on their side on Android 8, use ExifInterface if anyone has that
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sampleSize(options.outWidth, options.outHeight) })
    }

    @Throws(IOException::class)
    fun copy(context: Context, from: String, to: String) {
        file(context, from).copyTo(file(context, to))
        setFit(context, to, fit(context, from))
    }

    /** after files were replaced */
    fun clearCache() = synchronized(cache) { cache.clear() }

    fun remove(context: Context, name: String) {
        synchronized(cache) { cache.remove(name) }
        file(context, name).delete()
        context.prefs().edit { remove(Settings.PREF_PICTURE_FIT_PREFIX + name); remove(Settings.PREF_PART_COLORS_PREFIX + name) }
    }

    private fun pixels(picture: Bitmap): IntArray {
        val small = picture.scale(SAMPLE, SAMPLE)
        return IntArray(SAMPLE * SAMPLE).also { small.getPixels(it, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE) }
    }

    /** sets of colors that go with the picture of this theme, the first one is what a new theme gets */
    fun palettes(context: Context, name: String): List<List<ColorSetting>> = bitmap(context, name)?.let { palettesFor(pixels(it)) }.orEmpty()

    fun colorsFor(pixels: IntArray): List<ColorSetting> = palettesFor(pixels).first()

    /**
     * See-through keys that are darker than a dark and lighter than a light picture, with its strongest colors that stand out as accent.
     * Then the same with keys in the accent color, with solid keys, and the other way round: light keys on a dark picture.
     */
    fun palettesFor(pixels: IntArray): List<List<ColorSetting>> {
        val average = averageOf(pixels.toList())
        val dark = ColorUtils.calculateLuminance(average) < 0.35
        val found = pixels.filter { saturation(it) > 50 }.groupBy { Triple(Color.red(it) / 32, Color.green(it) / 32, Color.blue(it) / 32) }.values
            .sortedByDescending { group -> group.sumOf { saturation(it) } }.map { averageOf(it) }
            .filter { ColorUtils.calculateContrast(it, average) > 1.9 }
        val accents = found.fold(emptyList<Int>()) { chosen, color -> if (chosen.size < MAX_ACCENTS && chosen.all { distance(it, color) > 90 }) chosen + color else chosen }
            .ifEmpty { listOf(if (dark) Color.WHITE else INK) }
        val main = accents.first()
        return accents.map { palette(average, dark, it) } + listOf(
            palette(average, dark, main, tint = main), // keys with a touch of the accent
            palette(average, dark, main, keyAlpha = 255),
            palette(average, !dark, main),
            palette(average, !dark, main, keyAlpha = 235, tint = main),
        )
    }

    private fun palette(average: Int, darkKeys: Boolean, accent: Int, keyAlpha: Int = 170, tint: Int? = null): List<ColorSetting> {
        val toward = if (darkKeys) Color.BLACK else Color.WHITE
        val base = if (tint == null) average else ColorUtils.blendARGB(average, tint, 0.6f)
        // the lightness of the average decides whether a key gets dark or light enough for its letters
        val far = if (darkKeys == ColorUtils.calculateLuminance(base) < 0.35) 0.55f else 0.8f
        val keys = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(base, toward, far), keyAlpha)
        val functional = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(base, toward, far + 0.15f), min(255, keyAlpha + 20))
        val text = if (darkKeys) Color.WHITE else INK
        return mapOf(
            KeyboardTheme.COLOR_BACKGROUND to average, KeyboardTheme.COLOR_KEYS to keys, KeyboardTheme.COLOR_SPACEBAR to keys,
            KeyboardTheme.COLOR_FUNCTIONAL_KEYS to functional, KeyboardTheme.COLOR_ACCENT to accent, KeyboardTheme.COLOR_GESTURE to accent,
            KeyboardTheme.COLOR_TEXT to text, KeyboardTheme.COLOR_HINT_TEXT to text, KeyboardTheme.COLOR_SUGGESTION_TEXT to listOf(Color.WHITE, INK).maxBy { ColorUtils.calculateContrast(it, average) },
            KeyboardTheme.COLOR_SPACEBAR_TEXT to text,
        ).map { ColorSetting(it.key, false, it.value) }
    }

    private val INK = Color.rgb(17, 17, 17)
    private const val MAX_ACCENTS = 4

    private fun distance(a: Int, b: Int) = abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b))

    private fun saturation(c: Int) = maxOf(Color.red(c), Color.green(c), Color.blue(c)) - minOf(Color.red(c), Color.green(c), Color.blue(c))

    private fun averageOf(colors: List<Int>) = Color.rgb(colors.sumOf { Color.red(it) } / colors.size,
        colors.sumOf { Color.green(it) } / colors.size, colors.sumOf { Color.blue(it) } / colors.size)
}

/** the picture as the user placed it, on the [background] color of the theme */
private class PictureDrawable(private val picture: Bitmap, private val fit: PictureFit, private val background: Int) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val place = fit.place(picture.width, picture.height, bounds.width().toFloat(), bounds.height().toFloat())
        place.offset(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.save()
        canvas.clipRect(bounds)
        canvas.drawColor(background)
        canvas.drawBitmap(picture, null, place, paint)
        canvas.restore()
    }
    override fun getIntrinsicWidth() = picture.width
    override fun getIntrinsicHeight() = picture.height
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
