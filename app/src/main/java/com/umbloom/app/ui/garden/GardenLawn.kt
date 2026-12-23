package com.umbloom.app.ui.garden

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.umbloom.app.data.garden.OwnedPlant
import com.umbloom.app.domain.GROWN_AFTER
import com.umbloom.app.domain.GardenPlant
import com.umbloom.app.domain.GardenPlants
import com.umbloom.app.domain.Spot
import com.umbloom.app.domain.growthScale
import com.umbloom.app.domain.needsWater
import com.umbloom.app.ui.components.Daylight
import com.umbloom.app.ui.components.drawLandscape
import com.umbloom.app.ui.components.drawNightAir
import com.umbloom.app.ui.components.rememberDaylight
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.Brass
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMistBorder
import kotlin.math.roundToInt

/** Share of the page that is sky. The rest is the lawn. */
const val GROUND = 0.40f

private val PlantSize = 72.dp
private val CardWidth = 216.dp
private val Water = Color(0xFF8FD0EE)

/** The garden behind Home. Drag a plant to move it, tap it to water it or put it away. */
@Composable
fun GardenLawn(
    state: GardenUiState,
    onMove: (String, Spot?) -> Unit,
    onWater: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val daylight = rememberDaylight()
    var openCode by rememberSaveable { mutableStateOf<String?>(null) }
    val planted = state.data?.owned.orEmpty().filter { it.spot != null }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val area = with(LocalDensity.current) {
            // The spot is where the plant meets the ground, so keep it away from the edges.
            val top = maxHeight * GROUND + 34.dp
            LawnArea(28.dp.toPx(), top.toPx(), (maxWidth - 56.dp).toPx(), (maxHeight - top - 14.dp).toPx())
        }

        Canvas(Modifier.fillMaxSize()) { drawLandscape(ground = GROUND, daylight = daylight) }
        if (openCode != null) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                detectDragGestures { _, _ -> openCode = null }
            }.clickable(null, null, onClickLabel = "Close") { openCode = null })
        }

        planted.forEach { owned ->
            val plant = GardenPlants.demo.find { it.code == owned.code } ?: return@forEach
            key(owned.code) {
                PlantOnLawn(
                    plant = plant,
                    owned = owned,
                    name = state.nameOf(owned.code),
                    area = area,
                    watering = state.watering == owned.code,
                    onTap = { openCode = if (openCode == owned.code) null else owned.code },
                    onDragStart = { openCode = null },
                    onDrop = { onMove(owned.code, it) }
                )
            }
        }

        if (daylight == Daylight.NIGHT) {
            Canvas(Modifier.fillMaxSize().zIndex(2f)) { drawNightAir(ground = GROUND) }
        }

        planted.find { it.code == openCode }?.let { owned ->
            val plant = GardenPlants.demo.find { it.code == owned.code } ?: return@let
            PlantCard(
                name = state.nameOf(owned.code),
                plant = plant,
                owned = owned,
                watering = state.watering == owned.code,
                onWater = { onWater(owned.code) },
                onPutAway = { openCode = null; onMove(owned.code, null) },
                modifier = Modifier.zIndex(4f).besidePlant(area, checkNotNull(owned.spot), plant.scale)
            )
        }
    }
}

fun GardenUiState.nameOf(code: String): String = data?.plants?.find { it.code == code }?.name ?: code

/** The part of the page where plants can stand, in pixels. */
private data class LawnArea(val left: Float, val top: Float, val width: Float, val height: Float) {
    fun toPixels(spot: Spot) = Offset(left + spot.x * width, top + spot.y * height)
    fun toSpot(pixels: Offset) = Spot(
        ((pixels.x - left) / width).coerceIn(0f, 1f),
        ((pixels.y - top) / height).coerceIn(0f, 1f)
    )
}

/** Plants at the back look smaller. */
private fun depthScale(y: Float) = 0.6f + 0.4f * y

@Composable
private fun PlantOnLawn(
    plant: GardenPlant,
    owned: OwnedPlant,
    name: String,
    area: LawnArea,
    watering: Boolean,
    onTap: () -> Unit,
    onDragStart: () -> Unit,
    onDrop: (Spot) -> Unit
) {
    val saved = checkNotNull(owned.spot)
    // Follows the finger. It starts again from the saved place when that changes.
    var feet by remember(saved, area) { mutableStateOf(area.toPixels(saved)) }
    var dragging by remember { mutableStateOf(false) }
    // The plant changes size while it moves, so the finger is followed on the page, not in the plant.
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val onPage = { inPlant: Offset -> coordinates?.localToRoot(inPlant) ?: inPlant }
    val currentArea by rememberUpdatedState(area)
    val currentDrop by rememberUpdatedState(onDrop)
    val currentDragStart by rememberUpdatedState(onDragStart)

    val grown = if (plant.decoration) 1f else growthScale(owned.waterCount)
    val growth by animateFloatAsState(grown, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "growth")
    val lift by animateFloatAsState(if (dragging) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "lift")
    val sway = rememberSway(plant.code)
    val thirsty = !plant.decoration && needsWater(owned.waterCount, owned.lastWateredOn)

    val size = PlantSize * plant.scale
    val scale = { depthScale(area.toSpot(feet).y) * growth * lift }

    Box(
        Modifier
            .offset {
                IntOffset((feet.x - size.toPx() / 2).roundToInt(), (feet.y - size.toPx() * 0.92f).roundToInt())
            }
            .zIndex(if (dragging) 3f else area.toSpot(feet).y)
            .size(size)
            .graphicsLayer {
                scaleX = scale()
                scaleY = scale()
                transformOrigin = TransformOrigin(0.5f, 0.92f)
            }
            .onPlaced { coordinates = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val grip = onPage(down.position) - feet
                    val follow = { change: PointerInputChange ->
                        change.consume()
                        feet = currentArea.toPixels(currentArea.toSpot(onPage(change.position) - grip))
                    }
                    // Null when the finger was lifted without moving: that is a tap.
                    val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        ?: return@awaitEachGesture
                    dragging = true
                    currentDragStart()
                    follow(start)
                    drag(start.id, follow)
                    dragging = false
                    currentDrop(currentArea.toSpot(feet))
                }
            }
            .clickable(interactionSource = null, indication = null, onClick = onTap)
            .semantics { contentDescription = if (thirsty) "$name, needs water" else name },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .width(size * 0.7f)
                .height(size * 0.18f)
                .background(Color.Black.copy(alpha = 0.16f), CircleShape)
        )
        Text(
            plant.emoji,
            Modifier.clearAndSetSemantics {}.graphicsLayer {
                rotationZ = if (plant.decoration) 0f else sway.value * if (dragging) 2.5f else 1f
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
            // not affected by the phone's text size, so the plant fits its box
            fontSize = with(LocalDensity.current) { (size * 0.75f).toSp() }
        )
        if (thirsty && !watering) {
            Text("💧", Modifier.align(Alignment.TopEnd).clearAndSetSemantics {}, fontSize = 15.sp)
        }
        if (watering) WateringCan(Modifier.fillMaxSize())
    }
}

