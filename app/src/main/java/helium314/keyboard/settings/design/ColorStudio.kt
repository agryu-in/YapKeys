// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A color as it is picked. Hue and saturation stay known when the color gets grey or black, where a plain color forgets them. */
internal data class PickedColor(val hue: Float, val saturation: Float, val value: Float, val alpha: Float = 1f) {
    val color get() = Color.hsv(hue, saturation, value, alpha)
    val argb get() = color.toArgb()

    /** the same color again, or [argb] with what it cannot tell taken from this one */
    fun follow(argb: Int): PickedColor {
        if (argb == this.argb) return this
        val new = of(argb)
        return new.copy(hue = if (new.saturation == 0f) hue else new.hue, saturation = if (new.value == 0f) saturation else new.saturation)
    }

    companion object {
        fun of(argb: Int): PickedColor {
            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }
            return PickedColor(hsv[0], hsv[1], hsv[2], (argb ushr 24) / 255f)
        }
    }
}

/** RRGGBB, or AARRGGBB if it is see-through */
internal fun colorCode(argb: Int) = if (argb ushr 24 == 0xFF) "%06X".format(argb and 0xFFFFFF) else "%08X".format(argb)

internal fun readColorCode(code: String): Int? {
    val digits = code.trim().removePrefix("#")
    if (digits.length != 6 && digits.length != 8) return null
    val number = digits.toLongOrNull(16)?.takeIf { it >= 0 } ?: return null
    return (if (digits.length == 6) number or 0xFF000000 else number).toInt()
}

/** the hues of the grid, each from light to dark. Oklab keeps the steps between them even to the eye. */
internal val SHADES: List<Pair<Int, List<Int>>> = run {
    val tones = listOf(0.94f to 0.045f, 0.86f to 0.09f, 0.77f to 0.14f, 0.68f to 0.18f, 0.57f to 0.19f, 0.45f to 0.15f, 0.32f to 0.1f)
    val hues = listOf(
        R.string.paint_red to 25, R.string.paint_orange to 55, R.string.paint_yellow to 92, R.string.paint_lime to 125, R.string.paint_green to 150,
        R.string.paint_teal to 188, R.string.paint_sky to 228, R.string.paint_blue to 262, R.string.paint_purple to 300, R.string.paint_pink to 350,
    ).map { (name, degrees) ->
        val angle = degrees * PI / 180
        name to tones.map { (light, chroma) ->
            Color(light, (chroma * cos(angle)).toFloat(), (chroma * sin(angle)).toFloat(), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb).toArgb()
        }
    }
    val greys = R.string.paint_grey to listOf(1f, 0.86f, 0.7f, 0.54f, 0.38f, 0.22f, 0f).map { Color(it, it, it).toArgb() }
    listOf(greys) + hues
}
private val ALL_SHADES = SHADES.flatMap { it.second }.toSet()
internal fun isShade(color: Int) = color in ALL_SHADES

/** stays as it is from one color to the next */
private var spectrum by mutableStateOf(false)

/** Picks a color on the page, beside what gets it: a grid of shades, or the whole spectrum. [leading] shares the row with that choice. [onPick] is called when the finger goes up. */
@Composable
internal fun ColorStudio(selected: Int?, modifier: Modifier = Modifier, leading: @Composable () -> Unit = {}, onPick: (Int) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            leading()
            Segmented(listOf(R.string.paint_shades to false, R.string.paint_spectrum to true), spectrum) { spectrum = it }
        }
        if (spectrum) Spectrum(selected ?: DEFAULT_COLOR, onPick) else ShadeGrid(selected, onPick)
    }
}

