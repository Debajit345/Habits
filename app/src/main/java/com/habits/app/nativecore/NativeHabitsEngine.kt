package com.habits.app.nativecore

import com.habits.app.domain.usage.AppUsageEntry
import com.habits.app.domain.usage.DayAggregation
import com.habits.app.domain.usage.RawUsageEvent
import java.time.Instant
import java.time.ZoneId

/**
 * JNI bridge to C++20 native core (`libhabits_core.so`).
 * Safely falls back cleanly in pure-JVM unit test environments where .so is absent.
 */
object NativeHabitsEngine {

    val isAvailable: Boolean by lazy {
        runCatching {
            System.loadLibrary("habits_core")
            true
        }.getOrDefault(false)
    }

    fun aggregateEventsNative(
        events: List<RawUsageEvent>,
        windowStartMs: Long,
        windowEndMs: Long,
        ignoredPackages: Set<String>,
        appNameResolver: (String) -> String,
        zoneId: ZoneId
    ): DayAggregation? {
        if (!isAvailable || windowEndMs <= windowStartMs) return null
        if (events.isEmpty()) return DayAggregation(0L, 0, emptyList(), List(24) { 0L })

        val pkgList = mutableListOf<String>()
        val pkgMap = HashMap<String, Int>()
        val n = events.size
        val pkgIndices = IntArray(n)
        val eventTypes = IntArray(n)
        val timestamps = LongArray(n)
        val classHashes = IntArray(n)

        for (i in 0 until n) {
            val ev = events[i]
            val pIdx = if (ev.packageName in ignoredPackages) {
                -1
            } else {
                pkgMap.getOrPut(ev.packageName) {
                    val idx = pkgList.size
                    pkgList.add(ev.packageName)
                    idx
                }
            }
            pkgIndices[i] = pIdx
            eventTypes[i] = ev.eventType
            timestamps[i] = ev.timestampMs
            classHashes[i] = ev.className?.hashCode()?.let { if (it == 0) 1 else it } ?: 0
        }

        val startZoned = Instant.ofEpochMilli(windowStartMs).atZone(zoneId)
            .withMinute(0).withSecond(0).withNano(0)
        val hourBounds = LongArray(25) { h ->
            startZoned.plusHours(h.toLong()).toInstant().toEpochMilli()
        }

        val numApps = pkgList.size
        if (numApps > 10_000) return null
        val outSummary = LongArray(2)
        val outTotalHourly = LongArray(24)
        val outAppMs = LongArray(numApps)
        val outAppLaunches = IntArray(numApps)
        val outAppHourly = LongArray(numApps * 24)

        val ok = nativeAggregateEvents(
            pkgIndices = pkgIndices,
            eventTypes = eventTypes,
            timestamps = timestamps,
            classHashes = classHashes,
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            hourBounds = hourBounds,
            numApps = numApps,
            outTotalAndPickups = outSummary,
            outTotalHourly = outTotalHourly,
            outAppMs = outAppMs,
            outAppLaunches = outAppLaunches,
            outAppHourly = outAppHourly
        )
        if (!ok) return null

        val entries = (0 until numApps)
            .filter { outAppMs[it] > 0L }
            .sortedByDescending { outAppMs[it] }
            .map { idx ->
                val pkg = pkgList[idx]
                val base = idx * 24
                val hours = List(24) { h -> outAppHourly[base + h] }
                AppUsageEntry(
                    packageName = pkg,
                    appName = appNameResolver(pkg),
                    foregroundMs = outAppMs[idx],
                    launchCount = outAppLaunches[idx].coerceAtLeast(1),
                    hourlyMs = hours
                )
            }

        return DayAggregation(
            totalMs = outSummary[0],
            pickups = outSummary[1].toInt(),
            apps = entries,
            hourlyMs = outTotalHourly.toList()
        )
    }

    fun isScheduleActiveNativeOrNull(
        startMin: Int,
        endMin: Int,
        daysMask: Int,
        currentMin: Int,
        todayBit: Int,
        prevBit: Int
    ): Boolean? {
        if (!isAvailable) return null
        return nativeIsScheduleActive(startMin, endMin, daysMask, currentMin, todayBit, prevBit)
    }

    private external fun nativeAggregateEvents(
        pkgIndices: IntArray,
        eventTypes: IntArray,
        timestamps: LongArray,
        classHashes: IntArray,
        windowStartMs: Long,
        windowEndMs: Long,
        hourBounds: LongArray,
        numApps: Int,
        outTotalAndPickups: LongArray,
        outTotalHourly: LongArray,
        outAppMs: LongArray,
        outAppLaunches: IntArray,
        outAppHourly: LongArray
    ): Boolean

    private external fun nativeIsScheduleActive(
        startMin: Int,
        endMin: Int,
        daysMask: Int,
        currentMin: Int,
        todayBit: Int,
        prevBit: Int
    ): Boolean
}
