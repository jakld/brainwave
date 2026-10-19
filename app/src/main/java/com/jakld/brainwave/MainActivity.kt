package com.jakld.brainwave

import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.jakld.brainwave.data.settings.ThemeMode
import com.jakld.brainwave.ui.App
import com.jakld.brainwave.ui.navigation.LaunchRequests

/** AppCompatActivity for the per-app language (AppCompatDelegate.setApplicationLocales) below Android 13. */
class MainActivity : AppCompatActivity() {
    private val launch = LaunchRequests()
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !ready }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        val graph = (application as BrainwaveApp).graph
        setContent {
            App(graph, launch, onReady = { ready = true }, onThemeApplied = ::applyTheme)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        launch.handle(intent?.data)
    }

    private fun applyTheme(mode: ThemeMode, dark: Boolean) {
        // Status/navigation bar icons: dark on white, light on black.
        val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Persist the app-level night mode so the splash screen of the next launch matches too.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val nightMode = when (mode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            }
            getSystemService(UiModeManager::class.java).setApplicationNightMode(nightMode)
        }
    }
}
