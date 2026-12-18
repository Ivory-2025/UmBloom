package com.umbloom.app.data.leaderboard

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeLeaderboardRepositoryTest {
    private val entries = runBlocking { FakeLeaderboardRepository().getLeaderboard().getOrThrow() }

    @Test fun hasTwentyRankedPlayers() {
        assertEquals(20, entries.size)
        assertEquals((1..20).toList(), entries.map { it.rank })
    }

    @Test fun exactlyOneRowIsTheSignedInUser() {
        assertEquals(1, entries.count { it.isMe })
    }

    @Test fun higherRankNeverHasLowerLevel() {
        assertTrue(entries.zipWithNext().all { (a, b) -> a.level >= b.level })
    }
}
