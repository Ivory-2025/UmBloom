package com.umbloom.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The built-in profile pictures. [code] is saved in profiles.avatar, so don't change it. */
enum class ProfilePicture(val code: String, val label: String, val background: Color) {
    LETTER("letter", "Your initial", Color(0xFFD9B871)),
    SPROUT("sprout", "Sprout", Color(0xFFDDEBD2)),
    HIBISCUS("hibiscus", "Hibiscus", Color(0xFFFBE3DC)),
    SUNFLOWER("sunflower", "Sunflower", Color(0xFFCFE6EE)),
    CACTUS("cactus", "Cactus", Color(0xFFF7E3C0)),
    CAT("cat", "Campus cat", Color(0xFFCBE3D8)),
    TAPIR("tapir", "Tapir", Color(0xFFE3DDF0)),
    HORNBILL("hornbill", "Hornbill", Color(0xFFBFE0D2)),
    OWL("owl", "Owl", Color(0xFF35506B)),
    TURTLE("turtle", "Turtle", Color(0xFFCDE8F0));

    companion object {
        /** Falls back to the initial when nothing is chosen, or when this app version has no such picture. */
        fun of(code: String?) = entries.firstOrNull { it.code == code } ?: LETTER
    }
}

/** The built-in headers. [code] is saved in profiles.header_style, so don't change it. */
enum class ProfileHeaderStyle(val code: String, val label: String) {
    FOREST("forest", "Forest"),
    SUNRISE("sunrise", "Sunrise"),
    LAKE("lake", "Lake"),
    BLOSSOM("blossom", "Blossom"),
    RAIN("rain", "Rainy day"),
    NIGHT("night", "Night");

    companion object {
        fun of(code: String?) = entries.firstOrNull { it.code == code } ?: FOREST
    }
}

/** A round profile picture. [name] is only used for the initial. */
@Composable
fun ProfilePictureImage(picture: ProfilePicture, name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(picture.background),
        contentAlignment = Alignment.Center
    ) {
        if (picture == ProfilePicture.LETTER) {
            Text(
                text = name.take(1).uppercase(),
                // Follows the circle, not the phone's text size, so it always fits
                fontSize = with(LocalDensity.current) { (size * 0.4f).toSp() },
                fontWeight = FontWeight.Bold,
                color = Color(0xFF12332A)
            )
        } else {
            Canvas(Modifier.fillMaxSize()) { drawPicture(picture) }
        }
    }
}

// ----------------------------------------------------------------------- pictures

private val Dark = Color(0xFF2B2B33)
private val StemGreen = Color(0xFF3E8E5A)
private val DeepGreen = Color(0xFF2C6E49)

/** Every picture is drawn on a square of 100 by 100 and then scaled to the circle. */
private fun DrawScope.drawPicture(picture: ProfilePicture) =
    scale(size.minDimension / 100f, pivot = Offset.Zero) {
        when (picture) {
            ProfilePicture.LETTER -> Unit
            ProfilePicture.SPROUT -> sprout()
            ProfilePicture.HIBISCUS -> hibiscus()
            ProfilePicture.SUNFLOWER -> sunflower()
            ProfilePicture.CACTUS -> cactus()
            ProfilePicture.CAT -> cat()
            ProfilePicture.TAPIR -> tapir()
            ProfilePicture.HORNBILL -> hornbill()
            ProfilePicture.OWL -> owl()
            ProfilePicture.TURTLE -> turtle()
        }
    }

private fun DrawScope.dot(x: Float, y: Float, r: Float, color: Color) = drawCircle(color, r, Offset(x, y))

private fun DrawScope.oval(x: Float, y: Float, rx: Float, ry: Float, color: Color) =
    drawOval(color, Offset(x - rx, y - ry), Size(rx * 2, ry * 2))

private fun DrawScope.line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Color) =
    drawLine(color, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round)

private fun DrawScope.shape(color: Color, build: Path.() -> Unit) =
    drawPath(Path().apply { build(); close() }, color)

