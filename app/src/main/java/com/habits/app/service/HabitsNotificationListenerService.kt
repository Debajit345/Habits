package com.habits.app.service

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.domain.limiter.RuleEvaluator
import com.habits.app.domain.limiter.RulesRepository
import com.habits.app.domain.usage.UsageRepository
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * Intercepts and cancels notifications posted by apps whose active enforcement
 * decision in Habits currently blocks access (Turn Off, exceeded limit, active
 * Deep Work Shield, or active focus schedule window).
 */
@AndroidEntryPoint
class HabitsNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var prefs: HabitsPrefsStore
    @Inject lateinit var rulesRepository: RulesRepository
    @Inject lateinit var usageRepository: UsageRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheMutex = Mutex()
    private var cachedAtMs: Long = 0L
    private var cachedRulesByPkg: Map<String, AppRuleEntity> = emptyMap()
    private var cachedSchedules: List<FocusScheduleEntity> = emptyList()
    private var cachedAppUsageMap: Map<String, Long> = emptyMap()

    private val sweepReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_SWEEP_NOTIFICATIONS) {
                scope.launch {
                    cachedAtMs = 0L
                    sweepActiveNotifications()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(ACTION_SWEEP_NOTIFICATIONS)
        ContextCompat.registerReceiver(
            this,
            sweepReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(sweepReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        scope.launch { sweepActiveNotifications() }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        if (shouldIgnoreSystemOrOwn(posted)) return

        scope.launch {
            if (isPackageNotificationBlocked(posted.packageName)) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        cancelNotification(posted.key)
                    } else {
                        @Suppress("DEPRECATION")
                        cancelNotification(posted.packageName, posted.tag, posted.id)
                    }
                }
            }
        }
    }

    private suspend fun getEvaluationSnapshot(now: Long, forceRefresh: Boolean = false): Triple<Map<String, AppRuleEntity>, List<FocusScheduleEntity>, Map<String, Long>> =
        cacheMutex.withLock {
            if (forceRefresh || (now - cachedAtMs) >= 2_000L) {
                cachedRulesByPkg = rulesRepository.getAllRules().associateBy { it.packageName }
                cachedSchedules = rulesRepository.getEnabledSchedules()
                cachedAppUsageMap = usageRepository.getTodayAppUsageMap().second
                cachedAtMs = now
            }
            Triple(cachedRulesByPkg, cachedSchedules, cachedAppUsageMap)
        }

    private fun evalBlocked(
        pkg: String,
        now: Long,
        focusActive: Boolean,
        rulesByPkg: Map<String, AppRuleEntity>,
        schedules: List<FocusScheduleEntity>,
        appUsageMap: Map<String, Long>
    ): Boolean {
        val rule = rulesByPkg[pkg]
        val usedMs = appUsageMap[pkg] ?: 0L
        val appName = rule?.appName ?: usageRepository.resolveAppName(pkg)
        return RuleEvaluator.shouldBlockNotification(
            packageName = pkg,
            appName = appName,
            shieldEnabled = prefs.shieldEnabled,
            focusSessionActive = focusActive,
            nowMs = now,
            appUsedTodayMs = usedMs,
            appRule = rule,
            schedules = schedules,
            temporaryOverrideUntilMs = rulesRepository.getTemporaryPassUntil(pkg)
        )
    }

    private suspend fun sweepActiveNotifications() {
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        if (!prefs.shieldEnabled || !PermissionHelper.hasAll(this)) return
        val now = System.currentTimeMillis()
        val focusActive = prefs.isFocusRunning && prefs.focusEndEpochMs > now
        val (rulesByPkg, schedules, appUsageMap) = getEvaluationSnapshot(now, forceRefresh = true)

        for (sbn in current) {
            if (shouldIgnoreSystemOrOwn(sbn)) continue
            val pkg = sbn.packageName ?: continue
            if (evalBlocked(pkg, now, focusActive, rulesByPkg, schedules, appUsageMap)) {
                runCatching { cancelNotification(sbn.key) }
            }
        }
    }

    private fun shouldIgnoreSystemOrOwn(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return true
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return true
        if (RuleEvaluator.isPaymentOrBankingApp(pkg)) return true
        if (sbn.isOngoing) return true
        val cat = sbn.notification?.category
        if (cat == Notification.CATEGORY_CALL || cat == Notification.CATEGORY_ALARM) return true
        return false
    }

    private suspend fun isPackageNotificationBlocked(pkg: String): Boolean {
        if (!prefs.shieldEnabled || !PermissionHelper.hasAll(this)) return false
        val now = System.currentTimeMillis()
        val focusActive = prefs.isFocusRunning && prefs.focusEndEpochMs > now
        val (rulesByPkg, schedules, appUsageMap) = getEvaluationSnapshot(now)
        return evalBlocked(pkg, now, focusActive, rulesByPkg, schedules, appUsageMap)
    }

    companion object {
        const val ACTION_SWEEP_NOTIFICATIONS = "com.habits.app.ACTION_SWEEP_NOTIFICATIONS"

        fun requestSweep(context: Context) {
            runCatching {
                context.sendBroadcast(
                    Intent(ACTION_SWEEP_NOTIFICATIONS).apply {
                        setPackage(context.packageName)
                    }
                )
            }
        }
    }
}
