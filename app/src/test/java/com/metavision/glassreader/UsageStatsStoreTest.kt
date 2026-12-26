package com.metavision.glassreader

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageStatsStoreTest {
    private val zone = ZoneId.systemDefault()
    private val storage = MemoryUsageStatsStore()

    @Test
    fun sessionCrossingMidnight_splitsMinutesBetweenDays() {
        val start = at("2026-01-10", 23, 55)
        val now = FakeClock(start)
        val stats = UsageStats(storage, now)

        stats.recordSessionStart()
        now.value = at("2026-01-11", 0, 5)
        stats.recordSessionEnd()

        assertEquals(5L, stats.minutesToday())
        now.value = at("2026-01-10", 23, 59)
        assertEquals(5L, stats.minutesToday())
    }

    @Test
    fun sessionsThisWeek_countsOnlyTheIsoWeekContainingToday() {
        val now = FakeClock(at("2026-01-04", 12, 0)) // Sunday
        val stats = UsageStats(storage, now)
        stats.recordSessionStart()
        stats.recordSessionEnd()

        now.value = at("2026-01-05", 12, 0) // Monday, new ISO week
        stats.recordSessionStart()
        stats.recordSessionEnd()
        assertEquals(1L, stats.sessionsThisWeek())
    }

    @Test
    fun oldBuckets_arePruned() {
        val now = FakeClock(at("2026-01-20", 12, 0))
        val stats = UsageStats(storage, now)
        storage.putLong("day_${LocalDate.of(2026, 1, 1).toEpochDay()}_sessions", 7)
        storage.putLong("day_${LocalDate.of(2026, 1, 7).toEpochDay()}_sessions", 3)

        assertEquals(0L, stats.sessionsToday())
        assertEquals(null, storage.getLong("day_${LocalDate.of(2026, 1, 1).toEpochDay()}_sessions"))
        assertEquals(3L, storage.getLong("day_${LocalDate.of(2026, 1, 7).toEpochDay()}_sessions"))
    }

    @Test
    fun endingWithoutAStart_isIgnored() {
        val now = FakeClock(at("2026-01-10", 12, 0))
        val stats = UsageStats(storage, now)

        stats.recordSessionEnd()

        assertEquals(0L, stats.minutesToday())
        assertEquals(0L, stats.sessionsToday())
    }

    @Test
    fun discardOpenSession_dropsStaleStartWithoutCountingMinutes() {
        val now = FakeClock(at("2026-01-10", 12, 0))
        val stats = UsageStats(storage, now)
        stats.recordSessionStart()

        now.value = at("2026-01-10", 15, 0)
        stats.discardOpenSession()
        stats.recordSessionEnd()
        assertEquals(0L, stats.minutesToday())

        stats.recordSessionStart()
        now.value = at("2026-01-10", 15, 10)
        stats.recordSessionEnd()
        assertEquals(10L, stats.minutesToday())
        assertEquals(2L, stats.sessionsToday())
    }

    private fun at(date: String, hour: Int, minute: Int): Long =
        LocalDate.parse(date).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private class FakeClock(var value: Long) : () -> Long {
        override fun invoke(): Long = value
    }

    private class MemoryUsageStatsStore : UsageStatsStore {
        private val values = mutableMapOf<String, Long>()

        override fun getLong(key: String): Long? = values[key]
        override fun putLong(key: String, value: Long) {
            values[key] = value
        }
        override fun remove(key: String) {
            values.remove(key)
        }
        override fun keys(): Set<String> = values.keys.toSet()
    }
}
