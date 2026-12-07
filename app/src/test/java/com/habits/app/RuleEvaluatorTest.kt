package com.habits.app.domain.limiter

import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.local.NotificationSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class RuleEvaluatorTest {

    private val utc = ZoneOffset.UTC

    private fun epochMs(year: Int, month: Int, day: Int, hour: Int, min: Int): Long =
        LocalDateTime.of(year, month, day, hour, min).toInstant(utc).toEpochMilli()

    @Test
    fun shieldOffAlwaysAllows() {
        val rule = AppRuleEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            dailyLimitMinutes = 10,
            methodName = EnforcementMethod.TURN_OFF.name,
            isEnabled = true
        )
        val decision = RuleEvaluator.evaluate(
            packageName = rule.packageName,
            appName = rule.appName,
            shieldEnabled = false,
            focusSessionActive = true,
            nowMs = 1_000_000L,
            appUsedTodayMs = 60 * 60_000L,
            appRule = rule,
            schedules = emptyList(),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        assertEquals(ShieldDecision.Allowed, decision)
    }

    @Test
    fun emergencyOverrideBypassesBlockUntilExpiry() {
        val now = 10_000L
        val rule = AppRuleEntity(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            dailyLimitMinutes = 5,
            methodName = EnforcementMethod.HARD_BLOCK.name,
            isEnabled = true,
            emergencyOverrideUntilMs = now + 5 * 60_000L
        )
        val decision = RuleEvaluator.evaluate(
            packageName = rule.packageName,
            appName = rule.appName,
            shieldEnabled = true,
            focusSessionActive = true,
            nowMs = now,
            appUsedTodayMs = 120 * 60_000L,
            appRule = rule,
            schedules = emptyList(),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        assertEquals(ShieldDecision.Allowed, decision)
    }

    @Test
    fun turnedOffRuleBlocksImmediately() {
        val rule = AppRuleEntity(
            packageName = "com.zhiliaoapp.musically",
            appName = "TikTok",
            dailyLimitMinutes = 30,
            methodName = EnforcementMethod.TURN_OFF.name,
            isEnabled = true
        )
        val decision = RuleEvaluator.evaluate(
            packageName = rule.packageName,
            appName = rule.appName,
            shieldEnabled = true,
            focusSessionActive = false,
            nowMs = 5_000L,
            appUsedTodayMs = 0L,
            appRule = rule,
            schedules = emptyList(),
            isFreshAppLaunch = false,
            zoneId = utc
        )
        assertTrue(decision is ShieldDecision.ShowHardBlock)
        assertTrue((decision as ShieldDecision.ShowHardBlock).isTurnedOff)
    }

    @Test
    fun frictionShowsBreathingOnFreshLaunchUnderLimit() {
        val rule = AppRuleEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            dailyLimitMinutes = 30,
            methodName = EnforcementMethod.FRICTION.name,
            isEnabled = true
        )
        val fresh = RuleEvaluator.evaluate(
            packageName = rule.packageName,
            appName = rule.appName,
            shieldEnabled = true,
            focusSessionActive = false,
            nowMs = 5_000L,
            appUsedTodayMs = 10 * 60_000L,
            appRule = rule,
            schedules = emptyList(),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        val ongoing = RuleEvaluator.evaluate(
            packageName = rule.packageName,
            appName = rule.appName,
            shieldEnabled = true,
            focusSessionActive = false,
            nowMs = 6_000L,
            appUsedTodayMs = 10 * 60_000L,
            appRule = rule,
            schedules = emptyList(),
            isFreshAppLaunch = false,
            zoneId = utc
        )
        assertTrue(fresh is ShieldDecision.ShowBreathingFriction)
        assertEquals(ShieldDecision.Allowed, ongoing)
    }

    @Test
    fun midnightWrappingScheduleEvaluatesAcrossDayBoundary() {
        // 2026-11-27 is Friday (dayOfWeek = 5 -> bit index 4)
        // Night Focus: 22:00 -> 06:00 enabled on Friday only (1 shl 4 = 16)
        val nightSchedule = FocusScheduleEntity(
            id = 1L,
            name = "Night Focus",
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 6 * 60,
            daysMask = 1 shl 4,
            appMethodsSerialized = "com.instagram.android=TURN_OFF",
            isEnabled = true
        )
        val fridayLate = epochMs(2026, 11, 27, 23, 30)
        val saturdayEarly = epochMs(2026, 11, 28, 4, 15)
        val saturdayMorningAfterEnd = epochMs(2026, 11, 28, 7, 0)

        assertTrue(RuleEvaluator.isScheduleActiveAt(nightSchedule, fridayLate, utc))
        assertTrue(RuleEvaluator.isScheduleActiveAt(nightSchedule, saturdayEarly, utc))
        assertFalse(RuleEvaluator.isScheduleActiveAt(nightSchedule, saturdayMorningAfterEnd, utc))

        val decision = RuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            appName = "Instagram",
            shieldEnabled = true,
            focusSessionActive = false,
            nowMs = saturdayEarly,
            appUsedTodayMs = 0L,
            appRule = AppRuleEntity("com.instagram.android", "Instagram", 30, EnforcementMethod.SCHEDULE.name),
            schedules = listOf(nightSchedule),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        assertTrue(decision is ShieldDecision.ShowHardBlock)
        assertTrue((decision as ShieldDecision.ShowHardBlock).isTurnedOff)
    }

    @Test
    fun notificationSuppressionMatchesHardBlockDecisionsOnly() {
        val hardBlockRule = AppRuleEntity(
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            dailyLimitMinutes = 30,
            methodName = EnforcementMethod.HARD_BLOCK.name,
            isEnabled = true
        )
        // Under limit + no Deep Work Shield: notifications allowed
        val underLimit = RuleEvaluator.evaluate(
            packageName = hardBlockRule.packageName,
            appName = hardBlockRule.appName,
            shieldEnabled = true,
            focusSessionActive = false,
            nowMs = 10_000L,
            appUsedTodayMs = 5 * 60_000L,
            appRule = hardBlockRule,
            schedules = emptyList(),
            isFreshAppLaunch = false,
            zoneId = utc
        )
        assertEquals(ShieldDecision.Allowed, underLimit)

        // Deep Work Focus active: under-limit social app shows a warning on fresh launch,
        // and pauses ALL device notifications via shouldBlockNotification
        val duringFocusOpen = RuleEvaluator.evaluate(
            packageName = hardBlockRule.packageName,
            appName = hardBlockRule.appName,
            shieldEnabled = true,
            focusSessionActive = true,
            nowMs = 10_000L,
            appUsedTodayMs = 5 * 60_000L,
            appRule = hardBlockRule,
            schedules = emptyList(),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        assertTrue(duringFocusOpen is ShieldDecision.ShowBreathingFriction)
        assertTrue(
            RuleEvaluator.shouldBlockNotification(
                packageName = "com.any.random.app",
                appName = "RandomApp",
                shieldEnabled = true,
                focusSessionActive = true,
                nowMs = 10_000L,
                appUsedTodayMs = 0L,
                appRule = null,
                schedules = emptyList(),
                zoneId = utc
            )
        )
    }

    @Test
    fun notificationSeverityRespectsEnforcementLevelAndOverrides() {
        val turnOffRule = AppRuleEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            dailyLimitMinutes = 30,
            methodName = EnforcementMethod.TURN_OFF.name,
            notifPolicyName = NotificationSeverity.AUTO.name
        )
        assertTrue(
            RuleEvaluator.shouldBlockNotification(
                packageName = turnOffRule.packageName,
                appName = turnOffRule.appName,
                shieldEnabled = true,
                focusSessionActive = false,
                nowMs = 10_000L,
                appUsedTodayMs = 0L,
                appRule = turnOffRule,
                schedules = emptyList(),
                zoneId = utc
            )
        )

        val hardBlockRule = turnOffRule.copy(methodName = EnforcementMethod.HARD_BLOCK.name)
        assertTrue(
            RuleEvaluator.shouldBlockNotification(
                packageName = hardBlockRule.packageName,
                appName = hardBlockRule.appName,
                shieldEnabled = true,
                focusSessionActive = false,
                nowMs = 10_000L,
                appUsedTodayMs = 60_000L,
                appRule = hardBlockRule,
                schedules = emptyList(),
                zoneId = utc
            )
        )

        val frictionUnderLimit = turnOffRule.copy(methodName = EnforcementMethod.FRICTION.name)
        assertFalse(
            RuleEvaluator.shouldBlockNotification(
                packageName = frictionUnderLimit.packageName,
                appName = frictionUnderLimit.appName,
                shieldEnabled = true,
                focusSessionActive = false,
                nowMs = 10_000L,
                appUsedTodayMs = 5 * 60_000L,
                appRule = frictionUnderLimit,
                schedules = emptyList(),
                zoneId = utc
            )
        )
        assertTrue(
            RuleEvaluator.shouldBlockNotification(
                packageName = frictionUnderLimit.packageName,
                appName = frictionUnderLimit.appName,
                shieldEnabled = true,
                focusSessionActive = false,
                nowMs = 10_000L,
                appUsedTodayMs = 31 * 60_000L,
                appRule = frictionUnderLimit,
                schedules = emptyList(),
                zoneId = utc
            )
        )

        val explicitlyAllowed = turnOffRule.copy(notifPolicyName = NotificationSeverity.ALLOW.name)
        assertFalse(
            RuleEvaluator.shouldBlockNotification(
                packageName = explicitlyAllowed.packageName,
                appName = explicitlyAllowed.appName,
                shieldEnabled = true,
                focusSessionActive = false,
                nowMs = 10_000L,
                appUsedTodayMs = 90 * 60_000L,
                appRule = explicitlyAllowed,
                schedules = emptyList(),
                zoneId = utc
            )
        )
    }

    @Test
    fun paymentAndUpiAppsAreNeverBlockedOrIntercepted() {
        val paytmRule = AppRuleEntity(
            packageName = "net.one97.paytm",
            appName = "Paytm",
            dailyLimitMinutes = 5,
            methodName = EnforcementMethod.TURN_OFF.name,
            notifPolicyName = NotificationSeverity.BLOCK_ALL.name
        )
        assertEquals(
            ShieldDecision.Allowed,
            RuleEvaluator.evaluate(
                packageName = paytmRule.packageName,
                appName = paytmRule.appName,
                shieldEnabled = true,
                focusSessionActive = true,
                nowMs = 10_000L,
                appUsedTodayMs = 120 * 60_000L,
                appRule = paytmRule,
                schedules = emptyList(),
                isFreshAppLaunch = true,
                zoneId = utc
            )
        )
        assertFalse(
            RuleEvaluator.shouldBlockNotification(
                packageName = paytmRule.packageName,
                appName = paytmRule.appName,
                shieldEnabled = true,
                focusSessionActive = true,
                nowMs = 10_000L,
                appUsedTodayMs = 120 * 60_000L,
                appRule = paytmRule,
                schedules = emptyList(),
                zoneId = utc
            )
        )
        assertTrue(RuleEvaluator.isPaymentOrBankingApp("com.phonepe.app"))
        assertTrue(RuleEvaluator.isPaymentOrBankingApp("com.google.android.apps.nbu.paisa.user"))
    }

    @Test
    fun temporaryPassOverridesSocialAndScheduleWithoutAppRule() {
        val now = epochMs(2026, 11, 27, 8, 15)
        val morningSchedule = FocusScheduleEntity(
            id = 2L,
            name = "Morning Focus",
            startMinuteOfDay = 7 * 60,
            endMinuteOfDay = 9 * 60,
            daysMask = 0b1111111,
            appMethodsSerialized = "com.reddit.frontpage=TURN_OFF",
            isEnabled = true
        )

        val blockedWithoutPass = RuleEvaluator.evaluate(
            packageName = "com.reddit.frontpage",
            appName = "Reddit",
            shieldEnabled = true,
            focusSessionActive = true,
            nowMs = now,
            appUsedTodayMs = 0L,
            appRule = null,
            schedules = listOf(morningSchedule),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        assertTrue(blockedWithoutPass is ShieldDecision.ShowHardBlock)
        assertTrue((blockedWithoutPass as ShieldDecision.ShowHardBlock).isTurnedOff)

        val focusFrictionOnly = RuleEvaluator.evaluate(
            packageName = "com.reddit.frontpage",
            appName = "Reddit",
            shieldEnabled = true,
            focusSessionActive = true,
            nowMs = now,
            appUsedTodayMs = 0L,
            appRule = null,
            schedules = emptyList(),
            isFreshAppLaunch = true,
            zoneId = utc
        )
        assertTrue(focusFrictionOnly is ShieldDecision.ShowBreathingFriction)

        val allowedWithPass = RuleEvaluator.evaluate(
            packageName = "com.reddit.frontpage",
            appName = "Reddit",
            shieldEnabled = true,
            focusSessionActive = true,
            nowMs = now,
            appUsedTodayMs = 0L,
            appRule = null,
            schedules = listOf(morningSchedule),
            isFreshAppLaunch = true,
            zoneId = utc,
            temporaryOverrideUntilMs = now + 5 * 60_000L
        )
        assertEquals(ShieldDecision.Allowed, allowedWithPass)

        assertFalse(
            RuleEvaluator.shouldBlockNotification(
                packageName = "com.reddit.frontpage",
                appName = "Reddit",
                shieldEnabled = true,
                focusSessionActive = true,
                nowMs = now,
                appUsedTodayMs = 0L,
                appRule = null,
                schedules = listOf(morningSchedule),
                zoneId = utc,
                temporaryOverrideUntilMs = now + 5 * 60_000L
            )
        )
    }

    @Test
    fun allowNotificationPolicySurvivesFocusSessionWhileOtherAppsMute() {
        val allowedRule = AppRuleEntity(
            packageName = "com.slack.android",
            appName = "Slack",
            dailyLimitMinutes = 60,
            methodName = EnforcementMethod.FRICTION.name,
            notifPolicyName = NotificationSeverity.ALLOW.name
        )
        assertFalse(
            RuleEvaluator.shouldBlockNotification(
                packageName = allowedRule.packageName,
                appName = allowedRule.appName,
                shieldEnabled = true,
                focusSessionActive = true,
                nowMs = 10_000L,
                appUsedTodayMs = 0L,
                appRule = allowedRule,
                schedules = emptyList(),
                zoneId = utc
            )
        )
        assertTrue(
            RuleEvaluator.shouldBlockNotification(
                packageName = "com.instagram.android",
                appName = "Instagram",
                shieldEnabled = true,
                focusSessionActive = true,
                nowMs = 10_000L,
                appUsedTodayMs = 0L,
                appRule = null,
                schedules = emptyList(),
                zoneId = utc
            )
        )
    }
}
