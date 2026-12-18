package com.umbloom.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelsTest {
    @Test fun levelBoundaries() {
        assertEquals(1, Levels.forXp(0).number)
        assertEquals(1, Levels.forXp(99).number)
        assertEquals(2, Levels.forXp(100).number)
        assertEquals(3, Levels.forXp(300).number)
        assertEquals(5, Levels.forXp(1000).number)
        assertEquals(5, Levels.forXp(5000).number)
    }

    @Test fun progressInsideLevel() {
        assertEquals(0f, Levels.progressToNext(0), 0.001f)
        assertEquals(0.5f, Levels.progressToNext(50), 0.001f)
        assertEquals(0f, Levels.progressToNext(100), 0.001f)
        assertEquals(1f, Levels.progressToNext(1000), 0.001f)
    }
}
