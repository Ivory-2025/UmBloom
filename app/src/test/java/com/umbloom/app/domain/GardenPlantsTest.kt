package com.umbloom.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenPlantsTest {
    @Test fun plantsGrowWithLevel() {
        assertEquals(3, GardenPlants.unlockedAt(1).size)
        assertEquals(6, GardenPlants.unlockedAt(2).size)
        assertEquals(15, GardenPlants.unlockedAt(5).size)
    }

    @Test fun stepPlantsAreNotUnlockedByLevel() {
        assertEquals(listOf(3000, 5000, 8000, 10000), GardenPlants.demo.mapNotNull { it.requiredSteps })
        assertTrue(GardenPlants.unlockedAt(5).none { it.requiredSteps != null })
    }

    @Test fun noTwoPlantsShareAPlot() {
        val spots = GardenPlants.demo.map { it.col to it.row }
        assertEquals(spots.size, spots.toSet().size)
        assertTrue(GardenPlants.demo.all { it.col in 0 until GardenPlants.COLS && it.row in 0 until GardenPlants.ROWS })
    }
}