private fun DrawScope.curve(color: Color, width: Float, build: Path.() -> Unit) =
    drawPath(Path().apply(build), color, style = Stroke(width, cap = StrokeCap.Round))

private fun DrawScope.eye(x: Float, y: Float, r: Float) {
    dot(x, y, r, Dark)
    dot(x + r * 0.35f, y - r * 0.35f, r * 0.35f, Color.White)
}

private fun DrawScope.sprout() {
    oval(50f, 94f, 46f, 20f, Color(0xFF8A5A3C))
    oval(50f, 80f, 20f, 7f, Color(0xFF9C6A48))
    curve(StemGreen, 5f) { moveTo(50f, 79f); quadraticTo(47f, 60f, 50f, 46f) }
    shape(StemGreen) { moveTo(50f, 48f); quadraticTo(18f, 52f, 16f, 24f); quadraticTo(46f, 20f, 50f, 48f) }
    shape(Color(0xFF6DB56F)) { moveTo(50f, 48f); quadraticTo(52f, 16f, 84f, 18f); quadraticTo(84f, 48f, 50f, 48f) }
    curve(Color(0x66FFFFFF), 2f) { moveTo(47f, 45f); quadraticTo(36f, 36f, 26f, 32f) }
    curve(Color(0x66FFFFFF), 2f) { moveTo(54f, 44f); quadraticTo(64f, 32f, 75f, 26f) }
}

private fun DrawScope.hibiscus() {
    shape(StemGreen) { moveTo(52f, 60f); quadraticTo(90f, 62f, 90f, 92f); quadraticTo(56f, 94f, 52f, 60f) }
    shape(DeepGreen) { moveTo(48f, 60f); quadraticTo(10f, 62f, 10f, 92f); quadraticTo(44f, 94f, 48f, 60f) }
    repeat(5) { i ->
        rotate(i * 72f, Offset(50f, 48f)) {
            shape(if (i % 2 == 0) Color(0xFFE0483E) else Color(0xFFD63C34)) {
                moveTo(50f, 50f)
                cubicTo(24f, 36f, 32f, 12f, 48f, 15f)
                quadraticTo(50f, 18f, 52f, 15f)
                cubicTo(68f, 12f, 76f, 36f, 50f, 50f)
            }
            line(50f, 42f, 50f, 27f, 1.6f, Color(0x55FFFFFF))
        }
    }
    dot(50f, 48f, 8f, Color(0xFF9E1F24))
    curve(Color(0xFFFFD9A0), 4f) { moveTo(50f, 48f); quadraticTo(58f, 40f, 68f, 28f) }
    dot(68f, 27f, 3.4f, Color(0xFFF6C445)); dot(63f, 29f, 2.6f, Color(0xFFF6C445)); dot(69f, 33f, 2.6f, Color(0xFFF6C445))
}

private fun DrawScope.sunflower() {
    line(50f, 55f, 50f, 100f, 5f, StemGreen)
    shape(StemGreen) { moveTo(50f, 90f); quadraticTo(56f, 72f, 80f, 74f); quadraticTo(74f, 92f, 50f, 90f) }
    repeat(14) { i ->
        rotate(i * 360f / 14, Offset(50f, 44f)) {
            oval(50f, 19f, 6.5f, 14f, if (i % 2 == 0) Color(0xFFF5B82E) else Color(0xFFFACD55))
        }
    }
    dot(50f, 44f, 18f, Color(0xFF6B4226))
    dot(50f, 44f, 13f, Color(0xFF7E5231))
    eye(44f, 42f, 2.6f); eye(56f, 42f, 2.6f)
    curve(Dark, 2f) { moveTo(45f, 48f); quadraticTo(50f, 53f, 55f, 48f) }
}

