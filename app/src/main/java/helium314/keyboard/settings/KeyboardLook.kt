// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.getTransitionAnimationScale
import helium314.keyboard.latin.utils.PictureFit
import helium314.keyboard.latin.utils.ThemePictures
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import kotlin.math.roundToInt

/** The settings wear the theme of the keyboard: its colors, and its picture if it has one. */
data class KeyboardLook(val background: Color, val keys: Color, val functional: Color, val text: Color, val accent: Color, val picture: ImageBitmap? = null, val fit: PictureFit = PictureFit()) {
    constructor(colors: Colors, picture: ImageBitmap?, fit: PictureFit) : this(
        Color(colors.get(ColorType.MAIN_BACKGROUND)), Color(colors.get(ColorType.KEY_BACKGROUND)), Color(colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND)),
        Color(colors.get(ColorType.KEY_TEXT)), Color(colors.get(ColorType.ACTION_KEY_BACKGROUND)), picture, fit
    )
}

private fun contrast(a: Color, b: Color) = ColorUtils.calculateContrast(a.compositeOver(b).toArgb(), b.copy(alpha = 1f).toArgb())
private fun readableOn(color: Color) = if (contrast(Color.White, color) > contrast(Color.Black, color)) Color.White else Color.Black

/** [ink] is the text, panes and lines are ink with little opacity */
fun colorSchemeFor(background: Color, text: Color, accent: Color): ColorScheme {
    val ink = if (contrast(text, background) >= MIN_TEXT_CONTRAST) text else readableOn(background)
    fun ink(alpha: Float) = ink.copy(alpha = alpha).compositeOver(background)
    val pane = ink(PANE_ALPHA)
    // an accent that would vanish in a pane moves toward the text color until it is visible
    val primary = generateSequence(0f) { it + 0.1f }.takeWhile { it <= 1f }
        .map { Color(ColorUtils.blendARGB(accent.toArgb(), ink.toArgb(), it)) }.firstOrNull { contrast(it, pane) >= MIN_ACCENT_CONTRAST } ?: ink
    val base = if (background.luminance() < 0.4f) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary, onPrimary = readableOn(primary), primaryContainer = ink(0.24f), onPrimaryContainer = ink,
        secondary = primary, onSecondary = readableOn(primary), secondaryContainer = ink(0.3f), onSecondaryContainer = ink,
        tertiary = primary, onTertiary = readableOn(primary), tertiaryContainer = ink(0.24f), onTertiaryContainer = ink,
        background = Color.Transparent, onBackground = ink, surface = background, onSurface = ink, surfaceTint = Color.Transparent,
        surfaceVariant = ink(0.16f), onSurfaceVariant = ink(0.9f), outline = ink(0.55f), outlineVariant = ink(0.22f),
        surfaceContainerLowest = background, surfaceContainerLow = ink(0.05f), surfaceContainer = ink(0.07f),
        surfaceContainerHigh = ink(0.09f), surfaceContainerHighest = ink(0.16f),
    )
}

private const val MIN_TEXT_CONTRAST = 4.5
private const val MIN_ACCENT_CONTRAST = 3.0
private const val PANE_ALPHA = 0.07f
private const val MELT_MS = 450
val PANE_SHAPE = RoundedCornerShape(22.dp)
/** lines get hard to read when they are longer */
val CONTENT_WIDTH = 860.dp

/** a see-through pane, what the settings are made of */
@Composable
fun Modifier.pane(shape: RoundedCornerShape = PANE_SHAPE): Modifier {
    val ink = MaterialTheme.colorScheme.onBackground
    return clip(shape).background(ink.copy(alpha = PANE_ALPHA)).border(1.dp, ink.copy(alpha = 0.08f), shape)
}

