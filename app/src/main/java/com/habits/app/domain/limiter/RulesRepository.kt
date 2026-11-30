package com.habits.app.domain.limiter

import com.habits.app.data.local.AppRuleDao
import com.habits.app.data.local.AppRuleEntity
import com.habits.app.data.local.EnforcementMethod
import com.habits.app.data.local.FocusScheduleDao
import com.habits.app.data.local.FocusScheduleEntity
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.domain.usage.UsageRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RulesRepository @Inject constructor(
    private val appRuleDao: AppRuleDao,
    private val scheduleDao: FocusScheduleDao,
    private val usageRepository: UsageRepository,
    private val prefs: HabitsPrefsStore
) {
    fun observeRules(): Flow<List<AppRuleEntity>> = appRuleDao.observeAll()

    fun observeSchedules(): Flow<List<FocusScheduleEntity>> = scheduleDao.observeAll()

    suspend fun getAllRules(): List<AppRuleEntity> = appRuleDao.getAll()

    suspend fun getEnabledSchedules(): List<FocusScheduleEntity> = scheduleDao.getEnabled()

    suspend fun seedDefaultRulesIfNeeded() {
        if (prefs.seededDefaults) return
        prefs.seededDefaults = true

        val installed = usageRepository.getInstalledApps()
        val byLower = installed.associateBy { it.appName.lowercase() }

        fun findPkg(vararg names: String): Pair<String, String>? {
            for (n in names) {
                byLower[n]?.let { return it.packageName to it.appName }
                installed.firstOrNull { it.packageName.lowercase().contains(n) }?.let {
                    return it.packageName to it.appName
                }
            }
            return null
        }

        val defaults = listOfNotNull(
            findPkg("instagram")?.let { (pkg, name) ->
                AppRuleEntity(pkg, name, 30, EnforcementMethod.FRICTION.name, isEnabled = true)
            },
            findPkg("youtube")?.let { (pkg, name) ->
                AppRuleEntity(pkg, name, 60, EnforcementMethod.SCHEDULE.name, isEnabled = true)
            },
            findPkg("tiktok", "musically")?.let { (pkg, name) ->
                AppRuleEntity(pkg, name, 20, EnforcementMethod.TURN_OFF.name, isEnabled = true)
            }
        )
        defaults.forEach { appRuleDao.upsert(it) }

        if (scheduleDao.getEnabled().isEmpty()) {
            val ytPkg = findPkg("youtube")?.first
            val redditPkg = findPkg("reddit")?.first
            val morningMap = buildMap {
                ytPkg?.let { put(it, EnforcementMethod.TURN_OFF) }
                redditPkg?.let { put(it, EnforcementMethod.TURN_OFF) }
            }
            scheduleDao.upsert(
                FocusScheduleEntity(
                    name = "Morning Focus",
                    startMinuteOfDay = 7 * 60,
                    endMinuteOfDay = 9 * 60,
                    daysMask = 0b0011111, // Mon-Fri
                    appMethodsSerialized = RuleEvaluator.serializeAppMethods(morningMap),
                    isEnabled = true
                )
            )
            val nightMap = buildMap {
                ytPkg?.let { put(it, EnforcementMethod.TURN_OFF) }
            }
            scheduleDao.upsert(
                FocusScheduleEntity(
                    name = "Night Focus",
                    startMinuteOfDay = 22 * 60,
                    endMinuteOfDay = 7 * 60,
                    daysMask = 0b1111111,
                    appMethodsSerialized = RuleEvaluator.serializeAppMethods(nightMap),
                    isEnabled = true
                )
            )
        }
    }

    suspend fun upsertRule(rule: AppRuleEntity) {
        appRuleDao.upsert(rule.copy(updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun deleteRule(packageName: String) {
        appRuleDao.delete(packageName)
    }

    suspend fun grantFiveMinPass(packageName: String) {
        val untilMs = System.currentTimeMillis() + 5 * 60_000L
        prefs.setTemporaryPass(packageName, untilMs)
        appRuleDao.incrementPrevented(packageName)
        appRuleDao.setOverrideUntil(packageName, untilMs)
    }

    fun getTemporaryPassUntil(packageName: String): Long =
        prefs.getTemporaryPassUntil(packageName)

    suspend fun recordPrevented(packageName: String) {
        appRuleDao.incrementPrevented(packageName)
    }

    suspend fun upsertSchedule(schedule: FocusScheduleEntity) {
        scheduleDao.upsert(schedule)
    }

    suspend fun toggleSchedule(id: Long, enabled: Boolean) {
        scheduleDao.setEnabled(id, enabled)
    }

    suspend fun deleteSchedule(id: Long) {
        scheduleDao.deleteById(id)
    }
}
