package com.umbloom.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.delay
import java.time.LocalTime

/** The four looks of the landscape. The start times suit Kuala Lumpur, where the sun rises and sets near 7. */
enum class Daylight(
    internal val sky: List<Color>,
    internal val sun: Color,
    internal val sunX: Float,      // share of the width
    internal val sunY: Float,      // share of the sky's height
    internal val hills: List<Color>,
    internal val lawn: List<Color>
) {
    MORNING(
        sky = listOf(Color(0xFFB4CEC6), Color(0xFFF7EBCF)),
        sun = Color(0xFFFFF3D0), sunX = 0.82f, sunY = 0.76f,
        hills = listOf(Color(0xFFAFC7B6), Color(0xFF82A78F), Color(0xFF568469)),
        lawn = listOf(Color(0xFF5E8F6C), Color(0xFF1F4D3A))
    ),
    AFTERNOON(
        sky = listOf(Color(0xFF7FB3CC), Color(0xFFDDECE6)),
        sun = Color(0xFFFFFBEA), sunX = 0.84f, sunY = 0.74f,
        hills = listOf(Color(0xFFA3C6BA), Color(0xFF74A688), Color(0xFF4E8A63)),
        lawn = listOf(Color(0xFF6BA572), Color(0xFF2A6244))
    ),
    SUNSET(
        sky = listOf(Color(0xFF6F6A8C), Color(0xFFD98F76), Color(0xFFF6C98B)),
        sun = Color(0xFFFFDFA0), sunX = 0.76f, sunY = 0.82f,
        hills = listOf(Color(0xFFA9807F), Color(0xFF76696B), Color(0xFF4A5F55)),
        lawn = listOf(Color(0xFF5C7A58), Color(0xFF1B4034))
    ),
    NIGHT(
        sky = listOf(Color(0xFF0B1A2B), Color(0xFF24485A)),
        sun = Color(0xFFF3EEDC), sunX = 0.84f, sunY = 0.75f,
        hills = listOf(Color(0xFF2A4A55), Color(0xFF1E3B41), Color(0xFF16302F)),
        lawn = listOf(Color(0xFF214A3C), Color(0xFF0C2320))
    );

    companion object {
        fun at(time: LocalTime): Daylight {
            val minutes = time.hour * 60 + time.minute
            return when {
                minutes < 6 * 60 + 30 -> NIGHT
                minutes < 11 * 60 -> MORNING
                minutes < 17 * 60 + 30 -> AFTERNOON
                minutes < 19 * 60 + 30 -> SUNSET
                else -> NIGHT
            }
        }
    }
}

/** Follows the phone's clock while the screen is open. */
@Composable
fun rememberDaylight(): Daylight {
    var daylight by remember { mutableStateOf(Daylight.at(LocalTime.now())) }
    LaunchedEffect(Unit) {
        while (true) {
            daylight = Daylight.at(LocalTime.now())
            delay(30_000)
        }
    }
    return daylight
}

