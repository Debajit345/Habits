package com.habits.app.domain.usage

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.habits.app.data.local.DailyUsageSnapshotDao
import com.habits.app.data.local.DailyUsageSnapshotEntity
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class SlotAppBreakdown(
    val appName: String,
    val minutes: Int
)

data class HourlySlotData(
    val slotLabel: String, // "08h", "10h", ...
    val slotTime: String,  // "08:00", "10:00", ...
    val minutes: Int,
    val topAppName: String,
    val apps: List<SlotAppBreakdown>
)

data class DayBarData(
    val epochDay: Long,
    val shortDay: String, // "M", "T", ...
    val fullDate: String, // "Thu Nov 27"
    val minutes: Int,
    val underLimit: Boolean,
    val apps: List<SlotAppBreakdown>,
    val preventedCount: Int = 0
)

data class TrackedAppItem(
    val packageName: String,
    val appName: String,
    val usedMinutesToday: Int,
    val limitMinutes: Int,
    val methodLabel: String,
    val isTurnedOff: Boolean,
    val sevenDayAvgMinutes: Int,
    val preventedCount: Int,
    val pickupsToday: Int,
    val last7DaysMinutes: List<Pair<String, Int>>
)

data class InstalledApp(
    val packageName: String,
    val appName: String
)

data class ForegroundPollState(
    var activePkg: String? = null,
    var activeClass: String? = null,
    var lastEventTs: Long = 0L,
    var pendingPausePkg: String? = null,
    var pendingPauseTs: Long = 0L
) {
    fun clearActive(nowMs: Long = lastEventTs) {
        activePkg = null
        activeClass = null
        pendingPausePkg = null
        pendingPauseTs = 0L
        if (nowMs > lastEventTs) lastEventTs = nowMs
    }
}

data class CalendarDayRecord(
    val epochDay: Long,
    val dayOfMonth: Int,
    val totalMinutes: Int,
    val preventedCount: Int,
    val topAppText: String,
    val focusScorePercent: Int,
    val intensityLevel: Int, // 0..4
    val isToday: Boolean,
    val isFuture: Boolean
)

data class DashboardUsageReport(
    val todayTotalMinutes: Int,
    val todayPickups: Int,
    val deltaVsAvgPercent: Int?,
    val totalPrevented: Int,
    val hourlySlots: List<HourlySlotData>,
    val peakSlotText: String,
    val weeklyDays: List<DayBarData>,
    val weeklyAvgMinutes: Int,
    val appUsageTodayMap: Map<String, AppUsageEntry>,
    val appWeeklyHistory: Map<String, List<Pair<String, Int>>> = emptyMap()
)