/** A slow lean to the left and right, in degrees. Each plant has its own rhythm. */
@Composable
private fun rememberSway(code: String) = rememberInfiniteTransition(label = "sway").animateFloat(
    initialValue = -3.5f,
    targetValue = 3.5f,
    animationSpec = infiniteRepeatable(
        tween(1500 + (code.hashCode() and 0xFF) * 5, easing = FastOutSlowInEasing),
        RepeatMode.Reverse
    ),
    label = "sway"
)

/** A brass watering can that tips over the plant while it is being watered. */
@Composable
private fun WateringCan(modifier: Modifier = Modifier) {
    val pour by rememberInfiniteTransition(label = "pour").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "pour"
    )
    Canvas(modifier) {
        rotate(-24f, Offset(size.width * 0.72f, size.height * 0.05f)) { drawCan() }
        repeat(6) { drop ->
            val fall = (pour + drop / 6f) % 1f
            drawCircle(
                Water.copy(alpha = 1f - fall * 0.6f),
                radius = size.width * 0.028f,
                center = Offset(size.width * (0.30f + 0.05f * (drop % 3)), size.height * (0.10f + 0.70f * fall))
            )
        }
    }
}

private fun DrawScope.drawCan() {
    val w = size.width
    val left = w * 0.58f
    val top = -w * 0.08f
    val body = Size(w * 0.30f, w * 0.26f)
    drawArc(
        Brass, startAngle = -100f, sweepAngle = 200f, useCenter = false,
        topLeft = Offset(left + body.width * 0.68f, top + body.height * 0.1f),
        size = Size(body.width * 0.55f, body.height * 0.75f), style = Stroke(w * 0.035f)
    )
    drawLine(
        Brass, Offset(left + w * 0.03f, top + body.height * 0.75f), Offset(left - w * 0.20f, top + w * 0.01f),
        strokeWidth = w * 0.05f, cap = StrokeCap.Round
    )
    drawRoundRect(Brass, Offset(left, top), body, CornerRadius(w * 0.04f))
}

/** Places the card over the plant, or under it at the back of the lawn, where the buttons are in the way. */
private fun Modifier.besidePlant(area: LawnArea, spot: Spot, plantScale: Float) = layout { measurable, constraints ->
    val card = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val feet = area.toPixels(spot)
    val edge = 12.dp.roundToPx()
    val x = (feet.x - card.width / 2).roundToInt()
        .coerceIn(edge, (constraints.maxWidth - card.width - edge).coerceAtLeast(edge))
    val plantHeight = PlantSize.toPx() * plantScale * depthScale(spot.y) * growthScale(GROWN_AFTER)
    val above = (feet.y - plantHeight - card.height).roundToInt()
    val y = if (above >= constraints.maxHeight * GROUND) above
        else (feet.y.roundToInt() + edge).coerceAtMost(constraints.maxHeight - card.height - edge)
    layout(constraints.maxWidth, constraints.maxHeight) { card.place(x, y) }
}

@Composable
private fun PlantCard(
    name: String,
    plant: GardenPlant,
    owned: OwnedPlant,
    watering: Boolean,
    onWater: () -> Unit,
    onPutAway: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(CardWidth),
        shape = MaterialTheme.shapes.medium,
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = BotanicalGreenDark)
            if (plant.decoration) {
                Text("Drag it to move it.", fontSize = 12.sp, color = MutedSlate)
            } else {
                LinearProgressIndicator(
                    progress = { owned.waterCount.toFloat() / GROWN_AFTER },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = BotanicalGreen,
                    trackColor = SageMistBorder
                )
                Text(
                    when {
                        owned.waterCount >= GROWN_AFTER -> "Fully grown"
                        needsWater(owned.waterCount, owned.lastWateredOn) ->
                            "Watered ${owned.waterCount} of $GROWN_AFTER days"
                        else -> "Watered today. Come back tomorrow."
                    },
                    fontSize = 12.sp, color = MutedSlate
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!plant.decoration && needsWater(owned.waterCount, owned.lastWateredOn)) {
                    Button(onClick = onWater, enabled = !watering, contentPadding = PaddingValues(horizontal = 16.dp)) {
                        Text("Water")
                    }
                }
                TextButton(onClick = onPutAway, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Put away", color = BotanicalGreen)
                }
            }
        }
    }
}