/** Hills behind the garden and the leaderboard. The lawn starts at [ground], from 0 (top) to 1. */
fun DrawScope.drawLandscape(ground: Float, daylight: Daylight = Daylight.MORNING) {
    val w = size.width
    val h = size.height
    val top = h * ground

    drawRect(
        brush = Brush.verticalGradient(daylight.sky, endY = top),
        size = Size(w, top + h * 0.02f)
    )
    if (daylight == Daylight.NIGHT) drawStars(top)

    val sun = Offset(w * daylight.sunX, top * daylight.sunY)
    val glow = if (daylight == Daylight.NIGHT) 0.20f else 0.34f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(daylight.sun.copy(alpha = if (daylight == Daylight.NIGHT) 0.35f else 1f), daylight.sun.copy(alpha = 0f)),
            center = sun,
            radius = w * glow
        ),
        radius = w * glow,
        center = sun
    )
    if (daylight == Daylight.NIGHT) drawCrescent(sun, w * 0.055f, daylight.sun)
    else drawCircle(daylight.sun, radius = w * 0.065f, center = sun)

    // three ridges, paler the further away they are
    drawPath(ridge(top - h * 0.075f, h * 0.075f, 0.30f), daylight.hills[0])
    drawPath(ridge(top - h * 0.040f, h * 0.070f, 0.72f), daylight.hills[1])
    drawPath(ridge(top - h * 0.008f, h * 0.045f, 0.20f), daylight.hills[2])

    drawRect(
        brush = Brush.verticalGradient(daylight.lawn, startY = top, endY = h),
        topLeft = Offset(0f, top),
        size = Size(w, h - top)
    )
    // light falling across the lawn
    drawPath(
        Path().apply {
            moveTo(w, top)
            quadraticTo(w * 0.45f, top + (h - top) * 0.22f, 0f, top + (h - top) * 0.62f)
            lineTo(0f, top + (h - top) * 0.36f)
            quadraticTo(w * 0.40f, top + (h - top) * 0.10f, w * 0.70f, top)
            close()
        },
        daylight.sun.copy(alpha = if (daylight == Daylight.NIGHT) 0.05f else 0.12f)
    )
}

/** Goes over the plants at night: dims them a little and adds fireflies. */
fun DrawScope.drawNightAir(ground: Float) {
    val top = size.height * ground
    drawRect(Color(0x660B1A2B), topLeft = Offset(0f, top), size = Size(size.width, size.height - top))
    val fireflies = listOf(
        0.12f to 0.20f, 0.30f to 0.52f, 0.44f to 0.14f, 0.52f to 0.72f, 0.63f to 0.38f,
        0.78f to 0.60f, 0.90f to 0.22f, 0.20f to 0.80f, 0.94f to 0.86f
    )
    fireflies.forEach { (x, y) ->
        val at = Offset(size.width * x, top + (size.height - top) * y)
        val reach = size.width * 0.028f
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xCCFFE9A3), Color(0x00FFE9A3)), center = at, radius = reach),
            radius = reach,
            center = at
        )
        drawCircle(Color(0xFFFFF6D2), radius = size.width * 0.005f, center = at)
    }
}

private fun DrawScope.drawStars(skyHeight: Float) {
    val stars = listOf(
        0.05f to 0.10f, 0.13f to 0.62f, 0.21f to 0.30f, 0.30f to 0.80f, 0.36f to 0.12f, 0.43f to 0.66f, 0.50f to 0.40f,
        0.57f to 0.84f, 0.60f to 0.16f, 0.66f to 0.58f, 0.72f to 0.34f, 0.88f to 0.14f, 0.92f to 0.82f, 0.96f to 0.46f
    )
    stars.forEachIndexed { index, (x, y) ->
        drawCircle(
            Color(0xFFF3EEDC).copy(alpha = if (index % 3 == 0) 0.95f else 0.6f),
            radius = size.width * if (index % 3 == 0) 0.0042f else 0.0028f,
            center = Offset(size.width * x, skyHeight * y)
        )
    }
}

private fun DrawScope.drawCrescent(center: Offset, radius: Float, color: Color) {
    fun disc(at: Offset, r: Float) = Path().apply {
        addOval(Rect(at, r))
    }
    val shape = Path.combine(
        PathOperation.Difference,
        disc(center, radius),
        disc(center + Offset(radius * 0.45f, -radius * 0.25f), radius * 0.85f)
    )
    drawPath(shape, color)
}

/** A soft hill line whose highest point is at [peak] of the width. */
private fun DrawScope.ridge(base: Float, rise: Float, peak: Float) = Path().apply {
    val w = size.width
    moveTo(0f, base)
    cubicTo(w * peak * 0.5f, base, w * peak * 0.6f, base - rise, w * peak, base - rise)
    cubicTo(w * (peak + (1 - peak) * 0.4f), base - rise, w * (peak + (1 - peak) * 0.5f), base, w, base - rise * 0.35f)
    lineTo(w, size.height)
    lineTo(0f, size.height)
    close()
}
