package com.habits.app.domain.usage

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class UsageSessionAggregatorTest {

    private val utc = ZoneOffset.UTC

    private fun ms(hour: Int, min: Int): Long =
        LocalDateTime.of(2026, 11, 28, hour, min).toInstant(utc).toEpochMilli()

    @Test
    fun aggregatesSingleSessionAcrossHourBoundary() {
        val windowStart = ms(0, 0)
        val windowEnd = ms(23, 59)
        val events = listOf(
            RawUsageEvent("com.google.android.youtube", UsageSessionAggregator.EVENT_ACTIVITY_RESUMED, ms(9, 45), "HomeActivity"),
            RawUsageEvent("com.google.android.youtube", UsageSessionAggregator.EVENT_ACTIVITY_PAUSED, ms(10, 15), "HomeActivity")
        )

        val result = UsageSessionAggregator.aggregate(
            events = events,
            windowStartMs = windowStart,
            windowEndMs = windowEnd,
            ignoredPackages = emptySet(),
            appNameResolver = { "YouTube" },
            zoneId = utc
        )

        assertEquals(30 * 60_000L, result.totalMs)
        assertEquals(15 * 60_000L, result.hourlyMs[9])
        assertEquals(15 * 60_000L, result.hourlyMs[10])
        assertEquals(1, result.apps.size)
        assertEquals(1, result.apps.first().launchCount)
    }

    @Test
    fun internalActivitySwitchDoesNotDropRemainingSession() {
        val windowStart = ms(0, 0)
        val windowEnd = ms(23, 59)
        val events = listOf(
            RawUsageEvent("com.instagram.android", UsageSessionAggregator.EVENT_ACTIVITY_RESUMED, ms(14, 0), "MainActivity"),
            RawUsageEvent("com.instagram.android", UsageSessionAggregator.EVENT_ACTIVITY_RESUMED, ms(14, 5), "ReelsActivity"),
            // Late ACTIVITY_STOPPED from MainActivity should NOT terminate ReelsActivity!
            RawUsageEvent("com.instagram.android", UsageSessionAggregator.EVENT_ACTIVITY_STOPPED, ms(14, 6), "MainActivity"),
            RawUsageEvent("com.instagram.android", UsageSessionAggregator.EVENT_SCREEN_NON_INTERACTIVE, ms(14, 20), null)
        )

        val result = UsageSessionAggregator.aggregate(
            events = events,
            windowStartMs = windowStart,
            windowEndMs = windowEnd,
            ignoredPackages = emptySet(),
            appNameResolver = { "Instagram" },
            zoneId = utc
        )

        assertEquals(20 * 60_000L, result.totalMs)
    }

    @Test
    fun countsPickupsAndIgnoresSystemPackages() {
        val windowStart = ms(8, 0)
        val windowEnd = ms(12, 0)
        val events = listOf(
            RawUsageEvent("android", UsageSessionAggregator.EVENT_SCREEN_INTERACTIVE, ms(8, 10)),
            RawUsageEvent("com.sec.android.app.launcher", UsageSessionAggregator.EVENT_ACTIVITY_RESUMED, ms(8, 11)),
            RawUsageEvent("com.instagram.android", UsageSessionAggregator.EVENT_ACTIVITY_RESUMED, ms(8, 12), "Feed"),
            RawUsageEvent("android", UsageSessionAggregator.EVENT_KEYGUARD_HIDDEN, ms(9, 0)),
            // Unclosed tail session gets clamped to windowEnd
            RawUsageEvent("com.instagram.android", UsageSessionAggregator.EVENT_ACTIVITY_RESUMED, ms(11, 50), "Feed")
        )

        val result = UsageSessionAggregator.aggregate(
            events = events,
            windowStartMs = windowStart,
            windowEndMs = windowEnd,
            ignoredPackages = setOf("com.sec.android.app.launcher"),
            appNameResolver = { it },
            zoneId = utc
        )

        assertEquals(2, result.pickups)
        assertEquals(1, result.apps.size)
        assertEquals("com.instagram.android", result.apps.first().packageName)
        assertEquals(228 * 60_000L, result.totalMs)
    }
}