@Composable
fun KeyboardLookTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val changes = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val look = remember(changes, LocalConfiguration.current, SettingsActivity.forceNight, SettingsActivity.forceTheme) {
        val prefs = ctx.prefs()
        val name = SettingsActivity.forceTheme ?: prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)!!
        KeyboardLook(KeyboardTheme.getColorsForCurrentTheme(ctx), ThemePictures.bitmap(ctx, name)?.asImageBitmap(), ThemePictures.fit(ctx, name))
    }
    // one theme melts into the next, unless Android's animations are off
    val melt = tween<Color>((MELT_MS * getTransitionAnimationScale(ctx)).toInt())
    val background by animateColorAsState(look.background, melt)
    val text by animateColorAsState(look.text, melt)
    val accent by animateColorAsState(look.accent, melt)
    val functional by animateColorAsState(look.functional.copy(alpha = 1f), melt)
    val scheme = remember(background, text, accent) { colorSchemeFor(background, text, accent) }

    val activity = ctx.getActivity()
    val lightBars = scheme.onBackground.luminance() < 0.5f
    SideEffect {
        activity?.window?.let {
            WindowCompat.getInsetsController(it, it.decorView).run { isAppearanceLightStatusBars = lightBars; isAppearanceLightNavigationBars = lightBars }
        }
    }
    val type = Typography()
    MaterialTheme(scheme, typography = type.copy(
        displayMedium = type.displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineLarge = type.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        titleLarge = type.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
        titleMedium = type.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        titleSmall = type.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    )) {
        Box(Modifier.fillMaxSize().background(background)) {
            look.picture?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
            Box(Modifier.matchParentSize().drawBehind {
                // over a picture, enough of its own color that text stays readable
                if (look.picture != null) drawRect(background.copy(alpha = 0.8f))
                drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent), Offset(size.width, 0f), size.maxDimension * 0.62f))
                drawRect(Brush.radialGradient(listOf(functional.copy(alpha = 0.35f), Color.Transparent), Offset(0f, size.height), size.maxDimension * 0.6f))
            })
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground) { content() }
        }
    }
}

/** the colors of the theme called [name], to draw it with [KeyboardPicture] */
@Composable
fun rememberKeyboardLook(name: String, isNight: Boolean = false): KeyboardLook {
    val ctx = LocalContext.current
    val changes = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    return remember(name, isNight, changes) {
        val prefs = ctx.prefs()
        val style = prefs.getString(Settings.PREF_THEME_STYLE, Defaults.PREF_THEME_STYLE)!!
        KeyboardLook(KeyboardTheme.getThemeColors(name, style, ctx, prefs, isNight), ThemePictures.bitmap(ctx, name)?.asImageBitmap(), ThemePictures.fit(ctx, name))
    }
}

/** the [picture] as it lies behind the keys */
@Composable
fun PlacedPicture(picture: ImageBitmap, fit: PictureFit, modifier: Modifier) = Canvas(modifier.clipToBounds()) {
    val place = fit.place(picture.width, picture.height, size.width, size.height)
    drawImage(picture, dstOffset = IntOffset(place.left.roundToInt(), place.top.roundToInt()),
        dstSize = IntSize(place.width().roundToInt(), place.height().roundToInt()), filterQuality = FilterQuality.Medium)
}

/** A small picture of a keyboard. Sizes are in parts of its width, which is 200. */
@Composable
fun KeyboardPicture(look: KeyboardLook, description: String, modifier: Modifier = Modifier) {
    val corners = Settings.getValues().mKeyCorners / LocalContext.current.resources.displayMetrics.density / 3.2f
    val alpha = Settings.getValues().mKeyAlpha
    val fill = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val letter = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) } }
    Box(modifier.aspectRatio(200f / 94f).background(look.background).semantics { contentDescription = description }) {
        look.picture?.let { PlacedPicture(it, look.fit, Modifier.matchParentSize()) }
        Box(Modifier.matchParentSize().drawBehind {
            val unit = size.width / 200f
            letter.color = look.text.toArgb()
            letter.textSize = 8.5f * unit
            drawIntoCanvas { canvas ->
                fun key(x: Float, y: Float, width: Float, color: Color, label: String? = null) {
                    fill.color = if (alpha < 0) color.toArgb() else ColorUtils.setAlphaComponent(color.toArgb(), alpha)
                    val rect = RectF(x * unit, y * unit, (x + width) * unit, (y + 15) * unit)
                    val radius = corners.coerceAtMost(7.5f) * unit
                    canvas.nativeCanvas.drawRoundRect(rect, radius, radius, fill)
                    if (label != null) canvas.nativeCanvas.drawText(label, rect.centerX(), (y + 10.7f) * unit, letter)
                }
                LETTERS.forEachIndexed { row, letters ->
                    val start = 4f + (10 - letters.length) * 9.6f
                    letters.forEachIndexed { i, c -> key(start + i * 19.2f, 20f + row * 18, 17f, look.keys, c.toString()) }
                }
                key(4f, 56f, 26f, look.functional); key(170f, 56f, 26f, look.functional)
                key(4f, 74f, 26f, look.functional); key(33f, 74f, 17f, look.functional); key(53f, 74f, 94f, look.keys); key(150f, 74f, 17f, look.functional)
                key(170f, 74f, 26f, look.accent)
                fill.color = look.accent.toArgb()
                canvas.nativeCanvas.drawCircle(186 * unit, 10 * unit, 4 * unit, fill)
            }
        })
    }
}

private val LETTERS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
