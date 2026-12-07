package com.habits.app.domain.usage

import android.app.usage.UsageEvents
import com.habits.app.nativecore.NativeHabitsEngine
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

data class RawUsageEvent(
    val packageName: String,
    val eventType: Int,
    val timestampMs: Long,
    val className: String? = null
)

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val foregroundMs: Long,
    val launchCount: Int,
    val hourlyMs: List<Long>
)

data class DayAggregation(
    val totalMs: Long,
    val pickups: Int,
    val apps: List<AppUsageEntry>,
    val hourlyMs: List<Long>
)

object UsageSessionAggregator {

    const val EVENT_ACTIVITY_RESUMED = 1
    const val EVENT_ACTIVITY_PAUSED = 2
    const val EVENT_SCREEN_INTERACTIVE = 15
    const val EVENT_SCREEN_NON_INTERACTIVE = 16
    const val EVENT_KEYGUARD_HIDDEN = 18
    const val EVENT_ACTIVITY_STOPPED = 23
    const val EVENT_DEVICE_SHUTDOWN = 26

    fun aggregate(
        events: List<RawUsageEvent>,
        windowStartMs: Long,
        windowEndMs: Long,
        ignoredPackages: Set<String>,
        appNameResolver: (String) -> String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DayAggregation {
        if (windowEndMs <= windowStartMs) {
            return DayAggregation(0L, 0, emptyList(), List(24) { 0L })
        }

        NativeHabitsEngine.aggregateEventsNative(
            events = events,
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            ignoredPackages = ignoredPackages,
            appNameResolver = appNameResolver,
            zoneId = zoneId
        )?.let { return it }

        val sorted = events.sortedBy { it.timestampMs }
        var activePkg: String? = null
        var activeClass: String? = null
        var activeStartMs = 0L
        var pickups = 0

        val perAppMs = mutableMapOf<String, Long>()
        val perAppLaunches = mutableMapOf<String, Int>()
        val perAppHourly = mutableMapOf<String, LongArray>()
        val totalHourly = LongArray(24)

        fun closeActive(endMs: Long) {
            val pkg = activePkg ?: return
            val s = max(activeStartMs, windowStartMs)
            val e = min(endMs, windowEndMs)
            if (e > s && pkg !in ignoredPackages) {
                val dur = e - s
                perAppMs[pkg] = (perAppMs[pkg] ?: 0L) + dur
                if (dur >= 1_000L) {
                    perAppLaunches[pkg] = (perAppLaunches[pkg] ?: 0) + 1
                }
                val appArr = perAppHourly.getOrPut(pkg) { LongArray(24) }
                distributeAcrossHours(s, e, zoneId, totalHourly, appArr)
            }
            activePkg = null
            activeClass = null
            activeStartMs = 0L
        }

        for (ev in sorted) {
            val ts = ev.timestampMs
            when (ev.eventType) {
                EVENT_KEYGUARD_HIDDEN -> if (ts in windowStartMs..windowEndMs) pickups++
                EVENT_SCREEN_INTERACTIVE -> if (ts in windowStartMs..windowEndMs && pickups == 0) pickups++
                EVENT_ACTIVITY_RESUMED -> {
                    if (activePkg != ev.packageName) {
                        closeActive(ts)
                        activePkg = ev.packageName
                        activeClass = ev.className
                        activeStartMs = ts
                    } else {
                        activeClass = ev.className
                    }
                }
                EVENT_ACTIVITY_PAUSED, EVENT_ACTIVITY_STOPPED -> {
                    if (activePkg == ev.packageName) {
                        val sameActivity = activeClass == null || ev.className == null || activeClass == ev.className
                        if (sameActivity) closeActive(ts)
                    }
                }
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_DEVICE_SHUTDOWN -> closeActive(ts)
            }
        }
        closeActive(windowEndMs)

        val entries = perAppMs.entries
            .sortedByDescending { it.value }
            .map { (pkg, dur) ->
                AppUsageEntry(
                    packageName = pkg,
                    appName = appNameResolver(pkg),
                    foregroundMs = dur,
                    launchCount = perAppLaunches[pkg] ?: 1,
                    hourlyMs = perAppHourly[pkg]?.toList() ?: List(24) { 0L }
                )
            }

        return DayAggregation(
            totalMs = perAppMs.values.sum(),
            pickups = pickups,
            apps = entries,
            hourlyMs = totalHourly.toList()
        )
    }

    private fun distributeAcrossHours(
        startMs: Long,
        endMs: Long,
        zoneId: ZoneId,
        totalHourly: LongArray,
        appHourly: LongArray
    ) {
        var cursor = startMs
        while (cursor < endMs) {
            val zoned = Instant.ofEpochMilli(cursor).atZone(zoneId)
            val hr = zoned.hour
            val nextHourMs = zoned.withMinute(0).withSecond(0).withNano(0)
                .plusHours(1)
                .toInstant()
                .toEpochMilli()
            val sliceEnd = min(endMs, nextHourMs)
            val delta = (sliceEnd - cursor).coerceAtLeast(0L)
            totalHourly[hr] += delta
            appHourly[hr] += delta
            cursor = sliceEnd
        }
    }

    fun fromAndroidEvents(events: UsageEvents): List<RawUsageEvent> {
        val out = mutableListOf<RawUsageEvent>()
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val pkg = ev.packageName ?: continue
            out.add(RawUsageEvent(pkg, ev.eventType, ev.timeStamp, ev.className))
        }
        return out
    }
}
