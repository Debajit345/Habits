package com.habits.app.di

import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.room.Room
import com.habits.app.data.local.AppRuleDao
import com.habits.app.data.local.DailyUsageSnapshotDao
import com.habits.app.data.local.FocusScheduleDao
import com.habits.app.data.local.HabitsDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HabitsDatabase {
        return Room.databaseBuilder(
            context,
            HabitsDatabase::class.java,
            "habits.db"
        ).addMigrations(HabitsDatabase.MIGRATION_1_2)
            .build()
    }

    @Provides
    fun provideAppRuleDao(db: HabitsDatabase): AppRuleDao = db.appRuleDao()

    @Provides
    fun provideFocusScheduleDao(db: HabitsDatabase): FocusScheduleDao = db.focusScheduleDao()

    @Provides
    fun provideSnapshotDao(db: HabitsDatabase): DailyUsageSnapshotDao = db.snapshotDao()

    @Provides
    @Singleton
    fun provideUsageStatsManager(@ApplicationContext context: Context): UsageStatsManager {
        return context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    }
}
