package com.habits.app.domain.limiter

import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.local.NotificationSeverity
import com.habits.app.nativecore.NativeHabitsEngine
import java.time.Instant
import java.time.ZoneId

sealed interface ShieldDecision {
    data object Allowed : ShieldDecision
    data class ShowBreathingFriction(
        val appName: String,
        val subtitle: String
    ) : ShieldDecision
    data class ShowHardBlock(
        val appName: String,
        val title: String,
        val subtitle: String,
        val isTurnedOff: Boolean
    ) : ShieldDecision
}

object RuleEvaluator {

    private val PAYMENT_SAFE_PACKAGES = setOf(
        "net.one97.paytm",
        "com.paytm.pgsdk",
        "com.paytm.merchants",
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "in.org.npci.upiapp",
        "com.dreamplug.androidapp",
        "com.mobikwik_new",
        "com.freecharge.android",
        "com.csam.icici.bank.imobile",
        "com.sbi.lotusintouch",
        "com.sbi.SBIFreedomPlus",
        "com.snapwork.hdfc",
        "com.axis.mobile",
        "com.msf.kbank.mobile"
    )

    fun isPaymentOrBankingApp(packageName: String): Boolean {
        return packageName in PAYMENT_SAFE_PACKAGES ||
            packageName.startsWith("net.one97.paytm") ||
            packageName.startsWith("com.paytm.")
    }

    private val SOCIAL_PACKAGES = setOf(
        "com.instagram.android",
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.reddit.frontpage",
        "com.twitter.android",
        "com.facebook.katana",
        "com.snapchat.android",
        "com.whatsapp",
        "com.instagram.barcelona"
    )

    fun evaluate(
        packageName: String,
        appName: String,
        shieldEnabled: Boolean,
        focusSessionActive: Boolean,
        nowMs: Long,
        appUsedTodayMs: Long,
        appRule: AppRuleEntity?,
        schedules: List<FocusScheduleEntity>,
        isFreshAppLaunch: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault(),
        temporaryOverrideUntilMs: Long = 0L
    ): ShieldDecision {
        if (!shieldEnabled) return ShieldDecision.Allowed
        if (isPaymentOrBankingApp(packageName)) return ShieldDecision.Allowed

        val activeOverrideUntil = maxOf(appRule?.emergencyOverrideUntilMs ?: 0L, temporaryOverrideUntilMs)
        if (activeOverrideUntil > nowMs) {
            return ShieldDecision.Allowed
        }

        // 1. All-Time Rules
        if (appRule != null && appRule.isEnabled) {
            when (appRule.method) {
                EnforcementMethod.TURN_OFF -> {
                    return ShieldDecision.ShowHardBlock(
                        appName = appName,
                        title = "$appName is Blocked",
                        subtitle = "Block enforcement is active in Habits Limits.",
                        isTurnedOff = true
                    )
                }
                EnforcementMethod.HARD_BLOCK -> {
                    if (appUsedTodayMs >= appRule.dailyLimitMinutes * 60_000L) {
                        return ShieldDecision.ShowHardBlock(
                            appName = appName,
                            title = "$appName Limit Reached",
                            subtitle = "You reached your ${appRule.dailyLimitMinutes}m daily limit.",
                            isTurnedOff = false
                        )
                    }
                }
                EnforcementMethod.FRICTION -> {
                    if (appUsedTodayMs >= appRule.dailyLimitMinutes * 60_000L) {
                        return ShieldDecision.ShowHardBlock(
                            appName = appName,
                            title = "$appName Limit Reached",
                            subtitle = "Daily ${appRule.dailyLimitMinutes}m budget completed.",
                            isTurnedOff = false
                        )
                    }
                    if (isFreshAppLaunch && !focusSessionActive) {
                        return ShieldDecision.ShowBreathingFriction(
                            appName = appName,
                            subtitle = "Take a deep breath before opening $appName."
                        )
                    }
                }
                EnforcementMethod.SCHEDULE -> {
                    // Defer to scheduled windows below
                }
            }
        }

        // 2. Strict TURN_OFF Scheduled Windows take precedence over softer Focus friction
        for (sched in schedules) {
            if (!sched.isEnabled) continue
            if (!isScheduleActiveAt(sched, nowMs, zoneId)) continue
            val schedMethod = parseAppMethods(sched.appMethodsSerialized)[packageName] ?: continue
            if (schedMethod == EnforcementMethod.TURN_OFF) {
                return ShieldDecision.ShowHardBlock(
                    appName = appName,
                    title = "${sched.name} · Blocked",
                    subtitle = "$appName is blocked during ${sched.name}.",
                    isTurnedOff = true
                )
            }
        }

        // 3. Deep Work Focus Warning for social / tracked apps
        if (focusSessionActive && isFreshAppLaunch && (packageName in SOCIAL_PACKAGES || appRule != null)) {
            return ShieldDecision.ShowBreathingFriction(
                appName = appName,
                subtitle = "Focus Mode active · All notifications paused. Still open $appName?"
            )
        }

        // 4. Remaining Scheduled Windows (Hard Block / Schedule / Friction)
        for (sched in schedules) {
            if (!sched.isEnabled) continue
            if (!isScheduleActiveAt(sched, nowMs, zoneId)) continue
            val schedMethod = parseAppMethods(sched.appMethodsSerialized)[packageName] ?: continue
            return when (schedMethod) {
                EnforcementMethod.TURN_OFF -> ShieldDecision.ShowHardBlock(
                    appName = appName,
                    title = "${sched.name} · Blocked",
                    subtitle = "$appName is blocked during ${sched.name}.",
                    isTurnedOff = true
                )
                EnforcementMethod.HARD_BLOCK, EnforcementMethod.SCHEDULE -> ShieldDecision.ShowHardBlock(
                    appName = appName,
                    title = sched.name,
                    subtitle = "$appName limit reached during your scheduled focus window.",
                    isTurnedOff = false
                )
                EnforcementMethod.FRICTION -> {
                    if (isFreshAppLaunch) {
                        ShieldDecision.ShowBreathingFriction(
                            appName = appName,
                            subtitle = "${sched.name} mindful check for $appName."
                        )
                    } else {
                        ShieldDecision.Allowed
                    }
                }
            }
        }

        return ShieldDecision.Allowed
    }

