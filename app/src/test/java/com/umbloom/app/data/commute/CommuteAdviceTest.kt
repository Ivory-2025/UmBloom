package com.umbloom.app.data.commute

import com.umbloom.app.ui.home.isAdviceFresh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CommuteAdviceTest {

    private val advice = parseCommuteAdvice(
        """{"suggestion":"shuttle","advice":"Take the shuttle.","day":"today","class_time":"10:00",
           "class_at":"2026-12-22T02:00:00.000Z","rain_chance":95,"temperature_c":27.6}"""
    )

    @Test
    fun `reads the function's answer`() {
        assertTrue(advice.takeShuttle)
        assertEquals("10:00", advice.classTime)
        assertEquals(95, advice.rainChance)
    }

    @Test
    fun `advice is reused for 30 minutes and never after class has started`() {
        val loadedAt = Instant.parse("2026-12-22T01:00:00Z")
        assertTrue(isAdviceFresh(advice, loadedAt, Instant.parse("2026-12-22T01:29:00Z")))
        assertFalse(isAdviceFresh(advice, loadedAt, Instant.parse("2026-12-22T01:30:00Z")))
        assertFalse(isAdviceFresh(advice, Instant.parse("2026-12-22T01:50:00Z"), Instant.parse("2026-12-22T02:00:00Z")))
    }
}