@Singleton
class UsageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageStatsManager: UsageStatsManager,
    private val snapshotDao: DailyUsageSnapshotDao
) {
    private val pm = context.packageManager
    private val nameCache = mutableMapOf<String, String>()

    suspend fun getDashboardReport(dailyGoalMinutes: Int, totalPrevented: Int): DashboardUsageReport =
        withContext(Dispatchers.IO) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val nowMs = System.currentTimeMillis()
            val todayAgg = aggregateDay(today, nowMs, zone)

            val startDay = today.minusDays(6).toEpochDay()
            val endDay = today.toEpochDay()
            val existingSnapshots = snapshotDao.getRange(startDay, endDay - 1)
            val existingDays = existingSnapshots.map { it.epochDay }.toSet()

            val backfilled = mutableListOf<DailyUsageSnapshotEntity>()
            if (PermissionHelper.hasUsageStatsPermission(context)) {
                for (offset in 1..6) {
                    val d = today.minusDays(offset.toLong())
                    if (d.toEpochDay() !in existingDays) {
                        val dEnd = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                        val agg = aggregateDay(d, dEnd, zone)
                        backfilled.addAll(toEntities(d.toEpochDay(), agg, 0))
                    }
                }
                if (backfilled.isNotEmpty()) snapshotDao.upsertAll(backfilled)
            }

            val allHist = existingSnapshots + backfilled
            val byDay = allHist.groupBy { it.epochDay }

            // Full 24h coverage in 8 three-hour buckets: 00h, 03h, 06h, 09h, 12h, 15h, 18h, 21h
            val slotHours = listOf(0, 3, 6, 9, 12, 15, 18, 21)
            val hourlySlots = slotHours.map { startHr ->
                val slotTotalMs = (0..2).sumOf { offset -> todayAgg.hourlyMs[(startHr + offset) % 24] }
                val slotApps = todayAgg.apps.mapNotNull { app ->
                    val appMs = (0..2).sumOf { offset -> app.hourlyMs[(startHr + offset) % 24] }
                    val mins = (appMs / 60_000.0).roundToInt()
                    if (mins > 0) SlotAppBreakdown(app.appName, mins) else null
                }.sortedByDescending { it.minutes }.take(5)

                val mins = (slotTotalMs / 60_000.0).roundToInt()
                HourlySlotData(
                    slotLabel = "%02dh".format(startHr),
                    slotTime = "%02d:00–%02d:00".format(startHr, (startHr + 3) % 24),
                    minutes = mins,
                    topAppName = slotApps.firstOrNull()?.appName ?: "Idle",
                    apps = slotApps
                )
            }

            val peakSlot = hourlySlots.maxByOrNull { it.minutes }
            val peakText = if (peakSlot != null && peakSlot.minutes > 0) {
                "Peak: ${peakSlot.slotLabel} · ${peakSlot.minutes}m (${peakSlot.topAppName})"
            } else {
                "No peak usage recorded yet"
            }

            val dayFmt = DateTimeFormatter.ofPattern("EEE MMM d")
            val shortFmt = DateTimeFormatter.ofPattern("EEEEE")
            val weeklyDays = (0..6).map { idx ->
                val d = today.minusDays((6 - idx).toLong())
                val ep = d.toEpochDay()
                if (ep == endDay) {
                    val mins = (todayAgg.totalMs / 60_000.0).roundToInt()
                    DayBarData(
                        epochDay = ep,
                        shortDay = d.format(shortFmt),
                        fullDate = d.format(dayFmt),
                        minutes = mins,
                        underLimit = mins <= dailyGoalMinutes,
                        apps = todayAgg.apps.take(5).map {
                            SlotAppBreakdown(it.appName, (it.foregroundMs / 60_000.0).roundToInt().coerceAtLeast(1))
                        },
                        preventedCount = totalPrevented
                    )
                } else {
                    val rows = byDay[ep].orEmpty()
                    val mins = (rows.sumOf { it.foregroundMs } / 60_000.0).roundToInt()
                    DayBarData(
                        epochDay = ep,
                        shortDay = d.format(shortFmt),
                        fullDate = d.format(dayFmt),
                        minutes = mins,
                        underLimit = mins <= dailyGoalMinutes,
                        apps = rows.sortedByDescending { it.foregroundMs }.take(5).map {
                            SlotAppBreakdown(it.appName, (it.foregroundMs / 60_000.0).roundToInt().coerceAtLeast(1))
                        },
                        preventedCount = rows.firstOrNull()?.preventedCount ?: 0
                    )
                }
            }

            val activeDays = weeklyDays.filter { it.minutes > 0 }
            val priorActiveDays = weeklyDays.dropLast(1).filter { it.minutes > 0 }
            val avgMins = if (activeDays.isNotEmpty()) (activeDays.sumOf { it.minutes }.toDouble() / activeDays.size).roundToInt() else 0
            val priorAvg = if (priorActiveDays.isNotEmpty()) priorActiveDays.sumOf { it.minutes }.toDouble() / priorActiveDays.size else 0.0
            val todayMins = (todayAgg.totalMs / 60_000.0).roundToInt()
            val delta = if (priorAvg > 5.0) (((todayMins - priorAvg) / priorAvg) * 100.0).roundToInt() else null

            // Real per-app 7-day history map
            val todayPkgMap = todayAgg.apps.associateBy { it.packageName }
            val allTrackedPkgs = (todayPkgMap.keys + allHist.map { it.packageName }).distinct()
            val appWeeklyHistory = allTrackedPkgs.associateWith { pkg ->
                (0..6).map { idx ->
                    val d = today.minusDays((6 - idx).toLong())
                    val ep = d.toEpochDay()
                    val label = d.format(shortFmt)
                    val mins = if (ep == endDay) {
                        ((todayPkgMap[pkg]?.foregroundMs ?: 0L) / 60_000.0).roundToInt()
                    } else {
                        ((byDay[ep]?.firstOrNull { it.packageName == pkg }?.foregroundMs ?: 0L) / 60_000.0).roundToInt()
                    }
                    label to mins
                }
            }

            DashboardUsageReport(
                todayTotalMinutes = todayMins,
                todayPickups = todayAgg.pickups,
                deltaVsAvgPercent = delta,
                totalPrevented = totalPrevented,
                hourlySlots = hourlySlots,
                peakSlotText = peakText,
                weeklyDays = weeklyDays,
                weeklyAvgMinutes = avgMins,
                appUsageTodayMap = todayPkgMap,
                appWeeklyHistory = appWeeklyHistory
            )
        }

    suspend fun getMonthCalendar(
        month: YearMonth,
        dailyGoalMinutes: Int,
        totalPreventedToday: Int
    ): List<CalendarDayRecord> = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayEpoch = today.toEpochDay()
        val firstDay = month.atDay(1)
        val lastDay = month.atEndOfMonth()
        val snapshots = snapshotDao.getRange(firstDay.toEpochDay(), lastDay.toEpochDay())
            .groupBy { it.epochDay }
        val todayAgg = if (month == YearMonth.from(today)) aggregateDay(today, System.currentTimeMillis(), zone) else null

        (1..month.lengthOfMonth()).map { dom ->
            val date = month.atDay(dom)
            val ep = date.toEpochDay()
            val isToday = ep == todayEpoch
            val isFuture = ep > todayEpoch

            when {
                isFuture -> CalendarDayRecord(
                    epochDay = ep,
                    dayOfMonth = dom,
                    totalMinutes = 0,
                    preventedCount = 0,
                    topAppText = "Shield rules active · No usage logged yet",
                    focusScorePercent = 100,
                    intensityLevel = 0,
                    isToday = false,
                    isFuture = true
                )
                isToday && todayAgg != null -> {
                    val mins = (todayAgg.totalMs / 60_000.0).roundToInt()
                    val top = todayAgg.apps.firstOrNull()
                    val topTxt = top?.let { "${it.appName} (${(it.foregroundMs / 60_000.0).roundToInt()}m)" } ?: "No usage yet"
                    val level = intensityForMinutes(mins, dailyGoalMinutes)
                    val focus = (100 - ((mins.toFloat() / dailyGoalMinutes.coerceAtLeast(1)) * 35f).toInt()).coerceIn(20, 99)
                    CalendarDayRecord(
                        epochDay = ep,
                        dayOfMonth = dom,
                        totalMinutes = mins,
                        preventedCount = totalPreventedToday,
                        topAppText = "Top app: $topTxt · Focus score $focus%",
                        focusScorePercent = focus,
                        intensityLevel = level,
                        isToday = true,
                        isFuture = false
                    )
                }
                else -> {
                    val rows = snapshots[ep].orEmpty()
                    val mins = (rows.sumOf { it.foregroundMs } / 60_000.0).roundToInt()
                    val top = rows.maxByOrNull { it.foregroundMs }
                    val topTxt = top?.let { "${it.appName} (${(it.foregroundMs / 60_000.0).roundToInt()}m)" } ?: "No data"
                    val level = if (rows.isEmpty()) 0 else intensityForMinutes(mins, dailyGoalMinutes)
                    val focus = if (rows.isEmpty()) 100 else (100 - ((mins.toFloat() / dailyGoalMinutes.coerceAtLeast(1)) * 35f).toInt()).coerceIn(20, 99)
                    CalendarDayRecord(
                        epochDay = ep,
                        dayOfMonth = dom,
                        totalMinutes = mins,
                        preventedCount = rows.firstOrNull()?.preventedCount ?: 0,
                        topAppText = if (rows.isEmpty()) "No activity logged" else "Top app: $topTxt · Focus score $focus%",
                        focusScorePercent = focus,
                        intensityLevel = level,
                        isToday = false,
                        isFuture = false
                    )
                }
            }
        }
    }

    private fun intensityForMinutes(minutes: Int, goalMinutes: Int): Int {
        if (minutes <= 0) return 0
        val ratio = minutes.toFloat() / goalMinutes.coerceAtLeast(1).toFloat()
        return when {
            ratio <= 0.45f -> 4
            ratio <= 0.75f -> 3
            ratio <= 1.0f -> 2
            else -> 1
        }
    }

    suspend fun getTodayAppUsageMap(): Pair<Long, Map<String, Long>> = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val agg = aggregateDay(today, System.currentTimeMillis(), zone)
        agg.totalMs to agg.apps.associate { it.packageName to it.foregroundMs }
    }

    suspend fun snapshotRecentDays(preventedTotal: Int = 0) = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasUsageStatsPermission(context)) return@withContext
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayAgg = aggregateDay(today, System.currentTimeMillis(), zone)
        snapshotDao.upsertAll(toEntities(today.toEpochDay(), todayAgg, preventedTotal))

        val yesterday = today.minusDays(1)
        val yEnd = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val yAgg = aggregateDay(yesterday, yEnd, zone)
        snapshotDao.upsertAll(toEntities(yesterday.toEpochDay(), yAgg, 0))
        snapshotDao.pruneOlderThan(today.minusDays(90).toEpochDay())
    }

    suspend fun getInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val self = context.packageName
        resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == self) return@mapNotNull null
            val label = info.loadLabel(pm).toString()
            nameCache[pkg] = label
            InstalledApp(pkg, label)
        }.distinctBy { it.packageName }.sortedBy { it.appName.lowercase() }
    }

    fun pollCurrentForegroundPackage(
        state: ForegroundPollState,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        if (!PermissionHelper.hasUsageStatsPermission(context)) {
            state.clearActive(0L)
            state.lastEventTs = 0L
            return null
        }
        if (state.lastEventTs > nowMs) {
            state.lastEventTs = nowMs
        }
        val queryStart = if (state.lastEventTs > 0L) {
            (state.lastEventTs + 1L).coerceAtLeast(nowMs - 300_000L)
        } else {
            nowMs - 300_000L
        }
        if (queryStart <= nowMs) {
            val events = usageStatsManager.queryEvents(queryStart, nowMs)
            val ev = android.app.usage.UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                if (ev.timeStamp > state.lastEventTs) {
                    state.lastEventTs = ev.timeStamp
                }
                when (ev.eventType) {
                    UsageSessionAggregator.EVENT_ACTIVITY_RESUMED -> {
                        state.activePkg = ev.packageName
                        state.activeClass = ev.className
                        state.pendingPausePkg = null
                    }
                    UsageSessionAggregator.EVENT_ACTIVITY_PAUSED,
                    UsageSessionAggregator.EVENT_ACTIVITY_STOPPED -> {
                        if (ev.packageName == state.activePkg &&
                            (state.activeClass == null || ev.className == null || ev.className == state.activeClass)
                        ) {
                            state.pendingPausePkg = ev.packageName
                            state.pendingPauseTs = ev.timeStamp
                        }
                    }
                    UsageSessionAggregator.EVENT_SCREEN_NON_INTERACTIVE,
                    UsageSessionAggregator.EVENT_DEVICE_SHUTDOWN -> {
                        state.activePkg = null
                        state.activeClass = null
                        state.pendingPausePkg = null
                    }
                }
            }
        }
        if (state.pendingPausePkg != null &&
            state.pendingPausePkg == state.activePkg &&
            (nowMs - state.pendingPauseTs) >= 400L
        ) {
            state.activePkg = null
            state.activeClass = null
            state.pendingPausePkg = null
        }
        return state.activePkg
    }

    fun getCurrentForegroundPackage(nowMs: Long = System.currentTimeMillis()): String? {
        if (!PermissionHelper.hasUsageStatsPermission(context)) return null
        val events = usageStatsManager.queryEvents(nowMs - 10_000L, nowMs)
        var lastPkg: String? = null
        var lastClass: String? = null
        var lastTs = 0L
        val ev = android.app.usage.UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            if (ev.eventType == UsageSessionAggregator.EVENT_ACTIVITY_RESUMED && ev.timeStamp >= lastTs) {
                lastTs = ev.timeStamp
                lastPkg = ev.packageName
                lastClass = ev.className
            } else if ((ev.eventType == UsageSessionAggregator.EVENT_ACTIVITY_PAUSED ||
                    ev.eventType == UsageSessionAggregator.EVENT_ACTIVITY_STOPPED) &&
                ev.packageName == lastPkg &&
                (lastClass == null || ev.className == null || ev.className == lastClass) &&
                ev.timeStamp >= lastTs
            ) {
                lastPkg = null
                lastClass = null
            }
        }
        return lastPkg
    }

    fun resolveAppName(packageName: String): String {
        nameCache[packageName]?.let { return it }
        val label = try {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
        nameCache[packageName] = label
        return label
    }

    private fun aggregateDay(date: LocalDate, endMs: Long, zone: ZoneId): DayAggregation {
        if (!PermissionHelper.hasUsageStatsPermission(context)) {
            return DayAggregation(0L, 0, emptyList(), List(24) { 0L })
        }
        val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val queryStart = dayStartMs - 60 * 60 * 1000L
        val raw = UsageSessionAggregator.fromAndroidEvents(usageStatsManager.queryEvents(queryStart, endMs))
        val ignored = ignoredPackages()
        val agg = UsageSessionAggregator.aggregate(
            events = raw,
            windowStartMs = dayStartMs,
            windowEndMs = endMs,
            ignoredPackages = ignored,
            appNameResolver = ::resolveAppName,
            zoneId = zone
        )
        if (agg.apps.isNotEmpty()) return agg

        // Fallback to single deduplicated daily bucket if raw events buffer was trimmed
        val stats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStartMs, endMs)
            .orEmpty()
            .filter {
                it.totalTimeInForeground in 1_001L..86_400_000L &&
                    it.packageName !in ignored &&
                    it.lastTimeStamp >= dayStartMs &&
                    it.firstTimeStamp <= endMs
            }
            .groupBy { it.packageName }
            .values
            .mapNotNull { pkgBuckets ->
                pkgBuckets.minByOrNull { kotlin.math.abs(it.firstTimeStamp - dayStartMs) }
            }
            .sortedByDescending { it.totalTimeInForeground }

        if (stats.isEmpty()) return agg
        val entries = stats.map { s ->
            AppUsageEntry(
                packageName = s.packageName,
                appName = resolveAppName(s.packageName),
                foregroundMs = s.totalTimeInForeground,
                launchCount = 1,
                hourlyMs = List(24) { 0L }
            )
        }
        return DayAggregation(
            totalMs = entries.sumOf { it.foregroundMs },
            pickups = agg.pickups,
            apps = entries,
            hourlyMs = agg.hourlyMs
        )
    }

    private fun ignoredPackages(): Set<String> {
        val set = mutableSetOf(context.packageName, "com.android.systemui", "android")
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(home, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(home, 0)
        }
        launchers.mapNotNullTo(set) { it.activityInfo?.packageName }
        return set
    }

    private fun toEntities(epochDay: Long, agg: DayAggregation, prevented: Int): List<DailyUsageSnapshotEntity> {
        return agg.apps.map { app ->
            DailyUsageSnapshotEntity(
                epochDay = epochDay,
                packageName = app.packageName,
                appName = app.appName,
                foregroundMs = app.foregroundMs,
                launchCount = app.launchCount,
                pickupsCount = agg.pickups,
                preventedCount = prevented,
                hourlyMsCsv = app.hourlyMs.joinToString(",")
            )
        }
    }
}
