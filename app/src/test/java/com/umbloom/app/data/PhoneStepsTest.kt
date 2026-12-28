package com.umbloom.app.data

import com.umbloom.app.data.steps.PhoneStepsReceipt
import com.umbloom.app.data.steps.phoneStepsArguments
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PhoneStepsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun daysAreSentInOrder() {
        val days = mapOf(LocalDate.of(2026, 12, 28) to 2300, LocalDate.of(2026, 12, 27) to 5120)
        assertEquals(
            """{"p_days":[{"day":"2026-12-27","steps":5120},{"day":"2026-12-28","steps":2300}]}""",
            phoneStepsArguments(days).toString()
        )
        assertEquals("""{"p_days":[]}""", phoneStepsArguments(emptyMap()).toString())
    }

    @Test
    fun popupOnlyShowsForAReward() {
        val nothing = json.decodeFromString<PhoneStepsReceipt>(
            """{"steps_today":500,"xp_awarded":0,"missions_completed":[],"total_xp":40,"old_level":1,
               "new_level":1,"leveled_up":false,"badges_unlocked":[],"plants_unlocked":[]}"""
        )
        assertEquals(500, nothing.stepsToday)
        assertFalse(nothing.hasReward)
        assertTrue(nothing.copy(badgesUnlocked = listOf("steps_3000")).hasReward)
        assertTrue(nothing.copy(missionsCompleted = listOf("Daily Steps"), xpAwarded = 20).hasReward)
    }
}
