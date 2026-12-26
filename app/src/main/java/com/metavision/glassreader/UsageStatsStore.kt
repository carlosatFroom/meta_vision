package com.metavision.glassreader

import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields

/** A numeric-only key-value store used by [UsageStats]. */
interface UsageStatsStore {
    fun getLong(key: String): Long?
    fun putLong(key: String, value: Long)
    fun remove(key: String)
    fun keys(): Set<String>
}

/** Production storage for the on-device usage counters. */
class SharedPreferencesUsageStatsStore(
    private val preferences: SharedPreferences,
) : UsageStatsStore {
    override fun getLong(key: String): Long? =
        if (preferences.contains(key)) preferences.getLong(key, 0L) else null

    override fun putLong(key: String, value: Long) {
        preferences.edit().putLong(key, value).apply()
    }

    override fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    override fun keys(): Set<String> = preferences.all.keys
}

/**
 * Tracks local usage without storing message content, contacts, or making network calls.
 * A session's minutes are split between the device-local calendar days it spans.
 */
class UsageStats(
    private val store: UsageStatsStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun recordSessionStart() {
        prune()
        if (store.getLong(ACTIVE_START_KEY) != null) return

        val now = clock()
        val day = dateFor(now)
        increment(dayKey(day, SESSIONS_SUFFIX))
        store.putLong(ACTIVE_START_KEY, now)
    }

    fun recordSessionEnd() {
        prune()
        val start = store.getLong(ACTIVE_START_KEY) ?: return
        val end = clock()
        store.remove(ACTIVE_START_KEY)
        if (end <= start) return

        var cursor = start
        while (cursor < end) {
            val day = dateFor(cursor)
            val nextDay = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val segmentEnd = minOf(end, nextDay)
            val minutes = (segmentEnd - cursor) / MILLIS_PER_MINUTE
            if (minutes > 0) increment(dayKey(day, MINUTES_SUFFIX), minutes)
            cursor = segmentEnd
        }
        prune()
    }

    /**
     * Drops a session start left behind when the process died mid-session,
     * so the dead time is not counted and new sessions can start.
     */
    fun discardOpenSession() {
        store.remove(ACTIVE_START_KEY)
    }

    fun minutesToday(): Long {
        prune()
        return store.getLong(dayKey(today(), MINUTES_SUFFIX)) ?: 0L
    }

    fun sessionsToday(): Long {
        prune()
        return store.getLong(dayKey(today(), SESSIONS_SUFFIX)) ?: 0L
    }

    fun sessionsThisWeek(): Long {
        prune()
        val current = today()
        val monday = current.with(WeekFields.ISO.dayOfWeek(), 1L)
        return (0L..6L).sumOf { offset ->
            store.getLong(dayKey(monday.plusDays(offset), SESSIONS_SUFFIX)) ?: 0L
        }
    }

    private fun prune() {
        val oldestKept = today().minusDays(RETENTION_DAYS - 1)
        store.keys().forEach { key ->
            val match = DAY_KEY.matchEntire(key) ?: return@forEach
            val day = LocalDate.ofEpochDay(match.groupValues[1].toLong())
            if (day.isBefore(oldestKept)) store.remove(key)
        }
    }

    private fun increment(key: String, amount: Long = 1L) {
        store.putLong(key, (store.getLong(key) ?: 0L) + amount)
    }

    private fun today(): LocalDate = dateFor(clock())

    private fun dateFor(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    private fun dayKey(day: LocalDate, suffix: String) = "$DAY_PREFIX${day.toEpochDay()}_$suffix"

    private val zone: ZoneId
        get() = ZoneId.systemDefault()

    private companion object {
        const val ACTIVE_START_KEY = "active_start"
        const val DAY_PREFIX = "day_"
        const val MINUTES_SUFFIX = "minutes"
        const val SESSIONS_SUFFIX = "sessions"
        const val RETENTION_DAYS = 14L
        const val MILLIS_PER_MINUTE = 60_000L
        val DAY_KEY = Regex("day_(-?\\d+)_(?:minutes|sessions)")
    }
}
