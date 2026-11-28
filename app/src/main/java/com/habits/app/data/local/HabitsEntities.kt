package com.habits.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class EnforcementMethod(val label: String, val shortLabel: String) {
    HARD_BLOCK("Daily Limit", "Limit"),
    FRICTION("Friction", "Friction"),
    SCHEDULE("Schedule", "Schedule"),
    TURN_OFF("Block", "Block");

    companion object {
        fun fromName(raw: String): EnforcementMethod = when (raw) {
            "Hard Block" -> HARD_BLOCK
            "Turn Off", "Blocked" -> TURN_OFF
            else -> entries.firstOrNull { it.name == raw || it.label == raw } ?: FRICTION
        }
    }
}

enum class NotificationSeverity(val label: String) {
    AUTO("Auto (By Rule)"),
    BLOCK_ALL("Block Always"),
    LOCKED_ONLY("When Locked"),
    ALLOW("Allow Notifs");

    fun next(): NotificationSeverity = when (this) {
        AUTO -> BLOCK_ALL
        BLOCK_ALL -> LOCKED_ONLY
        LOCKED_ONLY -> ALLOW
        ALLOW -> AUTO
    }

    companion object {
        fun fromName(raw: String): NotificationSeverity =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int,
    val methodName: String = EnforcementMethod.FRICTION.name,
    val isEnabled: Boolean = true,
    val emergencyOverrideUntilMs: Long = 0L,
    val preventedCount: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val notifPolicyName: String = NotificationSeverity.AUTO.name
) {
    val method: EnforcementMethod get() = EnforcementMethod.fromName(methodName)
    val notifSeverity: NotificationSeverity get() = NotificationSeverity.fromName(notifPolicyName)
}

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysMask: Int, // bit 0=Mon .. bit 6=Sun
    val appMethodsSerialized: String, // "pkg1=TURN_OFF|pkg2=FRICTION"
    val isEnabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_usage_snapshots",
    primaryKeys = ["epochDay", "packageName"]
)
data class DailyUsageSnapshotEntity(
    val epochDay: Long,
    val packageName: String,
    val appName: String,
    val foregroundMs: Long,
    val launchCount: Int,
    val pickupsCount: Int,
    val preventedCount: Int,
    val hourlyMsCsv: String
)
