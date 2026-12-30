package com.alum.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A point on the color wheel: [hue] in degrees around it, [saturation] from 0 (center) to 1 (edge). */
data class WheelPoint(val hue: Float, val saturation: Float) {

    fun color(): Color = Color.hsv(hue, saturation, 1f)

    fun position(size: Size): Offset {
        val angle = hue * PI / 180
        val distance = saturation * size.minDimension / 2
        return size.center + Offset((cos(angle) * distance).toFloat(), (sin(angle) * distance).toFloat())
    }

    companion object {
        /** The point under a finger at [position]. Outside the wheel, the nearest edge. */
        fun at(position: Offset, size: Size): WheelPoint {
            val offset = position - size.center
            val degrees = (atan2(offset.y, offset.x) * 180 / PI).toFloat()
            return WheelPoint(
                hue = (degrees + 360f) % 360f,
                saturation = min(offset.getDistance() / (size.minDimension / 2), 1f),
            )
        }

        fun of(color: Int): WheelPoint {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color, hsv)
            return WheelPoint(hsv[0], hsv[1])
        }
    }
}

private val Hues = (0..360 step 60).map { Color.hsv(it % 360f, 1f, 1f) }

/** Opens the color wheel. While a custom color is in use, it shows in the middle. */
@Composable
fun CustomColorSwatch(color: Int, selected: Boolean, onColor: (Int) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    if (choosing) {
        ColorWheelDialog(
            initial = color,
            onConfirm = {
                onColor(it)
                choosing = false
            },
            onCancel = { choosing = false },
        )
    }

    val ring = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
    Box(
        modifier = Modifier
            .size(48.dp)
            .border(BorderStroke(3.dp, ring), CircleShape)
            .padding(7.dp)
            .selectable(selected = selected, role = Role.RadioButton) { choosing = true }
            .semantics { contentDescription = "Custom color" }
            .background(Brush.sweepGradient(Hues), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(20.dp)
                    .background(Color(color), CircleShape)
                    .border(1.dp, Color.Black, CircleShape),
            )
        }
    }
}

@Composable
private fun ColorWheelDialog(initial: Int, onConfirm: (Int) -> Unit, onCancel: () -> Unit) {
    val start = WheelPoint.of(initial)
    var hue by rememberSaveable { mutableFloatStateOf(start.hue) }
    var saturation by rememberSaveable { mutableFloatStateOf(start.saturation) }
    val point = WheelPoint(hue, saturation)

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Custom color") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ColorWheel(
                    point = point,
                    onPoint = {
                        hue = it.hue
                        saturation = it.saturation
                    },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 260.dp)
                        .aspectRatio(1f),
                )
                // A larger sample, since a finger covers the chosen spot.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(point.color(), RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(point.color().toArgb()) }) { Text("Use color") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun ColorWheel(point: WheelPoint, onPoint: (WheelPoint) -> Unit, modifier: Modifier) {
    Canvas(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = "Color wheel" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onPoint(WheelPoint.at(down.position, size.toSize()))
                    drag(down.id) {
                        it.consume()
                        onPoint(WheelPoint.at(it.position, size.toSize()))
                    }
                }
            },
    ) {
        drawCircle(Brush.sweepGradient(Hues))
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f))))
        val center = point.position(size)
        drawCircle(point.color(), radius = 12.dp.toPx(), center = center)
        drawCircle(Color.White, radius = 12.dp.toPx(), center = center, style = Stroke(4.dp.toPx()))
        drawCircle(Color.Black, radius = 14.dp.toPx(), center = center, style = Stroke(1.5.dp.toPx()))
    }
}
