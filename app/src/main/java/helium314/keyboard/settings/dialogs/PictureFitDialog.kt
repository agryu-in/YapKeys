// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.dialogs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.KeySizes
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.FloatingKeyboardUtils
import helium314.keyboard.latin.utils.PictureFit
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.ThemePictures
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.settings.PlacedPicture
import helium314.keyboard.settings.rememberKeyboardLook

/** Moves and zooms the picture of the theme [name] in a frame with the shape of the keyboard. */
@Composable
fun PictureFitDialog(name: String, onDismissRequest: () -> Unit, onSave: (PictureFit) -> Unit) {
    val ctx = LocalContext.current
    val look = rememberKeyboardLook(name)
    val picture = look.picture ?: return
    var fit by remember { mutableStateOf(ThemePictures.fit(ctx, name)) }

    val sv = Settings.getValues()
    val strip = if (sv.mToolbarMode == ToolbarMode.HIDDEN) 0f else ctx.resources.getDimension(R.dimen.config_suggestions_strip_height)
    val handles = if (sv.mIsFloatingKeyboard) FloatingKeyboardUtils.getFloatingHandleHeight(ctx.resources) else 0f
    val width = ResourceUtils.getKeyboardWidth(ctx, sv).toFloat()
    val height = (ResourceUtils.getKeyboardHeight(ctx.resources, sv) + strip + handles).coerceAtLeast(1f)

    /** in pixels of the real keyboard */
    fun change(factor: Float, centerX: Float, centerY: Float, moveX: Float = 0f, moveY: Float = 0f) {
        fit = fit.changed(factor, centerX, centerY, moveX, moveY, picture.width, picture.height, width, height)
    }

    ThreeButtonAlertDialog(
        onDismissRequest = onDismissRequest,
        onConfirmed = { onSave(fit) },
        confirmButtonText = stringResource(R.string.save),
        neutralButtonText = stringResource(R.string.look_fit_reset),
        onNeutral = { fit = PictureFit() },
        title = { Text(stringResource(R.string.look_adjust_picture)) },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.look_adjust_note))
                val shape = RoundedCornerShape(12.dp)
                val description = stringResource(R.string.look_adjust_picture)
                Box(
                    Modifier.align(Alignment.CenterHorizontally).widthIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f * width / height).dp)
                        .fillMaxWidth().aspectRatio(width / height).clip(shape).background(look.background)
                        .semantics { contentDescription = description }
                        .pointerInput(name, width, height) {
                            detectTransformGestures { center, move, factor, _ ->
                                val real = width / size.width
                                change(factor, center.x * real, center.y * real, move.x * real, move.y * real)
                            }
                        }
                ) {
                    PlacedPicture(picture, fit, Modifier.matchParentSize())
                    Canvas(Modifier.matchParentSize()) { // where the keys will be
                        val scale = size.width / width
                        val rows = KeySizes.rows(sv.mShowsNumberRow)
                        val key = Size(size.width / 10, (size.height - (strip + handles) * scale) / rows)
                        val gap = sv.mKeyGap * scale / 2
                        for (row in 0 until rows) for (column in 0 until 10)
                            drawRoundRect(look.text.copy(alpha = 0.4f), Offset(column * key.width + gap, strip * scale + row * key.height + gap),
                                Size(key.width - 2 * gap, key.height - 2 * gap), CornerRadius(sv.mKeyCorners * scale), Stroke(1.dp.toPx()))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val zoom = stringResource(R.string.look_zoom)
                    Text(zoom, Modifier.padding(end = 12.dp))
                    val min = PictureFit.minZoom(picture.width, picture.height, width, height)
                    Slider(
                        value = fit.zoom.coerceIn(min, PictureFit.MAX_ZOOM),
                        onValueChange = { change(it / fit.zoom.coerceIn(min, PictureFit.MAX_ZOOM), width / 2, height / 2) },
                        valueRange = min..PictureFit.MAX_ZOOM,
                        modifier = Modifier.weight(1f).semantics { contentDescription = zoom }
                    )
                }
            }
        }
    )
}