private fun DrawScope.cactus() {
    line(29f, 46f, 29f, 56f, 11f, StemGreen); line(29f, 57f, 44f, 57f, 11f, StemGreen)
    line(71f, 38f, 71f, 49f, 11f, StemGreen); line(71f, 50f, 56f, 50f, 11f, StemGreen)
    drawRoundRect(Color(0xFF55A46C), Offset(36f, 20f), Size(28f, 58f), CornerRadius(14f))
    line(43f, 30f, 43f, 38f, 1.8f, Color(0x77FFFFFF)); line(57f, 30f, 57f, 38f, 1.8f, Color(0x77FFFFFF))
    repeat(5) { i -> rotate(i * 72f, Offset(50f, 18f)) { oval(50f, 12.5f, 3.6f, 5.5f, Color(0xFFEE7FA0)) } }
    dot(50f, 18f, 3f, Color(0xFFF6C445))
    eye(44f, 49f, 2.8f); eye(56f, 49f, 2.8f)
    curve(Dark, 2f) { moveTo(46f, 55f); quadraticTo(50f, 59f, 54f, 55f) }
    shape(Color(0xFFC9673F)) { moveTo(31f, 74f); lineTo(69f, 74f); lineTo(64f, 97f); lineTo(36f, 97f) }
    drawRoundRect(Color(0xFFDB7C52), Offset(28f, 69f), Size(44f, 9f), CornerRadius(3f))
}

private fun DrawScope.cat() {
    val fur = Color(0xFFE9984A)
    val stripe = Color(0xFFC97630)
    oval(50f, 104f, 32f, 28f, fur)
    shape(fur) { moveTo(22f, 46f); lineTo(23f, 14f); lineTo(47f, 28f) }
    shape(fur) { moveTo(78f, 46f); lineTo(77f, 14f); lineTo(53f, 28f) }
    shape(Color(0xFFF6C3AE)) { moveTo(27f, 36f); lineTo(28f, 22f); lineTo(39f, 29f) }
    shape(Color(0xFFF6C3AE)) { moveTo(73f, 36f); lineTo(72f, 22f); lineTo(61f, 29f) }
    oval(50f, 52f, 31f, 27f, fur)
    line(50f, 28f, 50f, 37f, 3.4f, stripe); line(42f, 29f, 43f, 36f, 3f, stripe); line(58f, 29f, 57f, 36f, 3f, stripe)
    oval(43f, 62f, 10f, 8f, Color(0xFFFDF1E3)); oval(57f, 62f, 10f, 8f, Color(0xFFFDF1E3))
    eye(37f, 50f, 4.4f); eye(63f, 50f, 4.4f)
    shape(Color(0xFFD9695F)) { moveTo(46f, 56.5f); lineTo(54f, 56.5f); lineTo(50f, 61f) }
    curve(Dark, 1.8f) { moveTo(43f, 64f); quadraticTo(47f, 68f, 50f, 62f); quadraticTo(53f, 68f, 57f, 64f) }
    line(30f, 60f, 15f, 57f, 1.4f, Color(0x99FFFFFF)); line(30f, 64f, 16f, 66f, 1.4f, Color(0x99FFFFFF))
    line(70f, 60f, 85f, 57f, 1.4f, Color(0x99FFFFFF)); line(70f, 64f, 84f, 66f, 1.4f, Color(0x99FFFFFF))
    line(30f, 82f, 70f, 82f, 6f, DeepGreen)
    dot(50f, 86f, 4.5f, Color(0xFFF6C445))
}

