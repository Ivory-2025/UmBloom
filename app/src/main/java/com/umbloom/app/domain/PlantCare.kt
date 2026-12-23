package com.umbloom.app.domain

import java.time.LocalDate
import java.time.ZoneId

/** A place on the lawn, from 0 to 1: [x] is left to right, [y] is back to front. */
data class Spot(val x: Float, val y: Float)

/** How many days of watering a plant needs. water_plant in the database uses the same number. */
const val GROWN_AFTER = 5

/** Size of a plant compared with its normal size: small at first, large when fully grown. */
fun growthScale(waterCount: Int): Float = 0.7f + 0.6f * waterCount.coerceIn(0, GROWN_AFTER) / GROWN_AFTER

/** Plants can be watered once a day. The day changes at midnight in Malaysia. */
fun needsWater(waterCount: Int, lastWateredOn: String?, today: LocalDate = malaysiaToday()): Boolean =
    waterCount < GROWN_AFTER && lastWateredOn != today.toString()

fun malaysiaToday(): LocalDate = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur"))

/** The place that is furthest from the plants already on the lawn. */
fun freeSpot(taken: List<Spot>): Spot {
    val choices = listOf(0.8f, 0.5f, 0.2f).flatMap { y ->
        listOf(0.5f, 0.2f, 0.8f, 0.35f, 0.65f).map { x -> Spot(x, y) }
    }
    return choices.maxBy { choice ->
        taken.minOfOrNull { (it.x - choice.x) * (it.x - choice.x) + (it.y - choice.y) * (it.y - choice.y) } ?: 0f
    }
}