    /**
     * Evaluates whether notifications from [packageName] should be suppressed.
     * When Deep Work Focus is running, ALL non-essential device notifications are paused.
     */
    fun shouldBlockNotification(
        packageName: String,
        appName: String,
        shieldEnabled: Boolean,
        focusSessionActive: Boolean,
        nowMs: Long,
        appUsedTodayMs: Long,
        appRule: AppRuleEntity?,
        schedules: List<FocusScheduleEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        temporaryOverrideUntilMs: Long = 0L
    ): Boolean {
        if (!shieldEnabled) return false
        if (isPaymentOrBankingApp(packageName)) return false
        val activeOverrideUntil = maxOf(appRule?.emergencyOverrideUntilMs ?: 0L, temporaryOverrideUntilMs)
        if (activeOverrideUntil > nowMs) return false
        if (appRule != null && appRule.isEnabled && appRule.notifSeverity == NotificationSeverity.ALLOW) {
            return false
        }
        if (focusSessionActive) return true

        if (appRule != null && appRule.isEnabled) {
            return when (appRule.notifSeverity) {
                NotificationSeverity.ALLOW -> false
                NotificationSeverity.BLOCK_ALL -> true
                NotificationSeverity.LOCKED_ONLY -> evaluate(
                    packageName = packageName,
                    appName = appName,
                    shieldEnabled = true,
                    focusSessionActive = focusSessionActive,
                    nowMs = nowMs,
                    appUsedTodayMs = appUsedTodayMs,
                    appRule = appRule,
                    schedules = schedules,
                    isFreshAppLaunch = false,
                    zoneId = zoneId
                ) is ShieldDecision.ShowHardBlock
                NotificationSeverity.AUTO -> when (appRule.method) {
                    EnforcementMethod.TURN_OFF, EnforcementMethod.HARD_BLOCK -> true
                    EnforcementMethod.SCHEDULE, EnforcementMethod.FRICTION -> evaluate(
                        packageName = packageName,
                        appName = appName,
                        shieldEnabled = true,
                        focusSessionActive = focusSessionActive,
                        nowMs = nowMs,
                        appUsedTodayMs = appUsedTodayMs,
                        appRule = appRule,
                        schedules = schedules,
                        isFreshAppLaunch = false,
                        zoneId = zoneId
                    ) is ShieldDecision.ShowHardBlock
                }
            }
        }

        // App without an active All-Time rule can still be blocked by an active schedule window
        for (sched in schedules) {
            if (!sched.isEnabled) continue
            if (!isScheduleActiveAt(sched, nowMs, zoneId)) continue
            val m = parseAppMethods(sched.appMethodsSerialized)[packageName] ?: continue
            if (m != EnforcementMethod.FRICTION || focusSessionActive) return true
        }
        return false
    }

    fun isScheduleActiveAt(
        schedule: FocusScheduleEntity,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val zoned = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val minuteOfDay = zoned.hour * 60 + zoned.minute
        val todayBit = 1 shl (zoned.dayOfWeek.value - 1) // Mon=0..Sun=6
        val prevBit = 1 shl ((zoned.dayOfWeek.value - 2 + 7) % 7)
        val start = schedule.startMinuteOfDay
        val end = schedule.endMinuteOfDay

        NativeHabitsEngine.isScheduleActiveNativeOrNull(
            startMin = start,
            endMin = end,
            daysMask = schedule.daysMask,
            currentMin = minuteOfDay,
            todayBit = todayBit,
            prevBit = prevBit
        )?.let { return it }

        return if (start <= end) {
            (schedule.daysMask and todayBit) != 0 && minuteOfDay in start until end
        } else {
            ((schedule.daysMask and todayBit) != 0 && minuteOfDay >= start) ||
                ((schedule.daysMask and prevBit) != 0 && minuteOfDay < end)
        }
    }

    fun parseAppMethods(serialized: String): Map<String, EnforcementMethod> {
        if (serialized.isBlank()) return emptyMap()
        return serialized.split("|").mapNotNull { entry ->
            val parts = entry.split("=", limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank()) {
                parts[0].trim() to EnforcementMethod.fromName(parts[1].trim())
            } else null
        }.toMap()
    }

    fun serializeAppMethods(map: Map<String, EnforcementMethod>): String {
        return map.entries.joinToString("|") { "${it.key}=${it.value.name}" }
    }
}
