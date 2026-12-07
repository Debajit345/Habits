package com.habits.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.habits.app.BuildConfig
import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.domain.limiter.RuleEvaluator
import com.habits.app.domain.limiter.RulesRepository
import com.habits.app.domain.update.AppUpdateChecker
import com.habits.app.domain.update.AppUpdateInfo
import com.habits.app.domain.usage.CalendarDayRecord
import com.habits.app.domain.usage.DashboardUsageReport
import com.habits.app.domain.usage.InstalledApp
import com.habits.app.domain.usage.TrackedAppItem
import com.habits.app.domain.usage.UsageRepository
import com.habits.app.service.HabitsNotificationListenerService
import com.habits.app.service.HabitsShieldService
import com.habits.app.util.HabitsPermissionsState
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val info: AppUpdateInfo, val showDialog: Boolean) : UpdateUiState
    data class Downloading(val info: AppUpdateInfo, val progress: Int) : UpdateUiState
    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkFile: File,
        val needsUnknownSourcesPerm: Boolean
    ) : UpdateUiState
    data class Failed(val info: AppUpdateInfo?, val message: String) : UpdateUiState
}

data class HabitsUiState(
    val permissions: HabitsPermissionsState = HabitsPermissionsState(),
    val shieldOn: Boolean = true,
    val diffractionBoost: Boolean = false,
    val dailyGoalMinutes: Int = 180,
    val insightDismissedToday: Boolean = false,
    val dashboard: DashboardUsageReport? = null,
    val rules: List<AppRuleEntity> = emptyList(),
    val schedules: List<FocusScheduleEntity> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val trackedApps: List<TrackedAppItem> = emptyList(),
    val focusRunning: Boolean = false,
    val calendarMonth: YearMonth = YearMonth.now(),
    val calendarDays: List<CalendarDayRecord> = emptyList(),
    val streakDays: Int = 0,
    val updateState: UpdateUiState = UpdateUiState.Idle
)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageRepository: UsageRepository,
    private val rulesRepository: RulesRepository,
    private val prefs: HabitsPrefsStore
) : ViewModel() {

    private val permsFlow = MutableStateFlow(PermissionHelper.getState(context))
    private val shieldFlow = MutableStateFlow(prefs.shieldEnabled)
    private val diffractFlow = MutableStateFlow(prefs.diffractionBoost)
    private val goalFlow = MutableStateFlow(prefs.dailyGoalMinutes)
    private val insightDismissedFlow = MutableStateFlow(
        prefs.insightDismissedEpochDay == LocalDate.now().toEpochDay()
    )
    private val dashboardFlow = MutableStateFlow<DashboardUsageReport?>(null)
    private val installedFlow = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val focusRunningFlow = MutableStateFlow(prefs.isFocusRunning)
    private val focusSecondsFlow = MutableStateFlow(computeRemainingSeconds())
    val focusSecondsRemaining: StateFlow<Long> = focusSecondsFlow.asStateFlow()
    private val calendarMonthFlow = MutableStateFlow(YearMonth.now())
    private val calendarDaysFlow = MutableStateFlow<List<CalendarDayRecord>>(emptyList())
    private val streakDaysFlow = MutableStateFlow(0)
    private val updateStateFlow = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    private var refreshJob: Job? = null
    private var calendarJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null

    val uiState: StateFlow<HabitsUiState> = combine(
        permsFlow,
        shieldFlow,
        diffractFlow,
        goalFlow,
        insightDismissedFlow,
        dashboardFlow,
        rulesRepository.observeRules(),
        rulesRepository.observeSchedules(),
        installedFlow,
        focusRunningFlow,
        calendarMonthFlow,
        calendarDaysFlow,
        streakDaysFlow,
        updateStateFlow
    ) { arr ->
        val perms = arr[0] as HabitsPermissionsState
        val shield = arr[1] as Boolean
        val boost = arr[2] as Boolean
        val goal = arr[3] as Int
        val dismissed = arr[4] as Boolean
        val dash = arr[5] as DashboardUsageReport?
        @Suppress("UNCHECKED_CAST")
        val rules = arr[6] as List<AppRuleEntity>
        @Suppress("UNCHECKED_CAST")
        val schedules = arr[7] as List<FocusScheduleEntity>
        @Suppress("UNCHECKED_CAST")
        val installed = arr[8] as List<InstalledApp>
        val fRun = arr[9] as Boolean
        val month = arr[10] as YearMonth
        @Suppress("UNCHECKED_CAST")
        val calDays = arr[11] as List<CalendarDayRecord>
        val streak = arr[12] as Int
        val upd = arr[13] as UpdateUiState

        val tracked = buildTrackedAppItems(dash, rules)

        HabitsUiState(
            permissions = perms,
            shieldOn = shield && perms.allGranted,
            diffractionBoost = boost,
            dailyGoalMinutes = goal,
            insightDismissedToday = dismissed,
            dashboard = dash,
            rules = rules,
            schedules = schedules,
            installedApps = installed,
            trackedApps = tracked,
            focusRunning = fRun,
            calendarMonth = month,
            calendarDays = calDays,
            streakDays = streak,
            updateState = upd
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HabitsUiState())

    init {
        viewModelScope.launch {
            rulesRepository.seedDefaultRulesIfNeeded()
            installedFlow.value = usageRepository.getInstalledApps()
            refreshAll()
        }
        checkForUpdates(manual = false)
        viewModelScope.launch {
            while (true) {
                if (focusRunningFlow.value) {
                    val rem = computeRemainingSeconds()
                    focusSecondsFlow.value = rem
                    if (rem <= 0L) {
                        prefs.isFocusRunning = false
                        prefs.focusRemainingPausedMs = HabitsPrefsStore.DEFAULT_FOCUS_MS
                        focusRunningFlow.value = false
                        focusSecondsFlow.value = HabitsPrefsStore.DEFAULT_FOCUS_MS / 1000L
                        HabitsNotificationListenerService.requestSweep(context)
                    }
                }
                delay(1_000L)
            }
        }
    }

    fun isShieldReady(): Boolean = prefs.shieldEnabled && PermissionHelper.hasAll(context)

    fun hasUnlockPin(): Boolean = prefs.hasUnlockPin()

    fun pinLockoutRemainingMs(): Long = prefs.pinLockoutRemainingMs()

    fun setUnlockPin(rawPin: String) {
        prefs.setUnlockPin(rawPin)
    }

    fun verifyUnlockPin(rawPin: String): Boolean = prefs.verifyUnlockPin(rawPin)

    fun refreshAll() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            permsFlow.value = withContext(Dispatchers.IO) { PermissionHelper.getState(context) }
            insightDismissedFlow.value = prefs.insightDismissedEpochDay == LocalDate.now().toEpochDay()
            val totalPrevented = rulesRepository.getAllRules().sumOf { it.preventedCount }
            val report = usageRepository.getDashboardReport(prefs.dailyGoalMinutes, totalPrevented)
            dashboardFlow.value = report
            calendarDaysFlow.value = usageRepository.getMonthCalendar(
                month = calendarMonthFlow.value,
                dailyGoalMinutes = prefs.dailyGoalMinutes,
                totalPreventedToday = totalPrevented
            )
            streakDaysFlow.value = usageRepository.getTrailingStreak(
                dailyGoalMinutes = prefs.dailyGoalMinutes,
                todayTotalMinutes = report.todayTotalMinutes
            )
        }
    }

    fun toggleShield() {
        if (!PermissionHelper.hasAll(context)) {
            HabitsShieldService.stop(context)
            HabitsNotificationListenerService.requestSweep(context)
            return
        }
        val next = !prefs.shieldEnabled
        prefs.shieldEnabled = next
        shieldFlow.value = next
        if (next) HabitsShieldService.start(context) else HabitsShieldService.stop(context)
        HabitsNotificationListenerService.requestSweep(context)
    }

    fun toggleDiffractionBoost() {
        val next = !prefs.diffractionBoost
        prefs.diffractionBoost = next
        diffractFlow.value = next
    }

    fun updateDailyGoal(minutes: Int) {
        val clamped = minutes.coerceIn(30, 480)
        prefs.dailyGoalMinutes = clamped
        goalFlow.value = clamped
        refreshAll()
    }

    fun dismissInsightToday() {
        prefs.insightDismissedEpochDay = LocalDate.now().toEpochDay()
        insightDismissedFlow.value = true
    }

    fun toggleFocusSession() {
        if (prefs.isFocusRunning) {
            val remMs = (prefs.focusEndEpochMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
            prefs.focusRemainingPausedMs = remMs
            prefs.isFocusRunning = false
            focusRunningFlow.value = false
            focusSecondsFlow.value = remMs / 1000L
        } else {
            val remMs = prefs.focusRemainingPausedMs.takeIf { it > 1_000L } ?: HabitsPrefsStore.DEFAULT_FOCUS_MS
            prefs.focusEndEpochMs = System.currentTimeMillis() + remMs
            prefs.isFocusRunning = true
            focusRunningFlow.value = true
            focusSecondsFlow.value = remMs / 1000L
        }
        HabitsNotificationListenerService.requestSweep(context)
    }

    fun setFocusDuration(minutes: Int) {
        val ms = minutes.coerceIn(5, 180) * 60_000L
        prefs.focusRemainingPausedMs = ms
        if (prefs.isFocusRunning) {
            prefs.focusEndEpochMs = System.currentTimeMillis() + ms
        }
        focusSecondsFlow.value = ms / 1000L
    }

    fun adjustRuleLimit(rule: AppRuleEntity, deltaMinutes: Int) {
        viewModelScope.launch {
            val next = (rule.dailyLimitMinutes + deltaMinutes).coerceIn(5, 180)
            rulesRepository.upsertRule(rule.copy(dailyLimitMinutes = next))
        }
    }

    fun toggleRuleEnabled(rule: AppRuleEntity, enabled: Boolean) {
        viewModelScope.launch {
            rulesRepository.upsertRule(rule.copy(isEnabled = enabled))
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun setRuleMethod(rule: AppRuleEntity, method: EnforcementMethod) {
        viewModelScope.launch {
            rulesRepository.upsertRule(rule.copy(methodName = method.name))
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun cycleRuleNotifSeverity(rule: AppRuleEntity) {
        viewModelScope.launch {
            val nextPolicy = rule.notifSeverity.next()
            rulesRepository.upsertRule(rule.copy(notifPolicyName = nextPolicy.name))
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun toggleAllTimeApp(app: InstalledApp) {
        viewModelScope.launch {
            val existing = rulesRepository.getAllRules().firstOrNull { it.packageName == app.packageName }
            if (existing != null) {
                rulesRepository.deleteRule(app.packageName)
            } else {
                rulesRepository.upsertRule(
                    AppRuleEntity(
                        packageName = app.packageName,
                        appName = app.appName,
                        dailyLimitMinutes = 30,
                        methodName = EnforcementMethod.FRICTION.name,
                        isEnabled = true
                    )
                )
            }
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun addCustomSchedule(
        name: String,
        startMinute: Int,
        endMinute: Int,
        daysMask: Int,
        appMethods: Map<String, EnforcementMethod>
    ) {
        viewModelScope.launch {
            rulesRepository.upsertSchedule(
                FocusScheduleEntity(
                    name = name,
                    startMinuteOfDay = startMinute,
                    endMinuteOfDay = endMinute,
                    daysMask = daysMask,
                    appMethodsSerialized = RuleEvaluator.serializeAppMethods(appMethods),
                    isEnabled = true
                )
            )
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun updateSchedule(schedule: FocusScheduleEntity) {
        viewModelScope.launch {
            rulesRepository.upsertSchedule(schedule)
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun toggleSchedule(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            rulesRepository.toggleSchedule(id, enabled)
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            rulesRepository.deleteSchedule(id)
            HabitsNotificationListenerService.requestSweep(context)
        }
    }

    fun stepCalendarMonth(delta: Long) {
        val next = calendarMonthFlow.value.plusMonths(delta)
        calendarMonthFlow.value = next
        calendarJob?.cancel()
        calendarJob = viewModelScope.launch {
            val totalPrevented = rulesRepository.getAllRules().sumOf { it.preventedCount }
            calendarDaysFlow.value = usageRepository.getMonthCalendar(
                month = next,
                dailyGoalMinutes = prefs.dailyGoalMinutes,
                totalPreventedToday = totalPrevented
            )
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            if (manual) updateStateFlow.value = UpdateUiState.Checking
            try {
                val info = AppUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                if (info != null) {
                    val shouldOpen = manual || !prefs.isUpdatePostponed(info.tagName)
                    updateStateFlow.value = UpdateUiState.Available(info, showDialog = shouldOpen)
                } else {
                    updateStateFlow.value = if (manual) UpdateUiState.UpToDate else UpdateUiState.Idle
                }
            } catch (t: Throwable) {
                if (manual) {
                    updateStateFlow.value = UpdateUiState.Failed(
                        info = null,
                        message = t.message ?: "Unable to check GitHub for updates."
                    )
                }
            }
        }
    }

    fun openUpdateConfirmationDialog() {
        val cur = updateStateFlow.value
        if (cur is UpdateUiState.Available) {
            updateStateFlow.value = cur.copy(showDialog = true)
        } else {
            checkForUpdates(manual = true)
        }
    }

    fun confirmUpdateNow() {
        if (updateDownloadJob?.isActive == true) return
        val info = when (val cur = updateStateFlow.value) {
            is UpdateUiState.Available -> cur.info
            is UpdateUiState.Failed -> cur.info
            else -> null
        } ?: return

        updateDownloadJob = viewModelScope.launch {
            updateStateFlow.value = UpdateUiState.Downloading(info, 0)
            try {
                val apkFile = AppUpdateChecker.downloadApk(context, info) { pct ->
                    updateStateFlow.value = UpdateUiState.Downloading(info, pct)
                }
                val launched = AppUpdateChecker.launchApkInstaller(context, apkFile)
                updateStateFlow.value = UpdateUiState.ReadyToInstall(
                    info = info,
                    apkFile = apkFile,
                    needsUnknownSourcesPerm = !launched
                )
            } catch (t: Throwable) {
                updateStateFlow.value = UpdateUiState.Failed(
                    info = info,
                    message = t.message ?: "Download failed. Please try again."
                )
            }
        }
    }

    fun installDownloadedApk() {
        val cur = updateStateFlow.value as? UpdateUiState.ReadyToInstall ?: return
        val needsPerm = !AppUpdateChecker.canInstallApk(context)
        val launched = AppUpdateChecker.launchApkInstaller(context, cur.apkFile)
        updateStateFlow.value = if (!launched && !needsPerm) {
            UpdateUiState.Failed(cur.info, "Package signature verification failed or installer unavailable.")
        } else {
            cur.copy(needsUnknownSourcesPerm = !launched)
        }
    }

    fun postponeUpdateLater() {
        val info = when (val cur = updateStateFlow.value) {
            is UpdateUiState.Available -> cur.info
            is UpdateUiState.ReadyToInstall -> cur.info
            is UpdateUiState.Failed -> cur.info
            else -> null
        }
        if (info != null) {
            prefs.updatePostponedTag = info.tagName
            prefs.updatePostponedUntilMs = System.currentTimeMillis() + 24 * 60 * 60_000L
            updateStateFlow.value = UpdateUiState.Available(info, showDialog = false)
        } else {
            updateStateFlow.value = UpdateUiState.Idle
        }
    }

    private fun computeRemainingSeconds(): Long {
        return if (prefs.isFocusRunning) {
            ((prefs.focusEndEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        } else {
            (prefs.focusRemainingPausedMs / 1000L).coerceAtLeast(0L)
        }
    }

    private fun buildTrackedAppItems(
        dash: DashboardUsageReport?,
        rules: List<AppRuleEntity>
    ): List<TrackedAppItem> {
        val ruleMap = rules.associateBy { it.packageName }
        val todayUsage = dash?.appUsageTodayMap.orEmpty()
        val weekLabels = dash?.weeklyDays?.map { it.shortDay } ?: listOf("M", "T", "W", "T", "F", "S", "S")

        val packages = (ruleMap.keys + todayUsage.keys).distinct()
        return packages.mapNotNull { pkg ->
            val rule = ruleMap[pkg]
            val entry = todayUsage[pkg]
            val usedMins = ((entry?.foregroundMs ?: 0L) / 60_000L).toInt()
            if (rule == null && usedMins <= 0) return@mapNotNull null

            val limitMins = rule?.dailyLimitMinutes ?: 60
            val appName = rule?.appName ?: entry?.appName ?: usageRepository.resolveAppName(pkg)
            val method = rule?.method ?: EnforcementMethod.FRICTION
            val realLast7 = dash?.appWeeklyHistory?.get(pkg)
                ?: weekLabels.mapIndexed { idx, lbl -> lbl to if (idx == weekLabels.lastIndex) usedMins else 0 }
            val activeHistDays = realLast7.filter { it.second > 0 }
            val avgMins = if (activeHistDays.isNotEmpty()) {
                (activeHistDays.sumOf { it.second }.toDouble() / activeHistDays.size).toInt()
            } else {
                usedMins
            }
            TrackedAppItem(
                packageName = pkg,
                appName = appName,
                usedMinutesToday = usedMins,
                limitMinutes = limitMins,
                methodLabel = if (method == EnforcementMethod.TURN_OFF) "Blocked" else method.label,
                isTurnedOff = rule?.isEnabled == true && method == EnforcementMethod.TURN_OFF,
                sevenDayAvgMinutes = avgMins,
                preventedCount = rule?.preventedCount ?: 0,
                pickupsToday = entry?.launchCount ?: 0,
                last7DaysMinutes = realLast7
            )
        }.sortedWith(
            compareByDescending<TrackedAppItem> { it.isTurnedOff }
                .thenByDescending { it.usedMinutesToday }
                .thenBy { it.packageName }
        )
            .take(12)
    }
}
