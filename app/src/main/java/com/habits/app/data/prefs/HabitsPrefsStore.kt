package com.habits.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HabitsPrefsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("habits_prefs", Context.MODE_PRIVATE)

    var shieldEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHIELD_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SHIELD_ENABLED, value).apply()

    var dailyGoalMinutes: Int
        get() = prefs.getInt(KEY_DAILY_GOAL_MINS, 180)
        set(value) = prefs.edit().putInt(KEY_DAILY_GOAL_MINS, value.coerceIn(30, 480)).apply()

    var diffractionBoost: Boolean
        get() = prefs.getBoolean(KEY_DIFFRACTION_BOOST, false)
        set(value) = prefs.edit().putBoolean(KEY_DIFFRACTION_BOOST, value).apply()

    var insightDismissedEpochDay: Long
        get() = prefs.getLong(KEY_INSIGHT_DISMISSED_DAY, -1L)
        set(value) = prefs.edit().putLong(KEY_INSIGHT_DISMISSED_DAY, value).apply()

    var focusEndEpochMs: Long
        get() = prefs.getLong(KEY_FOCUS_END_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_FOCUS_END_MS, value).apply()

    var focusRemainingPausedMs: Long
        get() = prefs.getLong(KEY_FOCUS_PAUSED_REMAINING_MS, 42 * 60_000L + 15_000L)
        set(value) = prefs.edit().putLong(KEY_FOCUS_PAUSED_REMAINING_MS, value).apply()

    var isFocusRunning: Boolean
        get() = prefs.getBoolean(KEY_FOCUS_RUNNING, false)
        set(value) = prefs.edit().putBoolean(KEY_FOCUS_RUNNING, value).apply()

    var seededDefaults: Boolean
        get() = prefs.getBoolean(KEY_SEEDED_DEFAULTS, false)
        set(value) = prefs.edit().putBoolean(KEY_SEEDED_DEFAULTS, value).apply()

    fun setTemporaryPass(packageName: String, untilMs: Long) {
        prefs.edit().putLong(KEY_TEMP_PASS_PREFIX + packageName, untilMs).apply()
    }

    fun getTemporaryPassUntil(packageName: String): Long =
        prefs.getLong(KEY_TEMP_PASS_PREFIX + packageName, 0L)

    var updatePostponedTag: String
        get() = prefs.getString(KEY_UPDATE_POSTPONED_TAG, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_UPDATE_POSTPONED_TAG, value).apply()

    var updatePostponedUntilMs: Long
        get() = prefs.getLong(KEY_UPDATE_POSTPONED_UNTIL_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_UPDATE_POSTPONED_UNTIL_MS, value).apply()

    fun isUpdatePostponed(tagName: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        updatePostponedTag == tagName && updatePostponedUntilMs > nowMs

    companion object {
        private const val KEY_SHIELD_ENABLED = "shield_enabled"
        private const val KEY_DAILY_GOAL_MINS = "daily_goal_mins"
        private const val KEY_DIFFRACTION_BOOST = "diffraction_boost"
        private const val KEY_INSIGHT_DISMISSED_DAY = "insight_dismissed_day"
        private const val KEY_FOCUS_END_MS = "focus_end_ms"
        private const val KEY_FOCUS_PAUSED_REMAINING_MS = "focus_paused_remaining_ms"
        private const val KEY_FOCUS_RUNNING = "focus_running"
        private const val KEY_SEEDED_DEFAULTS = "seeded_defaults"
        private const val KEY_TEMP_PASS_PREFIX = "temp_pass_"
        private const val KEY_UPDATE_POSTPONED_TAG = "update_postponed_tag"
        private const val KEY_UPDATE_POSTPONED_UNTIL_MS = "update_postponed_until_ms"
    }
}