/** The Malayan tapir: dark in front, a white back, and a short trunk. */
private fun DrawScope.tapir() {
    val skin = Color(0xFF3B3A44)
    oval(66f, 98f, 46f, 32f, Color(0xFFF7F5F0))
    oval(36f, 96f, 27f, 30f, skin)
    oval(28f, 27f, 8f, 10f, skin); oval(64f, 27f, 8f, 10f, skin)
    oval(28f, 28f, 4f, 6f, Color(0xFFC9A5A8)); oval(64f, 28f, 4f, 6f, Color(0xFFC9A5A8))
    curve(Color(0xFFF7F5F0), 2.4f) { moveTo(21.5f, 22f); quadraticTo(27f, 14f, 34f, 21f) }
    curve(Color(0xFFF7F5F0), 2.4f) { moveTo(58f, 21f); quadraticTo(65f, 14f, 70.5f, 22f) }
    oval(46f, 50f, 27f, 25f, skin)
    shape(Color(0xFF4B4A56)) {
        moveTo(33f, 54f)
        cubicTo(33f, 80f, 38f, 86f, 46f, 86f)
        cubicTo(54f, 86f, 59f, 80f, 59f, 54f)
        quadraticTo(46f, 44f, 33f, 54f)
    }
    oval(42f, 80f, 2.2f, 3f, Dark); oval(50f, 80f, 2.2f, 3f, Dark)
    dot(31f, 47f, 5f, Color.White); dot(61f, 47f, 5f, Color.White)
    eye(31.5f, 47f, 3.4f); eye(60.5f, 47f, 3.4f)
    oval(26f, 57f, 4f, 2.4f, Color(0x66E58A95)); oval(66f, 57f, 4f, 2.4f, Color(0x66E58A95))
}

/** The hornbill of the Malaysian forest, seen from the side. */
private fun DrawScope.hornbill() {
    val black = Color(0xFF2A2F3A)
    shape(Color(0xFF5BA873)) { moveTo(0f, 100f); quadraticTo(4f, 74f, 30f, 78f); quadraticTo(34f, 96f, 20f, 104f) }
    shape(black) {
        moveTo(14f, 104f)
        cubicTo(12f, 74f, 18f, 60f, 22f, 44f)
        cubicTo(26f, 22f, 58f, 22f, 58f, 46f)
        cubicTo(58f, 64f, 66f, 78f, 64f, 104f)
    }
    shape(Color(0xFFF8F3E6)) { moveTo(33f, 104f); quadraticTo(34f, 80f, 52f, 70f); quadraticTo(66f, 84f, 64f, 104f) }
    // Beak, then the horn on top of it
    shape(Color(0xFFF7D98B)) { moveTo(52f, 38f); cubicTo(74f, 34f, 92f, 46f, 94f, 66f); cubicTo(80f, 54f, 66f, 54f, 54f, 55f) }
    shape(Color(0xFFE8853A)) { moveTo(40f, 27f); cubicTo(48f, 14f, 70f, 14f, 84f, 21f); cubicTo(78f, 26f, 74f, 32f, 72f, 39f); cubicTo(62f, 36f, 54f, 38f, 48f, 38f) }
    curve(Color(0xFFC46A28), 1.8f) { moveTo(55f, 47f); quadraticTo(74f, 45f, 92f, 63f) }
    dot(43f, 42f, 7f, Color(0xFFE05B4B))
    dot(43f, 42f, 4.6f, Color.White); eye(43.5f, 42f, 3.2f)
}

private fun DrawScope.owl() {
    val feather = Color(0xFFB98254)
    dot(80f, 22f, 7f, Color(0xFFF8E7A8)); dot(77f, 20f, 6f, ProfilePicture.OWL.background)
    dot(18f, 26f, 1.4f, Color.White); dot(28f, 13f, 1.1f, Color.White); dot(88f, 48f, 1.2f, Color.White); dot(11f, 52f, 1.2f, Color.White)
    shape(feather) { moveTo(25f, 42f); lineTo(24f, 17f); quadraticTo(36f, 22f, 44f, 27f) }
    shape(feather) { moveTo(75f, 42f); lineTo(76f, 17f); quadraticTo(64f, 22f, 56f, 27f) }
    oval(50f, 62f, 29f, 38f, feather)
    oval(24f, 68f, 8f, 20f, Color(0xFF9A683F)); oval(76f, 68f, 8f, 20f, Color(0xFF9A683F))
    oval(50f, 74f, 17f, 21f, Color(0xFFF0DCC0))
    for (row in 0..1) for (column in -1..1) {
        val x = 50f + column * 9f
        val y = 70f + row * 9f
        curve(feather, 2f) { moveTo(x - 3f, y); quadraticTo(x, y + 4f, x + 3f, y) }
    }
    dot(38f, 44f, 12.5f, Color(0xFFFBF1DF)); dot(62f, 44f, 12.5f, Color(0xFFFBF1DF))
    dot(38f, 44f, 8f, Color(0xFFF6C445)); dot(62f, 44f, 8f, Color(0xFFF6C445))
    eye(38f, 44f, 5f); eye(62f, 44f, 5f)
    shape(Color(0xFFE8853A)) { moveTo(45.5f, 50f); lineTo(54.5f, 50f); lineTo(50f, 59f) }
    line(16f, 97f, 84f, 97f, 6f, Color(0xFF6B4226))
}

