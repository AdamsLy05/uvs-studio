package com.myai.uvs.ui

import android.app.Application
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myai.uvs.MainActivity
import com.myai.uvs.UvsApp
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 冒烟测试：真的把 Activity 和整棵 Compose 树拉起来。
 * 没有真机时，这是唯一能拦住「一装就崩」的关卡（主题、导航、DataStore 初始化都会走到）。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = UvsApp::class)
class AppSmokeTest {

    @Test
    fun `冷启动不崩`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
                assertNotNull(activity.window.decorView)
            }
        }
    }

    @Test
    fun `应用容器能建起来`() {
        val app = org.robolectric.RuntimeEnvironment.getApplication() as Application
        assertNotNull(app)
    }
}
