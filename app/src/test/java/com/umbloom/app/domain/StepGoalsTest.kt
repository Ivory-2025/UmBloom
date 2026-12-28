package com.umbloom.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StepGoalsTest {
    @Test
    fun nextGoalMovesUpWhenOneIsReached() {
        assertEquals(3000, nextStepGoal(0))
        assertEquals(3000, nextStepGoal(2999))
        assertEquals(5000, nextStepGoal(3000))
        assertEquals(10000, nextStepGoal(9999))
        assertNull(nextStepGoal(10000))
    }
}
