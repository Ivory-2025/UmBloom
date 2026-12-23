package com.umbloom.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlantCareTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun aPlantNeedsWaterOnceADay() {
        assertTrue(needsWater(0, null, today))
        assertTrue(needsWater(2, "2026-12-21", today))
        assertFalse(needsWater(2, "2026-12-22", today))
    }

    @Test
    fun aGrownPlantNeedsNoWater() = assertFalse(needsWater(GROWN_AFTER, "2026-12-01", today))

    @Test
    fun wateringMakesAPlantBiggerUntilItIsGrown() {
        val sizes = (0..GROWN_AFTER).map(::growthScale)
        assertEquals(sizes.sorted().distinct(), sizes)
        assertEquals(growthScale(GROWN_AFTER), growthScale(GROWN_AFTER + 3))
    }

    @Test
    fun aNewPlantDoesNotLandOnAnother() {
        val taken = mutableListOf<Spot>()
        repeat(15) { taken += freeSpot(taken) }
        assertEquals(15, taken.toSet().size)
    }
}
