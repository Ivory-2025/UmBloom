package com.umbloom.app.domain

data class Level(val number: Int, val title: String, val minXp: Int)

/** Same thresholds as the levels table in the database (award_xp uses the same rule). */
object Levels {
    val all = listOf(
        Level(1, "Seedling", 0),
        Level(2, "Sprout", 100),
        Level(3, "Green Explorer", 300),
        Level(4, "Eco Guardian", 600),
        Level(5, "Sustainability Champion", 1000)
    )

    fun forXp(xp: Int): Level = all.lastOrNull { xp >= it.minXp } ?: all.first()

    fun nextAfter(level: Level): Level? = all.firstOrNull { it.minXp > level.minXp }

    /** 0f..1f progress inside the current level. 1f at max level. */
    fun progressToNext(xp: Int): Float {
        val current = forXp(xp)
        val next = nextAfter(current) ?: return 1f
        return ((xp - current.minXp).toFloat() / (next.minXp - current.minXp)).coerceIn(0f, 1f)
    }
}
