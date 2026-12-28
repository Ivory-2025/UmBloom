package com.umbloom.app.domain

import java.time.Instant

/** An accepted trip. [type] is walking, cycling or shuttle_bus. */
data class XpTrip(val type: String, val distanceM: Double, val xp: Int, val at: Instant)

/** A mission the user completed. */
data class XpMission(
    val title: String,
    val category: String,
    val unit: String,
    val xpReward: Int,
    val completedAt: Instant
)

data class XpEntry(val title: String, val detail: String?, val xp: Int, val at: Instant, val isMission: Boolean)

/** [otherXp] is the part of the total that the trips and missions do not explain. */
data class XpHistory(val totalXp: Int, val entries: List<XpEntry>, val otherXp: Int)

/** Newest first. Follows the rules of the database functions that award XP. */
fun buildXpHistory(trips: List<XpTrip>, missions: List<XpMission>, totalXp: Int): XpHistory {
    val tripTimes = trips.map { it.at }.toSet()
    val entries = trips.map { it.toEntry() } +
        missions.filter { it.paysExtra(tripTimes) }
            .map { XpEntry(it.title, "Mission completed", it.xpReward, it.completedAt, isMission = true) }
    return XpHistory(
        totalXp = totalXp,
        entries = entries.sortedByDescending { it.at },
        otherXp = (totalXp - entries.sumOf { it.xp }).coerceAtLeast(0)
    )
}

/**
 * Streak, special and daily steps missions pay on top of the trip. A distance mission that a
 * recorded trip completes is already paid by the XP of that trip: both have the same time,
 * because the server saves them together. Completed by the steps of the phone, it pays itself.
 */
private fun XpMission.paysExtra(tripTimes: Set<Instant>): Boolean = when (category) {
    "streak", "special" -> true
    "walking" -> unit.equals("steps", ignoreCase = true) || completedAt !in tripTimes
    else -> false
}

private fun XpTrip.toEntry(): XpEntry {
    val title = when (type) {
        "walking" -> "Walk"
        "cycling" -> "Bicycle ride"
        "shuttle_bus" -> "Shuttle bus check-in"
        else -> "Trip"
    }
    val distance = if (type == "shuttle_bus") null else "${distanceM.toInt()} m"
    val noXp = when {
        xp > 0 -> null
        type == "walking" && distanceM < 100 -> "too short for XP"
        else -> "recorded without XP"
    }
    return XpEntry(title, listOfNotNull(distance, noXp).joinToString(" · ").ifEmpty { null }, xp, at, isMission = false)
}
