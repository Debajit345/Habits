package com.habits.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HabitsDatabaseTest {

    private lateinit var db: HabitsDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HabitsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appRuleDaoCrudAndPreventedIncrement() = runTest {
        val dao = db.appRuleDao()
        val rule = AppRuleEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            dailyLimitMinutes = 30,
            methodName = EnforcementMethod.FRICTION.name
        )
        dao.upsert(rule)
        dao.incrementPrevented(rule.packageName)
        dao.setOverrideUntil(rule.packageName, 123_456L)

        val stored = dao.getByPackage(rule.packageName)
        assertNotNull(stored)
        assertEquals(1, stored?.preventedCount)
        assertEquals(123_456L, stored?.emergencyOverrideUntilMs)

        dao.delete(rule.packageName)
        assertEquals(0, dao.getAll().size)
    }

    @Test
    fun focusScheduleAndSnapshotRangeQueriesWork() = runTest {
        val schedDao = db.focusScheduleDao()
        val id = schedDao.upsert(
            FocusScheduleEntity(
                name = "Morning Focus",
                startMinuteOfDay = 360,
                endMinuteOfDay = 540,
                daysMask = 0b0011111,
                appMethodsSerialized = "com.instagram.android=HARD_BLOCK",
                isEnabled = true
            )
        )
        assertEquals(1, schedDao.getEnabled().size)
        schedDao.setEnabled(id, false)
        assertEquals(0, schedDao.getEnabled().size)

        val snapDao = db.snapshotDao()
        snapDao.upsertAll(
            listOf(
                DailyUsageSnapshotEntity(100L, "pkg.a", "App A", 600_000L, 4, 12, 1, "0,600000"),
                DailyUsageSnapshotEntity(105L, "pkg.a", "App A", 1_200_000L, 6, 20, 2, "0,1200000")
            )
        )
        assertEquals(2, snapDao.getRange(100L, 110L).size)
        val dailyTotals = snapDao.getDailyTotalsSince(100L)
        assertEquals(2, dailyTotals.size)
        assertEquals(1_200_000L, dailyTotals.last().totalMs)

        snapDao.pruneOlderThan(102L)
        val remaining = snapDao.getRange(100L, 110L)
        assertEquals(1, remaining.size)
        assertEquals(105L, remaining.first().epochDay)

        schedDao.deleteById(id)
        assertEquals(0, schedDao.observeAll().first().size)
    }

    @Test
    fun appRuleDaoObserveAllStaysAlphabeticalAcrossUpdates() = runTest {
        val dao = db.appRuleDao()
        dao.upsert(AppRuleEntity("pkg.z", "Zeta", 30, EnforcementMethod.FRICTION.name, updatedAtMs = 10L))
        dao.upsert(AppRuleEntity("pkg.a", "Alpha", 30, EnforcementMethod.FRICTION.name, updatedAtMs = 5L))
        dao.upsert(AppRuleEntity("pkg.b", "Beta", 30, EnforcementMethod.FRICTION.name, updatedAtMs = 20L))

        // Mutating Alpha with newer timestamp must keep it first instead of jumping lists
        dao.upsert(AppRuleEntity("pkg.a", "Alpha", 45, EnforcementMethod.HARD_BLOCK.name, updatedAtMs = 999_999L))
        val names = dao.observeAll().first().map { it.appName }
        assertEquals(listOf("Alpha", "Beta", "Zeta"), names)
    }
}
