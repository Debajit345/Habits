package com.habits.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.habits.app.HabitsApp
import com.habits.app.MainActivity
import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.domain.limiter.RuleEvaluator
import com.habits.app.domain.limiter.RulesRepository
import com.habits.app.domain.limiter.ShieldDecision
import com.habits.app.domain.usage.ForegroundPollState
import com.habits.app.domain.usage.UsageRepository
import com.habits.app.ui.overlay.ShieldOverlayActivity
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class HabitsShieldService : Service() {

    @Inject lateinit var usageRepository: UsageRepository
    @Inject lateinit var rulesRepository: RulesRepository
    @Inject lateinit var prefs: HabitsPrefsStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    @Volatile
    private var screenOn = true
    private val pollState = ForegroundPollState()
    @Volatile private var lastForegroundPkg: String? = null
    @Volatile private var lastOverlayPkg: String? = null
    @Volatile private var lastOverlayMs: Long = 0L

    private var cachedDayEpoch: Long = -1L
    private var cachedAppUsageMap: Map<String, Long> = emptyMap()
    private var cachedUsageFetchMs: Long = 0L
    private var cachedRulesMap: Map<String, AppRuleEntity> = emptyMap()
    private var cachedSchedules: List<FocusScheduleEntity> = emptyList()
    private var cachedRulesFetchMs: Long = 0L
    @Volatile private var activeSessionPkg: String? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    pollState.clearActive(System.currentTimeMillis())
                    lastForegroundPkg = null
                    lastOverlayPkg = null
                    activeSessionPkg = null
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> screenOn = true
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        screenOn = pm.isInteractive
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        if (!prefs.shieldEnabled || !PermissionHelper.hasAll(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (monitorJob?.isActive != true) {
            monitorJob = scope.launch {
                while (isActive) {
                    if (prefs.shieldEnabled && screenOn && PermissionHelper.hasAll(this@HabitsShieldService)) {
                        try {
                            val now = System.currentTimeMillis()
                            val pkg = usageRepository.pollCurrentForegroundPackage(pollState, now)
                            if (pkg != null) {
                                evaluatePackage(pkg, isFresh = pkg != lastForegroundPkg, now = now)
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                        }
                    }
                    delay(500L)
                }
            }
        }
        return START_STICKY
    }

    private suspend fun evaluatePackage(pkg: String, isFresh: Boolean, now: Long) {
        if (pkg == packageName) {
            lastForegroundPkg = pkg
            activeSessionPkg = null
            return
        }
        if (pkg == "com.android.systemui" || RuleEvaluator.isPaymentOrBankingApp(pkg)) {
            lastForegroundPkg = pkg
            if (lastOverlayPkg != pkg) lastOverlayPkg = null
            activeSessionPkg = null
            return
        }
        if (lastOverlayPkg != null && lastOverlayPkg != pkg) {
            lastOverlayPkg = null
        }

        val todayEpoch = LocalDate.now().toEpochDay()
        if (cachedDayEpoch != todayEpoch || isFresh || (now - cachedUsageFetchMs) >= 3_000L) {
            val (_, appMap) = usageRepository.getTodayAppUsageMap()
            cachedAppUsageMap = appMap
            cachedUsageFetchMs = now
            cachedDayEpoch = todayEpoch
        }

        if (isFresh || (now - cachedRulesFetchMs) >= 1_500L) {
            cachedRulesMap = rulesRepository.getAllRules().associateBy { it.packageName }
            cachedSchedules = rulesRepository.getEnabledSchedules()
            cachedRulesFetchMs = now
        }

        val focusActive = prefs.isFocusRunning && prefs.focusEndEpochMs > now
        val rules = cachedRulesMap
        val schedules = cachedSchedules
        val liveDeltaMs = if (activeSessionPkg == pkg && cachedUsageFetchMs > 0L && now > cachedUsageFetchMs) {
            (now - cachedUsageFetchMs).coerceAtMost(4_000L)
        } else {
            0L
        }
        val usedMs = (cachedAppUsageMap[pkg] ?: 0L) + liveDeltaMs
        activeSessionPkg = pkg
        val appName = usageRepository.resolveAppName(pkg)
        val tempPassUntil = rulesRepository.getTemporaryPassUntil(pkg)

        val decision = RuleEvaluator.evaluate(
            packageName = pkg,
            appName = appName,
            shieldEnabled = prefs.shieldEnabled,
            focusSessionActive = focusActive,
            nowMs = now,
            appUsedTodayMs = usedMs,
            appRule = rules[pkg],
            schedules = schedules,
            isFreshAppLaunch = isFresh,
            temporaryOverrideUntilMs = tempPassUntil
        )
        lastForegroundPkg = pkg

        when (decision) {
            is ShieldDecision.Allowed -> {
                if (lastOverlayPkg == pkg) lastOverlayPkg = null
            }
            is ShieldDecision.ShowBreathingFriction -> {
                if (lastOverlayPkg != pkg || now - lastOverlayMs > 3_000L) {
                    lastOverlayPkg = pkg
                    lastOverlayMs = now
                    startActivity(
                        ShieldOverlayActivity.createIntent(
                            context = this,
                            packageName = pkg,
                            appName = decision.appName,
                            title = "Take a deep breath",
                            subtitle = decision.subtitle,
                            isFriction = true,
                            isTurnedOff = false
                        )
                    )
                }
            }
            is ShieldDecision.ShowHardBlock -> {
                if (lastOverlayPkg != pkg || isFresh || now - lastOverlayMs > 1_500L) {
                    lastOverlayPkg = pkg
                    lastOverlayMs = now
                    rulesRepository.recordPrevented(pkg)
                    HabitsNotificationListenerService.requestSweep(this)
                    startActivity(
                        ShieldOverlayActivity.createIntent(
                            context = this,
                            packageName = pkg,
                            appName = decision.appName,
                            title = decision.title,
                            subtitle = decision.subtitle,
                            isFriction = false,
                            isTurnedOff = decision.isTurnedOff
                        )
                    )
                }
            }
        }
    }

    private fun buildNotification(): Notification {
        val pending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val status = if (prefs.shieldEnabled) "Shield On · Protecting your focus" else "Shield Off · Limits paused"
        return NotificationCompat.Builder(this, HabitsApp.CHANNEL_SHIELD_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Habits")
            .setContentText(status)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIF_ID = 2001

        fun start(context: Context) {
            val intent = Intent(context, HabitsShieldService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, HabitsShieldService::class.java))
        }
    }
}
