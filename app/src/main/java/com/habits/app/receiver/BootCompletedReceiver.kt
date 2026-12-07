package com.habits.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habits.app.data.prefs.HabitsPrefsStore
import com.habits.app.service.HabitsShieldService
import com.habits.app.util.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var prefs: HabitsPrefsStore

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (prefs.shieldEnabled && PermissionHelper.hasAll(context)) {
                runCatching { HabitsShieldService.start(context) }
            }
        }
    }
}