private fun DrawScope.turtle() {
    val skin = Color(0xFF8CC084)
    val shell = Color(0xFF4C8A5B)
    oval(50f, 98f, 60f, 20f, Color(0xFFEAD7A4))
    oval(24f, 82f, 9f, 7f, skin); oval(60f, 82f, 9f, 7f, skin)
    shape(skin) { moveTo(12f, 72f); lineTo(4f, 79f); lineTo(16f, 80f) }
    oval(74f, 62f, 12f, 9f, skin)
    dot(80f, 47f, 14f, skin)
    shape(shell) { moveTo(10f, 76f); cubicTo(10f, 26f, 74f, 26f, 74f, 76f) }
    drawRoundRect(Color(0xFF7DB36F), Offset(7f, 72f), Size(70f, 8f), CornerRadius(4f))
    val plate = Color(0xFF6BA673)
    shape(plate) { moveTo(34f, 46f); lineTo(50f, 46f); lineTo(56f, 57f); lineTo(50f, 68f); lineTo(34f, 68f); lineTo(28f, 57f) }
    shape(plate) { moveTo(17f, 68f); lineTo(20f, 57f); lineTo(24f, 59f); lineTo(29f, 68f) }
    shape(plate) { moveTo(67f, 68f); lineTo(64f, 57f); lineTo(60f, 59f); lineTo(55f, 68f) }
    eye(83f, 44f, 3.4f)
    curve(Dark, 1.8f) { moveTo(82f, 53f); quadraticTo(87f, 55f, 90f, 50f) }
    oval(76f, 51f, 3f, 2f, Color(0x77E58A95))
}

// ------------------------------------------------------------------------ headers

