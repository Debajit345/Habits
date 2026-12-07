package com.habits.app.domain.limiter

import com.habits.app.data.local.AppRuleDao
import com.habits.app.data.local.FocusScheduleDao
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.domain.usage.UsageRepository
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RulesRepositoryTest {

    @Test
    fun grantFiveMinPassDoesNotInflatePreventedCount() = runTest {
        val ruleDao = mockk<AppRuleDao>(relaxed = true)
        val scheduleDao = mockk<FocusScheduleDao>(relaxed = true)
        val usageRepo = mockk<UsageRepository>(relaxed = true)
        val prefs = mockk<HabitsPrefsStore>(relaxed = true)

        val repo = RulesRepository(ruleDao, scheduleDao, usageRepo, prefs)
        repo.grantFiveMinPass("com.instagram.android")

        coVerify(exactly = 1) { prefs.setTemporaryPass("com.instagram.android", any()) }
        coVerify(exactly = 1) { ruleDao.setOverrideUntil("com.instagram.android", any()) }
        coVerify(exactly = 0) { ruleDao.incrementPrevented(any()) }
    }

    @Test
    fun deleteScheduleDelegatesToScheduleDao() = runTest {
        val ruleDao = mockk<AppRuleDao>(relaxed = true)
        val scheduleDao = mockk<FocusScheduleDao>(relaxed = true)
        val usageRepo = mockk<UsageRepository>(relaxed = true)
        val prefs = mockk<HabitsPrefsStore>(relaxed = true)

        val repo = RulesRepository(ruleDao, scheduleDao, usageRepo, prefs)
        repo.deleteSchedule(42L)

        coVerify(exactly = 1) { scheduleDao.deleteById(42L) }
    }
}
