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
import com.habits.app.HabitsApp
import com.habits.app.MainActivity
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.domain.limiter.RuleEvaluator
import com.habits.app.domain.limiter.RulesRepository
import com.habits.app.domain.limiter.ShieldDecision
import com.habits.app.domain.usage.UsageRepository
import com.habits.app.ui.overlay.ShieldOverlayActivity
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class HabitsShieldService : Service() {

    @Inject lateinit var usageRepository: UsageRepository
    @Inject lateinit var rulesRepository: RulesRepository
    @Inject lateinit var prefs: HabitsPrefsStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    @Volatile
    private var screenOn = true
    private var lastForegroundPkg: String? = null
    private var lastOverlayPkg: String? = null
    private var lastOverlayMs: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> screenOn = false
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> screenOn = true
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        screenOn = pm.isInteractive
        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_APP_CHANGED) {
            val pkg = intent.getStringExtra(EXTRA_PKG)
            if (pkg != null) {
                scope.launch { evaluatePackage(pkg, isFresh = pkg != lastForegroundPkg) }
            }
        }

        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        if (monitorJob?.isActive != true) {
            monitorJob = scope.launch {
                while (isActive) {
                    if (prefs.shieldEnabled && screenOn && PermissionHelper.hasUsageStatsPermission(this@HabitsShieldService)) {
                        try {
                            val pkg = usageRepository.getCurrentForegroundPackage()
                            if (pkg != null) {
                                evaluatePackage(pkg, isFresh = pkg != lastForegroundPkg)
                            }
                        } catch (_: Exception) {
                        }
                    }
                    delay(1_000L)
                }
            }
        }
        return START_STICKY
    }

    private suspend fun evaluatePackage(pkg: String, isFresh: Boolean) {
        if (pkg == packageName || pkg == "com.android.systemui") {
            lastForegroundPkg = pkg
            return
        }

        val now = System.currentTimeMillis()
        val focusActive = prefs.isFocusRunning && prefs.focusEndEpochMs > now
        val rules = rulesRepository.getAllRules().associateBy { it.packageName }
        val schedules = rulesRepository.getEnabledSchedules()
        val (_, appMap) = usageRepository.getTodayAppUsageMap()
        val usedMs = appMap[pkg] ?: 0L
        val appName = usageRepository.resolveAppName(pkg)

        val decision = RuleEvaluator.evaluate(
            packageName = pkg,
            appName = appName,
            shieldEnabled = prefs.shieldEnabled,
            focusSessionActive = focusActive,
            nowMs = now,
            appUsedTodayMs = usedMs,
            appRule = rules[pkg],
            schedules = schedules,
            isFreshAppLaunch = isFresh
        )
        lastForegroundPkg = pkg

        when (decision) {
            is ShieldDecision.Allowed -> {
                if (lastOverlayPkg == pkg) lastOverlayPkg = null
            }
            is ShieldDecision.ShowBreathingFriction -> {
                if (PermissionHelper.hasOverlayPermission(this) && (lastOverlayPkg != pkg || now - lastOverlayMs > 3_000L)) {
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
                if (PermissionHelper.hasOverlayPermission(this) && (lastOverlayPkg != pkg || now - lastOverlayMs > 2_000L)) {
                    lastOverlayPkg = pkg
                    lastOverlayMs = now
                    rulesRepository.recordPrevented(pkg)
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
        unregisterReceiver(screenReceiver)
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIF_ID = 2001
        private const val ACTION_APP_CHANGED = "com.habits.app.ACTION_APP_CHANGED"
        private const val EXTRA_PKG = "pkg"

        fun start(context: Context) {
            val intent = Intent(context, HabitsShieldService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun notifyWindowChanged(context: Context, packageName: String) {
            val intent = Intent(context, HabitsShieldService::class.java).apply {
                action = ACTION_APP_CHANGED
                putExtra(EXTRA_PKG, packageName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
