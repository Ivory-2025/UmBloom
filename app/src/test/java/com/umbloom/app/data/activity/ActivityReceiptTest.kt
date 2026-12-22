package com.umbloom.app.data.activity

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityReceiptTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun decodesAcceptedWalkFromSubmitActivity() {
        // Exact output of the fixed submit_activity in a Postgres 16 test run.
        val body = """{"reason": null, "accepted": true, "total_xp": 30, "new_level": 1, "old_level": 1,
            "leveled_up": false, "xp_awarded": 30, "activity_id": "6f9e3973-cde6-48f0-af00-000000000000",
            "streak_days": 1, "co2_saved_kg": 0.204000000000000000, "streak_updated": true,
            "badges_unlocked": ["first_walk"], "plants_unlocked": ["clover", "fern", "pandan"]}"""
        val r = json.decodeFromString<ActivityReceipt>(body)
        assertTrue(r.accepted)
        assertEquals(30, r.xpAwarded)
        assertEquals(30, r.totalXp)
        assertEquals(0.204, r.co2SavedKg!!, 1e-9)
        assertEquals(listOf("first_walk"), r.badgesUnlocked)
        assertEquals(3, r.plantsUnlocked.size)
    }

    @Test
    fun decodesShuttleCheckInThatCompletesAMission() {
        val body = """{"accepted": true, "reason": null, "stop_code": "BUS_FSKTM", "xp_awarded": 25,
            "missions_completed": ["Green Commuter"]}"""
        val r = json.decodeFromString<ActivityReceipt>(body)
        assertEquals(listOf("Green Commuter"), r.missionsCompleted)
    }

    @Test
    fun decodesRejection() {
        val r = json.decodeFromString<ActivityReceipt>("""{"accepted": false, "reason": "car_speed"}""")
        assertFalse(r.accepted)
        assertEquals("car_speed", r.reason)
        assertTrue(r.badgesUnlocked.isEmpty())
    }

    @Test
    fun everyServerReasonHasItsOwnText() {
        val reasons = listOf(
            "zero_steps", "car_speed", "too_slow", "too_short", "duplicate", "daily_cap", "unknown_stop",
            "not_near_stop", "location_required", "unsupported_type", "invalid_input"
        )
        reasons.forEach { assertFalse(it, rejectionText(it).startsWith("Reason:")) }
    }
}