@Composable
private fun ShadeGrid(selected: Int?, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) {
        SHADES.forEach { (name, shades) ->
            Column(Modifier.weight(1f)) {
                shades.forEachIndexed { index, color ->
                    val description = stringResource(R.string.paint_shade, stringResource(name), index + 1)
                    Box(
                        Modifier.fillMaxWidth().height(34.dp).background(Color(color))
                            .selectable(color == selected, role = Role.RadioButton) { onPick(color) }
                            .semantics { contentDescription = description },
                        contentAlignment = Alignment.Center
                    ) {
                        if (color == selected) Box(Modifier.size(12.dp).background(if (Color(color).luminance() > 0.35f) Color.Black else Color.White, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
private fun Spectrum(selected: Int, onPick: (Int) -> Unit) {
    var picked by remember { mutableStateOf(PickedColor.of(selected)) }
    var shown by remember { mutableStateOf(selected) }
    if (shown != selected) { // undo, or another part was tapped
        shown = selected
        picked = picked.follow(selected)
    }
    val done = { onPick(picked.argb) }
    val description = stringResource(R.string.paint_field, colorCode(picked.argb))
    val hue = Color.hsv(picked.hue, 1f, 1f)
    Canvas(
        Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).semantics { contentDescription = description }
            .onSlide(done) { x, y -> picked = picked.copy(saturation = x, value = 1 - y) }
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, hue)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val radius = 11.dp.toPx()
        drawHandle(Offset((picked.saturation * size.width).inside(radius, size.width), ((1 - picked.value) * size.height).inside(radius, size.height)), radius, picked.color.copy(alpha = 1f))
    }
    ColorBar(R.string.paint_hue, picked.hue / 360, hue, done, { drawRect(Brush.horizontalGradient(HUES)) }) { picked = picked.copy(hue = it * 360) }
    val solid = picked.color.copy(alpha = 1f)
    ColorBar(R.string.paint_opacity, picked.alpha, solid, done, { drawChecks(); drawRect(Brush.horizontalGradient(listOf(solid.copy(alpha = 0f), solid))) }) { picked = picked.copy(alpha = it) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 56.dp, height = 40.dp).clip(RoundedCornerShape(12.dp)).drawBehind { drawChecks(); drawRect(picked.color) })
        Spacer(Modifier.width(12.dp))
        CodeField(picked.argb) { picked = picked.follow(it); done() }
    }
}

/** a slim bar with a round handle. [draw] is what is on it. */
@Composable
private fun ColorBar(name: Int, position: Float, color: Color, onDone: () -> Unit, draw: DrawScope.() -> Unit, onMove: (Float) -> Unit) {
    val description = stringResource(name)
    Box(
        Modifier.fillMaxWidth().height(40.dp).onSlide(onDone) { x, _ -> onMove(x) }.semantics {
            contentDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(position, 0f..1f)
            setProgress { onMove(it.coerceIn(0f, 1f)); onDone(); true }
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) { draw() }
        Canvas(Modifier.matchParentSize()) {
            val radius = 11.dp.toPx()
            drawHandle(Offset((position * size.width).inside(radius, size.width), size.height / 2), radius, color)
        }
    }
}

@Composable
private fun CodeField(color: Int, onColor: (Int) -> Unit) {
    var text by remember(color) { mutableStateOf(colorCode(color)) }
    val ink = MaterialTheme.colorScheme.onSurface
    val description = stringResource(R.string.paint_code)
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(ink.copy(alpha = 0.07f)).height(40.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("#", color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            text, { new -> text = new.trim().removePrefix("#").take(8).uppercase() },
            Modifier.width(110.dp).padding(start = 4.dp).semantics { contentDescription = description },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, fontFeatureSettings = "tnum"),
            singleLine = true, cursorBrush = SolidColor(ink),
            // the only type without suggestions in every keyboard
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { readColorCode(text)?.let(onColor); defaultKeyboardAction(ImeAction.Done) }),
        )
    }
}

/** where the finger is, from 0 to 1 in both directions. The page does not scroll meanwhile. */
@Composable
private fun Modifier.onSlide(onDone: () -> Unit, onMove: (Float, Float) -> Unit): Modifier {
    val move by rememberUpdatedState(onMove)
    val done by rememberUpdatedState(onDone)
    return pointerInput(Unit) {
        awaitEachGesture {
            fun moveTo(position: Offset) = move((position.x / size.width).coerceIn(0f, 1f), (position.y / size.height).coerceIn(0f, 1f))
            val down = awaitFirstDown()
            down.consume()
            moveTo(down.position)
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
                moveTo(change.position)
            }
            done()
        }
    }
}

private fun Float.inside(radius: Float, length: Float) = coerceIn(radius, (length - radius).coerceAtLeast(radius))

private fun DrawScope.drawHandle(center: Offset, radius: Float, color: Color) {
    drawCircle(Color.Black.copy(alpha = 0.25f), radius + 1.dp.toPx(), center)
    drawCircle(Color.White, radius, center)
    drawCircle(color, radius - 3.dp.toPx(), center)
}

/** what is behind see-through colors */
internal fun DrawScope.drawChecks() {
    drawRect(Color.White)
    val side = 7.dp.toPx()
    for (row in 0..(size.height / side).toInt()) for (column in 0..(size.width / side).toInt())
        if ((row + column) % 2 == 1) drawRect(Color(0xFFCFCFCF), Offset(column * side, row * side), Size(side, side))
}

private val HUES = (0..360 step 60).map { Color.hsv(it.toFloat(), 1f, 1f) }
internal const val DEFAULT_COLOR = 0xFF2A6BF2.toInt()