/** Draws a header over the whole canvas, whatever its width. */
fun DrawScope.drawProfileHeader(style: ProfileHeaderStyle) {
    val sky = when (style) {
        ProfileHeaderStyle.FOREST -> listOf(Color(0xFF12332A), Color(0xFF4B8063))
        ProfileHeaderStyle.SUNRISE -> listOf(Color(0xFFE58B6B), Color(0xFFFBD9A0))
        ProfileHeaderStyle.LAKE -> listOf(Color(0xFF8CC7DD), Color(0xFFDDF0EC))
        ProfileHeaderStyle.BLOSSOM -> listOf(Color(0xFFF6C6D0), Color(0xFFFDEBE6))
        ProfileHeaderStyle.RAIN -> listOf(Color(0xFF52697C), Color(0xFF9DB2BC))
        ProfileHeaderStyle.NIGHT -> listOf(Color(0xFF111C3A), Color(0xFF3D4F7E))
    }
    drawRect(Brush.verticalGradient(sky))
    when (style) {
        ProfileHeaderStyle.FOREST -> {
            hill(0.78f, 0.56f, 0.74f, 0.66f, Color.White.copy(alpha = 0.08f))
            hill(0.88f, 0.72f, 0.84f, 0.78f, Color.White.copy(alpha = 0.12f))
            bigLeaf(0.10f, 0.78f, 1f)
            bigLeaf(0.88f, 0.74f, -1f)
        }
        ProfileHeaderStyle.SUNRISE -> {
            at(0.74f, 0.56f) { drawCircle(Color(0x44FFF3CF), it * 0.36f); drawCircle(Color(0xFFFFF0C2), it * 0.22f) }
            cloud(0.20f, 0.26f, 0.8f, Color(0x88FFFFFF))
            hill(0.66f, 0.50f, 0.70f, 0.58f, Color(0xFFC9805F))
            hill(0.80f, 0.66f, 0.84f, 0.70f, Color(0xFF7E8F5C))
            hill(0.94f, 0.80f, 0.90f, 0.86f, Color(0xFF3F6B4B))
        }
        ProfileHeaderStyle.LAKE -> {
            cloud(0.22f, 0.24f, 1f, Color(0xCCFFFFFF)); cloud(0.72f, 0.16f, 0.7f, Color(0xAAFFFFFF))
            hill(0.56f, 0.40f, 0.58f, 0.46f, Color(0xFF7FB28A))
            for (x in listOf(0.06f, 0.13f, 0.20f, 0.80f, 0.88f, 0.95f)) tree(x, 0.64f, 0.30f, Color(0xFF3F7F58))
            drawRect(Color(0xFF4E9DB5), Offset(0f, size.height * 0.62f), Size(size.width, size.height * 0.38f))
            for ((x, y, width) in listOf(
                Triple(0.08f, 0.72f, 0.14f), Triple(0.70f, 0.70f, 0.16f),
                Triple(0.20f, 0.86f, 0.12f), Triple(0.78f, 0.88f, 0.12f)
            )) drawLine(
                Color(0x88FFFFFF), Offset(size.width * x, size.height * y),
                Offset(size.width * (x + width), size.height * y), size.height * 0.018f, StrokeCap.Round
            )
        }
        ProfileHeaderStyle.BLOSSOM -> {
            hill(0.86f, 0.70f, 0.84f, 0.76f, Color(0xFFA9C99A))
            branch(1f); branch(-1f)
            for ((x, y) in listOf(0.34f to 0.62f, 0.46f to 0.34f, 0.58f to 0.52f, 0.68f to 0.70f, 0.24f to 0.80f)) {
                at(x, y) { drawOval(Color(0xFFE58FA6), center - Offset(it * 0.03f, it * 0.018f), Size(it * 0.06f, it * 0.036f)) }
            }
        }
        ProfileHeaderStyle.RAIN -> {
            for (i in 0 until 26) {
                val x = (i * 0.137f) % 1f
                val y = 0.30f + (i * 0.223f) % 0.55f
                drawLine(
                    Color(0x77E8F4FA), Offset(size.width * x, size.height * y),
                    Offset(size.width * x - size.height * 0.03f, size.height * (y + 0.10f)), size.height * 0.014f, StrokeCap.Round
                )
            }
            cloud(0.18f, 0.24f, 1.2f, Color(0xFFD5DEE3)); cloud(0.54f, 0.16f, 1f, Color(0xFFBCC9D1)); cloud(0.86f, 0.28f, 1.2f, Color(0xFFD5DEE3))
            hill(0.86f, 0.72f, 0.88f, 0.76f, Color(0xFF557F69))
        }
        ProfileHeaderStyle.NIGHT -> {
            for (i in 0 until 22) {
                at((i * 0.219f + 0.03f) % 1f, 0.06f + (i * 0.147f) % 0.52f) {
                    drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.95f else 0.55f), it * if (i % 3 == 0) 0.014f else 0.009f)
                }
            }
            at(0.80f, 0.30f) { drawCircle(Color(0x22FFF6D0), it * 0.24f); drawCircle(Color(0xFFFFF3C9), it * 0.14f) }
            hill(0.78f, 0.60f, 0.80f, 0.68f, Color(0xFF26375F))
            hill(0.92f, 0.78f, 0.90f, 0.82f, Color(0xFF18264A))
            for (x in listOf(0.07f, 0.15f, 0.24f, 0.78f, 0.86f, 0.94f)) tree(x, 0.94f, 0.32f, Color(0xFF10203F))
        }
    }
}

