package com.habits.app

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.habits.app.ui.overlay.ShieldOverlayActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityLaunchTest {

    @Before
    fun disableInfiniteAnimatorsForRobolectric() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test
    fun mainActivityLaunchesAndComposesWithoutCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    fun shieldOverlayActivityLaunchesWithoutCrashing() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            putExtra("pkg", "com.instagram.android")
            putExtra("app_name", "Instagram")
            putExtra("mode", "FRICTION")
            putExtra("reason", "Mindful pause check")
        }
        val controller = Robolectric.buildActivity(ShieldOverlayActivity::class.java, intent).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)
        controller.pause().stop().destroy()
    }
}
