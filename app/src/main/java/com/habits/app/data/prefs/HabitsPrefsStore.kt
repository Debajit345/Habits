package com.habits.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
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
        get() = prefs.getLong(KEY_FOCUS_PAUSED_REMAINING_MS, DEFAULT_FOCUS_MS)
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

    fun hasUnlockPin(): Boolean =
        !prefs.getString(KEY_UNLOCK_PIN_HASH, null).isNullOrBlank()

    fun pinLockoutRemainingMs(nowMs: Long = System.currentTimeMillis()): Long =
        (prefs.getLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L) - nowMs).coerceAtLeast(0L)

    fun setUnlockPin(rawPin: String) {
        val trimmed = rawPin.trim()
        require(trimmed.length >= 4) { "PIN must be at least 4 characters" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHexString()
        val digest = hashPinPbkdf2(trimmed, salt)
        prefs.edit()
            .putString(KEY_UNLOCK_PIN_SALT, salt)
            .putString(KEY_UNLOCK_PIN_HASH, "$PBKDF2_PREFIX$digest")
            .putInt(KEY_PIN_FAILED_COUNT, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun verifyUnlockPin(rawPin: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (pinLockoutRemainingMs(nowMs) > 0L) return false
        val salt = prefs.getString(KEY_UNLOCK_PIN_SALT, null) ?: return false
        val stored = prefs.getString(KEY_UNLOCK_PIN_HASH, null) ?: return false
        val trimmed = rawPin.trim()
        val (expectedHex, candidateHex) = if (stored.startsWith(PBKDF2_PREFIX)) {
            stored.removePrefix(PBKDF2_PREFIX) to hashPinPbkdf2(trimmed, salt)
        } else {
            stored to hashPinLegacySha256(trimmed, salt)
        }
        val matched = MessageDigest.isEqual(
            expectedHex.toByteArray(Charsets.UTF_8),
            candidateHex.toByteArray(Charsets.UTF_8)
        )
        if (matched) {
            if (!stored.startsWith(PBKDF2_PREFIX)) {
                prefs.edit().putString(KEY_UNLOCK_PIN_HASH, "$PBKDF2_PREFIX${hashPinPbkdf2(trimmed, salt)}").apply()
            }
            prefs.edit().putInt(KEY_PIN_FAILED_COUNT, 0).putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L).apply()
        } else {
            val fails = prefs.getInt(KEY_PIN_FAILED_COUNT, 0) + 1
            val lockMs = when {
                fails >= 7 -> 120_000L
                fails >= 6 -> 60_000L
                fails >= 5 -> 30_000L
                else -> 0L
            }
            prefs.edit()
                .putInt(KEY_PIN_FAILED_COUNT, fails)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, if (lockMs > 0L) nowMs + lockMs else 0L)
                .apply()
        }
        return matched
    }

    private fun hashPinPbkdf2(pin: String, saltHex: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), saltHex.toByteArray(Charsets.UTF_8), PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.toHexString()
        } finally {
            spec.clearPassword()
        }
    }

    private fun hashPinLegacySha256(pin: String, saltHex: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(saltHex.toByteArray(Charsets.UTF_8))
        md.update(pin.toByteArray(Charsets.UTF_8))
        return md.digest().toHexString()
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    companion object {
        const val DEFAULT_FOCUS_MS = 45 * 60_000L
        private const val PBKDF2_PREFIX = "pbkdf2$"
        private const val PBKDF2_ITERATIONS = 100_000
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
        private const val KEY_UNLOCK_PIN_SALT = "unlock_pin_salt"
        private const val KEY_UNLOCK_PIN_HASH = "unlock_pin_hash"
        private const val KEY_PIN_FAILED_COUNT = "pin_failed_count"
        private const val KEY_PIN_LOCKOUT_UNTIL_MS = "pin_lockout_until_ms"
    }
}