/** Runs [draw] around a point given as parts of the width and height. It gets the canvas height. */
private fun DrawScope.at(x: Float, y: Float, draw: DrawScope.(Float) -> Unit) {
    val height = size.height
    val dx = size.width * x - center.x
    val dy = height * y - center.y
    drawContext.transform.translate(dx, dy)
    draw(height)
    drawContext.transform.translate(-dx, -dy)
}

/** A hill over the full width: its height at the left edge, two points between, and the right edge. */
private fun DrawScope.hill(left: Float, top: Float, middle: Float, right: Float, color: Color) {
    val (w, h) = size
    shape(color) {
        moveTo(0f, h * left)
        quadraticTo(w * 0.25f, h * top, w * 0.55f, h * middle)
        quadraticTo(w * 0.80f, h * (2 * middle - top) * 0.98f, w, h * right)
        lineTo(w, h)
        lineTo(0f, h)
    }
}

private fun DrawScope.cloud(x: Float, y: Float, scale: Float, color: Color) = at(x, y) {
    val r = it * 0.09f * scale
    // One path, so that the parts of a see-through cloud don't show where they overlap
    val parts = listOf(
        Triple(-1.6f, 0.3f, 0.8f), Triple(-0.6f, -0.3f, 1.1f), Triple(0.7f, -0.1f, 1f), Triple(1.7f, 0.35f, 0.75f)
    )
    var whole = Path()
    for ((dx, dy, part) in parts) {
        val circle = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(center + Offset(dx * r, dy * r), r * part))
        }
        whole = Path.combine(androidx.compose.ui.graphics.PathOperation.Union, whole, circle)
    }
    drawPath(whole, color)
}

private fun DrawScope.tree(x: Float, ground: Float, height: Float, color: Color) {
    val h = size.height * height
    val cx = size.width * x
    val bottom = size.height * ground
    drawLine(color, Offset(cx, bottom), Offset(cx, bottom - h * 0.5f), h * 0.08f)
    drawOval(color, Offset(cx - h * 0.24f, bottom - h), Size(h * 0.48f, h * 0.72f))
}

/** [side] is 1 for a leaf that leans right and -1 for one that leans left. */
private fun DrawScope.bigLeaf(x: Float, y: Float, side: Float) {
    val h = size.height
    val cx = size.width * x
    shape(Color.White.copy(alpha = 0.14f)) {
        moveTo(cx, h * y)
        quadraticTo(cx - side * h * 0.22f, h * (y - 0.30f), cx + side * h * 0.26f, h * (y - 0.42f))
        quadraticTo(cx + side * h * 0.36f, h * (y - 0.16f), cx, h * y)
    }
}

/** A blossom branch from the left (1) or right (-1) edge. */
private fun DrawScope.branch(side: Float) {
    val h = size.height
    val edge = if (side > 0) 0f else size.width
    curve(Color(0xFF8A5A4A), h * 0.035f) {
        moveTo(edge, h * 0.10f)
        quadraticTo(edge + side * h * 0.35f, h * 0.16f, edge + side * h * 0.80f, h * 0.36f)
    }
    for ((dx, y, r) in listOf(
        Triple(0.12f, 0.10f, 0.075f), Triple(0.32f, 0.24f, 0.085f), Triple(0.48f, 0.14f, 0.06f),
        Triple(0.62f, 0.32f, 0.08f), Triple(0.82f, 0.38f, 0.06f)
    )) {
        val middle = Offset(edge + side * h * dx, h * y)
        repeat(5) { i ->
            rotate(i * 72f, middle) {
                drawCircle(Color(0xFFEE9DB2), h * r * 0.55f, middle - Offset(0f, h * r * 0.6f))
            }
        }
        drawCircle(Color(0xFFFBE7A2), h * r * 0.35f, middle)
    }
}
