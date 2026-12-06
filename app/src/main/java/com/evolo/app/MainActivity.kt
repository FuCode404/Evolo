package com.evolo.app

import android.Manifest
import android.os.Bundle
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.ui.graphics.toArgb
import com.evolo.app.ui.nav.EvoloNavigation
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.MotionSettingsProvider
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.settings.UserSettings
import dagger.hilt.android.AndroidEntryPoint
import androidx.core.content.ContextCompat
import com.evolo.app.reminder.ReminderScheduler
import androidx.lifecycle.lifecycleScope
import javax.inject.Inject
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var reminderScheduler: ReminderScheduler
    @Inject lateinit var settingsStore: SettingsStore
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        var settingsLoaded = false
        splash.setKeepOnScreenCondition { !settingsLoaded }
        enableEdgeToEdge()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        lifecycleScope.launch {
            val initialSettings = runCatching { settingsStore.get() }.getOrDefault(UserSettings())
            setContent {
                val settings by settingsStore.settings.collectAsState(initial = initialSettings)
                MotionSettingsProvider {
                    EvoloTheme(darkTheme = settings.darkTheme, hapticsEnabled = settings.hapticsEnabled) {
                        val backgroundColor = EvoloTheme.colors.background.toArgb()
                        SideEffect {
                            window.decorView.setBackgroundColor(backgroundColor)
                            window.statusBarColor = AndroidColor.TRANSPARENT
                            window.navigationBarColor = AndroidColor.TRANSPARENT
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                window.isStatusBarContrastEnforced = false
                                window.isNavigationBarContrastEnforced = false
                            }
                            WindowInsetsControllerCompat(window, window.decorView).apply {
                                isAppearanceLightStatusBars = !settings.darkTheme
                                isAppearanceLightNavigationBars = !settings.darkTheme
                            }
                            settingsLoaded = true
                        }
                        EvoloNavigation()
                    }
                }
            }
        }
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { reminderScheduler.scheduleNext() }
    }
}
