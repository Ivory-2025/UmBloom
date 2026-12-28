package com.umbloom.app.domain

/**
 * Local stand-in for the plants table + user_plants layout.
 * Same codes as the seed list. Replace with real data when the garden is connected.
 * col 0..3, row 0..4 (row 0 = far back, row 4 = front).
 */
data class GardenPlant(
    val code: String,
    val emoji: String,
    val requiredLevel: Int,
    val col: Int,
    val row: Int,
    val scale: Float = 1f,
    /** Decorations do not sway, grow or need water. */
    val decoration: Boolean = false,
    /** Unlocked by this many steps in one day instead of by level. */
    val requiredSteps: Int? = null
)

object GardenPlants {
    const val COLS = 4
    const val ROWS = 5

    val demo = listOf(
        // Level 1
        GardenPlant("fern", "🌿", 1, 0, 4),
        GardenPlant("clover", "🍀", 1, 2, 4),
        GardenPlant("pandan", "🌱", 1, 3, 3),
        // Level 2
        GardenPlant("hibiscus", "🌺", 2, 1, 3),
        GardenPlant("frangipani", "🌼", 2, 0, 2),
        GardenPlant("sunflower", "🌻", 2, 3, 4),
        // Level 3
        GardenPlant("raintree", "🌳", 3, 1, 1, 1.2f),
        GardenPlant("banana", "🌴", 3, 3, 1, 1.2f),
        GardenPlant("tembusu", "🌲", 3, 2, 2, 1.1f),
        // Level 4
        GardenPlant("bench", "🪑", 4, 1, 4, decoration = true),
        GardenPlant("bamboo", "🎍", 4, 0, 1, 1.1f),
        GardenPlant("birdbath", "🐦", 4, 2, 3, decoration = true),
        // Level 5
        GardenPlant("minifor", "🌳", 5, 2, 0, 1.7f),
        GardenPlant("pond", "🐸", 5, 0, 3, decoration = true),
        GardenPlant("lantern", "🏮", 5, 3, 2, decoration = true),
        // Step milestones
        GardenPlant("tulip", "🌷", 1, 1, 2, requiredSteps = 3000),
        GardenPlant("rose", "🌹", 1, 2, 1, requiredSteps = 5000),
        GardenPlant("cactus", "🌵", 1, 0, 0, requiredSteps = 8000),
        GardenPlant("cherryblossom", "🌸", 1, 3, 0, requiredSteps = 10000)
    )

    fun unlockedAt(level: Int): List<GardenPlant> =
        demo.filter { it.requiredSteps == null && it.requiredLevel <= level }
}
